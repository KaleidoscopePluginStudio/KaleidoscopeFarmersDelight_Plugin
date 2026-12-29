package ict.minesunshineone.farmersdelight.block.behavior;

import ict.minesunshineone.farmersdelight.block.entity.StoveController;
import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.behavior.EntityBlock;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/** CraftEngine behavior for Farmer's Delight Stove: lit/extinguish toggle and 6-slot stovetop cooking. */
public final class StoveBehavior extends BukkitBlockBehavior implements EntityBlock {
    private final KaleidoscopeFarmersDelightPlugin plugin;
    private int controllerId;

    public StoveBehavior(BlockDefinition definition, KaleidoscopeFarmersDelightPlugin plugin) {
        super(definition);
        this.plugin = plugin;
    }

    @Override
    public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
        var facing = state.<Direction>getProperty("facing");
        var lit = state.<Boolean>getProperty("lit");
        ImmutableBlockState next = state;
        if (facing != null) {
            next = next.with(facing, context.getHorizontalDirection().opposite());
        }
        if (lit != null) {
            next = next.with(lit, Boolean.TRUE);
        }
        return next;
    }

    @Override
    public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
        if (!this.plugin.isEnabled() || context.getPlayer() == null || context.getHand() != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        Player player = (Player) context.getPlayer().platformPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR) {
            return InteractionResult.FAIL;
        }
        World world = (World) context.getLevel().platformWorld();
        BlockPos pos = context.getClickedPos();
        Location loc = new Location(world, pos.x(), pos.y(), pos.z());
        if (!Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(loc)
                || !BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.INTERACT, loc)) {
            return InteractionResult.FAIL;
        }

        ItemStack held = player.getInventory().getItemInMainHand();
        var litProp = state.<Boolean>getProperty("lit");
        boolean lit = litProp != null && Boolean.TRUE.equals(state.get(litProp));

        // Ignite unlit stove
        if (!lit && (held.getType() == Material.FLINT_AND_STEEL || held.getType() == Material.FIRE_CHARGE)) {
            if (litProp != null) {
                if (!CraftEngineBlocks.place(loc, state.with(litProp, Boolean.TRUE), false)) {
                    return InteractionResult.FAIL;
                }
                world.playSound(loc.clone().add(0.5, 0.5, 0.5), Sound.ITEM_FLINTANDSTEEL_USE, SoundCategory.BLOCKS, 1.0f, 1.0f);
                if (player.getGameMode() != GameMode.CREATIVE) {
                    if (held.getType() == Material.FIRE_CHARGE) {
                        held.setAmount(held.getAmount() - 1);
                    } else {
                        player.damageItemStack(EquipmentSlot.HAND, 1);
                    }
                }
                return InteractionResult.SUCCESS_AND_CANCEL;
            }
        }
        // The skillet uses an iron shovel carrier; let its item behavior place it on the stove.
        if (!held.isEmpty() && FarmersDelightIds.SKILLET.equals(context.getItem().id().asString())) {
            return InteractionResult.PASS;
        }
        // Extinguish lit stove with shovel or water bucket
        if (lit && (Tag.ITEMS_SHOVELS.isTagged(held.getType()) || held.getType() == Material.WATER_BUCKET)) {
            if (litProp != null) {
                if (!CraftEngineBlocks.place(loc, state.with(litProp, Boolean.FALSE), false)) {
                    return InteractionResult.FAIL;
                }
                world.playSound(loc.clone().add(0.5, 0.5, 0.5), Sound.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 0.8f, 1.0f);
                if (player.getGameMode() != GameMode.CREATIVE) {
                    if (held.getType() == Material.WATER_BUCKET) {
                        if (held.getAmount() <= 1) {
                            player.getInventory().setItemInMainHand(new ItemStack(Material.BUCKET));
                        } else {
                            held.setAmount(held.getAmount() - 1);
                            player.getInventory().addItem(new ItemStack(Material.BUCKET)).values()
                                    .forEach(left -> world.dropItemNaturally(player.getLocation(), left));
                        }
                    } else {
                        player.damageItemStack(EquipmentSlot.HAND, 1);
                    }
                }
                return InteractionResult.SUCCESS_AND_CANCEL;
            }
        }

        BlockEntity entity = context.getLevel().storageWorld().getBlockEntityAtIfLoaded(pos);
        if (entity == null) {
            return InteractionResult.PASS;
        }
        StoveController controller = entity.controller.get(StoveController.class, this.controllerId);
        if (controller == null) {
            return InteractionResult.PASS;
        }

        if (held.isEmpty()) {
            return controller.takeLastItem(player) ? InteractionResult.SUCCESS_AND_CANCEL : InteractionResult.PASS;
        }
        if (controller.addItem(player, held)) {
            return InteractionResult.SUCCESS_AND_CANCEL;
        }
        return InteractionResult.PASS;
    }

    @Override
    public BlockEntityController createBlockEntityController(BlockEntity entity) {
        return new StoveController(entity, this.plugin);
    }

    @Override
    public void initControllerId(int id) {
        this.controllerId = id;
    }
}
