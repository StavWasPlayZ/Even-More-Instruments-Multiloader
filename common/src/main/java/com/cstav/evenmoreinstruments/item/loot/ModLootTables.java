package com.cstav.evenmoreinstruments.item.loot;

import com.cstav.evenmoreinstruments.item.ModItems;
import dev.architectury.event.events.common.LootEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

import java.util.Map;
import java.util.function.Supplier;

public class ModLootTables {
    private static final float RECORD_DROP_PROBABILITY = .056f;

    private static final Map<ResourceKey<LootTable>, Supplier<Item>> TO_INJECT = Map.of(
        BuiltInLootTables.JUNGLE_TEMPLE, ModItems.RECORD_SUPER_IDOL,
        BuiltInLootTables.VILLAGE_SAVANNA_HOUSE, ModItems.RECORD_SAD_VIOLIN,
        BuiltInLootTables.BASTION_OTHER, ModItems.RECORD_OVEN_KID,
        BuiltInLootTables.ABANDONED_MINESHAFT, ModItems.RECORD_RICKROLL,
        BuiltInLootTables.BURIED_TREASURE, ModItems.RECORD_JOHNNY
    );

    private static LootPool.Builder createRecordPool(final Item item) {
        return LootPool.lootPool()
            .add(
                LootItem.lootTableItem(item)
                    .when(LootItemRandomChanceCondition.randomChance(RECORD_DROP_PROBABILITY))
            );
    }


    // Architectury 21 deprecates the listener's only abstract method for the one taking the registries,
    // which only Architectury 22 (26.3) makes abstract, so a lambda can only implement the deprecated one
    @SuppressWarnings("removal")
    public static void register() {
        LootEvent.MODIFY_LOOT_TABLE.register((id, context, builtin) -> {
            if (!builtin || !TO_INJECT.containsKey(id))
                return;

            context.addPool(createRecordPool(TO_INJECT.get(id).get()));
        });
    }

}
