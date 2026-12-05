# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Even More Instruments (mod id `evenmoreinstruments`, EMI) is a plugin mod for Genshin Instruments (GI, sibling repo
`../Genshin-Instruments-Multiloader`) for Minecraft, built for Forge and Fabric from one codebase (MultiLoader
template + Architectury API). It is a **porting-only** repo: one branch per Minecraft version (`1.20.1` is the
default), no new features. Releases ("AIP versions") continue from v6.1.4 of the archived loader-specific repos
(`Even-More-Instruments`, `-Fabric`, `-NeoForge`). Versioning follows GI's rule: API breaks bump the second
number (6.2), not the major. `docs/MIGRATION_PLAN.md` records how the port was done and the decisions taken.

## Commands

JDK 17 runs the game on 1.20.1 (check `java_version` in `gradle.properties` on other branches); builds here use
`JAVA_HOME=$HOME/.jdks/openjdk-23.0.2`.

```sh
./gradlew build                                   # all modules + unit tests (common/src/test, JUnit 5)
./gradlew :common:test --tests '*LooperUtilTest'  # single test class
./gradlew :fabric:runGametest                     # headless Fabric GameTests (fabric/src/gametest)
./gradlew :fabric:runClient / :forge:runClient    # dev clients
./gradlew :fabric:runServer / :forge:runServer    # dev servers
```

**GI comes from Maven Local**: after any GI change EMI depends on, run `./gradlew publishToMavenLocal` in the
GI repo first. It resolves through an `exclusiveContent` `mavenLocal()` repo limited to group `com.cstav`
(`buildSrc/.../multiloader-common.gradle`). Before release this switches to Cursemaven. EMI's own Maven group is
`com.cstav.evenmoreinstruments` so its `common`/`fabric`/`forge` projects don't clash with GI's capabilities.

GameTests pass with exit code 0 and `All N required tests passed :)`; the log must also have no `Parsing error`
lines. `docs/IN_GAME_TESTS.md` lists what each GameTest class covers and keeps the test count. The GameTest
world in `fabric/build/gametest/` is reused between runs; tests that change shared state (game rules,
`/emirecord`) run in their own batches.

## Architecture

- **Modules:** `common` holds nearly all code; `forge` and `fabric` only do loader wiring (`EMIForge` /
  `EMIFabric`, `platform` service impls, Fabric mixins). `common/src/main` is server-safe; client code is in
  `common/src/client`. Server code reaches client behaviour through `util/ClientBridge` (impl
  `client/ClientBridgeImpl`), mirroring GI.
- **Built on GI's API:** screens extend GI's instrument screens, sounds register through GI's
  `NoteSoundRegistrar` / `HeldNoteSoundRegistrar`, packets implement GI's `IModPacket` and `EMIPacketHandler` is
  a GI `ModPacketHandler` with EMI's namespace. GI's published common jar includes its client classes. EMI
  listens to GI's events (e.g. notes played) rather than patching GI.
- **Architectury everywhere:** `DeferredRegister`/`RegistrySupplier` registries, `PlayerEvent`,
  `CommandRegistrationEvent`, `ReloadListenerRegistry`, `ClientGuiEvent`, `KeyMappingRegistry`. On Forge, EMI's
  constructor calls `EventBuses.registerModEventBus` before anything registers.
- **Two platform seams** (`platform/Services`, loaded with `ServiceLoader`): `IModDataHelper` (a mod NBT tag on
  players and block entities) and `ICreativeTabHelper`. Forge backs mod data with `getPersistentData()`; Fabric
  with the `EntityNBTInjector` / `BlockEntityNBTInjector` mixins, which must copy NBT on save and load.
- **Forge hooks without Forge mixins:** common classes declare Forge-signature methods
  (`getMaxStackSize(ItemStack)`, `canConnectRedstone(...)`). They override `IForgeItem`/`IForgeBlock` defaults
  on Forge, and Fabric mixins call the same methods. Access goes through the access widener
  (`evenmoreinstruments.accesswidener`) / AT instead of invoker mixins. Forge has no mixin setup, so the
  parrot-dances-to-looper mixin is Fabric-only. Mixins only fire events or call one method.
- **The looper** is most of EMI's logic:
  - `LooperBlockEntity` stores the inserted record and its ticks in its mod tag (`getLooperData()`). The
    channel (notes, `InstrumentId`, `Writable`, `RepeatTick`) lives on the record and is read and written
    through `LooperChannel`, a live view over that tag that indexes notes by tick: change notes only through it.
  - A record is written by a player whose instrument is paired to the looper (`LooperUtil`, the looper tag on
    the instrument). The player's recording state lives in `LooperRecordEntityData`.
  - `LooperRecordStateUtil` starts and stops recording. `LooperNoteListener` writes notes, capped by the
    `looperMaxNotes` game rule.
  - Redstone pulses toggle playback.
  - Burned (pre-recorded) records load from data packs through `RecordRepository`; `/emirecord` records them.
  - The record button inside GI's screens is injected by `LooperOverlayInjector`.
- **Networking protocol:** `PROTOCOL_VERSION` 2.0. On Forge, an empty `SimpleChannel` carries it so mismatched
  EMI versions are refused at login.
- **Optional Create integration:** the Create recipes and their advancement need load conditions for both
  loaders (`forge:mod_loaded` `conditions` + `fabric:load_conditions`).

## Conventions

The same conventions as GI apply:
- Braces on every body except one-line flow guards (`return`/`continue`/`break`/`throw`).
- Implemented interfaces get an `I` prefix.
- Javadoc `{@link}` targets are imported, not fully qualified.
- Utility classes are `final` with a private constructor.
- Run IntelliJ inspections on changed files. Suppress real false positives rather than contorting code.

Commits and PRs:
- Commits follow Conventional Commits with a prose body, and credit the maintainer in a `Stav's input:` line.
- Changes land as one branch + PR per job, squash-merged; the squash commit is only `<title> (#N)`.
- In GitHub text, wrap anything starting with `@` in backticks.
