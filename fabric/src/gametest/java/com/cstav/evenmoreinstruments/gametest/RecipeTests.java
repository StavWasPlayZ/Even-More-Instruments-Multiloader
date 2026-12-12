package com.cstav.evenmoreinstruments.gametest;

import com.cstav.evenmoreinstruments.EMIMain;
import com.cstav.evenmoreinstruments.item.ModItems;
import com.cstav.evenmoreinstruments.item.crafting.RecordCloningRecipe;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static com.cstav.evenmoreinstruments.gametest.EMIGameTestUtil.check;

/**
 * EMI's recipes load from {@code data/evenmoreinstruments/recipe/} and craft the right item.
 * The expected recipes are listed here by hand, so a recipe that stops loading (a renamed folder, an old result
 * format) or a new one that isn't listed fails the test.
 */
@SuppressWarnings("unused")
public class RecipeTests {

    /**
     * The crafting recipes, by recipe path, and the item each one makes.
     */
    private static final Map<String, Supplier<Item>> CRAFTED = new LinkedHashMap<>();
    static {
        CRAFTED.put("bachi", ModItems.BACHI);
        CRAFTED.put("guitar", ModItems.GUITAR);
        CRAFTED.put("keyboard", ModItems.KEYBOARD);
        CRAFTED.put("keyboard_stand", ModItems.KEYBOARD_STAND);
        CRAFTED.put("koto", ModItems.KOTO);
        CRAFTED.put("looper", ModItems.LOOPER);
        CRAFTED.put("looper_adapter", ModItems.LOOPER_ADAPTER);
        CRAFTED.put("pipa", ModItems.PIPA);
        CRAFTED.put("record_writable", ModItems.RECORD_WRITABLE);
        CRAFTED.put("saxophone", ModItems.SAXOPHONE);
        CRAFTED.put("shamisen", ModItems.SHAMISEN);
        CRAFTED.put("trombone", ModItems.TROMBONE);
        CRAFTED.put("violin", ModItems.VIOLIN);
        CRAFTED.put("violin_bow", ModItems.VIOLIN_BOW);

        noteBlockInstrument("banjo", NoteBlockInstrument.BANJO);
        noteBlockInstrument("basedrum", NoteBlockInstrument.BASEDRUM);
        noteBlockInstrument("bass", NoteBlockInstrument.BASS);
        noteBlockInstrument("bell", NoteBlockInstrument.BELL);
        noteBlockInstrument("bit", NoteBlockInstrument.BIT);
        noteBlockInstrument("chime", NoteBlockInstrument.CHIME);
        noteBlockInstrument("cow_bell", NoteBlockInstrument.COW_BELL);
        noteBlockInstrument("didgeridoo", NoteBlockInstrument.DIDGERIDOO);
        noteBlockInstrument("flute", NoteBlockInstrument.FLUTE);
        noteBlockInstrument("guitar", NoteBlockInstrument.GUITAR);
        noteBlockInstrument("harp", NoteBlockInstrument.HARP);
        noteBlockInstrument("hat", NoteBlockInstrument.HAT);
        noteBlockInstrument("iron_xylophone", NoteBlockInstrument.IRON_XYLOPHONE);
        noteBlockInstrument("pling", NoteBlockInstrument.PLING);
        noteBlockInstrument("snare", NoteBlockInstrument.SNARE);
        noteBlockInstrument("trumpet", NoteBlockInstrument.TRUMPET);
        noteBlockInstrument("trumpet_exposed", NoteBlockInstrument.TRUMPET_EXPOSED);
        noteBlockInstrument("trumpet_oxidized", NoteBlockInstrument.TRUMPET_OXIDIZED);
        noteBlockInstrument("trumpet_weathered", NoteBlockInstrument.TRUMPET_WEATHERED);
        noteBlockInstrument("xylophone", NoteBlockInstrument.XYLOPHONE);
    }

