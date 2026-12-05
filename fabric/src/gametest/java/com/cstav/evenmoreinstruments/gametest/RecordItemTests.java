package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.item.crafting.RecordCloningRecipe;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static com.cstav.evenmoreinstruments.gametest.EMIGameTestUtil.*;

/**
 * Record items: the advancements for inserting them, cloning burned records, and stack sizes.
 */
@SuppressWarnings("unused")
public class RecordItemTests implements FabricGameTest {

    //#region Helpers

    private static ItemStack burnedWritable() {
        final ItemStack record = new ItemStack(ModItems.RECORD_WRITABLE.get());
        record.set(ModDataComponents.BURNED_MEDIA.get(), EMIMain.loc("johnny"));
        return record;
    }

    /**
     * @return A 3x3 crafting grid holding {@code stacks} from its first slot. Has no menu, so it must not be changed.
     */
    private static CraftingInput grid(final ItemStack... stacks) {
        final List<ItemStack> items = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
        for (int i = 0; i < stacks.length; i++) {
            items.set(i, stacks[i]);
        }
        return CraftingInput.of(3, 3, items);
    }

    private static Optional<CraftingRecipe> recipeFor(final GameTestHelper helper, final CraftingInput grid) {
        return helper.getLevel().getRecipeManager()
            .getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel())
            .map(RecipeHolder::value);
    }

    private static boolean isDone(final ServerPlayer player, final String advancement) {
        final AdvancementHolder adv = player.server.getAdvancements()
            .get(EMIMain.loc("genshin_instruments/" + advancement));
        check(adv != null, "advancement " + advancement + " not loaded");
        return player.getAdvancements().getOrStartProgress(adv).isDone();
    }

    //#endregion


    @GameTest(template = EMPTY_STRUCTURE)
    public void insertingRecordsTriggersAdvancements(final GameTestHelper helper) {
        final ServerPlayer player = player(helper, 1, 1);
        final BlockPos looper = new BlockPos(3, 1, 3);
        placeLooper(helper, looper);

        check(!isDone(player, "record_writable"), "record_writable done before inserting a record");
        useBlockWith(helper, looper, player, new ItemStack(ModItems.RECORD_WRITABLE.get()));
        check(isDone(player, "record_writable"), "inserting a writable record did not grant record_writable");

        check(!isDone(player, "record_rickroll"), "record_rickroll done before inserting it");
        useBlockWith(helper, looper, player, new ItemStack(ModItems.RECORD_RICKROLL.get()));
        check(isDone(player, "record_rickroll"), "inserting the rickroll record did not grant record_rickroll");

        logout(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void cloningRecipeMatchesOneOfEach(final GameTestHelper helper) {
        final ItemStack burned = burnedWritable();

        for (final CraftingInput grid : new CraftingInput[] {
            grid(new ItemStack(ModItems.RECORD_WRITABLE.get()), burned),
            grid(burned, ItemStack.EMPTY, new ItemStack(ModItems.RECORD_WRITABLE.get()))
        }) {
            final Optional<CraftingRecipe> recipe = recipeFor(helper, grid);
            check(recipe.isPresent() && (recipe.get() instanceof RecordCloningRecipe), "cloning recipe not matched");

            final ItemStack result = recipe.get().assemble(grid, helper.getLevel().registryAccess());
            check(ItemStack.isSameItemSameComponents(result, burned) && result.getCount() == 1, "clone is not the burned record");

            final NonNullList<ItemStack> remaining = recipe.get().getRemainingItems(grid);
            final int burnedSlot = grid.getItem(0) == burned ? 0 : 1;
            check(ItemStack.isSameItemSameComponents(remaining.get(burnedSlot), burned), "the burned record is not given back");
            check(remaining.stream().filter((stack) -> !stack.isEmpty()).count() == 1, "something besides the burned record remains");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void cloningRecipeNeedsOneOfEach(final GameTestHelper helper) {
        check(recipeFor(helper, grid(burnedWritable())).isEmpty(), "matched a lone burned record");
        check(recipeFor(helper, grid(new ItemStack(ModItems.RECORD_WRITABLE.get()))).isEmpty(), "matched a lone writable record");
        check(recipeFor(helper, grid(burnedWritable(), burnedWritable())).isEmpty(), "matched two burned records");
        check(recipeFor(helper, grid(
            new ItemStack(ModItems.RECORD_WRITABLE.get()), new ItemStack(ModItems.RECORD_WRITABLE.get())
        )).isEmpty(), "matched two writable records");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void cloningRecipeRejectsExtraItems(final GameTestHelper helper) {
        check(recipeFor(helper, grid(
            new ItemStack(ModItems.RECORD_WRITABLE.get()), burnedWritable(), new ItemStack(Items.DIRT)
        )).isEmpty(), "matched with an extra item");
        check(recipeFor(helper, grid(
            new ItemStack(ModItems.RECORD_WRITABLE.get()), burnedWritable(), new ItemStack(ModItems.RECORD_WRITABLE.get())
        )).isEmpty(), "matched with an extra writable record");
        check(recipeFor(helper, grid(
            new ItemStack(ModItems.RECORD_WRITABLE.get()), burnedWritable(), burnedWritable()
        )).isEmpty(), "matched with an extra burned record");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void writableRecordStackSize(final GameTestHelper helper) {
        check(new ItemStack(ModItems.RECORD_WRITABLE.get()).getMaxStackSize() == 16, "empty writable records don't stack to 16");
        check(burnedWritable().getMaxStackSize() == 1, "burned records stack");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void inspectingWritableRecordsAddsNoComponents(final GameTestHelper helper) {
        final ItemStack record = new ItemStack(ModItems.RECORD_WRITABLE.get());
        record.hasFoil();
        record.getHoverName();
        record.getMaxStackSize();

        check(record.getComponentsPatch().isEmpty(), "inspecting a writable record gave it the components " + record.getComponentsPatch());
        check(ItemStack.isSameItemSameComponents(record, new ItemStack(ModItems.RECORD_WRITABLE.get())),
            "an inspected writable record no longer stacks with a new one");
        helper.succeed();
    }

}
