package com.cstav.evenmoreinstruments.util;

import com.cstav.evenmoreinstruments.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * Whether, and to which looper, a player is recording. Session state in the player's
 * {@code evenmoreinstruments:recording_looper} attachment: never saved, and dropped when the player respawns.
 */
public final class LooperRecordEntityData {
    private LooperRecordEntityData() {}

    public static void setRecording(final Entity entity, final BlockPos looperPos) {
        Services.modData().setRecordingLooper(entity, looperPos.immutable());
    }
    public static void setNotRecording(final Entity entity) {
        Services.modData().setRecordingLooper(entity, null);
    }

    public static boolean isRecording(final Entity entity) {
        return Services.modData().getRecordingLooper(entity).isPresent();
    }
    /**
     * @return The looper the entity records to, or null if it isn't recording
     */
    public static @Nullable BlockPos getLooperPos(final Entity entity) {
        return Services.modData().getRecordingLooper(entity).orElse(null);
    }
}
