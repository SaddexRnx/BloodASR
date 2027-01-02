// Between Java and the engine, which is written in Blood (web/engine.blood). Nothing is decided here.
#include <errno.h>
#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include "engine.h"

#define ROOM (1 << 21)
#define JAVA(kind, name) JNIEXPORT kind JNICALL Java_xyz_sdxrnx_bloodasr_Engine_##name

// Blood 0.0.26 waits for another thread with system call 202 in one place. That is its number on Intel; on ARM
// it is 98, and Android ends an app that asks for 202. The engine finds this `syscall` before the phone's own.
long syscall(long number, long a, long b, long c, long d, long e, long f) {
    register long x8 __asm__("x8") = number == 202 ? 98 : number;
    register long x0 __asm__("x0") = a;
    register long x1 __asm__("x1") = b;
    register long x2 __asm__("x2") = c;
    register long x3 __asm__("x3") = d;
    register long x4 __asm__("x4") = e;
    register long x5 __asm__("x5") = f;
    __asm__ volatile("svc #0" : "+r"(x0) : "r"(x8), "r"(x1), "r"(x2), "r"(x3), "r"(x4), "r"(x5) : "memory", "cc");
    if (x0 < 0 && x0 > -4096) { errno = (int)-x0; return -1; }
    return x0;
}

static jbyteArray bytes(JNIEnv *env, const uint8_t *from, uint32_t n) {
    if (n == 0) return NULL;
    jbyteArray out = (*env)->NewByteArray(env, (jsize)n);
    if (out) (*env)->SetByteArrayRegion(env, out, 0, (jsize)n, (const jbyte *)from);
    return out;
}

JAVA(jint, prepare)(JNIEnv *env, jclass c, jstring folder, jint size) {
    const char *f = (*env)->GetStringUTFChars(env, folder, NULL);
    uint32_t made = asr_prepare((const uint8_t *)f, strlen(f), (uint32_t)size, 1);
    (*env)->ReleaseStringUTFChars(env, folder, f);
    return (jint)made;
}

JAVA(jlong, open)(JNIEnv *env, jclass c, jstring folder, jint size) {
    const char *f = (*env)->GetStringUTFChars(env, folder, NULL);
    uint64_t desk = asr_open((const uint8_t *)f, strlen(f), (uint32_t)size, 1);
    (*env)->ReleaseStringUTFChars(env, folder, f);
    return (jlong)desk;
}

JAVA(void, begin)(JNIEnv *env, jclass c, jlong desk, jboolean live, jboolean tidy) {
    asr_begin((uint64_t)desk, live ? 1 : 0, tidy ? 1 : 0);
}

JAVA(void, words)(JNIEnv *env, jclass c, jlong desk, jbyteArray told) {
    jbyte *t = (*env)->GetByteArrayElements(env, told, NULL);
    if (!t) return;
    asr_words((uint64_t)desk, (const uint8_t *)t, (size_t)(*env)->GetArrayLength(env, told));
    (*env)->ReleaseByteArrayElements(env, told, t, JNI_ABORT);
}

JAVA(jbyteArray, hear)(JNIEnv *env, jclass c, jlong desk, jshortArray sound, jint what) {
    uint8_t *out = malloc(ROOM);
    jshort *s = (*env)->GetShortArrayElements(env, sound, NULL);
    uint32_t n = out && s ? asr_hear((uint64_t)desk, s, (size_t)(*env)->GetArrayLength(env, sound), (uint32_t)what, out, ROOM) : 0;
    if (s) (*env)->ReleaseShortArrayElements(env, sound, s, JNI_ABORT);
    jbyteArray all = bytes(env, out, n);
    free(out);
    return all;
}

JAVA(jbyteArray, which)(JNIEnv *env, jclass c, jlong desk, jstring folder, jshortArray sound, jstring among, jfloat least) {
    uint8_t out[1024];
    const char *f = (*env)->GetStringUTFChars(env, folder, NULL), *a = (*env)->GetStringUTFChars(env, among, NULL);
    jshort *s = (*env)->GetShortArrayElements(env, sound, NULL);
    uint32_t n = s ? asr_which((uint64_t)desk, (const uint8_t *)f, strlen(f), s, (size_t)(*env)->GetArrayLength(env, sound), (const uint8_t *)a, strlen(a), least, out, sizeof out) : 0;
    if (s) (*env)->ReleaseShortArrayElements(env, sound, s, JNI_ABORT);
    (*env)->ReleaseStringUTFChars(env, folder, f);
    (*env)->ReleaseStringUTFChars(env, among, a);
    return bytes(env, out, n);
}

JAVA(jbyteArray, fit)(JNIEnv *env, jclass c, jlong desk, jshortArray sound) {
    uint8_t out[64];
    jshort *s = (*env)->GetShortArrayElements(env, sound, NULL);
    uint32_t n = s ? asr_fit((uint64_t)desk, s, (size_t)(*env)->GetArrayLength(env, sound), out, sizeof out) : 0;
    if (s) (*env)->ReleaseShortArrayElements(env, sound, s, JNI_ABORT);
    return bytes(env, out, n);
}
