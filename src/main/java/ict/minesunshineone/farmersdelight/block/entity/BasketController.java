package ict.minesunshineone.farmersdelight.block.entity;

import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.Collection;
import java.util.Map;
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
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.inventory.ItemStack;

/** Farmer's Delight Wooden & Bamboo Basket: 27-slot storage + 6-direction dropped item suction. */
public final class BasketController extends StorageController {
    private static final Component TITLE = Component.text("篮子", NamedTextColor.DARK_GRAY);

    private final SleepingBlockEntityTicker<BasketController> ticker =
            new SleepingBlockEntityTicker<>((level, pos, state, controller) -> controller.tick());
    private Direction cachedFacing = Direction.UP;
    private int cooldown;
    private boolean full;
    private boolean fullDirty = true;

    public BasketController(BlockEntity entity, KaleidoscopeFarmersDelightPlugin plugin) {
        super(entity, plugin, 27, TITLE);
    }

    public boolean open(Player player) {
        if (!owned() || !Bukkit.isOwnedByCurrentRegion(player)) return false;
        player.openInventory(this.inventory);
        return true;
    }

    private boolean isFull() {
        if (!this.fullDirty) return this.full;
        this.fullDirty = false;
        for (int i = 0; i < 27; i++) {
            ItemStack st = this.inventory.getItem(i);
            if (st == null || st.isEmpty() || st.getAmount() < st.getMaxStackSize()) {
                return this.full = false;
            }
        }
        return this.full = true;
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
        if (world().getBlockAt(this.blockEntity.pos.x(), this.blockEntity.pos.y(), this.blockEntity.pos.z()).isBlockIndirectlyPowered()) {
            return;
        }
        Direction dir = this.cachedFacing;
        Location probe = new Location(world(),
                this.blockEntity.pos.x() + 0.5 + dir.stepX() * 0.75,
                this.blockEntity.pos.y() + 0.5 + dir.stepY() * 0.75,
                this.blockEntity.pos.z() + 0.5 + dir.stepZ() * 0.75);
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

    @Override
    public void changed() {
        this.fullDirty = true;
        syncTicker();
        markBlockEntityChanged();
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
        this.fullDirty = true;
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
        dropItemsIfAllowed(drainAllSlots(), 0.5);
    }

    @Override
    public void saveCustomData(CompoundTag tag) {
        saveAllSlots(tag, "kfd:basket");
    }

    @Override
    public void loadCustomData(CompoundTag tag) {
        loadAllSlots(tag, "kfd:basket");
        this.fullDirty = true;
    }
}
