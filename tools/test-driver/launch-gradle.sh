#!/bin/bash
# Usage: launch-gradle.sh <loader> <task> <logfile>   (run it through Hyprland exec to choose the window's workspace)
T=$(cd "$(dirname "$0")" && pwd); W=$(cd "$T/../.." && pwd)
cd $W
export JAVA_HOME=$HOME/.jdks/openjdk-23.0.2
export PIPEWIRE_NODE=emi_test
exec ./gradlew ":$1:$2" --console=plain > "$3" 2>&1
