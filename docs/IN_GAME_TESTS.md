# In-game tests - 1.20.1 multiloader

## Automated system tests (Fabric GameTest)

`fabric/src/gametest/` is a test-only mod (`evenmoreinstruments_gametest`, not shipped, not on the
`runClient`/`runServer` classpath). It uses real `ServerPlayer` mock players
(`GameTestHelper.makeMockServerPlayerInLevel`, always in creative); packets sent to them are read back
from their connection's queue by channel id (`evenmoreinstruments:<packet class name, lowercased>`).
Client-to-server packets are driven through `handle(player)`, and notes are played through Genshin
Instruments' `NoteSoundPacketUtil`, so the real note events reach the looper.

Run headless (no window):

```
JAVA_HOME=$HOME/.jdks/openjdk-23.0.2 ./gradlew :fabric:runGametest
```

Exit code 0 and `All 53 required tests passed :)` in the log; JUnit report at
`fabric/build/gametest/report.xml`. The world is created in `fabric/build/gametest/`.
Tests changing shared state (game rules, `/emirecord`) run in their own batches.
The log must show no `Parsing error` lines: the Create recipes and their advancement load only with Create
(`fabric:load_conditions` here, `conditions` on Forge).

| Class | Covers |
|---|---|
| `LooperRecordingTests` | Recording end to end: writable record, pairing a guitar on the looper, record packet, notes, stop (notes, `InstrumentId`, `Writable`, `RepeatTick`, burned record, playing, player flag and guitar tag cleared); a looper locked by one player ignores another's notes and refuses their record press; `evenmoreinstruments_looperMaxNotes` caps notes, and -1 uncaps them; a record ejected mid-recording loses its partial notes, and the emptied looper drops its channel and recording state (also after a reload, healing loopers saved that way); leaving or stopping after pressing record but before the first note; the instrument leaving the hand stops the recording; respawning releases the looper |
| `BurnedRecordTests` | The 5 built-in records load; every note's sound type and index exist in Genshin Instruments' registrars; each burned record item resolves and plays in a looper |
| `LooperAdapterTests` | Use without a player (dispenser) passes; pairing either koto half tags both halves and syncs both; syncing loopers needs footage in both; a lone koto half paired to a looper that is gone loses its tag |
| `LooperRedstoneTests` | A pulse toggles playing, a held signal doesn't toggle again, and doesn't play a looper whose record was ejected; comparator reads 15 while playing; wire connects only on the play side |
| `LooperRecordDropTests` | The record drops when the looper is removed without a player, and once when a player breaks it |
| `InstrumentTests` | Koto placement (both halves, facing, part; needs a floor and a free side); breaking either half removes both and drops one koto; keyboard stand gets a keyboard (taken only from a survival player's hand) and only opens with it, keeps it when turned and drops it when broken; the violin needs its bow |
| `NbtRoundTripTests` | Looper (record, ticks, channel), instrument looper tag and player recording flag survive save and load; block entities' and players' EMI data is copied on save and on load, not shared with the saved tag; a legacy looper migrates into an unwritable channel and burns into an inserted writable record |
| `RecordCommandTests` | `/emirecord burn` sets `BurnedMedia`, also on a record in the off hand, and its errors (no record, stack of 2, already burned, unknown id); `save` rejects EMI's namespace and dots, and stores a copy of the record's channel; `remove` refuses `../` paths |
| `RecordItemTests` | Record insertion advancements; record cloning recipe (one of each, burned record given back, nothing else in the grid); writable record stack sizes; inspecting a writable record (glint, name, stack size) adds no tag |

Not covered: Forge, client-side packet handling, rendering, sounds.
