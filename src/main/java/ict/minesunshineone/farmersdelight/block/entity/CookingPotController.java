package ict.minesunshineone.farmersdelight.block.entity;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import ict.minesunshineone.farmersdelight.recipe.CookingPotRecipes;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kaleidoscope.lib.compat.GameRuleCompat;
import net.kaleidoscope.lib.item.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.block.entity.tick.BlockEntityTicker;
import net.momirealms.craftengine.core.world.CEWorld;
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

/**
 * Farmer's Delight Cooking Pot BlockEntity with 27-slot interactive GUI:
 * - Slots 1,2,3,10,11,12: 6 ingredient inputs (3x2 grid)
 * - Slot 14: Heat & cooking progress indicator
 * - Slot 15: Meal display slot (bulk cooked meal waiting for container or direct takeout)
 * - Slot 24: Container input slot (bowl / glass bottle)
 * - Slot 16: Served meal output slot
 */
public final class CookingPotController extends BlockEntityController implements InventoryHolder {
    public static final int[] INPUT_SLOTS = {1, 2, 3, 10, 11, 12};
    public static final int SLOT_PROGRESS = 14;
    public static final int SLOT_MEAL = 15;
    public static final int SLOT_OUTPUT = 16;
    public static final int SLOT_CONTAINER = 24;

    private final KaleidoscopeFarmersDelightPlugin plugin;
    private final Inventory inventory;
    private int cookTime;
    private int cookTimeTotal = 200;
    private String activeRecipeId = "";
    private String mealContainer = "";
    private double storedExperience;
    private int syncCounter;
    private boolean removed;
    private boolean unloaded;

    public CookingPotController(BlockEntity entity, KaleidoscopeFarmersDelightPlugin plugin) {
        super(entity);
        this.plugin = plugin;
        this.inventory = Bukkit.createInventory(this, 27, Component.text("厨锅", NamedTextColor.DARK_GRAY));
        fillDecorations();
        updateIndicator();
    }

    public static boolean isInteractiveSlot(int rawSlot) {
        if (rawSlot == SLOT_CONTAINER || rawSlot == SLOT_OUTPUT || rawSlot == SLOT_MEAL) {
            return true;
        }
        for (int s : INPUT_SLOTS) {
            if (s == rawSlot) return true;
        }
        return false;
    }

    private static ItemStack icon(String name, String label) {
        ItemStack item = Items.create("show:" + FarmersDelightIds.NAMESPACE + "/pot_ui/" + name, 1);
        return decorate(item == null ? new ItemStack(Material.LIGHT_GRAY_STAINED_GLASS_PANE) : item, label);
    }

    private static ItemStack tile(Material material) {
        return decorate(new ItemStack(material), "");
    }

    private static ItemStack decorate(ItemStack item, String label) {
        ItemMeta meta = item.getItemMeta();
        if (label.isEmpty()) meta.setHideTooltip(true);
        else meta.itemName(Component.text(label, NamedTextColor.WHITE));
        item.setItemMeta(meta);
        return item;
    }

