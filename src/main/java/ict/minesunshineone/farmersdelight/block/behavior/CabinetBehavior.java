package ict.minesunshineone.farmersdelight.block.behavior;

import ict.minesunshineone.farmersdelight.block.entity.CabinetController;
import ict.minesunshineone.farmersdelight.block.entity.BasketController;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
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
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

/** CraftEngine behavior for all 11 Farmer's Delight Wood Cabinets. */
public final class CabinetBehavior extends BukkitBlockBehavior implements EntityBlock {
    private final KaleidoscopeFarmersDelightPlugin plugin;
    private int controllerId;

    public CabinetBehavior(BlockDefinition definition, KaleidoscopeFarmersDelightPlugin plugin) {
        super(definition);
        this.plugin = plugin;
    }

    @Override
    public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
        var facing = state.<Direction>getProperty("facing");
        return facing != null ? state.with(facing, context.getHorizontalDirection().opposite()) : state;
    }

    @Override
    public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
        if (!this.plugin.isEnabled() || context.getPlayer() == null || context.getHand() != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        Player player = (Player) context.getPlayer().platformPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR) return InteractionResult.FAIL;
        World world = (World) context.getLevel().platformWorld();
        BlockPos pos = context.getClickedPos();
        Location loc = new Location(world, pos.x(), pos.y(), pos.z());
        if (!Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(loc)
                || !BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.INTERACT, loc)) {
            return InteractionResult.FAIL;
        }
        BlockEntity entity = context.getLevel().storageWorld().getBlockEntityAtIfLoaded(pos);
        if (entity == null) return InteractionResult.PASS;
        CabinetController controller = entity.controller.get(CabinetController.class, this.controllerId);
        return controller != null && controller.open(player)
                ? InteractionResult.SUCCESS_AND_CANCEL : InteractionResult.FAIL;
    }

    @Override
    public BlockEntityController createBlockEntityController(BlockEntity entity) {
        return new CabinetController(entity, this.plugin);
    }

    @Override
    public void initControllerId(int id) {
        this.controllerId = id;
    }

    public static final class CloseListener implements Listener {
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onClick(InventoryClickEvent event) {
            var holder = event.getView().getTopInventory().getHolder(false);
            if (holder instanceof CabinetController cabinet) {
                if (!cabinet.isAccessibleTo(event.getWhoClicked())) {
                    event.setCancelled(true);
                    event.getWhoClicked().closeInventory();
                    return;
                }
                cabinet.changed();
            } else if (holder instanceof BasketController basket) {
                if (!basket.isAccessibleTo(event.getWhoClicked())) {
                    event.setCancelled(true);
                    event.getWhoClicked().closeInventory();
                    return;
                }
                basket.changed();
            }
        }

        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onDrag(InventoryDragEvent event) {
            var holder = event.getView().getTopInventory().getHolder(false);
            if (holder instanceof CabinetController cabinet) {
                if (!cabinet.isAccessibleTo(event.getWhoClicked())) {
                    event.setCancelled(true);
                    event.getWhoClicked().closeInventory();
                    return;
                }
                cabinet.changed();
            } else if (holder instanceof BasketController basket) {
                if (!basket.isAccessibleTo(event.getWhoClicked())) {
                    event.setCancelled(true);
                    event.getWhoClicked().closeInventory();
                    return;
                }
                basket.changed();
            }
        }

        @EventHandler(priority = EventPriority.MONITOR)
        public void onClose(InventoryCloseEvent event) {
            var holder = event.getInventory().getHolder(false);
            if (holder instanceof CabinetController cabinet) {
                cabinet.onViewerClose(event.getPlayer());
            } else if (holder instanceof BasketController basket && basket.owned()) {
                basket.changed();
            }
        }
    }
}
