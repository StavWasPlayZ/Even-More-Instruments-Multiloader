# emidriver - in-game test driver

A small client mod that drives a running dev client from the shell, so the agentic rows of
`docs/IN_GAME_TESTS.md` can run unattended: click blocks, sneak, press keys through the real input path,
play notes, run commands, and read the looper, block entities, items, chat, the action bar, particles,
parrots and sounds. It is the counterpart of GI's driver (`tools/test-driver` in the GI repo) and reuses it:
GI's `gidriver/Driver.java` is compiled into this jar from the GI repo, and every command EMI's driver
doesn't know goes to GI's driver. Both write to one output file.

Developer tooling only. It is not part of any Gradle build or shipped jar: `build.sh` compiles it with plain
`javac` against classpaths dumped from Gradle, and everything it generates goes to gitignored folders
(`build/`, the run dirs).

## Platform

Linux only, like GI's:

| Part | Needs | Runs on |
|---|---|---|
| Driver mod (`EmiDriver.java` + GI's `Driver.java`) | A named pipe (FIFO) for its command input; the driver runs `mkfifo` itself | Linux, macOS (not Windows) |
| `send.sh`, `fixture-w.sh`, `build.sh`, `launch-*.sh` | bash, `bc`, a JDK at `~/.jdks/temurin-25` | Linux, macOS |
| Capturing client argv | `/proc/<pid>/cmdline` | Linux |
| `start-client.sh` | Hyprland (`hyprctl`) to open the game without focus on a given workspace; Omarchy (`omarchy`) to switch it to dwindle | Linux + Hyprland |
| `start-server.sh` | `setsid`, `mkfifo`, `pgrep` | Linux |
| `gi_test` audio sink | PipeWire or PulseAudio (`pactl`, `PULSE_SINK`, `PIPEWIRE_NODE`) | Linux |

## Layout

| Path | What it is |
|---|---|
| `core/emidriver/EmiDriver.java` | The driver: reads commands, runs EMI's on the client thread, hands the rest to GI's `Driver` |
| `fabric/`, `neoforge/`, `res-fabric/`, `res-neoforge/` | Loader entrypoints and mod metadata (mod id `emidriver`) |
| `dump.init.gradle` | Gradle init script adding `emiDump`, which writes the compile classpaths to `build/dump/` |
| `build.sh` | Compiles the jars into `build/` and installs them into `fabric/run/mods` and `neoforge/run/mods` |
| `launch-gradle.sh`, `launch-java.sh`, `start-client.sh` | Launch clients without focus on Hyprland workspace 9 (`-w <workspace>` picks another), game audio on the `gi_test` sink (they refuse to start without it) |
| `audio-sink.sh` | Sourced by the client launchers: checks that the `gi_test` sink exists and routes audio to it |
| `start-server.sh` | Starts a dev dedicated server with `nogui` on either loader, console through a FIFO |
| `send.sh` | Sends commands to a running client and prints its output |
| `fixture-w.sh` | Builds Fixture W (world `EMI Test`, looper L) on a running client |

## Setup

GI's repo must be cloned next to this one (`../Genshin-Instruments-Multiloader`, or set `GI_DIR`). `build.sh`
reads GI's driver through git from the GI branch named like this one (the Minecraft version; set `GI_REF` for
another), so GI's checkout can be on any branch. From the repo root:

```sh
JAVA_HOME=$HOME/.jdks/temurin-25 ./gradlew -I tools/test-driver/dump.init.gradle :fabric:emiDump :neoforge:emiDump
tools/test-driver/build.sh
pactl load-module module-null-sink sink_name=gi_test   # once, if missing; GI's driver uses the same sink
```

Once the jar is in `fabric/run/mods`, a plain `./gradlew :fabric:runClient` loads the driver too. To launch
without focus on a chosen workspace, launch through Gradle once and capture the argv, as in GI:

```sh
T=$PWD/tools/test-driver
hyprctl eval "hl.exec_cmd(\"$T/launch-gradle.sh fabric runClient /tmp/gradle-client.log\", { workspace = \"9 silent\", no_initial_focus = true })"
# once the window is up:
tr '\0' '\n' < /proc/<java pid>/cmdline > tools/test-driver/build/fabric-client.argv
```

Capture the argv again on every branch: it holds the branch's JDK and paths. A Fabric argv points at Loom's
launch config through `-Dfabric.dli.config`, which on 26.3 is `.gradle/loom-cache/projects/fabric/launch.cfg` in
the repo root (1.21.1 and 1.21.11: `fabric/.gradle/loom-cache/launch.cfg`).

