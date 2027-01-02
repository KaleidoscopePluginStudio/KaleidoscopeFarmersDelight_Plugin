package ict.minesunshineone.farmersdelight.block.behavior;

import ict.minesunshineone.farmersdelight.block.entity.BasketController;
import ict.minesunshineone.farmersdelight.block.entity.CabinetController;
import ict.minesunshineone.farmersdelight.block.entity.StorageController;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.behavior.EntityBlock;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.context.BlockPlaceContext;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryInteractEvent;

/** CraftEngine behavior for all Farmer's Delight Wood Cabinets. */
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
        if (!this.plugin.isEnabled() || !FdBehaviorGuards.isMainHand(context)) {
            return InteractionResult.PASS;
        }
        var hit = FdBehaviorGuards.interact(this.plugin, context, Flag.INTERACT);
        if (hit == null) return InteractionResult.FAIL;
        CabinetController controller = FdBehaviorGuards.controller(context, hit.pos(), CabinetController.class, this.controllerId);
        return controller != null && controller.open(hit.player())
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
        private static void guardStorage(InventoryInteractEvent event) {
            var holder = event.getView().getTopInventory().getHolder(false);
            if (holder instanceof CabinetController || holder instanceof BasketController) {
                StorageController storage = (StorageController) holder;
                if (!storage.isAccessibleTo(event.getWhoClicked())) {
                    event.setCancelled(true);
                    event.getWhoClicked().closeInventory();
                    return;
                }
                storage.changed();
            }
        }

        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onClick(InventoryClickEvent event) {
            guardStorage(event);
        }

        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onDrag(InventoryDragEvent event) {
            guardStorage(event);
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
