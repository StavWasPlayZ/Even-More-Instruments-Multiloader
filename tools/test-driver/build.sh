#!/bin/bash
# Builds the test-driver jars from the classpaths dumped by dump.init.gradle and installs them in the run dirs.
# GI's driver (gidriver.Driver) is compiled in from the GI repo (GI_DIR, default ../Genshin-Instruments-Multiloader),
# read through git from the branch matching this one's Minecraft version (GI_REF, default this branch's name),
# so GI's checkout can stay on any branch.
set -e
T=$(cd "$(dirname "$0")" && pwd); W=$(cd "$T/../.." && pwd)
GI_REPO=${GI_DIR:-$W/../Genshin-Instruments-Multiloader}
GI_REF=${GI_REF:-$(git -C "$W" rev-parse --abbrev-ref HEAD)}
J=$HOME/.jdks/openjdk-23.0.2/bin
cd "$T"
rm -rf build/cls build/gi-src && mkdir -p build/cls/fabric build/cls/neoforge build/gi-src
git -C "$GI_REPO" show "$GI_REF:tools/test-driver/core/gidriver/Driver.java" > build/gi-src/Driver.java \
    || { echo "GI's driver not found at $GI_REPO, ref $GI_REF (set GI_DIR / GI_REF)" >&2; exit 1; }
$J/javac --release 21 -nowarn -d build/cls/fabric -cp "$(cat build/dump/fabric-compile.cp)" build/gi-src/*.java core/emidriver/*.java fabric/emidriver/*.java
$J/javac --release 21 -nowarn -d build/cls/neoforge -cp "$(cat build/dump/neoforge-compile.cp)" build/gi-src/*.java core/emidriver/*.java neoforge/emidriver/*.java
$J/jar cf build/emidriver-fabric.jar -C build/cls/fabric . -C res-fabric .
$J/jar cf build/emidriver-neoforge.jar -C build/cls/neoforge . -C res-neoforge .
mkdir -p $W/fabric/run/mods $W/neoforge/run/mods
cp build/emidriver-fabric.jar $W/fabric/run/mods/
cp build/emidriver-neoforge.jar $W/neoforge/run/mods/
echo built
