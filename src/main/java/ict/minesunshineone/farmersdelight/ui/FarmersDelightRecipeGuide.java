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
import net.kaleidoscope.lib.recipe.RecipeEntry;
import net.kaleidoscope.lib.recipe.RecipeHub;
import net.kaleidoscope.lib.ui.GuiIcons;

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
                )
        );
    }

    public static Set<String> stationIds() {
        return Set.of("cooking_pot", "cutting_board", "cooking");
    }

    public static List<String> describe(String station, CookingPotRecipes potRecipes, CuttingBoardRecipes cutRecipes) {
        return CraftEngineRecipeEntries.describeStations(stations(potRecipes, cutRecipes), station);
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
                builder.note("盛菜容器：" + GuiIcons.itemReference(recipe.container()));
            }
            list.add(builder.build());
        });
        list.sort(Comparator.comparing(RecipeEntry::id));
        return list;
    }

    private static List<RecipeEntry> cuttingBoardEntries(CuttingBoardRecipes catalog) {
        if (catalog == null) return List.of();
        List<RecipeEntry> list = new ArrayList<>();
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
            if (recipe.results().size() > 1) {
                for (int i = 1; i < recipe.results().size(); i++) {
                    CuttingBoardRecipes.Output extra = recipe.results().get(i);
                    String pct = extra.chance() < 1.0 ? " (" + Math.round(extra.chance() * 100) + "%)" : "";
                    builder.note("副产物：" + GuiIcons.itemReference(extra.itemId()) + " ×" + extra.count() + pct);
                }
            }
            list.add(builder.build());
        });
        list.sort(Comparator.comparing(RecipeEntry::id));
        return list;
    }
}
