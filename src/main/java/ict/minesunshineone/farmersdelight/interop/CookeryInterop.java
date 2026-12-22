package ict.minesunshineone.farmersdelight.interop;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.kaleidoscope.cookery.api.CookeryExtensionRegistry;
import net.kaleidoscope.cookery.api.KaleidoscopeCookeryAPI;
import net.kaleidoscope.cookery.api.PotCookConditions;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.block.Block;

/**
 * Bidirectional interoperability with KaleidoscopeCookery and sibling Kaleidoscope addons via public APIs:
 * - Registers Farmer's Delight knives on Cookery's Chopping Board & #kaleidoscopecookery:kitchen_knife tag
 * - Allows Cookery's Pot (and Stockpot/Steamer via HeatSourceUtils) to cook over Farmer's Delight's lit Stove
 * - Registers bidirectional ingredient aliases across Cookery, Grilling, Nether, and ChineseFood
 */
public final class CookeryInterop implements AutoCloseable {
    private static final Map<String, String> FD_TO_COOKERY_ALIASES = Map.ofEntries(
            Map.entry(FarmersDelightIds.NAMESPACE + ":tomato", "kaleidoscopecookery:tomato"),
            Map.entry(FarmersDelightIds.NAMESPACE + ":rice", "kaleidoscopecookery:rice"),
            Map.entry(FarmersDelightIds.NAMESPACE + ":cabbage", "kaleidoscopecookery:lettuce"),
            Map.entry(FarmersDelightIds.NAMESPACE + ":cabbage_leaf", "kaleidoscopecookery:lettuce"),
            Map.entry(FarmersDelightIds.NAMESPACE + ":fried_egg", "kaleidoscopecookery:fried_egg"),
            Map.entry(FarmersDelightIds.NAMESPACE + ":cooked_rice", "kaleidoscopecookery:cooked_rice"),
            Map.entry(FarmersDelightIds.NAMESPACE + ":raw_pasta", "kaleidoscopecookery:raw_noodles"),
            Map.entry(FarmersDelightIds.NAMESPACE + ":wheat_dough", "kaleidoscopecookery:flour"),
            Map.entry(FarmersDelightIds.NAMESPACE + ":bacon", "kaleidoscopecookery:raw_pork_belly"),
            Map.entry(FarmersDelightIds.NAMESPACE + ":mutton_chops", "kaleidoscopecookery:raw_lamb_chops"),
            Map.entry(FarmersDelightIds.NAMESPACE + ":cod_slice", "kaleidoscopecookery:sashimi"),
            Map.entry(FarmersDelightIds.NAMESPACE + ":salmon_slice", "kaleidoscopecookery:sashimi")
    );

    public static Map<String, Set<String>> reverseAliases() {
        Map<String, Set<String>> reverse = new LinkedHashMap<>();
        // KaleidoscopeCookery -> Farmer's Delight
        reverse.put("kaleidoscopecookery:tomato", Set.of(FarmersDelightIds.NAMESPACE + ":tomato"));
        reverse.put("kaleidoscopecookery:rice", Set.of(FarmersDelightIds.NAMESPACE + ":rice"));
        reverse.put("kaleidoscopecookery:lettuce", Set.of(FarmersDelightIds.NAMESPACE + ":cabbage", FarmersDelightIds.NAMESPACE + ":cabbage_leaf"));
        reverse.put("kaleidoscopecookery:fried_egg", Set.of(FarmersDelightIds.NAMESPACE + ":fried_egg"));
        reverse.put("kaleidoscopecookery:cooked_rice", Set.of(FarmersDelightIds.NAMESPACE + ":cooked_rice"));
        reverse.put("kaleidoscopecookery:raw_noodles", Set.of(FarmersDelightIds.NAMESPACE + ":raw_pasta"));
        reverse.put("kaleidoscopecookery:flour", Set.of(FarmersDelightIds.NAMESPACE + ":wheat_dough"));
        reverse.put("kaleidoscopecookery:raw_pork_belly", Set.of(FarmersDelightIds.NAMESPACE + ":bacon"));
        reverse.put("kaleidoscopecookery:raw_lamb_chops", Set.of(FarmersDelightIds.NAMESPACE + ":mutton_chops"));
        reverse.put("kaleidoscopecookery:sashimi", Set.of(FarmersDelightIds.NAMESPACE + ":cod_slice", FarmersDelightIds.NAMESPACE + ":salmon_slice"));
        // KaleidoscopeGrilling -> Farmer's Delight
        reverse.put("kaleidoscope_grilling:onion", Set.of(FarmersDelightIds.NAMESPACE + ":onion"));
        reverse.put("kaleidoscope_grilling:beef_chunks", Set.of(FarmersDelightIds.NAMESPACE + ":minced_beef"));
        reverse.put("kaleidoscope_grilling:chicken_wing", Set.of(FarmersDelightIds.NAMESPACE + ":chicken_cuts"));
        reverse.put("kaleidoscope_grilling:chicken_skin", Set.of(FarmersDelightIds.NAMESPACE + ":chicken_cuts"));
        reverse.put("kaleidoscope_grilling:sweet_potato", Set.of("minecraft:potato"));
        // KaleidoscopeNether -> Farmer's Delight
        reverse.put("kaleidoscope_nether:ham", Set.of(FarmersDelightIds.NAMESPACE + ":ham"));
        reverse.put("kaleidoscope_nether:roasted_ham", Set.of(FarmersDelightIds.NAMESPACE + ":smoked_ham"));
        reverse.put("kaleidoscope_nether:ham_slice", Set.of(FarmersDelightIds.NAMESPACE + ":bacon"));
        reverse.put("kaleidoscope_nether:raw_piglin_meat", Set.of(FarmersDelightIds.NAMESPACE + ":bacon"));
        // ChineseFood eggplant is intentionally not an alias for FD cabbage.
        // Concrete aliases must preserve ingredient semantics; use shared vegetable tags for broad compatibility.
        return Map.copyOf(reverse);
    }

