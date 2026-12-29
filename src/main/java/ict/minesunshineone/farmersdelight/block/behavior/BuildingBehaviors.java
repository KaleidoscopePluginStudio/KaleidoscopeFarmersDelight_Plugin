package ict.minesunshineone.farmersdelight.block.behavior;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import java.util.function.Function;
import net.kaleidoscope.lib.block.FixedBlockShape;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.block.behavior.FenceBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.DirectionUtils;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.UpdateFlags;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.level.BlockGetterProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelWriterProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.BlocksProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.SupportTypeProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.state.BlockBehaviourProxy;
import net.momirealms.craftengine.proxy.minecraft.world.phys.AABBProxy;
import net.momirealms.craftengine.proxy.minecraft.world.phys.shapes.ShapesProxy;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Bell;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** Building & utility block behaviors: Rope, Safety Net, Rope Fence Gate, Bales, Full Tatami Mat, and Lit Stove step damage. */
public final class BuildingBehaviors {
    private BuildingBehaviors() { }

    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private static Object box(int x, int y, int z, int endX, int endY, int endZ) {
        return ShapesProxy.INSTANCE.create(AABBProxy.INSTANCE.newInstance(x / 16d, y / 16d, z / 16d,
                endX / 16d, endY / 16d, endZ / 16d));
    }

    private static String id(ImmutableBlockState state) {
        return state == null || state.isEmpty() ? "" : state.owner().value().id().asString();
    }

    private static boolean rope(Block block) {
        return FarmersDelightIds.ROPE.equals(id(CraftEngineBlocks.getCustomBlockState(block)));
    }

    public static final class ConnectedShape extends FixedBlockShape {
        private final Object[] outlines = new Object[16];
        private final Object[] collisions = new Object[16];

        public ConnectedShape(boolean fence) {
            super(fence ? FarmersDelightIds.ROPE_FENCE : FarmersDelightIds.ROPE, new double[][]{{7, 0, 7, 9, 1, 9}});
            for (int mask = 0; mask < 16; mask++) {
                outlines[mask] = shape(mask, 16);
                collisions[mask] = fence ? shape(mask, 24) : ShapesProxy.INSTANCE.empty();
            }
        }

        private static Object shape(int mask, int height) {
            Object result = box(7, 0, 7, 9, height, 9);
            for (int i = 0; i < 4; i++) {
                if ((mask & (1 << i)) == 0) continue;
                Direction side = SIDES[i];
                int x = side.stepX(), z = side.stepZ();
                result = ShapesProxy.INSTANCE.or(result, box(x < 0 ? 0 : 7, 0, z < 0 ? 0 : 7,
                        x > 0 ? 16 : 9, height, z > 0 ? 16 : 9));
            }
            return result;
        }

        private int mask(Object raw) {
            var state = BlockStateUtils.getNullableCustomBlockState(raw);
            return state == null || state.isEmpty() ? 0 : state.get(state.<Integer>getProperty("links"));
        }

        @Override public Object getShape(Object b, Object s, Object w, Object p, Object c) { return outlines[mask(s)]; }
        @Override public Object getCollisionShape(Object b, Object s, Object w, Object p, Object c) { return collisions[mask(s)]; }
    }

    private abstract static class Connected extends BukkitBlockBehavior {
        private final boolean fence;

        Connected(BlockDefinition definition, boolean fence) {
            super(definition);
            this.fence = fence;
        }

        private boolean connects(Object level, Object pos, Object raw, Direction side, boolean solid) {
            var other = BlockStateUtils.getNullableCustomBlockState(raw);
            if (other != null && !other.isEmpty()) {
                if (other.owner().value().id().equals(blockDefinition.id())) return true;
                if (FarmersDelightIds.ROPE_FENCE_GATE.equals(id(other))) {
                    return fence && other.get(other.<Direction>getProperty("facing")).axis() != side.axis();
                }
            } else if (fence) {
                if (FenceBlockBehavior.isExceptionForConnection(BlockStateUtils.toBlockStateWrapper(raw))) return false;
            } else {
                String name = BlockStateUtils.getBlockOwnerIdFromState(raw).value();
                if (name.endsWith("_wall") || name.endsWith("_pane") || name.equals("iron_bars")) return true;
            }
            return solid && BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.isFaceSturdy(raw, level, pos,
                    DirectionUtils.toNMSDirection(side.opposite()), SupportTypeProxy.FULL);
        }