    private void fillDecorations() {
        ItemStack border = tile(Material.BLACK_STAINED_GLASS_PANE);
        ItemStack divider = tile(Material.GRAY_STAINED_GLASS_PANE);
        for (int i = 0; i < 27; i++) {
            if (!isInteractiveSlot(i) && i != SLOT_PROGRESS) this.inventory.setItem(i, i % 9 == 4 ? divider : border);
        }
        this.inventory.setItem(6, icon("pot", "↓ 锅内菜肴"));
        this.inventory.setItem(7, icon("served", "↓ 取出成品"));
        this.inventory.setItem(25, icon("bowl", "← 盛菜容器"));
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

    @Override
    public Inventory getInventory() {
        return this.inventory;
    }

    public boolean isHeated() {
        return owned() && FarmersDelightIds.isHeated(location().getBlock());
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
        updateIndicator();
        player.openInventory(this.inventory);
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
        boolean heated = isHeated();
        CookingPotRecipes.Recipe match = heated ? findMatchingRecipe() : null;

        if (match != null && canAcceptMeal(match)) {
            this.cookTimeTotal = match.time();
            if (!match.id().equals(this.activeRecipeId)) {
                this.activeRecipeId = match.id();
                this.cookTime = 0;
            }
            this.cookTime++;
            Location top = location().add(0.5, 0.65, 0.5);
            ThreadLocalRandom rng = ThreadLocalRandom.current();
            if (rng.nextInt(12) == 0) {
                world().spawnParticle(Particle.BUBBLE_POP, top, 1, 0.15, 0.05, 0.15, 0.01);
            }
            if (this.cookTime % 45 == 0) {
                world().playSound(top, "kaleidoscope_farmersdelight:block.cooking_pot.boil", SoundCategory.BLOCKS, 0.45f, 1.0f);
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
            if (dirty) {
                changed();
            }
        }
    }

    private CookingPotRecipes.Recipe findMatchingRecipe() {
        List<ItemStack> inputs = new ArrayList<>(6);
        for (int s : INPUT_SLOTS) {
            ItemStack st = this.inventory.getItem(s);
            if (st != null && !st.isEmpty()) {
                inputs.add(st);
            }
        }
        if (inputs.isEmpty()) {
            return null;
        }
        return this.plugin.cookingPotRecipes().match(inputs);
    }

    private boolean canAcceptMeal(CookingPotRecipes.Recipe recipe) {
        ItemStack meal = this.inventory.getItem(SLOT_MEAL);
        if (meal == null || meal.isEmpty()) {
            return true;
        }
        if (!Items.id(meal).equals(recipe.result())) {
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

    public void updateIndicator() {
        boolean heated = this.blockEntity.world != null && isHeated();
        int pct = Math.round(progress() * 100f);
        ItemStack icon = icon(heated ? "heat" : "cold",
                !heated ? "未加热" : pct == 0 ? "已加热" : "烹煮中  " + pct + "%");
        ItemMeta meta = icon.getItemMeta();
        String hint = !heated ? "在锅下放置点燃的炉灶或营火" : this.mealContainer.isEmpty()
                ? "左侧放入食材，右侧取出成品" : "把碗或瓶放在菜肴下方";
        meta.lore(List.of(Component.text(hint, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
        icon.setItemMeta(meta);
        int filled = heated ? Math.round(progress() * 5f) : 0;
        for (int i = 0; i < 5; i++) {
            Material shade = i < filled ? Material.WHITE_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE;
            ItemStack old = this.inventory.getItem(19 + i);
            if (old == null || old.getType() != shade) this.inventory.setItem(19 + i, tile(shade));
        }
        this.inventory.setItem(SLOT_PROGRESS, icon);
    }

    public void changed() {
        if (this.blockEntity.world != null) {
            this.blockEntity.world.blockEntityChanged(this.blockEntity.pos);
        }
    }

    @Override
    public <C extends BlockEntityController> BlockEntityTicker<C> createBlockEntityTicker(CEWorld world, ImmutableBlockState state) {
        return createTickerHelper((BlockEntityTicker<CookingPotController>) (lvl, pos, st, ctrl) -> ctrl.tick());
    }

    @Override
    public void onLoad() {
        this.unloaded = false;
        fillDecorations();
        updateIndicator();
    }

    @Override
    public void onUnload() {
        this.unloaded = true;
        List.copyOf(this.inventory.getViewers()).forEach(org.bukkit.entity.HumanEntity::closeInventory);
    }

    @Override
    public void onRemove() {
        if (this.removed) return;
        this.removed = true;
        List.copyOf(this.inventory.getViewers()).forEach(org.bukkit.entity.HumanEntity::closeInventory);
        if (this.blockEntity.world != null && GameRuleCompat.blockDrops(world())) {
            Location dropAt = location().add(0.5, 0.5, 0.5);
            for (int slot : new int[]{1, 2, 3, 10, 11, 12, SLOT_MEAL, SLOT_CONTAINER, SLOT_OUTPUT}) {
                ItemStack st = this.inventory.getItem(slot);
                if (st != null && !st.isEmpty()) {
                    world().dropItem(dropAt, st);
                    this.inventory.setItem(slot, null);
                }
            }
            awardExperience(dropAt);
        }
    }

    @Override
    public void saveCustomData(CompoundTag tag) {
        CompoundTag data = new CompoundTag();
        data.putInt("cookTime", this.cookTime);
        data.putInt("cookTimeTotal", this.cookTimeTotal);
        data.putString("container", this.mealContainer);
        data.putDouble("exp", this.storedExperience);
        for (int slot : new int[]{1, 2, 3, 10, 11, 12, SLOT_MEAL, SLOT_CONTAINER, SLOT_OUTPUT}) {
            ItemStack st = this.inventory.getItem(slot);
            if (st != null && !st.isEmpty()) {
                data.putString("slot_" + slot, Items.encodeBytes(st));
            }
        }
        tag.put("kfd:cooking_pot", data);
    }

    @Override
    public void loadCustomData(CompoundTag tag) {
        for (int slot : new int[]{1, 2, 3, 10, 11, 12, SLOT_MEAL, SLOT_CONTAINER, SLOT_OUTPUT}) {
            this.inventory.setItem(slot, null);
        }
        this.cookTime = 0;
        this.cookTimeTotal = 200;
        this.mealContainer = "";
        this.storedExperience = 0.0;
        CompoundTag data = tag.getCompound("kfd:cooking_pot");
        if (data == null) return;
        this.cookTime = Math.max(0, data.getInt("cookTime", 0));
        this.cookTimeTotal = Math.max(20, data.getInt("cookTimeTotal", 200));
        this.mealContainer = data.getString("container", "");
        this.storedExperience = Math.max(0.0, data.getDouble("exp", 0.0));
        for (int slot : new int[]{1, 2, 3, 10, 11, 12, SLOT_MEAL, SLOT_CONTAINER, SLOT_OUTPUT}) {
            if (data.containsKey("slot_" + slot)) {
                this.inventory.setItem(slot, Items.decodeBytes(data.getString("slot_" + slot)));
            }
        }
    }
}
