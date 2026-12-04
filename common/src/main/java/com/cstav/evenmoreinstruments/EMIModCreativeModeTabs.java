package com.cstav.evenmoreinstruments;

import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.platform.Services;
import com.cstav.genshinstrument.GICreativeModeTabs;
import dev.architectury.registry.CreativeTabRegistry;
import dev.architectury.registry.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;

public final class EMIModCreativeModeTabs {
    private EMIModCreativeModeTabs() {}

    private static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(EMIMain.MODID, Registries.CREATIVE_MODE_TAB);

    public static void load() {
        TABS.register();
    }

    @SuppressWarnings("UnstableApiUsage") // Architectury 9.x (1.20.1) has no stable builder-based create
    public static final ResourceKey<CreativeModeTab> MUSIC_PRODUCTION_TAB = register("music_production_tab", () ->
        CreativeTabRegistry.create((builder) -> Services.creativeTab().withTabsBefore(builder, GICreativeModeTabs.INSTRUMENTS_TAB)
            .title(Component.translatable("itemGroup.evenmoreinstruments.music_production_tab"))
            .icon(() -> new ItemStack(ModItems.LOOPER.get()))
        )
    );

    /**
     * Registers a tab, returning its key. The key is derived rather than read back from
     * the registry, since on Forge the tab does not exist until the registry event runs.
     */
    @SuppressWarnings("SameParameterValue")
    private static ResourceKey<CreativeModeTab> register(final String name, final Supplier<CreativeModeTab> tab) {
        TABS.register(name, tab);

        return ResourceKey.create(
            Registries.CREATIVE_MODE_TAB,
            new ResourceLocation(EMIMain.MODID, name)
        );
    }

}
