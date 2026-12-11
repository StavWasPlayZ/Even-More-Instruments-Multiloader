package com.cstav.evenmoreinstruments.mixins.required;

import com.cstav.evenmoreinstruments.mixins.util.IEntityModData;
import com.cstav.evenmoreinstruments.mixins.util.MixinConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityNBTInjector implements IEntityModData {
    
    @Unique
    private CompoundTag persistentData;

    @Unique
    @Override
    public CompoundTag evenmoreinstruments$getPersistentData() {
        if (persistentData == null) {
            persistentData = new CompoundTag();
        }
        
        return persistentData;
    }


    @Inject(at = @At("HEAD"), method = "load")
    private void loadData(final ValueInput input, final CallbackInfo info) {
        input.read(MixinConstants.ROOT_CAP, CompoundTag.CODEC).ifPresent((tag) -> persistentData = tag.copy());
    }

    @Inject(at = @At("HEAD"), method = "saveWithoutId")
    private void writeData(final ValueOutput output, final CallbackInfo info) {
        if (persistentData != null) {
            output.store(MixinConstants.ROOT_CAP, CompoundTag.CODEC, persistentData.copy());
        }
    }

}
