# Even More Instruments — Multiloader Migration Plan (1.20.1; 1.21.1 port at the end)

> **Status:** Phases 0–1 committed. Phase 2 done and **uncommitted, for review**: both loaders build
> (`./gradlew build`, incl. server jars). Nothing launched in-game.
> This port follows Genshin Instruments' (GI) finished multiloader migration and applies what it learned
> from the start, instead of rediscovering it. GI's plan: `../Genshin-Instruments-Multiloader/docs/MIGRATION_PLAN.md`.

## Donors

| | Forge | Fabric |
|---|---|---|
| Repo | `Even-More-Instruments` (archived), branch `1.20.1` | `Even-More-Instruments-Fabric` (archived), branch `1.20.1` |
| Version | 6.1.4 | 6.1.4 |
| Java files | 78 | 87 |
| Built on | GI Forge 5.0 | GI Fabric 5.0 |

Both are read-only references. Resources are identical apart from loader metadata and the mixin configs
(252 `.ogg`, same list, same bytes).

## What EMI contains

- **Instruments:** violin (+ bow accessory), guitar, pipa, shamisen (+ bachi accessory), koto (block),
  trombone, saxophone, keyboard (block, on a keyboard stand), and the note-block instrument (one screen
  per vanilla note-block sound). Screens extend GI's grid/held screens; sounds go through GI's
  `NoteSoundRegistrar` / `HeldNoteSoundRegistrar`.
- **The looper:** a block entity that records notes played near it onto a writable record and loops them,
  driven by redstone; the looper adapter item; record cloning recipe; burned (pre-recorded) records loaded
  from data packs (`RecordRepository`); the `/emirecord` command; a `looperMaxNotes` game rule; a
  "record injected" advancement trigger; a record button injected into GI's instrument screens
  (`LooperOverlayInjector`); a parrot-dances-to-looper mixin.
- **Networking:** 6 packets (4 S2C, 2 C2S) on GI's `IModPacket`.
- **Client config:** sound type per instrument (violin, pipa), via Forge Config API.

## How the donors diverge

Fabric is canonical where they differ, as it was for GI: its code already avoids loader types in most
places. Divergence, largest first:

- **Registration** (`ModItems`, `ModBlocks`, `ModBlockEntities`, `ModSounds`, `ModRecipeSerializers`,
  `EMIModCreativeModeTabs`): Forge `DeferredRegister`/`RegistryObject.get()` vs Fabric direct `Registry`.
  The creative tab id also differs: Forge `music_production_tab`, Fabric `instrument_accessories_tab`.
- **Networking** (`EMIPacketHandler` + every packet's `handle`): Forge `SimpleChannel` (protocol `1.1`)
  vs Fabric `FabricPacket`/`PacketSender`.
- **Events:** Forge `@SubscribeEvent` vs Fabric callbacks, for GI's events and for game events (logout,
  commands, server lifecycle, screen init/keypress/close, resource reload, keybinds).
- **Player recording state:** Forge capability (`RecordingCapability`) vs Fabric entity NBT mixin
  (`LooperRecordEntityData`). Same two fields.
- **Block-entity mod tag:** Forge `BlockEntity#getPersistentData()` vs Fabric `BlockEntityNBTInjector` mixin.
- **Forge hooks Fabric re-creates with mixins:** `IForgeItem#getMaxStackSize(ItemStack)` →
  `ItemInjector` + `IDynamicStackSize`; `IForgeBlock#canConnectRedstone` → `RedstoneWireConnectorInjector`
  + `IRedstoneWireConnector`; AT on `GameRules.IntegerValue#create` → `GameRuleIntegerInvoker`.
- **`KeyboardStandBlock`:** Forge drops the keyboard in `onDestroyedByPlayer` (skips creative); Fabric in
  `onRemove` (any removal, no creative check).
- **`LooperBlockEntity`:** Fabric moved `stopAndClearHeldSounds()` from the start of recording to the reset.
  Fabric also adds `REDSTONE_PLAY_SIGNAL_TOGGLE` docs on `LooperBlock`.
- **`RecordRepository`:** Forge `SimpleJsonResourceReloadListener` vs Fabric listener with its own path
  stripping (`stripFullPath`), so record ids differ in shape between the two. Reconcile in Phase 3.
- **Forge mixins exist too:** `ParrotLooperDanceInjector` (both) and `ScreenAccessor` (Forge, used to
  remove the record button).

## Design (what GI taught, applied from day one)

1. **Architectury API is a hard dependency from the start** (GI 5.2 requires it anyway). No hand-rolled
   service layer: `DeferredRegister`/`RegistrySupplier`, `NetworkManager`, `KeyMappingRegistry`,
   `ReloadListenerRegistry`, `CreativeTabRegistry`, `CommandRegistrationEvent`, `PlayerEvent`,
   `ClientGuiEvent`/`ClientScreenInputEvent`, `GameInstance.getServer()`, `Platform`.
2. **Client/server source split from the start**: `common/src/client` + Fabric `splitEnvironmentSourceSets`.
   Packet handlers with client bodies go through an EMI `ClientBridge` (main) / `ClientBridgeImpl`
   (client), mirroring GI.
3. **Only two real seams remain**, as in GI: player entity data and block-entity data. Same minimal shape
   (`getModTag(...)`), loaded with `ServiceLoader`. Forge backs both with Forge's `getPersistentData()`
   (no capability, no mixin; the block-entity one is what the Forge donor already used, so old Forge
   worlds keep their looper data). Fabric keeps its two NBT mixins.
