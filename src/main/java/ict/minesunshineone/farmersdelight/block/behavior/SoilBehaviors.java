package ict.minesunshineone.farmersdelight.block.behavior;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.concurrent.ThreadLocalRandom;
import net.kaleidoscope.lib.block.BlockControllers;
import net.kaleidoscope.lib.block.WaterStates;
import net.kaleidoscope.lib.compat.BlockGrowCompat;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.UpdateFlags;
import net.momirealms.craftengine.core.block.behavior.BonemealableBlock;
import net.momirealms.craftengine.core.block.behavior.RandomTickBlock;
import net.momirealms.craftengine.core.block.property.IntegerProperty;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.level.BlockGetterProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.state.BlockBehaviourProxy;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/** Farmer's Delight soil ecosystem: Organic Compost, Rich Soil, Rich Soil Farmland, and Mushroom Colonies. */
public final class SoilBehaviors {
    private SoilBehaviors() { }

    public static final class OrganicCompostBehavior extends BukkitBlockBehavior implements RandomTickBlock {
        private final KaleidoscopeFarmersDelightPlugin plugin;
        private final IntegerProperty composting;

        public OrganicCompostBehavior(BlockDefinition definition, KaleidoscopeFarmersDelightPlugin plugin) {
            super(definition);
            this.plugin = plugin;
            this.composting = (IntegerProperty) definition.getProperty("composting");
        }

        @Override
        public boolean canRandomlyTick(ImmutableBlockState state) {
            return true;
        }

        @Override
        public void randomTick(Object block, Object[] args) {
            var pos = LocationUtils.fromBlockPos(args[2]);
            World world = LevelProxy.INSTANCE.getWorld(args[1]);
            if (!BlockControllers.ownedChunk(world, pos.x() >> 4, pos.z() >> 4)) {
                return;
            }
            ImmutableBlockState state = BlockStateUtils.getNullableCustomBlockState(args[0]);
            if (state == null || state.isEmpty() || this.composting == null) return;

            double chance = this.plugin.organicCompostBaseChance();
            Block self = world.getBlockAt(pos.x(), pos.y(), pos.z());
            if (self.getRelative(0, 1, 0).getLightFromSky() > 0) {
                chance += 0.05;
            }
            boolean hasWater = false;
            int accelerators = 0;
            int cx = pos.x(), cy = pos.y(), cz = pos.z();
            int minY = Math.max(world.getMinHeight(), cy - 1);
            int maxY = Math.min(world.getMaxHeight() - 1, cy + 1);
            Object level = args[1];
            scan:
            for (int dx = -1; dx <= 1; dx++) {
                int bx = cx + dx;
                int chunkX = bx >> 4;
                for (int dz = -1; dz <= 1; dz++) {
                    int bz = cz + dz;
                    int chunkZ = bz >> 4;
                    if ((chunkX != (cx >> 4) || chunkZ != (cz >> 4)) && !BlockControllers.ownedChunk(world, chunkX, chunkZ)) {
                        continue;
                    }
                    for (int by = minY; by <= maxY; by++) {
                        if (dx == 0 && by == cy && dz == 0) continue;
                        Object raw = BlockGetterProxy.INSTANCE.getBlockState(level, LocationUtils.toBlockPos(bx, by, bz));
                        if (BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.isAir(raw)) continue;
                        if (!hasWater && WaterStates.isWater(BlockBehaviourProxy.BlockStateBaseProxy.INSTANCE.getFluidState(raw))) {
                            hasWater = true;
                            if (accelerators >= 10) break scan;
                            continue;
                        }
                        if (accelerators >= 10) continue;
                        ImmutableBlockState nce = BlockStateUtils.getNullableCustomBlockState(raw);
                        if (nce != null && !nce.isEmpty()) {
                            String nid = nce.owner().value().id().asString();
                            if (FarmersDelightIds.ORGANIC_COMPOST.equals(nid) || FarmersDelightIds.RICH_SOIL.equals(nid)) {
                                accelerators++;
                            }
                        } else {
                            String ownerPath = BlockStateUtils.getBlockOwnerIdFromState(raw).value();
                            if ("brown_mushroom".equals(ownerPath) || "red_mushroom".equals(ownerPath)
                                    || "podzol".equals(ownerPath) || "mycelium".equals(ownerPath)) {
                                accelerators++;
                            }
                        }
                        if (hasWater && accelerators >= 10) break scan;
                    }
                }
            }
            if (hasWater) chance += 0.10;
            chance += Math.min(accelerators, 10) * 0.02;

            if (ThreadLocalRandom.current().nextDouble() >= chance) {
                return;
            }
            int stage = state.get(this.composting);
            Location loc = self.getLocation();
            if (stage < 7) {
                CraftEngineBlocks.place(loc, state.with(this.composting, stage + 1), false);
                world.spawnParticle(Particle.HAPPY_VILLAGER, loc.clone().add(0.5, 1.05, 0.5), 3, 0.25, 0.1, 0.25, 0);
            } else {
                var richSoil = CraftEngineBlocks.byId(Key.of(FarmersDelightIds.RICH_SOIL));
                if (richSoil != null) {
                    CraftEngineBlocks.place(loc, richSoil.defaultState(), false);
                    world.spawnParticle(Particle.HAPPY_VILLAGER, loc.clone().add(0.5, 1.05, 0.5), 8, 0.3, 0.2, 0.3, 0);
                }
            }
        }
    }

