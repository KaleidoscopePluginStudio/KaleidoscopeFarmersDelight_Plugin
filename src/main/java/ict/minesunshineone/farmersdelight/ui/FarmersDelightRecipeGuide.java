package ict.minesunshineone.farmersdelight.ui;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.recipe.CookingPotRecipes;
import ict.minesunshineone.farmersdelight.recipe.CuttingBoardRecipes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.kaleidoscope.lib.recipe.CraftEngineRecipeEntries;
import net.kaleidoscope.lib.recipe.CraftingPolicy;
import net.kaleidoscope.lib.recipe.FluidContainers;
import net.kaleidoscope.lib.recipe.RecipeEntry;
import net.kaleidoscope.lib.recipe.RecipeHub;
import net.kaleidoscope.cookery.api.KaleidoscopeCookeryAPI;
import net.momirealms.craftengine.bukkit.api.CraftEngineItems;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.Tag;

/** Registers Farmer's Delight Cooking Pot, Cutting Board, and Smelting stations into /kcrecipe & /kfdrecipe. */
public final class FarmersDelightRecipeGuide {
    private static final String NS = FarmersDelightIds.NAMESPACE;

    private FarmersDelightRecipeGuide() { }

    public static List<RecipeHub.Station> stations(CookingPotRecipes potRecipes, CuttingBoardRecipes cutRecipes) {
        return List.of(
                RecipeHub.Station.of(
                        "cooking_pot",
                        "厨锅烹煮",
                        FarmersDelightIds.COOKING_POT,
                        List.of("将厨锅置于热源上方，放入 1–6 种食材慢炖成菜", "需要盛菜容器的菜肴可放入容器槽或持碗右键盛取"),
                        RecipeHub.indexed(() -> potRecipes == null ? null : potRecipes.recipes(),
                                () -> cookingPotEntries(potRecipes))
                ),
                RecipeHub.Station.of(
                        "cutting_board",
                        "砧板切配与拆解",
                        FarmersDelightIds.CUTTING_BOARD,
                        List.of("将食材或物品放上砧板，使用菜刀、斧、镐、锹或剪刀处理", "支持时运附魔提高额外副产物掉率"),
                        RecipeHub.indexed(() -> cutRecipes == null ? null : cutRecipes.recipes(),
                                () -> cuttingBoardEntries(cutRecipes))
                ),
                RecipeHub.Station.of(
                        "cooking",
                        "炉灶与熔炼炙烤",
                        FarmersDelightIds.STOVE,
                        List.of("炉灶、煎锅、熔炉、烟熏炉与营火加工农夫乐事食材"),
                        RecipeHub.indexed(() -> CraftEngineRecipeEntries.collectAllCooking(NS))
                ),
                RecipeHub.Station.of("jug", "储液与分装", NS + ":glass_jug",
                        List.of("同一罐只能储存一种液体", "手持容器右键存取，漏斗从顶部输入、底部输出"),
                        RecipeHub.indexed(FluidContainers::storage, FarmersDelightRecipeGuide::fluidEntries))
        );
    }

    public static Set<String> stationIds() {
        return Set.of("cooking_pot", "cutting_board", "cooking", "jug");
    }

    private static List<RecipeEntry> fluidEntries() {
        return FluidContainers.storage().all().stream()
                .filter(mapping -> CraftingPolicy.allowedResult(mapping.filled()))
                .map(mapping -> RecipeEntry.builder(NS + ":jug/" + mapping.filled().replace(':', '/'), mapping.filled())
                        .input(mapping.empty()).liquid(mapping.filled(), mapping.label(), mapping.amount())
                        .note("存入或取出 " + mapping.amount() + " mB · " + mapping.label())
                        .searchTerm(mapping.fluid()).searchTerm("分装").build()).toList();
    }

