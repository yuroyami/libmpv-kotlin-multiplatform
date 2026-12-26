// Plays the file of the first argument through ALSA with the packed mpv library. Exits with 0 when it played to the end.
#include <mpv/client.h>
#include <stdio.h>
#include <string.h>

int main(int argc, char **argv) {
    if (argc != 2) return fprintf(stderr, "usage: sound FILE\n"), 2;
    mpv_handle *mpv = mpv_create();
    if (!mpv) return fprintf(stderr, "mpv_create failed\n"), 1;
    mpv_set_option_string(mpv, "vo", "null");
    mpv_set_option_string(mpv, "ao", "alsa");
    mpv_request_log_messages(mpv, "warn");
    if (mpv_initialize(mpv) < 0) return fprintf(stderr, "mpv_initialize failed\n"), 1;
    const char *load[] = {"loadfile", argv[1], NULL};
    if (mpv_command(mpv, load) < 0) return fprintf(stderr, "loadfile failed\n"), 1;
    int played = 0;
    for (;;) {
        mpv_event *event = mpv_wait_event(mpv, 30);
        if (event->event_id == MPV_EVENT_NONE) return fprintf(stderr, "no event for 30 seconds\n"), 1;
        if (event->event_id == MPV_EVENT_LOG_MESSAGE) {
            mpv_event_log_message *message = event->data;
            fprintf(stderr, "[%s] %s", message->prefix, message->text);
        }
        if (event->event_id == MPV_EVENT_AUDIO_RECONFIG) {
            char *output = mpv_get_property_string(mpv, "current-ao");
            if (output && strcmp(output, "alsa") == 0) played = 1;
            mpv_free(output);
        }
        if (event->event_id != MPV_EVENT_END_FILE) continue;
        mpv_event_end_file *ended = event->data;
        if (ended->reason != MPV_END_FILE_REASON_EOF) return fprintf(stderr, "playback: %s\n", mpv_error_string(ended->error)), 1;
        break;
    }
    // The plugin of the sound server unloads here, beside the static alsa-lib of mpv.
    mpv_terminate_destroy(mpv);
    if (!played) return fprintf(stderr, "the ALSA output never started\n"), 1;
    puts("played to the end");
    return 0;
}
