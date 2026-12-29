/* JNI bridge for tinyasr (Apache-2.0, https://github.com/dkaraush/tinyasr).
 * Kotlin side: ir.ammar.goftar.TinyAsr */
#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include "tinyasr.h"

static char g_err[512] = "";

JNIEXPORT jstring JNICALL
Java_ir_ammar_goftar_TinyAsr_lastError(JNIEnv *env, jobject thiz) {
    (void)thiz;
    return (*env)->NewStringUTF(env, g_err);
}

JNIEXPORT jlong JNICALL
Java_ir_ammar_goftar_TinyAsr_load(JNIEnv *env, jobject thiz, jstring modelPath, jstring vadPath) {
    (void)thiz;
    const char *model = (*env)->GetStringUTFChars(env, modelPath, NULL);
    const char *vad = (*env)->GetStringUTFChars(env, vadPath, NULL);
    g_err[0] = 0;
    tinyasr_models *m = tinyasr_load_file(model, vad, g_err, sizeof g_err);
    (*env)->ReleaseStringUTFChars(env, modelPath, model);
    (*env)->ReleaseStringUTFChars(env, vadPath, vad);
    return (jlong)(intptr_t)m;
}

JNIEXPORT void JNICALL
Java_ir_ammar_goftar_TinyAsr_setThreads(JNIEnv *env, jobject thiz, jlong handle, jint n) {
    (void)env; (void)thiz;
    if (handle) tinyasr_set_threads((tinyasr_models *)(intptr_t)handle, (uint32_t)n);
}

JNIEXPORT void JNICALL
Java_ir_ammar_goftar_TinyAsr_free(JNIEnv *env, jobject thiz, jlong handle) {
    (void)env; (void)thiz;
    if (handle) tinyasr_free((tinyasr_models *)(intptr_t)handle);
}

JNIEXPORT jlong JNICALL
Java_ir_ammar_goftar_TinyAsr_fileNew(JNIEnv *env, jobject thiz, jlong handle, jstring lang) {
    (void)thiz;
    const char *l = (*env)->GetStringUTFChars(env, lang, NULL);
    g_err[0] = 0;
    tinyasr_file *f = tinyasr_file_new((tinyasr_models *)(intptr_t)handle, l, 0, g_err, sizeof g_err);
    (*env)->ReleaseStringUTFChars(env, lang, l);
    return (jlong)(intptr_t)f;
}

JNIEXPORT void JNICALL
Java_ir_ammar_goftar_TinyAsr_filePush(JNIEnv *env, jobject thiz, jlong file, jfloatArray pcm) {
    (void)thiz;
    if (!file || !pcm) return;
    jsize n = (*env)->GetArrayLength(env, pcm);
    jfloat *buf = (*env)->GetFloatArrayElements(env, pcm, NULL);
    if (buf) {
        tinyasr_file_push((tinyasr_file *)(intptr_t)file, buf, (size_t)n);
        (*env)->ReleaseFloatArrayElements(env, pcm, buf, JNI_ABORT);
    }
}

JNIEXPORT jstring JNICALL
Java_ir_ammar_goftar_TinyAsr_fileNext(JNIEnv *env, jobject thiz, jlong file) {
    (void)thiz;
    if (!file) return NULL;
    const char *json = tinyasr_file_next((tinyasr_file *)(intptr_t)file);
    if (!json) return NULL;
    return (*env)->NewStringUTF(env, json);
}

JNIEXPORT void JNICALL
Java_ir_ammar_goftar_TinyAsr_fileFinish(JNIEnv *env, jobject thiz, jlong file) {
    (void)env; (void)thiz;
    if (file) tinyasr_file_finish((tinyasr_file *)(intptr_t)file);
}

JNIEXPORT jfloat JNICALL
Java_ir_ammar_goftar_TinyAsr_fileProgress(JNIEnv *env, jobject thiz, jlong file) {
    (void)env; (void)thiz;
    if (!file) return -1.0f;
    return tinyasr_file_progress((tinyasr_file *)(intptr_t)file);
}

JNIEXPORT void JNICALL
Java_ir_ammar_goftar_TinyAsr_fileFree(JNIEnv *env, jobject thiz, jlong file) {
    (void)env; (void)thiz;
    if (file) tinyasr_file_free((tinyasr_file *)(intptr_t)file);
}

JNIEXPORT jlong JNICALL
Java_ir_ammar_goftar_TinyAsr_sessionNew(JNIEnv *env, jobject thiz, jlong handle, jstring lang) {
    (void)thiz;
    const char *l = (*env)->GetStringUTFChars(env, lang, NULL);
    g_err[0] = 0;
    tinyasr_session *s = tinyasr_session_new((tinyasr_models *)(intptr_t)handle, l, NULL, 0, 0, g_err, sizeof g_err);
    (*env)->ReleaseStringUTFChars(env, lang, l);
    return (jlong)(intptr_t)s;
}

JNIEXPORT jstring JNICALL
Java_ir_ammar_goftar_TinyAsr_sessionPush(JNIEnv *env, jobject thiz, jlong session, jfloatArray pcm) {
    (void)thiz;
    if (!session || !pcm) return NULL;
    jsize n = (*env)->GetArrayLength(env, pcm);
    jfloat *buf = (*env)->GetFloatArrayElements(env, pcm, NULL);
    const char *json = NULL;
    if (buf) {
        json = tinyasr_session_push((tinyasr_session *)(intptr_t)session, buf, (size_t)n);
        (*env)->ReleaseFloatArrayElements(env, pcm, buf, JNI_ABORT);
    }
    if (!json) return NULL;
    return (*env)->NewStringUTF(env, json);
}

JNIEXPORT jstring JNICALL
Java_ir_ammar_goftar_TinyAsr_sessionFinish(JNIEnv *env, jobject thiz, jlong session) {
    (void)thiz;
    if (!session) return NULL;
    const char *json = tinyasr_session_finish((tinyasr_session *)(intptr_t)session);
    if (!json) return NULL;
    return (*env)->NewStringUTF(env, json);
}

JNIEXPORT void JNICALL
Java_ir_ammar_goftar_TinyAsr_sessionFree(JNIEnv *env, jobject thiz, jlong session) {
    (void)env; (void)thiz;
    if (session) tinyasr_session_free((tinyasr_session *)(intptr_t)session);
}
