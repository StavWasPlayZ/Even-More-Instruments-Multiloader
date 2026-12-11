package com.cstav.evenmoreinstruments.mixins.required;

import com.cstav.evenmoreinstruments.item.partial.IDynamicStackSize;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Since 26.1, {@link ItemStack} takes its max stack size from {@link ItemInstance}'s default method
 */
@Mixin(ItemInstance.class)
public interface ItemInjector {

    @Inject(method = "getMaxStackSize", at = @At("TAIL"), cancellable = true)
    private void getMaxStackSizeInjector(CallbackInfoReturnable<Integer> cir) {
        //noinspection ConstantValue
        if (((Object)this instanceof ItemStack self) && (self.getItem() instanceof IDynamicStackSize dynItem)) {
            cir.setReturnValue(dynItem.getMaxStackSize(self));
        }
    }

}
