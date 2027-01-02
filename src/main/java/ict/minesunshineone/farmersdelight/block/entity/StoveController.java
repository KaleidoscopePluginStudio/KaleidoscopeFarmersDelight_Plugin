package ict.minesunshineone.farmersdelight.block.entity;

import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.ArrayList;
import java.util.Arrays;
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
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.CEWorld;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Farmer's Delight Stove BlockEntity: cooks up to 6 raw foods on top with sizzling particles & ItemDisplaySlots. */
public final class StoveController extends FdBlockEntityController {
    public static final int SLOTS = 6;
    private static final float[][] OFFSETS = {
            {0.30f,  0.20f}, {0.0f,  0.20f}, {-0.30f,  0.20f},
            {0.30f, -0.20f}, {0.0f, -0.20f}, {-0.30f, -0.20f}
    };

    private final ItemStack[] items = new ItemStack[SLOTS];
    private final ItemStack[] results = new ItemStack[SLOTS];
    private final int[] cookingTimes = new int[SLOTS];
    private final int[] totalTimes = new int[SLOTS];
    private final ItemDisplaySlots display;
    private final SleepingBlockEntityTicker<StoveController> ticker = new SleepingBlockEntityTicker<>(
            (level, pos, state, controller) -> controller.tick());

    public StoveController(BlockEntity entity, KaleidoscopeFarmersDelightPlugin plugin) {
        super(entity, plugin);
        Arrays.setAll(this.items, i -> ItemStack.empty());
        Arrays.setAll(this.results, i -> ItemStack.empty());
        this.display = ItemDisplaySlots.forContainer(plugin, entity.pos, SLOTS);
    }

    public boolean isLit() {
        return isLit(this.blockEntity.blockState);
    }

    private static boolean isLit(ImmutableBlockState state) {
        var prop = state.<Boolean>getProperty("lit");
        return prop != null && Boolean.TRUE.equals(state.get(prop));
    }

    public boolean addItem(Player player, ItemStack held) {
        if (!owned() || !isLit() || held == null || held.isEmpty()) {
            return false;
        }
        CampfireCookingHelper.Match match = CampfireCookingHelper.find(held);
        if (match == null) {
            return false;
        }
        int free = -1;
        for (int i = 0; i < SLOTS; i++) {
            if (this.items[i].isEmpty()) {
                free = i;
                break;
            }
        }
        if (free < 0) {
            return false;
        }
        this.items[free] = held.asOne();
        this.results[free] = match.result().clone();
        this.cookingTimes[free] = 0;
        this.totalTimes[free] = match.cookTicks();
        Items.consume(player, held);
        world().playSound(centered(1.0), Sound.BLOCK_CAMPFIRE_CRACKLE, SoundCategory.BLOCKS, 0.6f, 1.2f);
        changed();
        render();
        return true;
    }

    public boolean takeLastItem(Player player) {
        if (!owned()) {
            return false;
        }
        for (int i = SLOTS - 1; i >= 0; i--) {
            if (!this.items[i].isEmpty()) {
                ItemStack stack = this.items[i].clone();
                this.items[i] = ItemStack.empty();
                this.results[i] = ItemStack.empty();
                this.cookingTimes[i] = 0;
                this.totalTimes[i] = 0;
                Items.give(player, stack);
                world().playSound(centered(1.0), Sound.ENTITY_ITEM_PICKUP, SoundCategory.BLOCKS, 0.5f, 1.0f);
                changed();
                render();
                return true;
            }
        }
        return false;
    }

    public boolean forEachItem(Consumer<ItemStack> consumer) {
        if (!owned()) return false;
        boolean any = false;
        for (ItemStack s : this.items) {
            if (!s.isEmpty()) {
                consumer.accept(s);
                any = true;
            }
        }
        return any;
    }

    public float maxProgress() {
        float best = 0f;
        for (int i = 0; i < SLOTS; i++) {
            if (!this.items[i].isEmpty() && this.totalTimes[i] > 0) {
                best = Math.max(best, Math.min(1f, (float) this.cookingTimes[i] / this.totalTimes[i]));
            }
        }
        return best;
    }

