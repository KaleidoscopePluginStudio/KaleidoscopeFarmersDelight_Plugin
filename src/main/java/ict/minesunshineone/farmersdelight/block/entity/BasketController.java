package ict.minesunshineone.farmersdelight.block.entity;

import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.kaleidoscope.lib.compat.GameRuleCompat;
import net.kaleidoscope.lib.item.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.block.entity.tick.BlockEntityTicker;
import net.momirealms.craftengine.core.block.entity.tick.SleepingBlockEntityTicker;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.CEWorld;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/** Farmer's Delight Wooden & Bamboo Basket: 27-slot storage + 6-direction dropped item suction. */
public final class BasketController extends BlockEntityController implements InventoryHolder {
    private final KaleidoscopeFarmersDelightPlugin plugin;
    private final Inventory inventory;
    private final SleepingBlockEntityTicker<BasketController> ticker =
            new SleepingBlockEntityTicker<>((level, pos, state, controller) -> controller.tick());
    private Direction cachedFacing = Direction.UP;
    private int cooldown;
    private boolean removed;
    private boolean unloaded;

    public BasketController(BlockEntity entity, KaleidoscopeFarmersDelightPlugin plugin) {
        super(entity);
        this.plugin = plugin;
        this.inventory = Bukkit.createInventory(this, 27, Component.text("篮子", NamedTextColor.DARK_GRAY));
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
        player.openInventory(this.inventory);
        return true;
    }

    private boolean isFull() {
        for (int i = 0; i < 27; i++) {
            ItemStack st = this.inventory.getItem(i);
            if (st == null || st.isEmpty() || st.getAmount() < st.getMaxStackSize()) {
                return false;
            }
        }
        return true;
    }

    private void refreshFacing(ImmutableBlockState state) {
        var facingProp = state.<Direction>getProperty("facing");
        this.cachedFacing = facingProp != null ? state.get(facingProp) : Direction.UP;
    }

    private void syncTicker() {
        if (isFull()) {
            this.ticker.sleep();
        } else {
            this.ticker.wakeUp();
        }
    }

    private void tick() {
        if (++this.cooldown < 8) return;
        this.cooldown = 0;
        if (!owned()) return;
        if (isFull()) {
            this.ticker.sleep();
            return;
        }
        Location blockLoc = location();
        if (blockLoc.getBlock().isBlockIndirectlyPowered()) {
            return;
        }
        Direction dir = this.cachedFacing;
        double ox = dir.stepX() * 0.75;
        double oy = dir.stepY() * 0.75;
        double oz = dir.stepZ() * 0.75;
        Location probe = blockLoc.add(0.5 + ox, 0.5 + oy, 0.5 + oz);
        Collection<Entity> nearby = world().getNearbyEntities(probe, 0.65, 0.65, 0.65, e -> e instanceof Item);
        boolean modified = false;
        for (Entity e : nearby) {
            if (!(e instanceof Item itemEntity) || !Bukkit.isOwnedByCurrentRegion(itemEntity)
                    || itemEntity.isDead() || !itemEntity.isValid()
                    || itemEntity.getPickupDelay() >= Short.MAX_VALUE
                    || !itemEntity.canMobPickup() || !itemEntity.canPlayerPickup()) continue;
            ItemStack stack = itemEntity.getItemStack();
            if (stack.isEmpty()) continue;
            InventoryPickupItemEvent pickupEvent = new InventoryPickupItemEvent(this.inventory, itemEntity);
            Bukkit.getPluginManager().callEvent(pickupEvent);
            if (pickupEvent.isCancelled() || itemEntity.isDead() || !itemEntity.isValid()) continue;
            stack = itemEntity.getItemStack();
            if (stack.isEmpty()) continue;
            Map<Integer, ItemStack> leftover = this.inventory.addItem(stack.clone());
            if (leftover.isEmpty()) {
                itemEntity.remove();
                modified = true;
            } else {
                ItemStack remain = leftover.values().iterator().next();
                if (remain.getAmount() != stack.getAmount()) {
                    itemEntity.setItemStack(remain);
                    modified = true;
                }
            }
        }
        if (modified) {
            changed();
        }
    }

    public void changed() {
        syncTicker();
        if (this.blockEntity.world != null) {
            this.blockEntity.world.blockEntityChanged(this.blockEntity.pos);
        }
    }

    @Override
    public void preBlockStateChange(ImmutableBlockState state) {
        refreshFacing(state);
    }

    @Override
    public <C extends BlockEntityController> BlockEntityTicker<C> createBlockEntityTicker(CEWorld world, ImmutableBlockState state) {
        return createTickerHelper(this.ticker);
    }

    @Override
    public void onLoad() {
        this.unloaded = false;
        refreshFacing(this.blockEntity.blockState);
        syncTicker();
    }

    @Override
    public void onUnload() {
        this.unloaded = true;
        closeViewersSafely();
    }

    @Override
    public void onRemove() {
        if (this.removed) return;
        this.removed = true;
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
        tag.put("kfd:basket", data);
    }

    @Override
    public void loadCustomData(CompoundTag tag) {
        this.inventory.clear();
        CompoundTag data = tag.getCompound("kfd:basket");
        if (data == null) return;
        for (int i = 0; i < 27; i++) {
            if (data.containsKey("s" + i)) {
                this.inventory.setItem(i, Items.decodeBytes(data.getString("s" + i)));
            }
        }
    }
}
