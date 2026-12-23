package ict.minesunshineone.farmersdelight.recipe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.plugin.AddonPlugin;
import net.kaleidoscope.lib.recipe.CraftingPolicy;
import net.kaleidoscope.lib.recipe.GameplayCatalog;
import net.kaleidoscope.lib.recipe.IngredientSelectors;
import net.kaleidoscope.lib.recipe.ItemRecipeCatalog;
import net.momirealms.craftengine.core.plugin.config.ConfigSection;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.inventory.ItemStack;

/** CraftEngine config parser for Farmer's Delight Cooking Pot recipes (unordered up to 6 inputs + optional container). */
public final class CookingPotRecipes extends ItemRecipeCatalog<CookingPotRecipes.Source, CookingPotRecipes.Index>
        implements GameplayCatalog.Recipes {

    public record Recipe(
            String id,
            List<Set<String>> ingredients,
            String result,
            int count,
            String container,
            int time,
            double experience,
            String tab
    ) { }

    record Source(
            List<List<String>> rawIngredients,
            String result,
            int count,
            String container,
            int time,
            double experience,
            String tab
    ) { }

    record Index(Map<Key, Recipe> recipes, Map<Integer, List<Recipe>> byIngredientCount) { }

    private volatile Map<String, Set<String>> interopAliases = Map.of();

    public CookingPotRecipes(AddonPlugin plugin) {
        super(plugin, "kaleidoscope_farmersdelight:cooking_pot_recipes",
                "farmersdelight cooking pot recipes", new Index(Map.of(), Map.of()));
    }

    public void setInteropAliases(Map<String, Set<String>> aliases) {
        this.interopAliases = aliases == null ? Map.of() : Map.copyOf(aliases);
    }

    @Override
    protected Source read(Key id, ConfigSection section) {
        Object rawObj = section.get("ingredients");
        List<List<String>> rawIngredients = new ArrayList<>();
        if (rawObj instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof String s) {
                    rawIngredients.add(List.of(s));
                } else if (item instanceof List<?> sub) {
                    List<String> choices = new ArrayList<>();
                    for (Object choice : sub) {
                        if (choice != null) {
                            choices.add(choice.toString());
                        }
                    }
                    if (!choices.isEmpty()) {
                        rawIngredients.add(List.copyOf(choices));
                    }
                }
            }
        }
        if (rawIngredients.isEmpty() || rawIngredients.size() > 6) {
            throw new IllegalArgumentException("Cooking pot recipe must have 1..6 ingredients: " + id);
        }
        String result = section.getNonNullIdentifier("result").asString();
        int count = Math.max(1, Math.min(64, section.getInt("count", 1)));
        String container = section.getString("container", "");
        int time = Math.max(20, section.getInt("time", 200));
        double exp = section.getDouble("experience", 1.0);
        String tab = section.getString("tab", "meals");
        return new Source(List.copyOf(rawIngredients), result, count, container, time, exp, tab);
    }

    @Override
    protected Index compile(Map<Key, Source> source, IngredientSelectors selectors) {
        Map<Key, Recipe> compiled = new LinkedHashMap<>();
        for (var entry : source.entrySet()) {
            Source src = entry.getValue();
            if (!selectors.available(src.result())) {
                continue;
            }
            List<Set<String>> slots = new ArrayList<>();
            boolean valid = true;
            for (List<String> rawSlot : src.rawIngredients()) {
                Set<String> accepted = new LinkedHashSet<>();
                for (String token : rawSlot) {
                    if (token.startsWith("#")) {
                        accepted.addAll(selectors.tag(token.substring(1)));
                    } else {
                        accepted.add(Key.of(token).asString());
                    }
                }
                accepted.removeIf(item -> !selectors.available(item));
                if (accepted.isEmpty()) {
                    valid = false;
                    break;
                }
                slots.add(Set.copyOf(accepted));
            }
            if (!valid) {
                continue;
            }
            String container = src.container().isBlank() ? "" : Key.of(src.container()).asString();
            compiled.put(entry.getKey(), new Recipe(
                    entry.getKey().asString(),
                    List.copyOf(slots),
                    src.result(),
                    src.count(),
                    container,
                    src.time(),
                    src.experience(),
                    src.tab()
            ));
        }
        Map<Integer, List<Recipe>> grouped = new HashMap<>();
        for (Recipe recipe : compiled.values()) {
            grouped.computeIfAbsent(recipe.ingredients().size(), ignored -> new ArrayList<>()).add(recipe);
        }
        Map<Integer, List<Recipe>> byIngredientCount = new HashMap<>();
        grouped.forEach((count, values) -> byIngredientCount.put(count, List.copyOf(values)));
        return new Index(Collections.unmodifiableMap(compiled), Map.copyOf(byIngredientCount));
    }

    public Map<Key, Recipe> recipes() {
        return index().recipes();
    }

    /** Matches an unordered set of up to 6 non-empty ingredient items against all enabled Cooking Pot recipes. */
    public Recipe match(List<ItemStack> inputStacks) {
        List<String> present = new ArrayList<>(6);
        for (ItemStack stack : inputStacks) {
            if (stack != null && !stack.isEmpty()) {
                present.add(Items.id(stack));
            }
        }
        return matchIds(present, index(), interopAliases);
    }

    private static Recipe matchIds(List<String> present, Index index, Map<String, Set<String>> aliases) {
        if (present.isEmpty()) return null;
        for (Recipe recipe : index.byIngredientCount().getOrDefault(present.size(), List.of())) {
            if (!CraftingPolicy.allowed(recipe.id(), recipe.result())) {
                continue;
            }
            if (CookingPotMatcher.matchesUnordered(present, recipe.ingredients(), aliases)) {
                return recipe;
            }
        }
        return null;
    }

    /** One bounded entry per active pot, including misses. Match rules only depend on IDs, not counts. */
    public final class Lookup {
        private final ArrayList<String> ids = new ArrayList<>(6);
        private Index catalog;
        private Map<String, Set<String>> aliases;
        private Object policy;
        private Recipe result;

        public Recipe resolve(org.bukkit.inventory.Inventory inventory, int[] slots) {
            Index current = index();
            var interop = interopAliases;
            Object rules = CraftingPolicy.revision();
            boolean stale = current != catalog || aliases != interop || rules != policy;
            int count = 0;
            for (int slot : slots) {
                ItemStack stack = inventory.getItem(slot);
                if (stack == null || stack.isEmpty()) continue;
                String id = Items.id(stack);
                if (count == ids.size()) {
                    ids.add(id);
                    stale = true;
                } else if (!id.equals(ids.get(count))) {
                    ids.set(count, id);
                    stale = true;
                }
                count++;
            }
            if (ids.size() > count) {
                ids.subList(count, ids.size()).clear();
                stale = true;
            }
            if (stale) {
                result = matchIds(ids, current, interop);
                catalog = current;
                aliases = interop;
                policy = rules;
            }
            return result;
        }

        public boolean empty() { return ids.isEmpty(); }
    }
}
