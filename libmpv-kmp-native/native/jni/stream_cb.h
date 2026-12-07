#pragma once
#include <jni.h>
#include <mpv/client.h>

/* Called from JNI_OnLoad: caches the method ids of MpvStreamProvider and MpvStream. */
bool stream_cb_init(JavaVM *vm, JNIEnv *env);
/* mpv_stream_cb_add_ro with a Kotlin provider. Takes a global reference to it. */
int stream_cb_register(JNIEnv *env, mpv_handle *mpv, const char *protocol, jobject provider);

/*
 * Provider and stream lifetime. A core holds the providers registered through any of its handles, and the
 * cookie of every stream it opened. Closing a client keeps them, because the core may still open streams.
 * They are freed when the core terminates.
 */
void stream_cb_owner_created(mpv_handle *mpv);
void stream_cb_client_created(mpv_handle *parent, mpv_handle *client);
void stream_cb_owner_terminated(JNIEnv *env, mpv_handle *mpv);
void stream_cb_handle_destroyed(mpv_handle *mpv);
