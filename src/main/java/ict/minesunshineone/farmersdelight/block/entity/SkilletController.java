package ict.minesunshineone.farmersdelight.block.entity;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import net.kaleidoscope.lib.block.ItemDisplaySlots;
import net.kaleidoscope.lib.compat.GameRuleCompat;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.block.entity.render.element.BlockEntityElement;
import net.momirealms.craftengine.core.block.entity.tick.BlockEntityTicker;
import net.momirealms.craftengine.core.block.entity.tick.SleepingBlockEntityTicker;
import net.momirealms.craftengine.core.world.CEWorld;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Farmer's Delight Skillet BlockEntity: sizzles a stack of cookable food over any heat source. */
public final class SkilletController extends BlockEntityController {
    private final KaleidoscopeFarmersDelightPlugin plugin;
    private ItemStack stored = ItemStack.empty();
    private ItemStack pendingResult = ItemStack.empty();
    private int cookingTime;
    private int totalTime;
    private int heatCheckCooldown;
    private boolean cachedHeated;
    private final ItemDisplaySlots display;
    private final SleepingBlockEntityTicker<SkilletController> ticker = new SleepingBlockEntityTicker<>(
            (level, pos, state, controller) -> controller.tick());
    private boolean removed;
    private boolean unloaded;

    public SkilletController(BlockEntity entity, KaleidoscopeFarmersDelightPlugin plugin) {
        super(entity);
        this.plugin = plugin;
        this.display = ItemDisplaySlots.forContainer(plugin, entity.pos, 1);
    }

    private World world() {
        return (World) this.blockEntity.world.world().platformWorld();
    }

    private Location location() {
        return new Location(world(), this.blockEntity.pos.x(), this.blockEntity.pos.y(), this.blockEntity.pos.z());
    }

    private boolean owned() {
        return this.plugin.isEnabled() && !this.removed && !this.unloaded
                && this.blockEntity.world != null
                && Bukkit.isOwnedByCurrentRegion(world(), this.blockEntity.pos.x() >> 4, this.blockEntity.pos.z() >> 4);
    }

    public ItemStack stored() {
        return this.stored.isEmpty() ? ItemStack.empty() : this.stored.clone();
    }

    public boolean isHeated() {
        if (!owned()) return false;
        this.cachedHeated = FarmersDelightIds.isHeated(location().getBlock());
        this.heatCheckCooldown = this.cachedHeated ? 5 : 10;
        return this.cachedHeated;
    }

    private boolean checkHeatedThrottled() {
        if (--this.heatCheckCooldown <= 0) {
            this.cachedHeated = FarmersDelightIds.isHeated(location().getBlock());
            this.heatCheckCooldown = (this.cachedHeated || this.cookingTime > 0) ? 5 : 10;
        }
        return this.cachedHeated;
    }

    public float progress() {
        return this.totalTime > 0 && !this.stored.isEmpty() ? Math.min(1f, (float) this.cookingTime / this.totalTime) : 0f;
    }

    public boolean interact(Player player) {
        if (!owned()) return false;
        ItemStack held = player.getInventory().getItemInMainHand();
        if (held.isEmpty()) {
            if (this.stored.isEmpty()) return false;
            ItemStack out = this.stored.clone();
            this.stored = ItemStack.empty();
            this.pendingResult = ItemStack.empty();
            this.cookingTime = 0;
            this.totalTime = 0;
            player.getInventory().addItem(out).values().forEach(left -> world().dropItemNaturally(player.getLocation(), left));
            world().playSound(location().add(0.5, 0.2, 0.5), Sound.ENTITY_ITEM_PICKUP, SoundCategory.BLOCKS, 0.5f, 1.0f);
            changed();
            render();
            return true;
        }
        CampfireCookingHelper.Match match = CampfireCookingHelper.find(held);
        if (match == null) {
            return false;
        }
        if (this.stored.isEmpty()) {
            this.stored = held.clone();
            if (player.getGameMode() != GameMode.CREATIVE) {
                player.getInventory().setItemInMainHand(ItemStack.empty());
            }
            this.pendingResult = match.result().clone();
            this.cookingTime = 0;
            this.totalTime = match.cookTicks();
            world().playSound(location().add(0.5, 0.2, 0.5), "kaleidoscope_farmersdelight:block.skillet.add_food", SoundCategory.BLOCKS, 0.8f, 1.0f);
            changed();
            render();
            return true;
        }
        if (this.stored.isSimilar(held) && this.stored.getAmount() < this.stored.getMaxStackSize()) {
            int space = this.stored.getMaxStackSize() - this.stored.getAmount();
            int add = Math.min(space, held.getAmount());
            this.stored.setAmount(this.stored.getAmount() + add);
            if (player.getGameMode() != GameMode.CREATIVE) {
                held.setAmount(held.getAmount() - add);
            }
            world().playSound(location().add(0.5, 0.2, 0.5), "kaleidoscope_farmersdelight:block.skillet.add_food", SoundCategory.BLOCKS, 0.8f, 1.0f);
            changed();
            render();
            return true;
        }
        return false;
    }

