package ict.minesunshineone.farmersdelight.block.entity;

import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.List;
import net.kaleidoscope.lib.compat.GameRuleCompat;
import net.kaleidoscope.lib.item.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/** 27-slot barrel-like storage for all 11 Farmer's Delight Wood Cabinets with open/close state animation. */
public final class CabinetController extends BlockEntityController implements InventoryHolder {
    private final KaleidoscopeFarmersDelightPlugin plugin;
    private final Inventory inventory;
    private boolean removed;
    private boolean unloaded;

    public CabinetController(BlockEntity entity, KaleidoscopeFarmersDelightPlugin plugin) {
        super(entity);
        this.plugin = plugin;
        this.inventory = Bukkit.createInventory(this, 27, Component.text("橱柜", NamedTextColor.DARK_GRAY));
    }

    private World world() {
        return (World) this.blockEntity.world.world().platformWorld();
    }

    private Location location() {
        return new Location(world(), this.blockEntity.pos.x(), this.blockEntity.pos.y(), this.blockEntity.pos.z());
    }

    public boolean owned() {
        return this.plugin.isEnabled() && !this.removed && !this.unloaded
                && this.blockEntity.world != null
                && Bukkit.isOwnedByCurrentRegion(world(), this.blockEntity.pos.x() >> 4, this.blockEntity.pos.z() >> 4);
    }

    @Override
    public Inventory getInventory() {
        return this.inventory;
    }

    public boolean open(Player player) {
        if (!owned() || !Bukkit.isOwnedByCurrentRegion(player)) return false;
        boolean wasClosed = this.inventory.getViewers().isEmpty();
        player.openInventory(this.inventory);
        if (wasClosed) {
            setDoorOpen(true);
        }
        return true;
    }

    public void onViewerClose(HumanEntity viewer) {
        if (!owned()) return;
        changed();
        long remaining = this.inventory.getViewers().stream().filter(v -> v != viewer).count();
        if (remaining <= 0) {
            setDoorOpen(false);
        }
    }

    private void setDoorOpen(boolean open) {
        if (!owned()) return;
        ImmutableBlockState state = this.blockEntity.blockState;
        var prop = state.<Boolean>getProperty("open");
        if (prop == null || Boolean.valueOf(open).equals(state.get(prop))) return;
        ImmutableBlockState next = state.with(prop, open);
        CraftEngineBlocks.place(location(), next, false);
        this.blockEntity.setBlockState(next);
        world().playSound(location().add(0.5, 0.5, 0.5),
                open ? "kaleidoscope_farmersdelight:block.cabinet.open" : "kaleidoscope_farmersdelight:block.cabinet.close",
                SoundCategory.BLOCKS, 0.6f, 1.0f);
        changed();
    }

    public void changed() {
        if (this.blockEntity.world != null) {
            this.blockEntity.world.blockEntityChanged(this.blockEntity.pos);
        }
    }

    @Override
    public void onLoad() {
        this.unloaded = false;
    }

    @Override
    public void onUnload() {
        this.unloaded = true;
        List.copyOf(this.inventory.getViewers()).forEach(HumanEntity::closeInventory);
    }

    @Override
    public void onRemove() {
        if (this.removed) return;
        this.removed = true;
        List.copyOf(this.inventory.getViewers()).forEach(HumanEntity::closeInventory);
        if (this.blockEntity.world != null && GameRuleCompat.blockDrops(world())) {
            Location dropAt = location().add(0.5, 0.5, 0.5);
            for (int i = 0; i < 27; i++) {
                ItemStack st = this.inventory.getItem(i);
                if (st != null && !st.isEmpty()) {
                    world().dropItem(dropAt, st);
                    this.inventory.setItem(i, null);
                }
            }
        }
    }

    @Override
    public void saveCustomData(CompoundTag tag) {
        CompoundTag data = new CompoundTag();
        for (int i = 0; i < 27; i++) {
            ItemStack st = this.inventory.getItem(i);
            if (st != null && !st.isEmpty()) {
                data.putString("s" + i, Items.encodeBytes(st));
            }
        }
        tag.put("kfd:cabinet", data);
    }

    @Override
    public void loadCustomData(CompoundTag tag) {
        this.inventory.clear();
        CompoundTag data = tag.getCompound("kfd:cabinet");
        if (data == null) return;
        for (int i = 0; i < 27; i++) {
            if (data.containsKey("s" + i)) {
                this.inventory.setItem(i, Items.decodeBytes(data.getString("s" + i)));
            }
        }
    }
}
