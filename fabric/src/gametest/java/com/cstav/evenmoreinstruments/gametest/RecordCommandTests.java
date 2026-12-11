package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.util.WritableNoteType;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.item.emirecord.RecordChannel;
import com.cstav.evenmoreinstruments.item.emirecord.RecordRepository;
import com.cstav.evenmoreinstruments.item.emirecord.RecordedNote;
import com.cstav.genshinstrument.networking.packet.instrument.util.HeldSoundPhase;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.DataResult;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.ExecutionCommandSource;
import net.minecraft.commands.ParseContext;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static com.cstav.evenmoreinstruments.gametest.EMIGameTestUtil.*;

/**
 * {@code /emirecord}, run through the server's command tree as an operator.
 */
@SuppressWarnings("unused")
public class RecordCommandTests {
    /**
     * {@code /emirecord} writes the shared burned record files, so these tests run apart from the rest.
     * An environment that changes nothing: tests run in batches by environment.
     */
    private static final String ENVIRONMENT = "evenmoreinstruments_gametest:record_command";
    private static final String ERROR_PREFIX = "commands.evenmoreinstruments.emirecord.failed.";
    private static final String BUILT_IN = EMIMain.MODID + ":johnny";


    //#region Helpers

    /**
     * Runs {@code command} at once, throwing its error as the dispatcher did before 26.4: since 26.4 the
     * server keeps only the parsed command tree ({@link Commands#parseBox}), and running a command through
     * {@link Commands#performPrefixedCommand} only reports errors to the source.
     */
    private static void run(final ServerPlayer player, final String command) throws CommandSyntaxException {
        final CommandSourceStack source = player.createCommandSourceStack()
            .withPermission(LevelBasedPermissionSet.GAMEMASTER).withSuppressedOutput();

        //noinspection resource
        player.level().getServer().getCommands().parseBox()
            .parse(command, ParseContext.of(source))
            .unpack()
            .executeAll(source, ExecutionCommandSource.resultConsumer());
    }

    /**
     * Checks {@code command} fails with the {@code /emirecord} error {@code error}, and that the error message
     * can be sent to a remote player: system chat encodes it with {@link ComponentSerialization#CODEC}, which
     * refuses translation arguments that are neither components nor primitives.
     */
    private static void checkFails(final ServerPlayer player, final String command, final String error) {
        try {
            run(player, command);
        } catch (CommandSyntaxException e) {
            final String key = (e.getRawMessage() instanceof Component component
                && component.getContents() instanceof TranslatableContents translatable)
                ? translatable.getKey()
                : e.getMessage();

            check((ERROR_PREFIX + error).equals(key), "/" + command + " failed with " + key + " instead of " + error);

            final DataResult<Tag> encoded = ComponentSerialization.CODEC.encodeStart(
                player.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                ComponentUtils.fromMessage(e.getRawMessage())
            );
            check(encoded.isSuccess(), "/" + command + "'s error can't be sent: "
                + encoded.error().map(DataResult.Error::message).orElse(""));
            return;
        }
        throw new CheckFailedException("/" + command + " did not fail");
    }

