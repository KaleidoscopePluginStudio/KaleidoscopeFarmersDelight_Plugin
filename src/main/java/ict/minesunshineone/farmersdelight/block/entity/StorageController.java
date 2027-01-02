package ict.minesunshineone.farmersdelight.block.entity;

import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.ArrayList;
import java.util.List;
import net.kaleidoscope.lib.item.Items;
import net.kyori.adventure.text.Component;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import org.bukkit.Bukkit;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/** Shared InventoryHolder base for Cooking Pot, Basket, and Cabinet block entities. */
public abstract class StorageController extends FdBlockEntityController implements InventoryHolder {
    protected final Inventory inventory;

    protected StorageController(BlockEntity entity, KaleidoscopeFarmersDelightPlugin plugin, int size, Component title) {
        super(entity, plugin);
        this.inventory = Bukkit.createInventory(this, size, title);
    }

    @Override
    public final Inventory getInventory() {
        return this.inventory;
    }

    public abstract void changed();

    public final boolean isAccessibleTo(HumanEntity viewer) {
        if (!owned() || viewer == null || !Bukkit.isOwnedByCurrentRegion(viewer) || viewer.getWorld() != world()) {
            return false;
        }
        return viewer.getLocation().distanceSquared(centered(0.5)) <= 64.0;
    }

    protected final void closeViewersSafely() {
        for (HumanEntity viewer : List.copyOf(this.inventory.getViewers())) {
            if (Bukkit.isOwnedByCurrentRegion(viewer)) {
                viewer.closeInventory();
            } else if (this.plugin.isEnabled()) {
                viewer.getScheduler().run(this.plugin, task -> {
                    if (viewer.getOpenInventory().getTopInventory().getHolder(false) == this) {
                        viewer.closeInventory();
                    }
                }, null);
            }
        }
    }

    protected final List<ItemStack> drainAllSlots() {
        int size = this.inventory.getSize();
        List<ItemStack> drops = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            ItemStack st = this.inventory.getItem(i);
            if (st != null && !st.isEmpty()) {
                drops.add(st);
            }
            this.inventory.setItem(i, null);
        }
        return drops;
    }

    protected final void saveAllSlots(CompoundTag tag, String rootKey) {
        CompoundTag data = new CompoundTag();
        int size = this.inventory.getSize();
        for (int i = 0; i < size; i++) {
            ItemStack st = this.inventory.getItem(i);
            if (st != null && !st.isEmpty()) {
                data.putString("s" + i, Items.encodeBytes(st));
            }
        }
        tag.put(rootKey, data);
    }

    protected final void loadAllSlots(CompoundTag tag, String rootKey) {
        this.inventory.clear();
        CompoundTag data = tag.getCompound(rootKey);
        if (data == null) return;
        int size = this.inventory.getSize();
        for (int i = 0; i < size; i++) {
            if (data.containsKey("s" + i)) {
                this.inventory.setItem(i, Items.decodeBytes(data.getString("s" + i)));
            }
        }
    }
}
