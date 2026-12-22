package ict.minesunshineone.farmersdelight.block.behavior;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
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

    public static final class RopeBehavior extends BukkitBlockBehavior {
        public RopeBehavior(BlockDefinition definition) {
            super(definition);
        }

        @Override
        public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
            World world = (World) context.getLevel().platformWorld();
            BlockPos pos = context.getClickedPos();
            boolean tiedToBell = world.getBlockAt(pos.x(), pos.y() + 1, pos.z()).getType() == Material.BELL;
            var prop = state.<Boolean>getProperty("tied_to_bell");
            return prop != null ? state.with(prop, tiedToBell) : state;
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
            if (!Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(loc)) return InteractionResult.FAIL;

            ItemStack held = player.getInventory().getItemInMainHand();
            // Right-click with rope: extend downward up to 24 blocks
            if (FarmersDelightIds.ROPE.equals(Items.id(held))) {
                for (int dy = 1; dy <= 24; dy++) {
                    Block below = world.getBlockAt(pos.x(), pos.y() - dy, pos.z());
                    if (below.getY() < world.getMinHeight()) break;
                    if (below.getType().isAir()) {
                        Location target = below.getLocation();
                        if (!BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.PLACE, target)) {
                            return InteractionResult.FAIL;
                        }
                        var ropeBlock = CraftEngineBlocks.byId(Key.of(FarmersDelightIds.ROPE));
                        if (ropeBlock != null && CraftEngineBlocks.place(target, ropeBlock.defaultState(), false)) {
                            if (player.getGameMode() != GameMode.CREATIVE) {
                                held.setAmount(held.getAmount() - 1);
                            }
                            world.playSound(target.add(0.5, 0.5, 0.5), Sound.BLOCK_WOOL_PLACE, SoundCategory.BLOCKS, 0.8f, 1.0f);
                            return InteractionResult.SUCCESS_AND_CANCEL;
                        }
                        break;
                    }
                    ImmutableBlockState ce = CraftEngineBlocks.getCustomBlockState(below);
                    if (ce == null || ce.isEmpty() || !FarmersDelightIds.ROPE.equals(ce.owner().value().id().asString())) {
                        break;
                    }
                }
                return InteractionResult.PASS;
            }

            // Ring bell above if tied to bell
            for (int dy = 1; dy <= 24; dy++) {
                Block above = world.getBlockAt(pos.x(), pos.y() + dy, pos.z());
                if (above.getType() == Material.BELL) {
                    world.playSound(above.getLocation().add(0.5, 0.5, 0.5), Sound.BLOCK_BELL_USE, SoundCategory.BLOCKS, 2.0f, 1.0f);
                    return InteractionResult.SUCCESS_AND_CANCEL;
                }
                ImmutableBlockState ce = CraftEngineBlocks.getCustomBlockState(above);
                if (ce == null || ce.isEmpty() || !FarmersDelightIds.ROPE.equals(ce.owner().value().id().asString())) {
                    break;
                }
            }
            return InteractionResult.PASS;
        }
    }

    public static final class SimpleBehavior extends BukkitBlockBehavior {
        public SimpleBehavior(BlockDefinition definition) {
            super(definition);
        }
    }

    public static final class RopeFenceGateBehavior extends BukkitBlockBehavior {
        public RopeFenceGateBehavior(BlockDefinition definition) {
            super(definition);
        }

        @Override
        public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
            var facing = state.<Direction>getProperty("facing");
            return facing != null ? state.with(facing, context.getHorizontalDirection()) : state;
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
            CraftEngineBlocks.place(loc, state.with(openProp, nextOpen), false);
            world.playSound(loc.clone().add(0.5, 0.5, 0.5),
                    nextOpen ? Sound.BLOCK_FENCE_GATE_OPEN : Sound.BLOCK_FENCE_GATE_CLOSE,
                    SoundCategory.BLOCKS, 1.0f, 1.0f);
            return InteractionResult.SUCCESS_AND_CANCEL;
        }
    }

    public static final class FullTatamiMatBehavior extends BukkitBlockBehavior {
        public FullTatamiMatBehavior(BlockDefinition definition) {
            super(definition);
        }

        @Override
        public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
            Direction dir = context.getHorizontalDirection();
            World world = (World) context.getLevel().platformWorld();
            BlockPos pos = context.getClickedPos();
            BlockFace face = toBlockFace(dir);
            Block headBlock = world.getBlockAt(pos.x(), pos.y(), pos.z()).getRelative(face);
            if (headBlock.getType().isAir() && Bukkit.isOwnedByCurrentRegion(headBlock.getLocation())) {
                ImmutableBlockState headState = state;
                var facingProp = headState.<Direction>getProperty("facing");
                var partProp = headState.<String>getProperty("part");
                if (facingProp != null) headState = headState.with(facingProp, dir);
                if (partProp != null) headState = headState.with(partProp, "head");
                CraftEngineBlocks.place(headBlock.getLocation(), headState, false);
            }
            ImmutableBlockState footState = state;
            var facingProp = footState.<Direction>getProperty("facing");
            var partProp = footState.<String>getProperty("part");
            if (facingProp != null) footState = footState.with(facingProp, dir);
            if (partProp != null) footState = footState.with(partProp, "foot");
            return footState;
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

    /** Handles Safety Net fall bounce, Straw/Rice Bale fall reduction, Rope climbing, Tatami partner break, and Lit Stove heat damage. */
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
            if (event.getFrom().getBlockX() == event.getTo().getBlockX()
                    && event.getFrom().getBlockY() == event.getTo().getBlockY()
                    && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) {
                return;
            }
            Player player = event.getPlayer();
            if (!Bukkit.isOwnedByCurrentRegion(player) || player.getGameMode() == GameMode.SPECTATOR) return;

            // Rope gentle climbing assistance when holding jump / looking up inside rope block
            Block at = event.getTo().getBlock();
            ImmutableBlockState atCe = CraftEngineBlocks.getCustomBlockState(at);
            if (atCe != null && !atCe.isEmpty() && FarmersDelightIds.ROPE.equals(atCe.owner().value().id().asString())) {
                player.setFallDistance(0f);
                if (!player.isSneaking() && event.getTo().getPitch() < -25f && player.getVelocity().getY() < 0.18) {
                    Vector vel = player.getVelocity();
                    player.setVelocity(new Vector(vel.getX() * 0.8, 0.18, vel.getZ() * 0.8));
                }
            }

            // Lit Stove step damage (like vanilla Campfire)
            if (player.getGameMode() == GameMode.CREATIVE || player.isSneaking()
                    || player.hasPotionEffect(PotionEffectType.FIRE_RESISTANCE)) return;
            Block below = event.getTo().clone().subtract(0, 0.2, 0).getBlock();
            ImmutableBlockState belowCe = CraftEngineBlocks.getCustomBlockState(below);
            if (belowCe != null && !belowCe.isEmpty() && FarmersDelightIds.STOVE.equals(belowCe.owner().value().id().asString())) {
                var lit = belowCe.<Boolean>getProperty("lit");
                if (lit != null && Boolean.TRUE.equals(belowCe.get(lit))) {
                    player.damage(1.0);
                }
            }
        }

        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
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
            if (!Bukkit.isOwnedByCurrentRegion(partner.getLocation())) return;
            ImmutableBlockState partnerCe = CraftEngineBlocks.getCustomBlockState(partner);
            if (partnerCe != null && !partnerCe.isEmpty()
                    && FarmersDelightIds.FULL_TATAMI_MAT.equals(partnerCe.owner().value().id().asString())) {
                partner.setType(Material.AIR, false);
            }
        }
    }
}