    private void tick() {
        if (!owned() || this.stored.isEmpty()) {
            this.ticker.sleep();
            return;
        }
        if (!checkHeatedThrottled()) {
            if (this.cookingTime > 0) {
                this.cookingTime = Math.max(0, this.cookingTime - 2);
            }
            return;
        }
        if (this.pendingResult.isEmpty()) {
            CampfireCookingHelper.Match match = CampfireCookingHelper.find(this.stored);
            if (match == null) return;
            this.pendingResult = match.result().clone();
            if (this.totalTime <= 0) this.totalTime = match.cookTicks();
        }
        int prev = this.cookingTime;
        this.cookingTime++;
        Location center = location().add(0.5, 0.18, 0.5);
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        if (rng.nextInt(15) == 0) {
            world().spawnParticle(Particle.SMOKE, center, 1, 0.12, 0.05, 0.12, 0.01);
        }
        if (this.cookingTime % 35 == 0) {
            world().playSound(center, "kaleidoscope_farmersdelight:block.skillet.sizzle", SoundCategory.BLOCKS, 0.4f, 1.0f);
        }
        if (this.cookingTime >= this.totalTime) {
            ItemStack cooked = this.pendingResult.clone();
            if (this.stored.getAmount() <= 1) {
                this.stored = ItemStack.empty();
                this.pendingResult = ItemStack.empty();
                this.cookingTime = 0;
                this.totalTime = 0;
            } else {
                this.stored.setAmount(this.stored.getAmount() - 1);
                this.cookingTime = 0;
            }
            world().dropItem(center.clone().add(0, 0.15, 0), cooked);
            world().playSound(center, Sound.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 0.3f, 1.4f);
            changed();
            render();
        } else if (prev / 20 != this.cookingTime / 20) {
            changed();
        }
    }

    private void render() {
        if (this.stored.isEmpty()) {
            this.display.publish(List.of());
            return;
        }
        Quaternionf flat = new Quaternionf().rotateX((float) (Math.PI / 2.0));
        this.display.publish(List.of(new ItemDisplaySlots.Draw(
                new ItemDisplaySlots.Appearance(ItemStackUtils.wrap(this.stored.asOne()), new Vector3f(0.45f), flat, (byte) 8, -1),
                new Vector3f(0.0f, -0.38f, 0.0f)
        )));
    }

    // Only empty appliances sleep. A loaded ingredient must still react to external heat changes.
    private void syncTicker() {
        if (this.stored.isEmpty()) this.ticker.sleep(); else this.ticker.wakeUp();
    }

    private void changed() {
        this.heatCheckCooldown = 0;
        syncTicker();
        if (this.blockEntity.world != null) {
            this.blockEntity.world.blockEntityChanged(this.blockEntity.pos);
        }
    }

    @Override
    public <C extends BlockEntityController> BlockEntityTicker<C> createBlockEntityTicker(CEWorld world, ImmutableBlockState state) {
        return createTickerHelper(this.ticker);
    }

    @Override public boolean hasElement() { return true; }
    @Override public void gatherElements(Consumer<BlockEntityElement> consumer) { consumer.accept(this.display); }

    @Override
    public void onLoad() {
        this.unloaded = false;
        this.heatCheckCooldown = 0;
        syncTicker();
        this.display.activate();
        render();
    }

    @Override
    public void onUnload() {
        this.unloaded = true;
        this.display.deactivate();
    }

    @Override
    public void onRemove() {
        if (this.removed) return;
        this.removed = true;
        this.display.deactivate();
        ItemStack drop = this.stored;
        this.stored = ItemStack.empty();
        this.pendingResult = ItemStack.empty();
        this.cookingTime = 0;
        this.totalTime = 0;
        if (this.blockEntity.world != null && !drop.isEmpty() && GameRuleCompat.blockDrops(world())) {
            world().dropItem(location().add(0.5, 0.3, 0.5), drop);
        }
    }

    @Override
    public void saveCustomData(CompoundTag tag) {
        CompoundTag data = new CompoundTag();
        if (!this.stored.isEmpty()) {
            data.putString("item", Items.encodeBytes(this.stored));
            data.putInt("time", this.cookingTime);
            data.putInt("total", this.totalTime);
        }
        tag.put("kfd:skillet", data);
    }

    @Override
    public void loadCustomData(CompoundTag tag) {
        this.stored = ItemStack.empty();
        this.pendingResult = ItemStack.empty();
        this.cookingTime = 0;
        this.totalTime = 0;
        CompoundTag data = tag.getCompound("kfd:skillet");
        if (data != null && data.containsKey("item")) {
            this.stored = Items.decodeBytes(data.getString("item"));
            this.cookingTime = Math.max(0, data.getInt("time", 0));
            this.totalTime = Math.max(20, data.getInt("total", 200));
        }
    }
}
