package com.cstav.evenmoreinstruments.mixins.required;

import com.cstav.evenmoreinstruments.util.migration.LegacyBlockEntityData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Moves the looper link EMI saved on other mods' block instruments before 6.2 into its attachment.
 * Runs on both loaders, after they read the block entity's attachments, as that replaces them: Fabric reads them at
 * the same point with the default priority, NeoForge in {@link BlockEntity}'s {@code loadAdditional}.
 */
@Mixin(value = BlockEntity.class, priority = 1100)
public abstract class LegacyLooperLinkInjector {

    @Inject(method = "loadWithComponents", at = @At("RETURN"))
    private void migrateLegacyLooperLink(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        LegacyBlockEntityData.migrateLooperLink((BlockEntity) (Object) this, tag);
    }

}
