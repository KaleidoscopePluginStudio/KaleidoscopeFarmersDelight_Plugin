package ict.minesunshineone.farmersdelight.plugin;

import java.util.List;
import java.util.Map;
import java.util.Set;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.data.Lightable;
import org.bukkit.inventory.ItemStack;

/** Centralized IDs, tags, heat-source checks, and tool classification for Kaleidoscope Farmer's Delight. */
public final class FarmersDelightIds {
    public static final String NAMESPACE = "kaleidoscope_farmersdelight";
    private static final Key KITCHEN_KNIFE_TAG = Key.of("kaleidoscopecookery:kitchen_knife");

    // Workstations & storage
    public static final String STOVE = NAMESPACE + ":stove";
    public static final String COOKING_POT = NAMESPACE + ":cooking_pot";
    public static final String SKILLET = NAMESPACE + ":skillet";
    public static final String CUTTING_BOARD = NAMESPACE + ":cutting_board";
    public static final String WOODEN_BASKET = NAMESPACE + ":wooden_basket";
    public static final String BAMBOO_BASKET = NAMESPACE + ":bamboo_basket";

    // Soil & compost
    public static final String ORGANIC_COMPOST = NAMESPACE + ":organic_compost";
    public static final String RICH_SOIL = NAMESPACE + ":rich_soil";
    public static final String RICH_SOIL_FARMLAND = NAMESPACE + ":rich_soil_farmland";
    public static final String BROWN_MUSHROOM_COLONY = NAMESPACE + ":brown_mushroom_colony";
    public static final String RED_MUSHROOM_COLONY = NAMESPACE + ":red_mushroom_colony";

    // Crops
    public static final String CABBAGES = NAMESPACE + ":cabbages";
    public static final String ONIONS = NAMESPACE + ":onions";
    public static final String BUDDING_TOMATOES = NAMESPACE + ":budding_tomatoes";
    public static final String TOMATOES = NAMESPACE + ":tomatoes";
    public static final String TOMATOES_ON_ROPE = NAMESPACE + ":tomatoes_on_rope";
    public static final String RICE = NAMESPACE + ":rice";
    public static final String RICE_PANICLES = NAMESPACE + ":rice_panicles";

    // Building
    public static final String ROPE = NAMESPACE + ":rope";
    public static final String SAFETY_NET = NAMESPACE + ":safety_net";
    public static final String ROPE_FENCE = NAMESPACE + ":rope_fence";
    public static final String ROPE_FENCE_GATE = NAMESPACE + ":rope_fence_gate";
    public static final String RICE_BALE = NAMESPACE + ":rice_bale";
    public static final String STRAW_BALE = NAMESPACE + ":straw_bale";
    public static final String FULL_TATAMI_MAT = NAMESPACE + ":full_tatami_mat";

    // Effects
    public static final String NOURISHMENT = NAMESPACE + ":nourishment";
    public static final String COMFORT = NAMESPACE + ":comfort";

    // Items
    public static final String STRAW = NAMESPACE + ":straw";
    public static final String ROTTEN_TOMATO = NAMESPACE + ":rotten_tomato";
    public static final String MILK_BOTTLE = NAMESPACE + ":milk_bottle";
    public static final String HOT_COCOA = NAMESPACE + ":hot_cocoa";
    public static final String MELON_JUICE = NAMESPACE + ":melon_juice";
    public static final String MELON_POPSICLE = NAMESPACE + ":melon_popsicle";
    public static final String DOG_FOOD = NAMESPACE + ":dog_food";
    public static final String HORSE_FEED = NAMESPACE + ":horse_feed";

    public static final List<String> KNIVES = List.of(
            NAMESPACE + ":flint_knife",
            NAMESPACE + ":iron_knife",
            NAMESPACE + ":golden_knife",
            NAMESPACE + ":diamond_knife",
            NAMESPACE + ":netherite_knife"
    );

    public static final Set<String> KNIFE_SET = Set.copyOf(KNIVES);

    public static final Map<String, String> KNIFE_REPAIR_MATERIALS = Map.of(
            NAMESPACE + ":flint_knife", "minecraft:flint",
            NAMESPACE + ":iron_knife", "minecraft:iron_ingot",
            NAMESPACE + ":golden_knife", "minecraft:gold_ingot",
            NAMESPACE + ":diamond_knife", "minecraft:diamond",
            NAMESPACE + ":netherite_knife", "minecraft:netherite_ingot"
    );

    public static final List<String> CABINETS = List.of(
            NAMESPACE + ":oak_cabinet",
            NAMESPACE + ":spruce_cabinet",
            NAMESPACE + ":birch_cabinet",
            NAMESPACE + ":jungle_cabinet",
            NAMESPACE + ":acacia_cabinet",
            NAMESPACE + ":dark_oak_cabinet",
            NAMESPACE + ":mangrove_cabinet",
            NAMESPACE + ":cherry_cabinet",
            NAMESPACE + ":bamboo_cabinet",
            NAMESPACE + ":crimson_cabinet",
            NAMESPACE + ":warped_cabinet"
    );

