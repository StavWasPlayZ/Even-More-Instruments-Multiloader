# emidriver - in-game test driver

A small client mod that drives a running dev client from the shell, so the agentic rows of
`docs/IN_GAME_TESTS.md` can run unattended: click blocks, sneak, press keys through the real input path,
play notes, run commands, and read the looper, block entities, items, chat, the action bar, particles,
parrots and sounds. It is the counterpart of GI's driver (`tools/test-driver` in the GI repo) and reuses it:
GI's `gidriver/Driver.java` is compiled into this jar from the GI checkout, and every command EMI's driver
doesn't know goes to GI's driver. Both write to one output file.

Developer tooling only. It is not part of any Gradle build or shipped jar: `build.sh` compiles it with plain
`javac` against classpaths dumped from Gradle, and everything it generates goes to gitignored folders
(`build/`, the run dirs).

## Platform

Linux only, like GI's:

| Part | Needs | Runs on |
|---|---|---|
| Driver mod (`EmiDriver.java` + GI's `Driver.java`) | A named pipe (FIFO) for its command input; the driver runs `mkfifo` itself | Linux, macOS (not Windows) |
| `send.sh`, `fixture-w.sh`, `build.sh`, `launch-*.sh` | bash, `bc`, a JDK at `~/.jdks/openjdk-23.0.2` | Linux, macOS |
| Capturing client argv | `/proc/<pid>/cmdline` | Linux |
| `start-client.sh` | Hyprland (`hyprctl`) to open the game without focus, optionally on a given workspace | Linux + Hyprland |
| `emi_test` audio sink | PipeWire or PulseAudio (`pactl`, `PIPEWIRE_NODE`) | Linux |

## Layout

| Path | What it is |
|---|---|
| `core/emidriver/EmiDriver.java` | The driver: reads commands, runs EMI's on the client thread, hands the rest to GI's `Driver` |
| `fabric/`, `forge/`, `res-fabric/`, `res-forge/` | Loader entrypoints and mod metadata (mod id `emidriver`) |
| `dump.init.gradle` | Gradle init script adding `emiDump`, which writes the compile classpaths to `build/dump/` |
| `build.sh` | Compiles the jars into `build/` and installs them into `fabric/run/mods` and `forge/run/mods` |
| `launch-gradle.sh`, `launch-java.sh`, `start-client.sh` | Launch clients without focus (`-w <workspace>` picks the Hyprland workspace), game audio on the `emi_test` sink |
| `send.sh` | Sends commands to a running client and prints its output |
| `fixture-w.sh` | Builds Fixture W (world `EMI Test`, looper L) on a running client |

## Setup

GI's repo must be checked out next to this one (`../Genshin-Instruments-Multiloader`, or set `GI_DIR`), on the
branch matching the GI version EMI depends on. From the repo root:

```sh
JAVA_HOME=$HOME/.jdks/openjdk-23.0.2 ./gradlew -I tools/test-driver/dump.init.gradle :fabric:emiDump :forge:emiDump
tools/test-driver/build.sh
pactl load-module module-null-sink sink_name=emi_test   # keep game audio off the speakers
```

Once the jar is in `fabric/run/mods`, a plain `./gradlew :fabric:runClient` loads the driver too. To launch
without focus on a chosen workspace, launch through Gradle once and capture the argv, as in GI:

```sh
T=$PWD/tools/test-driver
hyprctl eval "hl.exec_cmd(\"$T/launch-gradle.sh fabric runClient /tmp/gradle-client.log\", { workspace = \"3 silent\", no_initial_focus = true })"
# once the window is up:
tr '\0' '\n' < /proc/<java pid>/cmdline > tools/test-driver/build/fabric-client.argv
```

Then every later launch:

```sh
tools/test-driver/start-client.sh -w 9 tools/test-driver/build/fabric-client.argv fabric/run /tmp/client.log
```

`-w <workspace>` is optional; without it the game opens on the current workspace, still without focus. Paths
may be relative: the script resolves them before handing them to Hyprland. Forge works the same way with
`forge runClient` and `forge/run`. Forge clients may also need `-Dorg.lwjgl.openal.libname=/usr/lib/libopenal.so.1`
in their argv, or they lose the audio device (GI's note).

At start the driver sets, in memory only, `pauseOnLostFocus` off (an unfocused window must not pause the
integrated server: the looper ticks there), skips the accessibility onboarding screen and turns off the
tutorial toasts.

## Sending commands

The driver reads `<run dir>/emidriver.fifo` and appends to `<run dir>/emidriver.out`:

```sh
tools/test-driver/fixture-w.sh fabric/run                       # from the title screen: world + looper L
tools/test-driver/send.sh fabric/run "hold 0 evenmoreinstruments:record_writable" "sleep 200" "useon 0 -60 0 up" "looper 0 -60 0"
```

Each argument is one line. `sleep N` waits N ms on the reader thread; `send.sh` waits for the sum of the
sleeps + `WAIT` (default 1) seconds and prints what the commands logged. Every output line starts with
`[<ms since start> gt<client tick>]`: `gt` is the client's GUI tick, so GI's `sounds` lines (and every other
line) carry game-tick timestamps.

Commands that read the server (`looper`, `be`, `player`, `pulse`, `power`, `hold`) need a single-player world
and log a moment later, from the server thread; their lines can interleave with the next commands' lines.

### GI's commands (through GI's driver)

`world <name>`, `join <host:port>`, `disconnect`, `quit`; `slot <n>`, `use [off]`, `cmd <command>`,
`chat <text>`; `kd`/`ku <key>` (calls the screen's `keyPressed` directly), `md`/`mu x y`, `nmd`/`nmu <i>`;
`state [all]`, `sample on|off`, `widgets`, `wclick <i>`, `screen`, `opts`; `sounds`, `soundstate`;
`cfg`/`cfgget`/`cfgsave` (GI's configs); `midi on|off <note> <vel> [ch]`, `mididev`, `midiselect`;
`vol`, `guiscale`, `shot <name>` (to `<run dir>/screenshots/<name>.png`), `pos`. See GI's `Driver.java`.

### EMI's commands

Positions are block coordinates `x y z`. "Client" reads the client's copy, "server" the integrated server's.

| Command | Does |
|---|---|
| `newworld <name>` | Loads world `<name>`, or creates it first: creative superflat, cheats on, peaceful (from the title or onboarding screen) |
| `hold <slot> <item[nbt]> [count]` | `/item replace` into hotbar slot `<slot>` and selects it |
| `yaw <deg> [pitch]`, `lookat x y z` | Turns the player; `lookat` faces the block's centre |
| `useon x y z [face] [off]` | Right-clicks the block face (default `up`) through `gameMode.useItemOn`, then swings. Logs the result and whether a screen was open |
| `break x y z` | Breaks the block (`startDestroyBlock`, instant in creative) |
| `sneak on\|off` | Holds the sneak key; the server sees it on the next tick, so `sleep 200` before acting |
| `key <name> [down\|up\|tap]` | Presses a key through `KeyboardHandler.keyPress` (key mappings and `ClientScreenInputEvent` fire). Names as in `key.keyboard.<name>` (`grave.accent`, `right.alt`, `f5`) or a GLFW code. Default `tap` |
| `reckey` | Taps EMI's Record key mapping, whatever it is bound to |
| `recbtn [click]` | Shows EMI's injected Record/Stop button in the current screen (label, translation key, position), or clicks it |
| `close` | Closes the current screen (`onClose`) |
| `pulse x y z [ms]` | Puts a redstone block at `x y z` (must be air) and removes it after `ms` (default 300): one redstone pulse to a neighbour |
| `power x y z on\|off` | A steady redstone block on/off |
| `looper x y z` | Server: looper state properties, comparator signal, record, footage, writable, recording, locked, ticks, repeat tick, channel instrument and note count |
| `be x y z` | Server: block state, block entity NBT, EMI mod tag and persistent data |
| `player` | Server: the player's EMI mod tag (`Recording`, `LooperPos`), GI's instrument data, both hands with NBT |
| `bstate x y z` | Client: block state |
| `betag x y z` | Client: the block entity's EMI mod tag (what `SyncModTagPacket` delivered) |
| `hand [off]`, `inv` | Client: held stack / all inventory stacks, with count and NBT |
| `tooltip <slot>` | Client: tooltip lines of an inventory slot's stack |
| `actionbar` | The current action bar message, its translation key and ticks left |
| `chatlog` | Chat lines (command feedback included) since the last `chatlog`, oldest first |
| `chat [n]` | The newest `n` chat lines (default 5), newest first |
| `suggest <command line>` | The suggestions the client gets for a partial command, server-side ones included. Trailing spaces count (`suggest /emirecord burn `). Calls run one after another |
| `scroll x y amount` | Turns the mouse wheel over a point of the current screen (`mouseScrolled`; positive scrolls up), e.g. to reach EMI's category in Controls |
| `creativetab list` | Every creative tab in display order with page (Fabric) / row / column, type and icon |
| `creativetab <id>` | A tab's items in order, with names and NBT (`evenmoreinstruments:music_production_tab`, `genshinstrument:instruments_tab`, `tools_and_utilities`) |
| `screenopen modlist\|controls\|inventory` | Opens ModMenu's / Forge's mod list, Controls > Key Binds, or the (creative) inventory |
| `particles x y z r` | Note particles seen within `r` of the point since the last call, with their client tick |
| `parrots r` | Client parrots within `r`: `isPartyParrot()` and their jukebox position |
| `emicfg get\|set <FIELD> [value]`, `emicfg save` | EMI's `ModClientConfigs` (`VIOLIN_SOUND_TYPE`, `PIPA_SOUND_TYPE`); `set` is in memory only, like GI's `cfg` |
| `midicc <cc> <value> [ch]` | A MIDI control change through GI's MIDI event (sustain pedal: 64) |
| `help` | Lists EMI's commands |

### Plan names

`docs/IN_GAME_TESTS.md` marks these with `*`: `useon`, `sneak`, `key`, `actionbar`, `chatlog`, `bstate`, `betag`,
`hand`, `inv`, `creativetab`, `screenopen`, `lookat`, `particles`, `parrots`, `emicfg`, `midicc`, `tooltip`,
`suggest` are all implemented under those names. "`sounds` with game ticks" is the `gt` prefix on every line.

### Fixture W

`fixture-w.sh <run dir> [world]` runs from the title screen: `newworld EMI Test` (creates it the first time),
waits for the player, then the plan's game rules, `kill`, `fill`, `clear`, `tp 0.5 -60 4.5 180 0` and the
south-facing looper at `0 -60 0`, and prints `pos` and `bstate 0 -60 0`.

## Dedicated server (E6)

Servers are always launched with `nogui`; without it a dedicated server opens its GUI window.

- Fabric: `./gradlew :fabric:runServer` (run dir `fabric/run`, world `world-emi`). Loom's server run already
  passes `nogui` (`build/dump/fabric-runServer.cmd`). It reads console commands from stdin, so a FIFO kept open
  (`sleep infinity > srv.in &`) can feed it.
- Forge: MDG's `runServer` hands its program args to `net.neoforged.devlaunch.Main` as
  `@forge/build/moddev/serverRunProgramArgs.txt`, and `--args=nogui` replaces that file, so the launch exits with
  code 1. Launch it directly instead: take the `devlaunch` command from `./gradlew :forge:runServer --info`
  ("Starting process ... Command:"), one token per line, ending with `@.../serverRunProgramArgs.txt`, and run
  `launch-java.sh <that argv> forge/run <log> nogui`. This run reads no console input: use an op client's `cmd`
  (`stop` included). It needs `advertiseDedicatedServerToLan = false` in
  `world-emi/serverconfig/forge-server.toml` (GI's Finding 2).
- Each client gets its own game directory (it holds the FIFO, so `send.sh <dir>`) with the driver jar in its
  `mods/`: `start-client.sh -w 9 <argv> <dir> <log> --username Alice`.

## Things the game does that look like driver bugs

- Sneaking with an item in hand skips the block's own `use` (vanilla). Sneak-eject from the looper needs an
  empty hand (`slot` an empty slot); the looper adapter reaches a keyboard or koto only while sneaking, since
  their own `use` opens the instrument.
- Right-clicking the looper with something that isn't a record or an instrument runs the looper's chain: it
  ejects an empty record and toggles playback otherwise.
- `useon` works while a screen is open, which a player can't do; clicking an open block instrument toggles it.
- `/emirecord burn` suggests only records saved with `/emirecord save`, not the built-in ones.
- GI's consent screen shows the first time an instrument opens in a fresh run dir: `widgets`, `wclick 0`, `use`.

## Notes

- Space config changes at least 1.2 s apart (GI's note: faster writes race NightConfig's autosave).
- The driver depends on GI's `Driver` internals (`handle`, `log`, `sample`, `out`, `sampling`), reached by
  reflection. If GI changes them, the driver stops at start with a message naming `gidriver.Driver`.
- Afterwards, remove the jars from `fabric/run/mods` and `forge/run/mods` so normal dev runs don't load the
  driver, and unload the `emi_test` sink.
