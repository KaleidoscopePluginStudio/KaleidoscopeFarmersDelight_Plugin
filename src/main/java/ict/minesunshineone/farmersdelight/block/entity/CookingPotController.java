package ict.minesunshineone.farmersdelight.block.entity;

import net.kaleidoscope.lib.block.LoadedControllers;
import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import ict.minesunshineone.farmersdelight.recipe.CookingPotRecipes;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import net.kaleidoscope.lib.compat.GameRuleCompat;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.recipe.RecipeHub;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.block.entity.tick.BlockEntityTicker;
import net.momirealms.craftengine.core.block.entity.tick.SleepingBlockEntityTicker;
import net.momirealms.craftengine.core.world.CEWorld;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** The menu uses a 9x3 chest; only the nine real stacks belong to the block entity. */
public final class CookingPotController extends StorageController {
    private static final LoadedControllers<CookingPotController> LOADED = new LoadedControllers<>();
    public static void clearLoaded() { LOADED.clear(); }
    public static void wakeAll() {
        LOADED.onRegions(controller -> {
            controller.inputsDirty = true;
            controller.heat.invalidate();
            controller.ticker.wakeUp();
        });
    }

    public static final int[] INPUT_SLOTS = {1, 2, 3, 10, 11, 12};
    public static final int SLOT_PROGRESS = 4;
    public static final int SLOT_BOOK = 9;
    public static final int SLOT_HEAT = 20;
    public static final int SLOT_MEAL = 6;
    public static final int SLOT_CONTAINER = 23;
    public static final int SLOT_OUTPUT = 25;
    private static final int[] STORAGE = {1, 2, 3, 10, 11, 12, SLOT_MEAL, SLOT_CONTAINER, SLOT_OUTPUT};
    private static final Component TITLE = Component.empty()
            .append(Component.text("\ue000\ue001\ue002", NamedTextColor.WHITE)
                    .font(net.kyori.adventure.key.Key.key(FarmersDelightIds.NAMESPACE, "cooking_pot")))
            .append(Component.text("厨锅", NamedTextColor.DARK_GRAY));

    // These keys also form the contract with the offline converter. Never use new GUI indices on disk.
    static String storageKey(int slot) {
        return "slot_" + switch (slot) {
            case SLOT_MEAL -> 15;
            case SLOT_CONTAINER -> 24;
            case SLOT_OUTPUT -> 16;
            default -> slot;
        };
    }

    private final SleepingBlockEntityTicker<CookingPotController> ticker =
            new SleepingBlockEntityTicker<>((level, pos, state, controller) -> controller.tick());
    private final ThrottledHeatCheck heat = new ThrottledHeatCheck();
    private CookingPotRecipes.Lookup lookup;
    private CookingPotRecipes.Recipe cachedMatch;
    private boolean inputsDirty = true;
    private int cookTime;
    private int cookTimeTotal = 200;
    private String activeRecipeId = "";
    private String mealContainer = "";
    private double storedExperience;
    private int syncCounter;
    private int lastPercent = -1;
    private boolean lastHeated;
    private String lastContainer;

    public CookingPotController(BlockEntity entity, KaleidoscopeFarmersDelightPlugin plugin) {
        // Overlay the chest slots only. The title and player inventory remain native text.
        super(entity, plugin, 27, TITLE);
    }

    public static boolean isInteractiveSlot(int rawSlot) {
        for (int slot : STORAGE) if (slot == rawSlot) return true;
        return false;
    }

