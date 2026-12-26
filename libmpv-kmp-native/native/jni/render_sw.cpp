#include <jni.h>

#include "render_sw.h"
#include "utf8.h"

#include <string>

#define FN(ret, name) extern "C" JNIEXPORT ret JNICALL Java_io_github_yuroyami_libmpv_jni_MpvNative_##name

static mpv_kmp_sw_render *R(jlong r) { return reinterpret_cast<mpv_kmp_sw_render *>((uintptr_t) r); }

static jlong context_or_error(mpv_kmp_sw_render *r, int error) {
    // mpv's error codes are small negative ints. Android arm64 tags the top byte of heap addresses, so an address
    // can be negative as a jlong too, but never inside the int range; Kotlin tells them apart by that range.
    return r ? (jlong) (uintptr_t) r : (jlong) error;
}

FN(jlong, renderCreate)(JNIEnv *, jobject, jlong handle) {
    int error = 0;
    mpv_kmp_sw_render *r = mpv_kmp_sw_create(reinterpret_cast<mpv_handle *>(handle), &error);
    return context_or_error(r, error);
}

FN(jlong, renderCreateGl)(JNIEnv *, jobject, jlong handle) {
    int error = 0;
    mpv_kmp_sw_render *r = mpv_kmp_gl_create(reinterpret_cast<mpv_handle *>(handle), &error);
    return context_or_error(r, error);
}

FN(jint, renderFramebuffer)(JNIEnv *, jobject, jlong r, jint framebuffer, jint width, jint height, jboolean flip) {
    return mpv_kmp_gl_render(R(r), framebuffer, width, height, flip ? 1 : 0);
}

FN(void, renderFree)(JNIEnv *, jobject, jlong r) { mpv_kmp_sw_free(R(r)); }
FN(jlong, renderWait)(JNIEnv *, jobject, jlong r, jint timeoutMs) { return (jlong) mpv_kmp_sw_wait(R(r), timeoutMs); }
FN(void, renderWake)(JNIEnv *, jobject, jlong r) { mpv_kmp_sw_wake(R(r)); }
FN(jint, renderSkip)(JNIEnv *, jobject, jlong r) { return mpv_kmp_sw_skip(R(r)); }
FN(void, renderReportSwap)(JNIEnv *, jobject, jlong r) { mpv_kmp_sw_report_swap(R(r)); }

/*
 * mpv renders into the context's own memory, and then the rows are copied into the array. No critical region spans
 * the render: on HotSpot before JDK 22 one blocks every GC, and a 1080p render takes about 15 ms.
 */
template <typename Array, typename Elem, void (JNIEnv::*Set)(Array, jsize, jsize, const Elem *)>
static jint render_into(JNIEnv *env, jlong r, jint width, jint height, jstring format, Array pixels, jint offset,
                        jint stride) {
    std::string fmt = utf8_from_jstring(env, format);
    void *frame = nullptr;
    size_t frame_stride = 0;
    int err = mpv_kmp_sw_render_scratch(R(r), width, height, fmt.c_str(), &frame, &frame_stride);
    if (err < 0) return err;
    const jsize size = (jsize) sizeof(Elem);
    const jsize row = (jsize) width * 4;
    if (stride == row && (size_t) stride == frame_stride) {
        // Rows without padding on both sides: one copy. With padding, the bytes between rows can belong to a larger image.
        (env->*Set)(pixels, offset / size, row * height / size, static_cast<const Elem *>(frame));
        return env->ExceptionCheck() ? MPV_ERROR_INVALID_PARAMETER : err;
    }
    for (jint y = 0; y < height; y++) {
        const char *src = static_cast<const char *>(frame) + (size_t) y * frame_stride;
        (env->*Set)(pixels, (offset + y * stride) / size, row / size, reinterpret_cast<const Elem *>(src));
        // No JNI call may follow a pending exception.
        if (env->ExceptionCheck()) return MPV_ERROR_INVALID_PARAMETER;
    }
    return err;
}

FN(jint, renderFrame)(JNIEnv *env, jobject, jlong r, jint width, jint height, jstring format, jbyteArray pixels,
                      jint offset, jint stride) {
    return render_into<jbyteArray, jbyte, &JNIEnv::SetByteArrayRegion>(env, r, width, height, format, pixels, offset, stride);
}

FN(jint, renderFrameInts)(JNIEnv *env, jobject, jlong r, jint width, jint height, jstring format, jintArray pixels,
                          jint offset, jint stride) {
    return render_into<jintArray, jint, &JNIEnv::SetIntArrayRegion>(env, r, width, height, format, pixels, offset, stride);
}
