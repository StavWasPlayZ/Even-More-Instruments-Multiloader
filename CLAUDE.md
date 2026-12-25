# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Even More Instruments (mod id `evenmoreinstruments`, EMI) is a plugin mod for Genshin Instruments (GI, sibling repo
`../Genshin-Instruments-Multiloader`) for Minecraft, built for Fabric and a Forge-family loader (Forge on 1.20.1, NeoForge from 1.21.1) from one codebase (MultiLoader
template + Architectury API). It is a **porting-only** repo: one branch per Minecraft version (`1.20.1` is the
default), no new features. Releases ("AIP versions") continue from v6.1.4 of the archived loader-specific repos
(`Even-More-Instruments`, `-Fabric`, `-NeoForge`). Versioning follows GI's rule: API breaks bump the second
number (6.2), not the major. `docs/MIGRATION_PLAN.md` records how the port was done and the decisions taken.

## Commands

This branch targets Minecraft 26.4 and 26.4.1 (one jar per loader, built against 26.4.1), on Fabric and NeoForge
(pinned to 26.4.0.5-beta, so MC 26.4 only: Architectury 23.0.1 breaks on later NeoForge builds, see
`docs/MIGRATION_PLAN.md`). The game runs on Java 25 (`java_version` in `gradle.properties`; 1.21.x is on 21, 1.20.1
on 17); builds here use `JAVA_HOME=$HOME/.jdks/temurin-25`.
26.x is unobfuscated: no Parchment, and Loom no longer remaps (plain `implementation`, the shipped jar is `jar`).

```sh
./gradlew build                                   # all modules + unit tests (common/src/test, JUnit 5)
./gradlew :common:test --tests '*LegacyLooperMigrationTest'  # single test class
./gradlew :fabric:runGametest                     # headless Fabric GameTests (fabric/src/gametest)
./gradlew :fabric:runClient / :neoforge:runClient # dev clients
./gradlew :fabric:runServer / :neoforge:runServer # dev servers (start them with nogui, see tools/test-driver)
```

**GI comes from Maven Local**: after any GI change EMI depends on, run `./gradlew publishToMavenLocal` in the
GI repo first. It resolves through an `exclusiveContent` `mavenLocal()` repo limited to group `com.cstav`
(`buildSrc/.../multiloader-common.gradle`). Before release this switches to Cursemaven. EMI's own Maven group is
`com.cstav.evenmoreinstruments` so its `common`/`fabric`/`neoforge` projects don't clash with GI's capabilities.

GameTests pass with exit code 0 and `All N required tests passed :)`; the log must also have no `Parsing error`
lines. `docs/IN_GAME_TESTS.md` lists what each GameTest class covers and keeps the test count. The GameTest
world in `fabric/build/gametest/` is reused between runs; tests that change shared state (game rules,
`/emirecord`) run in their own batches.

## Architecture

- **Modules:** `common` holds nearly all code; `neoforge` and `fabric` only do loader wiring (`EMINeoForge` /
  `EMIFabric`, `platform` service impls, Fabric mixins). `common/src/main` is server-safe; client code is in
  `common/src/client`. Server code reaches client behaviour through `util/ClientBridge` (impl
  `client/ClientBridgeImpl`), mirroring GI.
- **Built on GI's API:** screens extend GI's instrument screens, sounds register through GI's
  `NoteSoundRegistrar` / `HeldNoteSoundRegistrar`, packets implement GI's `IModPacket` and `EMIPacketHandler` is
  a GI `ModPacketHandler` with EMI's namespace. GI's published common jar includes its client classes. EMI
  listens to GI's events (e.g. notes played) rather than patching GI.
- **Architectury everywhere:** `DeferredRegister`/`RegistrySupplier` registries, `PlayerEvent`,
  `CommandRegistrationEvent`, `ReloadListenerRegistry`, `ClientGuiEvent`, `KeyMappingRegistry`. Architectury (23 on
  26.4) finds NeoForge's mod bus itself (no `EventBuses`). Key mapping categories are registered per loader.
