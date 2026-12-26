/*
 * mpv's render context, with an update flag that a thread can wait for. It draws into memory (mpv_kmp_sw_create) or
 * into an OpenGL framebuffer (mpv_kmp_gl_create). Plain C, because the cinterop def of the native targets carries this
 * file as its code section and the JNI library includes it.
 */
#ifndef MPV_KMP_RENDER_SW_H
#define MPV_KMP_RENDER_SW_H

#include <mpv/client.h>
#include <mpv/render.h>
#include <mpv/render_gl.h>

#include <errno.h>
#include <pthread.h>
#include <stdint.h>
#include <stdlib.h>
#include <time.h>
#ifdef _WIN32
#include <malloc.h>
#include <windows.h>
#else
#include <dlfcn.h>
#endif
#ifdef __APPLE__
#include <TargetConditionals.h>
#include <objc/message.h>
#include <objc/runtime.h>
#endif

typedef struct mpv_kmp_sw_render {
    mpv_render_context *context;
    pthread_mutex_t mutex;
    pthread_cond_t updated;
    int pending;
    /* The frame of mpv_kmp_sw_render_scratch: 64-byte aligned, reused while the size stays. */
    void *scratch;
    size_t scratch_size;
    /* The OpenGL context that was current in mpv_kmp_gl_create, or NULL for a software context. */
    void *gl_context;
} mpv_kmp_sw_render;

/* mpv's update callback: it runs on a thread of mpv and must not call mpv. */
static inline void mpv_kmp_sw_on_update(void *data) {
    mpv_kmp_sw_render *r = (mpv_kmp_sw_render *) data;
    pthread_mutex_lock(&r->mutex);
    r->pending = 1;
    pthread_cond_signal(&r->updated);
    pthread_mutex_unlock(&r->mutex);
}

static inline mpv_kmp_sw_render *mpv_kmp_render_create(mpv_handle *mpv, mpv_render_param *params, int *error) {
    mpv_kmp_sw_render *r = (mpv_kmp_sw_render *) calloc(1, sizeof(mpv_kmp_sw_render));
    if (!r) {
        *error = MPV_ERROR_NOMEM;
        return NULL;
    }
    int err = mpv_render_context_create(&r->context, mpv, params);
    if (err < 0) {
        free(r);
        *error = err;
        return NULL;
    }
    pthread_mutex_init(&r->mutex, NULL);
    pthread_cond_init(&r->updated, NULL);
    mpv_render_context_set_update_callback(r->context, mpv_kmp_sw_on_update, r);
    *error = 0;
    return r;
}

/* A software render context on the core of mpv, or NULL with the mpv error code in error. */
static inline mpv_kmp_sw_render *mpv_kmp_sw_create(mpv_handle *mpv, int *error) {
    mpv_render_param params[] = {
        { MPV_RENDER_PARAM_API_TYPE, (void *) MPV_RENDER_API_TYPE_SW },
        { MPV_RENDER_PARAM_INVALID, NULL },
    };
    return mpv_kmp_render_create(mpv, params, error);
}

/* A function of a system library that is loaded once and never closed, or NULL. */
static inline void *mpv_kmp_library_symbol(const char *library, const char *name) {
#ifdef _WIN32
    HMODULE handle = LoadLibraryA(library);
    return handle ? (void *) GetProcAddress(handle, name) : NULL;
#else
    void *handle = dlopen(library, RTLD_LAZY | RTLD_LOCAL);
    return handle ? dlsym(handle, name) : NULL;
#endif
}

#if defined(__APPLE__) && TARGET_OS_OSX
#define MPV_KMP_GL_LIBRARY "/System/Library/Frameworks/OpenGL.framework/OpenGL"
#elif defined(__APPLE__)
#define MPV_KMP_GL_LIBRARY "/System/Library/Frameworks/OpenGLES.framework/OpenGLES"
#endif

typedef void *(*mpv_kmp_current_fn)(void);
typedef void *(*mpv_kmp_lookup_fn)(const char *name);

