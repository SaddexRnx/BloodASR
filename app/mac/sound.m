// The microphone, and the sound of recordings and videos.
//
// How the microphone is asked for, and what the Mac answers, follows MIC by anartz (MIT License):
// https://github.com/anartz/drivers-de-microfono-en-blood
#import <AVFoundation/AVFoundation.h>
#import <AudioToolbox/AudioToolbox.h>
#include <math.h>
#include <os/lock.h>
#include "../windows/system.h"

#define KEEP (60 * 16000)
#define BLOCKS 8
static AudioQueueRef mic;
static os_unfair_lock mic_lock = OS_UNFAIR_LOCK_INIT;
static int16_t *ring;
static size_t ring_from, ring_count;
static volatile float level;

static void on_sound(void *own, AudioQueueRef q, AudioQueueBufferRef b, const AudioTimeStamp *t, UInt32 packets, const AudioStreamPacketDescription *d) {
    const int16_t *x = b->mAudioData;
    size_t n = b->mAudioDataByteSize / 2;
    float sum = 0;
    os_unfair_lock_lock(&mic_lock);
    for (size_t i = 0; i < n; i++) {
        if (ring_count == KEEP) { ring_from = (ring_from + 1) % KEEP; ring_count--; }
        ring[(ring_from + ring_count++) % KEEP] = x[i];
        sum += (float)x[i] * x[i];
    }
    os_unfair_lock_unlock(&mic_lock);
    if (n) level = sqrtf(sum / n) / 32768;
    AudioQueueEnqueueBuffer(q, b, 0, NULL);
}

// 1 if the microphone listens, 0 if there is none, -1 if the Mac does not allow it, -2 if it asks the person now.
// Until they answer only silence would come, and the first sentence would be lost.
int32_t asr_mic_open(void) {
    if (mic) return 1;
    AVAuthorizationStatus said = [AVCaptureDevice authorizationStatusForMediaType:AVMediaTypeAudio];
    if (said == AVAuthorizationStatusDenied || said == AVAuthorizationStatusRestricted) return -1;
    if (said == AVAuthorizationStatusNotDetermined) { [AVCaptureDevice requestAccessForMediaType:AVMediaTypeAudio completionHandler:^(BOOL yes) { (void)yes; asr_wake(); }]; return -2; }
    AudioObjectPropertyAddress which = {kAudioHardwarePropertyDefaultInputDevice, kAudioObjectPropertyScopeGlobal, 0};
    AudioDeviceID device = 0;
    UInt32 bytes = sizeof device;
    if (AudioObjectGetPropertyData(kAudioObjectSystemObject, &which, 0, NULL, &bytes, &device) || !device) return 0;
    if (!ring && !(ring = malloc(KEEP * 2))) return 0;
    ring_from = ring_count = 0;
    level = 0;
    AudioStreamBasicDescription f = {16000, kAudioFormatLinearPCM, kLinearPCMFormatFlagIsSignedInteger | kLinearPCMFormatFlagIsPacked, 2, 1, 2, 1, 16, 0};
    if (AudioQueueNewInput(&f, on_sound, NULL, NULL, NULL, 0, &mic)) { mic = NULL; return 0; }
    for (int i = 0; i < BLOCKS; i++) {
        AudioQueueBufferRef b;
        if (!AudioQueueAllocateBuffer(mic, 1600, &b)) AudioQueueEnqueueBuffer(mic, b, 0, NULL);
    }
    if (AudioQueueStart(mic, NULL)) { asr_mic_close(); return 0; }
    return 1;
}

int32_t asr_mic_read(int16_t *out, size_t size) {
    if (!ring) return 0;
    os_unfair_lock_lock(&mic_lock);
    size_t n = MIN(size, ring_count);
    for (size_t i = 0; i < n; i++) out[i] = ring[(ring_from + i) % KEEP];
    ring_from = (ring_from + n) % KEEP;
    ring_count -= n;
    os_unfair_lock_unlock(&mic_lock);
    return (int32_t)n;
}

float asr_mic_level(void) { return level; }

void asr_mic_close(void) {
    if (!mic) return;
    // what was said until now is still taken in
    AudioQueueStop(mic, true);
    AudioQueueDispose(mic, true);
    mic = NULL;
    level = 0;
}

