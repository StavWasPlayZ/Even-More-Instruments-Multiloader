#!/bin/bash
# Usage: fixture-w.sh <run dir> [world name]
# Sets up Fixture W of docs/IN_GAME_TESTS.md on a running client from the title screen: creates the creative
# superflat world (cheats on) on first use, or loads it, then resets the test area and places looper L.
T=$(cd "$(dirname "$0")" && pwd); R=$1; NAME=${2:-EMI Test}
OUT=$("$T/send.sh" "$R" "newworld $NAME")
if grep -q '] ERR ' <<< "$OUT"; then
    echo "$OUT" >&2
    exit 1
fi
for i in $(seq 1 60); do
    WAIT=1 "$T/send.sh" "$R" "pos" | grep -q '] pos (' && break
    [ "$i" = 60 ] && { echo "world did not load" >&2; exit 1; }
done
"$T/send.sh" "$R" \
    "cmd gamerule doDaylightCycle false" "cmd gamerule doMobSpawning false" "cmd gamerule doWeatherCycle false" \
    "cmd kill @e[type=!player]" "cmd fill -8 -60 -8 8 -55 8 air" "cmd clear @s" \
    "cmd tp @s 0.5 -60 4.5 180 0" "cmd setblock 0 -60 0 evenmoreinstruments:looper[facing=south]" > /dev/null
# Right after a world's first load the server can take a few seconds to run them
for i in $(seq 1 20); do
    OUT=$(WAIT=1 "$T/send.sh" "$R" "pos" "bstate 0 -60 0")
    grep -q 'evenmoreinstruments:looper' <<< "$OUT" && grep -q 'pos (0.5, -60.0, 4.5)' <<< "$OUT" && break
    [ "$i" = 20 ] && { echo "$OUT"; echo "fixture not in place" >&2; exit 1; }
done
echo "$OUT"
