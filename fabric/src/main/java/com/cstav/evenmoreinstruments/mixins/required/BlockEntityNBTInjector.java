package com.cstav.evenmoreinstruments.mixins.required;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.mixins.util.InjectedBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntity.class)
public class BlockEntityNBTInjector implements InjectedBlockEntity {

    @Unique
    private CompoundTag persistentData = new CompoundTag();

    @Unique
    @Override
    public CompoundTag evenmoreinstruments$getModTag() {
        return persistentData;
    }
    @Unique
    @Override
    public void evenmoreinstruments$setModTag(CompoundTag tag) {
        this.persistentData = tag;
    }


    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void saveAdditionalInjector(ValueOutput output, CallbackInfo ci) {
        if (!persistentData.isEmpty()) {
            output.store(EMIMain.MODID, CompoundTag.CODEC, persistentData.copy());
        }
    }
    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void loadInjector(ValueInput input, CallbackInfo ci) {
        persistentData = input.read(EMIMain.MODID, CompoundTag.CODEC).map(CompoundTag::copy).orElseGet(CompoundTag::new);
    }

}
