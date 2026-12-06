package com.cstav.evenmoreinstruments.item.crafting;

import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.item.emirecord.WritableRecordItem;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public class RecordCloningRecipe extends CustomRecipe {
    /** The recipe has no settings, so one instance serves every recipe of this type */
    public static final RecordCloningRecipe INSTANCE = new RecordCloningRecipe();
    public static final MapCodec<RecordCloningRecipe> MAP_CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, RecordCloningRecipe> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    /**
     * Used to check if a recipe matches current crafting inventory
     */
    @Override
    public boolean matches(@NotNull CraftingInput pInv, @NotNull Level pLevel) {
        return getIngredientsFromContainer(pInv).isPresent();
    }
    private static boolean isWritableRecord(final ItemStack stack) {
        return stack.is(ModItems.RECORD_WRITABLE.get()) && !((WritableRecordItem)stack.getItem()).isBurned(stack);
    }
    private static boolean isBurnedRecord(final ItemStack stack) {
        return stack.is(ModItems.RECORD_WRITABLE.get()) && ((WritableRecordItem)stack.getItem()).isBurned(stack);
    }

    @Override
    public @NotNull ItemStack assemble(@NotNull CraftingInput pContainer) {
        return getIngredientsFromContainer(pContainer)
            .map((ingredients) -> ingredients[1].copyWithCount(1))
            .orElse(ItemStack.EMPTY);
    }

    @Override
    public @NotNull NonNullList<ItemStack> getRemainingItems(@NotNull CraftingInput pInv) {
        final NonNullList<ItemStack> result = NonNullList.withSize(pInv.size(), ItemStack.EMPTY);

        for (int i = 0; i < result.size(); ++i) {
            ItemStack stack = pInv.getItem(i);

            if (isBurnedRecord(stack)) {
                result.set(i, stack.copyWithCount(1));
                return result;
            }
        }

        return result;
    }


    /**
     * @return An array containing:
     * <ol>
     *     <li>The writable record</li>
     *     <li>The burned record</li>
     * </ol>
     * Or none if the container holds anything other than exactly one of each.
     */
    private Optional<ItemStack[]> getIngredientsFromContainer(CraftingInput pInv) {
        ItemStack burnedRecord = ItemStack.EMPTY;
        ItemStack writableRecord = ItemStack.EMPTY;

        for (int i = 0; i < pInv.size(); ++i) {
            ItemStack stack = pInv.getItem(i);
            if (stack.isEmpty())
                continue;

            if (isBurnedRecord(stack)) {
                // Only one burned record may be present
                if (!burnedRecord.isEmpty())
                    return Optional.empty();

                burnedRecord = stack;
            } else {
                // Only other item must be a writable record
                // Only one record may be present
                if (!isWritableRecord(stack) || !writableRecord.isEmpty())
                    return Optional.empty();

                writableRecord = stack;
            }
        }

        if (burnedRecord.isEmpty() || writableRecord.isEmpty())
            return Optional.empty();

        return Optional.of(new ItemStack[] {writableRecord, burnedRecord});
    }


    @Override
    public @NotNull RecipeSerializer<RecordCloningRecipe> getSerializer() {
        return ModRecipeSerializers.RECORD_CLONING.get();
    }
}