@interface Sound : NSObject
@property AVAssetReader *reader;
@property AVAssetReaderTrackOutput *track;
@property NSData *left;
@property size_t at;
@end
@implementation Sound
@end

static NSURL *file_at(const uint8_t *path, size_t len) { return [NSURL fileURLWithPath:[[NSString alloc] initWithBytes:path length:len encoding:NSUTF8StringEncoding] ?: @""]; }

uint64_t asr_sound_open(const uint8_t *path, size_t len, uint32_t *rate, float *seconds) {
    @autoreleasepool {
        AVURLAsset *a = [AVURLAsset URLAssetWithURL:file_at(path, len) options:@{AVURLAssetPreferPreciseDurationAndTimingKey: @YES}];
#pragma clang diagnostic push
#pragma clang diagnostic ignored "-Wdeprecated-declarations"
        AVAssetTrack *t = [a tracksWithMediaType:AVMediaTypeAudio].firstObject;
#pragma clang diagnostic pop
        if (!t) return 0;
        Sound *s = [Sound new];
        s.reader = [AVAssetReader assetReaderWithAsset:a error:nil];
        // the Mac mixes the channels and brings every file to the rate that speech is heard at
        s.track = [AVAssetReaderTrackOutput assetReaderTrackOutputWithTrack:t outputSettings:@{AVFormatIDKey: @(kAudioFormatLinearPCM), AVSampleRateKey: @16000, AVNumberOfChannelsKey: @1, AVLinearPCMBitDepthKey: @32, AVLinearPCMIsFloatKey: @YES, AVLinearPCMIsBigEndianKey: @NO, AVLinearPCMIsNonInterleaved: @NO}];
        if (!s.reader || ![s.reader canAddOutput:s.track]) return 0;
        [s.reader addOutput:s.track];
        if (![s.reader startReading]) return 0;
        *rate = 16000;
        double d = CMTimeGetSeconds(a.duration);
        *seconds = isfinite(d) ? (float)d : 0;
        return (uint64_t)CFBridgingRetain(s);
    }
}

// 0 at the end, -1 if the file is damaged.
int32_t asr_sound_read(uint64_t sound, float *out, size_t size) {
    @autoreleasepool {
        Sound *s = (__bridge Sound *)(void *)sound;
        size_t n = 0;
        while (n < size) {
            if (!s.left) {
                CMSampleBufferRef b = [s.track copyNextSampleBuffer];
                if (!b) return n ? (int32_t)n : s.reader.status == AVAssetReaderStatusFailed ? -1 : 0;
                CMBlockBufferRef block = CMSampleBufferGetDataBuffer(b);
                size_t bytes = block ? CMBlockBufferGetDataLength(block) : 0;
                NSMutableData *d = [NSMutableData dataWithLength:bytes];
                if (bytes) CMBlockBufferCopyDataBytes(block, 0, bytes, d.mutableBytes);
                CFRelease(b);
                s.left = d;
                s.at = 0;
            }
            size_t k = MIN(size - n, s.left.length / 4 - s.at);
            memcpy(out + n, (const float *)s.left.bytes + s.at, k * 4);
            n += k;
            s.at += k;
            if (s.at >= s.left.length / 4) s.left = nil;
        }
        return (int32_t)n;
    }
}

void asr_sound_close(uint64_t sound) {
    Sound *s = CFBridgingRelease((void *)sound);
    [s.reader cancelReading];
}

// Hearing a recording again.
static AVPlayer *player;

void asr_play_stop(void) {
    [player pause];
    player = nil;
}

void asr_play(const uint8_t *path, size_t len, float from) {
    @autoreleasepool {
        asr_play_stop();
        player = [AVPlayer playerWithURL:file_at(path, len)];
        [player seekToTime:CMTimeMakeWithSeconds(from, 16000) toleranceBefore:kCMTimeZero toleranceAfter:kCMTimeZero];
        [player play];
    }
}

// The second that is heard now, or -1 if nothing is playing.
float asr_play_at(void) {
    AVPlayerItem *i = player.currentItem;
    if (!i || i.status == AVPlayerItemStatusFailed) return -1;
    double now = CMTimeGetSeconds(player.currentTime), all = CMTimeGetSeconds(i.duration);
    if (isfinite(all) && now >= all - 0.02) return -1;
    return isfinite(now) ? (float)now : 0;
}
