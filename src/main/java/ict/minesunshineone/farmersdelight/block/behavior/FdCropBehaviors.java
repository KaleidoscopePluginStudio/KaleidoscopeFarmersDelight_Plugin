package ict.minesunshineone.farmersdelight.block.behavior;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import java.util.concurrent.ThreadLocalRandom;
import net.kaleidoscope.lib.compat.BlockGrowCompat;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.recipe.CropLoot;
import net.kaleidoscope.lib.recipe.CropSettings;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.block.behavior.CropBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.DirectionUtils;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.UpdateFlags;
import net.momirealms.craftengine.core.block.behavior.BonemealableBlock;
import net.momirealms.craftengine.core.block.behavior.RandomTickBlock;
import net.momirealms.craftengine.core.block.property.IntegerProperty;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.plugin.config.ConfigSection;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.proxy.minecraft.world.level.BlockGetterProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.BlocksProxy;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Farmer's Delight crops: Cabbages, Onions, Budding Tomatoes -> Tomato Vines (climbs ropes!), and Rice -> Rice Panicles. */
public final class FdCropBehaviors {
    private FdCropBehaviors() { }

    private abstract static class RootedCrop extends BukkitBlockBehavior {
        RootedCrop(BlockDefinition block) { super(block); }

        final boolean supported(Object level, Object pos) {
            Object below = BlockGetterProxy.INSTANCE.getBlockState(level, LocationUtils.below(pos));
            var custom = BlockStateUtils.getNullableCustomBlockState(below);
            String id = custom == null || custom.isEmpty() ? BlockStateUtils.getBlockOwnerIdFromState(below).asString()
                    : custom.owner().value().id().asString();
            return switch (blockDefinition.id().value()) {
                case "rice_panicles" -> FarmersDelightIds.RICE.equals(id);
                case "tomatoes_on_rope" -> FarmersDelightIds.TOMATOES.equals(id) || FarmersDelightIds.TOMATOES_ON_ROPE.equals(id);
                default -> "minecraft:farmland".equals(id) || FarmersDelightIds.RICH_SOIL_FARMLAND.equals(id);
            };
        }

        @Override public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
            if (!supported(context.getLevel().minecraftWorld(), LocationUtils.toBlockPos(context.getClickedPos()))) return null;
            return state.with(state.<Integer>getProperty("age"), 0);
        }

        @Override public boolean canSurvive(Object block, Object[] args) { return supported(args[1], args[2]); }