Then every later launch:

```sh
tools/test-driver/start-client.sh tools/test-driver/build/fabric-client.argv fabric/run /tmp/client.log
```

The game opens without focus on workspace 9 (GI's tests use 8); `-w <workspace>` picks another. On Omarchy the
script sets that workspace's layout to dwindle before every launch (at runtime only; set every time, as Omarchy
reports a workspace that doesn't exist yet as dwindle), so game windows tile side by side. Paths may be relative: the script resolves them before handing them to
Hyprland. NeoForge works the same way with `neoforge runClient` and `neoforge/run`. For an FML argv (one with
`-Dfml.`), `start-client.sh` adds `-Dorg.lwjgl.openal.libname=/usr/lib/libopenal.so.1` when missing and that
library exists (GI's note from Forge, whose clients lost the audio device without it), launching a copy of the
argv (`<run dir>/emidriver-client.argv`). It also sets `earlyWindowControl = false` in
`<run dir>/config/fml.toml`, creating the file or key if missing: FML's early loading window can fail its
handoff under load, and the dialog it then raises ignores the workspace rule and opens on the current screen.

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
| `key <name> [down\|up\|tap]` | Presses a key through `KeyboardHandler.keyPress` (key mappings and `ClientScreenInputEvent` fire). Names as in `key.keyboard.<name>` (`grave.accent`, `right.alt`, `f5`) or an SDL scancode. Default `tap` |
| `reckey` | Taps EMI's Record key mapping, whatever it is bound to |
| `recbtn [click]` | Shows EMI's injected Record/Stop button in the current screen (label, translation key, position), or clicks it |
| `close` | Closes the current screen (`onClose`) |
| `pulse x y z [ms]` | Puts a redstone block at `x y z` (must be air) and removes it after `ms` (default 300): one redstone pulse to a neighbour |
| `power x y z on\|off` | A steady redstone block on/off |
| `looper x y z` | Server: looper state properties, comparator signal, record, footage, writable, recording, locked, ticks, repeat tick, channel instrument and note count |
| `be x y z` | Server: block state, block entity NBT, EMI mod tag and persistent data (`absent` when not saved). Both are read from the saved NBT, so reading creates nothing (NeoForge's getters would add an empty `NeoForgeData`) |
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
| `screenopen modlist\|controls\|inventory` | Opens ModMenu's / NeoForge's mod list, Controls > Key Binds, or the (creative) inventory |
| `particles x y z r` | Note particles added within `r` of the point since the last call, with their client tick. Counted as the particle engine queues them, so a hidden window drawing one frame a second (10 ticks a frame, a note particle lives 6) misses none |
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
south-facing looper at `0 -60 0`, and prints `pos` and `bstate 0 -60 0` once both are in place. If a mod
failed to load (NeoForge shows its error screen), `newworld` refuses with an error instead of starting a world
whose server would crash on a missing registry; restart the client.

## Dedicated server (E6)

Servers are always launched with `nogui`; without it a dedicated server opens its GUI window. Neither Gradle run
does it reliably (on 1.20.1, MDG's Forge `runServer` took `--args=nogui` in place of its
`@serverRunProgramArgs.txt` and exited with code 1), so start servers with `start-server.sh` on both loaders:

```sh
tools/test-driver/start-server.sh fabric fabric/run /tmp/server.log    # or: neoforge neoforge/run
echo "op Alice" > fabric/run/console.fifo                               # console commands
echo stop > fabric/run/console.fifo
```

- It runs the java command in `build/<loader>-server.argv` in `<server dir>` with `nogui` appended, in the
  background (PID in `<server dir>/server.pid`), and returns once the log says `Done (`. Console commands go to
  `<server dir>/console.fifo`, which stays open between commands.
- The first time (or after `--capture <loader>`, when the build's classpath changed) it captures that command
  from `./gradlew :<loader>:runServer`, run headless (`java.awt.headless`, so no window either) and killed as soon
  as its java process appears, before the game starts.
- A new server dir gets `eula=true`; the world is `level-name` from its `server.properties` (`world` without one).
- Each client gets its own game directory (it holds the FIFO, so `send.sh <dir>`) with the driver jar in its
  `mods/`: `start-client.sh <argv> <dir> <log> --username Alice`.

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
- Afterwards, remove the jars from `fabric/run/mods` and `neoforge/run/mods` so normal dev runs don't load the
  driver. Leave the `gi_test` sink loaded: GI's driver uses it too.
