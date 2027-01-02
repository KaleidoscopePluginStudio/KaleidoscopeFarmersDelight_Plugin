package ict.minesunshineone.farmersdelight.fluid;

import net.kaleidoscope.lib.block.LoadedControllers;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.kaleidoscope.lib.block.ItemDisplaySlots;
import net.kaleidoscope.lib.block.WorkstationController;
import net.kaleidoscope.lib.fluid.FluidPort;
import net.kaleidoscope.lib.fluid.FluidTank;
import net.kaleidoscope.lib.hud.BlockHudSnapshot;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.plugin.AddonPlugin;
import net.kaleidoscope.lib.recipe.CraftingPolicy;
import net.kaleidoscope.lib.recipe.FluidContainers;
import net.kaleidoscope.lib.recipe.ItemPolicy;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.block.entity.render.element.BlockEntityElement;
import net.momirealms.craftengine.core.block.entity.tick.BlockEntityTicker;
import net.momirealms.craftengine.core.block.entity.tick.SleepingBlockEntityTicker;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.world.CEWorld;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One tank and two real hopper slots. Fluid and inventory are committed on the same region thread. */
public final class JugController extends WorkstationController implements FluidPort.Storage {
    private static final LoadedControllers<JugController> LOADED = new LoadedControllers<>();
    public static void clearLoaded() { LOADED.clear(); }
    public static void wakeAll() {
        LOADED.onRegions(controller -> {
            if (!controller.initialized) {
                controller.shell = Items.create(controller.id, 1);
                controller.initialized = controller.shell != null;
            }
            controller.shownGeneration = Long.MIN_VALUE;
            controller.cachedHud = null;
            controller.ticker.wakeUp();
        });
    }

    static final int CAPACITY = 16 * BUCKET;
    private final FluidTank tank = new FluidTank(CAPACITY);
    private final SleepingBlockEntityTicker<JugController> ticker =
            new SleepingBlockEntityTicker<>((world, pos, state, controller) -> controller.tick());
    private final String id;
    private final ItemDisplaySlots liquid;
    // Most stored jugs are never attached to a hopper. Build the native inventory on first access.
    private JugHopper hopper;
    // The shell is private and never mutated after placement; only its fluid and slots are live.
    private ItemStack shell;
    private String encodedShell;
    private boolean initialized, removed, unloaded, suppress;
    private int shownAmount = -1;
    private String shownFluid;
    private long shownGeneration = Long.MIN_VALUE;
    private FluidContainers.Mapping shownDefinition;
    private Item tintedModel;
    private BlockHudSnapshot cachedHud;
    private FluidContainers.Mapping hudDefinition;
    private int hudAmount;
    private String hudFluid;

    JugController(BlockEntity entity, AddonPlugin owner) {
        super(entity, owner, "jug");
        id = entity.blockState.owner().value().id().asString();
        liquid = ItemDisplaySlots.forContainer(owner, entity.pos, 1);
    }
    private boolean live() {
        if (!initialized || removed || unloaded || shell == null || !sourceOwned()) return false;
        var chunk = blockEntity.world.getChunkAtIfLoaded(blockEntity.pos);
        return chunk != null && chunk.getBlockEntity(blockEntity.pos.asLong()) == blockEntity
                && chunk.getBlockState(blockEntity.pos) == blockEntity.blockState;
    }
    boolean owned() { return !delivering() && live(); }
    private boolean ready() { return live() && !CraftEngine.instance().isReloading() && ItemPolicy.usable(id); }
    Object container() {
        if (!owned()) return null;
        if (hopper == null) hopper = new JugHopper(this);
        return hopper.handle;
    }
    @Override public String fluid() { return tank.fluid(); }
    @Override public int amount() { return tank.amount(); }
    @Override public int capacity() { return tank.capacity(); }
    @Override public boolean insertExact(String id, int volume, boolean simulate) {
        if (delivering() || !ready() || FluidContainers.storage().byFluid(id) == null || !tank.insertExact(id, volume, simulate)) return false;
        if (!simulate) changed();
        return true;
    }
    @Override public boolean extractExact(String id, int volume, boolean simulate) {
        if (delivering() || !ready() || !tank.extractExact(id, volume, simulate)) return false;
        if (!simulate) changed();
        return true;
    }
    static String describe(FluidPort port) {
        var mapping = FluidContainers.storage().byFluid(port.fluid());
        String label = port.amount() == 0 ? "空" : mapping != null ? mapping.label() : port.fluid();
        return label + "  " + port.amount() + " / " + port.capacity() + " mB";
    }
    public BlockHudSnapshot hud() {
        var mapping = FluidContainers.storage().byFluid(fluid());
        if (cachedHud != null && hudAmount == amount() && fluid().equals(hudFluid) && hudDefinition == mapping) return cachedHud;
        hudAmount = amount();
        hudFluid = fluid();
        hudDefinition = mapping;
        int color = 0xFF000000 | (mapping == null ? 0x80B8D4 : mapping.rgb());
        return cachedHud = BlockHudSnapshot.builder(BlockHudSnapshot.tr("block." + id.replace(':', '.'), "储液罐"))
                .accentColor(color).bar("液量", amount() / (float) capacity(), color, describe(this))
                .line("上方输入 · 下方输出 · 空手取回物品", 0xFFB0ACA4).build();
    }

