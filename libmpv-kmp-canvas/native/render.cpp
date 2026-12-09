// The mpv side of the Android GPU canvas. KiteCanvas GpuImage owns the EGL context, the buffers and the
// render thread; this file only creates, drives and frees mpv's OpenGL render context on that thread.
#include <jni.h>
#include <EGL/egl.h>
#include <mpv/client.h>
#include <mpv/render.h>
#include <mpv/render_gl.h>
#include <chrono>
#include <condition_variable>
#include <mutex>

#define FN(name) JNIEXPORT JNICALL Java_io_github_yuroyami_libmpv_canvas_MpvRenderNative_##name

namespace {

struct Renderer {
    mpv_render_context* rc = nullptr;
    std::mutex mutex;
    std::condition_variable updated;
    bool pending = false;
};

Renderer* get(jlong h) { return reinterpret_cast<Renderer*>(h); }

void throwRenderer(JNIEnv* env, const char* step) {
    jclass cls = env->FindClass("io/github/yuroyami/libmpv/canvas/MpvRendererException");
    if (cls) env->ThrowNew(cls, step);
}

// mpv calls it on its own threads, so it only wakes the Kotlin thread that waits in waitUpdate.
void onUpdate(void* ctx) {
    auto* r = static_cast<Renderer*>(ctx);
    { std::lock_guard<std::mutex> lock(r->mutex); r->pending = true; }
    r->updated.notify_one();
}

void* getProcAddress(void*, const char* name) { return reinterpret_cast<void*>(eglGetProcAddress(name)); }

} // namespace

extern "C" {

// Runs on the GL thread with the context current.
jlong FN(create)(JNIEnv* env, jobject, jlong mpvHandle) {
    auto* r = new Renderer();
    mpv_opengl_init_params glInit{};
    glInit.get_proc_address = getProcAddress;
    int advanced = 1;
    mpv_render_param params[] = {
        { MPV_RENDER_PARAM_API_TYPE, const_cast<char*>(MPV_RENDER_API_TYPE_OPENGL) },
        { MPV_RENDER_PARAM_OPENGL_INIT_PARAMS, &glInit },
        { MPV_RENDER_PARAM_ADVANCED_CONTROL, &advanced },
        { MPV_RENDER_PARAM_INVALID, nullptr },
    };
    int err = mpv_render_context_create(&r->rc, reinterpret_cast<mpv_handle*>(mpvHandle), params);
    if (err < 0) {
        delete r;
        throwRenderer(env, mpv_error_string(err));
        return 0;
    }
    mpv_render_context_set_update_callback(r->rc, onUpdate, r);
    return reinterpret_cast<jlong>(r);
}

// True when mpv asked for an update within timeoutMs, or wake() ran.
jboolean FN(waitUpdate)(JNIEnv*, jobject, jlong h, jint timeoutMs) {
    auto* r = get(h);
    std::unique_lock<std::mutex> lock(r->mutex);
    r->updated.wait_for(lock, std::chrono::milliseconds(timeoutMs), [r] { return r->pending; });
    bool woken = r->pending;
    r->pending = false;
    return woken ? JNI_TRUE : JNI_FALSE;
}

void FN(wake)(JNIEnv*, jobject, jlong h) { onUpdate(get(h)); }

// Runs on the GL thread.
jint FN(update)(JNIEnv*, jobject, jlong h) { return (jint) mpv_render_context_update(get(h)->rc); }

// Runs on the GL thread. The framebuffer is a window surface with its origin at the bottom left, so mpv flips.
void FN(render)(JNIEnv*, jobject, jlong h, jint framebuffer, jint width, jint height) {
    auto* r = get(h);
    mpv_opengl_fbo fbo{ (int) framebuffer, (int) width, (int) height, 0 };
    int flip = 1;
    mpv_render_param params[] = {
        { MPV_RENDER_PARAM_OPENGL_FBO, &fbo },
        { MPV_RENDER_PARAM_FLIP_Y, &flip },
        { MPV_RENDER_PARAM_INVALID, nullptr },
    };
    mpv_render_context_render(r->rc, params);
    mpv_render_context_report_swap(r->rc);
}

// Runs on the GL thread. render.h wants a render call for every MPV_RENDER_UPDATE_FRAME; this one draws nothing.
void FN(skip)(JNIEnv*, jobject, jlong h) {
    auto* r = get(h);
    int skip = 1;
    mpv_render_param params[] = {
        { MPV_RENDER_PARAM_SKIP_RENDERING, &skip },
        { MPV_RENDER_PARAM_INVALID, nullptr },
    };
    mpv_render_context_render(r->rc, params);
    mpv_render_context_report_swap(r->rc);
}

// Runs on the GL thread, after the thread that waits in waitUpdate has stopped.
void FN(destroy)(JNIEnv*, jobject, jlong h) {
    auto* r = get(h);
    mpv_render_context_set_update_callback(r->rc, nullptr, nullptr);
    mpv_render_context_free(r->rc);
    delete r;
}

} // extern "C"