4. **Forge hooks without mixins:** declare the Forge-signature methods in common (`getMaxStackSize(ItemStack)`,
   `canConnectRedstone(BlockState, BlockGetter, BlockPos, Direction)`) - they override `IForgeItem` /
   `IForgeBlock` defaults at runtime on Forge, and the Fabric mixins call the same methods. Access via
   AT (common/Forge) + access widener (Fabric) instead of invoker mixins.
5. **Mixins only fire events or call one method.** `ScreenAccessor` is replaced by an AT/AW on
   `Screen#removeWidget`, and `GameRuleIntegerInvoker` by an AT/AW on `GameRules.IntegerValue#create`.
   `ParrotLooperDanceInjector` lives in `common/src/client` but is only wired on Fabric for now: wiring it on
   Forge needs ModDevGradle's mixin setup (annotation processor, refmap, `MixinConfigs`), which GI's Forge
   build deliberately has none of. **Until then, parrots don't dance to loopers on Forge** - decide in Phase 3
   whether that is worth Forge's first mixin.
6. **Registration ordering traps (from GI):** Forge client registration events fire from `Minecraft`'s
   constructor, before client setup, so client init runs at mod construction. Forge mods construct in
   parallel - shared static collections stay concurrent.
7. **Sounds register per namespace** through GI's `NoteSoundRegistrar`; on Forge EMI's constructor calls
   `EventBuses.registerModEventBus(MODID, bus)` before anything registers, or Architectury throws.
8. **Protocol handshake:** EMI gets a fresh `PROTOCOL_VERSION` and, on Forge, an empty `SimpleChannel`
   carrying it, so mismatched EMI versions are refused at login (Architectury negotiates nothing).
9. **No legacy shims:** GI 5.2 removed them; EMI ports straight onto the new API.
10. **Server jar** comes with the baseline build (`serverJar`, assets excluded).

## Consuming Genshin Instruments

**`publishToMavenLocal` from `../Genshin-Instruments-Multiloader`**, resolved through an `exclusiveContent`
`mavenLocal()` repository restricted to group `com.cstav` (`buildSrc/.../multiloader-common.gradle`).

- `forge`: `modImplementation com.cstav:genshinstrument-forge-1.20.1:5.2` (ModDevGradle remaps it).
- `fabric`: `modImplementation com.cstav:genshinstrument-fabric-1.20.1:5.2` (Loom remaps it).
- `common`: `compileOnly com.cstav:genshinstrument-common-1.20.1:5.2`. GI's published common jar carries
  its client classes too (screens, MIDI, themes), which EMI's client source set extends.

A composite build (`includeBuild`) was rejected: it would run GI's ModDevGradle/Loom setup inside this build.

**Release rule (maintainer decision): EMI is not published until GI 5.2 is published.** Before EMI's release,
switch the GI dependencies from Maven Local to the CurseForge maven (Cursemaven), so the build resolves GI
from a public repository rather than the maintainer's machine.

## GI changes EMI needed *(made in GI's `feat/emi-api` worktree, unreleased - publish it to Maven Local first)*

1. **GI's common client classes are published**, in the common jar itself. EMI's common client code compiles
   against the artifact; the former stopgap on GI's build directory is gone.
2. **`InitiatorID.Type.BLOCK`** (`"block"` on the wire, as the donor's). The looper is
   `new InitiatorID(Type.BLOCK, "x..y..z..")`, the donor's identifier.
3. **Packet ids are per mod**: GI's `ModPacketHandler` takes a namespace. `EMIPacketHandler` is one under
   `evenmoreinstruments`; EMI's packets implement GI's `IModPacket` directly (`EMIModPacket` is gone).
4. **Forge key conflict context is shared**: EMI's instrument keys use GI's
   `InstrumentKeyConflictContext.INSTANCE` (Forge module), as the Forge donor shared GI's.
5. **`GICreativeModeTabs.INSTRUMENTS_TAB` is public.** EMI's tab is ordered after it through the
   `ICreativeTabHelper` service: Forge's `withTabsBefore`, a no-op on Fabric (Fabric API 1.20.1 has no tab
   ordering; mod tabs appear in registration order).
6. **GI no longer declares bare `com.cstav:<project>` capabilities**, nor does its Fabric artifact depend on
   its common one. EMI's own group (`com.cstav.evenmoreinstruments`) is now no longer needed to avoid the
   collision, but is kept: reverting it is Stav's call (it changes EMI's published coordinates).

## Phases

### Phase 0 — Baseline *(done, committed)*
GI's build copied and renamed; private GitHub repo created; nothing pushed.

### Phase 1 — Land the donor *(done, committed raw, does not build)*
Fabric donor's sources into their final source sets in one raw commit: client packages to
`common/src/client`, the rest to `common/src/main`, the Fabric mixins and their util interfaces to
`fabric/src/main` (required) and `fabric/src/client` (parrot), resources to `common/src/main/resources`.
Forge-only donor files are not landed; their behaviour is folded in during Phase 3.

