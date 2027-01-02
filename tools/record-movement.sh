#!/usr/bin/env bash
# Run from the desired Gradle root. Records on a dedicated 1920x1080 graphics-card display named by
# BRAINAGEHUD_DISPLAY / GTR_RECORDING_DISPLAY or /etc/gametest-recording-display; never the live desktop
# (:0). Only GitHub Actions CI, which has no GPU, keeps the Xvfb software path.
set -euo pipefail
if [[ $# -lt 2 ]]; then echo 'Usage: record-movement.sh OUTPUT COMMAND [ARGS...]' >&2; exit 2; fi
mkdir -p -- "$1"
BRAINAGEHUD_MOVEMENT_DIR=$(realpath -- "$1")
export BRAINAGEHUD_MOVEMENT_DIR BRAINAGEHUD_RECORD=1
shift
unset WAYLAND_DISPLAY
export SDL_VIDEO_DRIVER=x11 SDL_VIDEODRIVER=x11 ALSOFT_DRIVERS=null

display="${BRAINAGEHUD_DISPLAY:-${GTR_RECORDING_DISPLAY:-}}"
expected_renderer=""
if [[ -z "$display" && -f "${GAMETEST_RECORDING_DISPLAY_FILE:-/etc/gametest-recording-display}" ]]; then
	read -r display expected_renderer < "${GAMETEST_RECORDING_DISPLAY_FILE:-/etc/gametest-recording-display}"
fi
run=()
if [[ -n "$display" ]]; then
	display="${display%.0}"
	if [[ "$display" == ":0" ]]; then
		echo "record-movement: refusing display :0 (the live desktop); use a dedicated graphics-card display such as :1" >&2
		exit 1
	fi
	command -v xdpyinfo >/dev/null || { echo "record-movement: xdpyinfo is required to check display $display" >&2; exit 1; }
	info=$(xdpyinfo -display "$display" 2>&1) || { echo "record-movement: the recording display $display does not answer: $info" >&2; exit 1; }
	dimensions=$(sed -n 's/^  dimensions: *\([0-9]*x[0-9]*\) pixels.*/\1/p' <<<"$info" | head -1)
	[[ "$dimensions" == 1920x1080 ]] || { echo "record-movement: the recording display $display is ${dimensions:-unknown}, not 1920x1080; a dedicated 1920x1080 graphics-card display is required" >&2; exit 1; }
	exec 8>"/tmp/.gtr-recording-display-${display#:}.lock"
	flock -n 8 || { echo "record-movement: the recording display $display is already recording" >&2; exit 1; }
	if command -v glxinfo >/dev/null 2>&1; then
		renderer=$(DISPLAY="$display" glxinfo -B 2>/dev/null | sed -n 's/^[[:space:]]*OpenGL renderer string:[[:space:]]*//p' | head -1)
		[[ -n "$renderer" ]] || { echo "record-movement: the recording display $display has no OpenGL renderer" >&2; exit 1; }
		if grep -qiE 'llvmpipe|lavapipe|mesa offscreen|softpipe|swrast|swiftshader|software rasterizer|microsoft basic render' <<<"$renderer"; then
			echo "record-movement: the recording display $display draws with $renderer (software); use a graphics-card display" >&2
			exit 1
		fi
		if [[ -n "$expected_renderer" && "$renderer" != *"$expected_renderer"* ]]; then
			echo "record-movement: the recording display $display draws with $renderer instead of $expected_renderer" >&2
			exit 1
		fi
		echo "record-movement: renderer on $display: $renderer" >&2
	fi
	unset LIBGL_ALWAYS_SOFTWARE GALLIUM_DRIVER MESA_LOADER_DRIVER_OVERRIDE LIBGL_DRIVERS_PATH LP_NUM_THREADS __GLX_VENDOR_LIBRARY_NAME
	export DISPLAY="$display"
	run=(bash -seu -- "$@")
elif [[ "${CI:-}" == "true" ]]; then
	echo "record-movement: CI has no graphics card; recording under Xvfb with software OpenGL (CI-only)" >&2
	run=(xvfb-run -n 355 -a -s '-screen 0 1920x1080x24 -nolisten tcp' bash -seu -- "$@")
else
	echo "record-movement: a graphics-card display is required: set BRAINAGEHUD_DISPLAY=:1 or GTR_RECORDING_DISPLAY=:1 (or write '<display> [renderer]' to /etc/gametest-recording-display). There is no Xvfb or software fallback outside CI." >&2
	exit 1
fi
"${run[@]}" <<'RECORD'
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
