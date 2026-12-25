# In-game tests - 26.4 multiloader

## Automated system tests (Fabric GameTest)

`fabric/src/gametest/` is a test-only mod (`evenmoreinstruments_gametest`, not shipped, not on the
`runClient`/`runServer` classpath). It uses real `ServerPlayer` mock players
(`GameTestHelper.makeMockServerPlayerInLevel`, always in creative); packets sent to them are read back
from their connection's outbound buffer (an `EmbeddedChannel` since 1.20.2; Architectury wraps each payload in
its `BufCustomPacketPayload`) by channel id (`evenmoreinstruments:<packet class name, lowercased>`).
Client-to-server packets are driven through `handle(player)`, and notes are played through Genshin
Instruments' `NoteSoundPacketUtil`, so the real note events reach the looper.

Run headless (no window):

```
JAVA_HOME=$HOME/.jdks/temurin-25 ./gradlew :fabric:runGametest
```

Exit code 0 and `All 93 required tests passed :)` in the log; JUnit report at
`fabric/build/gametest/report.xml`. The world is created in `fabric/build/gametest/`.
Tests changing shared state (game rules, `/emirecord`) run in their own batches: since 1.21.5 tests are
batched by test environment (`fabric/src/gametest/resources/data/evenmoreinstruments_gametest/test_environment`),
and the game rule environments set `evenmoreinstruments:looper_max_notes` themselves.
The log must show no `Parsing error` lines: the Create recipes and their advancement load only with Create
(`fabric:load_conditions` here, `neoforge:conditions` on NeoForge).

