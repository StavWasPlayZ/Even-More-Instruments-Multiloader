package com.cstav.evenmoreinstruments.mixins.required;

import com.cstav.evenmoreinstruments.gamerule.ModGameRules;
import com.mojang.serialization.Dynamic;
import net.minecraft.world.level.LevelSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Carries EMI's game rules over from worlds saved before 1.21.11, see {@link ModGameRules#migrateLegacyRules}.
 * Shared by both loaders.
 */
@Mixin(LevelSettings.class)
@SuppressWarnings("UnusedMixin")
public abstract class LegacyGameRuleInjector {

    @ModifyVariable(method = "parse", at = @At("HEAD"), argsOnly = true)
    private static Dynamic<?> migrateLegacyGameRules(final Dynamic<?> levelData) {
        return ModGameRules.migrateLegacyRules(levelData);
    }

}