    private final KaleidoscopeFarmersDelightPlugin plugin;
    private PotCookConditions.Condition stoveHeatCondition;

    public CookeryInterop(KaleidoscopeFarmersDelightPlugin plugin) {
        this.plugin = plugin;
    }

    public void register() {
        if (!this.plugin.features().enabled("cookery-interop")) {
            return;
        }
        // 1. Register FD knives on Cookery Chopping Board & kitchen_knife tag
        var knives = KaleidoscopeCookeryAPI.choppingBoardKnives();
        for (String knifeId : FarmersDelightIds.KNIVES) {
            knives.register("craftengine:" + knifeId);
        }
        KaleidoscopeCookeryAPI.itemTags().add(
                Key.of("kaleidoscopecookery:kitchen_knife"),
                FarmersDelightIds.KNIVES.stream().map(id -> "craftengine:" + id).toList()
        );

        // 2. Register FD -> Cookery ingredient aliases via CookeryExtensionRegistry
        CookeryExtensionRegistry ext = CookeryExtensionRegistry.instance();
        FD_TO_COOKERY_ALIASES.forEach((fdId, cookeryId) ->
                ext.registerIngredientAlias(this.plugin, Key.of(fdId), Key.of(cookeryId)));

        // 3. Register reverse aliases (Cookery/Grilling/Nether/ChineseFood -> FD) on FD CookingPotRecipes & CuttingBoardRecipes
        Map<String, Set<String>> reverse = reverseAliases();
        this.plugin.cookingPotRecipes().setInteropAliases(reverse);
        this.plugin.cuttingBoardRecipes().setInteropAliases(reverse);

        // 4. Allow Cookery Pot to recognize FD lit Stove as a valid heat source
        this.stoveHeatCondition = (player, pot) -> {
            Block below = pot.location().getBlock().getRelative(0, -1, 0);
            ImmutableBlockState ce = CraftEngineBlocks.getCustomBlockState(below);
            if (ce != null && !ce.isEmpty() && FarmersDelightIds.STOVE.equals(ce.owner().value().id().asString())) {
                var lit = ce.<Boolean>getProperty("lit");
                if (lit != null && Boolean.TRUE.equals(ce.get(lit))) {
                    return PotCookConditions.Verdict.ALLOW;
                }
            }
            return null;
        };
        KaleidoscopeCookeryAPI.potCookConditions().addCondition(this.stoveHeatCondition);
    }

    @Override
    public void close() {
        try {
            var knives = KaleidoscopeCookeryAPI.choppingBoardKnives();
            for (String knifeId : FarmersDelightIds.KNIVES) {
                knives.unregister("craftengine:" + knifeId);
            }
            if (this.stoveHeatCondition != null) {
                KaleidoscopeCookeryAPI.potCookConditions().removeCondition(this.stoveHeatCondition);
                this.stoveHeatCondition = null;
            }
            CookeryExtensionRegistry.instance().unregisterAll(this.plugin);
        } catch (Throwable ignored) {
            // Cookery may already be disabling
        }
    }
}
