/*
 * mpv's software render context, with an update flag that a thread can wait for. Plain C, because the
 * cinterop def of the Apple targets carries this file as its code section and the JNI library includes it.
 */
#ifndef MPV_KMP_RENDER_SW_H
#define MPV_KMP_RENDER_SW_H

#include <mpv/client.h>
#include <mpv/render.h>

#include <errno.h>
#include <pthread.h>
#include <stdint.h>
#include <stdlib.h>
#include <time.h>
#ifdef _WIN32
#include <malloc.h>
#endif

typedef struct mpv_kmp_sw_render {
    mpv_render_context *context;
    pthread_mutex_t mutex;
    pthread_cond_t updated;
    int pending;
    /* The frame of mpv_kmp_sw_render_scratch: 64-byte aligned, reused while the size stays. */
    void *scratch;
    size_t scratch_size;
} mpv_kmp_sw_render;

/* mpv's update callback: it runs on a thread of mpv and must not call mpv. */
static inline void mpv_kmp_sw_on_update(void *data) {
    mpv_kmp_sw_render *r = (mpv_kmp_sw_render *) data;
    pthread_mutex_lock(&r->mutex);
    r->pending = 1;
    pthread_cond_signal(&r->updated);
    pthread_mutex_unlock(&r->mutex);
}

/* A software render context on the core of mpv, or NULL with the mpv error code in error. */
static inline mpv_kmp_sw_render *mpv_kmp_sw_create(mpv_handle *mpv, int *error) {
    mpv_kmp_sw_render *r = (mpv_kmp_sw_render *) calloc(1, sizeof(mpv_kmp_sw_render));
    if (!r) {
        *error = MPV_ERROR_NOMEM;
        return NULL;
    }
    mpv_render_param params[] = {
        { MPV_RENDER_PARAM_API_TYPE, (void *) MPV_RENDER_API_TYPE_SW },
        { MPV_RENDER_PARAM_INVALID, NULL },
    };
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

/* Frees the context. No other call on it may run or follow. */
static inline void mpv_kmp_sw_free(mpv_kmp_sw_render *r) {
    mpv_render_context_set_update_callback(r->context, NULL, NULL);
    mpv_render_context_free(r->context);
    pthread_cond_destroy(&r->updated);
    pthread_mutex_destroy(&r->mutex);
    mpv_kmp_sw_free_scratch(r);
    free(r);
}

#endif
