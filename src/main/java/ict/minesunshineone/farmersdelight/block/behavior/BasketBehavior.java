package ict.minesunshineone.farmersdelight.block.behavior;

import ict.minesunshineone.farmersdelight.block.entity.BasketController;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.behavior.EntityBlock;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.Material;
import org.bukkit.World;

/** CraftEngine behavior for Wooden & Bamboo Baskets (6-direction placement + storage GUI). */
public final class BasketBehavior extends BukkitBlockBehavior implements EntityBlock {
    private final KaleidoscopeFarmersDelightPlugin plugin;
    private int controllerId;

    public BasketBehavior(BlockDefinition definition, KaleidoscopeFarmersDelightPlugin plugin) {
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
            next = next.with(facing, context.getNearestLookingDirection().opposite());
        }
        return next;
    }

    @Override
    public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
        if (!this.plugin.isEnabled() || !FdBehaviorGuards.isMainHand(context)) {
            return InteractionResult.PASS;
        }
        var hit = FdBehaviorGuards.interact(this.plugin, context, Flag.INTERACT);
        if (hit == null) return InteractionResult.FAIL;
        BasketController controller = FdBehaviorGuards.controller(context, hit.pos(), BasketController.class, this.controllerId);
        return controller != null && controller.open(hit.player())
                ? InteractionResult.SUCCESS_AND_CANCEL : InteractionResult.FAIL;
    }

    @Override
    public BlockEntityController createBlockEntityController(BlockEntity entity) {
        return new BasketController(entity, this.plugin);
    }

    @Override
    public void initControllerId(int id) {
        this.controllerId = id;
    }
}
