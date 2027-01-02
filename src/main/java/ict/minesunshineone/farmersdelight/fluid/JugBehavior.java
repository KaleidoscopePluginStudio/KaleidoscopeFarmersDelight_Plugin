package ict.minesunshineone.farmersdelight.fluid;

import net.kaleidoscope.lib.block.BlockControllers;
import net.kaleidoscope.lib.plugin.AddonPlugin;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.behavior.EntityBlock;
import net.momirealms.craftengine.core.block.behavior.WorldlyContainerHolder;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelProxy;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.entity.Player;

public final class JugBehavior extends BukkitBlockBehavior implements EntityBlock, WorldlyContainerHolder {
    private final AddonPlugin plugin;
    private int controllerId;

    public JugBehavior(BlockDefinition block, AddonPlugin plugin) {
        super(block);
        this.plugin = plugin;
    }
    @Override public void initControllerId(int id) { controllerId = id; }
    @Override public BlockEntityController createBlockEntityController(BlockEntity entity) {
        return new JugController(entity, plugin);
    }
    @Override public Object getContainer(Object block, Object[] args) {
        var jug = BlockControllers.existing(LevelProxy.INSTANCE.getWorld(args[1]), LocationUtils.fromBlockPos(args[2]),
                JugController.class, controllerId);
        return jug == null ? null : jug.container();
    }
    @Override public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
        if (context.getPlayer() == null || context.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        Player actor = (Player) context.getPlayer().platformPlayer();
        var world = (World) context.getLevel().platformWorld();
        var pos = context.getClickedPos();
        if (!plugin.isEnabled() || !Bukkit.isOwnedByCurrentRegion(actor) || !BlockControllers.owned(world, pos)
                || actor.getGameMode() == GameMode.SPECTATOR || actor.getWorld() != world
                || !BukkitCraftEngine.instance().antiGriefProvider().test(actor, Flag.INTERACT, BlockControllers.location(world, pos))) {
            return InteractionResult.FAIL;
        }
        var jug = BlockControllers.interactive(world, pos, JugController.class);
        if (jug != null) jug.interact(actor);
        return InteractionResult.SUCCESS_AND_CANCEL;
    }
}
