package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.block.LooperBlock;
import com.cstav.evenmoreinstruments.block.ModBlocks;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.item.ModItems;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import static com.cstav.evenmoreinstruments.gametest.EMIGameTestUtil.*;

/**
 * The looper's redstone behaviour: toggling by signal, its comparator output and wire connections.
 */
@SuppressWarnings("unused")
public class LooperRedstoneTests implements FabricGameTest {
    private static final BlockPos LOOPER = new BlockPos(3, 1, 3);


    private static boolean isPlaying(final GameTestHelper helper) {
        return helper.getBlockState(LOOPER).getValue(LooperBlock.PLAYING);
    }

    private static void fillFloor(final GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
    }


    @GameTest(template = EMPTY_STRUCTURE)
    public void pulseTogglesPlaying(final GameTestHelper helper) {
        placeLooper(helper, LOOPER).setItem(0, new ItemStack(ModItems.RECORD_JOHNNY.get()));
        check(isPlaying(helper), "a burned record did not start the looper");

        final BlockPos power = LOOPER.east();

        helper.setBlock(power, Blocks.REDSTONE_BLOCK);
        check(!isPlaying(helper), "the rising edge did not stop the looper");
        check(helper.getBlockState(LOOPER).getValue(LooperBlock.REDSTONE_TRIGGERED), "not marked as redstone triggered");

        // Another block update while the signal is held must not toggle again
        helper.setBlock(LOOPER.west(), Blocks.STONE);
        check(!isPlaying(helper), "a held signal toggled the looper again");

        helper.setBlock(power, Blocks.AIR);
        check(!isPlaying(helper), "the falling edge toggled the looper");
        check(!helper.getBlockState(LOOPER).getValue(LooperBlock.REDSTONE_TRIGGERED), "trigger not reset on the falling edge");

        helper.setBlock(power, Blocks.REDSTONE_BLOCK);
        check(isPlaying(helper), "the second pulse did not start the looper");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void pulseDoesNotPlayAnEmptiedLooper(final GameTestHelper helper) {
        final LooperBlockEntity lbe = placeLooper(helper, LOOPER);
        lbe.setItem(0, new ItemStack(ModItems.RECORD_JOHNNY.get()));
        lbe.popRecord();
        check(!isPlaying(helper), "an ejected record left the looper playing");

        helper.setBlock(LOOPER.east(), Blocks.REDSTONE_BLOCK);
        check(!isPlaying(helper), "a pulse played a looper without a record");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void comparatorReadsPlaying(final GameTestHelper helper) {
        fillFloor(helper);

        // Diodes read their input from the side they face
        final BlockPos comparator = LOOPER.east();
        helper.setBlock(comparator, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.WEST));

        placeLooper(helper, LOOPER);
        final BlockState idle = helper.getBlockState(LOOPER);
        check(idle.getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(LOOPER)) == 0, "idle looper outputs a signal");

        looperAt(helper, LOOPER).setItem(0, new ItemStack(ModItems.RECORD_JOHNNY.get()));
        final BlockState playing = helper.getBlockState(LOOPER);
        check(playing.getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(LOOPER)) == 15,
            "playing looper does not output 15");

        helper.succeedWhen(() -> {
            //noinspection DataFlowIssue
            final int output = ((ComparatorBlockEntity) helper.getBlockEntity(comparator)).getOutputSignal();
            check(output == 15, "comparator reads " + output + " from a playing looper");
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wireConnectsOnPlaySideOnly(final GameTestHelper helper) {
        fillFloor(helper);

        // The wire sits north of each looper, so only the north-facing one has it on its play side.
        // A second wire east of it gives it a connection of its own, so it doesn't extend towards
        // the looper as a plain line would.
        final BlockPos[] loopers = {
            new BlockPos(0, 1, 2), new BlockPos(3, 1, 2), new BlockPos(0, 1, 6), new BlockPos(3, 1, 6)
        };
        final Direction[] facings = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

        for (int i = 0; i < loopers.length; i++) {
            final BlockPos wire = loopers[i].north();
            helper.setBlock(loopers[i], ModBlocks.LOOPER.get().defaultBlockState().setValue(LooperBlock.FACING, facings[i]));
            helper.setBlock(wire, Blocks.REDSTONE_WIRE);
            helper.setBlock(wire.east(), Blocks.REDSTONE_WIRE);
        }

        for (int i = 0; i < loopers.length; i++) {
            final boolean connected = helper.getBlockState(loopers[i].north())
                .getValue(RedStoneWireBlock.SOUTH)
                .isConnected();
            check(connected == (facings[i] == Direction.NORTH),
                "wire " + (connected ? "connects to" : "does not connect to") + " a looper facing " + facings[i]);
        }
        helper.succeed();
    }

}
