// Plays 25 grey frames to a null output with the packed mpv library. Exits with 0 when the file ends without an error.
#include <mpv/client.h>
#include <mpv/render.h>
#include <mpv/render_gl.h>
#include <mpv/stream_cb.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static void check(int status, const char *what) {
    if (status >= 0) return;
    fprintf(stderr, "%s: %s\n", what, mpv_error_string(status));
    exit(1);
}

static char *append_hex(char *out, const char *bytes, size_t count) {
    for (size_t i = 0; i < count; i++) out += sprintf(out, "%02x", (unsigned char)bytes[i]);
    return out;
}

int main(void) {
    static char url[2 * 25 * 400 + 200];
    static char frame[6 + 16 * 16 * 3 / 2];
    const char *header = "YUV4MPEG2 W16 H16 F25:1 Ip A1:1 C420jpeg\n";
    memset(frame, 0x80, sizeof frame);
    memcpy(frame, "FRAME\n", 6);
    char *end = append_hex(url + sprintf(url, "hex://"), header, strlen(header));
    for (int i = 0; i < 25; i++) end = append_hex(end, frame, sizeof frame);

    mpv_handle *mpv = mpv_create();
    if (!mpv) return fprintf(stderr, "mpv_create failed\n"), 1;
    check(mpv_set_option_string(mpv, "vo", "null"), "vo");
    check(mpv_set_option_string(mpv, "ao", "null"), "ao");
    check(mpv_initialize(mpv), "mpv_initialize");
    const char *load[] = {"loadfile", url, NULL};
    check(mpv_command(mpv, load), "loadfile");
    int frames_configured = 0;
    for (;;) {
        mpv_event *event = mpv_wait_event(mpv, 30);
        if (event->event_id == MPV_EVENT_NONE) return fprintf(stderr, "no event for 30 seconds\n"), 1;
        if (event->event_id == MPV_EVENT_VIDEO_RECONFIG) frames_configured = 1;
        if (event->event_id != MPV_EVENT_END_FILE) continue;
        mpv_event_end_file *ended = event->data;
        check(ended->error, "playback");
        if (ended->reason != MPV_END_FILE_REASON_EOF) return fprintf(stderr, "ended with reason %d\n", ended->reason), 1;
        break;
    }
    if (!frames_configured) return fprintf(stderr, "no video output started\n"), 1;
    char *version = mpv_get_property_string(mpv, "mpv-version");
    printf("played with %s\n", version);
    mpv_free(version);
    mpv_terminate_destroy(mpv);
    return 0;
}
