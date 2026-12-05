#!/bin/bash
# Builds the test-driver jars from the classpaths dumped by dump.init.gradle and installs them in the run dirs.
# GI's driver (gidriver.Driver) is compiled in from the GI repo: GI_DIR, default ../Genshin-Instruments-Multiloader.
set -e
T=$(cd "$(dirname "$0")" && pwd); W=$(cd "$T/../.." && pwd)
GI=${GI_DIR:-$W/../Genshin-Instruments-Multiloader}/tools/test-driver
[ -f "$GI/core/gidriver/Driver.java" ] || { echo "GI's driver not found at $GI (set GI_DIR)" >&2; exit 1; }
J=$HOME/.jdks/openjdk-23.0.2/bin
cd "$T"
rm -rf build/cls && mkdir -p build/cls/fabric build/cls/forge
$J/javac --release 17 -nowarn -d build/cls/fabric -cp "$(cat build/dump/fabric-compile.cp)" "$GI"/core/gidriver/*.java core/emidriver/*.java fabric/emidriver/*.java
$J/javac --release 17 -nowarn -d build/cls/forge -cp "$(cat build/dump/forge-compile.cp)" "$GI"/core/gidriver/*.java core/emidriver/*.java forge/emidriver/*.java
$J/jar cf build/emidriver-fabric.jar -C build/cls/fabric . -C res-fabric .
$J/jar cf build/emidriver-forge.jar -C build/cls/forge . -C res-forge .
mkdir -p $W/fabric/run/mods $W/forge/run/mods
cp build/emidriver-fabric.jar $W/fabric/run/mods/
cp build/emidriver-forge.jar $W/forge/run/mods/
echo built
