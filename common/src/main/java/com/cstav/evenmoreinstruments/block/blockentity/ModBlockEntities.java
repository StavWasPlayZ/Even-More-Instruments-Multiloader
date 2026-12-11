package com.cstav.evenmoreinstruments.block.blockentity;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.block.ModBlocks;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.Set;
import java.util.function.Supplier;

public class ModBlockEntities {

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(EMIMain.MODID, Registries.BLOCK_ENTITY_TYPE);

    /**
     * EMI's instrument blocks, which hold a {@link ModInstrumentBlockEntity}.
     * Read only once the blocks are registered.
     */
    public static Set<Block> instrumentBlocks() {
        return Set.of(
            ModBlocks.KEYBOARD.get(),
            ModBlocks.KEYBOARD_STAND.get(),
            ModBlocks.KOTO.get()
        );
    }

    public static void load() {
        BLOCK_ENTITIES.register();
    }


    public static final RegistrySupplier<BlockEntityType<LooperBlockEntity>> LOOPER = register("looper", () ->
        new BlockEntityType<>(
            LooperBlockEntity::new,
            Set.of(ModBlocks.LOOPER.get())
        )
    );

    public static final RegistrySupplier<BlockEntityType<ModInstrumentBlockEntity>> INSTRUMENT_BE = register("instrument_be", () ->
        new BlockEntityType<>(
            ModInstrumentBlockEntity::new,
            instrumentBlocks()
        )
    );

    private static <T extends BlockEntity> RegistrySupplier<BlockEntityType<T>> register(final String name,
                                                                                         final Supplier<BlockEntityType<T>> type) {
        return BLOCK_ENTITIES.register(name, type);
    }

}
