package com.cstav.evenmoreinstruments.block.blockentity;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.LooperBlock;
import com.cstav.evenmoreinstruments.block.ModBlocks;
import com.cstav.evenmoreinstruments.block.util.WritableNoteType;
import com.cstav.evenmoreinstruments.gamerule.ModGameRules;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem;
import com.cstav.evenmoreinstruments.networking.EMIPacketHandler;
import com.cstav.evenmoreinstruments.networking.packet.LooperPlayStatePacket;
import com.cstav.evenmoreinstruments.util.LegacyBlockEntityData;
import com.cstav.evenmoreinstruments.util.LooperRecordEntityData;
import com.cstav.evenmoreinstruments.util.LooperUtil;
import com.cstav.genshinstrument.networking.packet.instrument.NoteSoundMetadata;
import com.cstav.genshinstrument.networking.packet.instrument.util.HeldNoteSoundPacketUtil;
import com.cstav.genshinstrument.networking.packet.instrument.util.HeldSoundPhase;
import com.cstav.genshinstrument.networking.packet.instrument.util.NoteSoundPacketUtil;
import com.cstav.genshinstrument.sound.NoteSound;
import com.cstav.genshinstrument.sound.held.HeldNoteSound;
import com.cstav.genshinstrument.sound.held.InitiatorID;
import com.cstav.genshinstrument.sound.registrar.HeldNoteSoundRegistrar;
import com.cstav.genshinstrument.sound.registrar.NoteSoundRegistrar;
import com.cstav.genshinstrument.util.BiValue;
import com.mojang.logging.LogUtils;
import dev.architectury.event.events.common.PlayerEvent;
import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.ContainerSingleItem;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.cstav.evenmoreinstruments.item.emirecord.EMIRecordItem.*;

public class LooperBlockEntity extends BlockEntity implements ContainerSingleItem {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final String
        RECORD_TAG = "Record",
        RECORDING_TAG = "Recording",
        TICKS_TAG = "Ticks",
        /**
         * The footage of a looper saved before records existed, waiting for a record to be burned into.
         * See {@link LooperUtil#migrateLegacyLooper}
         */
        LEGACY_CHANNEL_TAG = "LegacyChannel"
    ;
    /**
     * The keys EMI saved the looper's data under before 6.2, in NeoForge's persistent data among others.
     * See {@link LegacyBlockEntityData}
     */
    private static final List<String> LEGACY_KEYS = List.of(
        RECORD_TAG, RECORDING_TAG, TICKS_TAG,
        "channel", "recording", "ticks", "repeatTick",
        EMIMain.MODID
    );

    /**
     * The item format of loopers saved before 1.20.5, see {@link #readRecord}
     */
    private static final String LEGACY_COUNT_TAG = "Count";
    /**
     * Minecraft 1.20.1's data version, the oldest EMI's records are read from
     */
    private static final int LEGACY_DATA_VERSION = 3465;

    public static void register() {
        PlayerEvent.PLAYER_QUIT.register(LooperBlockEntity::onPlayerLeave);
        PlayerEvent.PLAYER_CLONE.register(LooperBlockEntity::onPlayerClone);
    }


    private boolean locked = false;
    // Caching by UUID as respawning replaces the player entity instance
    // (was previously Player type)
    private UUID lockedBy = null;

    private ItemStack recordIn = ItemStack.EMPTY;
    private int ticks = 0;
    private boolean recording = false;
    /**
     * @see #LEGACY_CHANNEL_TAG
     */
    private @Nullable CompoundTag legacyChannel;

    private @Nullable LooperChannel channel;

    private final InitiatorID looperInitiatorID;

    /**
     * A set of cached notes as to use them
     * for pausing and resuming the looper.
     */
    protected final HashSet<BiValue<HeldNoteSound, NoteSoundMetadata>> cachedHeldNotes = new HashSet<>();
    protected void stopAndClearHeldSounds() {
        notifyHeldNotesPhase(HeldSoundPhase.RELEASE);
        cachedHeldNotes.clear();
    }


    /**
     * @return The channel (footage) of the inserted record, if there is one
     */
    public Optional<LooperChannel> getChannel() {
        return Optional.ofNullable(channel);
    }

    /**
     * @return The channel (footage) of the inserted record
     * @throws IllegalStateException If no record with a channel is inserted
     */
    private LooperChannel requireChannel() {
        if (channel == null)
            throw new IllegalStateException("Looper at " + getBlockPos() + " has no channel");

        return channel;
    }