### Phase 2 — Make it build on GI 5.2 + Architectury *(done, uncommitted)*
1. Registries → Architectury `DeferredRegister`; Fabric-style direct fields become `RegistrySupplier`s.
2. Networking → `EMIPacketHandler` on GI's `ModPacketHandler` (own namespace), `ClientBridge`.
3. GI API breaks: Architectury events (`EventResult`, args records), `InstrumentOpenStateChangedEventArgs`
   record accessors, `InitiatorID.Type`, `RegistrarParam`, arm poses through `InstrumentArmPoses`,
   no `NoteButton` constructors on C2S packets, `IModPacket.handle(Player)`.
4. Game/client events → Architectury.
5. Seams: player and block-entity mod tag; config registration in each loader entrypoint.
6. Loader modules: Forge entrypoint (mod bus, empty protocol channel, client init at construction, key
   conflict context, config), Fabric entrypoints, `fabric.mod.json`, `mods.toml`, AT + AW.

### Phase 3 — Reconcile the divergences
`KeyboardStandBlock` drop (use vanilla `playerWillDestroy` to keep Forge's creative check, or Fabric's
`onRemove` - decide), `LooperBlockEntity` held-sound clearing order, `RecordRepository` record ids (Forge's
listener vs Fabric's `stripFullPath` - must produce identical ids so burned records and `/emirecord` agree),
creative tab id (`music_production_tab`, Forge's, matching the translation key), the Forge config file name
(`evenmore_instrument_configs.toml`) on both loaders.

### Phase 3.5 — Triage the donors' GitHub issues
As GI did: fixed by the port / fix here / out of scope. Open as of 2026-11-29 (Forge repo only; the Fabric
and NeoForge repos have none): `#23` public TODO list (skim for bugs), `#19` a tag missing an item (check
1.20.1), `#17` harp/basedrum recipe (reported on 1.21.1 - check 1.20.1), `#20` / `#22` (NeoForge 1.21.1 and
Fabric 1.21 on ARM - likely out of scope), `#21` / `#14` / `#13` (feature requests - out of scope).

### Phase 4 — Verify in-game *(Stav)*
Both clients + both dedicated servers (and `-server` jars); every instrument; looper record/play/redstone,
adapter, cloning, burned records, `/emirecord`; record button on GI screens; parrots; config; keybinds;
save compatibility with worlds from the old Forge and Fabric jars (looper NBT, records).

- **Data-pack burned records** now load through vanilla's `SimpleJsonResourceReloadListener` instead of the
  donor's `stripFullPath`. Check that built-in and data-pack records resolve to the same ids as before
  (`<namespace>:<path>`, no `evenmoreinstruments/records/` prefix, no `.json`), and that `/emirecord` and
  the record items still find them. Expected differences: a file name with extra dots (`my.song.json`) now
  keeps them (`my.song`, was `my`); JSON is parsed strictly; a duplicate id logs an error instead of
  silently overwriting.

### Phase 5 — Cut over
Changelog (API/behaviour changes, new GI 5.2 + Architectury requirement), publish. Donor repos stay archived
as they are.

## Phase 2 notes (what changed against the donors)

- **Registries:** every registry class uses an Architectury `DeferredRegister`; items, blocks, block-entity
  types and the recipe serializer are `RegistrySupplier`s (Forge-donor style, `.get()`), and tab placement
  goes through GI's `Supplier` overloads of `GICreativeModeTabs`.
- **Networking:** `EMIPacketHandler` is a GI `ModPacketHandler` under EMI's namespace (receivers per
  direction, S2C only on a physical client). `LooperPlayStatePacket`
  and `SyncModTagPacket` use the handler's player instead of `Minecraft.getInstance()`; the two client-bodied
  packets and `LooperAdapterItem`'s shift check go through `ClientBridge` (replacing `ClientBulgaria`).
- **Events:** Architectury `PlayerEvent.PLAYER_QUIT` (looper logout), `CommandRegistrationEvent`,
  `LootEvent.MODIFY_LOOT_TABLE` (built-in tables only), `ReloadListenerRegistry` (burned records),
  `ClientGuiEvent.INIT_POST` / `SET_SCREEN` + `ClientScreenInputEvent.KEY_PRESSED_PRE` (record button),
  `KeyMappingRegistry`, `GameInstance.getServer()`. GI's events now return `EventResult`.
- **Burned records:** the Forge donor's vanilla `SimpleJsonResourceReloadListener` replaces the Fabric
  donor's listener + `stripFullPath`; both produce `<namespace>:<path without .json>`, so ids are unchanged.
- **`LooperBlockEntity.getPersistentData()` → `getLooperData()`:** on Forge the old name overrode Forge's own
  method, which the data seam reads through.
- **Null safety:** instrument position/hand and the server instance are null-checked where GI 5.2 now
  marks them nullable.
- **Build:** EMI's Maven group is `com.cstav.evenmoreinstruments`, not `com.cstav` - GI's published modules
  declare bare `com.cstav:fabric`/`:forge`/`:common` capabilities, which clash with this build's own
  projects of the same names (GI change 6 below).

## Decisions

- **Version: 6.2 proposed** (donors are 6.1.4). Only the second number goes up, per Stav's rule that API
  breaks don't bump the major. Set in `gradle.properties`; confirm before release.
- **`PROTOCOL_VERSION`: `2.0`** - fresh, differs from the Forge donor's `1.1`, so old and new refuse each other.
- **Declared license:** the donors declare `All rights reserved` in metadata but ship GPL-3.0 `LICENSE` +
  `NOTICE.md`. Kept as the donors had it; **Stav to confirm** which is meant.

## Known issues / follow-ups

Found in code review on 2026-12-05 and settled the same day:

- **Looper state the save missed** - fixed (`c5f2878`). The channel writes straight into the inserted record's
  tag, but the looper only saved its copy at insertion and in `lock()`: notes written mid-recording and a
  `RepeatTick` synced by the looper adapter were lost on reload. The looper now copies its record on every
  save, and `setRepeatTick` marks it changed. A `RepeatTick` synced onto a burned (data-pack) record is still
  lost on reload, as the channel there comes from the data pack; left as is, being niche.
- **`lockedBy` is not saved** - kept so on purpose. A saved lock can go stale (a crash, a player who never
  returns) and lock a looper for good, which is worse than another player taking over a recording after a
  reload.
- **`LooperUtil.getLooperTagFromEvent`** threw on a note that came neither from an item nor from an instrument
  block - removed (`19e04d7`), as nothing used it. `getFromEvent` already handled that case.
- **`LooperUtil` is now `final`** with a private constructor (`19e04d7`); the changelog lists the API break.
- **Release: GI still resolves from Maven Local** (`buildSrc/.../multiloader-common.gradle`); switch to
  Cursemaven before release (see [Consuming Genshin Instruments](#consuming-genshin-instruments)).

## 1.21.1 port (branch `1.21.1`, from `1.20.1`)

Ported unattended on 2026-12-05/06 against GI 1.21.1 5.2 from Maven Local (GI branch `1.21.1` @ `507def0`).
Loaders: Fabric and NeoForge; Forge is dropped (the `forge` module became `neoforge` in a pure-renames commit).

**Versions** (matching GI 1.21.1 where they overlap): Java 21, NeoForge 21.1.268 (range `[21.1.194,)`),
NeoForm 1.21.1-20240808.144430, FML 4.0.45, Fabric Loader 0.20.1, Fabric API 0.116.19+1.21.1, Architectury
13.0.12, Forge Config API Port 21.1.6, Mod Menu 11.0.5, Parchment 1.21.1 / 2024.11.17, ModDevGradle (as GI),
Loom 1.9. Data pack format 34 (`supported_formats` 34-48).

**Seams and wiring**
- `EMINeoForge(IEventBus, ModContainer)`: Architectury 13 needs no `EventBuses`; the client init registers the
  config through `ModContainer.registerConfig` and sets the keys' conflict context to GI's
  `neoforge.client.InstrumentKeyConflictContext`. Fabric registers the config through FCAP's
  `NeoForgeConfigRegistry`, same file name.
- Protocol refusal: Architectury payloads carry no version, so `neoforge/ProtocolPayload` is a required,
  never-sent `evenmoreinstruments:protocol` payload registered under `PROTOCOL_VERSION` (GI's pattern).
  `PROTOCOL_VERSION` stays 2.0: EMI's packets didn't change, and 1.20.1 and 1.21.1 can't connect anyway.
- `IModDataHelper` on NeoForge keeps `getPersistentData()` (still on block entities and entities, saved as
  `NeoForgeData`). New `loadLegacyData(BlockEntity, CompoundTag)` copies what the block entity doesn't hold
  yet from `ForgeData` (1.20.1 Forge; the NeoForge donor's looper) and from the NeoForge donor's
  `evenmoreinstruments:mod_tag` attachment. No AT for `customPersistentData`. Fabric's is a no-op: its key
  didn't change. Player data from Forge isn't carried over: it is recording state, cleared on logout.
- The parrot mixin now ships on NeoForge too, declared in `neoforge.mods.toml` (no refmap on Mojang names).
- The AT is in Mojang names (NeoForge validates it); the `CriteriaTriggers.register` entry is gone.

**Save compatibility (decisions)**
- Item data moved to data components with the 1.21.1 donors' ids (`burned_media`, `channel`, `looper_pos`,
  `block_instrument_pos`, `looper_tag`), so donor 1.21.1 worlds keep their items.
- 1.20.5's data fixer leaves EMI's old item NBT in `minecraft:custom_data`. `LegacyItemData` moves it into the
  components from `verifyComponentsAfterLoad` (records, looper adapters), so it happens once, whenever a stack
  loads. An instrument's looper tag can sit on any mod's item, so EMI only reads it there (fallback in
  `LooperUtil.looperTag`) and drops it on unpairing.
- A 1.20.1 looper stores its record as a 1.20.1 item compound; vanilla's fixer doesn't know that tag, so
  `LooperBlockEntity.readRecord` runs it through the data fixer (`ITEM_STACK`, from data version 3465).
- 1.20.1 block positions are `{X, Y, Z}` compounds; 1.20.5 writes int arrays. `CommonUtil.readBlockPos` reads
  both; EMI writes the new form.
- `LooperChannel` is now a view over a copy of the record's `channel` component and writes each change back
  (`CustomData` is immutable), instead of mutating the item's tag in place.
- Not carried over: the Forge donor's 1.21.1 worlds (Forge is no longer a target), Forge-era player recording
  state.

**Interaction:** vanilla split `Block#use` into `useItemOn` / `useWithoutItem`. The looper runs its whole
1.20.1 chain from `useItemOn` (empty hand included) and maps the result, so behaviour is unchanged; the
keyboard stand overrides `useWithoutItem`. The blocks with block entities got their `MapCodec`s.

**Namespaced ids (Stav's decision):** where 1.21.1 newly takes a namespaced id, EMI's moved into its
namespace. The trigger `evenmoreinstruments_record_injected` is now `evenmoreinstruments:record_injected`
(registered in `Registries.TRIGGER_TYPE`). Game rules are still plain strings on 1.21.1 (`GameRules.register`
takes a `String`; the primers list no change), so `evenmoreinstruments_looperMaxNotes` stays. The gametest
mod id `evenmoreinstruments_gametest` is a Fabric mod id and can't take a namespace.

**Donor findings (1.20.1 -> 1.21.1 branches)**
- Forge donor: same component ids (its `CHANNNEL` field is a typo, the id is `channel`); looper data under
  `ForgeData`; writable record `stacksTo(16)` in properties; mutates `CustomData` through `getUnsafe()`.
- Fabric donor: `KotoBlock`'s codec builds a `KeyboardBlock`; `KeyboardStandBlock` overrides `useItemOn`
  where `useWithoutItem` was meant; keeps `tags/items` and `minecraft/tags/blocks` folders that 1.21 no longer
  loads; also uses `getUnsafe()`. None of these were copied.
- NeoForge donor: instrument block mod tag in the `evenmoreinstruments:mod_tag` attachment, player recording
  state in `evenmoreinstruments:recording`; looper data under `ForgeData`. Read by `loadLegacyData` above.

**Tests:** GameTests port to 1.21 (mock connections are `EmbeddedChannel`s, payloads arrive as Architectury's
`BufCustomPacketPayload`) and gain `LegacyDataTests` and `RecipeTests` (69 tests). `tools/test-driver` has a NeoForge entry; its
`build.sh` reads GI's driver through git from GI's branch of the same name, so GI's checkout can be elsewhere.

## 1.21.11 port (branch `1.21.11`, from `1.21.1`)

Ported unattended on 2026-12-06 against GI 1.21.11 5.2 from Maven Local (GI branch `1.21.11` @ `a3a39f3`),
covering the vanilla steps 1.21.2 through 1.21.11. No donor goes past 1.21.1 (`git ls-remote`: Forge and
Fabric stop at `1.21.1`, NeoForge has only `master`), so the vanilla primers, GI's own 1.21.11 diff and the
game's sources were the map.

**Versions** (matching GI 1.21.11 where they overlap): Java 21 (built with `temurin-21`), NeoForge 21.11.48
(range `[21.11.48,)`), NeoForm 1.21.11-20251209.172050, FML 10.0.36, Fabric Loader 0.20.1, Fabric API
0.141.7+1.21.11, Architectury 19.0.1, Forge Config API Port 21.11.1 (its Fabric API is now
`fuzs.forgeconfigapiport.fabric.api.v5.ConfigRegistry`), Mod Menu 17.0.1, Parchment 1.21.11 / 2025.12.20,
Loom 1.13.6, ModDevGradle 2.0.123, Gradle 8.14.3. Data pack format 34 to 94 (`min_format`/`max_format` too).

**Save compatibility (decisions)**
- Game rules became a registry in 1.21.11, with namespaced ids. `evenmoreinstruments_looperMaxNotes` is now
  `evenmoreinstruments:looper_max_notes` (any integer; negative is uncapped). Vanilla's `GameRuleRegistryFix`
  renames only its own rules, and the game drops unknown ones, so `LegacyGameRuleInjector` (on
  `LevelSettings.parse`) hands the level data to `ModGameRules.migrateLegacyRules`, which renames the rule and
  turns its string value into an int. Checked on NeoForge with a 1.21.1 world (128 carried over). The lang keys
  are now `gamerule.evenmoreinstruments.looper_max_notes(.description)`.
- `Item#verifyComponentsAfterLoad` is gone (1.21.5). `LegacyDataTests`' item migration now runs from
  `LegacyItemDataInjector`, on the `ItemStack` constructor every loaded stack goes through, calling the item's
  `ILegacyDataItem.migrateLegacyData` (records, looper adapters). Same timing as before.
- The looper's record is raw NBT in its mod tag, which the game's data fixers never see. 1.21.1 records would
  otherwise reach 1.21.11's codecs in the 1.21.1 format (e.g. a JSON-string `custom_name`). The looper now saves
  `RecordDataVersion` next to `Record`, and `readRecord` fixes the record up from it: 1.21.1's version (3955)
  when it is missing, 1.20.1's (3465) for the old item format, as before.
- Block entities and entities save through `ValueInput`/`ValueOutput` (1.21.6). Fabric's NBT injectors store
  the mod tag with `CompoundTag.CODEC` under the same keys; NeoForge still has `getPersistentData()`
  (`NeoForgeData`), and `loadLegacyData(BlockEntity, ValueInput)` reads `ForgeData` and the donor attachment.
- Removal hooks (1.21.5 split `onRemove`): the looper pops its record in `preRemoveSideEffects` (it isn't a
  container that vanilla empties itself); double instruments remove their other half and the keyboard stand
  drops its keyboard in `affectNeighborsAfterRemoval`. That runs only when the block changes, where
  `onRemove` ran on any state change that replaced the block, which is all those blocks needed.

**Other changes**
- `InteractionResult` is one sealed type (1.21.2): `ItemInteractionResult`/`InteractionResultHolder` are gone,
  `CONSUME_PARTIAL` became `CONSUME`, and "pass to the empty-hand interaction" is `TRY_WITH_EMPTY_HAND`.
- Items and blocks take their id in `Properties.setId`; block items `useBlockDescriptionPrefix()`. The
  instrument items lost their no-`Properties` constructors (GI's did too).
- `BlockEntityType.Builder` is gone: the constructor is widened by the AT/access widener.
- Item model definitions in `assets/evenmoreinstruments/items` (1.21.4); the saxophone and trombone switch to
  their played models on GI's `genshinstrument:instrument_open` condition instead of model `overrides`.
- Recipes take plain ids and `#tags` as ingredients (1.21.2). An ingredient list of tags isn't allowed any more,
  so the bass instrument's logs/planks became the item tag `evenmoreinstruments:bass_base_blocks`. The basedrum
  recipe referenced `evenmoreinstruments:basedrum_base_blocks`, which existed only as a block tag: on 1.21.1
  the ingredient was silently empty (likely donor issue `#17`), on 1.21.11 the recipe fails to load, so the
  item tag now exists with the same blocks.
- Key mappings take a `KeyMapping.Category` (1.21.9): `evenmoreinstruments:keymaps`, registered by each loader
  (`KeyMapping.Category.register` on Fabric, `RegisterKeyMappingsEvent.registerCategory` on NeoForge); its lang
  key is `key.category.evenmoreinstruments.keymaps`. Screens get `KeyEvent`s.
- `PROTOCOL_VERSION` stays 2.0: EMI's packets didn't change, and 1.21.1 and 1.21.11 can't connect anyway.

**Tests:** GameTests move to Fabric's 1.21.5 API (`net.fabricmc.fabric.api.gametest.v1.GameTest`, empty
structure by default, batches by test environment). `EMIGameTestUtil.check` throws a `GameTestAssertException`
subclass so `succeedWhen` keeps retrying. 71 tests (new: a 1.21.1 looper record is data-fixed and resaved with
its version). `tools/test-driver` builds against 1.21.11 (key input through `KeyboardHandler`'s private
`keyPress`, `MouseButtonEvent`s, registry game rules).

## 26.2 port (branch `26.2`, from `1.21.11`)

Ported unattended on 2026-12-12 against GI 26.2 5.2 from Maven Local (GI branch `26.2` @ `71a74a0`), covering 26.1,
26.1.1/2 and 26.2. No donor goes past 1.21.1 (`git ls-remote`: Forge and Fabric stop at `1.21.1`, NeoForge has only
`master`), so they add nothing. The `26.3` branch's port (from 1.21.11, through 26.1 and 26.2, tested in game) already
holds nearly all of this step, so the port applied `1.21.11..26.3` and walked back what only 26.3 has, checked
against the 26.2 client jar, NeoForge 26.2.0.95 and Architectury 21.2.14 (and NeoForge's 26.2 primer). This makes
26.2 the exception to porting each branch from the one below it in the chain, as GI's 26.2 is.

**Versions** (matching GI 26.2 where they overlap): Java 25 (built with `temurin-25`), NeoForge 26.2.0.95 (range
`[26.2.0.95,)`, the build version, as GI's), NeoForm 26.2-2, FML 11.0.16, Mixin (compile only)
`net.fabricmc:sponge-mixin` 0.17.4+mixin.0.8.7 (NeoForge 26.2.0.95's POM), Fabric Loader 0.20.1, Fabric API
0.161.1+26.2, Architectury 21.2.14 (the 26.2 line), Forge Config API Port 26.2.1, Mod Menu 20.0.5, Loom 1.18.4,
ModDevGradle 2.0.149, Gradle 9.7.1, no Parchment. Minecraft range `[26.2, 26.3)` (Fabric `~26.2`). Pack format
88-107 (26.2 is resource format 88, data format 107.1), in `min_format`/`max_format` only.

**Taken from the 26.3 port** (all of it 26.1 or 26.2 vanilla): the unobfuscated build (no remapping, no refmap,
plain `jar`, `accessWidener v2 official`, no `BlockEntityType` constructor entries in the AT/access widener, public
since 26.2), `bannerFile`/`iconFile` in `neoforge.mods.toml` (NeoForge 26.2 reads them), the game rules' saved data
and `LegacyGameRuleInjector` on `SavedDataStorage#readTagFromDisk`, Fabric's stack-size mixin on `ItemInstance`,
`Player#sendOverlayMessage`, `Level#getRandom()`, `ChunkPos.containing`, `/emirecord`'s path check through
`FileUtil.decomposePath`/`resolvePath`, `RecordCloningRecipe`'s codec-record `RecipeSerializer` (`INSTANCE`,
`MAP_CODEC`, `STREAM_CODEC`, no `category` in its JSON, `assemble` without registries), the criteria packages
(`advancements.triggers`, `advancements.predicates`), `Minecraft.gui.setScreen`, mixin configs at `JAVA_25`, and the
four trumpet note block instrument items with their models, recipes and `trumpet*_base_blocks` tags (26.2 has the
trumpet `NoteBlockInstrument`s). GameTests: `EMIGameTestUtil.succeeded`/`succeededOnServer`, `EntityTypes.ITEM`,
`assemble` without registries and the game rule file fix test; 93 tests, all passing.

**Walked back to 1.21.11's** (26.3 only):
- **Blocks keep `codec()`** and their `CODEC` fields: `BlockBehaviour#codec()` is still abstract on 26.2.
- **Redstone:** 26.2 has no `BlockBehaviour#shouldRedstoneWireConnectTo`, and NeoForge 26.2 still has
  `IBlockExtension#canConnectRedstone`, so `IRedstoneWireConnector`, `LooperBlock`'s two `canConnectRedstone`
  methods and Fabric's `RedstoneWireConnectorInjector` (`RedStoneWireBlock#shouldConnectTo(BlockState, Direction)`)
  stay.
- **Block loot tables** keep the pool `conditions` list (`"condition": "minecraft:survives_explosion"`, `rolls`
  1.0): 26.2's own loot tables (e.g. the jukebox) still use it; the single-`condition` format is 26.3's.
- **`RecordInjectedTrigger.TriggerInstance#player`** stays `Optional<ContextAwarePredicate>` through
  `EntityPredicate.ADVANCEMENT_CODEC` (now in `advancements.predicates.entity`); 26.3 made it a loot condition.
- **Keys** stay GLFW (`InputConstants.Type.KEYSYM`, `GLFW_KEY_RIGHT_ALT`, `GLFW_KEY_GRAVE_ACCENT`): 26.2 still
  ships `lwjgl-glfw`; SDL is 26.3's (not 26.1's).
- **Architectury 21's `LootEvent.MODIFY_LOOT_TABLE`** has only the deprecated `(key, context, builtin)` method
  abstract (22 makes the one taking the registries abstract), so the listener stays a three-argument lambda, with
  the removal warning suppressed on `ModLootTables.register`.
- `RecordedNote`'s stream codec needs no deprecation suppression (`FriendlyByteBuf#readEnum`/`writeEnum` are
  deprecated only on 26.3). `LooperRedstoneTests` uses `RedStoneWireBlock` (renamed in 26.3).
- **Test driver:** 26.3's Minecraft API (`gui.hud`, `gui.screen()`, `LevelSettings.DifficultySettings`, property
  values, chat `GuiMessage` package), with 1.21.11's GLFW key input (`KeyboardHandler`'s private `keyPress`,
  `glfwGetKeyScancode`), mouse button 0, `SwingSource.CLIENT` and `swing(hand)`; NeoForge `pack.mcmeta` 88-107.

**Save compatibility:** as 26.3. A 1.21.1 world's game rule is renamed as vanilla's file fix moves it into
`game_rules.dat` (`LegacyDataTests`); item and block-entity data keep their format, NeoForge still saves mod data
under `NeoForgeData`, and the looper record path (`RecordDataVersion`) is unchanged. `PROTOCOL_VERSION` stays 2.0.

**API changes (EMI public API, against 1.21.11; 6.2 already marks the 1.21.11 breaks)**
- `RecordCloningRecipe` has no constructor taking a `CraftingBookCategory`; it exposes `INSTANCE`, `MAP_CODEC` and
  `STREAM_CODEC`, and `assemble` takes no registries.
- `RecordInjectedTrigger` and `ModCriteria` follow vanilla's moved criteria packages (`ContextAwarePredicate`,
  `EntityPredicate`, `ItemPredicate`, `SimpleCriterionTrigger`, `CriterionTrigger`).
- `ModGameRules.migrateLegacyRules` takes `(DataFixTypes, CompoundTag)` and changes the tag in place.
- Unlike 26.3: blocks keep `CODEC`/`codec()`, `IRedstoneWireConnector` stays, and the trigger's `player` stays a
  `ContextAwarePredicate`.

Not checked: Create's recipes on 26.2 (Create has no 26.x release); without Create they don't load and no
`Parsing error` is logged.

## Typed data (6.2, after the port)

EMI's untyped NBT "mod tag" storage was replaced with typed, codec-backed data (Stav's decision), on 1.21.1,
1.21.11 and 26.3. Everything older versions saved is still read, once, as the data loads.

| Data | Before | Now |
|---|---|---|
| Instrument item's looper | `looper_tag` component holding `CustomData` `{pos: [I; x, y, z]}` | `looper_tag` component typed `LooperLink`, same id and saved shape; 1.20.1's `custom_data` `evenmoreinstruments.looper` still read |
| EMI block instrument's looper | mod tag `{looper: {pos}}`: Fabric root `evenmoreinstruments`, NeoForge `NeoForgeData.evenmoreinstruments` | `LooperPos` int array at the block entity's root |
| Other mods' block instrument's looper | same mod tag, kept by Fabric's `BlockEntityNBTInjector` on every block entity | `evenmoreinstruments:looper_link` attachment (`{pos: [I; ...]}`), both loaders |
| Looper's own state | `Ticks`, `Recording`, `Record` in Fabric's root `evenmoreinstruments` / NeoForge's `NeoForgeData` | the same keys at the looper's root |
| Player's recording state | `{Recording, LooperPos}`: Fabric root `evenmoreinstruments:instrument_caps`, NeoForge `NeoForgeData.evenmoreinstruments` | `evenmoreinstruments:recording_looper` attachment, not saved |

- **Old layouts read on load** (`LegacyBlockEntityData`): Fabric's root key (1.20.1, donor, port), `NeoForgeData`
  (port), `ForgeData` (Forge 1.20.1, NeoForge donor), the NeoForge donor's `evenmoreinstruments:mod_tag`
  attachment; `{X, Y, Z}` positions too. NeoForge keeps saving its persistent data by itself, so EMI removes its
  old keys from it as the block entity loads (`IModDataHelper.dropLegacyData`); vanilla drops Fabric's unknown root
  keys on the next save. Other mods' block entities can only be reached by a mixin: the common, load-only
  `LegacyLooperLinkInjector` runs on both loaders at the return of `BlockEntity.loadWithComponents`, after the
  loader reads attachments (which would replace the link), and reads every old location, so Forge 1.20.1 and
  NeoForge worlds keep other mods' links too. It skips EMI's own block entities, which read theirs themselves.
  NeoForge doesn't keep `ForgeData` (an unknown root key) or the donor's unregistered `mod_tag` attachment: it
  logs an error for the attachment and skips it, so both are gone after the next save.
- **A looper saved before records existed** (its footage under `channel` etc.) keeps that footage as
  `LegacyChannel` at its root until a writable record is inserted, which burns it as before.
- **Recording state is not saved** (decision): it is session state, cleared on quit and respawn, so old data is
  dropped (NeoForge's `NeoForgeData.evenmoreinstruments` is removed when the player joins).
- **Sync:** NeoForge 21.1.194 can't sync attachments (21.11 can, but one path for both versions is kept), so `SyncLooperLinkPacket(pos, Optional<looperPos>)`
  replaces `SyncModTagPacket` and goes to every player tracking the block. EMI's own instruments also carry
  `LooperPos` in their chunk update tag. `PROTOCOL_VERSION` stays 2.0: no 6.2 release has shipped this protocol.
- **API (plugin mods):** `LooperUtil`'s looper tag methods became `getLooperLink`/`hasLooperLink`/
  `createLooperLink`/`remLooperLink`/`syncLooperLink`/`storeLooperLink`, split into `ItemLooperLinks` and
  `BlockLooperLinks`; these, `LooperUtil`, `LooperLink` (now in `block`) and the legacy readers (now in
  `util.migration`) moved packages; `IModDataHelper`, `EMIMain.modTag`,
  `LooperBlockEntity.getLooperData`, `SyncModTagPacket` and `ModInstrumentBlockEntity.syncToClients` are gone;
  `ModDataComponents.LOOPER_TAG` is `LOOPER_LINK`.
- **1.21.11:** block entities load through `ValueInput`, so `LegacyBlockEntityData.readLegacyRoot` copies the old
  locations out of it first. `RecordDataVersion` is saved at the root beside `Record`; the 1.21.11 port saved it
  in the old locations, and it is read from the same place as the record. The NeoForge attachment serializes
  with `LooperLink.MAP_CODEC` (21.11 takes a `MapCodec`). 26.2 is the same as 1.21.11.
- **Tests:** `LooperLinkTest`, `LegacyBlockEntityDataTest` (unit); `LegacyDataTests` loads a fixture of every
  old block entity layout, and the 1.21.1 item shape; `NbtRoundTripTests` checks the saved shapes.

### Typed record channel

The record's `channel` component, burned record JSON files (data pack and the world's `generated/` folder),
`/emirecord save`/`burn` and every migration share one `RecordChannel.CODEC` (`RecordedNote` per note) and a
`StreamCodec` for the network.

- **The format keeps its shape**, NBT or JSON: the same keys and nesting, optional keys left out exactly
  where they were. `Writable` is a boolean (JSON `true`/`false`, NBT `1b`/`0b`; JSON `0`/`1` still read) and is
  always written; `InstrumentId` and `RepeatTick` are left out until set; `Notes` is left out when empty, so an
  empty writable record is `{Writable: 1b}`. A note's `NoteType` stays absent on built-in records and notes from
  before held notes; tapped notes are written `TAPPED` (`REGULAR` still reads as tapped), and `HeldPhase` is only
  on held notes. `BurnedRecordsTest` decodes and re-encodes every built-in record and two old `generated/` files and
  compares the JSON strictly (number kinds included).
- **Reading is lenient**, as records sit in inventories: a key it can't read counts as absent, an unknown
  `NoteType` reads as absent (tapped), a missing `Writable` as not writable. A data pack record that fails to parse is logged and skipped.
- **Recording is no longer O(n²).** Before, every note copied the whole channel into a new `CustomData`.
  `LooperChannel` is now a mutable buffer: a note is one list append (and its tick index entry); the immutable
  `RecordChannel` is written to the record only on `flush()`, which the looper calls when recording stops
  (`lock`), in `saveAdditional`, in `getTheItem`/`splitTheItem` (hoppers, drops, taking the record) and in
  `popRecord`. Each flush is O(n) and happens only when something changed.
- **Playback** skips a channel without an `InstrumentId` (only hand-made records lack one) instead of failing.
- **API (plugin mods):** `ModDataComponents.CHANNEL` is `DataComponentType<RecordChannel>`; `RecordRepository`
  stores and returns `RecordChannel`; `LooperChannel` lost `tag()` and gained `snapshot()`/`flush()`, its
  `instrumentId()` is an `Optional`, and its volume helpers moved to `RecordedNote`; `LooperBlockEntity`'s
  `playNoteSound`/`playHeldSound` take a `RecordedNote` and `metaFromNoteTag` became `metaFromNote`;
  `LegacyLooperMigration.migrate` and `LooperBlockEntity.takeLegacyChannel` return `RecordChannel`.
