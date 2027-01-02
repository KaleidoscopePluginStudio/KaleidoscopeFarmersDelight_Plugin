package ict.minesunshineone.farmersdelight.item;

import ict.minesunshineone.farmersdelight.block.entity.CampfireCookingHelper;
import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.progress.FarmProgress;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kaleidoscope.lib.block.BlockControllers;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.plugin.AddonPlugin;
import net.kaleidoscope.lib.recipe.CraftingPolicy;
import net.kaleidoscope.lib.recipe.ItemPolicy;
import net.kaleidoscope.lib.scheduler.SafeScheduler;
import net.kaleidoscope.lib.util.PreparedPlayerOutput;
import net.kyori.adventure.text.Component;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/** Air-use starts one serving. No input is moved until both hands and the heat source are revalidated. */
public final class HandCooking implements Listener {
    private final AddonPlugin owner;
    private final Set<UUID> active = ConcurrentHashMap.newKeySet();
    public HandCooking(AddonPlugin owner) { this.owner = owner; }

    static int ticks(int time, int fire) {
        return Math.max(60, (time / 20 * (4 - Math.clamp(fire, 0, 2)) / 20) * 20);
    }
    private static boolean heated(Player player) {
        if (player.isInWater()) return false;
        if (player.getFireTicks() > 0) return true;
        var origin = player.getLocation();
        var world = origin.getWorld();
        int px = origin.getBlockX(), py = origin.getBlockY(), pz = origin.getBlockZ();
        int minY = Math.max(world.getMinHeight(), py - 1), maxY = Math.min(world.getMaxHeight() - 1, py + 1);
        for (int x = px - 1; x <= px + 1; x++) for (int z = pz - 1; z <= pz + 1; z++) {
            if (!BlockControllers.ownedChunk(world, x >> 4, z >> 4)) continue;
            for (int y = minY; y <= maxY; y++) if (FarmersDelightIds.isHeatSource(world.getBlockAt(x, y, z))) return true;
        }
        return false;
    }
    @EventHandler(priority = EventPriority.HIGH)
    public void use(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR || event.getHand() != EquipmentSlot.HAND
                || event.useItemInHand() == Event.Result.DENY || event.getItem() == null) return;
        Player player = event.getPlayer();
        if (!Bukkit.isOwnedByCurrentRegion(player) || player.getGameMode() == GameMode.SPECTATOR
                || CraftEngine.instance().isReloading() || !ItemPolicy.usable(event.getItem())) return;
        String id = Items.id(event.getItem());
        boolean pan = id.equals(FarmersDelightIds.SKILLET);
        if (!pan && !id.equals(FarmersDelightIds.NAMESPACE + ":meat_skewer")
                && !id.equals(FarmersDelightIds.NAMESPACE + ":vegetable_skewer")) return;
        if (active.contains(player.getUniqueId())) { event.setCancelled(true); return; }
        var main = player.getInventory().getItemInMainHand().clone();
        var off = player.getInventory().getItemInOffHand().clone();
        var source = pan ? off : main;
        if (source.isEmpty() || !ItemPolicy.usable(source) || !heated(player)) return;
        var original = Items.create(Items.id(source), 1);
        if (original == null || !original.isSimilar(source)) return;
        var match = CampfireCookingHelper.find(source);
        if (match == null || !CraftingPolicy.allowedResult(Items.id(match.result()))) return;
        event.setCancelled(true);
        UUID uuid = player.getUniqueId();
        if (!active.add(uuid)) return;
        int total = ticks(match.cookTicks(), pan ? main.getEnchantmentLevel(Enchantment.FIRE_ASPECT) : 0);
        long generation = owner.contentGeneration();
        var mode = player.getGameMode();
        int slot = player.getInventory().getHeldItemSlot();
        int[] elapsed = {0};
        var scheduled = SafeScheduler.runEntityAtFixedRate(owner, player, task -> {
            boolean keep = false;
            try {
                if (player.isDead() || !player.isOnline() || player.getGameMode() != mode || CraftEngine.instance().isReloading()
                        || generation != owner.contentGeneration() || player.getInventory().getHeldItemSlot() != slot
                        || !player.getInventory().getItemInMainHand().equals(main)
                        || !player.getInventory().getItemInOffHand().equals(off) || !heated(player)) return;
                elapsed[0] += 5;
                if (elapsed[0] < total) {
                    player.sendActionBar(Component.text("炙烤中  " + elapsed[0] * 100 / total + "%"));
                    keep = true;
                    return;
                }
                var left = mode == GameMode.CREATIVE ? source : source.asQuantity(source.getAmount() - 1);
                if (PreparedPlayerOutput.replaceHands(player, main, off, pan ? main : left, pan ? left : off,
                        List.of(match.result()), owner, () -> heated(player) && ItemPolicy.usable(id)
                                && CraftingPolicy.allowedResult(Items.id(match.result())), () -> true)) {
                    player.playSound(player.getLocation(), "minecraft:block.fire.extinguish", .5f, 1.3f);
                    if (pan) FarmProgress.award(player, "use_skillet");
                }
            } finally {
                if (!keep) { active.remove(uuid); task.cancel(); }
            }
        }, () -> active.remove(uuid), 5, 5);
        if (scheduled == null) active.remove(uuid);
    }
}
