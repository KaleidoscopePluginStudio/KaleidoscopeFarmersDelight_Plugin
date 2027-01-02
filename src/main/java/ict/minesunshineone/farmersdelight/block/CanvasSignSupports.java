package ict.minesunshineone.farmersdelight.block;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.kaleidoscope.lib.compat.GameRuleCompat;
import net.kaleidoscope.lib.scheduler.SafeScheduler;
import net.momirealms.craftengine.bukkit.api.CraftEngineFurniture;
import net.momirealms.craftengine.bukkit.api.event.CustomBlockBreakEvent;
import net.momirealms.craftengine.bukkit.api.event.CustomBlockPlaceEvent;
import net.momirealms.craftengine.bukkit.api.event.FurnitureBreakEvent;
import net.momirealms.craftengine.bukkit.entity.furniture.BukkitFurniture;
import net.momirealms.craftengine.core.entity.furniture.Furniture;
import net.momirealms.craftengine.core.entity.furniture.FurnitureDefinition;
import net.momirealms.craftengine.core.entity.furniture.behavior.FurnitureBehaviorTemplate;
import net.momirealms.craftengine.core.entity.furniture.behavior.FurnitureController;
import net.momirealms.craftengine.core.world.BlockPos;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;
import org.bukkit.block.data.type.WallHangingSign;
import org.bukkit.block.data.type.HangingSign;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockMultiPlaceEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.plugin.Plugin;

/** Loaded cells only. No furniture tickers, chunk loads or proximity scans on block changes. */
public final class CanvasSignSupports implements Listener, AutoCloseable {
    private static final class WorldIndex {
        final ConcurrentHashMap<Long, BukkitFurniture> byPos = new ConcurrentHashMap<>();
        final ConcurrentHashMap<Long, AtomicInteger> chunkCounts = new ConcurrentHashMap<>();

        void put(long pos, int chunkX, int chunkZ, BukkitFurniture sign) {
            if (byPos.put(pos, sign) == null) {
                chunkCounts.computeIfAbsent(chunkKey(chunkX, chunkZ), ignored -> new AtomicInteger()).incrementAndGet();
            }
        }

        void remove(long pos, int chunkX, int chunkZ, BukkitFurniture sign) {
            if (byPos.remove(pos, sign)) {
                long ck = chunkKey(chunkX, chunkZ);
                AtomicInteger counter = chunkCounts.get(ck);
                if (counter != null && counter.decrementAndGet() <= 0) {
                    chunkCounts.remove(ck, counter);
                }
            }
        }

        boolean hasNearbyChunk(int x, int z) {
            int cx = x >> 4, cz = z >> 4;
            if (chunkCounts.containsKey(chunkKey(cx, cz))) return true;
            int lx = x & 15, lz = z & 15;
            if (lx == 0 && chunkCounts.containsKey(chunkKey(cx - 1, cz))) return true;
            if (lx == 15 && chunkCounts.containsKey(chunkKey(cx + 1, cz))) return true;
            if (lz == 0 && chunkCounts.containsKey(chunkKey(cx, cz - 1))) return true;
            return lz == 15 && chunkCounts.containsKey(chunkKey(cx, cz + 1));
        }
    }

    private static long chunkKey(int cx, int cz) {
        return (((long) cx) << 32) | (cz & 0xffffffffL);
    }

    private static long pack(int x, int y, int z) {
        return BlockPos.asLong(x, y, z);
    }

    private static final BlockFace[] FACES = {BlockFace.SOUTH, BlockFace.WEST, BlockFace.NORTH, BlockFace.EAST,
            BlockFace.UP, BlockFace.DOWN};
    private final Map<UUID, WorldIndex> loaded = new ConcurrentHashMap<>();
    private final Plugin plugin;

    public CanvasSignSupports(Plugin plugin) { this.plugin = plugin; }
    @Override public void close() { loaded.clear(); }

    static Block cell(BukkitFurniture sign) {
        var at = sign.location().clone();
        if (sign.currentVariant().name().startsWith("ceiling")) at.subtract(0, .5, 0);
        return at.getBlock();
    }

    static BlockFace facing(float yaw) { return FACES[Math.floorMod(Math.round(yaw / 90f), 4)]; }

    BukkitFurniture at(Block block) {
        WorldIndex index = loaded.get(block.getWorld().getUID());
        return index == null ? null : index.byPos.get(pack(block.getX(), block.getY(), block.getZ()));
    }

