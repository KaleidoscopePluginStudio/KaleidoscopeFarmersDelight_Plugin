package ict.minesunshineone.farmersdelight.block.entity;

import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import net.kaleidoscope.lib.block.ItemDisplaySlots;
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
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Farmer's Delight Skillet BlockEntity: sizzles a stack of cookable food over any heat source. */
public final class SkilletController extends FdBlockEntityController {
    private final ThrottledHeatCheck heat = new ThrottledHeatCheck();
    private ItemStack stored = ItemStack.empty();
    private ItemStack pendingResult = ItemStack.empty();
    private int cookingTime;
    private int totalTime;
    private final ItemDisplaySlots display;
    private final SleepingBlockEntityTicker<SkilletController> ticker = new SleepingBlockEntityTicker<>(
            (level, pos, state, controller) -> controller.tick());

    public SkilletController(BlockEntity entity, KaleidoscopeFarmersDelightPlugin plugin) {
        super(entity, plugin);
        this.display = ItemDisplaySlots.forContainer(plugin, entity.pos, 1);
    }

    public ItemStack storedView() {
        return this.stored.isEmpty() ? ItemStack.empty() : this.stored;
    }

    public boolean cachedHeated() {
        return owned() && this.heat.cachedOrRefresh(location().getBlock());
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
            Items.give(player, out);
            world().playSound(centered(0.2), Sound.ENTITY_ITEM_PICKUP, SoundCategory.BLOCKS, 0.5f, 1.0f);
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
            world().playSound(centered(0.2), "kaleidoscope_farmersdelight:block.skillet.add_food", SoundCategory.BLOCKS, 0.8f, 1.0f);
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
            world().playSound(centered(0.2), "kaleidoscope_farmersdelight:block.skillet.add_food", SoundCategory.BLOCKS, 0.8f, 1.0f);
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
        if (!this.heat.check(location().getBlock(), this.cookingTime > 0)) {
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
        boolean smoke = ThreadLocalRandom.current().nextInt(15) == 0;
        boolean sizzle = this.cookingTime % 35 == 0;
        boolean done = this.cookingTime >= this.totalTime;
        if (smoke || sizzle || done) {
            Location center = centered(0.18);
            if (smoke) world().spawnParticle(Particle.SMOKE, center, 1, 0.12, 0.05, 0.12, 0.01);
            if (sizzle) world().playSound(center, "kaleidoscope_farmersdelight:block.skillet.sizzle", SoundCategory.BLOCKS, 0.4f, 1.0f);
            if (done) {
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
                return;
            }
        }
        if (prev / 20 != this.cookingTime / 20) {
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
        this.heat.invalidate();
        syncTicker();
        markBlockEntityChanged();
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
        this.heat.invalidate();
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
        if (!drop.isEmpty()) {
            dropItemsIfAllowed(List.of(drop), 0.3);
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
