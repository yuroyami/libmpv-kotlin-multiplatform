#include <jni.h>

#include "render_sw.h"
#include "utf8.h"

#include <string>

#define FN(ret, name) extern "C" JNIEXPORT ret JNICALL Java_io_github_yuroyami_libmpv_jni_MpvNative_##name

static mpv_kmp_sw_render *R(jlong r) { return reinterpret_cast<mpv_kmp_sw_render *>((uintptr_t) r); }

FN(jlong, renderCreate)(JNIEnv *, jobject, jlong handle) {
    int error = 0;
    mpv_kmp_sw_render *r = mpv_kmp_sw_create(reinterpret_cast<mpv_handle *>(handle), &error);
    // A pointer widened through uintptr_t is positive as a jlong, so a negative value can carry the error.
    return r ? (jlong) (uintptr_t) r : (jlong) error;
}

FN(void, renderFree)(JNIEnv *, jobject, jlong r) { mpv_kmp_sw_free(R(r)); }
FN(jlong, renderWait)(JNIEnv *, jobject, jlong r, jint timeoutMs) { return (jlong) mpv_kmp_sw_wait(R(r), timeoutMs); }
FN(void, renderWake)(JNIEnv *, jobject, jlong r) { mpv_kmp_sw_wake(R(r)); }
FN(jint, renderSkip)(JNIEnv *, jobject, jlong r) { return mpv_kmp_sw_skip(R(r)); }
FN(void, renderReportSwap)(JNIEnv *, jobject, jlong r) { mpv_kmp_sw_report_swap(R(r)); }

/* The array stays pinned for the render only. The render does not wait for the display time, so the pin is short. */
static jint render_into(JNIEnv *env, jlong r, jint width, jint height, jstring format, jarray pixels, jint offset,
                        jint stride) {
    std::string fmt = utf8_from_jstring(env, format);
    void *base = env->GetPrimitiveArrayCritical(pixels, nullptr);
    if (!base) return MPV_ERROR_NOMEM;
    void *start = static_cast<char *>(base) + offset;
    int err = mpv_kmp_sw_render_frame(R(r), width, height, fmt.c_str(), start, (size_t) stride);
    env->ReleasePrimitiveArrayCritical(pixels, base, 0);
    return err;
}

FN(jint, renderFrame)(JNIEnv *env, jobject, jlong r, jint width, jint height, jstring format, jbyteArray pixels,
                      jint offset, jint stride) {
    return render_into(env, r, width, height, format, pixels, offset, stride);
}

FN(jint, renderFrameInts)(JNIEnv *env, jobject, jlong r, jint width, jint height, jstring format, jintArray pixels,
                          jint offset, jint stride) {
    return render_into(env, r, width, height, format, pixels, offset, stride);
}