    private record Change(FluidTank.Exchange exchange, ItemStack output) { }
    private FluidTank.Exchange plan(ItemStack input, boolean automation) {
        if (input.isEmpty()) return null;
        String source = Items.id(input);
        if (!ItemPolicy.usable(source)) return null;
        var plan = tank.plan(source, FluidContainers.storage());
        if (plan == null || !CraftingPolicy.allowedResult(plan.result()) || !ItemPolicy.usable(plan.result())) return null;
        // An ID alone cannot represent vintage, ownership, enchantments or nested inventory.
        if (automation && hopper != null) return hopper.matches(source, input, plugin.contentGeneration()) ? plan : null;
        var original = Items.create(source, 1);
        return original != null && original.isSimilar(input) ? plan : null;
    }
    private Change prepare(ItemStack input, boolean automation) {
        var plan = plan(input, automation);
        if (plan == null) return null;
        var output = Items.create(plan.result(), 1);
        return output != null && plan.result().equals(Items.id(output)) ? new Change(plan, output) : null;
    }
    @Override public void interact(Player player) {
        if (!owned() || !Bukkit.isOwnedByCurrentRegion(player) || player.getGameMode() == GameMode.SPECTATOR) return;
        var held = player.getInventory().getItemInMainHand().clone();
        if (held.isEmpty()) {
            if (!outputs.isEmpty()) returnItems(player, outputs, 1);
            else if (!inputs.isEmpty()) returnItems(player, inputs, 1);
            else message(player, describe(this));
            return;
        }
        if (CraftEngine.instance().isReloading() || !ItemPolicy.usable(id)) return;
        var change = prepare(held, false);
        if (change == null) { message(player, describe(this) + " · 容器、容量或物品数据不匹配"); return; }
        var plan = change.exchange();
        BooleanSupplier valid = () -> ready() && plan.valid(FluidContainers.storage())
                && ItemPolicy.usable(held) && ItemPolicy.usable(plan.result()) && CraftingPolicy.allowedResult(plan.result());
        BooleanSupplier commit = () -> plan.commit(FluidContainers.storage());
        boolean done;
        if (player.getGameMode() == GameMode.CREATIVE) done = claimConfirmed(player, List.of(), valid, commit);
        else if (held.getAmount() == 1) done = replaceHand(player, EquipmentSlot.HAND, held, change.output(), valid, commit);
        else done = exchangeConfirmed(player, EquipmentSlot.HAND, change.output(), valid, commit);
        if (done) {
            ict.minesunshineone.farmersdelight.progress.FarmProgress.Counter.TRANSFERS.increment(player);
            message(player, describe(this));
            player.getWorld().playSound(player.getLocation(), plan.pouring() ? "minecraft:item.bucket.empty" : "minecraft:item.bucket.fill", .65f, 1f);
        }
    }
    @Override public boolean begin() { return false; }
    @Override public boolean insert(ItemStack stack) { return false; }
    ItemStack slot(int slot) {
        var list = slot == 0 ? inputs : outputs;
        return list.isEmpty() ? ItemStack.empty() : list.getFirst();
    }
    void slot(int slot, ItemStack value) {
        var list = slot == 0 ? inputs : outputs;
        list.clear();
        if (!value.isEmpty()) list.add(ItemStackUtils.ensureCraftItemStack(value));
        changed();
    }
    boolean accepts(ItemStack stack) {
        if (delivering() || !ready() || !inputs.isEmpty() && !inputs.getFirst().isSimilar(stack)) return false;
        // Native hoppers probe both canPlace methods. The output is materialized only at commit;
        // a missing output never consumes the staged input, which remains retrievable by hand.
        return plan(stack, true) != null;
    }
    void inventoryChanged() {
        inputs.removeIf(ItemStack::isEmpty);
        outputs.removeIf(ItemStack::isEmpty);
        changed();
    }
    private boolean processOne() {
        var input = inputs.getFirst();
        var out = outputs.isEmpty() ? null : outputs.getFirst();
        if (out != null && out.getAmount() >= Math.min(64, out.getMaxStackSize())) return false;
        var change = prepare(input, true);
        if (change == null || out != null && !out.isSimilar(change.output())) return false;
        var next = ItemStackUtils.ensureCraftItemStack(change.output());
        if (out != null) next.setAmount(out.getAmount() + 1);
        if (!change.exchange().commit(FluidContainers.storage())) return false;
        input.subtract(1);
        if (input.isEmpty()) inputs.clear();
        outputs.clear(); outputs.add(next);
        changed();
        return true;
    }
    @Override protected void processChanged() {
        // Draining the last output changes inventory but neither the surface nor the next recipe.
        if (!inputs.isEmpty() || shownAmount != amount() || !fluid().equals(shownFluid)) ticker.wakeUp();
    }
    @Override public <C extends BlockEntityController> BlockEntityTicker<C> createBlockEntityTicker(CEWorld world, ImmutableBlockState state) {
        return createTickerHelper(ticker);
    }
    @Override public void tick() {
        if (!initialized || shell == null) { ticker.sleep(); return; }
        if (CraftEngine.instance().isReloading() || !owned()) return;
        boolean more = !inputs.isEmpty() && ItemPolicy.usable(id) && processOne() && !inputs.isEmpty();
        render();
        if (!more) ticker.sleep();
    }
    @Override public boolean hasElement() { return true; }
    @Override public void gatherElements(Consumer<BlockEntityElement> consumer) { consumer.accept(liquid); }
    private void render() {
        int volume = amount();
        if (volume == 0) {
            if (shownAmount > 0) liquid.publish(List.of());
            shownAmount = 0;
            shownFluid = "";
            return;
        }
        var definition = FluidContainers.storage().byFluid(fluid());
        long generation = plugin.contentGeneration();
        if (tintedModel == null || shownGeneration != generation || shownDefinition != definition) {
            ItemStack model = Items.create("show:" + plugin.namespace() + "/jug_liquid", 1);
            if (model == null) {
                liquid.publish(List.of());
                tintedModel = null;
                shownAmount = -1;
                return;
            }
            int rgb = definition == null ? 0x80B8D4 : definition.rgb();
            model.editMeta(LeatherArmorMeta.class, meta -> meta.setColor(Color.fromRGB(rgb)));
            tintedModel = ItemStackUtils.wrap(model);
            shownDefinition = definition;
            shownGeneration = generation;
        } else if (shownAmount == volume && fluid().equals(shownFluid)) return;
        shownAmount = volume;
        shownFluid = fluid();
        float height = 10.5f / 16 * volume / capacity();
        liquid.publishScaled(new ItemDisplaySlots.Draw(new ItemDisplaySlots.Appearance(tintedModel,
                new Vector3f(1, height, 1), new Quaternionf(), (byte) 0, "minecraft:lava".equals(fluid()) ? 0xF000F0 : -1),
                new Vector3f(0, height / 2 - 7f / 16, 0)));
    }
    @Override public void onLoad() {
        LOADED.add(this, plugin);
        unloaded = false;
        liquid.activate();
        if (!initialized && !JugItemBehavior.placing(blockEntity)) {
            shell = Items.create(id, 1);
            initialized = shell != null;
        }
        shownGeneration = Long.MIN_VALUE;
        ticker.wakeUp();
    }
    @Override public void onUnload() {
        LOADED.remove(this);
        unloaded = true;
        tintedModel = null;
        cachedHud = null;
        liquid.deactivate();
    }
    @Override public void loadCustomDataFromItem(Item item) {
        var stack = ((ItemStack) item.platformItem()).asOne();
        var contents = JugItemBehavior.read(stack, id);
        shell = contents.amount() == 0 ? stack : JugItemBehavior.write(stack, new FluidTank(CAPACITY));
        encodedShell = null;
        tank.restore(contents.fluid(), contents.amount());
        initialized = true;
        changed();
    }
    @Override protected void saveProcess(CompoundTag data) {
        data.putString("fluid", fluid());
        data.putInt("amount_mb", amount());
        if (shell != null) {
            if (encodedShell == null) encodedShell = Items.encodeBytes(shell);
            data.putString("shell", encodedShell);
        }
    }
    @Override protected void loadProcess(CompoundTag data) {
        tank.restore(data.getString("fluid", ""), data.getInt("amount_mb", 0));
        if (inputs.size() > 1 || outputs.size() > 1 || pending != null || remainder != null
                || !validStack(slot(0)) || !validStack(slot(1))) throw new IllegalArgumentException("Invalid jug inventory");
        encodedShell = data.containsKey("shell") ? data.getString("shell") : null;
        shell = encodedShell != null ? Items.decodeBytes(encodedShell, 64_000) : Items.create(id, 1);
        if (shell != null && JugItemBehavior.readStoredShell(shell, id).amount() != 0) throw new IllegalArgumentException("Invalid jug shell");
        initialized = shell != null;
        processChanged();
    }
    private static boolean validStack(ItemStack stack) {
        return stack.isEmpty() || stack.getAmount() <= Math.min(64, stack.getMaxStackSize());
    }
    void suppress(boolean value) { suppress = value; }
    @Override public void onRemove() {
        LOADED.remove(this);
        if (removed) return;
        removed = true;
        liquid.deactivate();
        if (suppress || !initialized) suppressDrops();
        else if (shell != null) outputs.add(JugItemBehavior.write(shell, tank));
        super.onRemove();
    }
}
