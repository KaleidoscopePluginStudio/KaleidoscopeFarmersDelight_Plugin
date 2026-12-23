package ict.minesunshineone.farmersdelight.block;

import java.util.List;
import java.util.Map;
import java.util.Set;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.api.event.FurnitureInteractEvent;
import net.momirealms.craftengine.bukkit.item.behavior.FurnitureItemBehavior;
import net.momirealms.craftengine.core.entity.furniture.AlignmentRule;
import net.momirealms.craftengine.core.entity.furniture.RotationRule;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.item.behavior.FurnitureItem;
import net.momirealms.craftengine.core.item.behavior.ItemBehavior;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.util.LazyReference;
import net.momirealms.craftengine.core.world.BlockHitResult;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.core.world.Vec3d;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;

/** Vanilla sign placement order, with CE retaining protection, events, furniture ownership and consumption. */
public final class CanvasSignItemBehavior extends ItemBehavior implements FurnitureItem {
    private final Key id;
    private final CanvasSignSupports signs;
    private final boolean hanging;
    private final Placement normal, centered;

    private static final class Placement extends FurnitureItemBehavior {
        Placement(Key id, RotationRule rotation) {
            super(id, Map.of("ground", new Rule(AlignmentRule.CENTER, RotationRule.SIXTEEN),
                    "ceiling", new Rule(AlignmentRule.CENTER, rotation)), true, false, List.of(),
                    LazyReference.oneTime(Set::of), true);
        }
    }

    public CanvasSignItemBehavior(Key id, CanvasSignSupports signs) {
        this.signs = signs;
        this.id = id;
        hanging = id.value().endsWith("hanging_canvas_sign");
        normal = new Placement(id, RotationRule.FOUR);
        centered = hanging ? new Placement(id, RotationRule.SIXTEEN) : normal;
    }

    @Override public Key furniture() { return id; }

    private static boolean accessible(World world, BlockPos pos) {
        return pos.y() >= world.getMinHeight() && pos.y() < world.getMaxHeight()
                && world.isChunkLoaded(pos.x() >> 4, pos.z() >> 4)
                && Bukkit.isOwnedByCurrentRegion(world, pos.x() >> 4, pos.z() >> 4);
    }

    // CE furniture has no backing block: explicitly route clicks on the underside and beam ends.
    static boolean extend(FurnitureInteractEvent event) {
        var parent = event.furniture();
        if (!parent.id().value().endsWith("hanging_canvas_sign")) return false;
        var player = BukkitAdaptor.adapt(event.player());
        if (player == null) return false;
        var held = player.getItemInHand(event.hand());
        var item = held.getBehavior().map(b -> b.getFirst(CanvasSignItemBehavior.class)).orElse(null);
        if (item == null || !item.hanging) return false;
        var cell = CanvasSignSupports.cell(parent);
        var hit = event.interactionPoint();
        Direction face;
        if (Math.abs(hit.getY() - cell.getY()) < .015) {
            face = Direction.DOWN;
        } else if (parent.currentVariant().name().equals("wall")) {
            boolean alongX = CanvasSignSupports.facing(parent.location().getYaw()).getModX() == 0;
            double end = alongX ? hit.getX() - cell.getX() - .5 : hit.getZ() - cell.getZ() - .5;
            if (Math.abs(end) < .42) return false;
            face = alongX ? (end > 0 ? Direction.EAST : Direction.WEST) : (end > 0 ? Direction.SOUTH : Direction.NORTH);
        } else return false;
        var source = new BlockPos(cell.getX(), cell.getY(), cell.getZ());
        var target = source.relative(face);
        var world = cell.getWorld();
        if (!accessible(world, target)) return true;
        var block = world.getBlockAt(target.x(), target.y(), target.z());
        if (face != Direction.DOWN && !item.signs.beamSupport(block, face(face.opposite()), false)) return true;
        if (!block.isReplaceable() || item.signs.at(block) != null || !world.getWorldBorder().isInside(block.getLocation())) return true;
        var result = new BlockHitResult(new Vec3d(hit.getX(), hit.getY(), hit.getZ()), face, source, false);
        var context = new UseOnContext(player, event.hand(), held, result);
        if (face == Direction.DOWN) {
            boolean center = item.signs.centerChain(cell, player.yRot(), context.isSecondaryUseActive());
            place(context, target, face, 1, center ? item.centered : item.normal);
        } else {
            for (var look : Direction.orderedByNearest(player)) {
                if (look.axis() == Direction.Axis.Y || look.axis() == face.axis()) continue;
                place(context, target, look.opposite(), .5, item.normal);
                break;
            }
        }
        return true;
    }

    @Override public InteractionResult useOnBlock(UseOnContext context) {
        var player = context.getPlayer();
        World world = (World) context.getLevel().platformWorld();
        if (player == null || !accessible(world, context.getClickedPos())) return InteractionResult.FAIL;
        var placement = new BlockPlaceContext(context);
        BlockPos cell = placement.getClickedPos();
        if (!accessible(world, cell) || !placement.canPlace()) return InteractionResult.FAIL;
        Block target = world.getBlockAt(cell.x(), cell.y(), cell.z());
        if (signs.at(target) != null || !world.getWorldBorder().isInside(target.getLocation())) return InteractionResult.FAIL;
        Direction[] order = placement.getNearestLookingDirections();
        Direction vertical = hanging ? Direction.UP : Direction.DOWN;
        boolean triedWall = false;
        for (Direction towards : order) {
            if (towards == vertical.opposite()) continue;
            if (towards == vertical) {
                if (!accessible(world, cell.relative(vertical))) continue;
                Block support = target.getRelative(hanging ? BlockFace.UP : BlockFace.DOWN);
                if (!hanging && support.isSolid()) return place(context, cell, Direction.UP, 0, normal);
                if (hanging && support.getBlockData().isFaceSturdy(BlockFace.DOWN, BlockSupport.CENTER)) {
                    boolean attached = signs.centerChain(support, player.yRot(), context.isSecondaryUseActive());
                    return place(context, cell, Direction.DOWN, 1, attached ? centered : normal);
                }
                continue;
            }
            if (triedWall) continue;
            triedWall = true;
            // The beam of a wall hanging sign runs INTO its support, not along the wall.
            for (Direction look : order) {
                if (look.axis() == Direction.Axis.Y) continue;
                if (!hanging) {
                    if (accessible(world, cell.relative(look)) && target.getRelative(face(look)).isSolid())
                        return place(context, cell, look.opposite(), .5, normal);
                } else if (look.axis() != context.getClickedFace().axis()) {
                    for (Direction side : order) {
                        if (side.axis() == Direction.Axis.Y || side.axis() == look.axis()
                                || !accessible(world, cell.relative(side))) continue;
                        if (signs.beamSupport(target, face(side), false))
                            return place(context, cell, look.opposite(), .5, normal);
                    }
                }
            }
        }
        return InteractionResult.FAIL;
    }

    private static BlockFace face(Direction direction) { return BlockFace.valueOf(direction.name()); }

    private static InteractionResult place(UseOnContext context, BlockPos cell, Direction face, double height, Placement placement) {
        var point = new Vec3d(cell.x() + .5, cell.y() + height, cell.z() + .5);
        var hit = new BlockHitResult(point, face, context.getClickedPos(), context.isInside());
        return placement.place(new UseOnContext(context.getLevel(), context.getPlayer(), context.getHand(), context.getItem(), hit));
    }
}
