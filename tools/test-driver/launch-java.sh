#!/bin/bash
# Usage: launch-java.sh <argv file captured from /proc/PID/cmdline> <working dir> <log> [extra program args...]
# Audio goes only to the emi_test null sink. For Forge (MDG legacy) MOD_CLASSES mirrors -Dfml.modFolders.
ARGV=$1; WD=$2; LOG=$3; shift 3
mapfile -t CMD < "$ARGV"
MF=$(printf '%s\n' "${CMD[@]}" | sed -n 's/^-Dfml.modFolders=//p')
[ -n "$MF" ] && export MOD_CLASSES="$MF"
cd "$WD"
export PIPEWIRE_NODE=emi_test
exec "${CMD[@]}" "$@" > "$LOG" 2>&1