    private static List<RecipeEntry> cookingPotEntries(CookingPotRecipes catalog) {
        if (catalog == null) return List.of();
        List<RecipeEntry> list = new ArrayList<>();
        catalog.recipes().forEach((id, recipe) -> {
            if (!CraftingPolicy.allowed(recipe.id(), recipe.result())) return;
            RecipeEntry.Builder builder = RecipeEntry.builder(recipe.id(), recipe.result(), recipe.count())
                    .note("烹煮时间：" + (recipe.time() / 20) + " 秒 · 经验：" + recipe.experience())
                    .searchTerm("厨锅")
                    .searchTerm("cooking_pot");
            for (Set<String> choices : recipe.ingredients()) {
                List<String> sorted = choices.stream().sorted().toList();
                if (!sorted.isEmpty()) {
                    builder.input(sorted, 1);
                }
            }
            if (!recipe.container().isBlank()) {
                builder.carrier(recipe.container());
            }
            list.add(builder.build());
        });
        list.sort(Comparator.comparing(RecipeEntry::id));
        return list;
    }

    /** Use the same runtime knife registry and tool tags as the cutting board, once per guide rebuild. */
    private static List<String> toolChoices(String kind) {
        if ("knife".equals(kind)) {
            var ids = new java.util.TreeSet<>(FarmersDelightIds.KNIVES);
            for (String id : KaleidoscopeCookeryAPI.choppingBoardKnives().registeredIds()) {
                ids.add(id.startsWith("craftengine:") ? id.substring("craftengine:".length()) : id);
            }
            var tags = KaleidoscopeCookeryAPI.itemTags();
            var knives = Key.of("kaleidoscopecookery:kitchen_knife");
            for (Key key : CraftEngineItems.loadedItems().keySet()) {
                if (tags.matchesId(knives, key)) ids.add(key.asString());
            }
            return List.copyOf(ids);
        }
        var tag = switch (kind) {
            case "axe" -> Tag.ITEMS_AXES;
            case "pickaxe" -> Tag.ITEMS_PICKAXES;
            case "hoe" -> Tag.ITEMS_HOES;
            case "shovel" -> Tag.ITEMS_SHOVELS;
            default -> null;
        };
        if (tag != null) return tag.getValues().stream().map(m -> m.getKey().asString()).sorted().toList();
        return List.of("shears".equals(kind) ? "minecraft:shears" : kind);
    }

    private static List<RecipeEntry> cuttingBoardEntries(CuttingBoardRecipes catalog) {
        if (catalog == null) return List.of();
        List<RecipeEntry> list = new ArrayList<>();
        var tools = new java.util.HashMap<String, List<String>>();
        catalog.recipes().forEach((id, recipe) -> {
            if (recipe.results().isEmpty()) return;
            CuttingBoardRecipes.Output primary = recipe.results().getFirst();
            if (!CraftingPolicy.allowed(recipe.id(), primary.itemId())) return;
            List<String> inputs = recipe.ingredients().stream().sorted().toList();
            if (inputs.isEmpty()) return;
            String toolLabel = switch (recipe.toolKind()) {
                case "knife" -> "任意菜刀";
                case "axe" -> "任意斧";
                case "pickaxe" -> "任意镐";
                case "shovel" -> "任意锹";
                case "hoe" -> "任意锄";
                case "shears" -> "剪刀";
                default -> recipe.toolKind();
            };
            RecipeEntry.Builder builder = RecipeEntry.builder(recipe.id(), primary.itemId(), primary.count())
                    .input(inputs, 1)
                    .note("工具要求：" + toolLabel)
                    .searchTerm("砧板")
                    .searchTerm("cutting_board")
                    .searchTerm(toolLabel);
            var alternatives = tools.computeIfAbsent(recipe.toolKind(), FarmersDelightRecipeGuide::toolChoices);
            if (!alternatives.isEmpty()) builder.tool(alternatives);
            if (recipe.results().size() > 1) {
                for (int i = 1; i < recipe.results().size(); i++) {
                    CuttingBoardRecipes.Output extra = recipe.results().get(i);
                    builder.byproduct(extra.itemId(), extra.count(), extra.chance());
                }
            }
            list.add(builder.build());
        });
        list.sort(Comparator.comparing(RecipeEntry::id));
        return list;
    }
}