    public static final class RichSoilBehavior extends BukkitBlockBehavior implements RandomTickBlock {
        private final KaleidoscopeFarmersDelightPlugin plugin;

        public RichSoilBehavior(BlockDefinition definition, KaleidoscopeFarmersDelightPlugin plugin) {
            super(definition);
            this.plugin = plugin;
        }

        @Override
        public boolean canRandomlyTick(ImmutableBlockState state) {
            return true;
        }

        @Override
        public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
            if (!FdBehaviorGuards.isMainHand(context)) {
                return InteractionResult.PASS;
            }
            Player actor = (Player) context.getPlayer().platformPlayer();
            ItemStack held = actor.getInventory().getItemInMainHand();
            if (!Tag.ITEMS_HOES.isTagged(held.getType())) {
                return InteractionResult.PASS;
            }
            var hit = FdBehaviorGuards.interact(null, context, Flag.INTERACT);
            if (hit == null) return InteractionResult.FAIL;
            Player player = hit.player();
            World world = hit.world();
            Location loc = hit.location();
            if (!world.getBlockAt(hit.pos().x(), hit.pos().y() + 1, hit.pos().z()).getType().isAir()) {
                return InteractionResult.PASS;
            }
            var farmland = CraftEngineBlocks.byId(Key.of(FarmersDelightIds.RICH_SOIL_FARMLAND));
            if (farmland == null) return InteractionResult.PASS;
            CraftEngineBlocks.place(loc, farmland.defaultState(), false);
            world.playSound(loc.clone().add(0.5, 0.5, 0.5), Sound.ITEM_HOE_TILL, SoundCategory.BLOCKS, 1.0f, 1.0f);
            if (player.getGameMode() != GameMode.CREATIVE) {
                player.damageItemStack(EquipmentSlot.HAND, 1);
            }
            return InteractionResult.SUCCESS_AND_CANCEL;
        }

