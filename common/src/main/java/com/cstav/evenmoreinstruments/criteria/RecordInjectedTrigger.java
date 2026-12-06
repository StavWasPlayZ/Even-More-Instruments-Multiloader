package com.cstav.evenmoreinstruments.criteria;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.predicates.ItemPredicate;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public class RecordInjectedTrigger extends SimpleCriterionTrigger<RecordInjectedTrigger.TriggerInstance> {

    @Override
    public @NotNull Codec<TriggerInstance> codec() {
        return TriggerInstance.CODEC;
    }

    public void trigger(final ServerPlayer player, final ItemStack record) {
        trigger(player, (triggerInstance) ->
            triggerInstance.matches(record)
        );
    }


    /**
     * @param record The record that was injected; any record if empty
     */
    public record TriggerInstance(Optional<Holder<LootItemCondition>> player, Optional<ItemPredicate> record)
            implements SimpleCriterionTrigger.SimpleInstance {

        public static final Codec<TriggerInstance> CODEC = RecordCodecBuilder.create((instance) ->
            instance.group(
                LootItemCondition.CODEC.optionalFieldOf("player")
                    .forGetter(TriggerInstance::player),
                ItemPredicate.CODEC.optionalFieldOf("record")
                    .forGetter(TriggerInstance::record)
            ).apply(instance, TriggerInstance::new)
        );

        public boolean matches(final ItemStack record) {
            return this.record.isEmpty() || this.record.get().test(record);
        }
    }

}
