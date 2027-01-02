package ict.minesunshineone.farmersdelight.block.behavior;

import net.kaleidoscope.lib.block.BlockControllers;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Shared interaction guards for Farmer's Delight block behaviors. */
final class FdBehaviorGuards {
    private FdBehaviorGuards() { }

    record Interaction(Player player, World world, BlockPos pos, Location location) { }

    static boolean isMainHand(UseOnContext context) {
        return context.getPlayer() != null && context.getHand() == InteractionHand.MAIN_HAND;
    }

    static Interaction interact(Plugin plugin, UseOnContext context, Flag flag) {
        if (plugin != null && !plugin.isEnabled()) {
            return null;
        }
        Player player = (Player) context.getPlayer().platformPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR) {
            return null;
        }
        World world = (World) context.getLevel().platformWorld();
        BlockPos pos = context.getClickedPos();
        if (!Bukkit.isOwnedByCurrentRegion(player) || !BlockControllers.owned(world, pos)) {
            return null;
        }
        Location loc = BlockControllers.location(world, pos);
        if (!BukkitCraftEngine.instance().antiGriefProvider().test(player, flag, loc)) {
            return null;
        }
        return new Interaction(player, world, pos, loc);
    }

    static <C extends BlockEntityController> C controller(UseOnContext context, BlockPos pos, Class<C> type, int controllerId) {
        BlockEntity entity = context.getLevel().storageWorld().getBlockEntityAtIfLoaded(pos);
        return entity == null ? null : entity.controller.get(type, controllerId);
    }
}