    /**
     * Retrieves the channel (footage) information from the inserted record
     */
    private void updateChannel() {
        channel = isRecordIn() ? LooperChannel.fromRecord(recordIn).orElse(null) : null;
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag pTag, @NotNull HolderLookup.Provider pRegistries) {
        super.saveAdditional(pTag, pRegistries);

        pTag.putInt(TICKS_TAG, ticks);
        pTag.putBoolean(RECORDING_TAG, recording);

        if (isRecordIn()) {
            pTag.put(RECORD_TAG, recordIn.save(pRegistries));
        }
        if (legacyChannel != null) {
            pTag.put(LEGACY_CHANNEL_TAG, legacyChannel.copy());
        }
    }

    public boolean hasFootage() {
        return (channel != null) && channel.hasFootage();
    }

    public boolean isWritable() {
        return (channel != null) && channel.isWritable();
    }
    public void setWritable(final boolean writable) {
        requireChannel().setWritable(writable);
    }

    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    public boolean isRecordIn() {
        return !recordIn.isEmpty();
    }

    /**
     * Also reads the looper's data from where EMI saved it before 6.2, see {@link LegacyBlockEntityData}.
     * A looper saved before records existed keeps its footage in {@link #LEGACY_CHANNEL_TAG}.
     */
    @Override
    protected void loadAdditional(@NotNull CompoundTag pTag, @NotNull HolderLookup.Provider pRegistries) {
        super.loadAdditional(pTag, pRegistries);

        final CompoundTag legacyData = LegacyBlockEntityData.readLooperData(pTag);
        legacyChannel = LooperUtil.migrateLegacyLooper(legacyData)
            .or(() -> pTag.contains(LEGACY_CHANNEL_TAG, Tag.TAG_COMPOUND)
                ? Optional.of(pTag.getCompound(LEGACY_CHANNEL_TAG).copy())
                : Optional.empty()
            )
            .orElse(null);

        ticks = currentOrLegacy(pTag, legacyData, TICKS_TAG).getInt(TICKS_TAG);
        recording = currentOrLegacy(pTag, legacyData, RECORDING_TAG).getBoolean(RECORDING_TAG);
        recordIn = readRecord(currentOrLegacy(pTag, legacyData, RECORD_TAG).getCompound(RECORD_TAG), pRegistries);
        updateChannel();

        LegacyBlockEntityData.dropLegacyData(this, pTag, LEGACY_KEYS);

        // Heals loopers saved recording after their record was taken out
        if (channel == null) {
            setRecording(false);
        }
    }

    /**
     * @return {@code tag} if it holds {@code key}, {@code legacyData} otherwise
     */
    private static CompoundTag currentOrLegacy(final CompoundTag tag, final CompoundTag legacyData, final String key) {
        return tag.contains(key) ? tag : legacyData;
    }

    /**
     * Takes the footage of a looper saved before records existed, to be burned into a record
     * @return The footage as a record channel, if this looper has any
     */
    public Optional<CompoundTag> takeLegacyChannel() {
        final Optional<CompoundTag> channel = Optional.ofNullable(legacyChannel);
        legacyChannel = null;
        setChanged();
        return channel;
    }

    /**
     * Reads the record the looper saved. Loopers saved before 1.20.5 hold it in the old item format,
     * which the game's data fixers never see here, so it is fixed up from 1.20.1's data version.
     * The record then moves its own pre-1.20.5 data into its components as it loads.
     */
    private static ItemStack readRecord(final CompoundTag recordTag, final HolderLookup.Provider registries) {
        if (recordTag.isEmpty())
            return ItemStack.EMPTY;

        CompoundTag tag = recordTag;
        // "Count" (byte) became "count" (int) in 1.20.5: rely on that.
        if (tag.contains(LEGACY_COUNT_TAG, Tag.TAG_BYTE)) {
            tag = updateLegacyTagFormat(tag);
        }

        return ItemStack.parseOptional(registries, tag);
    }

    private static CompoundTag updateLegacyTagFormat(CompoundTag tag) {
        return (CompoundTag) DataFixers.getDataFixer().update(
            References.ITEM_STACK,
            new Dynamic<>(NbtOps.INSTANCE, tag),
            LEGACY_DATA_VERSION,
            SharedConstants.getCurrentVersion().getDataVersion().getVersion()
        ).getValue();
    }

