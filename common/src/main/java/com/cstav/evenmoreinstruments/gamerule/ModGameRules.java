package com.cstav.evenmoreinstruments.gamerule;

import com.cstav.evenmoreinstruments.EMIMain;
import com.mojang.serialization.Codec;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.advancements.predicates.MinMaxBounds;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.datafix.DataFixTypes;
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
     * {@code evenmoreinstruments:looper_max_notes}; {@link #migrateLegacyRules} carries over its value
     * from {@code evenmoreinstruments_looperMaxNotes}. Any negative value makes loopers uncappable,
     * so the rule takes any integer.
     */
    public static final RegistrySupplier<GameRule<Integer>> RULE_LOOPER_MAX_NOTES =
        GAME_RULES.register("looper_max_notes", () -> new GameRule<>(
            GameRuleCategory.MISC, GameRuleType.INT,
            new IntegerArgument(MinMaxBounds.Bounds.any()), GameRuleTypeVisitor::visitInteger,
            Codec.INT, (value) -> value,
            255, FeatureFlagSet.of()
        ));


    private static final String LEGACY_LOOPER_MAX_NOTES = EMIMain.MODID+"_looperMaxNotes";

    /**
     * Renames EMI's game rules in a world saved before 1.21.11 to their registry ids, the way vanilla's
     * {@link GameRuleRegistryFix} does its own: that fix leaves other mods' rules as they were, and the
     * game drops a rule it doesn't know when it loads the world.
     * <p>
     * The game rules are saved data of their own ({@code data/minecraft/game_rules.dat}), which
     * vanilla's file fixer moves out of an older world's {@code level.dat}, other mods' rules included.
     * @param type The kind of saved data read; anything but the game rules is left as is
     * @param savedData The saved data as read from its file, after the data fixers ran on it. Changed in place.
     */
    public static void migrateLegacyRules(final DataFixTypes type, final CompoundTag savedData) {
        if (type != DataFixTypes.SAVED_DATA_GAME_RULES)
            return;

        savedData.getCompound("data").ifPresent((gameRules) -> {
            final Optional<String> legacyValue = gameRules.getString(LEGACY_LOOPER_MAX_NOTES);
            if (legacyValue.isEmpty())
                return;

            gameRules.remove(LEGACY_LOOPER_MAX_NOTES);
            try {
                gameRules.putInt(RULE_LOOPER_MAX_NOTES.getId().toString(), Integer.parseInt(legacyValue.get()));
            } catch (NumberFormatException e) {
                EMIMain.LOGGER.warn("Dropping invalid looper max notes game rule value {}", legacyValue.get());
            }
        });
    }
}
