package com.cstav.evenmoreinstruments;

import com.cstav.evenmoreinstruments.block.ModBlocks;
import com.cstav.evenmoreinstruments.block.blockentity.LooperBlockEntity;
import com.cstav.evenmoreinstruments.block.blockentity.LooperNoteListener;
import com.cstav.evenmoreinstruments.block.blockentity.ModBlockEntities;
import com.cstav.evenmoreinstruments.criteria.ModCriteria;
import com.cstav.evenmoreinstruments.gamerule.ModGameRules;
import com.cstav.evenmoreinstruments.item.AccessoryInstrumentItem;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.item.component.ModDataComponents;
import com.cstav.evenmoreinstruments.item.crafting.ModRecipeSerializers;
import com.cstav.evenmoreinstruments.item.emirecord.RecordRepository;
import com.cstav.evenmoreinstruments.item.loot.ModLootTables;
import com.cstav.evenmoreinstruments.networking.EMIPacketHandler;
import com.cstav.evenmoreinstruments.platform.Services;
import com.cstav.evenmoreinstruments.server.ServerEvents;
import com.cstav.evenmoreinstruments.server.command.ModCommands;
import com.cstav.evenmoreinstruments.sound.ModSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The main class of the "Even More Instruments!" mod
 */
public class EMIMain {
    public static final String MODID = "evenmoreinstruments";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public static ResourceLocation loc(final String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    public static CompoundTag modTag(final BlockEntity be) {
        return Services.modData().getModTag(be);
    }


    /**
     * Initializes the mod on both sides. Called from each loader's entrypoint.
     */
    public static void init() {
        EMIPacketHandler.register();
        ServerEvents.register();

        ModSounds.load();

        ModGameRules.load();
        ModCriteria.load();
        ModDataComponents.load();

        ModBlocks.load();
        ModBlockEntities.load();
        ModRecipeSerializers.load();

        LooperNoteListener.register();
        LooperBlockEntity.register();
        AccessoryInstrumentItem.register();

        EMIModCreativeModeTabs.load();
        ModItems.load();
        ModLootTables.register();
        RecordRepository.register();

        ModCommands.register();
    }
}
