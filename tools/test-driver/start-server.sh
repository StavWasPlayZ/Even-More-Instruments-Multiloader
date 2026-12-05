#!/bin/bash
# Usage: start-server.sh <fabric|forge> <server dir> <log>
#        start-server.sh --capture <fabric|forge>
# Starts a dev dedicated server with nogui in <server dir>, in the background, and waits until it is up.
# Console commands go through <server dir>/console.fifo (echo stop > <server dir>/console.fifo); the PID is in
# <server dir>/server.pid. The java command comes from build/<loader>-server.argv, captured from a Gradle
# runServer the first time (or with --capture after the build changed), like the client's argv.
# Forge: sets advertiseDedicatedServerToLan=false, without which the dev server crashes in LanServerPinger.
set -e
T=$(cd "$(dirname "$0")" && pwd); W=$(cd "$T/../.." && pwd)

# Starts Gradle's runServer headless (no GUI window even without nogui), copies the java command line
# as soon as the process exists and kills it before it reaches the game
capture() {
    local L=$1 A=$T/build/$1-server.argv MARK PID=
    case $L in
        fabric) MARK='-Dfabric.dli.env=server' ;;
        forge) MARK='serverRunProgramArgs.txt' ;;
    esac
    mkdir -p "$T/build"
    echo "capturing the $L server command from Gradle's runServer..." >&2
    (cd "$W" && JAVA_HOME=$HOME/.jdks/openjdk-23.0.2 JAVA_TOOL_OPTIONS=-Djava.awt.headless=true \
        exec ./gradlew ":$L:runServer" --console=plain < /dev/null > "$T/build/$L-server-capture.log" 2>&1) &
    local G=$!
    for _ in $(seq 1 3000); do
        for p in $(pgrep -f -- "$MARK"); do
            # this checkout's server, not another checkout's
            if tr '\0' '\n' < /proc/$p/cmdline 2>/dev/null | grep -qF -- "$W/$L/"; then
                PID=$p; break 2
            fi
        done
        kill -0 $G 2>/dev/null || break
        sleep 0.1
    done
    if [ -z "$PID" ]; then
        echo "no $L server process appeared; see $T/build/$L-server-capture.log" >&2
        exit 1
    fi
    # the argv without the nogui Gradle may add: start() appends exactly one
    tr '\0' '\n' < /proc/$PID/cmdline | grep -vx nogui > "$A"
    kill -9 $PID 2>/dev/null || true
    wait $G 2>/dev/null || true
    echo "captured $A" >&2
}

if [ "$1" = "--capture" ]; then
    capture "$2"
    exit 0
fi

L=$1
[ "$L" = fabric ] || [ "$L" = forge ] || { echo "usage: start-server.sh <fabric|forge> <server dir> <log>" >&2; exit 2; }
DIR=$(realpath -m "$2"); LOG=$(realpath -m "$3")
A=$T/build/$L-server.argv
[ -s "$A" ] || capture "$L"
mkdir -p "$DIR"

if [ -f "$DIR/server.pid" ] && kill -0 "$(cat "$DIR/server.pid")" 2>/dev/null; then
    echo "a server is already running in $DIR (PID $(cat "$DIR/server.pid"))" >&2
    exit 1
fi
[ -f "$DIR/eula.txt" ] || echo "eula=true" > "$DIR/eula.txt" # dev server; the run dirs' eula.txt says the same

if [ "$L" = forge ]; then
    # New worlds copy defaultconfigs/forge-server.toml into <world>/serverconfig; an existing world's is edited
    LEVEL=$(sed -n 's/^level-name=//p' "$DIR/server.properties" 2>/dev/null || true); LEVEL=${LEVEL:-world}
    for F in "$DIR/defaultconfigs/forge-server.toml" "$DIR/$LEVEL/serverconfig/forge-server.toml"; do
        if [ -f "$F" ]; then
            grep -q 'advertiseDedicatedServerToLan' "$F" \
                || { echo "$F has no advertiseDedicatedServerToLan: add it under [server]" >&2; exit 1; }
            sed -i 's/^\(\s*advertiseDedicatedServerToLan\s*=\s*\).*/\1false/' "$F"
        elif [ "$F" = "$DIR/defaultconfigs/forge-server.toml" ]; then
            mkdir -p "$DIR/defaultconfigs"
            printf '[server]\n\tadvertiseDedicatedServerToLan = false\n' > "$F"
        fi
    done
fi

mapfile -t CMD < "$A"
MF=$(printf '%s\n' "${CMD[@]}" | sed -n 's/^-Dfml.modFolders=//p')
[ -n "$MF" ] && export MOD_CLASSES="$MF" # MDG legacy reads the mod folders from here too

[ -p "$DIR/console.fifo" ] || { rm -f "$DIR/console.fifo"; mkfifo "$DIR/console.fifo"; }
: > "$LOG"
cd "$DIR"
# fd 3 keeps the FIFO open for writing, so the server's stdin never sees EOF between commands
setsid bash -c 'exec 3<>console.fifo; exec "$@" nogui < console.fifo > "$0" 2>&1' "$LOG" "${CMD[@]}" &
echo $! > "$DIR/server.pid"

for _ in $(seq 1 120); do
    sleep 2
    if grep -q 'Done (' "$LOG"; then
        echo "server up (PID $(cat "$DIR/server.pid")): $(grep -o 'Done ([^)]*)' "$LOG" | head -1)"
        exit 0
    fi
    if ! kill -0 "$(cat "$DIR/server.pid")" 2>/dev/null; then
        echo "server exited; see $LOG" >&2
        exit 1
    fi
done
echo "server not up after 4 minutes; see $LOG" >&2
exit 1
