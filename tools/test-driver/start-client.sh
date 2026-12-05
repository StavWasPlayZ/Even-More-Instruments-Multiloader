#!/bin/bash
# Usage: start-client.sh [-w <workspace>] <argv file> <run dir> <log> [extra args]
# Opens the game without focus, silently on the given Hyprland workspace (9 by default; GI uses 8), then waits
# until its sound engine has started. On Omarchy, the workspace is switched to the dwindle layout first, so the
# game windows tile side by side. Refuses to start when the gi_test audio sink is missing.
T=$(cd "$(dirname "$0")" && pwd)
source "$T/audio-sink.sh" # checked here too, as launch-java.sh's refusal would only reach Hyprland
WS=9
if [ "$1" = "-w" ]; then
    WS=$2
    shift 2
fi
# Hyprland runs the command from its own working directory, so relative paths must be resolved here
ARGV=$(realpath -m "$1"); RUN=$(realpath -m "$2"); LOG=$(realpath -m "$3")

if grep -q -- '-Dfml\.' "$ARGV"; then # NeoForge (as GI's start-client.sh detects it)
    # Forge clients lost the audio device without the system OpenAL (GI's note), kept for NeoForge: when the argv lacks the flag,
    # launch a copy (kept in the run dir) with it added after the java executable
    AL=/usr/lib/libopenal.so.1
    if ! grep -q '^-Dorg\.lwjgl\.openal\.libname=' "$ARGV" && [ -e "$AL" ]; then
        mkdir -p "$RUN"
        { head -n 1 "$ARGV"; echo "-Dorg.lwjgl.openal.libname=$AL"; tail -n +2 "$ARGV"; } > "$RUN/emidriver-client.argv"
        ARGV=$RUN/emidriver-client.argv
    fi
    # FML's early loading window can fail its handoff under load and then raise a zenity dialog, which ignores
    # the workspace rule: turn it off in the run dir's config/fml.toml, changing only that key
    FML=$RUN/config/fml.toml
    mkdir -p "$RUN/config"
    if grep -q '^\s*earlyWindowControl\s*=' "$FML" 2>/dev/null; then
        sed -i 's/^\(\s*earlyWindowControl\s*=\s*\).*/\1false/' "$FML"
    elif [ -s "$FML" ]; then
        # top-level key: it must come before the file's first [table]
        sed -i '0,/^\s*\[/s//earlyWindowControl = false\n&/' "$FML"
        grep -q '^earlyWindowControl' "$FML" || echo 'earlyWindowControl = false' >> "$FML"
    else
        echo 'earlyWindowControl = false' > "$FML"
    fi
fi

# Set every time: Omarchy reports a workspace that doesn't exist yet as dwindle, then opens it in the default layout
if command -v omarchy >/dev/null; then
    hyprctl eval "o.workspace_mode({ workspace = \"$WS\", mode = \"dwindle\" })" >/dev/null
fi

RULES='no_initial_focus = true, suppress_event = "activate activatefocus fullscreen maximize"'
RULES="workspace = \"$WS silent\", $RULES"

: > "$LOG"
hyprctl eval "hl.exec_cmd(\"$T/launch-java.sh $ARGV $RUN $LOG ${*:4}\", { $RULES })"
for i in $(seq 1 40); do sleep 3; grep -q "Sound engine started" "$LOG" 2>/dev/null && break; done
sleep 2
