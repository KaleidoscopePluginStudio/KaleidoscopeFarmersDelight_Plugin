package ict.minesunshineone.farmersdelight.progress;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.scheduler.SafeScheduler;
import net.momirealms.craftengine.bukkit.api.event.CustomBlockPlaceEvent;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/** Vanilla owns progress/XP. Only custom criteria need server-side callbacks. */
public final class FarmProgress implements Listener {
    private static final String NS = FarmersDelightIds.NAMESPACE;
    private static final java.util.regex.Pattern DISCOVERY = java.util.regex.Pattern.compile("[a-z0-9_]{1,64}");
    private static final Set<String> MEALS = Set.of(
            "bacon_and_eggs", "baked_cod_stew", "beef_stew", "bone_broth",
            "chicken_soup", "cooked_rice", "fish_stew", "fried_rice",
            "gleaming_salad", "grilled_salmon", "honey_glazed_ham", "mixed_salad",
            "mushroom_rice", "noodle_soup", "onion_soup", "pasta_with_meatballs",
            "pasta_with_mutton_chop", "pumpkin_soup", "ratatouille", "roast_chicken",
            "roasted_mutton_chops", "shepherds_pie", "squid_ink_pasta", "steak_and_potatoes",
            "stuffed_pumpkin", "vegetable_noodles", "vegetable_soup");
    private static final Map<String, String> CROPS = Map.ofEntries(
            Map.entry("beetroots", "beetroot"),
            Map.entry("brown_mushroom", "brown_mushroom"),
            Map.entry("carrots", "carrot"),
            Map.entry("chorus_flower", "chorus_flower"),
            Map.entry("cocoa", "cocoa"),
            Map.entry("cave_vines", "glow_berries"),
            Map.entry("kelp", "kelp"),
            Map.entry("melon_stem", "melon"),
            Map.entry("nether_wart", "nether_wart"),
            Map.entry("potatoes", "potato"),
            Map.entry("pumpkin_stem", "pumpkin"),
            Map.entry("red_mushroom", "red_mushroom"),
            Map.entry("sugar_cane", "sugar_cane"),
            Map.entry("sweet_berry_bush", "sweet_berries"),
            Map.entry("wheat", "wheat"));
    private static final NamespacedKey JOURNAL = new NamespacedKey(NS, "recipe_discoveries");
    private static final ConcurrentHashMap<String, NamespacedKey> ADVANCEMENT_KEYS = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Set<String>> discoveredCache = new ConcurrentHashMap<>();
    private final KaleidoscopeFarmersDelightPlugin plugin;
    public FarmProgress(KaleidoscopeFarmersDelightPlugin plugin) { this.plugin = plugin; }

    public static void award(Player player, String path) { award(player, path, "event"); }
    private static void award(Player player, String path, String criterion) {
        if (!Bukkit.isOwnedByCurrentRegion(player) || !player.isOnline()) return;
        var key = ADVANCEMENT_KEYS.computeIfAbsent(path, p -> new NamespacedKey(NS, "main/" + p));
        var advancement = Bukkit.getAdvancement(key);
        if (advancement == null) return;
        var progress = player.getAdvancementProgress(advancement);
        if (!progress.isDone() && progress.getRemainingCriteria().contains(criterion)) progress.awardCriteria(criterion);
    }

