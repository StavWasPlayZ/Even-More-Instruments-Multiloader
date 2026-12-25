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

## 26.3 port (branch `26.3`, from `1.21.11`)

Ported unattended on 2026-12-06 against GI 26.3 5.2 from Maven Local (GI branch `26.3` @ `d0b09c3`), covering
26.1, 26.2 and 26.3. No donor goes past 1.21.1 (`git ls-remote`: Forge and Fabric stop at `1.21.1`, NeoForge
has only `master`), so the vanilla primers, GI's own 26.3 diff and the game's sources were the map.

**Versions** (matching GI 26.3 where they overlap): Java 25 (built with `temurin-25`), NeoForge 26.3.0.119
(range `[26.3.0.119,)`), NeoForm 26.3-1, FML 12.0.17, Fabric Loader 0.20.1, Fabric API 0.169.0+26.3,
Architectury 22.1.7, Forge Config API Port 26.3.1, Mod Menu 21.0.2, Loom 1.18.4 (plugin
`net.fabricmc.fabric-loom`), ModDevGradle 2.0.149, Gradle 9.7.1, no Parchment. Data pack format 94 to
97-121 (`min_format`/`max_format`). Mixin configs at `JAVA_25`.

**Build:** 26.x ships unobfuscated. Loom no longer remaps: `modImplementation`/`modLocalRuntime` became
`implementation`/`localRuntime`, there is no refmap, the shipped jar is `jar` (not `remapJar`), and the access
widener header is `accessWidener v2 official`. Parchment is gone (nothing to map). The AT/access widener lost
the `BlockEntityType` constructor entries (public since 26.2); the `CreativeModeTabs` keys and
`Screen#removeWidget` stay. Beware: the NeoForm sources jar MDG builds has EMI's AT applied, so it shows those
members as public; check access against Loom's `minecraft-common.jar` instead. NeoForge's `mods.toml` replaces
`logoFile` with `bannerFile`/`iconFile`/`iconBlur`.

**Save compatibility (decisions)**
- Game rules moved out of `level.dat` into their own saved data, `data/minecraft/game_rules.dat` (26.1).
  Vanilla's `LevelDatToSavedDataFileFix` moves an old world's rules there, other mods' rules included, and
  `LevelSettings.parse` no longer sees them. `LegacyGameRuleInjector` now hooks the return of
  `SavedDataStorage#readTagFromDisk` and hands `SAVED_DATA_GAME_RULES` data to
  `ModGameRules.migrateLegacyRules(DataFixTypes, CompoundTag)`, which renames 1.21.1's
  `evenmoreinstruments_looperMaxNotes` (a string) to `evenmoreinstruments:looper_max_notes` (an int). 1.21.11
  worlds already have the new id and the file fix carries it over. Checked by `LegacyDataTests`.
- Block loot tables changed format: a pool's `conditions` list became a single `condition` (`type` instead of
  `condition`), and `rolls` is a plain int. Old fields are ignored without a parsing error, so the four block
  loot tables would have lost their explosion-survival condition: rewritten in the new format (as vanilla's
  jukebox).
- Item and block-entity data didn't change format; NeoForge still saves mod data under `NeoForgeData`, and the
  1.21.11 looper record path (`RecordDataVersion`) is unchanged.

**API changes (EMI public API; breaking, version 6.2 already marks the 1.21.11 breaks)**
- `IRedstoneWireConnector` is gone, and with it Fabric's `RedstoneWireConnectorInjector`: vanilla 26.x has
  `BlockBehaviour#shouldRedstoneWireConnectTo`, and NeoForge 26.3 dropped `canConnectRedstone`.
  `LooperBlock` overrides the vanilla hook (connects only on the play side).
- `RecordCloningRecipe` has no constructor taking a `CraftingBookCategory` (26.x `CustomRecipe` is always
  misc); it exposes `INSTANCE`, `MAP_CODEC` and `STREAM_CODEC`, since `RecipeSerializer` is now a record of
  codecs. Its recipe JSON lost `category`.
- `RecordInjectedTrigger.TriggerInstance#player` is an `Optional<Holder<LootItemCondition>>` (26.x criteria
  take loot conditions); the advancement packages moved (`advancements.triggers`, `advancements.predicates`).
- The blocks lost their `CODEC` fields (26.x blocks have no `codec()`).
- `ModGameRules.migrateLegacyRules` takes `(DataFixTypes, CompoundTag)` and changes the tag in place.

