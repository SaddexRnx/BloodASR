// What the app asks of Windows. Everything else is written in Blood.
#pragma once
#include <stddef.h>
#include <stdint.h>

enum { MAIN, PILL, WINDOWS };
enum { CLOSED = 1, SIZED, MOVED, PRESSED, RELEASED, WHEEL, KEY, HELD, LET_GO, SPOILED, TRAY, DROPPED, CHOSEN, SAVE_TO, WOKEN, SHOWN, LEFT };

typedef struct { uint32_t kind, window; int32_t x, y; uint32_t key; } Event;

int32_t asr_start(void);
uint32_t asr_build(void);
int32_t asr_next(Event *e, uint32_t wait_ms);
void asr_wake(void);
void asr_quit(void);

void asr_show(uint32_t window, uint32_t on);
void asr_size(uint32_t window, int32_t *w, int32_t *h, float *scale);
void asr_present(uint32_t window, const uint32_t *pixels, size_t count, int32_t w, int32_t h);
void asr_command(uint32_t what);
uint32_t asr_zoomed(void);

int32_t asr_measure(const uint8_t *text, size_t len, float size, uint32_t bold, float width, uint32_t rtl, float *w, float *h);
void asr_text(uint32_t *pixels, size_t count, int32_t w, int32_t h, const uint8_t *text, size_t len, float size, uint32_t bold,
              float x, float y, float width, uint32_t look, uint32_t color, uint32_t soft, uint32_t soft_from, uint32_t soft_to, int32_t top, int32_t bottom);
int32_t asr_letter_at(const uint8_t *text, size_t len, float size, uint32_t bold, float width, uint32_t rtl, float x, float y);

void asr_keys(uint32_t choice);
void asr_type(const uint8_t *text, size_t len);
void asr_copy(const uint8_t *text, size_t len);
void asr_ask_open(void);
void asr_ask_save(const uint8_t *name, size_t len);
int32_t asr_path(uint8_t *out, size_t size);
int32_t asr_folder(uint8_t *out, size_t size);
void asr_at_login(uint32_t on);
void asr_open_text(const uint8_t *path, size_t len);
uint32_t asr_is_at_login(void);
void asr_time(uint32_t *parts, size_t count);
uint64_t asr_memory(void);

int32_t asr_mic_open(void);
int32_t asr_mic_read(int16_t *out, size_t size);
float asr_mic_level(void);
void asr_mic_close(void);

uint64_t asr_sound_open(const uint8_t *path, size_t len, uint32_t *rate, float *seconds);
int32_t asr_sound_read(uint64_t sound, float *out, size_t size);
void asr_sound_close(uint64_t sound);
void asr_play(const uint8_t *path, size_t len, float from);
void asr_play_stop(void);
float asr_play_at(void);

uint64_t asr_get_open(const uint8_t *url, size_t len, const uint8_t *range, size_t range_len, uint64_t *size);
int32_t asr_get_read(uint64_t get, uint8_t *out, size_t size);
void asr_get_close(uint64_t get);
