package ict.minesunshineone.farmersdelight.block.behavior;

import ict.minesunshineone.farmersdelight.block.entity.SkilletController;
import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import net.momirealms.craftengine.core.util.Direction;
import org.bukkit.Material;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.behavior.EntityBlock;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

/** CraftEngine behavior for placed Skillet block. */
public final class SkilletBehavior extends BukkitBlockBehavior implements EntityBlock {
    private final KaleidoscopeFarmersDelightPlugin plugin;
    private int controllerId;

    public SkilletBehavior(BlockDefinition definition, KaleidoscopeFarmersDelightPlugin plugin) {
        super(definition);
        this.plugin = plugin;
    }

    @Override
    public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
        ImmutableBlockState next = state;
        var waterlogged = next.<Boolean>getProperty("waterlogged");
        if (waterlogged != null) {
            World world = (World) context.getLevel().platformWorld();
            BlockPos pos = context.getClickedPos();
            next = next.with(waterlogged, world.getBlockAt(pos.x(), pos.y(), pos.z()).getType() == Material.WATER);
        }
        var facing = next.<Direction>getProperty("facing");
        if (facing != null) {
            next = next.with(facing, context.getHorizontalDirection().opposite());
        }
        var support = next.<Boolean>getProperty("support");
        if (support != null) {
            World world = (World) context.getLevel().platformWorld();
            BlockPos pos = context.getClickedPos();
            boolean overCampfire = FarmersDelightIds.isCampfireBelow(world.getBlockAt(pos.x(), pos.y(), pos.z()));
            next = next.with(support, overCampfire);
        }
        return next;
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