    public enum Counter {
        CUTS("cuts"), SERVINGS("servings"), MEALS("meals"), TRANSFERS("transfers");
        private final NamespacedKey key;
        Counter(String id) { key = new NamespacedKey(NS, "stat_" + id); }
        public long value(Player player) {
            return player.getPersistentDataContainer().getOrDefault(key, PersistentDataType.LONG, 0L);
        }
        public void increment(Player player) {
            long before = value(player);
            if (before < Long.MAX_VALUE) player.getPersistentDataContainer().set(key, PersistentDataType.LONG, before + 1);
        }
    }
    public static void report(Player player) {
        player.sendMessage("农夫乐事 · 切配 " + Counter.CUTS.value(player) + " 次 · 厨锅直盛 " + Counter.SERVINGS.value(player)
                + " 份 · 品尝大厨菜肴 " + Counter.MEALS.value(player) + " 次 · 手动存取 " + Counter.TRANSFERS.value(player) + " 次");
    }
    @EventHandler(priority = EventPriority.MONITOR)
    public void join(PlayerJoinEvent event) {
        var player = event.getPlayer();
        SafeScheduler.runEntity(plugin, player, () -> {
            for (ItemStack item : player.getInventory().getContents()) inventory(player, item);
        });
    }
    @EventHandler(priority = EventPriority.MONITOR)
    public void quit(PlayerQuitEvent event) {
        discoveredCache.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void changed(PlayerInventorySlotChangeEvent event) {
        ItemStack next = event.getNewItemStack();
        if (next.isEmpty()) return;
        ItemStack prev = event.getOldItemStack();
        if (!prev.isEmpty() && prev.getType() == next.getType() && Items.key(prev).equals(Items.key(next))) return;
        inventory(event.getPlayer(), next);
    }

    private Set<String> discoveredFor(Player player) {
        return discoveredCache.computeIfAbsent(player.getUniqueId(), ignored -> {
            String known = player.getPersistentDataContainer().getOrDefault(JOURNAL, PersistentDataType.STRING, ",");
            Set<String> set = ConcurrentHashMap.newKeySet();
            for (String part : known.split(",")) {
                if (!part.isEmpty()) set.add(part);
            }
            return set;
        });
    }

    private void inventory(Player player, ItemStack item) {
        if (item == null || item.isEmpty() || !Bukkit.isOwnedByCurrentRegion(player)
                || CraftEngine.instance().isReloading()) return;
        var key = Items.key(item);
        if (!NS.equals(key.namespace())) return;
        String value = key.value();
        // Keep a finite set of discovered dish IDs, not item metadata or unbounded event history.
        Set<String> known = discoveredFor(player);
        if (known.add(value)) {
            var pdc = player.getPersistentDataContainer();
            String before = pdc.getOrDefault(JOURNAL, PersistentDataType.STRING, ",");
            if (before.length() + value.length() < 16384 && !before.contains("," + value + ",")
                    && DISCOVERY.matcher(value).matches()) {
                pdc.set(JOURNAL, PersistentDataType.STRING, before + value + ",");
            }
        }
        String path = switch (value) {
            case "cabbage_seeds", "onion", "rice", "tomato_seeds" -> "get_fd_seed";
            case "ham", "smoked_ham" -> "get_ham";
            case "brown_mushroom_colony", "red_mushroom_colony" -> "get_mushroom_colony";
            case "rich_soil" -> "get_rich_soil";
            case "straw" -> "harvest_straw";
            default -> FarmersDelightIds.KNIFE_SET.contains(key.asString()) ? "craft_knife" : null;
        };
        if (path != null) award(player, path);
        if (value.equals("netherite_knife")) award(player, "obtain_netherite_knife");
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void vanilla(org.bukkit.event.block.BlockPlaceEvent event) {
        if (!event.canBuild()) return;
        String block = event.getBlockPlaced().getType().getKey().getKey();
        if (block.equals("campfire") || block.equals("soul_campfire")) award(event.getPlayer(), "place_campfire");
        String crop = CROPS.get(block);
        if (crop != null) award(event.getPlayer(), "plant_all_crops", crop);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void placed(CustomBlockPlaceEvent event) {
        var id = event.customBlock().id();
        if (!NS.equals(id.namespace())) return;
        var player = event.player();
        if (FarmersDelightIds.FEAST_SET.contains(id.asString())) award(player, "place_feast");
        switch (id.value()) {
            case "skillet", "organic_compost", "cooking_pot" -> award(player, "place_" + id.value());
            case "rice" -> { award(player, "plant_rice"); award(player, "plant_all_crops", "rice"); }
            case "cabbages" -> award(player, "plant_all_crops", "cabbage");
            case "onions" -> award(player, "plant_all_crops", "onion");
            case "budding_tomatoes" -> award(player, "plant_all_crops", "tomato");
        }
    }
    public static void journal(KaleidoscopeFarmersDelightPlugin plugin, Player player) {
        String known = player.getPersistentDataContainer().getOrDefault(JOURNAL, PersistentDataType.STRING, ",");
        var unlocked = new java.util.HashSet<>(java.util.Arrays.asList(known.split(",")));
        var entries = plugin.guideStations().stream()
                .filter(station -> !station.id().equals("jug"))
                .flatMap(station -> station.snapshot().stream())
                .filter(recipe -> recipe.result().itemId().startsWith(NS + ":")
                        && unlocked.contains(recipe.result().itemId().substring(NS.length() + 1)))
                .filter(recipe -> net.kaleidoscope.lib.recipe.CraftingPolicy.allowed(recipe.id(), recipe.result().itemId()))
                .toList();
        if (entries.isEmpty()) player.sendMessage("收集农夫乐事的成品后，对应配方会记入手册。");
        else net.kaleidoscope.lib.recipe.RecipeHub.openStandaloneList(player, "已发现的农夫食谱", entries);
    }
    public void consumed(Player player, String item) {
        if (item.startsWith(NS + ":")) {
            String path = item.substring(NS.length() + 1);
            if (MEALS.contains(path)) { Counter.MEALS.increment(player); award(player, "master_chef", path); }
        }
        if (plugin.effects().has(player, FarmersDelightIds.NOURISHMENT)) award(player, "eat_nourishing_food");
    }
}
