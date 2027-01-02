package ict.minesunshineone.farmersdelight.block.entity;

import ict.minesunshineone.farmersdelight.block.behavior.CabinetDoorProperty;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.List;
import java.util.function.Consumer;
import net.kaleidoscope.lib.block.ItemDisplaySlots;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.render.element.BlockEntityElement;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import org.bukkit.Bukkit;
import org.bukkit.SoundCategory;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 27-slot barrel-like storage for all 12 Farmer's Delight Wood Cabinets with open/close state animation. */
public final class CabinetController extends StorageController {
    private static final Component TITLE = Component.text("橱柜", NamedTextColor.DARK_GRAY);

    private final ItemDisplaySlots display;
    private final String modelPrefix;
    private boolean doorOpen;

    public CabinetController(BlockEntity entity, KaleidoscopeFarmersDelightPlugin plugin) {
        super(entity, plugin, 27, TITLE);
        String path = entity.blockState.owner().value().id().value();
        this.modelPrefix = "show:kaleidoscope_farmersdelight/cabinet/" + path.substring(0, path.length() - "cabinet".length());
        // Locally edited legacy packs may still have the two static renderers. Never stack both paths.
        this.display = entity.blockState.<Boolean>getProperty("open") == CabinetDoorProperty.OPEN
                ? new ItemDisplaySlots(plugin, entity.pos, 1, 0) : null;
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
        world().playSound(centered(0.5),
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

    @Override
    public void changed() {
        markBlockEntityChanged();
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
        dropItemsIfAllowed(drainAllSlots(), 0.5);
    }

    @Override
    public void saveCustomData(CompoundTag tag) {
        saveAllSlots(tag, "kfd:cabinet");
    }

    @Override
    public void loadCustomData(CompoundTag tag) {
        loadAllSlots(tag, "kfd:cabinet");
    }
}
