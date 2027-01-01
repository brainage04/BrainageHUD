#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
output=$(realpath -m "${1:?Supply a new directory for the four recordings}")
if [[ -e $output ]]; then echo "Choose a fresh output directory: $output" >&2; exit 2; fi
mkdir -p -- "$output"
shift
cd "$root"
record() {
    local folder=$1
    shift
    "$root/tools/record-movement.sh" "$output/$folder" ./gradlew --no-daemon --max-workers=2 "$@"
}
record 26.3 "$@" :fabric:runProductionClientGameTest
record neoforge "$@" :neoforge:runClientGameTest
(cd legacy/forge189 && record 1.8.9 runClientChecks)
(cd legacy/forge1710 && record 1.7.10 runClientChecks)
clients=(26.3 1.8.9 1.7.10 neoforge)
for dir in "${clients[@]}"; do
    for screen in editor settings waypoints; do
        [[ -s "$output/$dir/$screen.png" ]] || { echo "Missing $dir/$screen.png" >&2; exit 1; }
    done
done
python3 tools/panel-film.py "$output"
python3 tools/movement-film.py "$output" "${clients[@]}"
java -Djava.awt.headless=true tools/HudParity.java "$output" "${clients[@]}"
