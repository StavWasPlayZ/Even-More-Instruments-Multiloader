package com.cstav.evenmoreinstruments.gamerule;

import com.cstav.evenmoreinstruments.EMIMain;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.datafix.fixes.GameRuleRegistryFix;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleType;
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor;

import java.util.Optional;

public final class ModGameRules {
    private ModGameRules() {}

    private static final DeferredRegister<GameRule<?>> GAME_RULES =
        DeferredRegister.create(EMIMain.MODID, Registries.GAME_RULE);

    public static void load() {
        GAME_RULES.register();
    }

    /**
     * {@code evenmoreinstruments:looper_max_notes}. Up to 1.21.10 game rules took no namespace,
     * and this one was {@code evenmoreinstruments_looperMaxNotes}; {@link #migrateLegacyRules} carries its
     * value over. Any negative value makes loopers uncappable, so the rule takes any integer.
     */
    public static final RegistrySupplier<GameRule<Integer>> RULE_LOOPER_MAX_NOTES =
        GAME_RULES.register("looper_max_notes", () -> new GameRule<>(
            GameRuleCategory.MISC, GameRuleType.INT,
            IntegerArgumentType.integer(), GameRuleTypeVisitor::visitInteger,
            Codec.INT, (value) -> value,
            255, FeatureFlagSet.of()
        ));


    private static final String LEGACY_LOOPER_MAX_NOTES = EMIMain.MODID+"_looperMaxNotes";

    /**
     * Renames EMI's game rules in a world saved before 1.21.11 to their registry ids, the way vanilla's
     * {@link GameRuleRegistryFix} does its own: that fix leaves other mods' rules as they were, and the
     * game drops a rule it doesn't know when it loads the world.
     * @param levelData The level's data, after the data fixers ran on it
     * @return The level data with EMI's game rules renamed
     */
    public static Dynamic<?> migrateLegacyRules(final Dynamic<?> levelData) {
        final Optional<? extends Dynamic<?>> gameRules = levelData.get("game_rules").result();
        if (gameRules.isEmpty())
            return levelData;

        final Optional<String> legacyValue = gameRules.get()
            .get(LEGACY_LOOPER_MAX_NOTES)
            .asString()
            .result();
        if (legacyValue.isEmpty())
            return levelData;

        Dynamic<?> newRules = gameRules.get().remove(LEGACY_LOOPER_MAX_NOTES);
        try {
            newRules = newRules.set(
                RULE_LOOPER_MAX_NOTES.getId().toString(),
                newRules.createInt(Integer.parseInt(legacyValue.get()))
            );
        } catch (NumberFormatException e) {
            EMIMain.LOGGER.warn("Dropping invalid looper max notes game rule value {}", legacyValue.get());
        }

        return levelData.set("game_rules", newRules);
    }
}
