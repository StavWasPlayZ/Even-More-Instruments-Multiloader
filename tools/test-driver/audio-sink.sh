#!/bin/bash
# Sourced by the client launchers: game audio goes only to the gi_test null sink (shared with GI's driver), never
# the speakers. Without the sink the launcher refuses to start instead of falling back to the default output.
if ! pactl list short sinks 2>/dev/null | awk '{print $2}' | grep -qx gi_test; then
    echo "audio sink gi_test missing, not launching the client; create it with:" \
        "pactl load-module module-null-sink sink_name=gi_test" >&2
    exit 1
fi
export PULSE_SINK=gi_test PIPEWIRE_NODE=gi_test
