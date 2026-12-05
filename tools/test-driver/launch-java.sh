#!/bin/bash
# Usage: launch-java.sh <argv file captured from /proc/PID/cmdline> <working dir> <log> [extra program args...]
# Audio goes only to the gi_test null sink (refuses to start without it). For FML loaders, MOD_CLASSES mirrors -Dfml.modFolders.
T=$(cd "$(dirname "$0")" && pwd)
source "$T/audio-sink.sh"
ARGV=$1; WD=$2; LOG=$3; shift 3
mapfile -t CMD < "$ARGV"
MF=$(printf '%s\n' "${CMD[@]}" | sed -n 's/^-Dfml.modFolders=//p')
[ -n "$MF" ] && export MOD_CLASSES="$MF"
cd "$WD"
exec "${CMD[@]}" "$@" > "$LOG" 2>&1
