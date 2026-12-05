package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.block.ModBlocks;
import com.cstav.evenmoreinstruments.item.ModItems;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

import static com.cstav.evenmoreinstruments.gametest.EMIGameTestUtil.*;

/**
 * A looper's record dropping when the looper is removed.
 */
@SuppressWarnings("unused")
public class LooperRecordDropTests implements FabricGameTest {
    private static final BlockPos LOOPER = new BlockPos(3, 1, 3);
    private static final double DROP_RANGE = 2;


    private static Item looperWithRecord(final GameTestHelper helper) {
        final Item record = ModItems.RECORD_JOHNNY.get();
        placeLooper(helper, LOOPER).setItem(0, new ItemStack(record));
        return record;
    }


    @GameTest(template = EMPTY_STRUCTURE)
    public void removalDropsTheRecord(final GameTestHelper helper) {
        final Item record = looperWithRecord(helper);

        helper.setBlock(LOOPER, Blocks.AIR);

        helper.assertBlockNotPresent(ModBlocks.LOOPER.get(), LOOPER);
        helper.assertItemEntityCountIs(record, LOOPER, DROP_RANGE, 1);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void breakingDropsTheRecordOnce(final GameTestHelper helper) {
        final Item record = looperWithRecord(helper);
        final ServerPlayer player = player(helper, 1, 1);

        check(player.gameMode.destroyBlock(helper.absolutePos(LOOPER)), "breaking the looper failed");

        helper.assertItemEntityCountIs(record, LOOPER, DROP_RANGE, 1);
        logout(player);
        helper.succeed();
    }

}
