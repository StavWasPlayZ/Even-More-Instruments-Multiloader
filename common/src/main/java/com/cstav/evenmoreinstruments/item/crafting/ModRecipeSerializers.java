package com.cstav.evenmoreinstruments.item.crafting;

import com.cstav.evenmoreinstruments.EMIMain;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;

public class ModRecipeSerializers {

    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
        DeferredRegister.create(EMIMain.MODID, Registries.RECIPE_SERIALIZER);

    public static void load() {
        SERIALIZERS.register();
    }

    public static final RegistrySupplier<RecipeSerializer<RecordCloningRecipe>> RECORD_CLONING = SERIALIZERS.register(
        "crafting_special_recordcloning",
        () -> new SimpleCraftingRecipeSerializer<>(RecordCloningRecipe::new)
    );

}