        final ImmutableBlockState connected(Object level, BlockPos pos, ImmutableBlockState state, boolean horizontal) {
            int links = 0;
            for (int i = 0; i < 4; i++) {
                Object at = LocationUtils.toBlockPos(pos.relative(SIDES[i]));
                if (connects(level, at, BlockGetterProxy.INSTANCE.getBlockState(level, at), SIDES[i], fence || horizontal)) links |= 1 << i;
            }
            if (!fence) {
                Object above = BlockGetterProxy.INSTANCE.getBlockState(level, LocationUtils.toBlockPos(pos.above()));
                state = state.with(state.<Boolean>getProperty("tied_to_bell"), bell(above));
            }
            return state.with(state.<Integer>getProperty("links"), links);
        }

        private static boolean bell(Object raw) {
            return BlockStateUtils.getBlockOwnerIdFromState(raw).equals(Key.of("minecraft:bell"));
        }

        @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
            return connected(context.getLevel().minecraftWorld(), context.getClickedPos(), state,
                    context.getClickedFace().axis() != Direction.Axis.Y);
        }

        @Override public Object updateShape(Object block, Object[] args) {
            var state = BlockStateUtils.getNullableCustomBlockState(args[0]);
            if (state == null || state.isEmpty()) return args[0];
            Direction side = DirectionUtils.fromNMSDirection(args[updateShape$direction]);
            Object raw = args[updateShape$neighborState];
            if (!fence && side == Direction.UP) {
                state = state.with(state.<Boolean>getProperty("tied_to_bell"), bell(raw));
            } else if (side.axis() != Direction.Axis.Y) {
                var prop = state.<Integer>getProperty("links");
                int bit = 1 << ((side.data2d() + 2) & 3);
                Object pos = LocationUtils.toBlockPos(LocationUtils.fromBlockPos(args[updateShape$blockPos]).relative(side));
                boolean link = connects(args[updateShape$level], pos, raw, side, fence);
                state = state.with(prop, link ? state.get(prop) | bit : state.get(prop) & ~bit);
            }
            return state.customBlockState().minecraftState();
        }
    }

    public static final class RopeFenceBehavior extends Connected {
        public RopeFenceBehavior(BlockDefinition definition) { super(definition, true); }
    }

    public static final class RopeBehavior extends Connected {
        public RopeBehavior(BlockDefinition definition) { super(definition, false); }

        @Override public boolean canUseOnBlockIfSecondaryUseActive(UseOnContext context, ImmutableBlockState state) {
            return context.getHand() == InteractionHand.MAIN_HAND && context.getItem().isEmpty();
        }

        @Override public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
            if (context.getPlayer() == null || context.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            Player player = (Player) context.getPlayer().platformPlayer();
            if (player.getGameMode() == GameMode.SPECTATOR || !Bukkit.isOwnedByCurrentRegion(player)) return InteractionResult.FAIL;
            World world = (World) context.getLevel().platformWorld();
            BlockPos pos = context.getClickedPos();
            Location at = new Location(world, pos.x(), pos.y(), pos.z());
            if (!Bukkit.isOwnedByCurrentRegion(at)) return InteractionResult.FAIL;
            var protection = BukkitCraftEngine.instance().antiGriefProvider();
            ItemStack held = player.getInventory().getItemInMainHand();
            boolean placing = !held.isEmpty() && FarmersDelightIds.ROPE.equals(Items.id(held));
            // Sneaking with rope uses CE's ordinary adjacent-face block placement (including protection/events).
            if (placing || (held.isEmpty() && player.isSneaking())) {
                if (player.getGameMode() == GameMode.ADVENTURE) return InteractionResult.FAIL;
                Block bottom = at.getBlock();
                while (bottom.getY() > world.getMinHeight() && rope(bottom.getRelative(BlockFace.DOWN))) {
                    bottom = bottom.getRelative(BlockFace.DOWN);
                }
                boolean creative = player.getGameMode() == GameMode.CREATIVE;
                if (placing) {
                    if (bottom.getY() == world.getMinHeight()) return InteractionResult.FAIL;
                    Block below = bottom.getRelative(BlockFace.DOWN);
                    Location target = below.getLocation();
                    if (!below.getType().isAir() || !protection.test(player, Flag.PLACE, target)) return InteractionResult.FAIL;
                    var next = connected(context.getLevel().minecraftWorld(), LocationUtils.toBlockPos(target), blockDefinition.defaultState(), false);
                    if (!CraftEngineBlocks.place(target, next, true)) return InteractionResult.FAIL;
                    if (!creative) held.setAmount(held.getAmount() - 1);
                } else {
                    if (!protection.test(player, Flag.BREAK, bottom.getLocation())) return InteractionResult.FAIL;
                    ItemStack refund = Items.create(FarmersDelightIds.ROPE, 1);
                    if (!creative && (refund == null || !fits(player, refund))) return InteractionResult.FAIL;
                    if (!rope(bottom) || !CraftEngineBlocks.remove(bottom, player, false, false, true)) return InteractionResult.FAIL;
                    if (!creative) player.getInventory().addItem(refund).values().forEach(item -> world.dropItemNaturally(at, item));
                }
                return InteractionResult.SUCCESS_AND_CANCEL;
            }
            for (int dy = 1; dy <= 24 && pos.y() + dy < world.getMaxHeight(); dy++) {
                Block above = world.getBlockAt(pos.x(), pos.y() + dy, pos.z());
                if (above.getType() == Material.BELL) {
                    if (!protection.test(player, Flag.INTERACT, above.getLocation())) return InteractionResult.FAIL;
                    return above.getState() instanceof Bell bell && bell.ring(player) ? InteractionResult.SUCCESS_AND_CANCEL : InteractionResult.FAIL;
                }
                if (!rope(above)) break;
            }
            return InteractionResult.PASS;
        }

        private static boolean fits(Player player, ItemStack item) {
            for (ItemStack stack : player.getInventory().getStorageContents()) {
                if (stack == null || stack.isEmpty() || (stack.isSimilar(item) && stack.getAmount() < stack.getMaxStackSize())) return true;
            }
            return false;
        }
    }

    public static final class SimpleBehavior extends BukkitBlockBehavior {
        public SimpleBehavior(BlockDefinition definition) {
            super(definition);
        }
    }

    public static final class OrientedBehavior extends BukkitBlockBehavior {
        private final Function<BlockPlaceContext, Direction> facing;

        public OrientedBehavior(BlockDefinition definition, Function<BlockPlaceContext, Direction> facing) {
            super(definition);
            this.facing = facing;
        }

        @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
            var property = state.<Direction>getProperty("facing");
            if (property != null) return state.with(property, this.facing.apply(context));
            var axis = state.<Direction.Axis>getProperty("axis");
            return axis == null ? state : state.with(axis, context.getClickedFace().axis());
        }
    }

    public static final class GateShape extends FixedBlockShape {
        public GateShape() { super(FarmersDelightIds.ROPE_FENCE_GATE, new double[][]{{0, 0, 0, 0, 0, 0}}); }

        private final Object[] outline = {box(0, 0, 7, 16, 14, 9), box(7, 0, 0, 9, 14, 16)};
        private final Object[] collision = {box(0, 0, 7, 16, 24, 9), box(7, 0, 0, 9, 24, 16)};

        private static int axis(ImmutableBlockState state) {
            return state.get(state.<Direction>getProperty("facing")).axis() == Direction.Axis.Z ? 0 : 1;
        }
        @Override public Object getShape(Object b, Object s, Object w, Object p, Object c) {
            return outline[axis(BlockStateUtils.getNullableCustomBlockState(s))];
        }
        @Override public Object getCollisionShape(Object b, Object s, Object w, Object p, Object c) {
            var state = BlockStateUtils.getNullableCustomBlockState(s);
            return state.get(state.<Boolean>getProperty("open")) ? ShapesProxy.INSTANCE.empty() : collision[axis(state)];
        }
    }

    public static final class RopeFenceGateBehavior extends BukkitBlockBehavior {
        public RopeFenceGateBehavior(BlockDefinition definition) {
            super(definition);
        }

        @Override
        public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
            Direction facing = context.getHorizontalDirection();
            var oriented = state.with(state.<Direction>getProperty("facing"), facing);
            return walls(context.getLevel().minecraftWorld(), context.getClickedPos(), oriented, facing);
        }

        private static ImmutableBlockState walls(Object level, BlockPos pos, ImmutableBlockState state, Direction facing) {
            Direction side = facing.clockWise();
            boolean inset = wall(level, pos.relative(side)) && wall(level, pos.relative(side.opposite()));
            return state.with(state.<Boolean>getProperty("in_wall"), inset);
        }

        private static boolean wall(Object level, BlockPos pos) {
            Object raw = BlockGetterProxy.INSTANCE.getBlockState(level, LocationUtils.toBlockPos(pos));
            return BlockStateUtils.getBlockOwnerIdFromState(raw).value().endsWith("_wall");
        }

        @Override public Object updateShape(Object block, Object[] args) {
            var state = BlockStateUtils.getNullableCustomBlockState(args[0]);
            if (state == null || state.isEmpty()) return args[0];
            Direction facing = state.get(state.<Direction>getProperty("facing"));
            if (DirectionUtils.fromNMSDirection(args[updateShape$direction]).axis() != facing.clockWise().axis()) return args[0];
            return walls(args[updateShape$level], LocationUtils.fromBlockPos(args[updateShape$blockPos]), state, facing)
                    .customBlockState().minecraftState();
        }

        @Override
        public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
            if (context.getPlayer() == null || context.getHand() != InteractionHand.MAIN_HAND) {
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
            var openProp = state.<Boolean>getProperty("open");
            if (openProp == null) return InteractionResult.PASS;
            boolean nextOpen = !Boolean.TRUE.equals(state.get(openProp));
            var facing = state.<Direction>getProperty("facing");
            if (nextOpen && state.get(facing) == context.getHorizontalDirection().opposite()) {
                state = state.with(facing, context.getHorizontalDirection());
            }
            if (!CraftEngineBlocks.place(loc, state.with(openProp, nextOpen), false)) return InteractionResult.FAIL;
            world.playSound(loc.clone().add(0.5, 0.5, 0.5),
                    FarmersDelightIds.NAMESPACE + ":block.rope_fence_gate." + (nextOpen ? "open" : "close"),
                    SoundCategory.BLOCKS, 1.0f, 1.0f);
            return InteractionResult.SUCCESS_AND_CANCEL;
        }
    }

    public static class TatamiMatBehavior extends BukkitBlockBehavior {
        public TatamiMatBehavior(BlockDefinition definition) {
            super(definition);
        }

        @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
            return state.with(state.<Direction>getProperty("facing"), context.getHorizontalDirection().opposite());
        }

        @Override public boolean canSurvive(Object block, Object[] args) {
            return !BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.isAir(
                    BlockGetterProxy.INSTANCE.getBlockState(args[1], LocationUtils.below(args[2])));
        }

        @Override public Object updateShape(Object block, Object[] args) {
            return DirectionUtils.fromNMSDirection(args[updateShape$direction]) == Direction.DOWN
                    && BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.isAir(args[updateShape$neighborState])
                    ? BlocksProxy.AIR$defaultState : args[0];
        }
    }

    public static final class FullTatamiMatBehavior extends TatamiMatBehavior {
        public FullTatamiMatBehavior(BlockDefinition definition) {
            super(definition);
        }

        @Override
        public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
            Direction dir = context.getHorizontalDirection();
            World world = (World) context.getLevel().platformWorld();
            BlockPos pos = context.getClickedPos();
            BlockPos head = pos.relative(dir);
            Location target = new Location(world, head.x(), head.y(), head.z());
            if (!world.isChunkLoaded(head.x() >> 4, head.z() >> 4) || !Bukkit.isOwnedByCurrentRegion(target)
                    || !target.getBlock().getType().isAir() || !world.getWorldBorder().isInside(target)
                    || target.getBlock().getRelative(BlockFace.DOWN).getType().isAir()) return null;
            if (context.getPlayer() != null && !BukkitCraftEngine.instance().antiGriefProvider()
                    .test((Player) context.getPlayer().platformPlayer(), Flag.PLACE, target)) return null;
            return state.with(state.<Direction>getProperty("facing"), dir).with(state.<String>getProperty("part"), "foot");
        }

        @Override public void placeMultiState(Object block, Object[] args) {
            var foot = BlockStateUtils.getNullableCustomBlockState(args[2]);
            if (foot == null || !"foot".equals(foot.get(foot.<String>getProperty("part")))) return;
            var head = foot.with(foot.<String>getProperty("part"), "head");
            var pos = LocationUtils.fromBlockPos(args[1]).relative(foot.get(foot.<Direction>getProperty("facing")));
            Object target = LocationUtils.toBlockPos(pos);
            if (BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.isAir(BlockGetterProxy.INSTANCE.getBlockState(args[0], target))) {
                LevelWriterProxy.INSTANCE.setBlock(args[0], target, head.customBlockState().minecraftState(), UpdateFlags.UPDATE_ALL);
            }
        }

        @Override
        public Object updateShape(Object block, Object[] args) {
            var state = BlockStateUtils.getNullableCustomBlockState(args[0]);
            if (state == null || state.isEmpty()) return args[0];
            var facing = state.<Direction>getProperty("facing");
            var part = state.<String>getProperty("part");
            Direction dir = state.get(facing);
            Direction towardPartner = "foot".equals(state.get(part)) ? dir : dir.opposite();
            if (DirectionUtils.fromNMSDirection(args[updateShape$direction]) != towardPartner) {
                return super.updateShape(block, args);
            }
            var other = BlockStateUtils.getNullableCustomBlockState(args[updateShape$neighborState]);
            if (other != null && !other.isEmpty() && other.owner().value().id().equals(blockDefinition.id())
                    && other.get(facing) == dir && !state.get(part).equals(other.get(part))) {
                return args[0];
            }
            return BlocksProxy.AIR$defaultState;
        }

        // Run only once the original removal has actually committed, not during cancellable break events.
        @Override public void affectNeighborsAfterRemoval(Object block, Object[] args) {
            var state = BlockStateUtils.getNullableCustomBlockState(args[0]);
            if (state == null || state.isEmpty()) return;
            var facing = state.<Direction>getProperty("facing");
            var part = state.<String>getProperty("part");
            if (!"foot".equals(state.get(part))) return;
            Direction dir = state.get(facing);
            BlockPos pos = LocationUtils.fromBlockPos(args[2]).relative(dir);
            Object at = LocationUtils.toBlockPos(pos);
            var other = BlockStateUtils.getNullableCustomBlockState(BlockGetterProxy.INSTANCE.getBlockState(args[1], at));
            if (other != null && !other.isEmpty() && other.owner().value().id().equals(blockDefinition.id())
                    && other.get(facing) == dir && "head".equals(other.get(part))) {
                LevelWriterProxy.INSTANCE.setBlock(args[1], at, BlocksProxy.AIR$defaultState,
                        UpdateFlags.UPDATE_ALL | UpdateFlags.UPDATE_SUPPRESS_DROPS);
            }
        }

        public static BlockFace toBlockFace(Direction dir) {
            return switch (dir) {
                case SOUTH -> BlockFace.SOUTH;
                case EAST -> BlockFace.EAST;
                case WEST -> BlockFace.WEST;
                default -> BlockFace.NORTH;
            };
        }
    }

    /** Handles Safety Net fall bounce, Straw/Rice Bale fall reduction, Tatami partner break, and Lit Stove heat damage. */
    public static final class WorldMechanicsListener implements Listener {
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onFallDamage(EntityDamageEvent event) {
            if (event.getCause() != EntityDamageEvent.DamageCause.FALL) {
                return;
            }
            Entity entity = event.getEntity();
            if (!Bukkit.isOwnedByCurrentRegion(entity)) return;
            Block below = entity.getLocation().clone().subtract(0, 0.3, 0).getBlock();
            ImmutableBlockState ce = CraftEngineBlocks.getCustomBlockState(below);
            if (ce == null || ce.isEmpty()) return;
            String id = ce.owner().value().id().asString();
            if (FarmersDelightIds.SAFETY_NET.equals(id)) {
                event.setCancelled(true);
                if (!entity.isSneaking()) {
                    double bounce = Math.min(1.2, Math.max(0.45, Math.sqrt(Math.max(1.0, entity.getFallDistance())) * 0.22));
                    Vector v = entity.getVelocity();
                    entity.setVelocity(new Vector(v.getX(), bounce, v.getZ()));
                    entity.getWorld().playSound(entity.getLocation(), Sound.BLOCK_WOOL_FALL, SoundCategory.BLOCKS, 0.8f, 1.2f);
                }
            } else if (FarmersDelightIds.RICE_BALE.equals(id) || FarmersDelightIds.STRAW_BALE.equals(id)) {
                event.setDamage(event.getDamage() * 0.2);
            }
        }

        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onMove(PlayerMoveEvent event) {
            if (!event.hasChangedBlock()) return;
            Player player = event.getPlayer();
            if (!Bukkit.isOwnedByCurrentRegion(player) || player.getGameMode() == GameMode.SPECTATOR) return;

            // Lit Stove step damage (like vanilla Campfire). Rope uses native climbable physics.
            if (player.getGameMode() == GameMode.CREATIVE || player.isSneaking()) return;
            Location to = event.getTo();
            if (!Bukkit.isOwnedByCurrentRegion(to) || !to.isChunkLoaded()) return;
            ImmutableBlockState belowCe = CraftEngineBlocks.getCustomBlockState(
                    to.getWorld().getBlockAt(to.getBlockX(), Location.locToBlock(to.getY() - 0.2), to.getBlockZ()));
            if (belowCe != null && !belowCe.isEmpty() && FarmersDelightIds.STOVE.equals(belowCe.owner().value().id().asString())) {
                var lit = belowCe.<Boolean>getProperty("lit");
                if (lit != null && Boolean.TRUE.equals(belowCe.get(lit)) && !player.hasPotionEffect(PotionEffectType.FIRE_RESISTANCE)) {
                    player.damage(1.0);
                }
            }
        }

        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onBreak(BlockBreakEvent event) {
            Block block = event.getBlock();
            ImmutableBlockState ce = CraftEngineBlocks.getCustomBlockState(block);
            if (ce == null || ce.isEmpty()) return;
            if (!FarmersDelightIds.FULL_TATAMI_MAT.equals(ce.owner().value().id().asString())) return;
            var facingProp = ce.<Direction>getProperty("facing");
            var partProp = ce.<String>getProperty("part");
            if (facingProp == null || partProp == null) return;
            BlockFace face = FullTatamiMatBehavior.toBlockFace(ce.get(facingProp));
            Block partner = "foot".equals(ce.get(partProp)) ? block.getRelative(face) : block.getRelative(face.getOppositeFace());
            if (!Bukkit.isOwnedByCurrentRegion(partner.getLocation()) || !partner.getWorld().isChunkLoaded(partner.getX() >> 4, partner.getZ() >> 4)) {
                event.setCancelled(true);
                return;
            }
            ImmutableBlockState partnerCe = CraftEngineBlocks.getCustomBlockState(partner);
            if (partnerCe != null && !partnerCe.isEmpty()
                    && FarmersDelightIds.FULL_TATAMI_MAT.equals(id(partnerCe))
                    && ce.get(facingProp) == partnerCe.get(facingProp) && !ce.get(partProp).equals(partnerCe.get(partProp))) {
                if (!BukkitCraftEngine.instance().antiGriefProvider().test(event.getPlayer(), Flag.BREAK, partner.getLocation())) {
                    event.setCancelled(true);
                }
            }
        }

        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
        public void onBreakCommitted(BlockBreakEvent event) {
            if (event.isDropItems() && event.getPlayer().getGameMode() != GameMode.CREATIVE) return;
            Block block = event.getBlock();
            ImmutableBlockState ce = CraftEngineBlocks.getCustomBlockState(block);
            if (ce == null || ce.isEmpty()) return;
            if (!FarmersDelightIds.FULL_TATAMI_MAT.equals(ce.owner().value().id().asString())) return;
            var facingProp = ce.<Direction>getProperty("facing");
            var partProp = ce.<String>getProperty("part");
            if (facingProp == null || partProp == null || !"head".equals(ce.get(partProp))) return;
            BlockFace face = FullTatamiMatBehavior.toBlockFace(ce.get(facingProp));
            Block foot = block.getRelative(face.getOppositeFace());
            if (!Bukkit.isOwnedByCurrentRegion(foot.getLocation()) || !foot.getWorld().isChunkLoaded(foot.getX() >> 4, foot.getZ() >> 4)) {
                return;
            }
            ImmutableBlockState footCe = CraftEngineBlocks.getCustomBlockState(foot);
            if (footCe != null && !footCe.isEmpty()
                    && FarmersDelightIds.FULL_TATAMI_MAT.equals(id(footCe))
                    && ce.get(facingProp) == footCe.get(facingProp) && "foot".equals(footCe.get(partProp))) {
                CraftEngineBlocks.remove(foot, event.getPlayer(), false, false, false);
            }
        }
    }
}
