package ict.minesunshineone.farmersdelight.block.entity;

import java.util.Iterator;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.item.recipe.CustomCampfireRecipe;
import net.momirealms.craftengine.core.item.recipe.CustomSmokingRecipe;
import net.momirealms.craftengine.core.item.recipe.Recipe;
import net.momirealms.craftengine.core.item.recipe.RecipeManager;
import net.momirealms.craftengine.core.item.recipe.RecipeType;
import net.momirealms.craftengine.core.item.recipe.UniqueIdItem;
import net.momirealms.craftengine.core.item.recipe.input.SingleItemInput;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import org.bukkit.Bukkit;
import org.bukkit.inventory.CampfireRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.SmokingRecipe;

/** Resolves CraftEngine and vanilla Campfire/Smoking recipes for Stove and Skillet cooking. */
public final class CampfireCookingHelper {
    public record Match(ItemStack result, int cookTicks, float experience) { }

    private CampfireCookingHelper() { }

    @SuppressWarnings("unchecked")
    public static Match find(ItemStack input) {
        if (input == null || input.isEmpty()) {
            return null;
        }
        try {
            RecipeManager manager = CraftEngine.instance().recipeManager();
            Item ceItem = ItemStackUtils.wrap(input.asOne());
            SingleItemInput single = new SingleItemInput(UniqueIdItem.of(ceItem));
            for (Recipe recipe : manager.recipesByType(RecipeType.CAMPFIRE_COOKING)) {
                if (recipe instanceof CustomCampfireRecipe campfire && campfire.matches(single)) {
                    Item out = campfire.assemble(single, null);
                    if (out != null && !out.isEmpty() && out.platformItem() instanceof ItemStack stack) {
                        return new Match(stack.clone(), Math.max(20, campfire.cookingTime()), campfire.experience());
                    }
                }
            }
            for (Recipe recipe : manager.recipesByType(RecipeType.SMOKING)) {
                if (recipe instanceof CustomSmokingRecipe smoking && smoking.matches(single)) {
                    Item out = smoking.assemble(single, null);
                    if (out != null && !out.isEmpty() && out.platformItem() instanceof ItemStack stack) {
                        return new Match(stack.clone(), Math.max(20, smoking.cookingTime() * 2), smoking.experience());
                    }
                }
            }
        } catch (Throwable ignored) {
            // Fall back to Bukkit recipe iterator
        }
        String inputId = Items.id(input);
        if (!inputId.startsWith("minecraft:")) {
            return null;
        }
        Iterator<org.bukkit.inventory.Recipe> it = Bukkit.recipeIterator();
        while (it.hasNext()) {
            org.bukkit.inventory.Recipe r = it.next();
            if (r instanceof CampfireRecipe cr && cr.getInputChoice().test(input)) {
                return new Match(cr.getResult().clone(), Math.max(20, cr.getCookingTime()), cr.getExperience());
            }
        }
        it = Bukkit.recipeIterator();
        while (it.hasNext()) {
            org.bukkit.inventory.Recipe r = it.next();
            if (r instanceof SmokingRecipe sr && sr.getInputChoice().test(input)) {
                return new Match(sr.getResult().clone(), Math.max(20, sr.getCookingTime() * 2), sr.getExperience());
            }
        }
        return null;
    }
}
