package ict.minesunshineone.farmersdelight.block.entity;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import ict.minesunshineone.farmersdelight.recipe.CookingPotRecipes;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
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
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** The menu uses a 9x3 chest; only the nine real stacks belong to the block entity. */
public final class CookingPotController extends BlockEntityController implements InventoryHolder {
    public static final int[] INPUT_SLOTS = {1, 2, 3, 10, 11, 12};
    public static final int SLOT_PROGRESS = 4;
    public static final int SLOT_BOOK = 9;
    public static final int SLOT_HEAT = 20;
    public static final int SLOT_MEAL = 6;
    public static final int SLOT_CONTAINER = 23;
    public static final int SLOT_OUTPUT = 25;
    private static final int[] STORAGE = {1, 2, 3, 10, 11, 12, SLOT_MEAL, SLOT_CONTAINER, SLOT_OUTPUT};

    // These keys also form the contract with the offline converter. Never use new GUI indices on disk.
    static String storageKey(int slot) {
        return "slot_" + switch (slot) {
            case SLOT_MEAL -> 15;
            case SLOT_CONTAINER -> 24;
            case SLOT_OUTPUT -> 16;
            default -> slot;
        };
    }

    private final KaleidoscopeFarmersDelightPlugin plugin;
    private final Inventory inventory;
    private final SleepingBlockEntityTicker<CookingPotController> ticker =
            new SleepingBlockEntityTicker<>((level, pos, state, controller) -> controller.tick());
    private CookingPotRecipes.Lookup lookup;
    private int cookTime;
    private int cookTimeTotal = 200;
    private String activeRecipeId = "";
    private String mealContainer = "";
    private double storedExperience;
    private int syncCounter;
    private int heatCheckCooldown;
    private boolean cachedHeated;
    private int lastPercent = -1;
    private boolean lastHeated;
    private String lastContainer;
    private boolean removed;
    private boolean unloaded;

    public CookingPotController(BlockEntity entity, KaleidoscopeFarmersDelightPlugin plugin) {
        super(entity);
        this.plugin = plugin;
        // Overlay the chest slots only. The title and player inventory remain native text.
        Component panel = Component.text("\ue000\ue001\ue002", NamedTextColor.WHITE)
                .font(net.kyori.adventure.key.Key.key(FarmersDelightIds.NAMESPACE, "cooking_pot"));
        this.inventory = Bukkit.createInventory(this, 27, Component.empty().append(panel)
                .append(Component.text("厨锅", NamedTextColor.DARK_GRAY)));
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
                if (player.getLocation().distanceSquared(pos.clone().add(0.5, 0.5, 0.5)) <= 64
                        && BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.INTERACT, pos)) {
                    open(player);
                }
            });
        }, null);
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

    public boolean isAccessibleTo(org.bukkit.entity.HumanEntity viewer) {
        if (!owned() || viewer == null || !Bukkit.isOwnedByCurrentRegion(viewer) || viewer.getWorld() != world()) {
            return false;
        }
        return viewer.getLocation().distanceSquared(location().add(0.5, 0.5, 0.5)) <= 64.0;
    }

    private void closeViewersSafely() {
        for (org.bukkit.entity.HumanEntity viewer : List.copyOf(this.inventory.getViewers())) {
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

    public boolean isHeated() {
        if (!owned()) return false;
        this.cachedHeated = FarmersDelightIds.isHeated(location().getBlock());
        this.heatCheckCooldown = this.cachedHeated ? 5 : 10;
        return this.cachedHeated;
    }

    private boolean checkHeatedThrottled() {
        if (--this.heatCheckCooldown <= 0) {
            this.cachedHeated = FarmersDelightIds.isHeated(location().getBlock());
            this.heatCheckCooldown = (this.cachedHeated || this.cookTime > 0) ? 5 : 10;
        }
        return this.cachedHeated;
    }

    public float progress() {
        return this.cookTimeTotal > 0 ? Math.min(1f, (float) this.cookTime / this.cookTimeTotal) : 0f;
    }

    public ItemStack mealSnapshot() {
        ItemStack meal = this.inventory.getItem(SLOT_MEAL);
        return meal == null || meal.isEmpty() ? ItemStack.empty() : meal.clone();
    }

    public String requiredContainer() {
        return this.mealContainer;
    }

    public List<ItemStack> inputSnapshot() {
        List<ItemStack> out = new ArrayList<>(6);
        for (int s : INPUT_SLOTS) {
            ItemStack st = this.inventory.getItem(s);
            if (st != null && !st.isEmpty()) out.add(st.clone());
        }
        return out;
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
        if (player.getGameMode() != GameMode.CREATIVE) {
            held.setAmount(held.getAmount() - 1);
        }
        player.getInventory().addItem(served).values().forEach(left -> world().dropItemNaturally(player.getLocation(), left));
        awardExperience(player.getLocation());
        world().playSound(location().add(0.5, 0.5, 0.5), Sound.ITEM_ARMOR_EQUIP_GENERIC, SoundCategory.BLOCKS, 0.8f, 1.0f);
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
        if (lookup == null) lookup = plugin.cookingPotRecipes().new Lookup();
        CookingPotRecipes.Recipe match = lookup.resolve(inventory, INPUT_SLOTS);
        int previousTime = cookTime;
        boolean canCook = match != null && canAcceptMeal(match);
        if (canCook && checkHeatedThrottled()) {
            this.cookTimeTotal = match.time();
            if (!match.id().equals(this.activeRecipeId)) {
                this.activeRecipeId = match.id();
                this.cookTime = 0;
            }
            this.cookTime++;
            boolean bubble = ThreadLocalRandom.current().nextInt(12) == 0;
            boolean boil = cookTime % 45 == 0;
            if (bubble || boil) {
                Location top = location().add(0.5, 0.65, 0.5);
                if (bubble) world().spawnParticle(Particle.BUBBLE_POP, top, 1, 0.15, 0.05, 0.15, 0.01);
                if (boil) world().playSound(top, "kaleidoscope_farmersdelight:block.cooking_pot.boil", SoundCategory.BLOCKS, 0.45f, 1.0f);
            }
            if (this.cookTime >= this.cookTimeTotal) {
                finishRecipe(match);
                this.cookTime = 0;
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
            if (lookup.empty()) lookup = null;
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

    public void changed() {
        this.heatCheckCooldown = 0;
        if (this.blockEntity.world != null) {
            ticker.wakeUp();
            this.blockEntity.world.blockEntityChanged(this.blockEntity.pos);
        }
    }

    @Override
    public <C extends BlockEntityController> BlockEntityTicker<C> createBlockEntityTicker(CEWorld world, ImmutableBlockState state) {
        return createTickerHelper(ticker);
    }

    @Override
    public void onLoad() {
        this.unloaded = false;
        this.heatCheckCooldown = 0;
        ticker.wakeUp();
        this.lastPercent = -1;
    }

    @Override
    public void onUnload() {
        this.unloaded = true;
        this.lookup = null;
        closeViewersSafely();
    }

    @Override
    public void onRemove() {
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
            Location dropAt = location().add(0.5, 0.5, 0.5);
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
