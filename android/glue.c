// Between Java and the engine, which is written in Blood (web/engine.blood). Nothing is decided here.
#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include "engine.h"

#define ROOM (1 << 21)
#define JAVA(kind, name) JNIEXPORT kind JNICALL Java_xyz_sdxrnx_bloodasr_Engine_##name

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
    uint8_t out[256];
    const char *f = (*env)->GetStringUTFChars(env, folder, NULL), *a = (*env)->GetStringUTFChars(env, among, NULL);
    jshort *s = (*env)->GetShortArrayElements(env, sound, NULL);
    uint32_t n = s ? asr_which((uint64_t)desk, (const uint8_t *)f, strlen(f), s, (size_t)(*env)->GetArrayLength(env, sound), (const uint8_t *)a, strlen(a), least, out, sizeof out) : 0;
    if (s) (*env)->ReleaseShortArrayElements(env, sound, s, JNI_ABORT);
    (*env)->ReleaseStringUTFChars(env, folder, f);
    (*env)->ReleaseStringUTFChars(env, among, a);
    return bytes(env, out, n);
}
