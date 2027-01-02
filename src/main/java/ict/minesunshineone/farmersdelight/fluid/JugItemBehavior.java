package ict.minesunshineone.farmersdelight.fluid;

import java.util.List;
import java.util.UUID;
import net.kaleidoscope.lib.block.BlockControllers;
import net.kaleidoscope.lib.block.GuardedBlockItemBehavior;
import net.kaleidoscope.lib.fluid.FluidPort;
import net.kaleidoscope.lib.fluid.PortableFluidItem;
import net.momirealms.craftengine.core.world.BlockPos;
import net.kaleidoscope.lib.fluid.FluidTank;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.plugin.AddonPlugin;
import net.kaleidoscope.lib.recipe.ItemPolicy;
import net.kaleidoscope.lib.util.PreparedPlayerOutput;
import net.kyori.adventure.text.Component;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/** Sneak-use on a port moves one serving. Otherwise use the normal guarded placement path. */
public final class JugItemBehavior extends GuardedBlockItemBehavior implements PortableFluidItem {
    private record Placement(UUID world, long pos) { }
    private static final ThreadLocal<Placement> PLACING = new ThreadLocal<>();
    private static final NamespacedKey FLUID = new NamespacedKey("kaleidoscope_farmersdelight", "jug_fluid");
    private static final NamespacedKey AMOUNT = new NamespacedKey("kaleidoscope_farmersdelight", "jug_mb");
    private final AddonPlugin plugin;
    private final String id;