- **Two platform seams** (`platform/Services`, loaded with `ServiceLoader`): `IModDataHelper` (typed data on
  block entities and players EMI doesn't own) and `ICreativeTabHelper`. Both loaders back mod data with their
  data attachments (`ModAttachments` in each loader module): `evenmoreinstruments:looper_link` (persistent) on
  other mods' block instruments and `evenmoreinstruments:recording_looper` (session only) on players. EMI's own
  block entities keep their data in plain fields. Data saved before 6.2 (Fabric's root `evenmoreinstruments`
  key, NeoForge's `NeoForgeData`, Forge's `ForgeData`, the NeoForge donor's attachment) is read once on load
  through `LegacyBlockEntityData`; the common `LegacyLooperLinkInjector` does it for other mods' block entities
  on both loaders.
- **NeoForge hooks without NeoForge mixins:** common classes declare NeoForge-signature methods
  (`getMaxStackSize(ItemStack)`). It overrides the `IItemExtension` default on NeoForge, and a Fabric mixin
  calls the same method. Redstone wire connection uses vanilla's `shouldRedstoneWireConnectTo` (26.x). Access goes through the access widener
  (`evenmoreinstruments.accesswidener`) / AT instead of invoker mixins. NeoForge's mixins are the ones shared
  with Fabric from common: the parrot-dances-to-looper one, and the save-compatibility ones in
  `mixins/required` (`LegacyItemDataInjector`, `LegacyGameRuleInjector`, `LegacyLooperLinkInjector`);
  `neoforge.mods.toml` lists both configs. Mixins only fire events or call one method.
- **Item data is data components** (`item/component/ModDataComponents`, ids shared with the 1.21.1 donors).
  Items saved on 1.20.1 arrive with EMI's old NBT in `minecraft:custom_data`; `LegacyItemData` moves it into
  the components when the stack loads (`LegacyItemDataInjector` on the `ItemStack` constructor, calling
  `ILegacyDataItem`; vanilla's `verifyComponentsAfterLoad` is gone since 1.21.5), or only reads it for instruments, which
  may be any mod's items. Old `{X, Y, Z}` block positions are read through `CommonUtil.readBlockPos`.
- **The looper** is most of EMI's logic:
  - `LooperBlockEntity` saves the inserted record (`Record`), `Ticks` and `Recording` at its root. The
    channel (`RecordChannel`: `RecordedNote`s, `InstrumentId`, `Writable`, `RepeatTick`) lives on the record
    in its `channel` component. The looper reads and writes it through `LooperChannel`, a mutable buffer that
    indexes notes by tick (change notes only through it) and writes the channel back to the record on
    `flush()`: when recording stops, on save and before the record leaves the looper. `RecordChannel.CODEC`
    is the one format of the component, burned record JSON files, `/emirecord` and migration. The game's
    data fixers never see the looper's record, so it is saved with `RecordDataVersion`, and `readRecord` fixes it
    up from that version (1.21.1's when missing, 1.20.1's for the old item format).
  - A record is written by a player whose instrument is paired to the looper (`util/looper`: `ItemLooperLinks`,
    `BlockLooperLinks`, `LooperUtil`; a `LooperLink` in the instrument item's `looper_tag` component, an EMI
    block instrument's `LooperPos`, or another mod's block entity's attachment). Block links reach clients with the chunk (EMI's own) and through
    `SyncLooperLinkPacket`. The player's recording state lives in `LooperRecordEntityData`.
  - `LooperRecordStateUtil` starts and stops recording. `LooperNoteListener` writes notes, capped by the
    `evenmoreinstruments:looper_max_notes` game rule (`evenmoreinstruments_looperMaxNotes` before 1.21.11;
    `LegacyGameRuleInjector` carries an old world's value over as the game rules' saved data loads).
  - Redstone pulses toggle playback.
  - Burned (pre-recorded) records load from data packs through `RecordRepository`; `/emirecord` records them.
  - The record button inside GI's screens is injected by `LooperOverlayInjector`.
- **Networking protocol:** `PROTOCOL_VERSION` 2.0. On NeoForge, a required, never-sent `ProtocolPayload`
  registered under it refuses mismatched EMI versions at login.
- **Optional Create integration:** the Create recipes and their advancement need load conditions for both
  loaders (`neoforge:mod_loaded` in `neoforge:conditions` + `fabric:load_conditions`).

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
