package com.cstav.evenmoreinstruments.util;

import com.cstav.evenmoreinstruments.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * Whether, and to which looper, a player is recording
 */
public class LooperRecordEntityData {
    public static final String
        RECORDING_TAG = "Recording",
        REC_POS_TAG = "LooperPos"
    ;

    public static CompoundTag getModTag(final Entity entity) {
        return Services.modData().getModTag(entity);
    }

    public static void setRecording(final Entity entity, final BlockPos looperPos) {
        getModTag(entity).putBoolean(RECORDING_TAG, true);
        getModTag(entity).put(REC_POS_TAG, NbtUtils.writeBlockPos(looperPos));
    }
    public static void setNotRecording(final Entity entity) {
        getModTag(entity).putBoolean(RECORDING_TAG, false);
        getModTag(entity).remove(REC_POS_TAG);
    }

    public static boolean isRecording(final Entity entity) {
        return getModTag(entity).getBoolean(RECORDING_TAG);
    }
    /**
     * Reads both the 1.20.5+ and the older position format, see {@link CommonUtil#readBlockPos}
     */
    public static @Nullable BlockPos getLooperPos(final Entity entity) {
        return CommonUtil.readBlockPos(getModTag(entity), REC_POS_TAG).orElse(null);
    }
}