| Class | Covers |
|---|---|
| `LooperRecordingTests` | Recording end to end: writable record, pairing a guitar on the looper, record packet, notes, stop (notes, `InstrumentId`, `Writable`, `RepeatTick`, burned record, playing, player flag cleared, guitar left with no data; removing the looper tag keeps the item's other custom data); a looper locked by one player ignores another's notes and refuses their record press; `evenmoreinstruments:looper_max_notes` caps notes, and -1 uncaps them; a record ejected mid-recording loses its partial notes, and the emptied looper drops its channel and recording state (also after a reload, healing loopers saved that way); leaving or stopping after pressing record but before the first note; the instrument leaving the hand stops the recording; respawning releases the looper; a looper reloaded mid-recording keeps its notes |
| `BurnedRecordTests` | The 5 built-in records load; every note's sound type and index exist in Genshin Instruments' registrars; each burned record item resolves and plays in a looper |
| `LooperAdapterTests` | Use without a player (dispenser) passes; pairing either koto half links both halves and syncs both, also to another player tracking the chunk (`SyncLooperLinkPacket`); stopping a recording on the koto unpairs both halves, saves no `LooperPos` and syncs both; syncing loopers needs footage in both, and the synced `RepeatTick` is saved (chunk marked for saving); a lone koto half paired to a looper that is gone loses its link |
| `LooperRedstoneTests` | A pulse toggles playing, a held signal doesn't toggle again, and doesn't play a looper whose record was ejected; comparator reads 15 while playing; wire connects only on the play side |
| `LooperRecordDropTests` | The record drops when the looper is removed without a player, and once when a player breaks it |
| `InstrumentTests` | Koto placement (both halves, facing, part; needs a floor and a free side); breaking either half removes both and drops one koto; keyboard stand gets a keyboard (taken only from a survival player's hand) and only opens with it, keeps it when turned and drops it when broken; the violin needs its bow |
| `NbtRoundTripTests` | Looper (record, ticks, channel; also empty) survives save and load, saved at its root; EMI instruments' looper link saves as `LooperPos` and reaches a client copy through the update tag; another mod's block entity (a barrel) keeps its link in the `evenmoreinstruments:looper_link` attachment; the player's recording state is not saved; a looper saved before records existed keeps its footage as `LegacyChannel` through saves and burns it into an inserted writable record |
| `RecordCommandTests` | `/emirecord burn` sets `BurnedMedia`, also on a record in the off hand, and its errors (no record, stack of 2, already burned, unknown id); `save` rejects EMI's namespace and dots, and stores a copy of the record's channel; `save` writes the old file format, and an old `generated/` file loads; `remove` refuses `../` paths; every error message encodes with the component codec, as system chat sends it to a remote player |
| `LegacyDataTests` | Data saved on 1.20.1, as 1.20.5's data fixer hands it over: a record's `Channel` and `BurnedMedia` move from `custom_data` into components (other custom data kept, empty `custom_data` dropped, the burned record stops stacking); a looper adapter's selection moves with its `{X, Y, Z}` positions; an instrument's legacy looper tag is read and removed; a looper saved with a 1.20.1 item record (byte `Count`, `tag`) loads it through the data fixer with its channel. Data saved before 6.2, from SNBT fixtures: the 1.21.1 `looper_tag` item shape and record item; an instrument block's looper link from Fabric's root key (int array and `{X, Y, Z}`), `NeoForgeData`, `ForgeData` and the NeoForge donor's attachment, saved back as `LooperPos` only; another mod's block entity's link from each of those four locations into the attachment, and its current link kept over an old one; loopers from Fabric's root key, `NeoForgeData` and `ForgeData`, with 1.21.1 and 1.20.1 records and the 1.21.11 port's `RecordDataVersion`, saved back at the root; a looper saved on 1.21.1 (no `RecordDataVersion`), or with an older `RecordDataVersion` at its root, has its record fixed from 1.21.1 (a JSON-string name) and resaves it with the current data version; a 1.21.1 world's `evenmoreinstruments_looperMaxNotes` game rule, as 26.1's file fixer moves it into `game_rules.dat`, loads as `evenmoreinstruments:looper_max_notes` through `SavedDataStorage` |
| `RecordItemTests` | Record insertion advancements; record cloning recipe (one of each, burned record given back, nothing else in the grid); writable record stack sizes; inspecting a writable record (glint, name, stack size) adds no component |
| `RecipeTests` | Every EMI recipe loads from `data/evenmoreinstruments/recipe/` by id, and each crafting recipe makes one of its item (the expected id-to-item table is written out in the test); the record cloning recipe is a `RecordCloningRecipe`; the Create recipes don't load without Create; EMI loads no recipe the table doesn't list; every ingredient of every loaded EMI recipe matches at least one item (a tag that exists only as a block tag matches none; since 1.21.2 such a recipe is not placeable) |

Not covered: NeoForge (no GameTests there; the agentic rows cover it), client-side packet handling, rendering, sounds.

## Agentic in-game tests (driver)

Checks that need a real client, run by an agent through the test driver (`tools/test-driver`, the dev-only
driver mod), in the same way as Genshin Instruments' plan (GI's `docs/IN_GAME_TESTS.md`). They cover what the
GameTests above can't: screens and widgets, client-side packet handling, what the client renders and hears,
keybinds, saving and reloading through a real client, Forge (no GameTests there), and a dedicated server with
two clients. Server logic the GameTests already check is not repeated; where a row touches it, it checks
only the client's side.

**Kind:** **AUTO** = the driver runs it and the agent judges it (driver state, logs, NBT, screenshots);
**AUTO-PARTIAL** = the driver covers the state and visuals, a human judges the rest (usually sound);
**MANUAL** = needs Stav (sound by ear, old jars, third-party mods, production jars, real multiplayer feel).

**Loaders:** F = Fabric, Fo = Forge (NeoForge on 1.21.1, see [1.21.1 port notes](#1211-port-notes)). **Result** columns: PASS / FAIL / PASS* (passes, with a note) /
- (not run) / n/a / BLOCKED (could not be run; the cell says why). Failures point to [Findings](#findings-from-the-agentic-run).

Steps use GI's driver commands (`world`, `join`, `disconnect`, `slot`, `use [off]`, `cmd`, `kd`/`ku`, `nmd`/`nmu`,
`state`, `sample`, `widgets`, `wclick`, `screen`, `opts`, `sounds`/`soundstate`, `cfg`, `midi`, `shot`, `pos`)
and the EMI actions marked with `*`, which are listed in [Driver actions EMI needs](#driver-actions-emi-needs).
`cmd` runs as an op on the integrated server and as the player on a dedicated server.

**Fixture W** (single-player, used by every section unless said otherwise). The world `EMI Test` is a creative
superflat world with cheats on; create it once by hand, since the driver only loads worlds. Then:

```
world EMI Test
cmd gamerule doDaylightCycle false   ;  cmd gamerule doMobSpawning false  ;  cmd gamerule doWeatherCycle false
cmd kill @e[type=!player]            ;  cmd fill -8 -60 -8 8 -55 8 air    ;  cmd clear @s
cmd tp @s 0.5 -60 4.5 180 0                                         (stand south of the looper, facing north)
cmd setblock 0 -60 0 evenmoreinstruments:looper[facing=south]       (looper L)
```

A south-facing looper toggles looping on its north face and plays from redstone on its play side, so
ordinary clicks use the `up` face: `useon* 0 -60 0 up`. "Give X" means `cmd give @s evenmoreinstruments:X`.
"Pair the guitar" means: give `record_writable`, `useon* 0 -60 0 up` (inserts it), give `guitar`, select it,
`useon* 0 -60 0 up`.

### E1. Launch, registration, creative tabs

| # | Test | Kind | Loaders | Steps | Expected | Fabric | Forge |
|---|---|---|---|---|---|---|---|
| E1.1 | Client launches with EMI, GI and Architectury; clean log | AUTO | F, Fo | Launch the dev client, reach the title, `world EMI Test`, quit | No EMI errors or warnings in `latest.log`: no `Parsing error`, missing model/texture/sound, mixin apply failure (`ParrotLooperDanceInjector` is in both loaders' mixin configs), or `Services` lookup failure | PASS - re-run after `c6a5983`: no `koto_model` or other missing-model line, no EMI errors; the koto renders on both halves (`e1-1-koto-f`). Only vanilla mip note on `keyboard_keys` (12x12) and dev noise | PASS* - re-run: no `koto_model` line, koto renders (`e1-1-koto-fo`); left: dev-only refmap note and the update check failing until `public/updates.json` is reachable (like GI Finding 5) |
| E1.2 | Mod list entry | AUTO | F, Fo | `screenopen* modlist`, select EMI, `shot` | Name, version 6.2, description with real line breaks (GI Finding 4), credits; Forge's "Config" button state matches what EMI offers | PASS* - ModMenu: name, v6.2, author, GPL-3.0-only, contributor; the description has no line breaks at all, so nothing to escape. No config button (EMI has no config screen) | PASS - v6.2, credits with the two-line text, authors, homepage, license, description; Config disabled (EMI registers no config screen) |
| E1.3 | "Music Production" tab: position and contents | AUTO | F, Fo | `creativetab* evenmoreinstruments:music_production_tab`; `creativetab* list` | The tab sits right after GI's Instruments tab (`withTabsBefore`), icon is the looper. Items, in order: looper, looper adapter, writable record, the 5 burned records (johnny, super idol, oven kid, sad violin, rickroll). No raw translation keys in the names | PASS - tab after GI's Instruments (page 1, col 1), looper icon, 8 items in the listed order | PASS - same items/order, sorted right after GI's tab |
| E1.4 | EMI items in the vanilla and GI tabs | AUTO | F, Fo | `creativetab*` on `genshinstrument:instruments_tab`, `tools_and_utilities`, `functional_blocks`, `redstone_blocks` | Instruments tab and Tools & Utilities: violin, guitar, pipa, shamisen (each instrument placed before its accessory: violin then violin bow, shamisen then bachi, as `appearsBefore` works), koto, trombone, saxophone, keyboard, keyboard stand, the 16 note block instruments ("Harp Note Block Instrument" style names, from `%s Note Block Instrument`). Tools & Utilities also lists the 6 records. Functional blocks: koto, keyboard, looper. Redstone: looper, looper adapter. Same order on both loaders | PASS* - names and order match the code; step text corrected (instrument before its accessory, `Harp Note Block Instrument` names, records also in Tools & Utilities) | PASS* - identical order to Fabric (diffed) |
| E1.5 | Item models and textures | AUTO-PARTIAL | F, Fo | In each tab above `shot`; then for each instrument give it, `slot`, `shot` (first person) and `cmd setblock` the looper in every `playing`/`record_in`/`looping`/`facing` combination, `lookat*` it, `shot` | No magenta-black checkerboards or missing models (the agent checks); the looks themselves are judged by a human once | PASS* - no missing models in hotbar, first person, or 32 looper states; looks for a human | PASS* - as Fabric |

### E2. Instrument screens

Fixture W. EMI's screens are registered with GI's `InstrumentScreenRegistry` and opened by GI's open packet,
except the note block instruments, which open through EMI's own `OpenNoteBlockInstrumentPacket` (S2C,
handled only on a client).

| # | Test | Kind | Loaders | Steps | Expected | Fabric | Forge |
|---|---|---|---|---|---|---|---|
| E2.1 | Every item instrument opens and plays | AUTO | F, Fo | For guitar, pipa, trombone, saxophone; violin with `violin_bow` in the off hand; shamisen with `bachi` in the off hand: give, `slot`, `use`, `screen`, `state`, `sounds`, `kd z`/`ku z`, `nmd 10`/`nmu 10`, `soundstate`, Esc (`kd escape`) | Screen class matches (`GuitarScreen`, `PipaScreen`, ...), `instrument=evenmoreinstruments:<id>`, 21 notes; key and mouse presses press the note, draw one ring and play one `evenmoreinstruments:<sound>` sound (violin `violin_half` by default, pipa `pipa_regular`); Esc closes, `use` reopens | PASS - 6 screens, 21 notes, one ring and one sound per press (violin `violin_half`, pipa `pipa_regular`, shamisen `_stereo` under GI's default Mixed) | PASS - as Fabric |
| E2.2 | Accessory instruments without their accessory | AUTO | F, Fo | Violin with an empty off hand: `use`, `screen`, `actionbar*`. Same for shamisen without bachi | No screen opens (not even for a frame: `sample on` logs no screen change); the action bar names the missing accessory ("Violin Bow" / "Bachi") | PASS - `use -> FAIL`, no screen change while sampling, action bar names Violin Bow / Bachi | PASS (after the driver's `actionbar` fix) |
| E2.3 | Bow wear and breaking closes the screen | AUTO | F, Fo | `cmd gamemode survival` (creative skips `hurtAndBreak`), `cmd item replace entity @s weapon.offhand with evenmoreinstruments:violin_bow{Damage:<max-1>}`, open the violin, play one note, `screen`, `hand* off` | The bow breaks (break sound, empty off hand) and the violin screen closes; `use` then shows the "missing accessory" message. With a fresh bow, one Half Note press costs 1 durability and one Full Note press costs 2 | PASS* - needs survival (step corrected: `hurtAndBreak` skips creative). Bow at 2047 breaks, screen closes, `use` shows the message; Half 1, Full 2 durability. Break sound not logged (driver logs only non-vanilla sounds) | PASS* - as Fabric (Damage 1 per Half, +2 per Full) |
| E2.4 | Note block instruments | AUTO | F, Fo | For each of the 16 `<instrument>_note_block_instrument` items: give, `use`, `state all`, `sounds`, `nmd 0`/`nmu 0`, `shot` (one or two of them) | `NoteBlockInstrumentScreen`, 24 notes at the smaller note size, shown as 3 rows of 8 (GI calls them 8 rows x 3 columns); bottom-left label F#, pitch rises along each row and then up a row; the sound is the vanilla `minecraft:block.note_block.<instrument>` at rising pitch; theme falls back to the floral zither's | PASS* - 24 notes in 3 rows of 8 (GI's rows/columns naming), F# bottom-left, pitch -12..11, each of the 16 plays `minecraft:block.note_block.<id>`, zither theme. Step text corrected | PASS - as Fabric |
| E2.5 | Note block instrument MIDI | AUTO | F, Fo | `cfg MIDI_ENABLED true`, harp open, `midi on <n> 100` / `midi off <n> 0` for the lowest mapped note and the one below it | The lowest mapped MIDI note presses the F# note; the note below it is ignored (no press, no sound) | PASS* - needs `cfg MIDI_ENABLED true`; MIDI 54 presses F#, 53 ignored | PASS* - as Fabric |
| E2.6 | Violin and pipa sound types from the options screen | AUTO | F, Fo | Open the violin, `opts`, `widgets`, `wclick` the "Violin Note Length" button until "Full Note", close options, `sounds`, `kd z`, `emicfg* get VIOLIN_SOUND_TYPE`; restart the client and reopen. Same for pipa ("Pipa Sound Type": Regular/Tremolo) | Notes now play `violin_full` (pipa: `pipa_tremolo`); the config file `config/evenmore_instrument_configs.toml` (same name on both loaders) holds the new value and it survives the restart | PASS - violin_full / pipa_tremolo after the button; file updated; values survive a restart | PASS - as Fabric (same file name) |
| E2.7 | "Cycle Instrument Sound" key (Right Alt) | AUTO | F, Fo | Violin open with Half Note preferred: `sounds`, `kd right.alt`, `kd z`, `ku z`, `ku right.alt`, `kd z`, `ku z`, `state` while held and after | While Right Alt is held the violin plays `violin_full`, after release `violin_half` again; same on pipa. GI's transpose-up key is also Right Alt by default: record whether the labels transpose as well (on the violin `CyclableInstrumentScreen` consumes the key first, so they should not; on the guitar Right Alt should transpose as in GI) | PASS - re-run after `2b213fc`: tap and hold (4 presses before the release) both play `violin_full` while held, `violin_half` after; `pitch=0 transposed=false` throughout; pipa the same (tremolo/regular). Guitar control: Right Alt transposes to `pitch=1` and back on release | PASS - as Fabric |
| E2.8 | Sustain pedal switches the violin and pipa sound type | AUTO | F, Fo | Violin open: `midicc* 64 127`, `midi on 60 100`, `midi off 60 0`, `midicc* 64 0`, `midi on 60 100`; same on pipa | Pedal down plays one type and pedal up the other (`TogglablePedalSound`: violin Full/Half, pipa Regular/Tremolo) | PASS* - violin: pedal down Full, up Half. Pipa: pedal down Regular, up Tremolo (`TogglablePedalSound(REGULAR, TREMOLO)`), so after pedal-up the pipa plays Tremolo even with Regular preferred | PASS* - as Fabric |
| E2.9 | Stereo assets | AUTO-PARTIAL | F, Fo | GI channel type Stereo (`cfg` on GI's channel option), keyboard (see E2.11) and shamisen: `sounds`, play a note | The stereo variants play (keyboard and shamisen register `.stereo()`); other EMI instruments play mono. How they sound: MANUAL (E9.1) | PASS* - Stereo: shamisen and keyboard `_stereo`, guitar mono; by ear MANUAL | PASS* - as Fabric |
| E2.10 | Koto: place, open, close on distance and on break | AUTO | F, Fo | Give `koto`, `useon* 3 -61 1 up`; `bstate*` both halves; `useon*` the koto; `screen`; `cmd tp @s 12 -60 4`; `screen`. Reopen, `opts` (options screen open), `cmd setblock 3 -60 1 air`, `screen` | Both halves placed; `KotoScreen` opens; walking more than 6 blocks away closes it (GI 1.5.4 with EMI); breaking the block while the options screen is open closes everything cleanly with no exception in the log (GI 1.5.3, Fabric#6) | PASS - both halves (3 and 4), `KotoScreen`, closed at 11.5 blocks, block removed under the options screen closes cleanly, no exception | PASS - as Fabric |
| E2.11 | Keyboard and keyboard stand | AUTO-PARTIAL | F, Fo | `cmd setblock 0 -60 -4 evenmoreinstruments:keyboard_stand[facing=south]`, `cmd tp @s 0.5 -60 -1.5 0 0` (from the fixture spot the stand is past the server's reach), `useon*` it with an empty hand, `screen`; give `keyboard`, `useon*` the stand with it, `bstate*`, `useon*` it again, `screen`, `shot`. Place a second keyboard on the floor with `useon* -3 -61 1 up` and open it | An empty stand opens nothing; after inserting, `has_keyboard=true` on the client and the stand renders the keyboard (screenshot, judged by a human once); right-click opens `KeyboardScreen` both on the stand and on the floor | PASS* - stand at `0 -60 -4` is out of server reach from the fixture spot (step corrected: stand at `0.5 -60 -1.5`). Empty stand opens nothing, insert gives `has_keyboard=true`, opens `KeyboardScreen` on stand and floor; render OK | PASS* - as Fabric (stand reached from `0.5 -60 -1.5`) |
| E2.12 | Third-person poses on EMI's block instruments | AUTO-PARTIAL | F, Fo | F5 to third person first (`key* f5`; key mappings don't fire under a screen), then open the koto and the keyboard, hide GI's UI with its eye toggle, `shot` front and back | A playing pose like GI's (GI 1.6.6); judged by a human once | PASS* - F5 does nothing under a screen (step corrected: F5 before opening); shots taken with UI hidden, pose for a human | PASS* - as Fabric |
| E2.13 | EMI advancements show toasts | AUTO | F, Fo | `cmd advancement revoke @s everything`, play pipa, shamisen and koto once each, `shot` while the toast shows, `chatlog*` | "True Weeb" (`asian_instruments.json`: `koto_played`, `pipa_played`, `shamisen_played`) is granted and its toast and chat line show | PASS* - goal granted and shown in chat; its title is "True Weeb" (`asian_instruments.json`), toast queued behind GI's "A Bard's Journey" | PASS* - as Fabric |

### E3. Recording through the client (record button)

Fixture W. `LooperOverlayInjector` adds the Record button to GI's instrument screens when the instrument (item
or block) carries a looper tag; the button and the Record key send `LooperRecordStatePacket`, and the server
answers with `LooperUnplayablePacket` when the looper is gone, too far or locked. The GameTests drive these
packets directly; here the client side is checked: the button, the key, and what the player hears.

| # | Test | Kind | Loaders | Steps | Expected | Fabric | Forge |
|---|---|---|---|---|---|---|---|
| E3.1 | Record button only on paired instruments | AUTO | F, Fo | Open an unpaired guitar, `widgets`; Esc; pair the guitar (`actionbar*`), `use`, `widgets` | Unpaired: no Record button. Pairing shows the green "paired" message; then a "Record (`)" button, 120 wide, centred at the top (y 5) | PASS - re-run: no button unpaired; "Instrument paired successfully!"; "Record (`` ` ``)" 120x20 at 177,5, centred | PASS - re-run: as Fabric |
| E3.2 | Record with the button, hear it back | AUTO | F, Fo | Paired guitar open: `wclick <record>`, `widgets`; `sounds`; `kd z`, `sleep 500`, `ku z`, `kd x`, `sleep 500`, `ku x`; `wclick <stop>`, `widgets`, `bstate* 0 -60 0`, `hand*`, `sleep 3000`, `soundstate`, `particles* 0 -60 0 2` | Label turns to "Stop (`)"; Stop removes the button; on the client the looper goes `playing=true`; the guitar's `evenmoreinstruments.looper` tag is gone; the two guitar sounds replay from the looper's position about 10 ticks apart (`sounds` with ticks), in a loop, with note particles above the looper | PASS - re-run after `b45ba66`: Stop label, button removed, `playing=true`, notes replay 10-12 ticks apart in a loop, 5 particles in 3 s above L; `hand` is a plain `guitar` with no NBT (Finding 6 fixed) | PASS - re-run: as Fabric (plain `guitar`, no NBT) |
| E3.3 | Record key (`` ` ``) does the same as the button | AUTO | F, Fo | As E3.2, pressing the key through the real input path (`key* grave.accent tap`) instead of `wclick`. Then close the screen and `key* grave.accent tap` in the world | Same as E3.2 (the button also plays its click sound). Outside an instrument screen the key does nothing. (`kd` would skip `ClientScreenInputEvent.KEY_PRESSED_PRE`, so it is not enough here) | PASS - re-run: `key grave.accent tap` turns the button to Stop and then removes it, L plays 2 notes, `Recording:0b`; outside a screen nothing happens. Click sound not observable (vanilla sound) | PASS - re-run: as Fabric |
| E3.4 | Recording a block instrument paired with the looper adapter | AUTO | F, Fo | Koto placed as in E2.10, writable record in L. Give `looper_adapter`, `sneak* on` (the koto's own `use` would open it), `useon*` a koto half (`actionbar*`), `useon* 0 -60 0 up` (`actionbar*`), `sneak* off`, `betag*` both koto halves; open the koto with an empty hand, record two notes, stop; `betag*` both halves again | Adapter messages "select the looper" then "paired"; both halves' client block entities carry the looper tag (`SyncModTagPacket`); the koto screen has the Record button; after Stop the tag is gone from both halves on the client as on the server (`cmd data get block`), and the looper plays the koto notes | PASS - re-run after `b45ba66`/`c06defa`: "select the looper" then "paired"; both halves `{looper:{pos:...}}` on the client; Record/Stop from the left half; then `betag` `{}` on both halves and `data get block` has no `evenmoreinstruments` on either; the right half opens with no button; L loops the 2 koto notes | PASS - re-run: as Fabric; server keeps only Forge's own empty `ForgeData: {}` on both halves |
| E3.5 | Instrument options opened mid-recording (probe) | AUTO | F, Fo | Paired guitar: Record, one note, `opts`, Esc back to the guitar, `widgets`, `chatlog*` with `cmd data get entity @s` | The button shows the server's state: "Stop" while the server still records this player. A "Record" label while the server still records (`onSetScreen` resets the client flag) is a FAIL to report | PASS - re-run after `9d70ea4`: back from Instrument Options the button reads "Stop (`` ` ``)" with the server at `Recording:1b`; one press stops (`Recording:0b`, channel 1 note) | PASS - re-run: as Fabric |
| E3.6 | Closing the screen stops the recording | AUTO | F, Fo | Paired guitar: Record, two notes, Esc; `bstate* 0 -60 0`; `use`, `widgets` | The looper plays the two notes; reopening shows no Record button (the pairing was used up) | PASS - re-run: Esc stops (`Recording:0b`), L plays the 2 notes, plain `guitar` in hand, reopen shows no button | PASS - re-run: as Fabric |
| E3.7 | Too far from the looper | AUTO | F, Fo | Pair the guitar, `cmd tp @s 0.5 -60 12.5`, `use`, `sleep 500`, `widgets`, `hand*` | The button appears and is removed once the server answers (`MAX_RECORD_DIST` 8); the guitar's looper tag is removed | PASS - re-run: button gone after the server answer; `hand` a plain `guitar` (no empty compound either) | PASS - re-run: as Fabric |
| E3.8 | Looper removed while the screen is open | AUTO | F, Fo | Paired guitar open, `cmd setblock 0 -60 0 air`, `wclick <record>`, `widgets`, log | The button disappears; no exception; the player is not left recording (`cmd data get entity @s` via `chatlog*`) | PASS - re-run after `9d70ea4`: button gone, no exception, `Recording:0b`, guitar unpaired; then a fresh pairing's first press is Record (label Stop, `Recording:1b`) and the second stops: Finding 3 (b) fixed | PASS - re-run: as Fabric |
| E3.9 | Every instrument's sound survives the record | AUTO | F, Fo | For each EMI instrument (item, koto, keyboard), one note block instrument, GI's windsong lyre, and the violin on Full Note and the pipa on Tremolo: pair, record one note, stop, `sounds` during playback | Playback uses the same sound location and pitch as the live note, including the violin and pipa sound type chosen at recording time | PASS* - guitar, pipa, trombone, sax, violin, shamisen, koto, keyboard, harp NBI, windsong lyre replay the live sound location; violin Full and pipa Tremolo kept after switching back. Pitch not compared (driver logs no pitch) | PASS* - same instruments and sound locations as Fabric (incl. violin Full, pipa Tremolo, windsong lyre `_stereo`). Pitch not compared |
| E3.10 | Held notes in the looper (GI's nightwind horn) | AUTO-PARTIAL | F, Fo | Pair `genshinstrument:nightwind_horn`, Record, hold a note 1 s (`kd a`, `sleep 1000`, `ku a`: the horn's bottom row starts at `a`), Stop; `sounds`, `sample on`, `soundstate` over one loop. During a held note: with an empty hand (an instrument would pair instead), right-click the looper (`useon*`) to stop it; play again, `sneak* on` + `useon*` to eject mid-note | Playback starts a held sound (`phase` ATTACK, initiator = the looper) and releases it about 20 ticks later; stopping the looper releases it at once, ejecting stops it; no sound keeps ringing. How the fade sounds: MANUAL | PASS* - ATTACK+HOLD from `block:x0y-60z0`, release 20 ticks later, stop releases at once, eject stops it. Horn's bottom row is `a`, not `z`; stop/eject need an empty hand (step corrected) | PASS* - ATTACK from `block:x0y-60z0`, released 16 ticks later (note held ~1 s), stop releases next tick, eject stops it |

### E4. The looper block, seen from the client

Fixture W.

| # | Test | Kind | Loaders | Steps | Expected | Fabric | Forge |
|---|---|---|---|---|---|---|---|
| E4.1 | Right-click results and messages | AUTO | F, Fo | Empty hand on empty L: `useon* 0 -60 0 up`, `actionbar*`. Insert a writable record, `actionbar*`, `bstate*`. Right-click it again (no footage). Insert a burned record, right-click with a guitar, `actionbar*`. `useon* 0 -60 0 north` twice, `bstate*`. Right-click to play/stop, `sneak* on` + right-click to eject | Red "no record"; "no footage" with `record_in=true`; the empty record pops out; yellow "Record already burned"; the north face toggles `looping`; right-click toggles `playing`; sneaking ejects one item. Each click swings the arm once, and the off hand is not used as well | PASS* - messages and states as expected; a guitar on a burned record also toggles playback (intended, old repo the same; Finding 8). Arm swing not observable: the client returns CONSUME | PASS* - as Fabric (inserting a burned record starts it; a guitar on it says "Record already burned" and toggles playback, Finding 8, intended) |
| E4.2 | Burned records play for the client | AUTO-PARTIAL | F, Fo | Insert each of the 5 burned records in turn, `sounds` for 10 s, `particles*`, `shot` | Each plays the sound stored on each note (`SoundType`; sad violin mixes keyboard and violin Full, super idol vintage lyre, rickroll windsong lyre, johnny keyboard, oven kid trombone) from the looper's position, with note particles. How they sound: MANUAL | PASS* - each plays from L with particles; sounds follow each note's `SoundType` (sad violin = keyboard + violin_full; step corrected). By ear MANUAL | PASS* - as Fabric (same sounds per record; 12 note particles in 4 s at L) |
| E4.3 | Redstone on Forge's hooks | AUTO | Fo (F as control) | Burned record in L; `cmd setblock` redstone wire on the play side and on another side, `bstate*` both wires; a lever on the play side, flip it with `useon*`, `bstate* 0 -60 0` | Wire connects only on the play side (Forge's `canConnectRedstone` override; Fabric's mixin is the GameTests' business), and each lever-on toggles `playing` on the client | PASS (control) - wire connects only on the play side (south), each lever-on toggles `playing` | PASS - wire connects only south (play side), N/E/W wires get nothing; lever-on toggles `playing`, lever-off doesn't. Client keeps `redstone_triggered=true` after lever-off (server clears it with flag 1, no client sync; harmless) |
| E4.4 | Parrots dance to a playing looper | AUTO | F, Fo | Burned record in L, `cmd summon parrot 1 -60 1 {NoAI:1b}` and one at 6 blocks; `parrots* 8` while playing and 3 s after stopping | The near parrot is a party parrot while the looper plays and stops dancing after it stops; the far one never dances. Both loaders ship the mixin (Forge's `mixins.evenmoreinstruments.forge.json`, Fabric's optional config; CLAUDE.md still says Fabric-only) | PASS - re-run after `c59ad71` (optional config now client-only): near parrot `party=true jukebox=0,-60,0` while johnny plays, `false` 3 s after stopping; far one never | PASS - re-run: as Fabric; Forge mixin config loaded |
| E4.5 | Record stacking (Forge's `getMaxStackSize(ItemStack)` hook) | AUTO | Fo (F as control) | Survival: `cmd give @s evenmoreinstruments:record_writable 20`, `inv*`; burn one with `/emirecord burn evenmoreinstruments:johnny`, give a second writable, burn it, try to merge them in the inventory (`inv*`) | Writable records stack to 16 (16 + 4); burned ones to 1; the burned record has a glint and is named "Burned Record" | PASS (control) - 16 + 4; burned stack to 1; glint on burned only | PASS - 16 + 4; burned records stay at 1 each; "Burned Record" with glint (screenshot `f4-5`) |
| E4.6 | Record tooltips | AUTO | F, Fo | `tooltip*` on each burned record, a guitar, the koto, the looper adapter | Burned records show title and arranger ("Arranger: Saxophy" etc.); instruments show their sound credit in grey; the adapter shows the yellow "hold Shift" hint | PASS - titles + arrangers (johnny has none by design), credits, adapter Shift hint (colours not checked) | PASS - same tooltips as Fabric |

### E5. Saving and reloading through the client

Fixture W. EMI's data lives in a mod tag on players and block entities: Forge's `getPersistentData()`, Fabric's
NBT mixins. The GameTests check the save/load round trip on Fabric only.

| # | Test | Kind | Loaders | Steps | Expected | Fabric | Forge |
|---|---|---|---|---|---|---|---|
| E5.1 | Looper, records and pairings survive save and quit | AUTO | F, Fo (Fo is the main target) | Record two notes into L; pair a second looper L2 at `-2 -60 -2` (writable record in it; stand at `-1.5 -60 1.5` to reach it) with a guitar and with a keyboard (adapter); `disconnect`, `world EMI Test`; `sounds`, `bstate*`, `hand*`, `cmd data get block` for L and both keyboard halves | L still plays the same two notes; the record, ticks and channel are intact; the guitar and both keyboard halves keep their looper tag on the server | PASS - re-run: L replays its 2 notes (channel guitar, 2 notes), the guitar and both keyboard halves keep `{looper:{pos:{X:-2,...}}}` on the server | PASS - re-run: as Fabric, the halves' tag in `ForgeData` |
| E5.2 | Paired block instrument after reload (probe) | AUTO | F, Fo | Continuing E5.1: `betag*` both keyboard halves, open the keyboard, `widgets`. Also: `cmd tp @s 0 -60 300`, wait for the chunk to unload, come back, check again | Both halves' client copy has the looper tag and the Record button is shown, after the rejoin and after the chunk reload (first run: FAIL, Finding 4) | PASS - re-run after `9d70ea4`: after the rejoin `betag` `{looper:{pos:{X:-2,...}}}` on both halves and the keyboard shows "Record"; after tp 400 blocks (`no block entity`) and back, the same | PASS - re-run: as Fabric, after the rejoin and the chunk reload |
| E5.3 | Recording state across relog | AUTO | F, Fo | Paired guitar: Record, one note, `disconnect` (screen open), `world EMI Test`; `cmd data get entity @s`, `cmd data get block 0 -60 0`; pair again and record | No leftover recording flag on the player; the looper is not locked; a new recording works. (The GameTests cover the server path; this goes through a real quit and the Forge data seam) | PASS - `Recording:0b`, looper unlocked, new recording works | PASS - `ForgeData` `{Recording:0b}`, looper unlocked, new recording works |
| E5.4 | Data-pack and saved records survive a restart | AUTO | F, Fo | `/emirecord save emitest:mine` with a recorded writable record in hand; quit the client; restart; `world EMI Test`; give a writable record, `/emirecord burn emitest:mine`, insert it, `sounds` | `saves/EMI Test/generated/emitest/evenmoreinstruments/records/mine.json` exists after the restart and the burned record plays the saved notes | PASS - `mine.json` exists after restart, burns and plays | PASS - `mine.json` there after a client restart, burns and plays |
| E5.5 | Data-pack record | AUTO | F, Fo | Copy `mine.json` into `saves/EMI Test/datapacks/emitest/data/emitest/evenmoreinstruments/records/song.json` and `my.song.json` (plus `pack.mcmeta`), `/reload`, `chatlog*`; `suggest* /emirecord burn emitest:`; burn `emitest:song` and `emitest:my.song`, insert each | Both load with ids `emitest:song` / `emitest:my.song` (no `evenmoreinstruments/records/` prefix, no `.json`; the MIGRATION_PLAN Phase 4 check); both play. Tab completion offers only saved (`generated/`) records, not data-pack ones (`f84ba26`) | PASS* - both load (`emitest:song`, `emitest:my.song`) and play. Data-pack records are not suggested by design (`f84ba26` suggests only saved records); step corrected | PASS* - as Fabric (both load and play; suggestions list only `emitest:mine`) |

### E6. Dedicated server, two clients (A = Alice, B = Bob)

A dedicated server (`runServer`) with fixture W built by commands on its console, A and B joined with `join`.
Steps say which client runs them. Servers always run with `nogui`, or they open the server GUI window (see
the driver's README for how on each loader). Fabric's dev server boots as is since `c59ad71` (Finding 5); Forge's
needs `advertiseDedicatedServerToLan = false` in `world-emi/serverconfig/forge-server.toml` (GI's Finding 2).
Forge's dev server doesn't read console input, so console commands go through Alice (op) with `cmd`. Each
client runs in its own game directory with `--username Alice` / `--username Bob`; on a dedicated server `hold`
doesn't work, so items come from `item replace` on the console (or Alice's `cmd`) and `slot`.

| # | Test | Kind | Loaders | Steps | Expected | Fabric | Forge |
|---|---|---|---|---|---|---|---|
| E6.1 | Dedicated server boots | AUTO | F, Fo | `runServer` with `nogui`, `stop` | `Done`, no client classes loaded, EMI's packets registered. Fabric: `mixins.evenmoreinstruments.optional.json` sits in the client resources, so `fabric.mod.json` must list it as client-only (first run: FAIL, Finding 5) | PASS - re-run after `c59ad71`: plain `./gradlew :fabric:runServer` (Loom passes `nogui`) reaches `Done`, no mixin config error, EMI's C2S receivers registered; `stop` ends it cleanly | PASS* (dev) - re-run: `Done` with `advertiseDedicatedServerToLan = false` (GI Finding 2), launched directly with `nogui` (MDG's run can't take it, see the driver README); stopped cleanly with Alice's `cmd stop` |
| E6.2 | Both clients join | AUTO | F, Fo | A and B `join localhost:25565` | Both join; on Forge the handshake accepts the `evenmoreinstruments:main` channel at protocol 2.0 | PASS (with the Finding 5 workaround) | PASS - both join; client debug log: `Channel 'evenmoreinstruments:main' : Version test of '2.0' from server : ACCEPTED` |
| E6.3 | B hears and sees A's looper | AUTO | F, Fo | B stands 4 blocks from L with a parrot nearby. A records and stops. B: `sounds`, `particles*`, `bstate*`, `parrots*` | B's client gets `playing=true`, plays the notes from L's position, shows note particles, and B's parrot dances (`LooperPlayStatePacket` goes to every player in the level) | PASS - Bob: `playing=true`, both notes in a loop, 10 particles, parrot `party=true` | PASS - Bob: `playing=true`, both notes looping, 13 particles, parrot `party=true` |
| E6.4 | A looper locked by A refuses B | AUTO | F, Fo | A and B both pair a guitar to L. A: Record, one note. B: open the guitar, `wclick <record>`, `widgets`, play a note. A: Stop | B's Record button disappears (`LooperUnplayablePacket`); playback has only A's note | PASS - Bob's button removed, channel holds only Alice's note | PASS - Bob's button removed after his Record; channel holds only Alice's note |
| E6.5 | B opens a block instrument A paired | AUTO | F, Fo | A pairs the keyboard to a looper with a writable record. B (who was not near when it was paired) opens the keyboard, `widgets`, `betag*` | B's client copy of both halves has the looper tag and B sees the Record button (first run: FAIL, Finding 4) | PASS - re-run after `9d70ea4`/`c06defa`: Bob was 400 blocks away while Alice paired; back near it, Bob's `betag` `{looper:{pos:{X:0,Y:-60,Z:0}}}` on both halves and the keyboard shows "Record" | PASS - re-run: as Fabric |
| E6.6 | `/emirecord` permissions and suggestions | AUTO | F, Fo | B not an op: `suggest* /emirecord `, `suggest* /emirecord burn `, `/emirecord burn evenmoreinstruments:johnny` with a writable record in hand. A op: `suggest* /emirecord ` | B sees only `burn` and can burn his own record; A also sees `save` and `remove`; `burn` suggestions list the records | PASS* - Bob sees only `burn` and can burn; Alice sees burn/remove/save; burn lists only saved records | PASS* - Bob sees only `burn`, burns his record, `save` refused; Alice sees burn/remove/save. No saved records in this world, so burn suggestions are empty |
| E6.7 | Mismatched EMI versions are refused | MANUAL | Fo | A client built with another `PROTOCOL_VERSION`, or the old 6.1.4 Forge jar, joins | Refused at login naming `evenmoreinstruments:main`. MANUAL: needs a second build or the old jar | n/a | PASS - Stav |
| E6.8 | Real jamming with the looper | MANUAL | F, Fo | Two people record and play along | How latency and timing feel | PASS - Stav | PASS - Stav |
| E6.9 | Unpairing a block instrument reaches every client | AUTO | F, Fo | Continuing E6.5, B near the keyboard: B `betag*` both halves. A opens the keyboard, Record, two notes, Stop; A and B `betag*` both halves; A `cmd data get block` both; B opens the keyboard, `widgets`. Then the looper gone: A puts a fresh writable record in L, pairs the koto (adapter), B `betag*` both koto halves; A `cmd setblock 0 -60 0 air` and opens the koto; A and B `betag*` both halves | After Stop, and after A opens an instrument whose looper is gone, both halves lose the looper tag on the server, on A's client and on B's client (`c06defa` sends a block update for each half; before it only the acting player was told), and B's keyboard shows no Record button | PASS - Stop: Bob's `betag` goes from `{looper:{pos:...}}` to `{}` on both keyboard halves, server data has no `evenmoreinstruments`, Bob's keyboard has no button while L plays. Looper gone: Bob's koto halves go from the tag to `{}`, server too | PASS - as Fabric (server keeps Forge's own empty `ForgeData: {}`); Bob hears L loop the keyboard notes after the Stop |

### E7. Create integration

| # | Test | Kind | Loaders | Steps | Expected | Fabric | Forge |
|---|---|---|---|---|---|---|---|
| E7.1 | Without Create: clean log | AUTO | Fo (F: GameTests) | Launch without Create, `world EMI Test`, check the log; `suggest* /recipe give @s evenmoreinstruments:create/` | No `Parsing error` or recipe/advancement errors; the `create/trombone` and `create/saxophone` recipes and the `create_brass` advancement are absent | n/a (GameTests) | PASS - no `Parsing error`; no `create/` recipes suggested; `recipes/create_brass` advancement unknown |
| E7.2 | With Create: the recipes load | AUTO | F, Fo | Add Create and its dependencies for 1.20.1 to the run (not kept in the build files); `newworld* EMI Test` (a world of its own: it keeps Create's registry entries); `suggest*` as above and `suggest* /advancement grant @s only evenmoreinstruments:recipes/create`; `cmd recipe take`/`give` both recipes; revoke the advancement and take both recipes, `cmd give @s create:brass_ingot`, then `recipe give` both and `advancement revoke` it again; `chatlog*` | Both Create recipes and the advancement load, no errors; picking up brass grants the advancement, which unlocks both recipes | PASS - Create Fabric 6.0.8.1 (build 1744) with Flywheel 1.0.5, Ponder 1.0.91, Registrate 1.3.79, Porting Lib 2.3.13; both recipes and `create_brass` suggested and unlocked, the brass ingot grants the advancement; no `Parsing error` or recipe/advancement/load-condition errors | PASS - Create 6.0.8 (6.0.8-289) with Flywheel 1.0.5, Ponder 1.0.91, Registrate MC1.20-1.3.3; same results as Fabric; no `Parsing error` |

### E8. Keybinds and controls

| # | Test | Kind | Loaders | Steps | Expected | Fabric | Forge |
|---|---|---|---|---|---|---|---|
| E8.1 | EMI's keys in Controls | AUTO | F, Fo | `screenopen* controls`, `shot` | Category "Even More Instruments! Keymaps" with "Record" (`` ` ``) and "Cycle Instrument Sound" (Right Alt). On Forge both use GI's instrument conflict context; "Cycle Instrument Sound" shares Right Alt with GI's transpose-up, so Forge may mark it red like GI's Finding 3 (cosmetic) | PASS* - re-run: category, "Cycle Instrument Sound" (Right Alt) and "Record" (`` ` ``, US layout). Both Right Alt keys still marked red: the default stays shared by choice (`2b213fc`), and on the violin/pipa the sound type now wins (E2.7), so the mark is cosmetic | PASS* - re-run: as Fabric (Forge's marker also ignores contexts, GI Finding 3) |

### E9. Manual only

| # | Test | Kind | Why not automated | Result |
|---|---|---|---|---|
| E9.1 | Timbre and tuning of every EMI instrument, stereo keyboard/shamisen, violin Full vs Half, pipa Tremolo, note block instrument pitches | MANUAL | Sound judged by ear; the driver only proves that the right sound location plays | PASS - Stav |
| E9.2 | Worlds saved by the old 6.1.4 Forge and Fabric jars load on both loaders (looper NBT, records, paired instruments) | MANUAL | Needs the old jars and worlds made with them | PASS - Stav |
| E9.3 | Production `-server` jars on both loaders, full-jar clients join | MANUAL | Needs production loader installs | PASS - Stav |
| E9.4 | Recipes and tags in a recipe viewer (JEI/REI/EMI) | MANUAL | Third-party mods, judged by eye | PASS - Stav |

### 1.21.1 port notes

The result columns above are 1.20.1's. On this branch the Fo column is NeoForge; every row needs a re-run on
both loaders. What the port changed, and where a row should look harder:

- **Item data is data components** (`evenmoreinstruments:channel`, `burned_media`, `looper_pos`,
  `block_instrument_pos`, `looper_tag`). Rows reading item NBT (`hand`, `stack`, tooltips) now see a
  component patch. Items from a 1.20.1 world migrate when they load (`LegacyDataTests` checks the data side;
  E5 should check it on a real 1.20.1 world copy where one is at hand, MANUAL otherwise).
- **NeoForge mod data** was saved under `NeoForgeData` (1.20.1 Forge: `ForgeData`, read once on load). Since the
  typed data change (`MIGRATION_PLAN.md`) it is plain block entity NBT and attachments on both loaders.
- **Looper interaction** now runs from `useItemOn` (vanilla 1.20.5 split `use`): with an empty hand the
  chain still runs; sneaking with an item still skips the block.
- **NeoForge protocol refusal** (E6) is a required `evenmoreinstruments:protocol` payload instead of
  Forge's empty `SimpleChannel`.
- **Parrot mixin** on NeoForge is declared in `neoforge.mods.toml` (E4.4).
- **Key conflict context** now comes from GI's `com.cstav.genshinstrument.neoforge.client.InstrumentKeyConflictContext` (E8).
- **Configs:** NeoForge registers `evenmore_instrument_configs.toml` through `ModContainer.registerConfig`;
  Fabric through Forge Config API Port's `NeoForgeConfigRegistry`. Same file name as before.
- **Advancement trigger id** is now `evenmoreinstruments:record_injected` (was `evenmoreinstruments_record_injected`
  under `minecraft:`). Data packs naming the old id break; EMI's own advancements are updated.
- **Recipes** moved to `data/evenmoreinstruments/recipe/` (1.21 renamed `recipes/`) and their results take
  `"id"` instead of `"item"`. `RecipeTests` (GameTest) looks up every recipe by id on the server and checks
  its result item, so recipe loading needs no client row; a recipe viewer (E9.4) is still checked by hand.
- The dev NeoForge server needs no `advertiseDedicatedServerToLan` workaround; `start-server.sh neoforge` boots
  it with `nogui` (checked: `Done`, `evenmoreinstruments_looperMaxNotes` = 255).

### 1.21.1 results

Run 2026-12-06 (automated, no human) with `tools/test-driver` on Fabric (loader 0.20.1, API 0.116.19) and
NeoForge 21.1.268, GI 5.2 from Maven local, Architectury 13.0.12. Clients on workspace 9 with game audio on the
`gi_test` null sink; servers with `nogui`. Legacy data: copies of the 1.20.1 Fabric and Forge `EMI Test` worlds.

| Check | Fabric | NeoForge |
|---|---|---|
| E1.1 launch, clean log | PASS - dev noise only | PASS* - dev noise; GI's and EMI's update checks 404 (`updates.json` not published) |
| E1.3/E1.4 creative tabs | PASS - same order and contents as 1.20.1 | PASS - re-run against GI 172fdcf after GI's insertAfter fix (first run FAIL: GI's `GICreativeModeTabs` filled tabs through `insertAfter(EMPTY)`, which threw "Itemstack 0 minecraft:air does not exist in tab's list" and left Functional, Redstone, Tools and later tabs empty): vanilla tabs on page 1, Instruments then Music Production on page 2; Instruments (34) and Music Production (8) identical to Fabric (diffed); Tools & Utilities, Functional and Redstone hold as many items as on Fabric (153, 228, 70), ending with GI's and EMI's items in E1.4's order |
| E2.1/E2.4 every instrument opens and plays | PASS - 6 item instruments, 16 note block instruments, `evenmoreinstruments:` sounds | PASS |
| E2.6 sound type config persists | PASS - re-run after the fix ("fix: save the violin and pipa sound type config"; first run FAIL: `ModConfigSpec` `set()` no longer saves and EMI never called `save()`): Violin Note Length to Full Note writes `violin_sound_type = "FULL_NOTE"` when options close, notes play `violin_full_note`; after a restart the file, `emicfg` and the button still read Full Note; pipa to Tremolo writes `TREMOLO` and plays `pipa_tremolo` | PASS - re-run after the fix: as Fabric (violin; Full Note survives the restart) |
| E2.7 Cycle Instrument Sound (Right Alt) | PASS | PASS |
| E2.10/E2.11 koto, keyboard, keyboard stand | PASS - opens with empty hand, stick, dirt, guitar (`useWithoutItem`); closes on distance; break under the options screen is clean | PASS |
| E2.12 block instrument pose | PASS* - arms forward, for a human | PASS* - as Fabric |
| E3.2/E3.3 record by button and key, play back | PASS | PASS |
| E4.1 looper interaction split | PASS - empty hand/stick/dirt toggle playback (dirt not placed), north face toggles looping, sneak-eject | PASS |
| E4.3/E4.5 redstone hook, record stacking | (control not run) | PASS - wire only on the play side, pulses toggle; 16 + 4 |
| E4.4 parrots | PASS | PASS - NeoForge mixin config loaded |
| `record_injected` advancements | PASS - Composer, Interesting Record, Holan'i | PASS |
| E5.1/E5.2 save and reload | PASS | PASS - tags under `NeoForgeData` |
| E5 1.20.1 world | PASS - burned and writable records in loopers load; guitar's legacy `custom_data` looper tag `{X,Y,Z}` pairs, records, is removed; legacy keyboard halves record | PASS - `ForgeData` read into `NeoForgeData`; as Fabric (legacy looper `Ticks` reset to 0) |
| E6.1-E6.5, E6.9 dedicated server, two clients | PASS - B hears and sees A's looper, parrot dances; B gets the block instrument tag | PASS - also unpair reaches A's client |
| E6.7 protocol refusal | n/a | PASS - client with the protocol payload patched to 9.9 refused: `evenmoreinstruments:protocol` ... client 9.9, server 2.0 |
| E7.1 without Create | PASS (GameTests, no `Parsing error`) | PASS - no `Parsing error` |
| E7.2 with Create | n/a - no Fabric Create for 1.21.1 | PASS - Create 6.0.10 (Flywheel 1.0.6, Ponder 1.0.82 bundled): recipes suggested, brass ingot unlocks both |
| E8.1 keys in Controls | PASS* - both Right Alt marked red (cosmetic) | PASS* - as Fabric |
| E9 | HUMAN | HUMAN |

`start-client.sh` on NeoForge: one launch without the OpenAL flag and with `earlyWindowControl = true` started
the sound engine, played notes and opened on the chosen workspace with no dialog; the workarounds look unneeded
but are kept (one run only).

PORT_TESTING section 3 rows applied to 1.21.1:
- Networking (1.20.5 payloads, NeoForge payload registrar): E3, E6 (both loaders), NeoForge protocol refusal.
- Item NBT to data components: E3, E5 with real 1.20.1 worlds (records, instrument looper tags, adapter).
- Data-pack renames (`recipe/`, `advancement/`, `"id"` results, `neoforge:conditions`, pack format 34, trigger
  `evenmoreinstruments:record_injected`): E7, the record advancements; recipes also by `RecipeTests`.
- `ResourceLocation` construction: sounds per namespace (E2), packets (E3, E6).
- Keybinds / key conflict API (GI's NeoForge `InstrumentKeyConflictContext`): E2.7, E3.3, E8.
- Creative tab API: E1.3/E1.4.
- New loader (NeoForge replacing Forge): every row on NeoForge, incl. the parrot mixin, redstone and stack-size
  hooks, configs (`ModConfigSpec`), mod data (`NeoForgeData`), dedicated server.
- Not applied: GUI rendering, entity render states, item models, sound engine (unchanged in 1.21.1).
- Also: the 1.20.5 block interaction split (`useItemOn`/`useWithoutItem`) on koto, keyboard, keyboard stand, looper.

### 1.21.11 results

Run 2026-12-06 (automated, no human) with `tools/test-driver` on Fabric (loader 0.20.1, API 0.141.7) and
NeoForge 21.11.48, GI 5.2 from Maven local, Architectury 19.0.1. Clients on workspace 9 with game audio on the
`gi_test` null sink; servers with `nogui`. Legacy data: copies of the 1.21.1 `EMI Test 1211` worlds with
`evenmoreinstruments_looperMaxNotes` set to 42. NeoForge ran with a locally patched driver (Finding 5 below).

| Check | Fabric | NeoForge |
|---|---|---|
| E1.1 launch, clean log | PASS* - no `Parsing error`; new WARN: `item/trombone` and `item/trombone_played` have no `particle` texture | PASS* - same WARN; update checks 404 |
| E1.3/E1.4 creative tabs | PASS* - contents and order as 1.21.1; Music Production now sorts before GI's Instruments on page 2 (Fabric API 0.141 sorts modded tabs by namespace) | PASS - Instruments then Music Production; EMI items identical to Fabric (diffed) |
| E1.5 item models | PASS - saxophone and trombone switch to the played model (`instrument_open` condition) | PASS* - no missing models in the log |
| E2.1/E2.4 every instrument opens and plays | PASS | PASS |
| E2.7 Cycle Instrument Sound | - | PASS |
| E2.10/E2.11 koto, keyboard, keyboard stand | PASS | PASS |
| E2.12 block instrument pose | PASS* - arms forward (keyboard stand, also shot at 45°), for a human | PASS* - re-run at `b85a984` with the camera at about 45° side/front: arms forward on the keyboard stand and the koto, as on Fabric; for a human. The first run's FAIL was a camera-angle artifact (Finding 1) |
| Block removal (`preRemoveSideEffects`, `affectNeighborsAfterRemoval`) | PASS - looper record drops on break, `setblock … destroy` and TNT (not on plain `/setblock`, like vanilla's jukebox); stand drops its keyboard; one keyboard/koto half removes the other | PASS - same |
| E3.1-E3.3 record by button and key, play back | PASS | PASS |
| E4.1 looping toggle, sneak-eject | PASS | PASS |
| E4.3/E4.5 redstone hook, record stacking | PASS (control) | PASS - wire only on the play side, pulses toggle; 16 + 4 |
| E4.4 parrots | PASS | PASS |
| E4.6 tooltips and credits | PASS | PASS |
| E5.1 save and reload | PASS - also `RecordDataVersion` saved, game rule kept | PASS - tags under `NeoForgeData` |
| Game rule `evenmoreinstruments:looper_max_notes` | PASS - suggested, default 255; 1.21.1 world value 42 migrated | PASS - same |
| 1.21.1 world looper record | PASS - loads, plays, resaved with `RecordDataVersion:4671` | PASS |
| `/emirecord` save/burn/suggest | PASS* - error messages with an id argument fail to encode (Finding 2) | PASS |
| E6.1-E6.3, E6.6 dedicated server, two clients | PASS | PASS |
| E6.7 protocol refusal | n/a | PASS - client with the payload patched to 9.9 refused on `evenmoreinstruments:protocol` |
| E7 Create | n/a - no Create for 1.21.11; no `Parsing error` | n/a - same; no `create/` recipes or advancement |
| E8.1 keys in Controls | PASS* - category "Even More Instruments! Keymaps", Right Alt no longer marked | PASS* - Right Alt marked yellow (cosmetic) |
| E9 | HUMAN | HUMAN |

Findings:
1. **Not a bug** (re-run at `b85a984`). The first run reported that NeoForge block instruments (keyboard on its stand,
   koto) didn't pose the arms. That was a camera-angle artifact: the block pose only raises both arms forward,
   which a straight-on front shot foreshortens, and that shot was also taken from farther away than Fabric's.
   GI confirmed the client has the block position and its bridge poses both arms. With the camera at about 45°
   side/front, both loaders show the arms forward on the keyboard stand and the koto.
2. **Fixed** in `74b8f6b` (re-run on a Fabric dedicated server: all four errors arrive in chat; also on 1.21.1,
   where `RecordCommandTests` showed the same failure). `/emirecord` errors taking an `Identifier` argument
   (`record_invalid`, `invalid_namespace`, `illegal_name`) fail to encode ("This value needs to be parsed as
   component"); the player sees "Can't deliver chat message".
3. **Not fixed.** Fabric API 0.141 sorts modded creative tabs by namespace, so EMI's tab precedes GI's on Fabric
   (cosmetic). Its `CreativeModeTabsMixin` pages tabs by `shouldDisplay`, then namespace and path, with no API to
   order a tab after another; only a mixin against Fabric API's could change it.
4. **Fixed** in `fb4e427` (no `Missing texture` lines on either loader). `item/trombone(_played).json` lack a
   `particle` texture (1.21.11 warns).
5. **Fixed** in `85398a2` (the driver loads on a NeoForge client; Fabric lists pages). Driver: `EmiDriver.MC`
   is captured at mod construction, which NeoForge 21.11 runs before `Minecraft` exists (mod load fails);
   `fixture-w.sh` uses pre-1.21.11 game rule names; `creativetab list` shows no Fabric page.

PORT_TESTING section 3 rows applied to 1.21.11:
- Networking (`ProtocolPayload` registers both handlers, packets unchanged at 2.0): E3, E6 on both loaders, NeoForge
  protocol refusal.
- Item data / save compatibility (`LegacyItemDataInjector` replaces `verifyComponentsAfterLoad`, the looper's
  `RecordDataVersion`, `ValueInput`/`ValueOutput`, registry game rules): E5 and the game rule on real 1.21.1 world
  copies on both loaders.
- Data-pack changes (plain-id/tag recipe ingredients, `bass_base_blocks`/`basedrum_base_blocks`, pack format 94):
  E7.1 without Create (Create not out for 1.21.11); recipes also by `RecipeTests`.
- `ResourceLocation` → `Identifier`: sounds per namespace (E2), packets (E3, E6).
- GUI rendering (1.21.6 rewrite, in GI): every EMI screen opens (E2), record button (E3), Controls (E8).
- Entity render states (GI's `AvatarRenderer` arm poses): E2.12 on both loaders.
- Item models (1.21.4 definitions, `genshinstrument:instrument_open`): E1.5.
- Keybinds (`KeyMapping.Category`, `KeyEvent`): E2.7, E3.3, E8.1.
- Creative tab API (GI's loader-event `addToTab`): E1.3/E1.4.
- Also: the 1.21.5 removal split (`preRemoveSideEffects`/`affectNeighborsAfterRemoval`): record and keyboard drops,
  double-block removal by break, `/setblock`, `destroy` and explosion; sealed `InteractionResult`: every `useon` row.
- Not applied: sound engine (unchanged; sound locations checked in E2), a new loader.

### 26.3 port notes

Which `PORT_TESTING.md` section 3 rows the 1.21.11 -> 26.3 port touches, and the sections that re-test them (see
`MIGRATION_PLAN.md`, "26.3 port"):
- GUI rendering (`GuiGraphicsExtractor`, `extractRenderState`, in GI; `Minecraft.gui.setScreen`): every EMI screen
  opens (E2), record button injected and removed (E3), options screens, Controls (E8).
- Keybinds (SDL scancodes, `InputConstants.Type.KEYBOARD`, `KEY_RALT`/`KEY_GRAVE`): E2.7 sound-type key, E3.3
  record key, E8.1 bindings and category.
- Data formats (loot tables' `condition`, record cloning recipe codec, advancement trigger `player` as a loot
  condition, recipes/advancements as reloadable registries, pack format 97-121): E4 block drops (looper, koto,
  keyboard, stand survive explosions), cloning in a crafting table, record advancements, E7.1 Create recipes.
- Save compatibility (game rules moved into `game_rules.dat`; `LegacyGameRuleInjector` now on `SavedDataStorage`):
  a 1.21.1 world with `evenmoreinstruments_looperMaxNotes` and a 1.21.11 world with
  `evenmoreinstruments:looper_max_notes` keep their value; 1.21.11 and 1.21.1 looper records load and play (E5).
- Redstone (vanilla `shouldRedstoneWireConnectTo` replaces NeoForge's `canConnectRedstone` and the Fabric mixin):
  E4.3 on both loaders.
- Stack size (Fabric mixin moved to `ItemInstance`): burned records stack to 1, writable to 16, on Fabric.
- New loader versions (NeoForge 26.3 constructs mods before Minecraft exists; Architectury 22): launch, creative
  tabs (E1.3/E1.4), configs, dedicated server (E6), protocol refusal, on both loaders.
- Not applied: entity render states, item models and the sound engine (no EMI change; GI re-tested them), networking
  (packets unchanged, `PROTOCOL_VERSION` 2.0).

### 26.3 results

Run 2026-12-06 (automated, no human) with `tools/test-driver` on Fabric (loader 0.20.1, API 0.169.0+26.3) and
NeoForge 26.3.0.119, GI 26.3 5.2 from Maven local, Architectury 22.1.7, Java 25. Clients on workspace 9 with game
audio on the `gi_test` null sink; servers with `nogui`. Legacy data: copies of the 1.21.11 `EMI 12111` world
(`evenmoreinstruments:looper_max_notes` 77) and of the 1.21.1 `EMI Test 1211` world with
`evenmoreinstruments_looperMaxNotes` set to 42.

| Check | Fabric | NeoForge |
|---|---|---|
| E1.1 launch, clean log | PASS* - no `Parsing error`, dev noise only (Fabric logs no missing item model, see Finding 1) | FAIL - `Missing item model` for the 4 trumpet note block instruments (Finding 1); update checks fail (`updates.json`). Re-run after `f93388a`: no `Missing item model` |
| E1.3/E1.4 creative tabs | PASS - as 1.21.11, now 20 note block instruments (26.x adds `trumpet`, `trumpet_exposed`, `trumpet_oxidized`, `trumpet_weathered`); Music Production still before Instruments | PASS - Instruments then Music Production; EMI items identical to Fabric (diffed) |
| E1.5 item models | FAIL - same assets as NeoForge (Finding 1). Re-run after `f93388a`: PASS - the 4 trumpets render in the hotbar | FAIL - trumpet note block instruments render as the missing model (Finding 1). Re-run after `f93388a`: PASS - as Fabric |
| E2.1/E2.4 every instrument opens and plays | PASS - 6 item instruments and 20 note block instruments, key and mouse presses | PASS - identical to Fabric (diffed) |
| E2.7 Cycle Instrument Sound (SDL Right Alt, `key`) | PASS - `violin_full` while held; guitar transposes | PASS |
| E2.12 block instrument pose | PASS* - front camera turned about 45°: arms forward on the koto and the keyboard stand; for a human | PASS* - same |
| Block removal while playing | PASS - koto half removed with `/setblock`: both halves gone, screen closed, GI `InstrumentOpen:0b`; stand broken while playing: screen closed, keyboard drops | PASS - same |
| E3.1-E3.3 record by button and key (SDL grave) | PASS | PASS |
| E4.3 redstone (`shouldRedstoneWireConnectTo`) | PASS - wire only on the play side; lever-on toggles `playing` | PASS - same |
| E4.5 stack sizes (`ItemInstance` mixin on Fabric) | PASS - writable 16 + 4; burned writable and built-in records 1; instruments 1 | PASS - same |
| Loot tables | PASS - destroy drops looper + record, one koto, one keyboard, stand + keyboard; with `tnt_explosion_drop_decay` loopers drop as rarely as vanilla jukeboxes (`survives_explosion` applies) | PASS - same |
| Recipes (in a crafter) | PASS - guitar; record cloning gives the copy and the burned record back | PASS - same |
| Advancements | PASS - Composer, Interesting Record, Holan'i, True Weeb; guitar recipe unlocked by acacia planks | PASS - same |
| E5.1 save and reload | PASS - also the game rule (33) kept in `data/minecraft/game_rules.dat` | PASS - tags under `NeoForgeData` |
| Game rule from older worlds | PASS - 1.21.11 world keeps 77; 1.21.1 world's `evenmoreinstruments_looperMaxNotes` 42 loads as `evenmoreinstruments:looper_max_notes` 42; their records play | PASS - same (1.21.1 rule from the Fabric world copy) |
| E6.1-E6.3, E6.6 dedicated server, two clients | PASS - Bob hears and sees Alice's looper, parrot dances; permissions as before | PASS - same |
| E6.7 protocol refusal | n/a | - (needs a patched client; `PROTOCOL_VERSION` unchanged) |
| E7 Create | BLOCKED (no Create for 26.3); no `Parsing error` | BLOCKED (same); no `Parsing error`, no `create/` recipes |
| E8.1 keys in Controls | PASS* - category and both keys | PASS* - Right Alt marked yellow (cosmetic) |
| E9 | HUMAN | HUMAN |

Findings:
1. **Fixed** (`f93388a`). 26.x adds four trumpet `NoteBlockInstrument`s; `ModItems` registers a note block instrument per
   value, so `trumpet`, `trumpet_exposed`, `trumpet_oxidized` and `trumpet_weathered_note_block_instrument` exist
   with no item model (missing-model cube) and no recipe. They open and play `minecraft:block.note_block.trumpet*`.
   They now have models and recipes (string, note block, copper block of that stage or its waxed form). Re-run
   2026-12-06 on NeoForge and Fabric, fresh world: no `Missing item model` and no `Parsing error` in the log; the 4
   items render the note block instrument model in the hotbar; a crafter made `trumpet` (copper block) and
   `trumpet_weathered` (waxed weathered copper) on NeoForge, `trumpet_oxidized` on Fabric. `RecipeTests` lists
   the 4 recipes (73 tests, unchanged).

Dedicated server notes: a new 26.3 server dir has `white-list=true`, and in offline mode a console `op` before the
player's first join stores a random UUID (vanilla); op players once they are online.

PORT_TESTING section 3 rows applied to 26.3 (see "26.3 port notes"): GUI rendering (E2, E3, E8), keybinds (E2.7,
E3.3, E8.1), data formats (loot tables with explosions, recipes and cloning in a crafter, advancements, no `Parsing
error`), save compatibility (game rules from 1.21.1 and 1.21.11 worlds, E5), redstone (E4.3), stack size (E4.5),
new loader versions (launch, tabs, dedicated server on both loaders). Also run for GI: block instrument poses and
block removal while playing, both loaders.

### Typed data results (26.3)

Run 2026-12-06 (automated, no human) with `tools/test-driver` on the `typed-channel/26.3` build, Fabric only, GI
5.2 from Maven local, client on workspace 8 with game audio on the `gi_test` null sink. Old world: a copy of the
Fabric `EMI Old` world made with the `port/1.21.1` build (see the 1.21.1 typed data results), so a 1.21.1 port
world (root `evenmoreinstruments` key, no `RecordDataVersion`) upgraded straight to 26.3. The 26.3 port's own
layout (`RecordDataVersion` in the old locations) is covered by `LegacyDataTests`' fixtures only.

| Check | Fabric |
|---|---|
| Old world loads and plays the same | PASS - vanilla asks to back up and upgrade the world first ("I Know What I'm Doing!"); then L at its root with `RecordDataVersion`, 4 guitar notes, `RepeatTick` 40, plays; the stand saves `LooperPos` only and the client's copy has the link |
| Link a keyboard and record | PASS - the migrated link records 3 notes into L2; the stand unpairs |
| Playback, relog | PASS - both loopers keep their notes after `disconnect` and reload |
| Break and replace | PASS - breaking a looper drops its record |
| Two clients on a dev server | not run (done on 1.21.1) |

NeoForge re-run (2026-12-06, automated): a NeoForge `EMI Old NF` world made with the `port/26.3` builds (EMI
`2fbe28a`, GI `d0b09c3`, from `git archive` snapshots): looper L at `0 -60 0` with 4 guitar notes recorded through a
paired guitar (`RepeatTick` 64), L2 at `3 -60 0` with an empty writable record, a keyboard stand at `3 -60 3` paired
to L2 with the adapter (`NeoForgeData.evenmoreinstruments.looper`), a guitar paired to L2 in the hotbar
(`looper_tag` as custom data), and a chest with a written record (2 guitar notes), `record_johnny` and an empty
record. All loopers saved in `NeoForgeData` with `RecordDataVersion` 5023. Then opened with the typed build:

| Check | NeoForge |
|---|---|
| Old world loads and plays the same | PASS - L at its root, 4 guitar notes, `RepeatTick` 64, plays notes 0, 2, 4, 7 in the recorded order; chest records unchanged |
| Link survives | PASS - the stand saves `LooperPos:[I;3,-60,0]` only and the client has the link; recording 3 notes from it fills L2 and unpairs it; the hotbar guitar's `looper_tag` reads as `LooperLink` and shows the Record button |
| Playback, relog | PASS - all loopers keep their notes and play after `disconnect` and reload |
| `/setblock` and `/give` with the new shapes | PASS - a looper with `Record` plays, a stand with `LooperPos` links, `/give` with `looper_tag={pos:[I;...]}` gives a paired guitar |
| Two clients on a dev server (the port world copied as the `nogui` NeoForge server's world) | PASS - both clients get the migrated stand link and hear L; Alice records through the stand, Bob hears L2 and sees the link removed; Alice pairs the stand to a `/setblock` looper and Bob's client gets the link (`SyncLooperLinkPacket`) |

Finding: a migrated looper keeps `NeoForgeData: {RecordDataVersion: 5023}` after saving and reloading.
`LooperBlockEntity.LEGACY_KEYS` doesn't list `RecordDataVersion`, so `dropLegacyData` leaves it behind (harmless: the
root `Record` wins on load).

### 26.4 results

Run 2026-12-11 (automated, no human) with `tools/test-driver` on Fabric (loader 0.20.1, API 0.169.3+26.4, Forge Config
API Port 26.4.1, Mod Menu 22.0.0-rc.1) and NeoForge 26.4.0.5-beta, GI 26.4 5.2 from Maven local, Architectury 23.0.1,
Java 25. Clients on workspace 9 with game audio on the `gi_test` null sink; servers with `nogui`. Fresh world
`EMI Test 264`. Only the rows the port put at risk were run, plus the smoke checks they need; the rest is listed
as skipped.

PORT_TESTING section 3 rows applied to 26.4 (see `MIGRATION_PLAN.md`, "26.4 port"):
- GUI rendering: GI 26.4 changed screen, note button and hover drawing (`renderInstrument`, `NoteButtonRenderer.render`,
  `extractContents`, `AbstractCycleButton`): every EMI screen (E2), the injected record button (E3), options screens.
- Sound API: GI's note sounds now resolve through `resolveAndSelectSound`: notes on every EMI instrument, held notes
  in the looper, looper playback (E3, E4).
- Data-pack format (pack format 104-129): recipes, tags, loot tables, advancements, no `Parsing error`.
- Config (Forge Config API Port v6 `ConfigRegistry` on Fabric): config file created and applied, Mod Menu entry.
- Commands (26.4's parsed command tree; `/emirecord` suggestions through `SuggestionProviders.serverOnly`,
  `CommandPermissionLevels`): `/emirecord` and its suggestions, single-player and dedicated server.
- Not applied: networking (`PROTOCOL_VERSION` 2.0 unchanged), item and block entity data, entity render states,
  item models, keybinds, creative tab API.

| Check | Fabric | NeoForge |
|---|---|---|
| E2.1/E2.4 every item instrument opens and plays | PASS - 6 item instruments and 20 note block instruments: screen class, 21/24 notes, one sound per key and mouse press | PASS - identical to Fabric (diffed) |
| Koto and keyboard screens | PASS - `KotoScreen`, `KeyboardScreen` render and play (`koto_note_0`, `keyboard_note_0_stereo`) | PASS |
| E3.1/E3.2 record button, record and play back | PASS - "Record (`` ` ``)" then "Stop", pressed note and ring drawn; L loops the 3 notes about 10 ticks apart with note particles | PASS - same |
| E3.10 held notes in the looper | PASS - nightwind horn ATTACK + HOLD from `block:x0y-60z0`, released; stopping L releases at once | PASS - same |
| Data pack (format 104-129) | PASS - 34 recipes, 20 advancements, 4 loot tables, no `create/`; item and block tags match; record cloning in a crafter; no `Parsing error` | PASS - same |
| E2.6 config (FCAP v6 on Fabric) | PASS - the options button rewrites `evenmore_instrument_configs.toml`, the value survives a restart, a deleted file is recreated with defaults; Mod Menu shows EMI 6.2 (no config screen, as before) | PASS - file updated |
| `/emirecord` (single-player and dedicated server) | PASS - save, burn, remove, play; `burn` and `remove` suggest saved records; a non-op sees only `burn` and `save` is refused | FAIL - `remove` suggests nothing (Finding 1); the rest as Fabric. Re-run after `61bb498`: PASS - `remove` suggests saved records, single-player and dedicated server |
| E5.1 save and reload | PASS - L keeps its record and plays after a client restart | PASS - L keeps its 2 recorded notes after a rejoin |
| E6.1 dedicated server boots | PASS - `Done`, no `Parsing error` | PASS - same |
| E7 Create | BLOCKED (no Create for 26.4); no `Parsing error`, no `create/` recipes | BLOCKED (same) |
| E9 | HUMAN | HUMAN |

Skipped (rows the port did not touch): E1 tabs and models, E2.2-E2.5, E2.7-E2.13, E3.3-E3.9, E4, E5.2-E5.5, E6.2-E6.9,
E8. GameTests: 89 passed (run by the porter).

Findings:
1. **Fixed** (`61bb498`; NeoForge only, NeoForge's merge). On NeoForge `/emirecord remove ` gets no record id suggestions, in
   single-player and on a dedicated server; `burn` gets them and `remove <id>` works. NeoForge sends the command tree
   through `CommandHelper.mergeCommandNode`, which caches copied nodes in a map keyed by `CommandNode`. Brigadier's node
   equality ignores suggestions, and the suggestion tree gives every node the same placeholder command, so
   `remove record` equals `save record` and gets its copy, which has no suggestions (checked against NeoForge
   26.4.0.5-beta's `CommandHelper` and patched `SuggestionBox.toPacket`). `save`'s argument is now `name` (it takes
   a new id; `burn` and `remove` keep `record`), so the two leaves differ. Re-run 2026-12-11 on NeoForge, world
   `EMI Test 264` with a saved record: `suggest /emirecord remove ` and `burn ` list it, `save ` suggests nothing;
   `save` (a channel-filled record in hand), `remove` and `burn` run with their usual messages, and a record saved
   in the session shows in both lists and leaves them after `remove`. Dedicated server (`nogui`): `remove ` and
   `burn ` list the server's saved record. Fabric: the same lines, unchanged. GameTests: 89 passed. 26.3 is not
   affected: its NeoForge merges the server's own nodes, whose commands (`saveRecord`, `removeRecord`) differ.

### 26.4.1 results

Run 2026-12-25 (automated, no human) after the branch moved to 26.4.1 (see `MIGRATION_PLAN.md`, "26.4.1"). A hotfix
release with no code change, so only boot and compatibility were checked: the one EMI jar per loader against both
26.4 and 26.4.1. Production jars on `nogui` dedicated servers in fresh dirs, with GI 26.4.1 5.2.2 from Maven local,
Forge Config API Port 26.4.4, Fabric Loader 0.20.1 and Java 25; other jars from Modrinth and Fabric/NeoForged Maven.

Built jars' dependencies: Fabric `minecraft ~26.4`, `fabricloader >=0.20.0`, `fabric-api *`, `architectury >=23.0.1`,
`forgeconfigapiport *`, `genshinstrument >=5.2`; NeoForge `neoforge [26.4.0.5-beta,)`, `architectury [23.0.1,)`,
`minecraft [26.4, 26.5)`, `genshinstrument [5.2,)`. None refuses 26.4 or GI 5.2.

| Check | Result |
|---|---|
| Fabric server, MC 26.4, Fabric API 0.169.4+26.4, Architectury 23.2.3 | PASS - EMI 6.2.1 and GI 5.2.2 load, burned records load, `Done`, no EMI error, no `Parsing error` |
| Fabric server, MC 26.4.1, Fabric API 0.170.1+26.4.1, Architectury 23.3.6 | PASS - same |
| NeoForge server, 26.4.0.5-beta (MC 26.4), Architectury 23.0.1 | PASS - same; one netty kqueue probe exception in log4j's debug appender, not EMI's |
| Fabric dev client (26.4.1, workspace 9): world, creative tab, E2.1/E2.4 | PASS - Music Production tab has its 8 items; the guitar opens `GuitarScreen` (21 notes) and a key and a mouse press play `guitar_note_0`/`guitar_note_10`; the harp note block instrument opens `NoteBlockInstrumentScreen` (24 notes) and plays `minecraft:block.note_block.harp`; no `Parsing error`, no EMI error |
| GameTests | PASS - 93 passed |

Both Fabric servers on a superflat world log vanilla's `No key layers in MapLike[{}]` (from `level-type=flat` with
empty generator settings; a default world on 26.4.1 doesn't). Skipped: every other row (no data, network or API
change). HUMAN: none new beyond the 26.4 list; a NeoForge 26.4.1 jar waits for a NeoForge build Architectury runs on.

### Findings from the agentic run

Run 2026-12-05 (automated, no human) with `tools/test-driver` on Fabric and Forge 47.2.30 (dev runs), keyboard
layout `us,il`. Labels showing Hebrew letters or `;` for the grave key in some Fabric cells came from the Hebrew
layout being active then (vanilla `InputConstants.Key.getDisplayName()`); with the US layout they read `` ` ``.
No EMI or GI source was changed.

**Re-run** 2026-12-05 at `e8e632d` (after the fixes below), same setup, both loaders: E1.1, E2.7, E3.1-E3.8,
E4.4, E5.1, E5.2, E6.1, E6.5, E6.9 (new) and E8.1, all PASS (E1.1 and E6.1 on Forge, E8.1 on both: PASS*).
Findings 1-7 are fixed; Finding 8 is intended. No new findings.

1. **Fixed** in `2b213fc` (re-run E2.7: holding Right Alt keeps `pitch=0`, plays Full while held; E8.1).
   **Holding Right Alt on the violin or pipa screen transposes the instrument and it stays transposed**
   (E2.7, E8.1; both loaders). Repro: open the violin, hold Right Alt (a second press before the release, as key repeat sends),
   release, play a note: `pitch=1 transposed=true` until Left Alt is pressed. A single tap works (Full while held,
   no transposition). Cause: `CyclableInstrumentScreen.changeSoundType`
   (`common/src/client/.../CyclableInstrumentScreen.java:65-67`) returns `false` for a second press while
   `soundTypeChanged` is set, so `keyPressed` (:45-47) falls through to GI's `InstrumentScreen.keyPressed`, whose
   transpose-up handler fires because EMI's `INSTRUMENT_TYPE_MODIFIER` default (`KeyMappings.java:16-21`, Right
   Alt) is the same key as GI's `TRANSPOSE_UP_MODIFIER` (GI `InstrumentKeyMappings.java:28-32`). The release is then
   consumed by `changeSoundType` (:51, :68-74), so GI's transposition never sees the key-up and never resets.
   Vanilla 1.20.1 sends both PRESS and REPEAT to `Screen.keyPressed`. Both loaders' Controls screens mark the two
   keys red.
2. **Fixed** in `b45ba66`, `c06defa` (re-run E3.4: both koto halves `{}` on client and server after Stop;
   E6.9: also on the other player's client).
   **Stopping a recording on a double block instrument clears the looper tag on one half only** (E3.4; both loaders,
   koto and keyboard). Repro: pair the koto (adapter, both halves get the tag), open it from one half, Record, play,
   Stop; `betag` that half `{}`, the other half `{looper:{pos:...}}` on server and client; opening that half shows
   a Record button the server refuses. Cause: `LooperRecordStateUtil.handleBlock`
   (`common/src/main/.../util/LooperRecordStateUtil.java:53-54`) removes and syncs the tag of `instrumentBlock`
   only, while `LooperUtil.getFromBlockInstrument` (`LooperUtil.java:113-127`) and pairing
   (`LooperAdapterItem.java:136-138`) handle both halves of an `IDoubleBlock`.
3. **Fixed** in `9d70ea4` (re-run E3.5: "Stop" after the options screen, one press stops; E3.8: a fresh
   pairing's first press records).
   **The client's recording flag goes out of step with the server** (E3.5, E3.8; both loaders).
   (a) Repro: Record, play, open Instrument Options and press Esc back: the button says "Record" while the player
   has `Recording:1b`; pressing it sends `record=true` again (label turns to "Stop") and a second press is needed to
   stop. Cause: `LooperOverlayInjector.onSetScreen` (`common/src/client/.../LooperOverlayInjector.java:114-121`)
   sets `isRecording = false` when the options screen replaces the instrument screen, and `afterScreenInit`
   (:78-86) always builds the button as "Record" instead of asking the server's state.
   (b) Repro: E3.8 (remove the looper, press Record: refused), then pair a fresh looper and press Record: the client
   sends Stop and the button disappears; `Recording:0b`. Cause: `handleLooperRemoved` (:89-92) clears the button
   and screen but not `isRecording`, which `onRecordPress` (:135-143) set before the refusal.
4. **Fixed** in `9d70ea4`, `c06defa` (re-run E5.2: tag and Record button after a rejoin and a chunk reload;
   E6.5: Bob, away during the pairing, gets both).
   **A paired block instrument shows no Record button after a reload, a chunk reload, or to another player**
   (E5.2, E6.5; both loaders; the suspected FAIL confirmed). Repro: pair the keyboard with the adapter, save and
   quit, rejoin (or go 400 blocks away and back, or have a second player open it): the server has the tag
   (`data get block`: `ForgeData`/`evenmoreinstruments`), the client's `betag` is `{}` on both halves, no button.
   Cause: neither `ModInstrumentBlockEntity` (`common/src/main/.../block/blockentity/ModInstrumentBlockEntity.java`)
   nor GI's `InstrumentBlockEntity` overrides `getUpdateTag`/`getUpdatePacket`, so the mod tag only reaches the
   client through `SyncModTagPacket` at pairing (`LooperAdapterItem.java:136-138`), to the pairing player; and
   `LooperOverlayInjector.afterScreenInit` (:64-73) only asks the server (`DoesLooperExistPacket`) when the client
   already has the tag.
5. **Fixed** in `c59ad71` (re-run E6.1: plain `:fabric:runServer` reaches `Done`; E4.4: the parrot mixin still
   applies on the client).
   **Fabric dev `runServer` crashes** (E6.1, like GI's Finding 1): `Error parsing or using Mixin config
   mixins.evenmoreinstruments.optional.json ... could not be read`. `fabric.mod.json:30-32` lists the config, which
   lives in `fabric/src/client/resources`; Loom's server run has only `main` on its classpath (the GameTest run
   already adds `sourceSets.client.output` in `fabric/build.gradle`). Production jars merge both, so probably
   dev-only. Workaround used: launch with `fabric/build/resources/client` appended to the classpath.
6. **Fixed** in `b45ba66` (re-run E3.2, E3.7 on both loaders: the guitar is left with no NBT).
   **Stopping a recording leaves an empty `evenmoreinstruments:{}` compound on the instrument** (E3.2, E3.7; both
   loaders). `LooperUtil.remLooperTag` (`LooperUtil.java:41-46`) removes only the `looper` key. Harmless so far
   (instruments don't stack), noted because the item no longer equals a fresh one.
7. **Fixed** in `c6a5983` (re-run E1.1: no `koto_model` line on either loader; the koto renders).
   **Model warning for the koto** (E1.1; both loaders): `Unable to load model: 'minecraft:koto_model' referenced from
   evenmoreinstruments:koto#...`. `assets/evenmoreinstruments/models/block/koto_left.json:3` has
   `"parent": "koto_model"` without a namespace; the old loader-specific repo has the same line and the koto still
   renders.
8. **Intended** (Stav, 2026-12-05).
   **Right-clicking a looper holding a burned record with an instrument also toggles playback** (E4.1; both
   loaders; the old repo behaves the same). "Record already burned" is shown, then `pairInstrumentItem`
   (`LooperBlock.java:228-243`) returns `FAIL`, so the action chain (:132-138) goes on to `cyclePlaying`.

### Driver actions EMI needs

GI's driver has no way to click a block, sneak, press a key through the game's input path, or read the
client's world, chat or items. Rows above assume these (names are suggestions, to reconcile with the driver):

| Action | Does | Used by |
|---|---|---|
| `useon <x> <y> <z> <face> [off]` | `gameMode.useItemOn` with a hit on the face's centre, then swing | Pairing, inserting, toggling, ejecting, placing koto/keyboard, levers |
| `sneak on\|off` | Holds the sneak key so the server sees `isShiftKeyDown` | Eject (E3.10, E4.1) |
| `key <name> [down\|up\|tap]` | Presses a key through `KeyboardHandler.keyPress`, so key mappings and `ClientScreenInputEvent` fire (unlike `kd`, which calls the screen) | Record key (E3.3), F5 (E2.12) |
| `actionbar` | Prints the current action bar message (`Gui` overlay) | Pairing and looper messages |
| `chatlog` | Prints chat and command feedback since the last call | Command results, `data get`, advancements |
| `bstate <x> <y> <z>` | Prints the client's block state | Looper `playing`/`record_in`/`looping`, stand, wire |
| `betag <x> <y> <z>` | Prints the client's looper link of a block entity (`BlockLooperLinks.getLooperLink`) | E3.4, E5.2, E6.5 |
| `hand [off]`, `inv` | Prints the client's held stack (item, count, NBT) / inventory stacks | Looper tag on items, bow, stacking |
| `creativetab <id>\|list` | Lists a creative tab's items in display order with names / the tab order | E1.3, E1.4 |
| `screenopen modlist\|controls\|inventory` | Opens a vanilla or loader screen | E1.2, E8.1 |
| `lookat <x> <y> <z>` | Turns the camera to a point | Screenshots of blocks and particles |
| `particles <x> <y> <z> <r>` | Counts note particles near a point since the last call | Playback (E3.2, E4.2, E6.3) |
| `parrots <r>` | Lists nearby parrots on the client with `isPartyParrot()` and their jukebox position | E4.4, E6.3 |
| `emicfg get\|set <key> [value]` | Reads or sets EMI's `ModClientConfigs` (GI's `cfg` only knows GI's) | E2.6 |
| `midicc <cc> <value> [ch]` | Sends a MIDI control change (sustain pedal is 64) | E2.8 |
| `tooltip <slot>` | Prints an item's tooltip lines | E4.6 |
| `suggest <command line>` | Prints the command suggestions the client gets for a partial command | E5.5, E6.6, E7 |
| `sounds` with game ticks | GI's `sounds`, with the client tick on each line | Replay timing (E3.2, E3.10) |
