package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.block.KeyboardStandBlock;
import com.cstav.evenmoreinstruments.block.ModBlocks;
import com.cstav.evenmoreinstruments.block.partial.DoubleInstrumentBlock;
import com.cstav.evenmoreinstruments.block.partial.DoubleInstrumentBlock.BlockPart;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.genshinstrument.util.InstrumentEntityData;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;


import static com.cstav.evenmoreinstruments.gametest.EMIGameTestUtil.*;

/**
 * Placing and breaking EMI's block instruments, and the instruments' open conditions.
 */
@SuppressWarnings("unused")
public class InstrumentTests implements FabricGameTest {
    private static final BlockPos FLOOR = new BlockPos(3, 0, 3);
    private static final BlockPos KOTO = FLOOR.above();


    //#region Helpers

    /**
     * Places the koto on top of {@link #FLOOR} by a player facing south
     * @return The placement's result
     */
    private static InteractionResult placeKoto(final GameTestHelper helper, final ServerPlayer player) {
        final ItemStack koto = new ItemStack(ModItems.KOTO.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, koto);
        player.setYRot(0);
        return koto.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(helper, FLOOR, Direction.UP)));
    }

    /**
     * Places a koto by hand: left half at {@link #KOTO}, facing north, so the right half is to its west
     */
    private static void setKoto(final GameTestHelper helper) {
        final BlockState left = ModBlocks.KOTO.get().defaultBlockState()
            .setValue(DoubleInstrumentBlock.FACING, Direction.NORTH)
            .setValue(DoubleInstrumentBlock.PART, BlockPart.LEFT);
        helper.setBlock(KOTO, left);
        helper.setBlock(KOTO.west(), left.setValue(DoubleInstrumentBlock.PART, BlockPart.RIGHT));
    }

    /**
     * @return How many of {@code item} lie on the ground around {@link #KOTO}
     */
    private static int droppedCount(final GameTestHelper helper, final Item item) {
        int count = 0;
        for (final ItemEntity entity : helper.getEntities(EntityType.ITEM, KOTO, 3)) {
            if (entity.getItem().is(item)) {
                count += entity.getItem().getCount();
            }
        }
        return count;
    }

    private static void breakKotoHalf(final GameTestHelper helper, final BlockPos half) {
        setKoto(helper);
        helper.getLevel().destroyBlock(helper.absolutePos(half), true);

        helper.assertBlockNotPresent(ModBlocks.KOTO.get(), KOTO);
        helper.assertBlockNotPresent(ModBlocks.KOTO.get(), KOTO.west());

        final int dropped = droppedCount(helper, ModItems.KOTO.get());
        check(dropped == 1, "breaking one half dropped " + dropped + " kotos");

        helper.getEntities(EntityType.ITEM, KOTO, 3).forEach(ItemEntity::discard);
        helper.succeed();
    }

    //#endregion


    @GameTest(template = EMPTY_STRUCTURE)
    public void doubleBlockPlacesBothHalves(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 3.5, 1.5);
        helper.setBlock(FLOOR, Blocks.STONE);

        check(placeKoto(helper, player).consumesAction(), "placing the koto failed");

        // Facing south, the player places a north-facing koto, its right half to the clockwise side of south
        final BlockState left = helper.getBlockState(KOTO), right = helper.getBlockState(KOTO.west());
        check(left.is(ModBlocks.KOTO.get()) && right.is(ModBlocks.KOTO.get()), "koto not placed on both blocks");
        check(left.getValue(DoubleInstrumentBlock.FACING) == Direction.NORTH
            && right.getValue(DoubleInstrumentBlock.FACING) == Direction.NORTH, "wrong koto facing");
        check(left.getValue(DoubleInstrumentBlock.PART) == BlockPart.LEFT
            && right.getValue(DoubleInstrumentBlock.PART) == BlockPart.RIGHT, "wrong koto parts");

        logout(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void doubleBlockNeedsFloor(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 3.5, 1.5);
        // Something to click on, without anything under either half
        helper.setBlock(FLOOR, Blocks.GLASS);

        check(!placeKoto(helper, player).consumesAction(), "koto placed without a floor");
        helper.assertBlockNotPresent(ModBlocks.KOTO.get(), KOTO);

        logout(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void doubleBlockNeedsFreeSide(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 3.5, 1.5);
        helper.setBlock(FLOOR, Blocks.STONE);
        helper.setBlock(KOTO.west(), Blocks.STONE);

        check(!placeKoto(helper, player).consumesAction(), "koto placed into an occupied side");
        helper.assertBlockNotPresent(ModBlocks.KOTO.get(), KOTO);

        logout(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void breakingLeftHalfRemovesBoth(final GameTestHelper helper) {
        breakKotoHalf(helper, KOTO);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void breakingRightHalfRemovesBoth(final GameTestHelper helper) {
        breakKotoHalf(helper, KOTO.west());
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void keyboardStand(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 3.5, 1.5);
        final BlockPos stand = new BlockPos(3, 1, 3);
        helper.setBlock(stand, ModBlocks.KEYBOARD_STAND.get());

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        check(useBlock(helper, stand, player) == InteractionResult.FAIL, "an empty stand did not refuse use");
        check(!InstrumentEntityData.isOpen(player), "an empty stand opened");

        final ItemStack keyboard = new ItemStack(ModItems.KEYBOARD.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, keyboard);
        check(keyboard.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(helper, stand, Direction.UP)))
            == InteractionResult.SUCCESS, "putting the keyboard on the stand failed");
        check(helper.getBlockState(stand).getValue(KeyboardStandBlock.HAS_KEYBOARD), "stand has no keyboard");
        check(keyboard.getCount() == 1, "a creative player's keyboard was taken from the hand");

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        check(useBlock(helper, stand, player) == InteractionResult.SUCCESS, "the stand with a keyboard did not open");
        check(InstrumentEntityData.isOpen(player) && !InstrumentEntityData.isItem(player), "the stand's keyboard is not open");

        logout(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void keyboardStandTakesSurvivalKeyboard(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 3.5, 1.5);
        player.setGameMode(GameType.SURVIVAL);
        final BlockPos stand = new BlockPos(3, 1, 3);
        helper.setBlock(stand, ModBlocks.KEYBOARD_STAND.get());

        final ItemStack keyboard = new ItemStack(ModItems.KEYBOARD.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, keyboard);
        keyboard.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(helper, stand, Direction.UP)));
        check(helper.getBlockState(stand).getValue(KeyboardStandBlock.HAS_KEYBOARD), "stand has no keyboard");
        check(keyboard.isEmpty(), "keyboard not taken from a survival player's hand");

        logout(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void keyboardStandDropsKeyboardOnlyWhenRemoved(final GameTestHelper helper) {
        final BlockState withKeyboard = ModBlocks.KEYBOARD_STAND.get().defaultBlockState()
            .setValue(KeyboardStandBlock.HAS_KEYBOARD, true);
        helper.setBlock(KOTO, withKeyboard);

        // As a debug stick or a wrench turns it
        helper.setBlock(KOTO, withKeyboard.setValue(KeyboardStandBlock.FACING, Direction.EAST));
        check(droppedCount(helper, ModItems.KEYBOARD.get()) == 0, "turning the stand dropped its keyboard");

        helper.getLevel().destroyBlock(helper.absolutePos(KOTO), true);
        final int dropped = droppedCount(helper, ModItems.KEYBOARD.get());
        check(dropped == 1, "breaking the stand dropped " + dropped + " keyboards");

        helper.getEntities(EntityType.ITEM, KOTO, 3).forEach(ItemEntity::discard);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void violinNeedsBow(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 1, 1);
        final Item violin = ModItems.VIOLIN.get();

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(violin));
        check(!violin.use(player.level(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(),
            "violin used without a bow");
        check(!InstrumentEntityData.isOpen(player), "violin opened without a bow");

        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.VIOLIN_BOW.get()));
        violin.use(player.level(), player, InteractionHand.MAIN_HAND);
        check(InstrumentEntityData.isOpen(player), "violin did not open with the bow in the off hand");

        logout(player);
        helper.succeed();
    }

}
