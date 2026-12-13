#!/usr/bin/env bash
# Records one README flow and turns it into a palette GIF.
#
# Usage: record.sh <flow.yaml> <out.gif> [<start> [<length> [<speed>]]]
#   start   seconds to drop from the head (Maestro's driver start-up)
#   length  seconds to keep after the start
#   speed   playback speed factor (1.4 plays 1.4x faster)
#
# DEVICE selects the adb serial; it defaults to emulator-5554.
set -euo pipefail

flow=${1:?usage: record.sh <flow.yaml> <out.gif> [start [length [speed]]]}
out=${2:?usage: record.sh <flow.yaml> <out.gif> [start [length [speed]]]}
start=${3:-0}
length=${4:-20}
speed=${5:-1.4}
device=${DEVICE:-emulator-5554}
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../../.." && pwd)"

if [[ ! -f $flow ]]; then
    echo "no such flow: $flow" >&2
    exit 1
fi
command -v ffmpeg >/dev/null 2>&1 || {
    echo "ffmpeg is required to build the GIF" >&2
    exit 1
}

# The pinned CLI, so a capture uses the same Maestro the E2E lane does.
if ! command -v maestro >/dev/null 2>&1; then
    PATH="$("$root"/scripts/maestro-install):$PATH"
fi

video=/sdcard/readme-$(basename "${flow%.yaml}").mp4

adb -s "$device" shell rm -f "$video"
adb -s "$device" shell screenrecord --time-limit 180 --size 720x1600 \
    --bit-rate 5M "$video" &
recorder=$!

# Let the recorder take its first frames before the flow begins.
sleep 1
maestro --device "$device" test "$flow"
sleep 2

# The device's screenrecord finalises the file when it receives SIGINT.
adb -s "$device" shell pkill -INT screenrecord 2>/dev/null || true
wait "$recorder" 2>/dev/null || true

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
adb -s "$device" pull "$video" "$tmp/raw.mp4" >/dev/null

ffmpeg -v error -ss "$start" -t "$length" -i "$tmp/raw.mp4" \
    -vf "setpts=PTS/$speed,fps=12,scale=400:-2:flags=lanczos,split[a][b];[a]palettegen=max_colors=160:stats_mode=diff[p];[b][p]paletteuse=dither=bayer:bayer_scale=3" \
    -loop 0 "$out"

echo "$out"
