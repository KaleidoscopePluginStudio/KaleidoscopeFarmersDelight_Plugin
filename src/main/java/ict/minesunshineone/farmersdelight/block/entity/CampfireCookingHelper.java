package ict.minesunshineone.farmersdelight.block.entity;

import java.util.Iterator;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.item.ItemBuildContext;
import net.momirealms.craftengine.core.item.recipe.CustomCampfireRecipe;
import net.momirealms.craftengine.core.item.recipe.CustomSmokingRecipe;
import net.momirealms.craftengine.core.item.recipe.Recipe;
import net.momirealms.craftengine.core.item.recipe.RecipeManager;
import net.momirealms.craftengine.core.item.recipe.RecipeType;
import net.momirealms.craftengine.core.item.recipe.UniqueIdItem;
import net.momirealms.craftengine.core.item.recipe.input.SingleItemInput;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.CampfireRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.SmokingRecipe;

/** Resolves CraftEngine and vanilla Campfire/Smoking recipes for Stove and Skillet cooking. */
public final class CampfireCookingHelper {
    public record Match(ItemStack result, int cookTicks, float experience) { }

    private static final int MAX_CACHE_ENTRIES = 1024;
    private static final ConcurrentHashMap<String, Optional<Match>> CACHE = new ConcurrentHashMap<>();

    private CampfireCookingHelper() { }

    public static void clearCache() {
        CACHE.clear();
    }

    public static Listener cacheInvalidator() {
        return new Listener() {
            @EventHandler(priority = EventPriority.MONITOR)
            public void onReload(CraftEngineReloadEvent event) {
                clearCache();
                CookingPotController.wakeAll();
                ict.minesunshineone.farmersdelight.fluid.JugController.wakeAll();
            }
        };
    }

    public static Match find(ItemStack input) {
        if (input == null || input.isEmpty()) {
            return null;
        }
        String inputId = Items.id(input);
        if (inputId == null || inputId.isEmpty()) {
            return null;
        }
        Optional<Match> cached = CACHE.get(inputId);
        if (cached != null) {
            return cached.map(m -> new Match(m.result().clone(), m.cookTicks(), m.experience())).orElse(null);
        }
        Match resolved = resolve(input, inputId);
        if (CACHE.size() >= MAX_CACHE_ENTRIES) {
            CACHE.clear();
        }
        CACHE.put(inputId, resolved == null
                ? Optional.empty()
                : Optional.of(new Match(resolved.result().clone(), resolved.cookTicks(), resolved.experience())));
        return resolved;
    }

    private static Match resolve(ItemStack input, String inputId) {
        try {
            RecipeManager manager = CraftEngine.instance().recipeManager();
            Item ceItem = ItemStackUtils.wrap(input.asOne());
            SingleItemInput single = new SingleItemInput(UniqueIdItem.of(ceItem));
            for (Recipe recipe : manager.recipesByType(RecipeType.CAMPFIRE_COOKING)) {
                if (recipe instanceof CustomCampfireRecipe campfire && !campfire.hasCondition() && campfire.matches(single)) {
                    Item out = campfire.assemble(single, ItemBuildContext.empty());
                    if (out != null && !out.isEmpty() && out.platformItem() instanceof ItemStack stack) {
                        return new Match(stack.clone(), Math.max(20, campfire.cookingTime()), campfire.experience());
                    }
                }
            }
            for (Recipe recipe : manager.recipesByType(RecipeType.SMOKING)) {
                if (recipe instanceof CustomSmokingRecipe smoking && !smoking.hasCondition() && smoking.matches(single)) {
                    Item out = smoking.assemble(single, ItemBuildContext.empty());
                    if (out != null && !out.isEmpty() && out.platformItem() instanceof ItemStack stack) {
                        return new Match(stack.clone(), Math.max(20, smoking.cookingTime() * 2), smoking.experience());
                    }
                }
            }
        } catch (RuntimeException | LinkageError failure) {
            Bukkit.getLogger().log(java.util.logging.Level.WARNING, "Cannot resolve cooking input " + inputId, failure);
        }
        if (!inputId.startsWith("minecraft:")) {
            return null;
        }
        Match smokingFallback = null;
        Iterator<org.bukkit.inventory.Recipe> it = Bukkit.recipeIterator();
        while (it.hasNext()) {
            org.bukkit.inventory.Recipe r = it.next();
            if (r instanceof CampfireRecipe cr && cr.getInputChoice().test(input)) {
                return new Match(cr.getResult().clone(), Math.max(20, cr.getCookingTime()), cr.getExperience());
            }
            if (smokingFallback == null && r instanceof SmokingRecipe sr && sr.getInputChoice().test(input)) {
                smokingFallback = new Match(sr.getResult().clone(), Math.max(20, sr.getCookingTime() * 2), sr.getExperience());
            }
        }
        return smokingFallback;
    }
}
