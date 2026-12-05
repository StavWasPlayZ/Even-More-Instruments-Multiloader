package com.cstav.evenmoreinstruments.item;

import com.cstav.evenmoreinstruments.block.KeyboardStandBlock;
import com.cstav.evenmoreinstruments.item.partial.instrument.CreditableBlockInstrumentItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

public class KeyboardBlockItem extends CreditableBlockInstrumentItem {

    public KeyboardBlockItem(Block pBlock, Properties pProperties, String credit) {
        super(pBlock, pProperties, credit);
    }
    
    @Override
    public @NotNull InteractionResult useOn(UseOnContext pContext) {
        final Level level = pContext.getLevel();
        
        final BlockPos pos = pContext.getClickedPos();
        final BlockState bs = level.getBlockState(pos);

        if (bs.getBlock() instanceof KeyboardStandBlock) {
            return addKeyboardToStand(pContext, bs, level, pos);
        }
        
        return super.useOn(pContext);
    }

    private static @NotNull InteractionResult addKeyboardToStand(UseOnContext pContext,
                                                                 BlockState bs,
                                                                 Level level,
                                                                 BlockPos pos) {
        if (bs.getValue(KeyboardStandBlock.HAS_KEYBOARD))
            return InteractionResult.FAIL;

        level.setBlock(pos, bs.setValue(KeyboardStandBlock.HAS_KEYBOARD, true), 3);

        final Player player = pContext.getPlayer();
        // Player null means non-player tried to do something.
        // Shouldn't be the case, so this is a guard against other mods.
        if (player == null || !player.getAbilities().instabuild) {
            pContext.getItemInHand().shrink(1);
        }

        return InteractionResult.SUCCESS;
    }
}