        @Override
        public void randomTick(Object block, Object[] args) {
            if (!this.plugin.features().enabled("rich-soil-boost")) return;
            var pos = LocationUtils.fromBlockPos(args[2]);
            World world = LevelProxy.INSTANCE.getWorld(args[1]);
            if (!BlockControllers.ownedChunk(world, pos.x() >> 4, pos.z() >> 4)) {
                return;
            }
            Block above = world.getBlockAt(pos.x(), pos.y() + 1, pos.z());
            Material aboveMat = above.getType();
            // Convert vanilla mushrooms into Mushroom Colonies on Rich Soil
            if (aboveMat == Material.BROWN_MUSHROOM || aboveMat == Material.RED_MUSHROOM) {
                if (above.getLightLevel() <= 12) {
                    String colonyId = aboveMat == Material.BROWN_MUSHROOM
                            ? FarmersDelightIds.BROWN_MUSHROOM_COLONY
                            : FarmersDelightIds.RED_MUSHROOM_COLONY;
                    var colony = CraftEngineBlocks.byId(Key.of(colonyId));
                    if (colony != null) {
                        CraftEngineBlocks.place(above.getLocation(), colony.defaultState(), false);
                    }
                }
            }
        }
    }

    public static final class RichSoilFarmlandBehavior extends BukkitBlockBehavior implements RandomTickBlock {
        private final KaleidoscopeFarmersDelightPlugin plugin;
        private final IntegerProperty moisture;

        public RichSoilFarmlandBehavior(BlockDefinition definition, KaleidoscopeFarmersDelightPlugin plugin) {
            super(definition);
            this.plugin = plugin;
            this.moisture = (IntegerProperty) definition.getProperty("moisture");
        }

        @Override
        public boolean canRandomlyTick(ImmutableBlockState state) {
            return true;
        }

        @Override
        public void randomTick(Object block, Object[] args) {
            var pos = LocationUtils.fromBlockPos(args[2]);
            World world = LevelProxy.INSTANCE.getWorld(args[1]);
            if (!BlockControllers.ownedChunk(world, pos.x() >> 4, pos.z() >> 4)) {
                return;
            }
            ImmutableBlockState state = BlockStateUtils.getNullableCustomBlockState(args[0]);
            if (state == null || state.isEmpty() || this.moisture == null) return;

            Block self = world.getBlockAt(pos.x(), pos.y(), pos.z());
            int current = state.get(this.moisture);
            boolean wet = (world.hasStorm() && self.getRelative(0, 1, 0).getLightFromSky() > 0)
                    || isNearWater(args[1], world, pos.x(), pos.y(), pos.z());
            if (wet && current < 7) {
                CraftEngineBlocks.place(self.getLocation(), state.with(this.moisture, 7), false);
            } else if (!wet && current > 0) {
                CraftEngineBlocks.place(self.getLocation(), state.with(this.moisture, current - 1), false);
            }

            // Rich Soil Farmland bonus crop growth tick
            if (!this.plugin.features().enabled("rich-soil-boost")) return;
            double bonusChance = this.plugin.richSoilBonusChance();
            if (ThreadLocalRandom.current().nextDouble() >= bonusChance) return;

            Block above = self.getRelative(0, 1, 0);
            Material aboveMat = above.getType();
            if ((Tag.CROPS.isTagged(aboveMat) || aboveMat == Material.SWEET_BERRY_BUSH
                    || aboveMat == Material.NETHER_WART || aboveMat == Material.MELON_STEM
                    || aboveMat == Material.PUMPKIN_STEM)
                    && above.getBlockData() instanceof Ageable ageable && ageable.getAge() < ageable.getMaximumAge()) {
                org.bukkit.block.BlockState nextState = above.getState();
                ageable.setAge(ageable.getAge() + 1);
                nextState.setBlockData(ageable);
                org.bukkit.event.block.BlockGrowEvent growEvent = new org.bukkit.event.block.BlockGrowEvent(above, nextState);
                Bukkit.getPluginManager().callEvent(growEvent);
                if (!growEvent.isCancelled()) {
                    nextState.update(true, true);
                    world.spawnParticle(Particle.HAPPY_VILLAGER, above.getLocation().add(0.5, 0.4, 0.5), 2, 0.2, 0.15, 0.2, 0);
                }
                return;
            }
            ImmutableBlockState aboveCe = CraftEngineBlocks.getCustomBlockState(above);
            if (aboveCe != null && !aboveCe.isEmpty() && aboveCe.behavior() instanceof BonemealableBlock) {
                var ageProp = aboveCe.<Integer>getProperty("age");
                if (ageProp instanceof IntegerProperty intProp) {
                    int age = aboveCe.get(intProp);
                    if (age < intProp.max) {
                        BlockGrowCompat.handleBlockGrowEvent(args[1], LocationUtils.toBlockPos(above.getX(), above.getY(), above.getZ()),
                                aboveCe.with(intProp, age + 1).customBlockState().minecraftState(), UpdateFlags.UPDATE_CLIENTS);
                        world.spawnParticle(Particle.HAPPY_VILLAGER, above.getLocation().add(0.5, 0.4, 0.5), 2, 0.2, 0.15, 0.2, 0);
                    }
                }
            }
        }

        private static boolean isNearWater(Object level, World world, int cx, int cy, int cz) {
            int minX = cx - 4, maxX = cx + 4;
            int minZ = cz - 4, maxZ = cz + 4;
            int minY = cy;
            int maxY = Math.min(world.getMaxHeight() - 1, cy + 1);
            int selfChunkX = cx >> 4, selfChunkZ = cz >> 4;
            for (int chunkX = minX >> 4; chunkX <= (maxX >> 4); chunkX++) {
                int xStart = Math.max(minX, chunkX << 4);
                int xEnd = Math.min(maxX, (chunkX << 4) + 15);
                for (int chunkZ = minZ >> 4; chunkZ <= (maxZ >> 4); chunkZ++) {
                    if ((chunkX != selfChunkX || chunkZ != selfChunkZ)
                            && !BlockControllers.ownedChunk(world, chunkX, chunkZ)) {
                        continue;
                    }
                    int zStart = Math.max(minZ, chunkZ << 4);
                    int zEnd = Math.min(maxZ, (chunkZ << 4) + 15);
                    for (int bx = xStart; bx <= xEnd; bx++) {
                        for (int bz = zStart; bz <= zEnd; bz++) {
                            for (int by = minY; by <= maxY; by++) {
                                if (WaterStates.isWater(BlockGetterProxy.INSTANCE.getFluidState(level, LocationUtils.toBlockPos(bx, by, bz)))) {
                                    return true;
                                }
                            }
                        }
                    }
                }
            }
            return false;
        }
    }

    public static final class MushroomColonyBehavior extends BukkitBlockBehavior implements RandomTickBlock, BonemealableBlock {
        private final IntegerProperty age;
        private final Material mushroomType;

        public MushroomColonyBehavior(BlockDefinition definition) {
            super(definition);
            this.age = (IntegerProperty) definition.getProperty("age");
            this.mushroomType = definition.id().value().startsWith("red") ? Material.RED_MUSHROOM : Material.BROWN_MUSHROOM;
        }

        @Override
        public boolean canRandomlyTick(ImmutableBlockState state) {
            return this.age != null && state.get(this.age) < 3;
        }

        @Override
        public void randomTick(Object block, Object[] args) {
            var pos = LocationUtils.fromBlockPos(args[2]);
            World world = LevelProxy.INSTANCE.getWorld(args[1]);
            if (!BlockControllers.ownedChunk(world, pos.x() >> 4, pos.z() >> 4)) {
                return;
            }
            ImmutableBlockState state = BlockStateUtils.getNullableCustomBlockState(args[0]);
            if (state == null || state.isEmpty() || this.age == null) return;
            int cur = state.get(this.age);
            if (cur >= 3) return;
            Block self = world.getBlockAt(pos.x(), pos.y(), pos.z());
            if (self.getLightLevel() <= 12 && ThreadLocalRandom.current().nextInt(4) == 0) {
                BlockGrowCompat.handleBlockGrowEvent(args[1], args[2],
                        state.with(this.age, cur + 1).customBlockState().minecraftState(), UpdateFlags.UPDATE_CLIENTS);
            }
        }

        @Override
        public boolean isValidBonemealTarget(Object block, Object[] args) {
            ImmutableBlockState state = BlockStateUtils.getNullableCustomBlockState(args[2]);
            return state != null && this.age != null && state.get(this.age) < 3;
        }

        @Override public boolean isBonemealSuccess(Object block, Object[] args) { return true; }

        @Override
        public void performBonemeal(Object block, Object[] args) {
            var pos = LocationUtils.fromBlockPos(args[2]);
            World world = LevelProxy.INSTANCE.getWorld(args[0]);
            if (!Bukkit.isOwnedByCurrentRegion(world, pos.x() >> 4, pos.z() >> 4)) return;
            ImmutableBlockState state = BlockStateUtils.getNullableCustomBlockState(args[3]);
            if (state == null || this.age == null) return;
            int cur = state.get(this.age);
            if (cur < 3) {
                CraftEngineBlocks.place(new Location(world, pos.x(), pos.y(), pos.z()), state.with(this.age, cur + 1), false);
            }
        }

        @Override
        public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
            if (!FdBehaviorGuards.isMainHand(context)) {
                return InteractionResult.PASS;
            }
            Player actor = (Player) context.getPlayer().platformPlayer();
            ItemStack held = actor.getInventory().getItemInMainHand();
            if (held.getType() != Material.SHEARS || this.age == null) {
                return InteractionResult.PASS;
            }
            var hit = FdBehaviorGuards.interact(null, context, Flag.BREAK);
            if (hit == null) return InteractionResult.FAIL;
            Player player = hit.player();
            World world = hit.world();
            Location loc = hit.location();
            int cur = state.get(this.age);
            if (cur > 0) {
                if (!CraftEngineBlocks.place(loc, state.with(this.age, cur - 1), false)) {
                    return InteractionResult.FAIL;
                }
            } else {
                loc.getBlock().setType(Material.AIR, true);
            }
            world.dropItem(loc.clone().add(0.5, 0.4, 0.5), new ItemStack(this.mushroomType, 1));
            world.playSound(loc.clone().add(0.5, 0.4, 0.5), Sound.ENTITY_MOOSHROOM_SHEAR, SoundCategory.BLOCKS, 1.0f, 1.0f);
            if (player.getGameMode() != GameMode.CREATIVE) {
                player.damageItemStack(EquipmentSlot.HAND, 1);
            }
            return InteractionResult.SUCCESS_AND_CANCEL;
        }
    }
}