    private void tick() {
        if (!owned() || !isLit()) {
            return;
        }
        boolean dirty = false;
        boolean progressDirty = false;
        Location top = null;
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < SLOTS; i++) {
            if (this.items[i].isEmpty()) {
                continue;
            }
            if (this.results[i].isEmpty()) {
                CampfireCookingHelper.Match m = CampfireCookingHelper.find(this.items[i]);
                if (m != null) {
                    this.results[i] = m.result().clone();
                    if (this.totalTimes[i] <= 0) this.totalTimes[i] = m.cookTicks();
                } else {
                    continue;
                }
            }
            int prev = this.cookingTimes[i];
            this.cookingTimes[i]++;
            if (prev / 20 != this.cookingTimes[i] / 20) {
                progressDirty = true;
            }
            if (rng.nextInt(18) == 0) {
                if (top == null) top = centered(1.05);
                world().spawnParticle(Particle.SMOKE,
                        top.getX() + OFFSETS[i][0], top.getY() + 0.05, top.getZ() + OFFSETS[i][1],
                        1, 0.02, 0.04, 0.02, 0.01);
            }
            if (this.cookingTimes[i] >= this.totalTimes[i]) {
                if (top == null) top = centered(1.05);
                ItemStack cooked = this.results[i].clone();
                this.items[i] = ItemStack.empty();
                this.results[i] = ItemStack.empty();
                this.cookingTimes[i] = 0;
                this.totalTimes[i] = 0;
                world().dropItem(top.clone().add(OFFSETS[i][0], 0.05, OFFSETS[i][1]), cooked);
                world().playSound(top, "kaleidoscope_farmersdelight:block.stove.crackle", SoundCategory.BLOCKS, 0.8f, 1.0f);
                dirty = true;
            }
        }
        if (dirty) {
            changed();
            render();
        } else if (progressDirty) {
            changed();
        }
    }

    private void render() {
        var facingProp = this.blockEntity.blockState.<Direction>getProperty("facing");
        Direction dir = facingProp != null ? this.blockEntity.blockState.get(facingProp) : Direction.NORTH;
        // Rotate local positions with the block, not with the item display's model correction.
        int turns = (dir.data2d() + 2) & 3;
        Quaternionf baseRot = new Quaternionf().rotateY((float) (-turns * Math.PI / 2));
        Quaternionf flatRot = new Quaternionf(baseRot).rotateX((float) (Math.PI / 2.0));
        List<ItemDisplaySlots.Draw> draws = new ArrayList<>(SLOTS);
        for (int i = 0; i < SLOTS; i++) {
            if (this.items[i].isEmpty()) {
                continue;
            }
            Vector3f pos = new Vector3f(OFFSETS[i][0], 0.52f, OFFSETS[i][1]).rotate(baseRot);
            draws.add(new ItemDisplaySlots.Draw(
                    new ItemDisplaySlots.Appearance(ItemStackUtils.wrap(this.items[i].asOne()), new Vector3f(0.32f), flatRot, (byte) 8, -1),
                    pos
            ));
        }
        this.display.publish(draws);
    }

    // Sleep when empty OR unlit; preBlockStateChange wakes the ticker immediately on ignition.
    private void syncTicker() {
        syncTicker(this.blockEntity.blockState);
    }

    private void syncTicker(ImmutableBlockState state) {
        if (isLit(state)) {
            for (ItemStack item : this.items) {
                if (!item.isEmpty()) { this.ticker.wakeUp(); return; }
            }
        }
        this.ticker.sleep();
    }

    @Override
    public void preBlockStateChange(ImmutableBlockState state) {
        syncTicker(state);
    }

    private void changed() {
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
        List<ItemStack> drops = new ArrayList<>(SLOTS);
        for (int i = 0; i < SLOTS; i++) {
            if (!this.items[i].isEmpty()) {
                drops.add(this.items[i]);
                this.items[i] = ItemStack.empty();
            }
            this.results[i] = ItemStack.empty();
            this.cookingTimes[i] = 0;
            this.totalTimes[i] = 0;
        }
        dropItemsIfAllowed(drops, 0.8);
    }

    @Override
    public void saveCustomData(CompoundTag tag) {
        CompoundTag data = new CompoundTag();
        for (int i = 0; i < SLOTS; i++) {
            if (!this.items[i].isEmpty()) {
                data.putString("item_" + i, Items.encodeBytes(this.items[i]));
                data.putInt("time_" + i, this.cookingTimes[i]);
                data.putInt("total_" + i, this.totalTimes[i]);
            }
        }
        tag.put("kfd:stove", data);
    }

    @Override
    public void loadCustomData(CompoundTag tag) {
        Arrays.setAll(this.items, i -> ItemStack.empty());
        Arrays.setAll(this.results, i -> ItemStack.empty());
        Arrays.fill(this.cookingTimes, 0);
        Arrays.fill(this.totalTimes, 0);
        CompoundTag data = tag.getCompound("kfd:stove");
        if (data == null) return;
        for (int i = 0; i < SLOTS; i++) {
            if (data.containsKey("item_" + i)) {
                this.items[i] = Items.decodeBytes(data.getString("item_" + i));
                this.cookingTimes[i] = Math.max(0, data.getInt("time_" + i, 0));
                this.totalTimes[i] = Math.max(20, data.getInt("total_" + i, 200));
            }
        }
    }
}
