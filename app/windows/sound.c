// The microphone, and the sound inside recordings and videos (through Media Foundation).
#define COBJMACROS
#define INITGUID
#include <windows.h>
#include <mfapi.h>
#include <mfidl.h>
#include <mfreadwrite.h>
#include <mmsystem.h>
#include <math.h>
#include "system.h"

// 16,000 samples a second. Up to 60 s wait to be read.
#define KEEP (60 * 16000)
#define PIECE 800
#define PIECES 8
static HWAVEIN mic;
static HANDLE mic_event, mic_thread;
static WAVEHDR head[PIECES];
static int16_t piece[PIECES][PIECE], *ring;
static volatile LONG running;
static size_t ring_from, ring_count;
static CRITICAL_SECTION mic_lock;
static volatile float level;

static DWORD WINAPI mic_loop(void *unused) {
    (void)unused;
    while (running) {
        WaitForSingleObject(mic_event, 200);
        for (int i = 0; i < PIECES; i++) {
            if (!(head[i].dwFlags & WHDR_DONE)) continue;
            size_t n = head[i].dwBytesRecorded / 2;
            float sum = 0;
            EnterCriticalSection(&mic_lock);
            for (size_t k = 0; k < n; k++) {
                if (ring_count == KEEP) { ring_from = (ring_from + 1) % KEEP; ring_count--; }
                ring[(ring_from + ring_count++) % KEEP] = piece[i][k];
                sum += (float)piece[i][k] * piece[i][k];
            }
            LeaveCriticalSection(&mic_lock);
            if (n) level = sqrtf(sum / n) / 32768;
            head[i].dwFlags &= ~WHDR_DONE;
            if (running) waveInAddBuffer(mic, &head[i], sizeof(WAVEHDR));
        }
    }
    return 0;
}

// 1 if the microphone listens, 0 if there is none, -1 if Windows does not allow it.
int32_t asr_mic_open(void) {
    if (mic) return 1;
    if (!ring) { ring = malloc(KEEP * 2); InitializeCriticalSection(&mic_lock); mic_event = CreateEventW(NULL, FALSE, FALSE, NULL); }
    if (!ring) return 0;
    ring_from = ring_count = 0;
    level = 0;
    WAVEFORMATEX f = {WAVE_FORMAT_PCM, 1, 16000, 32000, 2, 16, 0};
    MMRESULT r = waveInOpen(&mic, WAVE_MAPPER, &f, (DWORD_PTR)mic_event, 0, CALLBACK_EVENT);
    if (r != MMSYSERR_NOERROR) { mic = NULL; return r == MMSYSERR_ERROR || r == MMSYSERR_ALLOCATED ? -1 : 0; }
    for (int i = 0; i < PIECES; i++) {
        head[i] = (WAVEHDR){.lpData = (LPSTR)piece[i], .dwBufferLength = PIECE * 2};
        waveInPrepareHeader(mic, &head[i], sizeof(WAVEHDR));
        waveInAddBuffer(mic, &head[i], sizeof(WAVEHDR));
    }
    running = 1;
    mic_thread = CreateThread(NULL, 0, mic_loop, NULL, 0, NULL);
    waveInStart(mic);
    return 1;
}

// Takes what was heard since the last time.
int32_t asr_mic_read(int16_t *out, size_t size) {
    if (!ring) return 0;
    EnterCriticalSection(&mic_lock);
    size_t n = min(size, ring_count);
    for (size_t i = 0; i < n; i++) out[i] = ring[(ring_from + i) % KEEP];
    ring_from = (ring_from + n) % KEEP;
    ring_count -= n;
    LeaveCriticalSection(&mic_lock);
    return (int32_t)n;
}

float asr_mic_level(void) { return level; }

// Stops listening. What was heard can still be read.
void asr_mic_close(void) {
    if (!mic) return;
    waveInStop(mic);
    Sleep(60);
    running = 0;
    SetEvent(mic_event);
    WaitForSingleObject(mic_thread, 2000);
    CloseHandle(mic_thread);
    waveInReset(mic);
    for (int i = 0; i < PIECES; i++) waveInUnprepareHeader(mic, &head[i], sizeof(WAVEHDR));
    waveInClose(mic);
    mic = NULL;
    level = 0;
}

typedef struct { IMFSourceReader *reader; IMFMediaBuffer *left; DWORD at, channels; int over; } Sound;

