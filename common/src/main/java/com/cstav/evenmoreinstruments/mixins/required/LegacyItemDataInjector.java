package com.cstav.evenmoreinstruments.mixins.required;

import com.cstav.evenmoreinstruments.item.component.LegacyItemData;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Moves EMI's pre-1.20.5 item data into its components as a stack is decoded, see {@link LegacyItemData#migrateOnLoad}.
 * Shared by both loaders.
 */
@Mixin(ItemStack.class)
@SuppressWarnings("UnusedMixin")
public abstract class LegacyItemDataInjector {

    @Inject(method = "<init>(Lnet/minecraft/core/Holder;ILnet/minecraft/core/component/DataComponentPatch;)V", at = @At("TAIL"))
    private void migrateLegacyItemData(Holder<Item> item, int count, DataComponentPatch components, CallbackInfo ci) {
        LegacyItemData.migrateOnLoad((ItemStack) (Object) this);
    }

}