    private static void noteBlockInstrument(final String name, final NoteBlockInstrument instrument) {
        final String path = name + "_note_block_instrument";
        CRAFTED.put("noteblock_instrument/" + path, ModItems.NOTEBLOCK_INSTRUMENTS.get(instrument));
    }

    /**
     * The special recipe cloning burned records. It has no fixed result.
     */
    private static final String RECORD_CLONING = "record_cloning";

    /**
     * Recipes that need Create (Fabric load conditions). The GameTest run has no Create, so they must not load.
     */
    private static final Set<String> CREATE_ONLY = Set.of("create/saxophone", "create/trombone");


    private static RecipeManager recipes(final GameTestHelper helper) {
        return helper.getLevel().getServer().getRecipeManager();
    }

    private static Optional<RecipeHolder<?>> recipe(final GameTestHelper helper, final String path) {
        //noinspection NullableProblems
        return recipes(helper).byKey(ResourceKey.create(Registries.RECIPE, EMIMain.loc(path)));
    }


    @GameTest
    public void craftingRecipesMakeTheirItems(final GameTestHelper helper) {
        for (final Map.Entry<String, Supplier<Item>> entry : CRAFTED.entrySet()) {
            final Optional<RecipeHolder<?>> recipe = recipe(helper, entry.getKey());
            check(recipe.isPresent(), "recipe " + entry.getKey() + " did not load");

            // Recipes no longer expose their result; read it the way the recipe book shows it
            final ItemStack result = recipe.get().value().display().getFirst().result()
                .resolveForFirstStack(SlotDisplayContext.fromLevel(helper.getLevel()));
            final Item expected = entry.getValue().get();
            check(result.is(expected) && (result.getCount() == 1),
                "recipe " + entry.getKey() + " makes " + result + ", not one " + expected);
        }
        helper.succeed();
    }

    /**
     * Every ingredient of every loaded EMI recipe matches at least one item. An ingredient naming a tag that
     * exists only as a block tag (or not at all) matches nothing, so the recipe can't be crafted: since 1.21.2
     * such a recipe is {@link PlacementInfo#NOT_PLACEABLE}. Special recipes (record cloning) have no fixed
     * ingredients and are skipped.
     */
    @GameTest
    public void recipeIngredientsMatchItems(final GameTestHelper helper) {
        for (final RecipeHolder<?> recipe : recipes(helper).getRecipes()) {
            final Identifier id = recipe.id().identifier();
            if (!id.getNamespace().equals(EMIMain.MODID) || recipe.value().isSpecial())
                continue;

            check(!recipe.value().placementInfo().isImpossibleToPlace(),
                "recipe " + id + " has an ingredient that matches no item");
        }
        helper.succeed();
    }

    @GameTest
    public void recordCloningRecipeLoads(final GameTestHelper helper) {
        final Optional<RecipeHolder<?>> recipe = recipe(helper, RECORD_CLONING);
        check(recipe.isPresent(), "recipe " + RECORD_CLONING + " did not load");
        check(recipe.get().value() instanceof RecordCloningRecipe,
            "recipe " + RECORD_CLONING + " is a " + recipe.get().value().getClass().getName());
        helper.succeed();
    }

    @GameTest
    public void createRecipesNeedCreate(final GameTestHelper helper) {
        for (final String path : CREATE_ONLY) {
            check(recipe(helper, path).isEmpty(), "recipe " + path + " loaded without Create");
        }
        helper.succeed();
    }

    @GameTest
    public void noUnexpectedRecipes(final GameTestHelper helper) {
        final Set<String> loaded = recipes(helper).getRecipes().stream()
            .map((holder) -> holder.id().identifier())
            .filter((id) -> id.getNamespace().equals(EMIMain.MODID))
            .map(Identifier::getPath)
            .collect(Collectors.toCollection(TreeSet::new));

        final Set<String> expected = new TreeSet<>(CRAFTED.keySet());
        expected.add(RECORD_CLONING);

        check(loaded.equals(expected), "EMI's loaded recipes " + loaded + " are not the expected " + expected);
        helper.succeed();
    }

}
