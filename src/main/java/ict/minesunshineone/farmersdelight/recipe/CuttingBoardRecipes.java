package ict.minesunshineone.farmersdelight.recipe;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.plugin.AddonPlugin;
import net.kaleidoscope.lib.recipe.CraftingPolicy;
import net.kaleidoscope.lib.recipe.GameplayCatalog;
import net.kaleidoscope.lib.recipe.IngredientSelectors;
import net.kaleidoscope.lib.recipe.ItemRecipeCatalog;
import net.momirealms.craftengine.core.plugin.config.ConfigSection;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.inventory.ItemStack;

/** CraftEngine config parser for Farmer's Delight Cutting Board & Salvaging recipes. */
public final class CuttingBoardRecipes extends ItemRecipeCatalog<CuttingBoardRecipes.Source, CuttingBoardRecipes.Index>
        implements GameplayCatalog.Recipes {

    public record Output(String itemId, int count, double chance) { }

    public record Recipe(
            String id,
            Set<String> ingredients,
            String toolKind,
            List<Output> results,
            String sound
    ) {
        public List<ItemStack> rollOutputs(int fortuneLevel) {
            List<ItemStack> drops = new ArrayList<>();
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            for (Output out : this.results) {
                double prob = out.chance() >= 1.0 ? 1.0 : Math.min(1.0, out.chance() + fortuneLevel * 0.1);
                if (prob >= 1.0 || rng.nextDouble() < prob) {
                    ItemStack stack = Items.create(out.itemId(), out.count());
                    if (stack != null && !stack.isEmpty()) {
                        drops.add(stack);
                    }
                }
            }
            return drops;
        }
    }

    record Source(List<String> selectors, String toolKind, List<Output> results, String sound) { }

    record Index(Map<Key, Recipe> recipes, Map<String, List<Recipe>> byInput) { }

    private volatile Map<String, Set<String>> interopAliases = Map.of();

    public CuttingBoardRecipes(AddonPlugin plugin) {
        super(plugin, "kaleidoscope_farmersdelight:cutting_board_recipes",
                "farmersdelight cutting board recipes", new Index(Map.of(), Map.of()));
    }

    public void setInteropAliases(Map<String, Set<String>> aliases) {
        this.interopAliases = aliases == null ? Map.of() : Map.copyOf(aliases);
    }

    @Override
    protected Source read(Key id, ConfigSection section) {
        List<String> selectors = section.getStringList("ingredients");
        if (selectors.isEmpty()) {
            throw new IllegalArgumentException("Cutting board recipe has no ingredients: " + id);
        }
        String tool = section.getString("tool", "knife");
        String sound = section.getString("sound", "");
        List<Output> outputs = new ArrayList<>();
        Object rawResults = section.get("results");
        if (rawResults instanceof List<?> list) {
            for (Object entry : list) {
                if (entry instanceof Map<?, ?> map) {
                    Object rawId = map.get("id");
                    if (rawId == null) continue;
                    String outId = Key.of(rawId.toString()).asString();
                    int count = map.get("count") instanceof Number n ? Math.max(1, n.intValue()) : 1;
                    double chance = map.get("chance") instanceof Number n ? n.doubleValue() : 1.0;
                    outputs.add(new Output(outId, count, chance));
                }
            }
        }
        if (outputs.isEmpty()) {
            throw new IllegalArgumentException("Cutting board recipe has no results: " + id);
        }
        return new Source(List.copyOf(selectors), tool, List.copyOf(outputs), sound);
    }

    @Override
    protected Index compile(Map<Key, Source> source, IngredientSelectors selectors) {
        Map<Key, Recipe> compiled = new LinkedHashMap<>();
        Map<String, List<Recipe>> byInput = new HashMap<>();
        for (var entry : source.entrySet()) {
            Source src = entry.getValue();
            Set<String> inputs = new LinkedHashSet<>();
            for (String token : src.selectors()) {
                if (token.startsWith("#")) {
                    inputs.addAll(selectors.tag(token.substring(1)));
                } else {
                    inputs.add(Key.of(token).asString());
                }
            }
            inputs.removeIf(item -> !selectors.available(item));
            List<Output> validOutputs = src.results().stream()
                    .filter(out -> selectors.available(out.itemId()))
                    .toList();
            if (inputs.isEmpty() || validOutputs.isEmpty()) {
                continue;
            }
            Recipe recipe = new Recipe(entry.getKey().asString(), Set.copyOf(inputs), src.toolKind(), validOutputs, src.sound());
            compiled.put(entry.getKey(), recipe);
            for (String input : inputs) {
                byInput.computeIfAbsent(input, ignored -> new ArrayList<>()).add(recipe);
            }
        }
        Map<String, List<Recipe>> frozen = new HashMap<>(byInput.size());
        byInput.forEach((k, v) -> frozen.put(k, List.copyOf(v)));
        return new Index(Collections.unmodifiableMap(compiled), Collections.unmodifiableMap(frozen));
    }

    public Map<Key, Recipe> recipes() {
        return index().recipes();
    }

    public Recipe match(ItemStack boardItem, ItemStack tool) {
        if (boardItem == null || boardItem.isEmpty() || tool == null || tool.isEmpty()) {
            return null;
        }
        String inputId = Items.id(boardItem);
        Recipe direct = matchForInputId(inputId, tool);
        if (direct != null) {
            return direct;
        }
        Set<String> aliases = this.interopAliases.get(inputId);
        if (aliases != null) {
            for (String alias : aliases) {
                Recipe found = matchForInputId(alias, tool);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private Recipe matchForInputId(String inputId, ItemStack tool) {
        List<Recipe> candidates = index().byInput().get(inputId);
        if (candidates == null) {
            return null;
        }
        for (Recipe recipe : candidates) {
            if (!FarmersDelightIds.matchesToolKind(tool, recipe.toolKind())) {
                continue;
            }
            String firstResult = recipe.results().getFirst().itemId();
            if (!CraftingPolicy.allowed(recipe.id(), firstResult)) {
                continue;
            }
            return recipe;
        }
        return null;
    }
}
