package ict.minesunshineone.farmersdelight.block;

import net.kaleidoscope.lib.block.FixedBlockShape;
import net.momirealms.craftengine.core.block.property.Property;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.proxy.minecraft.world.phys.AABBProxy;
import net.momirealms.craftengine.proxy.minecraft.world.phys.shapes.ShapesProxy;

/** Only physical collision extends one pixel below the block; the outline stays on the pan. */
public final class CookwareShape extends FixedBlockShape {
    private final Object withTray;

    public CookwareShape(String id, int inset, int height) {
        super(id, new double[][] {{inset, 0, inset, 16 - inset, height, 16 - inset}});
        var tray = ShapesProxy.INSTANCE.create(AABBProxy.INSTANCE.newInstance(0, -1.0 / 16, 0, 1, 0, 1));
        withTray = ShapesProxy.INSTANCE.or(super.getShape(null, null, null, null, null), tray);
    }

    @Override
    public Object getCollisionShape(Object block, Object raw, Object world, Object pos, Object context) {
        var state = BlockStateUtils.getNullableCustomBlockState(raw);
        if (state != null && !state.isEmpty()) {
            Property<?> property = state.getProperty("support");
            var support = state.get(property);
            if (Boolean.TRUE.equals(support) || "tray".equals(support)) return withTray;
        }
        return super.getCollisionShape(block, raw, world, pos, context);
    }
}