    private static void hold(final ServerPlayer player, final ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    /**
     * @return The record's burned media id as a string, or null if not burned
     */
    private static String burnedMedia(final ItemStack record) {
        final Identifier media = record.get(ModDataComponents.BURNED_MEDIA.get());
        return (media == null) ? null : media.toString();
    }

    /**
     * Gives the record a channel with only an instrument id. Not writable, so the record counts as burned.
     */
    private static void setInstrumentId(final ItemStack record, final String instrumentId) {
        record.set(ModDataComponents.CHANNEL.get(),
            new RecordChannel(false, Optional.of(Identifier.parse(instrumentId)), Optional.empty(), List.of()));
    }

    //#endregion


    @GameTest(environment = ENVIRONMENT)
    public void burnSetsBurnedMedia(final GameTestHelper helper) throws CommandSyntaxException {
        final ServerPlayer player = player(helper, 1, 1);
        final ItemStack record = new ItemStack(ModItems.RECORD_WRITABLE.get());
        hold(player, record);

        run(player, "emirecord burn " + BUILT_IN);

        check(BUILT_IN.equals(burnedMedia(record)), "BurnedMedia not set");
        check(record.getMaxStackSize() == 1, "burned record still stacks");

        logout(player);
        helper.succeed();
    }

    @GameTest(environment = ENVIRONMENT)
    public void burnFindsRecordInOffHand(final GameTestHelper helper) throws CommandSyntaxException {
        final ServerPlayer player = player(helper, 1, 1);
        final ItemStack record = new ItemStack(ModItems.RECORD_WRITABLE.get());
        hold(player, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, record);

        run(player, "emirecord burn " + BUILT_IN);
        check(BUILT_IN.equals(burnedMedia(record)),
            "the off hand's record was not burned");

        logout(player);
        helper.succeed();
    }

    @GameTest(environment = ENVIRONMENT)
    public void saveStoresACopy(final GameTestHelper helper) throws CommandSyntaxException {
        final ServerPlayer player = player(helper, 1, 1);
        final ItemStack record = new ItemStack(ModItems.RECORD_WRITABLE.get());
        // Not writable, so burned
        setInstrumentId(record, "gametest:before");
        hold(player, record);

        run(player, "emirecord save gametest:detached");
        setInstrumentId(record, "gametest:after");

        final Optional<RecordChannel> saved = RecordRepository.getRecord(Identifier.fromNamespaceAndPath("gametest", "detached"));
        run(player, "emirecord remove gametest:detached");

        check(saved.isPresent(), "saved record not found");
        check(saved.get().instrumentId().equals(Optional.of(Identifier.parse("gametest:before"))),
            "changing the record's item changed the saved record");

        logout(player);
        helper.succeed();
    }

    /**
     * A file {@code /emirecord save} wrote before the channel was typed: {@code Writable} a number,
     * recorded notes with {@code NoteType}, a held one with {@code HeldPhase}
     */
    private static final String OLD_GENERATED_RECORD = """
        {"Writable": 0, "RepeatTick": 61, "InstrumentId": "evenmoreinstruments:violin", "Notes": [
            {"Volume": 0.53, "SoundType": "evenmoreinstruments:keyboard", "Pitch": -3, "Timestamp": 12, "NoteType": "REGULAR", "SoundIndex": 0},
            {"Volume": 0.7, "SoundType": "evenmoreinstruments:violin_full", "Pitch": 2, "Timestamp": 20, "NoteType": "HELD", "SoundIndex": 7, "HeldPhase": "ATTACK"}
        ]}""";

    private static Path generatedRecordFile(final GameTestHelper helper, final String name) {
        return helper.getLevel().getServer().getWorldPath(LevelResource.GENERATED_DIR)
            .resolve("gametest").resolve(EMIMain.MODID).resolve("records").resolve(name + ".json");
    }

    @GameTest(environment = ENVIRONMENT)
    public void oldGeneratedRecordFileLoads(final GameTestHelper helper) throws IOException {
        final Path file = generatedRecordFile(helper, "old_generated");
        Files.createDirectories(file.getParent());
        Files.writeString(file, OLD_GENERATED_RECORD);

        final Optional<RecordChannel> loaded = RecordRepository.getRecord(Identifier.fromNamespaceAndPath("gametest", "old_generated"));
        RecordRepository.removeRecord(Identifier.fromNamespaceAndPath("gametest", "old_generated"));

        check(loaded.isPresent(), "old generated record not loaded");
        final RecordChannel channel = loaded.get();
        check(!channel.writable() && channel.repeatTick().equals(Optional.of(61))
            && channel.instrumentId().equals(Optional.of(EMIMain.loc("violin"))), "old generated record's fields not read: " + channel);
        check(channel.notes().equals(List.of(
            new RecordedNote(-3, .53f, 12, Optional.of(WritableNoteType.TAPPED), 0, EMIMain.loc("keyboard"), Optional.empty()),
            new RecordedNote(2, .7f, 20, Optional.of(WritableNoteType.HELD), 7, EMIMain.loc("violin_full"), Optional.of(HeldSoundPhase.ATTACK))
        )), "old generated record's notes not read: " + channel.notes());
        helper.succeed();
    }

    @GameTest(environment = ENVIRONMENT)
    public void saveWritesTheRecordFileFormat(final GameTestHelper helper) throws CommandSyntaxException, IOException {
        final ServerPlayer player = player(helper, 1, 1);
        final ItemStack record = new ItemStack(ModItems.RECORD_WRITABLE.get());
        record.set(ModDataComponents.CHANNEL.get(), new RecordChannel(false, Optional.of(EMIMain.loc("violin")), Optional.of(61), List.of(
            new RecordedNote(-3, .53f, 12, Optional.of(WritableNoteType.TAPPED), 0, EMIMain.loc("keyboard"), Optional.empty()),
            new RecordedNote(2, .7f, 20, Optional.of(WritableNoteType.HELD), 7, EMIMain.loc("violin_full"), Optional.of(HeldSoundPhase.ATTACK))
        )));
        hold(player, record);

        run(player, "emirecord save gametest:file_format");
        final JsonObject saved = JsonParser.parseString(Files.readString(generatedRecordFile(helper, "file_format"))).getAsJsonObject();
        run(player, "emirecord remove gametest:file_format");

        // The old file's format, with Writable written as a boolean and the tapped note as TAPPED
        final JsonObject expected = JsonParser.parseString(OLD_GENERATED_RECORD).getAsJsonObject();
        expected.addProperty(EMIRecordItem.WRITABLE_TAG, false);
        expected.getAsJsonArray(EMIRecordItem.NOTES_TAG).get(0).getAsJsonObject().addProperty(EMIRecordItem.NOTE_TYPE, "TAPPED");
        check(saved.equals(expected), "record file format changed: " + saved);
        check(saved.getAsJsonPrimitive(EMIRecordItem.WRITABLE_TAG).isBoolean(), "Writable not saved as a boolean");
        check(saved.getAsJsonPrimitive(EMIRecordItem.REPEAT_TICK_TAG).getAsString().equals("61"), "RepeatTick not saved as an int");

        logout(player);
        helper.succeed();
    }

    @GameTest(environment = ENVIRONMENT)
    public void burnErrors(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 1, 1);

        hold(player, ItemStack.EMPTY);
        checkFails(player, "emirecord burn " + BUILT_IN, "no_record");

        hold(player, new ItemStack(ModItems.RECORD_WRITABLE.get(), 2));
        checkFails(player, "emirecord burn " + BUILT_IN, "too_many");

        final ItemStack burned = new ItemStack(ModItems.RECORD_WRITABLE.get());
        burned.set(ModDataComponents.BURNED_MEDIA.get(), Identifier.parse(BUILT_IN));
        hold(player, burned);
        checkFails(player, "emirecord burn " + BUILT_IN, "record_already_burned");

        final ItemStack empty = new ItemStack(ModItems.RECORD_WRITABLE.get());
        hold(player, empty);
        checkFails(player, "emirecord burn gametest:no_such_record", "record_invalid");
        check(!empty.has(ModDataComponents.BURNED_MEDIA.get()), "an unknown record was burned");

        logout(player);
        helper.succeed();
    }

    @GameTest(environment = ENVIRONMENT)
    public void saveRejectsIllegalNames(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 1, 1);
        hold(player, ItemStack.EMPTY);

        checkFails(player, "emirecord save " + EMIMain.MODID + ":mine", "invalid_namespace");
        checkFails(player, "emirecord save gametest:my.record", "illegal_name");

        logout(player);
        helper.succeed();
    }

    @GameTest(environment = ENVIRONMENT)
    public void removeRejectsPathTraversal(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 1, 1);

        // Where gametest:../../sentinel points from gametest's records directory
        //noinspection resource
        final Path sentinel = player.level().getServer().getWorldPath(LevelResource.GENERATED_DIR)
            .resolve("gametest").resolve("sentinel.json");

        try {
            Files.createDirectories(sentinel.getParent());
            Files.writeString(sentinel, "{}");

            checkFails(player, "emirecord remove gametest:../../sentinel", "record_invalid");
            check(Files.exists(sentinel), "remove deleted a file outside the records directory");

            Files.delete(sentinel);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        logout(player);
        helper.succeed();
    }

}