/* The OpenGL context that is current on this thread, or NULL. No GL library is linked, so an app without GL loads none. */
static inline void *mpv_kmp_gl_current(void) {
#if defined(__APPLE__) && TARGET_OS_OSX
    mpv_kmp_current_fn current = (mpv_kmp_current_fn) mpv_kmp_library_symbol(MPV_KMP_GL_LIBRARY, "CGLGetCurrentContext");
    return current ? current() : NULL;
#elif defined(__APPLE__)
    if (!mpv_kmp_library_symbol(MPV_KMP_GL_LIBRARY, "glGetString")) return NULL;
    Class eagl = objc_getClass("EAGLContext");
    return eagl ? ((void *(*)(Class, SEL)) objc_msgSend)(eagl, sel_registerName("currentContext")) : NULL;
#elif defined(_WIN32)
    mpv_kmp_current_fn current = (mpv_kmp_current_fn) mpv_kmp_library_symbol("opengl32.dll", "wglGetCurrentContext");
    return current ? current() : NULL;
#elif defined(__ANDROID__)
    mpv_kmp_current_fn current = (mpv_kmp_current_fn) mpv_kmp_library_symbol("libEGL.so", "eglGetCurrentContext");
    return current ? current() : NULL;
#else
    mpv_kmp_current_fn current = (mpv_kmp_current_fn) mpv_kmp_library_symbol("libGL.so.1", "glXGetCurrentContext");
    void *context = current ? current() : NULL;
    if (context) return context;
    current = (mpv_kmp_current_fn) mpv_kmp_library_symbol("libEGL.so.1", "eglGetCurrentContext");
    return current ? current() : NULL;
#endif
}

/* mpv's lookup of a GL function by name. It runs in mpv_kmp_gl_create only, with the context current. */
static inline void *mpv_kmp_gl_lookup(void *data, const char *name) {
    (void) data;
#if defined(__APPLE__)
    return mpv_kmp_library_symbol(MPV_KMP_GL_LIBRARY, name);
#elif defined(_WIN32)
    mpv_kmp_lookup_fn lookup = (mpv_kmp_lookup_fn) mpv_kmp_library_symbol("opengl32.dll", "wglGetProcAddress");
    void *found = lookup ? lookup(name) : NULL;
    /* Some drivers answer 1, 2, 3 or -1 for a name they do not know. The functions of OpenGL 1.1 are in the DLL only. */
    if ((intptr_t) found >= -1 && (intptr_t) found <= 3) found = mpv_kmp_library_symbol("opengl32.dll", name);
    return found;
#elif defined(__ANDROID__)
    mpv_kmp_lookup_fn lookup = (mpv_kmp_lookup_fn) mpv_kmp_library_symbol("libEGL.so", "eglGetProcAddress");
    return lookup ? lookup(name) : NULL;
#else
    mpv_kmp_current_fn glx = (mpv_kmp_current_fn) mpv_kmp_library_symbol("libGL.so.1", "glXGetCurrentContext");
    mpv_kmp_lookup_fn lookup = glx && glx()
        ? (mpv_kmp_lookup_fn) mpv_kmp_library_symbol("libGL.so.1", "glXGetProcAddressARB")
        : (mpv_kmp_lookup_fn) mpv_kmp_library_symbol("libEGL.so.1", "eglGetProcAddress");
    return lookup ? lookup(name) : NULL;
#endif
}

/*
 * An OpenGL render context for the GL context that is current on this thread, or NULL with the mpv error code in error.
 * MPV_RENDER_PARAM_ADVANCED_CONTROL stays off, so mpv never waits for the render thread.
 */
static inline mpv_kmp_sw_render *mpv_kmp_gl_create(mpv_handle *mpv, int *error) {
    void *current = mpv_kmp_gl_current();
    if (!current) {
        *error = MPV_ERROR_UNSUPPORTED;
        return NULL;
    }
    mpv_opengl_init_params init = { mpv_kmp_gl_lookup, NULL };
    mpv_render_param params[] = {
        { MPV_RENDER_PARAM_API_TYPE, (void *) MPV_RENDER_API_TYPE_OPENGL },
        { MPV_RENDER_PARAM_OPENGL_INIT_PARAMS, &init },
        { MPV_RENDER_PARAM_INVALID, NULL },
    };
    mpv_kmp_sw_render *r = mpv_kmp_render_create(mpv, params, error);
    if (r) r->gl_context = current;
    return r;
}

/*
 * Draws the current frame into a framebuffer of the GL context. It waits for the display time of the frame. flip is 1
 * when the origin of the framebuffer is its lower left corner, as in OpenGL.
 */
