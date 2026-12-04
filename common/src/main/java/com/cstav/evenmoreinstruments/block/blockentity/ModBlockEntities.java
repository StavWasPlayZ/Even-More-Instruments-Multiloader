package com.cstav.evenmoreinstruments.block.blockentity;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.ModBlocks;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.function.Supplier;

@SuppressWarnings("DataFlowIssue") // build(null): vanilla registers block entity types without a data fixer
public class ModBlockEntities {

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(EMIMain.MODID, Registries.BLOCK_ENTITY_TYPE);

    public static void load() {
        BLOCK_ENTITIES.register();
    }


    public static final RegistrySupplier<BlockEntityType<LooperBlockEntity>> LOOPER = register("looper", () ->
        BlockEntityType.Builder.of(
            LooperBlockEntity::new,
            ModBlocks.LOOPER.get()
        ).build(null)
    );

    public static final RegistrySupplier<BlockEntityType<ModInstrumentBlockEntity>> INSTRUMENT_BE = register("instrument_be", () ->
        BlockEntityType.Builder.of(
            ModInstrumentBlockEntity::new,
            ModBlocks.KEYBOARD.get(),
            ModBlocks.KEYBOARD_STAND.get(),
            ModBlocks.KOTO.get()
        ).build(null)
    );

    private static <T extends BlockEntity> RegistrySupplier<BlockEntityType<T>> register(final String name,
                                                                                         final Supplier<BlockEntityType<T>> type) {
        return BLOCK_ENTITIES.register(name, type);
    }

}
