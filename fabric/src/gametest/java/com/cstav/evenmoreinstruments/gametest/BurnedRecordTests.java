package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.LooperBlock;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.block.util.WritableNoteType;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.item.emirecord.BurnedRecordItem;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.item.emirecord.RecordRepository;
import com.cstav.genshinstrument.sound.registrar.HeldNoteSoundRegistrar;
import com.cstav.genshinstrument.sound.registrar.NoteSoundRegistrar;
import dev.architectury.registry.registries.RegistrySupplier;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.cstav.evenmoreinstruments.gametest.EMIGameTestUtil.*;

/**
 * The records shipped with EMI: their data, and playing them on a looper.
 */
@SuppressWarnings("unused")
public class BurnedRecordTests implements FabricGameTest {
    private static final List<String> BUILT_IN = List.of("johnny", "super_idol", "oven_kid", "sad_violin", "rickroll");
    private static final List<RegistrySupplier<Item>> BURNED_RECORDS = List.of(
        ModItems.RECORD_JOHNNY, ModItems.RECORD_SUPER_IDOL, ModItems.RECORD_OVEN_KID,
        ModItems.RECORD_SAD_VIOLIN, ModItems.RECORD_RICKROLL
    );


    @GameTest(template = EMPTY_STRUCTURE)
    public void builtInRecordsLoaded(final GameTestHelper helper) {
        for (final String name : BUILT_IN) {
            final ResourceLocation id = new ResourceLocation(EMIMain.MODID, name);
            check(RecordRepository.getRecords().contains(id), "built-in record " + id + " not loaded");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void builtInRecordNotesExist(final GameTestHelper helper) {
        for (final String name : BUILT_IN) {
            final ResourceLocation id = new ResourceLocation(EMIMain.MODID, name);
            final Optional<CompoundTag> channel = RecordRepository.getRecord(id);
            check(channel.isPresent(), "built-in record " + id + " not loaded");

            final ListTag notes = channel.get().getList(EMIRecordItem.NOTES_TAG, Tag.TAG_COMPOUND);
            check(!notes.isEmpty(), id + " has no notes");

            for (final Tag rawNote : notes) {
                final CompoundTag note = (CompoundTag) rawNote;
                final ResourceLocation soundType = new ResourceLocation(note.getString(EMIRecordItem.SOUND_TYPE_TAG));
                final int index = note.getInt(EMIRecordItem.SOUND_INDEX_TAG);

                final Object[] sounds = WritableNoteType.HELD.name().equals(note.getString(EMIRecordItem.NOTE_TYPE))
                    ? HeldNoteSoundRegistrar.getSounds(soundType)
                    : NoteSoundRegistrar.getSounds(soundType);

                check(sounds != null, id + " uses the unregistered sound type " + soundType);
                check(index >= 0 && index < sounds.length, id + " uses " + soundType + " index " + index
                    + ", out of its " + sounds.length + " sounds");
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void burnedRecordsPlayInLooper(final GameTestHelper helper) {
        final List<LooperBlockEntity> loopers = new ArrayList<>();

        for (int i = 0; i < BURNED_RECORDS.size(); i++) {
            final BlockPos pos = new BlockPos(1 + i, 1, 1);
            final LooperBlockEntity lbe = placeLooper(helper, pos);
            final Item record = BURNED_RECORDS.get(i).get();

            lbe.setItem(0, new ItemStack(record));

            final String media = lbe.getItem(0).getOrCreateTag().getString(BurnedRecordItem.BURNED_MEDIA_TAG);
            check(RecordRepository.getRecord(new ResourceLocation(media)).isPresent(), record + " burns the unknown record " + media);
            check(lbe.hasFootage(), record + " gave the looper no footage");
            check(!lbe.isWritable(), record + " is writable");
            check(helper.getBlockState(pos).getValue(LooperBlock.PLAYING), "looper not playing " + record);
            check(helper.getBlockState(pos).getValue(LooperBlock.RECORD_IN), "looper does not show " + record + " as inserted");

            loopers.add(lbe);
        }

        helper.succeedWhen(() -> {
            for (final LooperBlockEntity lbe : loopers) {
                check(lbe.getTicks() > 0, "looper at " + lbe.getBlockPos() + " is not advancing");
            }
        });
    }

}
