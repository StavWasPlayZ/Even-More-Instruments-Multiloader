#!/bin/bash
# Usage: start-client.sh [-w <workspace>] <argv file> <run dir> <log> [extra args]
# Opens the game without focus, on the given Hyprland workspace (silently) or else the current one,
# then waits until its sound engine has started.
T=$(cd "$(dirname "$0")" && pwd)
WS=
if [ "$1" = "-w" ]; then
    WS=$2
    shift 2
fi
# Hyprland runs the command from its own working directory, so relative paths must be resolved here
ARGV=$(realpath -m "$1"); RUN=$(realpath -m "$2"); LOG=$(realpath -m "$3")

RULES='no_initial_focus = true, suppress_event = "activate activatefocus fullscreen maximize"'
[ -n "$WS" ] && RULES="workspace = \"$WS silent\", $RULES"

: > "$LOG"
hyprctl eval "hl.exec_cmd(\"$T/launch-java.sh $ARGV $RUN $LOG ${*:4}\", { $RULES })"
for i in $(seq 1 40); do sleep 3; grep -q "Sound engine started" "$LOG" 2>/dev/null && break; done
sleep 2
