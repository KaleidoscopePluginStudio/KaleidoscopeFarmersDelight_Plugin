package ict.minesunshineone.farmersdelight.block.behavior;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import net.kaleidoscope.lib.block.StructurePlacement;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.DirectionUtils;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.behavior.EntityBlock;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import net.momirealms.craftengine.proxy.minecraft.world.level.BlockGetterProxy;
import org.bukkit.Material;

/** A tray bridges open heat sources. A hanging pot keeps its handle when the heat changes. */
abstract class CookwareBehavior extends BukkitBlockBehavior implements EntityBlock {
    private final boolean pot;

    CookwareBehavior(BlockDefinition definition, boolean pot) {
        super(definition);
        this.pot = pot;
    }

    @Override
    public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
        var block = StructurePlacement.clicked(context).getBlock();
        Direction facing = context.getHorizontalDirection();
        state = state.with(state.<Boolean>getProperty("waterlogged"), block.getType() == Material.WATER)
                .with(state.<Direction>getProperty("facing"), pot ? facing.opposite() : facing);
        if (pot && (context.getClickedFace() == Direction.DOWN || FarmersDelightIds.isRopeOrChainAbove(block))) {
            return state.with(state.<String>getProperty("support"), "handle");
        }
        var below = LocationUtils.toBlockPos(context.getClickedPos().relative(Direction.DOWN));
        return withTray(state, BlockGetterProxy.INSTANCE.getBlockState(context.getLevel().minecraftWorld(), below));
    }

    @Override
    public Object updateShape(Object block, Object[] args) {
        if (DirectionUtils.fromNMSDirection(args[updateShape$direction]) != Direction.DOWN) return args[0];
        var state = BlockStateUtils.getNullableCustomBlockState(args[0]);
        if (state == null || state.isEmpty() || (pot && "handle".equals(state.get(state.<String>getProperty("support"))))) {
            return args[0];
        }
        return withTray(state, args[updateShape$neighborState]).customBlockState().minecraftState();
    }

    private ImmutableBlockState withTray(ImmutableBlockState state, Object below) {
        boolean tray = switch (BlockStateUtils.getBlockOwnerIdFromState(below).asString()) {
            case "minecraft:campfire", "minecraft:soul_campfire", "minecraft:fire", "minecraft:soul_fire", "minecraft:lava" -> true;
            default -> false;
        };
        return pot ? state.with(state.<String>getProperty("support"), tray ? "tray" : "none")
                : state.with(state.<Boolean>getProperty("support"), tray);
    }
}