    private static ItemStack icon(String name, String label, String hint) {
        ItemStack item = Items.create("show:" + FarmersDelightIds.NAMESPACE + "/pot_ui/" + name, 1);
        if (item == null || item.isEmpty()) item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.itemName(Component.text(label, NamedTextColor.WHITE));
        meta.lore(List.of(Component.text(hint, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
        item.setItemMeta(meta);
        return item;
    }

    public void browseRecipes(Player player) {
        // Opening another menu directly in InventoryClickEvent can overwrite the carried stack.
        player.getScheduler().run(this.plugin, task -> {
            if (!owned() || player.getOpenInventory().getTopInventory().getHolder() != this) return;
            RecipeHub.openStation(player, FarmersDelightIds.NAMESPACE, "cooking_pot", () -> {
                if (!owned() || player.getWorld() != world()) return;
                Location pos = location();
                if (player.getLocation().distanceSquared(centered(0.5)) <= 64
                        && BukkitCraftEngine.instance().antiGriefProvider().test(player,
                                net.momirealms.craftengine.libraries.antigrieflib.Flag.INTERACT, pos)) {
                    open(player);
                }
            });
        }, null);
    }

    public boolean isHeated() {
        return owned() && this.heat.refresh(location().getBlock());
    }

    public boolean cachedHeated() {
        return owned() && this.heat.cachedOrRefresh(location().getBlock());
    }

    public float progress() {
        return this.cookTimeTotal > 0 ? Math.min(1f, (float) this.cookTime / this.cookTimeTotal) : 0f;
    }

    public ItemStack mealView() {
        ItemStack meal = this.inventory.getItem(SLOT_MEAL);
        return meal == null || meal.isEmpty() ? ItemStack.empty() : meal;
    }

    public String requiredContainer() {
        return this.mealContainer;
    }

    public boolean forEachInput(Consumer<ItemStack> consumer) {
        boolean any = false;
        for (int s : INPUT_SLOTS) {
            ItemStack st = this.inventory.getItem(s);
            if (st != null && !st.isEmpty()) {
                consumer.accept(st);
                any = true;
            }
        }
        return any;
    }

    public boolean open(Player player) {
        if (!owned() || !Bukkit.isOwnedByCurrentRegion(player)) {
            return false;
        }
        this.inventory.setItem(SLOT_BOOK, icon("book", "厨锅食谱", "点击查看食材和盛菜容器"));
        updateIndicator();
        if (player.openInventory(this.inventory) == null) return false;
        ticker.wakeUp();
        return true;
    }

    /** Right-clicking the Cooking Pot block with the matching container (e.g. bowl) serves 1 portion directly. */
    public boolean tryServeInWorld(Player player, ItemStack held) {
        if (!owned() || held == null || held.isEmpty()) {
            return false;
        }
        ItemStack meal = this.inventory.getItem(SLOT_MEAL);
        if (meal == null || meal.isEmpty()) {
            return false;
        }
        if (this.mealContainer.isEmpty()) {
            return false;
        }
        if (!Items.id(held).equals(this.mealContainer)) {
            return false;
        }
        ItemStack served = meal.asOne();
        if (meal.getAmount() <= 1) {
            this.inventory.setItem(SLOT_MEAL, null);
            this.mealContainer = "";
        } else {
            meal.setAmount(meal.getAmount() - 1);
            this.inventory.setItem(SLOT_MEAL, meal);
        }
        Items.consume(player, held);
        Items.give(player, served);
        ict.minesunshineone.farmersdelight.progress.FarmProgress.Counter.SERVINGS.increment(player);
        awardExperience(player.getLocation());
        world().playSound(centered(0.5), Sound.ITEM_ARMOR_EQUIP_GENERIC, SoundCategory.BLOCKS, 0.8f, 1.0f);
        changed();
        updateIndicator();
        return true;
    }

    public void awardExperience(Location where) {
        int whole = (int) Math.floor(this.storedExperience);
        if (whole <= 0 && this.storedExperience > 0 && ThreadLocalRandom.current().nextDouble() < this.storedExperience) {
            whole = 1;
        }
        if (whole > 0 && where != null && where.getWorld() != null) {
            int xp = whole;
            where.getWorld().spawn(where, ExperienceOrb.class, orb -> orb.setExperience(xp));
            this.storedExperience = Math.max(0.0, this.storedExperience - whole);
        }
    }

    private void tick() {
        if (!owned()) {
            return;
        }
        boolean dirty = false;
        if (lookup == null) {
            lookup = plugin.cookingPotRecipes().new Lookup();
            inputsDirty = true;
        }
        if (inputsDirty || lookup.isStale()) {
            cachedMatch = lookup.resolve(inventory, INPUT_SLOTS);
            inputsDirty = false;
        }
        CookingPotRecipes.Recipe match = cachedMatch;
        int previousTime = cookTime;
        boolean canCook = match != null && canAcceptMeal(match);
        if (canCook && this.heat.check(location().getBlock(), this.cookTime > 0)) {
            this.cookTimeTotal = match.time();
            if (!match.id().equals(this.activeRecipeId)) {
                this.activeRecipeId = match.id();
                this.cookTime = 0;
            }
            this.cookTime++;
            boolean bubble = ThreadLocalRandom.current().nextInt(12) == 0;
            boolean boil = cookTime % 45 == 0;
            if (bubble || boil) {
                Location top = centered(0.65);
                if (bubble) world().spawnParticle(Particle.BUBBLE_POP, top, 1, 0.15, 0.05, 0.15, 0.01);
                if (boil) world().playSound(top, "kaleidoscope_farmersdelight:block.cooking_pot.boil", SoundCategory.BLOCKS, 0.45f, 1.0f);
            }
            if (this.cookTime >= this.cookTimeTotal) {
                finishRecipe(match);
                this.cookTime = 0;
                this.inputsDirty = true;
                dirty = true;
            }
        } else if (this.cookTime > 0) {
            this.cookTime = Math.max(0, this.cookTime - 2);
            if (this.cookTime == 0) {
                this.activeRecipeId = "";
            }
        }

        if (moveMealToOutput()) {
            dirty = true;
        }

        if (++this.syncCounter >= 10 || dirty) {
            this.syncCounter = 0;
            if (!this.inventory.getViewers().isEmpty()) {
                updateIndicator();
            }
        }
        if (dirty || previousTime != cookTime && (previousTime == 0 || cookTime == 0 || previousTime / 20 != cookTime / 20)) {
            changed();
        }
        // Sleep whenever no recipe can progress and no viewer is watching; only wake on inventory change or load.
        // Never sleep when a valid recipe is merely waiting for its external heat source.
        if (!dirty && cookTime == 0 && !canCook && inventory.getViewers().isEmpty()) {
            if (lookup.empty()) {
                lookup = null;
                cachedMatch = null;
            }
            ticker.sleep();
        }
    }

    private boolean canAcceptMeal(CookingPotRecipes.Recipe recipe) {
        ItemStack meal = this.inventory.getItem(SLOT_MEAL);
        if (meal == null || meal.isEmpty()) {
            return true;
        }
        if (!mealContainer.equals(recipe.container()) || !Items.id(meal).equals(recipe.result())) {
            return false;
        }
        return meal.getAmount() + recipe.count() <= meal.getMaxStackSize();
    }

    private void finishRecipe(CookingPotRecipes.Recipe recipe) {
        ItemStack result = Items.create(recipe.result(), recipe.count());
        if (result == null || result.isEmpty()) {
            return;
        }
        // Consume 1 from each occupied input slot and return bucket/bottle remainders if applicable
        for (int s : INPUT_SLOTS) {
            ItemStack st = this.inventory.getItem(s);
            if (st == null || st.isEmpty()) continue;
            String id = Items.id(st);
            if (st.getAmount() <= 1) {
                ItemStack remainder = craftRemainderFor(id);
                this.inventory.setItem(s, remainder);
            } else {
                st.setAmount(st.getAmount() - 1);
                this.inventory.setItem(s, st);
                ItemStack remainder = craftRemainderFor(id);
                if (remainder != null) {
                    world().dropItem(location().add(0.5, 0.8, 0.5), remainder);
                }
            }
        }
        ItemStack existing = this.inventory.getItem(SLOT_MEAL);
        if (existing == null || existing.isEmpty()) {
            this.inventory.setItem(SLOT_MEAL, result);
        } else {
            existing.setAmount(existing.getAmount() + result.getAmount());
            this.inventory.setItem(SLOT_MEAL, existing);
        }
        this.mealContainer = recipe.container();
        this.storedExperience += recipe.experience();
    }

    private static ItemStack craftRemainderFor(String itemId) {
        if ("minecraft:milk_bucket".equals(itemId) || "minecraft:water_bucket".equals(itemId)) {
            return new ItemStack(Material.BUCKET);
        }
        if ("kaleidoscope_farmersdelight:milk_bottle".equals(itemId) || "minecraft:honey_bottle".equals(itemId)) {
            return new ItemStack(Material.GLASS_BOTTLE);
        }
        if ("kaleidoscope_farmersdelight:tomato_sauce".equals(itemId)) {
            return new ItemStack(Material.BOWL);
        }
        return null;
    }

    private boolean moveMealToOutput() {
        ItemStack meal = this.inventory.getItem(SLOT_MEAL);
        if (meal == null || meal.isEmpty()) {
            if (!this.mealContainer.isEmpty()) {
                this.mealContainer = "";
            }
            return false;
        }
        ItemStack output = this.inventory.getItem(SLOT_OUTPUT);
        if (output != null && !output.isEmpty()) {
            if (!output.isSimilar(meal) || output.getAmount() >= output.getMaxStackSize()) {
                return false;
            }
        }
        if (!this.mealContainer.isEmpty()) {
            ItemStack container = this.inventory.getItem(SLOT_CONTAINER);
            if (container == null || container.isEmpty() || !Items.id(container).equals(this.mealContainer)) {
                return false;
            }
            if (container.getAmount() <= 1) {
                this.inventory.setItem(SLOT_CONTAINER, null);
            } else {
                container.setAmount(container.getAmount() - 1);
                this.inventory.setItem(SLOT_CONTAINER, container);
            }
        }
        ItemStack one = meal.asOne();
        if (meal.getAmount() <= 1) {
            this.inventory.setItem(SLOT_MEAL, null);
            this.mealContainer = "";
        } else {
            meal.setAmount(meal.getAmount() - 1);
            this.inventory.setItem(SLOT_MEAL, meal);
        }
        if (output == null || output.isEmpty()) {
            this.inventory.setItem(SLOT_OUTPUT, one);
        } else {
            output.setAmount(output.getAmount() + 1);
            this.inventory.setItem(SLOT_OUTPUT, output);
        }
        return true;
    }

    private void updateIndicator() {
        boolean heated = isHeated();
        int pct = Math.round(progress() * 100f);
        if (pct == this.lastPercent && heated == this.lastHeated && this.mealContainer.equals(this.lastContainer)) return;
        if (this.lastPercent < 0 || this.lastHeated != heated) {
            this.inventory.setItem(SLOT_HEAT, heated
                    ? icon("heat", "已加热", "将食材放入上方六格")
                    : icon("cold", "未加热", "在锅下放置点燃的炉灶或营火"));
        }
        String label = !heated ? "等待加热" : pct > 0 ? "烹煮中  " + pct + "%"
                : this.mealContainer.isEmpty() ? "等待食材" : "等待盛菜";
        String hint = switch (this.mealContainer) {
            case "" -> "左侧放入食材，右下方取出成品";
            case "minecraft:bowl" -> "在锅下方的容器槽放入碗";
            case "minecraft:glass_bottle" -> "在锅下方的容器槽放入玻璃瓶";
            case "minecraft:pumpkin" -> "在锅下方的容器槽放入南瓜";
            default -> "在锅下方的容器槽放入食谱指定的容器";
        };
        this.inventory.setItem(SLOT_PROGRESS, icon("progress_" + Math.round(pct * 0.08f), label, hint));
        this.lastPercent = pct;
        this.lastHeated = heated;
        this.lastContainer = this.mealContainer;
    }

    @Override
    public void changed() {
        this.heat.invalidate();
        this.inputsDirty = true;
        if (this.blockEntity.world != null) {
            ticker.wakeUp();
            markBlockEntityChanged();
        }
    }

    @Override
    public <C extends BlockEntityController> BlockEntityTicker<C> createBlockEntityTicker(CEWorld world, ImmutableBlockState state) {
        return createTickerHelper(ticker);
    }

    @Override
    public void onLoad() {
        LOADED.add(this, plugin);
        this.unloaded = false;
        this.heat.invalidate();
        this.inputsDirty = true;
        ticker.wakeUp();
        this.lastPercent = -1;
    }

    @Override
    public void onUnload() {
        LOADED.remove(this);
        this.unloaded = true;
        this.lookup = null;
        this.cachedMatch = null;
        closeViewersSafely();
    }

    @Override
    public void onRemove() {
        LOADED.remove(this);
        if (this.removed) return;
        this.removed = true;
        closeViewersSafely();
        List<ItemStack> drops = new ArrayList<>(STORAGE.length);
        for (int slot : STORAGE) {
            ItemStack st = this.inventory.getItem(slot);
            if (st != null && !st.isEmpty()) {
                drops.add(st);
            }
            this.inventory.setItem(slot, null);
        }
        if (this.blockEntity.world != null && GameRuleCompat.blockDrops(world())) {
            Location dropAt = centered(0.5);
            for (ItemStack st : drops) {
                world().dropItem(dropAt, st);
            }
            awardExperience(dropAt);
        } else {
            this.storedExperience = 0.0;
        }
    }

    @Override
    public void saveCustomData(CompoundTag tag) {
        CompoundTag data = new CompoundTag();
        data.putInt("cookTime", this.cookTime);
        if (cookTime > 0) data.putString("recipe", activeRecipeId);
        data.putInt("cookTimeTotal", this.cookTimeTotal);
        data.putString("container", this.mealContainer);
        data.putDouble("exp", this.storedExperience);
        for (int slot : STORAGE) {
            ItemStack st = this.inventory.getItem(slot);
            if (st != null && !st.isEmpty()) {
                data.putString(storageKey(slot), Items.encodeBytes(st));
            }
        }
        tag.put("kfd:cooking_pot", data);
    }

    @Override
    public void loadCustomData(CompoundTag tag) {
        for (int slot : STORAGE) {
            this.inventory.setItem(slot, null);
        }
        this.cookTime = 0;
        this.cookTimeTotal = 200;
        this.activeRecipeId = "";
        this.lookup = null;
        this.cachedMatch = null;
        this.inputsDirty = true;
        this.mealContainer = "";
        this.storedExperience = 0.0;
        CompoundTag data = tag.getCompound("kfd:cooking_pot");
        if (data == null) return;
        this.cookTime = Math.max(0, data.getInt("cookTime", 0));
        this.activeRecipeId = data.getString("recipe", "");
        this.cookTimeTotal = Math.max(20, data.getInt("cookTimeTotal", 200));
        this.mealContainer = data.getString("container", "");
        this.storedExperience = Math.max(0.0, data.getDouble("exp", 0.0));
        for (int slot : STORAGE) {
            if (data.containsKey(storageKey(slot))) {
                this.inventory.setItem(slot, Items.decodeBytes(data.getString(storageKey(slot))));
            }
        }
    }
}
