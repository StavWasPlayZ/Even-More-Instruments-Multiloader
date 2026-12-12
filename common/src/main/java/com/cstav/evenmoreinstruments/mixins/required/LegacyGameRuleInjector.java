package com.cstav.evenmoreinstruments.mixins.required;

import com.cstav.evenmoreinstruments.gamerule.ModGameRules;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.storage.SavedDataStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.file.Path;

/**
 * Carries EMI's game rules over from worlds saved before 1.21.11, see {@link ModGameRules#migrateLegacyRules}.
 * Shared by both loaders.
 */
@Mixin(SavedDataStorage.class)
@SuppressWarnings("UnusedMixin")
public abstract class LegacyGameRuleInjector {

    @Inject(method = "readTagFromDisk", at = @At("RETURN"))
    private void migrateLegacyGameRules(Path dataFile, DataFixTypes type, int newVersion, CallbackInfoReturnable<CompoundTag> cir) {
        ModGameRules.migrateLegacyRules(type, cir.getReturnValue());
    }

}
