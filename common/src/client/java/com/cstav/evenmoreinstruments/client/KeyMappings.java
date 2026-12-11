package com.cstav.evenmoreinstruments.client;

import com.cstav.evenmoreinstruments.EMIMain;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import dev.architectury.registry.client.keymappings.KeyMappingRegistry;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

@Environment(EnvType.CLIENT)
public class KeyMappings {
    public static final String CATEGORY = EMIMain.MODID+".keymaps";

    public static final KeyMapping
        INSTRUMENT_TYPE_MODIFIER = new KeyMapping(
            CATEGORY+".instrument_type_modifier",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_RIGHT_ALT,
            CATEGORY
        ),
        RECORD = new KeyMapping(
            CATEGORY+".record",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_GRAVE_ACCENT,
            CATEGORY
        )
    ;

    /**
     * On NeoForge, the keys' conflict context is set by the NeoForge module afterwards
     */
    public static void load() {
        KeyMappingRegistry.register(INSTRUMENT_TYPE_MODIFIER);
        KeyMappingRegistry.register(RECORD);
    }

}
