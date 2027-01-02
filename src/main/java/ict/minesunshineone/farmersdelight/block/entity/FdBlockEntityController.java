package ict.minesunshineone.farmersdelight.block.entity;

import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.List;
import net.kaleidoscope.lib.block.BlockControllers;
import net.kaleidoscope.lib.compat.GameRuleCompat;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;

/** Shared lifecycle, ownership, location, and drop helpers for Farmer's Delight block entities. */
public abstract class FdBlockEntityController extends BlockEntityController {
    protected final KaleidoscopeFarmersDelightPlugin plugin;
    protected boolean removed;
    protected boolean unloaded;

    protected FdBlockEntityController(BlockEntity entity, KaleidoscopeFarmersDelightPlugin plugin) {
        super(entity);
        this.plugin = plugin;
    }

    protected final World world() {
        return (World) this.blockEntity.world.world().platformWorld();
    }

    protected final Location location() {
        return BlockControllers.location(world(), this.blockEntity.pos);
    }

    protected final Location centered(double yOffset) {
        return new Location(world(),
                this.blockEntity.pos.x() + 0.5,
                this.blockEntity.pos.y() + yOffset,
                this.blockEntity.pos.z() + 0.5);
    }

    public final boolean owned() {
        return this.plugin.isEnabled() && !this.removed && !this.unloaded
                && this.blockEntity.world != null
                && BlockControllers.owned(world(), this.blockEntity.pos);
    }

    protected final void markBlockEntityChanged() {
        if (this.blockEntity.world != null) {
            this.blockEntity.world.blockEntityChanged(this.blockEntity.pos);
        }
    }

    protected final void dropItemsIfAllowed(List<ItemStack> drops, double yOffset) {
        if (this.blockEntity.world != null && !drops.isEmpty() && GameRuleCompat.blockDrops(world())) {
            Location dropAt = centered(yOffset);
            for (ItemStack drop : drops) {
                if (drop != null && !drop.isEmpty()) {
                    world().dropItem(dropAt, drop);
                }
            }
        }
    }
}
