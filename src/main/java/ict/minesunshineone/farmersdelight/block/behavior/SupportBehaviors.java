package ict.minesunshineone.farmersdelight.block.behavior;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import java.util.List;
import net.momirealms.craftengine.bukkit.block.behavior.AbstractCanSurviveBlockBehavior;
import net.momirealms.craftengine.bukkit.block.behavior.CropBlockBehavior;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.BlockTags;
import net.momirealms.craftengine.bukkit.util.DirectionUtils;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.property.type.DoubleBlockHalf;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.proxy.minecraft.world.level.BlockGetterProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.BlocksProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.SupportTypeProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.block.state.BlockBehaviourProxy.BlockStateBaseProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.material.FluidStateProxy;
import net.momirealms.craftengine.proxy.minecraft.world.level.material.FluidsProxy;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/** What the blocks of Farmer's Delight need below them, where CraftEngine's own behaviors cannot express it. */
public final class SupportBehaviors {
    private SupportBehaviors() { }

    // 26.x moved grass, podzol, mycelium, mud and moss from #dirt to #substrate_overworld; a tag that does not exist is empty.
    private static final List<Object> SOIL = tags("minecraft:dirt", "minecraft:substrate_overworld");
    private static final List<Object> SAND = tags("minecraft:sand");
    private static final List<Object> MUSHROOM_SOIL = tags("minecraft:mushroom_grow_block", "minecraft:overrides_mushroom_light_requirement");

    private static List<Object> tags(String... ids) {
        return java.util.Arrays.stream(ids).map(id -> BlockTags.getOrCreate(Key.of(id))).toList();
    }

    private static boolean in(Object state, List<Object> tags) {
        for (Object tag : tags) if (BlockStateBaseProxy.INSTANCE.is$1(state, tag)) return true;
        return false;
    }

    private static Object below(Object level, Object pos) {
        return BlockGetterProxy.INSTANCE.getBlockState(level, LocationUtils.below(pos));
    }

    private static String customId(Object state) {
        var custom = BlockStateUtils.getNullableCustomBlockState(state);
        return custom == null || custom.isEmpty() ? "" : custom.owner().value().id().asString();
    }

    static boolean soil(Object state) {
        return in(state, SOIL) || FarmersDelightIds.RICH_SOIL.equals(customId(state));
    }

    static boolean sourceWater(Object level, Object pos) {
        return FluidStateProxy.INSTANCE.getType(BlockGetterProxy.INSTANCE.getFluidState(level, pos)) == FluidsProxy.WATER;
    }

    /** Mushroom colonies: mushroom soil and grass, where they generate, in any light; other solid blocks in the dark. */
    public static final class Colony extends AbstractCanSurviveBlockBehavior {
        public Colony(BlockDefinition block) { super(block, 0); }

        @Override protected boolean canSurvive(Object block, Object state, Object level, Object pos) {
            Object floorPos = LocationUtils.below(pos), floor = below(level, pos);
            BlockData data = BlockStateUtils.fromBlockData(floor);
            return in(floor, MUSHROOM_SOIL) || data.getMaterial() == Material.GRASS_BLOCK || FarmersDelightIds.RICH_SOIL.equals(customId(floor))
                    || CropBlockBehavior.getRawBrightness(level, pos) < 13 && data.isOccluding()
                    && BlockStateBaseProxy.INSTANCE.isFaceSturdy(floor, level, floorPos, DirectionUtils.toNMSDirection(Direction.UP), SupportTypeProxy.FULL);
        }
    }

    /** The lower half of wild rice: soil or sand below and a water source around it. The halves themselves are double_high_block's. */
    public static final class WildRice extends AbstractCanSurviveBlockBehavior {
        public WildRice(BlockDefinition block) { super(block, 0); }

        @Override protected boolean canSurvive(Object block, Object state, Object level, Object pos) {
            var custom = BlockStateUtils.getNullableCustomBlockState(state);
            if (custom == null || custom.isEmpty()) return false;
            if (custom.get(custom.<DoubleBlockHalf>getProperty("half")) == DoubleBlockHalf.UPPER) return true;
            Object floor = below(level, pos);
            return (soil(floor) || in(floor, SAND)) && sourceWater(level, pos);
        }

        @Override public void onPlace(Object block, Object[] args) { }

        @Override public Object updateShape(Object block, Object[] args) {
            var custom = BlockStateUtils.getNullableCustomBlockState(args[0]);
            if (custom == null || custom.isEmpty() || DirectionUtils.fromNMSDirection(args[updateShape$direction]) != Direction.DOWN) return args[0];
            return canSurvive(block, args[0], args[updateShape$level], args[updateShape$blockPos]) ? args[0] : BlocksProxy.AIR$defaultState;
        }
    }
}