        @Override public Object updateShape(Object block, Object[] args) {
            return DirectionUtils.fromNMSDirection(args[updateShape$direction]) == Direction.DOWN
                    && !supported(args[updateShape$level], args[updateShape$blockPos]) ? BlocksProxy.AIR$defaultState : args[0];
        }
    }

    public static final class StandardCropBehavior extends RootedCrop implements RandomTickBlock, BonemealableBlock {
        private final IntegerProperty age;
        private final int maxAge;
        private final CropBlockBehavior bonemeal;
        private final String produceId;
        private final int resetAge;

        public StandardCropBehavior(BlockDefinition block, ConfigSection config, int maxAge, String produceId, int resetAge) {
            super(block);
            this.age = (IntegerProperty) block.getProperty("age");
            this.maxAge = maxAge;
            this.produceId = produceId;
            this.resetAge = resetAge;
            this.bonemeal = CropBlockBehavior.FACTORY.create(block, CropSettings.of(block).growthSection(config));
        }

        @Override
        public boolean canRandomlyTick(ImmutableBlockState state) {
            return this.age != null && state.get(this.age) < this.maxAge;
        }

        @Override
        public void randomTick(Object block, Object[] args) {
            var pos = LocationUtils.fromBlockPos(args[2]);
            World world = LevelProxy.INSTANCE.getWorld(args[1]);
            if (!world.isChunkLoaded(pos.x() >> 4, pos.z() >> 4)
                    || !Bukkit.isOwnedByCurrentRegion(world, pos.x() >> 4, pos.z() >> 4)) {
                return;
            }
            ImmutableBlockState state = BlockStateUtils.getNullableCustomBlockState(args[0]);
            if (state == null || state.isEmpty() || this.age == null) return;
            int cur = state.get(this.age);
            if (cur >= this.maxAge || !supported(args[1], args[2])) return;
            if (CropSettings.of(state).grows(10)) {
                BlockGrowCompat.handleBlockGrowEvent(args[1], args[2],
                        state.with(this.age, cur + 1).customBlockState().minecraftState(), UpdateFlags.UPDATE_CLIENTS);
            }
        }

        @Override public boolean isValidBonemealTarget(Object block, Object[] args) { return supported(args[0], args[1]) && this.bonemeal.isValidBonemealTarget(block, args); }
        @Override public boolean isBonemealSuccess(Object block, Object[] args) { return true; }
        @Override public void performBonemeal(Object block, Object[] args) { if (supported(args[0], args[2])) this.bonemeal.performBonemeal(block, args); }

        @Override
        public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
            if (context.getPlayer() == null || context.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (CropLoot.isRangeTool(context.getItem())) return InteractionResult.PASS;
            if (this.age == null) return InteractionResult.PASS;
            if (state.get(this.age) < this.maxAge) {
                return this.bonemeal.useOnBlock(context, state);
            }
            if (!CropSettings.of(state).hand()) return InteractionResult.PASS;
            Player player = (Player) context.getPlayer().platformPlayer();
            if (player.getGameMode() == GameMode.SPECTATOR) return InteractionResult.FAIL;
            World world = (World) context.getLevel().platformWorld();
            BlockPos pos = context.getClickedPos();
            Location loc = new Location(world, pos.x(), pos.y(), pos.z());
            if (!Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(loc)
                    || !BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.BREAK, loc)) {
                return InteractionResult.FAIL;
            }
            if (!CraftEngineBlocks.place(loc, state.with(this.age, this.resetAge), false)) {
                return InteractionResult.FAIL;
            }
            int count = 1 + ThreadLocalRandom.current().nextInt(2);
            ItemStack drop = Items.create(this.produceId, count);
            if (drop != null && !drop.isEmpty()) {
                world.dropItemNaturally(loc.clone().add(0.5, 0.3, 0.5), drop);
            }
            world.playSound(loc.clone().add(0.5, 0.3, 0.5), Sound.BLOCK_CROP_BREAK, SoundCategory.BLOCKS, 1.0f, 1.0f);
            return InteractionResult.SUCCESS_AND_CANCEL;
        }
    }

    /** Budding Tomato (0..4) -> transforms into Tomato Vine when mature. */
    public static final class BuddingTomatoBehavior extends RootedCrop implements RandomTickBlock, BonemealableBlock {
        private final IntegerProperty age;

        public BuddingTomatoBehavior(BlockDefinition block) {
            super(block);
            this.age = (IntegerProperty) block.getProperty("age");
        }

        @Override public boolean canRandomlyTick(ImmutableBlockState state) { return true; }

        @Override
        public void randomTick(Object block, Object[] args) {
            var pos = LocationUtils.fromBlockPos(args[2]);
            World world = LevelProxy.INSTANCE.getWorld(args[1]);
            if (!world.isChunkLoaded(pos.x() >> 4, pos.z() >> 4)
                    || !Bukkit.isOwnedByCurrentRegion(world, pos.x() >> 4, pos.z() >> 4)) return;
            ImmutableBlockState state = BlockStateUtils.getNullableCustomBlockState(args[0]);
            if (state == null || this.age == null) return;
            if (!supported(args[1], args[2]) || !CropSettings.of(state).grows(10)) return;
            advance(new Location(world, pos.x(), pos.y(), pos.z()), state);
        }

        @Override
        public boolean isValidBonemealTarget(Object block, Object[] args) {
            return supported(args[0], args[1]);
        }

        @Override public boolean isBonemealSuccess(Object block, Object[] args) { return true; }

        @Override
        public void performBonemeal(Object block, Object[] args) {
            if (!supported(args[0], args[2])) return;
            var pos = LocationUtils.fromBlockPos(args[2]);
            World world = LevelProxy.INSTANCE.getWorld(args[0]);
            if (!Bukkit.isOwnedByCurrentRegion(world, pos.x() >> 4, pos.z() >> 4)) return;
            ImmutableBlockState state = BlockStateUtils.getNullableCustomBlockState(args[3]);
            if (state != null) {
                advance(new Location(world, pos.x(), pos.y(), pos.z()), state);
            }
        }

        private void advance(Location loc, ImmutableBlockState state) {
            int cur = state.get(this.age);
            if (cur < 4) {
                CraftEngineBlocks.place(loc, state.with(this.age, cur + 1), false);
            } else {
                var vine = CraftEngineBlocks.byId(Key.of(FarmersDelightIds.TOMATOES));
                if (vine != null) {
                    CraftEngineBlocks.place(loc, vine.defaultState(), false);
                }
            }
        }
    }

    /** Tomato Vine (tomatoes / tomatoes_on_rope): right-click harvest (with 5% rotten tomato), climbs onto ropes above. */
    public static final class TomatoVineBehavior extends RootedCrop implements RandomTickBlock, BonemealableBlock {
        private final IntegerProperty age;

        public TomatoVineBehavior(BlockDefinition block) {
            super(block);
            this.age = (IntegerProperty) block.getProperty("age");
        }

        @Override public boolean canRandomlyTick(ImmutableBlockState state) { return true; }

        @Override
        public void randomTick(Object block, Object[] args) {
            var pos = LocationUtils.fromBlockPos(args[2]);
            World world = LevelProxy.INSTANCE.getWorld(args[1]);
            if (!world.isChunkLoaded(pos.x() >> 4, pos.z() >> 4)
                    || !Bukkit.isOwnedByCurrentRegion(world, pos.x() >> 4, pos.z() >> 4)) return;
            ImmutableBlockState state = BlockStateUtils.getNullableCustomBlockState(args[0]);
            if (state == null || this.age == null) return;
            if (!supported(args[1], args[2]) || !CropSettings.of(state).grows(10)) return;
            int cur = state.get(this.age);
            Location loc = new Location(world, pos.x(), pos.y(), pos.z());
            if (cur < 3) {
                CraftEngineBlocks.place(loc, state.with(this.age, cur + 1), false);
            } else {
                tryClimbRope(loc);
            }
        }

        private void tryClimbRope(Location loc) {
            Block above = loc.getBlock().getRelative(0, 1, 0);
            ImmutableBlockState aboveCe = CraftEngineBlocks.getCustomBlockState(above);
            if (aboveCe != null && !aboveCe.isEmpty()
                    && FarmersDelightIds.ROPE.equals(aboveCe.owner().value().id().asString())) {
                var ropeVine = CraftEngineBlocks.byId(Key.of(FarmersDelightIds.TOMATOES_ON_ROPE));
                if (ropeVine != null) {
                    CraftEngineBlocks.place(above.getLocation(), ropeVine.defaultState(), false);
                }
            }
        }

        @Override
        public boolean isValidBonemealTarget(Object block, Object[] args) {
            ImmutableBlockState state = BlockStateUtils.getNullableCustomBlockState(args[2]);
            return state != null && this.age != null && state.get(this.age) < 3 && supported(args[0], args[1]);
        }

        @Override public boolean isBonemealSuccess(Object block, Object[] args) { return true; }

        @Override
        public void performBonemeal(Object block, Object[] args) {
            if (!supported(args[0], args[2])) return;
            var pos = LocationUtils.fromBlockPos(args[2]);
            World world = LevelProxy.INSTANCE.getWorld(args[0]);
            if (!Bukkit.isOwnedByCurrentRegion(world, pos.x() >> 4, pos.z() >> 4)) return;
            ImmutableBlockState state = BlockStateUtils.getNullableCustomBlockState(args[3]);
            if (state == null || this.age == null) return;
            int next = Math.min(3, state.get(this.age) + 1 + ThreadLocalRandom.current().nextInt(2));
            CraftEngineBlocks.place(new Location(world, pos.x(), pos.y(), pos.z()), state.with(this.age, next), false);
        }

        @Override
        public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
            if (context.getPlayer() == null || context.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (this.age == null || state.get(this.age) < 3) return InteractionResult.PASS;
            Player player = (Player) context.getPlayer().platformPlayer();
            if (player.getGameMode() == GameMode.SPECTATOR) return InteractionResult.FAIL;
            World world = (World) context.getLevel().platformWorld();
            BlockPos pos = context.getClickedPos();
            Location loc = new Location(world, pos.x(), pos.y(), pos.z());
            if (!Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(loc)
                    || !BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.BREAK, loc)) {
                return InteractionResult.FAIL;
            }
            if (!CraftEngineBlocks.place(loc, state.with(this.age, 0), false)) {
                return InteractionResult.FAIL;
            }
            int qty = 1 + ThreadLocalRandom.current().nextInt(2);
            ItemStack tomato = Items.create(FarmersDelightIds.NAMESPACE + ":tomato", qty);
            if (tomato != null) world.dropItemNaturally(loc.clone().add(0.5, 0.4, 0.5), tomato);
            if (ThreadLocalRandom.current().nextDouble() < 0.05) {
                ItemStack rotten = Items.create(FarmersDelightIds.ROTTEN_TOMATO, 1);
                if (rotten != null) world.dropItemNaturally(loc.clone().add(0.5, 0.4, 0.5), rotten);
            }
            world.playSound(loc.clone().add(0.5, 0.4, 0.5), "kaleidoscope_farmersdelight:block.tomato_bush.pick_tomatoes", SoundCategory.BLOCKS, 1.0f, 1.0f);
            return InteractionResult.SUCCESS_AND_CANCEL;
        }
    }

    /** Rice base block (0..3 in shallow water) -> sprouts Rice Panicles above when mature. */
    public static final class RiceCropBehavior extends BukkitBlockBehavior implements RandomTickBlock, BonemealableBlock {
        private final IntegerProperty age;

        public RiceCropBehavior(BlockDefinition block) {
            super(block);
            this.age = (IntegerProperty) block.getProperty("age");
        }

        @Override public boolean canRandomlyTick(ImmutableBlockState state) { return true; }

        @Override
        public void randomTick(Object block, Object[] args) {
            var pos = LocationUtils.fromBlockPos(args[2]);
            World world = LevelProxy.INSTANCE.getWorld(args[1]);
            if (!world.isChunkLoaded(pos.x() >> 4, pos.z() >> 4)
                    || !Bukkit.isOwnedByCurrentRegion(world, pos.x() >> 4, pos.z() >> 4)) return;
            ImmutableBlockState state = BlockStateUtils.getNullableCustomBlockState(args[0]);
            if (state == null || this.age == null) return;
            if (!CropSettings.of(state).grows(10)) return;
            advance(new Location(world, pos.x(), pos.y(), pos.z()), state);
        }

        private boolean supported(Object level, Object pos) {
            Object below = BlockGetterProxy.INSTANCE.getBlockState(level, LocationUtils.below(pos));
            var custom = BlockStateUtils.getNullableCustomBlockState(below);
            String id = custom == null || custom.isEmpty() ? BlockStateUtils.getBlockOwnerIdFromState(below).asString()
                    : custom.owner().value().id().asString();
            return FarmersDelightIds.RICH_SOIL.equals(id) || FarmersDelightIds.RICH_SOIL_FARMLAND.equals(id)
                    || "minecraft:dirt".equals(id) || "minecraft:coarse_dirt".equals(id)
                    || "minecraft:grass_block".equals(id) || "minecraft:podzol".equals(id)
                    || "minecraft:mud".equals(id) || "minecraft:clay".equals(id)
                    || "minecraft:sand".equals(id) || "minecraft:red_sand".equals(id)
                    || "minecraft:gravel".equals(id) || "minecraft:farmland".equals(id);
        }

        @Override public boolean canSurvive(Object block, Object[] args) { return supported(args[1], args[2]); }

        @Override
        public Object updateShape(Object block, Object[] args) {
            Direction dir = DirectionUtils.fromNMSDirection(args[updateShape$direction]);
            if (dir == Direction.DOWN && !supported(args[updateShape$level], args[updateShape$blockPos])) {
                return BlocksProxy.AIR$defaultState;
            }
            if (dir == Direction.UP) {
                ImmutableBlockState state = BlockStateUtils.getNullableCustomBlockState(args[0]);
                if (state != null && !state.isEmpty()) {
                    var sup = state.<Boolean>getProperty("supporting");
                    if (sup != null && Boolean.TRUE.equals(state.get(sup))) {
                        var above = BlockStateUtils.getNullableCustomBlockState(args[updateShape$neighborState]);
                        boolean stillPanicles = above != null && !above.isEmpty()
                                && FarmersDelightIds.RICE_PANICLES.equals(above.owner().value().id().asString());
                        if (!stillPanicles) {
                            return state.with(sup, Boolean.FALSE).customBlockState().minecraftState();
                        }
                    }
                }
            }
            return args[0];
        }

        @Override
        public boolean isValidBonemealTarget(Object block, Object[] args) {
            ImmutableBlockState state = BlockStateUtils.getNullableCustomBlockState(args[2]);
            if (state == null || this.age == null || !supported(args[0], args[1])) return false;
            if (state.get(this.age) < 3) return true;
            var pos = LocationUtils.fromBlockPos(args[1]);
            World world = LevelProxy.INSTANCE.getWorld(args[0]);
            if (!world.isChunkLoaded(pos.x() >> 4, pos.z() >> 4)
                    || !Bukkit.isOwnedByCurrentRegion(world, pos.x() >> 4, pos.z() >> 4)) return false;
            return world.getBlockAt(pos.x(), pos.y() + 1, pos.z()).getType().isAir();
        }
        @Override public boolean isBonemealSuccess(Object block, Object[] args) { return true; }

        @Override
        public void performBonemeal(Object block, Object[] args) {
            var pos = LocationUtils.fromBlockPos(args[2]);
            World world = LevelProxy.INSTANCE.getWorld(args[0]);
            if (!Bukkit.isOwnedByCurrentRegion(world, pos.x() >> 4, pos.z() >> 4)) return;
            ImmutableBlockState state = BlockStateUtils.getNullableCustomBlockState(args[3]);
            if (state != null) advance(new Location(world, pos.x(), pos.y(), pos.z()), state);
        }

        private void advance(Location loc, ImmutableBlockState state) {
            int cur = state.get(this.age);
            if (cur < 3) {
                CraftEngineBlocks.place(loc, state.with(this.age, cur + 1), false);
            } else {
                Block above = loc.getBlock().getRelative(0, 1, 0);
                if (above.getType().isAir()) {
                    var panicles = CraftEngineBlocks.byId(Key.of(FarmersDelightIds.RICE_PANICLES));
                    if (panicles != null) {
                        var sup = state.<Boolean>getProperty("supporting");
                        if (sup != null) {
                            CraftEngineBlocks.place(loc, state.with(sup, Boolean.TRUE), false);
                        }
                        CraftEngineBlocks.place(above.getLocation(), panicles.defaultState(), false);
                    }
                }
            }
        }
    }
}