    public static final List<String> PIES = List.of(
            NAMESPACE + ":apple_pie",
            NAMESPACE + ":sweet_berry_cheesecake",
            NAMESPACE + ":chocolate_pie",
            NAMESPACE + ":pumpkin_pie"
    );

    public static final List<String> FEASTS = List.of(
            NAMESPACE + ":roast_chicken_block",
            NAMESPACE + ":stuffed_pumpkin_block",
            NAMESPACE + ":honey_glazed_ham_block",
            NAMESPACE + ":shepherds_pie_block",
            NAMESPACE + ":gleaming_salad_block",
            NAMESPACE + ":rice_roll_medley_block"
    );

    private FarmersDelightIds() { }

    public static boolean isFdKnife(ItemStack stack) {
        return stack != null && !stack.isEmpty() && KNIFE_SET.contains(Items.id(stack));
    }

    public static boolean isAnyKnife(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        String id = Items.id(stack);
        if (KNIFE_SET.contains(id)) {
            return true;
        }
        try {
            var knives = net.kaleidoscope.cookery.api.KaleidoscopeCookeryAPI.choppingBoardKnives();
            if (knives.isRegistered("craftengine:" + id) || knives.isRegistered(id)) {
                return true;
            }
            return net.kaleidoscope.cookery.api.KaleidoscopeCookeryAPI.itemTags()
                    .matchesId(KITCHEN_KNIFE_TAG, Key.of(id));
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean matchesToolKind(ItemStack stack, String toolKind) {
        if (stack == null || stack.isEmpty() || toolKind == null) {
            return false;
        }
        Material mat = stack.getType();
        return switch (toolKind) {
            case "knife" -> isAnyKnife(stack);
            case "axe" -> Tag.ITEMS_AXES.isTagged(mat);
            case "pickaxe" -> Tag.ITEMS_PICKAXES.isTagged(mat);
            case "shovel" -> Tag.ITEMS_SHOVELS.isTagged(mat);
            case "hoe" -> Tag.ITEMS_HOES.isTagged(mat);
            case "shears" -> mat == Material.SHEARS;
            default -> Items.id(stack).equals(toolKind);
        };
    }

    /** Returns true if the block directly provides heat (FD Stove, Cookery Stove, Campfire, Fire, Magma, Lava, lit Furnace/Smoker). */
    public static boolean isHeatSource(Block block) {
        if (block == null) {
            return false;
        }
        Material type = block.getType();
        if (type.isAir()) {
            return false;
        }
        if (type == Material.FIRE || type == Material.SOUL_FIRE || type == Material.MAGMA_BLOCK || type == Material.LAVA) {
            return true;
        }
        if (type == Material.CAMPFIRE || type == Material.SOUL_CAMPFIRE
                || type == Material.FURNACE || type == Material.SMOKER || type == Material.BLAST_FURNACE) {
            return block.getBlockData() instanceof Lightable lightable && lightable.isLit();
        }
        ImmutableBlockState ce = CraftEngineBlocks.getCustomBlockState(block);
        if (ce != null && !ce.isEmpty()) {
            String id = ce.owner().value().id().asString();
            if (STOVE.equals(id) || id.endsWith(":stove") || id.endsWith("_stove")) {
                var lit = ce.<Boolean>getProperty("lit");
                return lit != null && Boolean.TRUE.equals(ce.get(lit));
            }
        }
        return false;
    }

    /** Checks heat directly underneath, or one block lower if a heat-conducting block (like a tray/trapdoor) sits between. */
    public static boolean isHeated(Block block) {
        if (block == null) {
            return false;
        }
        Block below = block.getRelative(0, -1, 0);
        if (isHeatSource(below)) {
            return true;
        }
        Material belowType = below.getType();
        if (belowType == Material.IRON_TRAPDOOR || belowType == Material.IRON_BARS
                || belowType == Material.HOPPER || belowType == Material.CAULDRON) {
            return isHeatSource(below.getRelative(0, -1, 0));
        }
        return false;
    }

    public static boolean isCampfireBelow(Block block) {
        if (block == null) {
            return false;
        }
        Material below = block.getRelative(0, -1, 0).getType();
        return below == Material.CAMPFIRE || below == Material.SOUL_CAMPFIRE;
    }

    public static boolean isRopeOrChainAbove(Block block) {
        if (block == null) {
            return false;
        }
        Block above = block.getRelative(0, 1, 0);
        String matName = above.getType().name();
        if ("CHAIN".equals(matName) || "IRON_CHAIN".equals(matName) || matName.endsWith("_CHAIN")) {
            return true;
        }
        ImmutableBlockState ce = CraftEngineBlocks.getCustomBlockState(above);
        return ce != null && !ce.isEmpty() && ROPE.equals(ce.owner().value().id().asString());
    }
}
