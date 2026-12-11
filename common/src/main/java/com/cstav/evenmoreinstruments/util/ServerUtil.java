package com.cstav.evenmoreinstruments.util;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;

public class ServerUtil {

    // According to Forge
    @SuppressWarnings({"deprecation", "resource"})
    public static boolean isMaliciousPos(final Player player, final BlockPos looperPos) {
        return !player.level().hasChunkAt(looperPos);
    }

}
