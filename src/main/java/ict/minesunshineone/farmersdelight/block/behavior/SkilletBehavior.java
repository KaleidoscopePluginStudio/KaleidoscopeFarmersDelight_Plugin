package ict.minesunshineone.farmersdelight.block.behavior;

import ict.minesunshineone.farmersdelight.block.entity.SkilletController;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

/** CraftEngine behavior for placed Skillet block. */
public final class SkilletBehavior extends CookwareBehavior {
    private final KaleidoscopeFarmersDelightPlugin plugin;
    private int controllerId;

    public SkilletBehavior(BlockDefinition definition, KaleidoscopeFarmersDelightPlugin plugin) {
        super(definition, false);
        this.plugin = plugin;
    }

    @Override
    public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
        if (!this.plugin.isEnabled() || context.getPlayer() == null || context.getHand() != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        Player player = (Player) context.getPlayer().platformPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR) return InteractionResult.FAIL;
        World world = (World) context.getLevel().platformWorld();
        BlockPos pos = context.getClickedPos();
        Location loc = new Location(world, pos.x(), pos.y(), pos.z());
        if (!Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(loc)
                || !BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.INTERACT, loc)) {
            return InteractionResult.FAIL;
        }
        BlockEntity entity = context.getLevel().storageWorld().getBlockEntityAtIfLoaded(pos);
        if (entity == null) return InteractionResult.PASS;
        SkilletController controller = entity.controller.get(SkilletController.class, this.controllerId);
        return controller != null && controller.interact(player)
                ? InteractionResult.SUCCESS_AND_CANCEL : InteractionResult.PASS;
    }

    @Override
    public BlockEntityController createBlockEntityController(BlockEntity entity) {
        return new SkilletController(entity, this.plugin);
    }

    @Override
    public void initControllerId(int id) {
        this.controllerId = id;
    }
}
