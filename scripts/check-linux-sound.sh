#!/usr/bin/env bash
# Plays a tone with the unpacked dist/libmpv-<platform>.tar.gz through the ALSA plugin of a sound server, records what the
# server receives, and fails when the tone is not in it. The server runs with a null sink, so no sound card is needed.
#   scripts/check-linux-sound.sh linux-x64 pulse       needs pulseaudio pulseaudio-utils libasound2-plugins
#   scripts/check-linux-sound.sh linux-arm64 pipewire  needs pipewire pipewire-pulse pipewire-alsa wireplumber
#                                                      pulseaudio-utils dbus
# Ubuntu cannot install pulseaudio beside pipewire-alsa, so one machine tests one server. The files stay in a temporary folder.
set -euo pipefail
cd "$(dirname "$0")/.."

platform="${1:?platform, e.g. linux-x64}"
server="${2:?pulse or pipewire}"
# D-Bus joins the session services of PipeWire, so the script starts itself again inside a session of its own.
if [ "$server" = pipewire ] && [ -z "${SOUND_CHECK_SESSION:-}" ]; then
  exec env SOUND_CHECK_SESSION=1 dbus-run-session -- "$0" "$@"
fi

work="$(mktemp -d)"
echo "working in $work"
pids=()
# shellcheck disable=SC2329
stop() {
  for pid in "${pids[@]}"; do kill "$pid" 2> /dev/null || true; done
  wait
}
trap stop EXIT
start() { "$@" > "$work/$1.log" 2>&1 & pids+=($!); }

tar -xzf "dist/libmpv-$platform.tar.gz" -C "$work"
package="$work/libmpv-$platform"
cc verification/c/sound.c -I"$package/include" -L"$package/lib" -lmpv -Wl,-rpath,"$package/lib" -o "$work/sound"

# A folder of its own, so a sound server of the machine is neither used nor changed.
export HOME="$work/home" XDG_RUNTIME_DIR="$work/run"
unset PULSE_SERVER PIPEWIRE_REMOTE XDG_CONFIG_HOME XDG_STATE_HOME
mkdir -p "$HOME" "$XDG_RUNTIME_DIR"
chmod 700 "$XDG_RUNTIME_DIR"
printf 'pcm.!default { type %s }\nctl.!default { type %s }\n' "$server" "$server" > "$HOME/.asoundrc"

case "$server" in
  pulse)
    start pulseaudio -n --exit-idle-time=-1 --daemonize=no -L "module-null-sink sink_name=check" -L module-native-protocol-unix
    ;;
  pipewire)
    start pipewire
    sleep 1
    start wireplumber
    start pipewire-pulse
    ;;
  *) echo "unknown server $server" >&2; exit 2 ;;
esac
for _ in $(seq 40); do pactl info > /dev/null 2>&1 && break; sleep 0.5; done
pactl info > /dev/null || { cat "$work"/*.log >&2; exit 1; }
[ "$server" = pulse ] || pactl load-module module-null-sink sink_name=check > /dev/null
pactl set-default-sink check
sleep 1

# A tone of 440 Hz with a peak of 16000, three seconds long.
python3 - "$work/tone.wav" <<'P'
import math, struct, sys, wave
with wave.open(sys.argv[1], "wb") as out:
    out.setnchannels(2)
    out.setsampwidth(2)
    out.setframerate(48000)
    out.writeframes(b"".join(struct.pack("<hh", *[int(16000 * math.sin(2 * math.pi * 440 * i / 48000))] * 2) for i in range(144000)))
P
# Without the short latency, the recorder holds back the last two seconds.
parec --latency-msec=50 -d check.monitor --format=s16le --rate=48000 --channels=2 > "$work/recorded.raw" 2> "$work/parec.log" & pids+=($!)
sleep 2
timeout 60 "$work/sound" "$work/tone.wav"
sleep 2

python3 - "$work/recorded.raw" <<'P'
import struct, sys
data = open(sys.argv[1], "rb").read()
left = [sample[0] for sample in struct.iter_unpack("<hh", data[: len(data) // 4 * 4])]
peak = max(map(abs, left), default=0)
waves = sum(1 for a, b in zip(left, left[1:]) if a < 0 <= b)
print(f"the server received a peak of {peak} and {waves} waves")
# 440 waves a second for three seconds. The start and the end can lose a little.
if not 1200 <= waves <= 1400 or peak < 12000:
    sys.exit("the tone did not arrive")
P
