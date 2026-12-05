#!/bin/bash
# Usage: send.sh <run dir> <cmd>...   Each arg is one driver line ("sleep N" waits N ms on the reader thread).
# Prints the driver output produced while the commands ran; waits for the sum of the sleeps + WAIT (default 1) seconds.
R=$1; shift
[ -p "$R/emidriver.fifo" ] || { echo "no driver FIFO in $R: is a client with the driver running there?" >&2; exit 1; }
N=$(wc -l < "$R/emidriver.out")
MS=0; for c in "$@"; do [[ $c == sleep\ * ]] && MS=$((MS + ${c#sleep })); done
printf '%s\n' "$@" > "$R/emidriver.fifo"
sleep "$(echo "$MS/1000 + ${WAIT:-1}" | bc -l)"
tail -n +$((N+1)) "$R/emidriver.out"