static inline int mpv_kmp_gl_render(mpv_kmp_sw_render *r, int framebuffer, int width, int height, int flip) {
    if (!r->gl_context || mpv_kmp_gl_current() != r->gl_context) return MPV_ERROR_UNSUPPORTED;
    mpv_opengl_fbo target = { framebuffer, width, height, 0 };
    mpv_render_param params[] = {
        { MPV_RENDER_PARAM_OPENGL_FBO, &target },
        { MPV_RENDER_PARAM_FLIP_Y, &flip },
        { MPV_RENDER_PARAM_INVALID, NULL },
    };
    return mpv_render_context_render(r->context, params);
}

/* Sets the update flag, so a waiting thread returns at once. */
static inline void mpv_kmp_sw_wake(mpv_kmp_sw_render *r) { mpv_kmp_sw_on_update(r); }

/*
 * Waits up to timeout_ms for the update flag, clears it, and returns what mpv_render_context_update()
 * answers then. Returns 0 when the time ran out.
 */
static inline uint64_t mpv_kmp_sw_wait(mpv_kmp_sw_render *r, int timeout_ms) {
    pthread_mutex_lock(&r->mutex);
    if (!r->pending && timeout_ms > 0) {
        struct timespec until;
        clock_gettime(CLOCK_REALTIME, &until);
        until.tv_sec += timeout_ms / 1000;
        until.tv_nsec += (long) (timeout_ms % 1000) * 1000000L;
        if (until.tv_nsec >= 1000000000L) {
            until.tv_sec += 1;
            until.tv_nsec -= 1000000000L;
        }
        while (!r->pending) {
            if (pthread_cond_timedwait(&r->updated, &r->mutex, &until) == ETIMEDOUT) break;
        }
    }
    int pending = r->pending;
    r->pending = 0;
    pthread_mutex_unlock(&r->mutex);
    return pending ? mpv_render_context_update(r->context) : 0;
}

/*
 * Renders the current frame into pixels: width by height pixels in format, with rows stride bytes apart.
 * It returns at once and does not wait for the display time of the frame, so the caller can hold pixels.
 */
static inline int mpv_kmp_sw_render_frame(mpv_kmp_sw_render *r, int width, int height, const char *format,
                                          void *pixels, size_t stride) {
    int size[2] = { width, height };
    int block = 0;
    mpv_render_param params[] = {
        { MPV_RENDER_PARAM_BLOCK_FOR_TARGET_TIME, &block },
        { MPV_RENDER_PARAM_SW_SIZE, size },
        { MPV_RENDER_PARAM_SW_FORMAT, (void *) format },
        { MPV_RENDER_PARAM_SW_STRIDE, &stride },
        { MPV_RENDER_PARAM_SW_POINTER, pixels },
        { MPV_RENDER_PARAM_INVALID, NULL },
    };
    return mpv_render_context_render(r->context, params);
}

static inline void mpv_kmp_sw_free_scratch(mpv_kmp_sw_render *r) {
#ifdef _WIN32
    _aligned_free(r->scratch);
#else
    free(r->scratch);
#endif
    r->scratch = NULL;
    r->scratch_size = 0;
}

/*
 * Renders the current frame into memory that the context owns, aligned to 64 bytes as render.h asks.
 * On success *pixels points at the frame and *stride holds its row stride. The memory stays valid until the
 * next render or the free. The JNI library copies from it, so no array stays pinned while mpv renders.
 */
static inline int mpv_kmp_sw_render_scratch(mpv_kmp_sw_render *r, int width, int height, const char *format,
                                            void **pixels, size_t *stride) {
    size_t row = ((size_t) width * 4 + 63) & ~(size_t) 63;
    size_t need = row * (size_t) height;
    if (r->scratch_size < need) {
        mpv_kmp_sw_free_scratch(r);
#ifdef _WIN32
        r->scratch = _aligned_malloc(need, 64);
#else
        if (posix_memalign(&r->scratch, 64, need) != 0) r->scratch = NULL;
#endif
        if (!r->scratch) return MPV_ERROR_NOMEM;
        r->scratch_size = need;
    }
    *pixels = r->scratch;
    *stride = row;
    return mpv_kmp_sw_render_frame(r, width, height, format, r->scratch, row);
}

