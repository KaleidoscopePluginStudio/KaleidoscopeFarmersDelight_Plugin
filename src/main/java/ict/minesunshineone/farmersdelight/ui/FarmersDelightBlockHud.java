package ict.minesunshineone.farmersdelight.ui;

import ict.minesunshineone.farmersdelight.block.entity.CookingPotController;
import ict.minesunshineone.farmersdelight.block.entity.CuttingBoardController;
import ict.minesunshineone.farmersdelight.block.entity.SkilletController;
import ict.minesunshineone.farmersdelight.block.entity.StoveController;
import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import java.util.List;
import net.kaleidoscope.lib.hud.BlockHudAccess;
import net.kaleidoscope.lib.hud.BlockHudSnapshot;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.property.IntegerProperty;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Look-at BlockHUD provider for Farmer's Delight workstations, compost, pies, feasts, and colonies. */
public final class FarmersDelightBlockHud {
    private static final int ACCENT_WARM = 0xFFE59A38;
    private static final int ACCENT_GREEN = 0xFF6DBE45;
    private static final int COLOR_MUTED = 0xFFB0ACA4;

    private FarmersDelightBlockHud() { }

    public static BlockHudSnapshot provide(Player player, Block block, BlockFace face, Location hitLocation) {
        BlockHudAccess access = BlockHudAccess.target(player, block);
        var entity = access == null ? null : access.entity();
        if (entity != null) {
            CookingPotController pot = entity.controller.get(CookingPotController.class, 0);
            if (pot != null) return provideCookingPot(player, pot);
            StoveController stove = entity.controller.get(StoveController.class, 0);
            if (stove != null) return provideStove(player, stove);
            SkilletController skillet = entity.controller.get(SkilletController.class, 0);
            if (skillet != null) return provideSkillet(player, skillet);
            CuttingBoardController board = entity.controller.get(CuttingBoardController.class, 0);
            if (board != null) return provideCuttingBoard(player, board);
        }

        ImmutableBlockState state = CraftEngineBlocks.getCustomBlockState(block);
        if (state == null || state.isEmpty()) return null;
        String id = state.owner().value().id().asString();
        if (!id.startsWith(FarmersDelightIds.NAMESPACE + ":")) return null;
        String path = state.owner().value().id().value();

        if (FarmersDelightIds.ORGANIC_COMPOST.equals(id)) {
            IntegerProperty prop = (IntegerProperty) state.<Integer>getProperty("composting");
            if (prop != null) {
                int stage = state.get(prop);
                return BlockHudSnapshot.builder(BlockHudSnapshot.tr("block." + FarmersDelightIds.NAMESPACE + ".organic_compost", "有机堆肥"))
                        .accentColor(ACCENT_GREEN)
                        .bar("堆肥进度", stage / 7.0f, ACCENT_GREEN, stage + " / 7")
                        .build();
            }
        }
        if (FarmersDelightIds.PIES.contains(id)) {
            IntegerProperty prop = (IntegerProperty) state.<Integer>getProperty("bites");
            if (prop != null) {
                int remain = Math.max(0, 4 - state.get(prop));
                return BlockHudSnapshot.builder(BlockHudSnapshot.tr("block." + FarmersDelightIds.NAMESPACE + "." + path, path))
                        .accentColor(ACCENT_WARM)
                        .line("剩余块数：" + remain + " / 4", ACCENT_WARM)
                        .line("空手右键食用 · 菜刀右键切块", COLOR_MUTED)
                        .build();
            }
        }
        if (FarmersDelightIds.FEASTS.contains(id)) {
            IntegerProperty prop = (IntegerProperty) state.<Integer>getProperty("servings");
            if (prop != null) {
                int remain = state.get(prop);
                int max = prop.max;
                return BlockHudSnapshot.builder(BlockHudSnapshot.tr("block." + FarmersDelightIds.NAMESPACE + "." + path, path))
                        .accentColor(ACCENT_WARM)
                        .bar("剩余份数", (float) remain / Math.max(1, max), ACCENT_WARM, remain + " / " + max)
                        .build();
            }
        }
        return null;
    }

    private static BlockHudSnapshot provideCookingPot(Player player, CookingPotController pot) {
        BlockHudSnapshot.Builder builder = BlockHudSnapshot.builder(
                        BlockHudSnapshot.tr("block." + FarmersDelightIds.NAMESPACE + ".cooking_pot", "厨锅"))
                .accentColor(ACCENT_WARM)
                .subtitle(pot.isHeated() ? "加热中" : "未加热");
        float prog = pot.progress();
        if (prog > 0f) {
            builder.bar("烹煮进度", prog, ACCENT_WARM, Math.round(prog * 100f) + "%");
        }
        ItemStack meal = pot.mealSnapshot();
        if (!meal.isEmpty()) {
            builder.item(player, meal);
        } else {
            List<ItemStack> inputs = pot.inputSnapshot();
            if (inputs.isEmpty()) {
                builder.line("空锅 · 右键打开烹煮界面", COLOR_MUTED);
            } else {
                for (ItemStack st : inputs) {
                    builder.gridItem(player, st);
                }
            }
        }
        return builder.build();
    }

    private static BlockHudSnapshot provideStove(Player player, StoveController stove) {
        BlockHudSnapshot.Builder builder = BlockHudSnapshot.builder(
                        BlockHudSnapshot.tr("block." + FarmersDelightIds.NAMESPACE + ".stove", "炉灶"))
                .accentColor(ACCENT_WARM)
                .subtitle(stove.isLit() ? "燃烧中" : "已熄灭");
        List<ItemStack> items = stove.snapshotItems();
        if (items.isEmpty()) {
            builder.line(stove.isLit() ? "空灶面 · 手持食材右键炙烤" : "打火石点燃", COLOR_MUTED);
        } else {
            float prog = stove.maxProgress();
            if (prog > 0f) {
                builder.bar("炙烤进度", prog, ACCENT_WARM, Math.round(prog * 100f) + "%");
            }
            for (ItemStack st : items) {
                builder.gridItem(player, st);
            }
        }
        return builder.build();
    }

    private static BlockHudSnapshot provideSkillet(Player player, SkilletController skillet) {
        BlockHudSnapshot.Builder builder = BlockHudSnapshot.builder(
                        BlockHudSnapshot.tr("block." + FarmersDelightIds.NAMESPACE + ".skillet", "煎锅"))
                .accentColor(ACCENT_WARM)
                .subtitle(skillet.isHeated() ? "加热中" : "未加热");
        ItemStack stored = skillet.stored();
        if (stored.isEmpty()) {
            builder.line("空锅 · 手持食材右键煎烤", COLOR_MUTED);
        } else {
            builder.item(player, stored);
            float prog = skillet.progress();
            if (prog > 0f) {
                builder.bar("煎烤进度", prog, ACCENT_WARM, Math.round(prog * 100f) + "%");
            }
        }
        return builder.build();
    }

    private static BlockHudSnapshot provideCuttingBoard(Player player, CuttingBoardController board) {
        BlockHudSnapshot.Builder builder = BlockHudSnapshot.builder(
                        BlockHudSnapshot.tr("block." + FarmersDelightIds.NAMESPACE + ".cutting_board", "砧板"))
                .accentColor(ACCENT_WARM);
        ItemStack stored = board.stored();
        if (stored.isEmpty()) {
            builder.line("空砧板 · 右键放置食材", COLOR_MUTED);
        } else {
            builder.item(player, stored);
            builder.line("手持菜刀/斧头等工具右键切配", COLOR_MUTED);
        }
        return builder.build();
    }
}
