package com.cstav.evenmoreinstruments.block;

import com.cstav.evenmoreinstruments.EMIMain;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;

import java.util.function.Function;
import java.util.function.Supplier;

public class ModBlocks {

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(EMIMain.MODID, Registries.BLOCK);

    public static void load() {
        BLOCKS.register();
    }

    public static final RegistrySupplier<Block>
        KEYBOARD = register("keyboard", KeyboardBlock::new,
            () -> Properties.of().noOcclusion().strength(.3f)
        ),
        KEYBOARD_STAND = register("keyboard_stand", KeyboardStandBlock::new,
            () -> Properties.of().noOcclusion().strength(.3f)
        ),
        KOTO = register("koto", KotoBlock::new,
            () -> Properties.of().noOcclusion().strength(.3f).sound(BlockSoundSets.WOOD)
        ),

        LOOPER = register("looper", LooperBlock::new, () -> Properties.ofFullCopy(Blocks.NOTE_BLOCK))
    ;


    /**
     * @param block Creates the block from its properties, which already carry its id
     */
    private static RegistrySupplier<Block> register(final String name, final Function<Properties, Block> block,
                                                    final Supplier<Properties> properties) {
        final ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, EMIMain.loc(name));
        return BLOCKS.register(name, () -> block.apply(properties.get().setId(key)));
    }

}