    public JugItemBehavior(Key id, AddonPlugin plugin) {
        super(id, id);
        this.id = id.asString();
        this.plugin = plugin;
    }
    static boolean placing(BlockEntity entity) {
        var placement = PLACING.get();
        return placement != null && entity.pos.asLong() == placement.pos && entity.world.world().uuid().equals(placement.world);
    }
    static FluidTank read(ItemStack stack, String expected) {
        if (stack.serializeAsBytes().length > 48_000) throw new IllegalArgumentException("Jug exceeds storage limit");
        return readStoredShell(stack, expected);
    }
    // Saved shells are already bounded by their base64 length. Do not serialize again on chunk load.
    static FluidTank readStoredShell(ItemStack stack, String expected) {
        if (stack.getAmount() != 1 || !expected.equals(Items.id(stack))) throw new IllegalArgumentException("Expected one jug");
        var tank = new FluidTank(JugController.CAPACITY);
        var data = stack.getItemMeta().getPersistentDataContainer();
        if (!data.has(FLUID) && !data.has(AMOUNT)) return tank;
        if (!data.has(FLUID, PersistentDataType.STRING) || !data.has(AMOUNT, PersistentDataType.INTEGER)) {
            throw new IllegalArgumentException("Incomplete jug contents");
        }
        tank.restore(data.get(FLUID, PersistentDataType.STRING), data.get(AMOUNT, PersistentDataType.INTEGER));
        return tank;
    }
    static ItemStack write(ItemStack template, FluidTank tank) {
        var result = template.asOne();
        if (!result.editMeta(meta -> {
            var data = meta.getPersistentDataContainer();
            var previous = data.get(FLUID, PersistentDataType.STRING);
            var previousAmount = data.get(AMOUNT, PersistentDataType.INTEGER);
            var existing = meta.lore();
            var lore = existing == null ? new java.util.ArrayList<Component>() : new java.util.ArrayList<>(existing);
            if (previous != null && previousAmount != null && !lore.isEmpty()
                    && lore.getLast().equals(line(previous, previousAmount))) lore.removeLast();
            if (tank.amount() > 0) lore.add(line(tank.fluid(), tank.amount()));
            meta.lore(lore);
            if (tank.amount() == 0) { data.remove(FLUID); data.remove(AMOUNT); }
            else {
                data.set(FLUID, PersistentDataType.STRING, tank.fluid());
                data.set(AMOUNT, PersistentDataType.INTEGER, tank.amount());
            }
        })) throw new IllegalStateException("Cannot encode jug");
        return result;
    }
    private static Component line(String fluid, int amount) {
        return Component.text(fluid + " · " + amount + " / " + JugController.CAPACITY + " mB", net.kyori.adventure.text.format.NamedTextColor.AQUA)
                .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false);
    }
    @Override public InteractionResult place(BlockPlaceContext context) {
        if (!plugin.isEnabled()) return InteractionResult.FAIL;
        try { read((ItemStack) context.getItem().platformItem(), id); }
        catch (IllegalArgumentException invalid) { return InteractionResult.FAIL; }
        var previous = PLACING.get();
        PLACING.set(new Placement(context.getLevel().uuid(), context.getClickedPos().asLong()));
        try { return super.place(context); }
        finally { if (previous == null) PLACING.remove(); else PLACING.set(previous); }
    }
    @Override public InteractionResult useOnBlock(UseOnContext context) {
        if (context.getPlayer() == null || !context.getPlayer().isSecondaryUseActive()) return super.useOnBlock(context);
        var world = (World) context.getLevel().platformWorld();
        var pos = context.getClickedPos();
        var port = BlockControllers.existing(world, pos, FluidPort.class);
        return port == null ? super.useOnBlock(context) : transferToPort(context, pos, port);
    }
    @Override public InteractionResult transferToPort(UseOnContext context, BlockPos pos, FluidPort port) {
        var world = (World) context.getLevel().platformWorld();
        if (context.getPlayer() == null || BlockControllers.existing(world, pos, FluidPort.class) != port) return InteractionResult.FAIL;
        Player actor = (Player) context.getPlayer().platformPlayer();
        if (!Bukkit.isOwnedByCurrentRegion(actor) || actor.getWorld() != world || actor.getGameMode() == GameMode.SPECTATOR
                || !plugin.isEnabled() || !ItemPolicy.usable(id) || CraftEngine.instance().isReloading()
                || !BukkitCraftEngine.instance().antiGriefProvider().test(actor, Flag.INTERACT, BlockControllers.location(world, pos))) {
            return InteractionResult.FAIL;
        }
        var hand = context.getHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.HAND : EquipmentSlot.OFF_HAND;
        var held = actor.getInventory().getItem(hand).clone();
        FluidTank tank;
        try { tank = read(held, id); } catch (IllegalArgumentException invalid) { return InteractionResult.FAIL; }
        // Empty hand-held jug draws; a filled one pours. A full receiver must never reverse direction.
        boolean pour = tank.amount() > 0;
        int amount = port.serving();
        if (port instanceof FluidPort.Storage) amount = Math.min(amount, pour ? tank.amount() : port.amount());
        return transfer(actor, world, pos, port, hand, held, tank, amount, pour);
    }
    private InteractionResult transfer(Player actor, World world, BlockPos pos, FluidPort port,
                                       EquipmentSlot hand, ItemStack held, FluidTank tank, int amount, boolean pour) {
        String fluid = pour ? tank.fluid() : port.fluid();
        if (pour ? !tank.extractExact(fluid, amount, false) || !port.insertExact(fluid, amount, true)
                : !tank.insertExact(fluid, amount, false) || !port.extractExact(fluid, amount, true)) {
            actor.sendActionBar(Component.text("无法转移：请检查容器、液体种类和剩余容量"));
            return InteractionResult.SUCCESS_AND_CANCEL;
        }
        var after = write(held, tank);
        java.util.function.BooleanSupplier valid = () -> !CraftEngine.instance().isReloading()
                && BlockControllers.existing(world, pos, FluidPort.class) == port
                && (pour ? port.insertExact(fluid, amount, true) : port.extractExact(fluid, amount, true));
        if (PreparedPlayerOutput.replaceHand(actor, hand, held, after, List.of(), plugin, valid,
                () -> valid.getAsBoolean() && (pour ? port.insertExact(fluid, amount, false) : port.extractExact(fluid, amount, false)))) {
            ict.minesunshineone.farmersdelight.progress.FarmProgress.Counter.TRANSFERS.increment(actor);
            actor.sendActionBar(Component.text(JugController.describe(tank)));
        }
        return InteractionResult.SUCCESS_AND_CANCEL;
    }
}
