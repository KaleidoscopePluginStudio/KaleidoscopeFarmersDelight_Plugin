package ict.minesunshineone.farmersdelight.fluid;

import net.kaleidoscope.lib.block.BlockControllers;
import net.kaleidoscope.lib.plugin.AddonPlugin;
import net.kaleidoscope.lib.scheduler.SafeScheduler;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;

public final class JugEvents implements Listener {
    private final AddonPlugin owner;
    public JugEvents(AddonPlugin owner) { this.owner = owner; }
    private static JugController jug(Block block) {
        return BlockControllers.existing(block.getWorld(),
                new net.momirealms.craftengine.core.world.BlockPos(block.getX(), block.getY(), block.getZ()), JugController.class);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (event.isDropItems() && event.getPlayer().getGameMode() != GameMode.CREATIVE) return;
        var jug = jug(event.getBlock());
        if (jug == null) return;
        jug.suppress(true);
        SafeScheduler.runRegion(owner, event.getBlock().getLocation(), () -> jug.suppress(false));
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onEmpty(PlayerBucketEmptyEvent event) {
        if (!event.getPlayer().isSneaking() && jug(event.getBlockClicked()) != null) event.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onFill(PlayerBucketFillEvent event) {
        if (!event.getPlayer().isSneaking() && jug(event.getBlockClicked()) != null) event.setCancelled(true);
    }
}