**Other changes**
- Fabric's stack-size mixin moved to `ItemInstance#getMaxStackSize`, the default method `ItemStack` inherits since
  26.1; NeoForge still routes it through `IItemExtension#getMaxStackSize(ItemStack)`.
- Overlay messages: `Player#sendOverlayMessage` replaces `displayClientMessage(..., true)`. `Level#random` is
  protected (`getRandom()`). `FileUtil.createPathToResource` is gone: `/emirecord`'s path check uses
  `decomposePath`/`isPathPartPortable`/`resolvePath`, as vanilla's structure templates do.
- Architectury 22's `LootEvent.MODIFY_LOOT_TABLE` also passes the registries.
- Client: screens open through `Minecraft.gui.setScreen`; key mappings are SDL scancodes
  (`InputConstants.Type.KEYBOARD`, `KEY_RALT`, `KEY_GRAVE`), which keep the same default keys.
- `PROTOCOL_VERSION` stays 2.0: EMI's packets didn't change, and 1.21.11 and 26.3 can't connect anyway.
- 26.x's four trumpet note block instruments (`TRUMPET` and its exposed, weathered and oxidized forms, played on
  copper blocks) get note block instrument items like the other tunable instruments, since `ModItems` registers
  one per value: decided to complete that design rather than skip them. Each has the shared item model and a
  recipe of string, note block and an item tag `trumpet*_base_blocks` holding that stage's copper block and its
  waxed form (vanilla gives both the same instrument).
- Not checked: Create's recipes and their load conditions on 26.3 (no Create for 26.3); without Create they
  don't load and no `Parsing error` is logged.

