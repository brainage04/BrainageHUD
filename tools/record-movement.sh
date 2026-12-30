#!/usr/bin/env bash
# Run from the desired Gradle root. Never capture the user's display.
set -euo pipefail
if [[ $# -lt 2 ]]; then echo 'Usage: record-movement.sh OUTPUT COMMAND [ARGS...]' >&2; exit 2; fi
mkdir -p -- "$1"
BRAINAGEHUD_MOVEMENT_DIR=$(realpath -- "$1")
export BRAINAGEHUD_MOVEMENT_DIR BRAINAGEHUD_RECORD=1
shift
unset WAYLAND_DISPLAY
export SDL_VIDEO_DRIVER=x11 SDL_VIDEODRIVER=x11 ALSOFT_DRIVERS=null
xvfb-run -n 355 -a -s '-screen 0 1920x1080x24 -nolisten tcp' bash -seu -- "$@" <<'RECORD'
    # Decouple capture from short encoder stalls. Keep actual timestamps;
    # panel-film.py rejects missing frames rather than duplicating them.
    ffmpeg -nostdin -loglevel error -y -copyts -thread_queue_size 32 -f x11grab -framerate 20 -video_size 1920x1080 \
        -draw_mouse 0 -i "$DISPLAY" -an -fps_mode passthrough -c:v libx264rgb -threads 2 \
        -crf 0 -preset ultrafast "$BRAINAGEHUD_MOVEMENT_DIR/movement.mkv" &
    pid=$!
    finish() { kill -INT "$pid"; wait "$pid" || [[ $? == 255 ]]; }
    trap finish EXIT
    "$@" </dev/null
    kill -0 "$pid"
RECORD
[[ -s "$BRAINAGEHUD_MOVEMENT_DIR/events.tsv" && -s "$BRAINAGEHUD_MOVEMENT_DIR/movement.mkv" ]]