/* Takes the current frame without drawing it. render.h asks for a render call for every new frame. */
static inline int mpv_kmp_sw_skip(mpv_kmp_sw_render *r) {
    int skip = 1;
    mpv_render_param params[] = {
        { MPV_RENDER_PARAM_SKIP_RENDERING, &skip },
        { MPV_RENDER_PARAM_INVALID, NULL },
    };
    return mpv_render_context_render(r->context, params);
}

static inline void mpv_kmp_sw_report_swap(mpv_kmp_sw_render *r) { mpv_render_context_report_swap(r->context); }

/*
 * Frees an OpenGL render context on a thread that has no context of the app. mpv's GL calls then delete nothing of
 * another context. The GL objects of mpv go with their own context.
 */
static inline void *mpv_kmp_gl_free_elsewhere(void *context) {
#if defined(__APPLE__) && TARGET_OS_OSX
    /* macOS crashes on a GL call without a context, so an empty one takes the calls. */
    typedef int (*choose_fn)(const int *, void **, int *);
    typedef int (*create_fn)(void *, void *, void **);
    typedef int (*context_fn)(void *);
    choose_fn choose = (choose_fn) mpv_kmp_library_symbol(MPV_KMP_GL_LIBRARY, "CGLChoosePixelFormat");
    create_fn create = (create_fn) mpv_kmp_library_symbol(MPV_KMP_GL_LIBRARY, "CGLCreateContext");
    context_fn set_current = (context_fn) mpv_kmp_library_symbol(MPV_KMP_GL_LIBRARY, "CGLSetCurrentContext");
    context_fn destroy = (context_fn) mpv_kmp_library_symbol(MPV_KMP_GL_LIBRARY, "CGLDestroyContext");
    context_fn destroy_format = (context_fn) mpv_kmp_library_symbol(MPV_KMP_GL_LIBRARY, "CGLDestroyPixelFormat");
    /* kCGLPFAOpenGLProfile with the 3.2 core profile, whose functions include all that mpv looked up. */
    const int attributes[] = { 99, 0x3200, 0 };
    void *format = NULL, *empty = NULL;
    int count = 0;
    choose(attributes, &format, &count);
    create(format, NULL, &empty);
    set_current(empty);
    mpv_render_context_free((mpv_render_context *) context);
    set_current(NULL);
    destroy(empty);
    destroy_format(format);
#else
    mpv_render_context_free((mpv_render_context *) context);
#endif
    return NULL;
}

/* Frees the context. No other call on it may run or follow. */
static inline void mpv_kmp_sw_free(mpv_kmp_sw_render *r) {
    mpv_render_context_set_update_callback(r->context, NULL, NULL);
    pthread_t thread;
    if (r->gl_context && mpv_kmp_gl_current() != r->gl_context
        && pthread_create(&thread, NULL, mpv_kmp_gl_free_elsewhere, r->context) == 0) {
        pthread_join(thread, NULL);
    } else {
        mpv_render_context_free(r->context);
    }
    pthread_cond_destroy(&r->updated);
    pthread_mutex_destroy(&r->mutex);
    mpv_kmp_sw_free_scratch(r);
    free(r);
}

/*
 * Calls for the shared Kotlin/Native code. Kotlin sees one signature on every platform, so these hide pthread_mutex_t, which
 * has another name on Windows, and unsigned long, which has 32 bits there.
 */
static inline void *mpv_kmp_mutex_create(void) {
    pthread_mutex_t *mutex = (pthread_mutex_t *) malloc(sizeof(pthread_mutex_t));
    if (mutex) pthread_mutex_init(mutex, NULL);
    return mutex;
}

static inline void mpv_kmp_mutex_lock(void *mutex) { pthread_mutex_lock((pthread_mutex_t *) mutex); }

static inline void mpv_kmp_mutex_unlock(void *mutex) { pthread_mutex_unlock((pthread_mutex_t *) mutex); }

static inline void mpv_kmp_mutex_free(void *mutex) {
    pthread_mutex_destroy((pthread_mutex_t *) mutex);
    free(mutex);
}

static inline int64_t mpv_kmp_client_api_version(void) { return (int64_t) mpv_client_api_version(); }

#endif
