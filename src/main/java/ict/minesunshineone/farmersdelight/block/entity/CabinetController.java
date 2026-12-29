package ict.minesunshineone.farmersdelight.block.entity;

import ict.minesunshineone.farmersdelight.block.behavior.CabinetDoorProperty;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.List;
import java.util.function.Consumer;
import net.kaleidoscope.lib.block.ItemDisplaySlots;
import net.kaleidoscope.lib.compat.GameRuleCompat;
import net.kaleidoscope.lib.item.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.block.entity.render.element.BlockEntityElement;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Key;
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
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 27-slot barrel-like storage for all 11 Farmer's Delight Wood Cabinets with open/close state animation. */
public final class CabinetController extends BlockEntityController implements InventoryHolder {
    private final KaleidoscopeFarmersDelightPlugin plugin;
    private final Inventory inventory;
    private final ItemDisplaySlots display;
    private final String modelPrefix;
    private boolean doorOpen;
    private boolean removed;
    private boolean unloaded;

    public CabinetController(BlockEntity entity, KaleidoscopeFarmersDelightPlugin plugin) {
        super(entity);
        this.plugin = plugin;
        String path = entity.blockState.owner().value().id().value();
        this.modelPrefix = "show:kaleidoscope_farmersdelight/cabinet/" + path.substring(0, path.length() - "cabinet".length());
        // Locally edited legacy packs may still have the two static renderers. Never stack both paths.
        this.display = entity.blockState.<Boolean>getProperty("open") instanceof CabinetDoorProperty
                ? new ItemDisplaySlots(plugin, entity.pos, 1, 0) : null;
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

    public boolean isAccessibleTo(HumanEntity viewer) {
        if (!owned() || viewer == null || !Bukkit.isOwnedByCurrentRegion(viewer) || viewer.getWorld() != world()) {
            return false;
        }
        return viewer.getLocation().distanceSquared(location().add(0.5, 0.5, 0.5)) <= 64.0;
    }

    private void closeViewersSafely() {
        for (HumanEntity viewer : List.copyOf(this.inventory.getViewers())) {
            if (Bukkit.isOwnedByCurrentRegion(viewer)) {
                viewer.closeInventory();
            } else if (this.plugin.isEnabled()) {
                viewer.getScheduler().run(this.plugin, task -> {
                    if (viewer.getOpenInventory().getTopInventory().getHolder(false) == this) viewer.closeInventory();
                }, null);
            }
        }
    }

    @Override
    public Inventory getInventory() {
        return this.inventory;
    }

    public boolean open(Player player) {
        if (!owned() || !Bukkit.isOwnedByCurrentRegion(player)) return false;
        if (player.openInventory(this.inventory) == null || !this.inventory.getViewers().contains(player)) return false;
        setDoorOpen(true);
        return true;
    }

    public void onViewerClose(HumanEntity viewer) {
        if (!owned()) return;
        changed();
        for (HumanEntity other : this.inventory.getViewers()) {
            if (!other.getUniqueId().equals(viewer.getUniqueId())) return;
        }
        setDoorOpen(false);
    }

    private void setDoorOpen(boolean open) {
        if (!owned()) return;
        ImmutableBlockState state = this.blockEntity.blockState;
        if (this.display != null) {
            if (this.doorOpen == open) return;
            render(state, open);
            this.doorOpen = open;
        } else {
            var prop = state.<Boolean>getProperty("open");
            if (prop == null || state.get(prop) == open) return;
            ImmutableBlockState next = state.with(prop, open);
            if (!CraftEngineBlocks.place(location(), next, false)) return;
            this.blockEntity.setBlockState(next);
        }
        world().playSound(location().add(0.5, 0.5, 0.5),
                open ? "kaleidoscope_farmersdelight:block.cabinet.open" : "kaleidoscope_farmersdelight:block.cabinet.close",
                SoundCategory.BLOCKS, 0.6f, 1.0f);
    }

    @Override public boolean hasElement() { return this.display != null; }
    @Override public void gatherElements(Consumer<BlockEntityElement> consumer) {
        if (this.display != null) consumer.accept(this.display);
    }

    private void render(ImmutableBlockState state, boolean open) {
        Item model = Item.byId(Key.of(this.modelPrefix + (open ? "open" : "closed")));
        if (model == null || model.isEmpty()) return;
        Direction facing = state.get(state.<Direction>getProperty("facing"));
        // NONE item displays already turn the model by 180° relative to its block model.
        int turns = facing.data2d();
        Quaternionf rotation = new Quaternionf().rotateY((float) (-turns * Math.PI / 2));
        this.display.publish(List.of(new ItemDisplaySlots.Draw(
                new ItemDisplaySlots.Appearance(model, new Vector3f(1), rotation, (byte) 0, -1), new Vector3f())));
    }

    @Override public void preBlockStateChange(ImmutableBlockState state) {
        if (this.display != null && !this.unloaded && !this.removed) render(state, this.doorOpen);
    }

    public void changed() {
        if (this.blockEntity.world != null) {
            this.blockEntity.world.blockEntityChanged(this.blockEntity.pos);
        }
    }

    @Override
    public void onLoad() {
        this.unloaded = false;
        if (this.display != null) {
            this.doorOpen = !this.inventory.getViewers().isEmpty();
            this.display.activate();
            render(this.blockEntity.blockState, this.doorOpen);
        }
    }

    @Override
    public void onUnload() {
        this.unloaded = true;
        if (this.display != null) this.display.deactivate();
        closeViewersSafely();
    }

    @Override
    public void onRemove() {
        if (this.removed) return;
        this.removed = true;
        if (this.display != null) this.display.deactivate();
        closeViewersSafely();
        List<ItemStack> drops = new java.util.ArrayList<>();
        for (int i = 0; i < 27; i++) {
            ItemStack st = this.inventory.getItem(i);
            if (st != null && !st.isEmpty()) {
                drops.add(st);
            }
            this.inventory.setItem(i, null);
        }
        if (this.blockEntity.world != null && !drops.isEmpty() && GameRuleCompat.blockDrops(world())) {
            Location dropAt = location().add(0.5, 0.5, 0.5);
            for (ItemStack st : drops) {
                world().dropItem(dropAt, st);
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