    //#region ContainerSingleItem implementation

    // Assuming for single container, slots irrelevant:

    @Override
    public @NotNull ItemStack getTheItem() {
        return recordIn;
    }

    @Override
    public void setTheItem(@NotNull ItemStack pStack) {
        if (!(pStack.getItem() instanceof EMIRecordItem recordItem))
            return;

        recordIn = pStack.copyWithCount(1);
        recordItem.onInsert(recordIn, this);

        updateChannel();

        BlockState newState = getBlockState().setValue(LooperBlock.RECORD_IN, true);
        if (hasFootage())
            newState = setPlaying(true, newState);

        //noinspection DataFlowIssue
        getLevel().setBlock(getBlockPos(), newState, 3);
        setChanged();
    }

    @Override
    public @NotNull ItemStack splitTheItem(int pAmount) {
        if (!isRecordIn() || pAmount <= 0)
            return ItemStack.EMPTY;

        final ItemStack prev = recordIn;
        recordIn = ItemStack.EMPTY;
        // The record leaves with its footage; nothing may write to it anymore
        channel = null;
        setRecording(false);

        // Not when the looper itself is being removed
        //noinspection DataFlowIssue
        final BlockState state = getLevel().getBlockState(getBlockPos());
        if (state.getBlock() instanceof LooperBlock) {
            getLevel().setBlock(getBlockPos(),
                setPlaying(false, state)
                    .setValue(LooperBlock.RECORD_IN, false),
                3
            );
        }

        reset();

        return prev;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean stillValid(@NotNull Player pPlayer) {
        return Container.stillValidBlockEntity(this, pPlayer);
    }

    @Override
    public boolean canPlaceItem(int pIndex, ItemStack pStack) {
        return (pStack.getItem() instanceof EMIRecordItem) && !isRecordIn();
    }

    @Override
    public boolean canTakeItem(@NotNull Container pTarget, int pIndex, @NotNull ItemStack pStack) {
        return !isRecordIn();
    }

    //#endregion


    public LooperBlockEntity(BlockPos pPos, BlockState pBlockState) {
        super(ModBlockEntities.LOOPER.get(), pPos, pBlockState);
        this.looperInitiatorID = new InitiatorID(InitiatorID.Type.BLOCK,
            String.format("x%sy%sz%s", pPos.getX(), pPos.getY(), pPos.getZ())
        );
    }


    public void setRecording(final boolean recording) {
        this.recording = recording;
    }

    public void setTicks(final int ticks) {
        this.ticks = ticks;
    }

    /**
     * Increment the ticks of this looper by 1. Wrap back to the start
     * if the track finished playing.
     * @return The new tick value
     */
    @SuppressWarnings("UnusedReturnValue")
    public int incrementTick() {
        int ticks = getTicks();
        final int repTick = getRepeatTick();

        // Finished playing?
        if ((repTick != -1) && (ticks > repTick))
            ticks = onLooperEnd();
        else
            ticks++;

        setTicks(ticks);
        return ticks;
    }

    /**
     * Called after the Looper had finished playing a cycle.
     * Responsible for either replaying or ceasing,
     * depending on the {@link LooperBlock#LOOPING} state.
     *
     * @return The ticks to set the looper at
     */
    public int onLooperEnd() {
        // If we don't loop, disable playing
        if (!getBlockState().getValue(LooperBlock.LOOPING)) {
            //noinspection DataFlowIssue
            getLevel().setBlockAndUpdate(getBlockPos(), setPlaying(false, getBlockState()));
        }

        stopAndClearHeldSounds();

        return 0;
    }

    public void setRepeatTick(final int tick) {
        requireChannel().setRepeatTick(tick);
        setChanged();
    }

    public void setLockedBy(final Player player) {
        lockedBy = player.getUUID();
    }

    /**
     * Used for stopping the Looper's recording
     */
    public void lock() {
        locked = true;
        lockedBy = null;

        setRepeatTick(getTicks());
        setRecording(false);
        setWritable(false);

        setTicks(0);

        setChanged();
    }

    /**
     * This method resets the looper, assuming it is not recording.
     */
    public void reset() {
        locked = false;
        lockedBy = null;

        stopAndClearHeldSounds();

        setTicks(0);
        setChanged();
    }

    public boolean isLocked() {
        return lockedByAnyone() || locked;
    }
    public boolean isRecording() {
        return recording;
    }

    public boolean isAllowedToRecord(final Player player) {
        return !lockedByAnyone() || isLockedBy(player);
    }
    public boolean lockedByAnyone() {
        return lockedBy != null;
    }
    public boolean isLockedBy(final Player player) {
        return player.getUUID().equals(lockedBy);
    }

    public int getTicks() {
        return ticks;
    }
    /**
     * @return The tick at which the inserted record ends a cycle, or -1 if it was not set
     */
    public int getRepeatTick() {
        return requireChannel().repeatTick().orElse(-1);
    }


    /**
     * Updates the playing state of this looper.
     * Ignores {@code isPlaying} to be false on the condition this looper contains no footage.
     * @return The current block state with the set {@code playing} value
     */
    public BlockState setPlaying(final boolean playing, final BlockState state) {
        final boolean isPlaying = hasFootage() && playing;
        final BlockState newState = state.setValue(LooperBlock.PLAYING, isPlaying);

        // If it's the server;
        //noinspection DataFlowIssue
        if (!getLevel().isClientSide) {
            // Update the clients
            getLevel().players().forEach((player) ->
                EMIPacketHandler.sendToClient(new LooperPlayStatePacket(isPlaying, getBlockPos()), (ServerPlayer)player)
            );

            // Cycle held notes
            notifyHeldNotesPhase(isPlaying ? HeldSoundPhase.ATTACK : HeldSoundPhase.RELEASE);
        }

        return newState;
    }

    @SuppressWarnings("DataFlowIssue")
    private void notifyHeldNotesPhase(final HeldSoundPhase phase) {
        cachedHeldNotes.forEach((bi) ->
            HeldNoteSoundPacketUtil.sendPlayNotePackets(
                level,
                bi.obj1(), bi.obj2(),
                phase,
                looperInitiatorID
            )
        );
    }


    /**
     * Writes a new note to the writable record.
     */
    public void writeNote(NoteSound sound, NoteSoundMetadata soundMeta, int timestamp) {
        if (!isWritable())
            return;

        requireChannel().writeNote(sound, soundMeta, timestamp);
        setChanged();
    }
    /**
     * Writes a new held note to the writable record.
     */
    public void writeHeldNote(HeldNoteSound sound, HeldSoundPhase phase,
                              NoteSoundMetadata soundMeta, int timestamp) {
        if (!isWritable())
            return;

        requireChannel().writeHeldNote(sound, phase, soundMeta, timestamp);
        setChanged();
    }


    public void tick(final BlockState state) {
        final boolean isPlaying = state.getValue(LooperBlock.PLAYING);

        if (!isPlaying && !isRecording())
            return;

        if (isRecording()) {
            incrementTick();
        }

        if (!isPlaying)
            return;

        getChannel().ifPresent((channel) -> {
            final ResourceLocation instrumentId = channel.instrumentId();
            channel.notesAt(getTicks()).forEach((note) -> playNote(note, instrumentId));

            incrementTick();
        });
    }
    private void playNote(final CompoundTag note, final ResourceLocation instrumentId) {
        try {
            // Acquire note type
            final WritableNoteType noteType;
            final String rawNoteType = note.getString(NOTE_TYPE);

            // Support for older versions
            if (rawNoteType.isEmpty()) {
                noteType = WritableNoteType.REGULAR;
            } else {
                noteType = WritableNoteType.valueOf(rawNoteType);
            }

            switch (noteType) {
                case REGULAR:
                    playNoteSound(note, instrumentId);
                    break;
                case HELD:
                    playHeldSound(note, instrumentId);
                    break;
            }
        } catch (Exception e) {
            LOGGER.error("Attempted to play a looper note at {}, but met with an exception", getBlockPos(), e);
        }
    }

    protected void playNoteSound(final CompoundTag noteTag, final ResourceLocation instrumentId) {
        final NoteSoundMetadata meta = metaFromNoteTag(noteTag, instrumentId);

        final ResourceLocation soundLocation = ResourceLocation.parse(noteTag.getString(SOUND_TYPE_TAG));
        final int soundIndex = noteTag.getInt(SOUND_INDEX_TAG);

        //noinspection DataFlowIssue
        NoteSoundPacketUtil.sendPlayNotePackets(
            level,
            NoteSoundRegistrar.getSounds(soundLocation)[soundIndex],
            meta
        );

        triggerEmitNoteParticle(meta.pitch());
    }
    protected void playHeldSound(final CompoundTag noteTag, final ResourceLocation instrumentId) {
        final NoteSoundMetadata meta = metaFromNoteTag(noteTag, instrumentId);

        final ResourceLocation soundLocation = ResourceLocation.parse(noteTag.getString(SOUND_TYPE_TAG));
        final int soundIndex = noteTag.getInt(SOUND_INDEX_TAG);
        final HeldNoteSound sound = HeldNoteSoundRegistrar.getSounds(soundLocation)[soundIndex];

        final HeldSoundPhase phase = HeldSoundPhase.valueOf(noteTag.getString(HELD_PHASE));

        //noinspection DataFlowIssue
        HeldNoteSoundPacketUtil.sendPlayNotePackets(
            level, sound,
            meta, phase, looperInitiatorID
        );

        if (phase == HeldSoundPhase.ATTACK) {
            cachedHeldNotes.add(new BiValue<>(sound, meta));
            // Also emit particle here
            triggerEmitNoteParticle(meta.pitch());
        } else if (phase == HeldSoundPhase.RELEASE) {
            cachedHeldNotes.remove(new BiValue<>(sound, meta));
        }
    }

    protected NoteSoundMetadata metaFromNoteTag(final CompoundTag noteTag, final ResourceLocation instrumentId) {
        return new NoteSoundMetadata(
            getBlockPos(),
            noteTag.getInt(PITCH_TAG),
            LooperChannel.fromStoredVolume(noteTag.getFloat(VOLUME_TAG)),
            instrumentId, Optional.empty()
        );
    }

    @SuppressWarnings("DataFlowIssue")
    public void triggerEmitNoteParticle(final int pitch) {
        getLevel().blockEvent(getBlockPos(), ModBlocks.LOOPER.get(), 42, pitch);
    }


    @SuppressWarnings("DataFlowIssue")
    public void popRecord() {
        if (recordIn.is(ModItems.RECORD_WRITABLE.get())) {
            // Record ejected while the player is writing to the record; remove notes
            if (isWritable()) {
                requireChannel().clearNotes();
            }
            // Empty record; empty data.
            if (!hasFootage()) {
                recordIn.remove(ModDataComponents.CHANNEL.get());
            }
        }

        stopAndClearHeldSounds();

        // Finally, pop it
        Vec3 popVec = Vec3.atLowerCornerWithOffset(getBlockPos(), 0.5D, 1.01D, 0.5D)
            .offsetRandom(getLevel().random, 0.7F);

        ItemEntity itementity = new ItemEntity(getLevel(), popVec.x(), popVec.y(), popVec.z(), recordIn);
        itementity.setDefaultPickUpDelay();
        getLevel().addFreshEntity(itementity);

        removeItem(0, 1);
    }


    @Override
    public void setRemoved() {
        super.setRemoved();
        stopAndClearHeldSounds();
    }



    /**
     * A capped looper is a looper that cannot have any more notes in it, as defined in {@link ModGameRules#RULE_LOOPER_MAX_NOTES}.
     * Any negative will make the looper uncappable.
     * @return Whether this looper is capped
     */
    public boolean isCapped(final Level level) {
        final int cap = level.getGameRules().getInt(ModGameRules.RULE_LOOPER_MAX_NOTES);
        return (cap >= 0) && (requireChannel().noteCount() >= cap);
    }


    // If the player leaves the world, we shouldn't record anymore
    @SuppressWarnings("resource")
    public static void onPlayerLeave(final ServerPlayer player) {
        if (!LooperRecordEntityData.isRecording(player))
            return;

        final BlockPos looperPos = LooperRecordEntityData.getLooperPos(player);
        if (looperPos == null)
            return;

        player.level()
            .getBlockEntity(looperPos, ModBlockEntities.LOOPER.get())
            .filter((lbe) -> lbe.isLockedBy(player))
            .ifPresent((lbe) -> {
                lbe.reset();
                lbe.setRecording(false);
            });

        LooperUtil.setNotRecording(player);
    }

    @SuppressWarnings("unused")
    public static void onPlayerClone(final ServerPlayer oldPlayer, final ServerPlayer newPlayer, final boolean wonGame) {
        // Respawning replaces the player without their recording state. End their recording for real:
        onPlayerLeave(oldPlayer);
    }

}
