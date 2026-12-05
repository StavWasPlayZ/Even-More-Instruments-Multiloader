package com.cstav.evenmoreinstruments.block;

import com.cstav.evenmoreinstruments.EMIMain;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;

import java.util.function.Supplier;

public class ModBlocks {

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(EMIMain.MODID, Registries.BLOCK);

    public static void load() {
        BLOCKS.register();
    }

    public static final RegistrySupplier<Block>
        KEYBOARD = register("keyboard", () -> new KeyboardBlock(
            Properties.of().noOcclusion().strength(.3f)
        )),
        KEYBOARD_STAND = register("keyboard_stand", () -> new KeyboardStandBlock(
            Properties.of().noOcclusion().strength(.3f)
        )),
        KOTO = register("koto", () -> new KotoBlock(
            Properties.of().noOcclusion().strength(.3f).sound(SoundType.WOOD)
        )),

        LOOPER = register("looper", () -> new LooperBlock(Properties.ofFullCopy(Blocks.NOTE_BLOCK)))
    ;


    private static RegistrySupplier<Block> register(final String name, final Supplier<Block> block) {
        return BLOCKS.register(name, block);
    }

}
