package ict.minesunshineone.farmersdelight.fluid;

import java.util.List;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.bukkit.world.BukkitContainer;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.WorldPosition;
import net.momirealms.craftengine.core.world.WorldlyContainer;
import net.momirealms.craftengine.proxy.bukkit.craftbukkit.inventory.CraftInventoryProxy;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/** Native sided hopper bridge. Setters only store stacks; processing runs after the hopper transaction. */
final class JugHopper implements BukkitContainer, WorldlyContainer, InventoryHolder {
    private static final int[] NO_SLOTS = {}, INPUT = {0}, OUTPUT = {1};
    private final JugController jug;
    // One read-only prototype per attached hopper interface, never a player's or hopper's stack.
    // Every probe still compares all components. No mutable template escapes this controller.
    private String expectedId;
    private ItemStack expected;
    private long generation;

    boolean matches(String id, ItemStack input, long currentGeneration) {
        if (expected == null || generation != currentGeneration || !id.equals(expectedId)) {
            expected = net.kaleidoscope.lib.item.Items.create(id, 1);
            expectedId = id;
            generation = currentGeneration;
        }
        return expected != null && expected.isSimilar(input);
    }
    final Object handle;
    private final Inventory inventory;
    JugHopper(JugController jug) {
        this.jug = jug;
        handle = CraftEngine.instance().platform().createContainer(this);
        inventory = CraftInventoryProxy.INSTANCE.newInstance(handle);
    }
    @Override public int containerSize() { return 2; }
    @Override public boolean isEmpty() { return !jug.owned() || jug.slot(0).isEmpty() && jug.slot(1).isEmpty(); }
    @Override public Item getItem(int slot) {
        if (slot < 0 || slot >= 2 || !jug.owned()) return Item.empty();
        var stack = jug.slot(slot);
        return stack.isEmpty() ? Item.empty() : ItemStackUtils.wrap(stack);
    }
    @Override public void setItem(int slot, Item item) {
        if (slot < 0 || slot >= 2 || !jug.owned()) return;
        ItemStack stack = item.isEmpty() ? ItemStack.empty() : ((ItemStack) item.platformItem()).clone();
        if (stack.getAmount() > Math.min(64, stack.getMaxStackSize())) throw new IllegalArgumentException("Oversized jug slot");
        jug.slot(slot, stack);
    }
    @Override public Item removeItem(int slot, int count) {
        var old = getItem(slot);
        if (old.isEmpty() || count <= 0) return Item.empty();
        int removed = Math.min(count, old.count());
        var result = old.copyWithCount(removed);
        setItem(slot, removed == old.count() ? Item.empty() : old.copyWithCount(old.count() - removed));
        return result;
    }
    @Override public Item removeItemNoUpdate(int slot) { return removeItem(slot, Integer.MAX_VALUE); }
    @Override public int[] getSlotsForFace(Direction side) {
        return !jug.owned() ? NO_SLOTS : side == Direction.UP ? INPUT : OUTPUT;
    }
    @Override public boolean canPlaceItem(int slot, Item item) {
        return slot == 0 && !item.isEmpty() && jug.accepts((ItemStack) item.platformItem());
    }
    @Override public boolean canPlaceItemThroughFace(int slot, Item item, Direction side) {
        return side == Direction.UP && canPlaceItem(slot, item);
    }
    @Override public boolean canTakeItemThroughFace(int slot, Item item, Direction side) {
        return side != Direction.UP && slot == 1 && jug.owned();
    }
    @Override public int maxStackSize() { return 64; }
    @Override public void setMaxStackSize(int size) { }
    @Override public void setChanged() { if (jug.owned()) jug.inventoryChanged(); }
    @Override public boolean stillValid(net.momirealms.craftengine.core.entity.player.Player player) { return jug.owned(); }
    @Override public void clearContent() { if (jug.owned()) { jug.slot(0, ItemStack.empty()); jug.slot(1, ItemStack.empty()); } }
    @Override public List<Item> contents() { return List.of(getItem(0), getItem(1)); }
    @Override public WorldPosition position() {
        var block = jug.blockEntity();
        return block.world == null ? null : new WorldPosition(block.world.world(), block.pos.x(), block.pos.y(), block.pos.z());
    }
    @Override public void onOpen(HumanEntity player) { }
    @Override public void onClose(HumanEntity player) { }
    @Override public List<HumanEntity> getViewers() { return List.of(); }
    @Override public InventoryHolder getOwner() { return this; }
    @Override public Inventory getInventory() { return inventory; }
}