// Gets the next stretch of sound into `left`. 0 if the file is damaged.
static int next(Sound *s) {
    while (!s->left && !s->over) {
        DWORD flags = 0;
        IMFSample *sample = NULL;
        if (FAILED(IMFSourceReader_ReadSample(s->reader, MF_SOURCE_READER_FIRST_AUDIO_STREAM, 0, NULL, &flags, NULL, &sample))) { s->over = 1; return 0; }
        if (flags & MF_SOURCE_READERF_ENDOFSTREAM) s->over = 1;
        if (!sample) continue;
        IMFSample_ConvertToContiguousBuffer(sample, &s->left);
        IMFSample_Release(sample);
        s->at = 0;
    }
    return 1;
}

// Opens the first sound track. 0 if Windows cannot play it.
uint64_t asr_sound_open(const uint8_t *path, size_t len, uint32_t *rate, float *seconds) {
    static int started;
    wchar_t p[1024];
    p[MultiByteToWideChar(CP_UTF8, 0, (const char *)path, (int)len, p, 1023)] = 0;
    CoInitializeEx(NULL, COINIT_MULTITHREADED);
    if (!started && FAILED(MFStartup(MF_VERSION, MFSTARTUP_LITE))) return 0;
    started = 1;
    Sound *s = calloc(1, sizeof *s);
    IMFMediaType *want = NULL, *got = NULL;
    if (!s || FAILED(MFCreateSourceReaderFromURL(p, NULL, &s->reader))) { free(s); return 0; }
    IMFSourceReader_SetStreamSelection(s->reader, MF_SOURCE_READER_ALL_STREAMS, FALSE);
    IMFSourceReader_SetStreamSelection(s->reader, MF_SOURCE_READER_FIRST_AUDIO_STREAM, TRUE);
    UINT32 hz = 0, channels = 0;
    MFCreateMediaType(&want);
    IMFMediaType_SetGUID(want, &MF_MT_MAJOR_TYPE, &MFMediaType_Audio);
    IMFMediaType_SetGUID(want, &MF_MT_SUBTYPE, &MFAudioFormat_Float);
    HRESULT r = IMFSourceReader_SetCurrentMediaType(s->reader, MF_SOURCE_READER_FIRST_AUDIO_STREAM, NULL, want);
    IMFMediaType_Release(want);
    // Phones often record AAC at 16,000 samples a second. Windows takes it for 32,000 until the first stretch
    // is decoded, so the rate is only asked for after that.
    if (SUCCEEDED(r) && !next(s)) r = E_FAIL;
    if (SUCCEEDED(r)) r = IMFSourceReader_GetCurrentMediaType(s->reader, MF_SOURCE_READER_FIRST_AUDIO_STREAM, &got);
    if (SUCCEEDED(r)) {
        IMFMediaType_GetUINT32(got, &MF_MT_AUDIO_SAMPLES_PER_SECOND, &hz);
        IMFMediaType_GetUINT32(got, &MF_MT_AUDIO_NUM_CHANNELS, &channels);
        IMFMediaType_Release(got);
    }
    if (FAILED(r) || !hz || !channels) { asr_sound_close((uint64_t)(uintptr_t)s); return 0; }
    s->channels = channels;
    *rate = hz;
    PROPVARIANT v;
    PropVariantInit(&v);
    *seconds = 0;
    if (SUCCEEDED(IMFSourceReader_GetPresentationAttribute(s->reader, MF_SOURCE_READER_MEDIASOURCE, &MF_PD_DURATION, &v))) *seconds = v.uhVal.QuadPart / 1e7f;
    return (uint64_t)(uintptr_t)s;
}

// Samples of one channel, all channels mixed. 0 at the end, -1 if the file is damaged.
int32_t asr_sound_read(uint64_t sound, float *out, size_t size) {
    Sound *s = (Sound *)(uintptr_t)sound;
    size_t n = 0;
    while (n < size && (s->left || !s->over)) {
        if (!next(s)) return n ? (int32_t)n : -1;
        if (!s->left) break;
        BYTE *b;
        DWORD bytes;
        if (FAILED(IMFMediaBuffer_Lock(s->left, &b, NULL, &bytes))) return -1;
        DWORD frames = bytes / 4 / s->channels;
        for (; s->at < frames && n < size; s->at++) {
            float sum = 0;
            for (DWORD c = 0; c < s->channels; c++) sum += ((float *)b)[s->at * s->channels + c];
            out[n++] = sum / s->channels;
        }
        int used = s->at >= frames;
        IMFMediaBuffer_Unlock(s->left);
        if (used) { IMFMediaBuffer_Release(s->left); s->left = NULL; }
    }
    return (int32_t)n;
}

void asr_sound_close(uint64_t sound) {
    Sound *s = (Sound *)(uintptr_t)sound;
    if (s->left) IMFMediaBuffer_Release(s->left);
    if (s->reader) IMFSourceReader_Release(s->reader);
    free(s);
}