**Tests:** `ItemStack#useOn` now returns a `Success` carrying the transformed held item, so tests compare
`InteractionResult`s through `EMIGameTestUtil.succeeded` (a `Success` with `SUCCESS`'s swing source) instead of
`==`. 73 tests (new: a 1.21.1 world's game rule, as the file fix moves it into `game_rules.dat`, is renamed when
the saved data loads). `tools/test-driver` builds against 26.3 (SDL key codes and mouse buttons, `Minecraft.gui`
screen and HUD, `LevelSettings` without game rules, Java 25).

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
  with `LooperLink.MAP_CODEC` (21.11 takes a `MapCodec`). 26.3 is the same as 1.21.11.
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

## 26.4 port (branch `26.4`, from `typed-channel/26.3`)

Ported unattended on 2026-12-11 against GI 26.4 5.2 from Maven Local (GI branch `26.4` @ `05f1391`), from
`typed-channel/26.3` (26.3 with the typed data and typed record channel, PR #20). One version step. No donor goes
past 1.21.1, and neither the NeoForge primers nor Fabric's porting guide had a 26.4 page yet (both stop at 26.3),
so the compiler, the game's sources (26.3 against 26.4) and GI's own 26.4 port were the map.

**Versions** (matching GI 26.4): Java 25, NeoForge 26.4.0.5-beta (range `[26.4.0.5-beta,)`), NeoForm 26.4-1,
Fabric Loader 0.20.1, Fabric API 0.169.3+26.4, Architectury 23.0.1, Forge Config API Port 26.4.1, Mod Menu
22.0.0-rc.1, Mixin (common, compile-only) 0.17.5+mixin.0.8.7, Loom 1.19.7, ModDevGradle 2.0.150, Gradle 9.9.3
(wrapper jar and scripts from GI's 26.4 branch). `pack.mcmeta` declares `min_format` 104 / `max_format` 129.

**NeoForge pin (decision, as GI):** Architectury 23.0.1 subscribes to `RenderGuiEvent`, which NeoForge renamed to
`RenderHudEvent` in 26.4.0.6-beta; on that build and later Architectury's mod construction fails
(`NoClassDefFoundError: RenderGuiEvent$Post`). EMI builds on 26.4.0.5-beta, the newest build Architectury runs on,
and keeps the open range like GI: bump both once Architectury ships a fix.

**Changes**
- **Config:** Forge Config API Port 26.4 is its v6 API and no longer carries FML's `ModConfig` on Fabric:
  `EMIFabricClient` registers through `fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry` with FCAP's own
  `fuzs.forgeconfigapiport.fabric.fml.config.ModConfig.Type`. Common no longer compiles against FML
  (`fml_version` is gone); it never used `ModConfig` itself.
- **Block sounds are a registry (26.4):** `SoundType` is gone; `Properties.sound` takes a
  `ResourceKey<BlockSoundSet>` (`BlockSoundSets.WOOD` for the instrument blocks).
- **Commands (26.4):** the server keeps a parsed tree (`Commands.parseBox()`/`suggestionBox()`) instead of a
  `CommandDispatcher`, and suggestions must be one of vanilla's types: a bare `SuggestionProvider` lambda fails
  the server's start (`Invalid suggestion type`). `/emirecord`'s record ids suggest through
  `SuggestionProviders.serverOnly`, with `SuggestionContext.suggestResource` (was
  `SharedSuggestionProvider.suggestResource`); permission levels moved to `CommandPermissionLevels`.
  `save`'s argument is renamed `name` (decision, unattended): NeoForge's `CommandHelper.mergeCommandNode` caches
  copies of the 26.4 suggestion tree by node equality, which ignores suggestions while every node shares one
  placeholder command, so `remove`'s `record` leaf got `save`'s copy and lost its suggestions. Only `save`'s
  usage hint changes.
- **Game rules (26.4):** a rule's argument is a `SerializableArgument.ContextFree`: `looper_max_notes` takes
  `new IntegerArgument(MinMaxBounds.Bounds.any())` (any integer, as before).
- **Registry lookups (26.4):** `ValueInput.lookup()` and `BlockEntity.getUpdateTag` use `HolderGetter.Provider`
  (`HolderLookup.Provider` extends it), so `LooperBlockEntity.readRecord` and
  `ModInstrumentBlockEntity.getUpdateTag` take one.
- **GI 26.4's API breaks** (`renderInstrument`, `NoteButtonRenderer.render`, `extractContents`, `AbstractCycleButton`
  callbacks, `resolveAndSelectSound`, `IConfigHelper.registerClient`, `GridInstrumentScreen.addNotes`, the removed
  `InstrumentEntityData.getModTag`): EMI's client code already met them on `typed-channel/26.3` (its screens
  implement `addNotes` and override none of the changed methods; the test driver reads `getOpenState`), so nothing
  changed there.
- **Not changed:** item and block-entity data, attachments, record channel format, networking
  (`PROTOCOL_VERSION` stays 2.0; 26.3 and 26.4 can't connect anyway), recipes, loot tables, advancements, tags and
  assets (vanilla's data and asset formats didn't change for the kinds EMI ships), mixins (their targets are
  unchanged; `Parrot#aiStep` is the same method).
- **Not checked:** Create's recipes (no Create for 26.4).

**Save compatibility:** no data format changed, so 26.3 worlds and records load as they are.

**API changes (EMI public API):** `ModInstrumentBlockEntity.getUpdateTag` takes a `HolderGetter.Provider`
(vanilla's signature).

**Tests:** 89 GameTests, unchanged. `RecordCommandTests` runs commands through `Commands.parseBox()` and
`ContextChain.executeAll`, which still throws the command's error as the dispatcher did. `tools/test-driver`
builds against 26.4: `suggest` goes through `ClientPacketListener.commandSuggestions()`, `AbstractWidget.visible`
is read through `isVisible()`, and `KeyEvent` takes a `repeat` flag.

### 26.4.1 (same branch)

On 2026-12-25 the branch moved to Minecraft 26.4.1 (a hotfix release), matching GI 26.4.1 5.2.2 (GI branch `26.4` @
`2825e90`): `minecraft_version` 26.4.1, NeoForm 26.4.1-1, Fabric API 0.170.1+26.4.1, GI artifacts
`genshinstrument-<loader>-26.4.1` 5.2.2. No code changed. Goal (Stav): one jar per loader for 26.4 and 26.4.1, so
every minimum stays at 26.4's: `minecraft_version_range` `[26.4, 26.5)` (Fabric `~26.4`), Fabric Loader `>=0.20.0`,
`fabric-api` `*`, Architectury `>=23.0.1`, NeoForge `[26.4.0.5-beta,)`, and GI `>=5.2` (decision: Fabric's
`genshinstrument` dependency read `>=${genshinstrument_version}`, which would have become `>=5.2.2` and refused
GI 5.2 on 26.4; it now reads the new `genshinstrument_fabric_version_range`). The jars are named `...-26.4.1-...`.
NeoForge stays on 26.4.0.5-beta, so its jar runs on MC 26.4 only (as GI's).