    public FurnitureBehaviorTemplate template(FurnitureDefinition definition) {
        return new FurnitureBehaviorTemplate(definition) {
            @Override public FurnitureController createController(Furniture instance) {
                BukkitFurniture sign = (BukkitFurniture) instance;
                return new FurnitureController(instance) {
                    private UUID worldId;
                    private long posKey;
                    private int chunkX, chunkZ;
                    private boolean tracked;

                    // CE moves and rotates furniture by rebuilding its variant, without another onLoad.
                    @Override public void onVariantLoad() {
                        Block block = cell(sign);
                        worldId = block.getWorld().getUID();
                        posKey = pack(block.getX(), block.getY(), block.getZ());
                        chunkX = block.getX() >> 4;
                        chunkZ = block.getZ() >> 4;
                        tracked = true;
                        loaded.computeIfAbsent(worldId, ignored -> new WorldIndex()).put(posKey, chunkX, chunkZ, sign);
                    }
                    @Override public void onVariantUnload() {
                        if (!tracked) return;
                        tracked = false;
                        WorldIndex index = loaded.get(worldId);
                        if (index != null) {
                            index.remove(posKey, chunkX, chunkZ, sign);
                            if (index.byPos.isEmpty()) loaded.remove(worldId, index);
                        }
                    }
                    @Override public void onUnload() { onVariantUnload(); }
                    @Override public void preRemove(net.momirealms.craftengine.core.entity.player.Player player) {
                        boolean wasTracked = tracked;
                        onUnload();
                        if (wasTracked && plugin.isEnabled()) {
                            CanvasSignListener.clearText(plugin, sign);
                            changed(cell(sign));
                        }
                    }
                };
            }
        };
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void place(BlockPlaceEvent event) {
        if (loaded.isEmpty()) return;
        if (at(event.getBlockPlaced()) != null || event instanceof BlockMultiPlaceEvent multi
                && multi.getReplacedBlockStates().stream().anyMatch(state -> at(state.getBlock()) != null))
            event.setCancelled(true);
    }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void place(CustomBlockPlaceEvent event) {
        if (!loaded.isEmpty() && at(event.bukkitBlock()) != null) event.setCancelled(true);
    }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void broken(BlockBreakEvent event) { changed(event.getBlock()); }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void broken(CustomBlockBreakEvent event) { changed(event.bukkitBlock()); }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGHEST)
    public void drops(FurnitureBreakEvent event) {
        if (CanvasSignListener.isCanvasSign(event.furniture()) && !GameRuleCompat.blockDrops(event.location().getWorld()))
            event.setDropItems(false);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void exploded(EntityExplodeEvent event) { if (!loaded.isEmpty()) event.blockList().forEach(this::changed); }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void exploded(BlockExplodeEvent event) {
        if (loaded.isEmpty()) return;
        changed(event.getBlock());
        event.blockList().forEach(this::changed);
    }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void burned(BlockBurnEvent event) { changed(event.getBlock()); }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void faded(BlockFadeEvent event) { changed(event.getBlock()); }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void decay(LeavesDecayEvent event) { changed(event.getBlock()); }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void changedByEntity(EntityChangeBlockEvent event) { changed(event.getBlock()); }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void extend(BlockPistonExtendEvent event) {
        if (loaded.isEmpty()) return;
        var side = event.getDirection();
        if (at(event.getBlock().getRelative(side)) != null || obstructed(event.getBlocks(), side)) event.setCancelled(true);
    }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void retract(BlockPistonRetractEvent event) {
        if (loaded.isEmpty()) return;
        if (obstructed(event.getBlocks(), event.getDirection())) event.setCancelled(true);
    }
    private boolean obstructed(java.util.List<Block> blocks, BlockFace movement) {
        for (Block block : blocks) if (at(block.getRelative(movement)) != null) return true;
        return false;
    }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void moved(BlockPistonExtendEvent event) {
        if (!loaded.isEmpty()) for (Block block : event.getBlocks()) changed(block, 4L);
    }
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void moved(BlockPistonRetractEvent event) {
        if (loaded.isEmpty()) return;
        // Retracting an empty piston may not include its head in the event's moved blocks.
        if (event.getBlock().getBlockData() instanceof org.bukkit.block.data.Directional piston)
            changed(event.getBlock().getRelative(piston.getFacing()), 4L);
        for (Block block : event.getBlocks()) changed(block, 4L);
    }

    private void changed(Block support) { changed(support, 1L); }

    private void changed(Block support, long delay) {
        if (loaded.isEmpty()) return;
        UUID worldId = support.getWorld().getUID();
        WorldIndex index = loaded.get(worldId);
        if (index == null) return;
        int sx = support.getX(), sy = support.getY(), sz = support.getZ();
        if (!index.hasNearbyChunk(sx, sz)) return;
        for (BlockFace side : FACES) {
            int kx = sx + side.getModX(), ky = sy + side.getModY(), kz = sz + side.getModZ();
            long posKey = pack(kx, ky, kz);
            var sign = index.byPos.get(posKey);
            if (sign == null) continue;
            var location = new org.bukkit.Location(support.getWorld(), kx, ky, kz);
            SafeScheduler.runRegionDelayed(plugin, location, () -> {
                WorldIndex current = loaded.get(worldId);
                if (current == null || current.byPos.get(posKey) != sign || !Bukkit.isOwnedByCurrentRegion(sign.location()) || !sign.isValid()
                        || !Bukkit.isOwnedByCurrentRegion(support.getLocation())
                        || !support.getWorld().isChunkLoaded(sx >> 4, sz >> 4)) return;
                var target = cell(sign);
                if (pack(target.getX(), target.getY(), target.getZ()) != posKey) return;
                boolean hanging = sign.id().value().endsWith("hanging_canvas_sign");
                BlockFace front = facing(sign.location().getYaw());
                BlockFace toward = side.getOppositeFace();
                boolean lost = switch (sign.currentVariant().name()) {
                    case "ground" -> toward == BlockFace.DOWN && !support.isSolid();
                    case "ceiling", "ceiling_attached" -> toward == BlockFace.UP && !support.getBlockData().isFaceSturdy(
                            BlockFace.DOWN, BlockSupport.CENTER) && !hangingAt(support);
                    case "wall" -> hanging ? side.getModY() == 0 && perpendicular(side, front)
                            && !beamSupport(target, side, true) && !beamSupport(target, toward, true)
                            : side == front && !support.isSolid();
                    default -> false;
                };
                if (lost) CraftEngineFurniture.remove(sign, GameRuleCompat.blockDrops(target.getWorld()), true);
            }, delay);
        }
    }

    boolean centerChain(Block support, float yaw, boolean sneaking) {
        if (sneaking) return true;
        var data = support.getBlockData();
        if (data.isFaceSturdy(BlockFace.DOWN, BlockSupport.FULL)) return false;
        var sign = at(support);
        if (sign != null && hangingAt(support)) {
            float parent = sign.location().getYaw();
            return parent % 90 != 0 || perpendicular(facing(parent), facing(yaw));
        }
        if (data instanceof WallHangingSign wall) return perpendicular(wall.getFacing(), facing(yaw));
        if (data instanceof HangingSign hanging) {
            BlockFace above = hanging.getRotation();
            return !above.isCartesian() || perpendicular(above, facing(yaw));
        }
        return true;
    }

    private boolean hangingAt(Block block) {
        var sign = at(block);
        return sign != null && sign.id().value().endsWith("hanging_canvas_sign");
    }

    private static boolean perpendicular(BlockFace a, BlockFace b) {
        return (a.getModX() == 0) != (b.getModX() == 0);
    }

    // Follow the beam in ONE direction. Two adjacent signs cannot support each other in mid-air.
    // At a region boundary reject new placement but never destroy a possibly supported sign.
    boolean beamSupport(Block cell, BlockFace side, boolean onRemoval) {
        var world = cell.getWorld();
        Block cursor = cell;
        while (true) {
            int cx = (cursor.getX() + side.getModX()) >> 4, cz = (cursor.getZ() + side.getModZ()) >> 4;
            if (!world.isChunkLoaded(cx, cz) || !Bukkit.isOwnedByCurrentRegion(world, cx, cz)) return onRemoval;
            cursor = cursor.getRelative(side);
            var data = cursor.getBlockData();
            if (data instanceof WallHangingSign vanilla) {
                if (!perpendicular(side, vanilla.getFacing())) return false;
                continue;
            }
            if (data.isFaceSturdy(side.getOppositeFace(), BlockSupport.FULL)) return true;
            var other = at(cursor);
            if (other == null || !other.id().value().endsWith("hanging_canvas_sign")
                    || !other.currentVariant().name().equals("wall")
                    || !perpendicular(side, facing(other.location().getYaw()))) return false;
        }
    }
}
