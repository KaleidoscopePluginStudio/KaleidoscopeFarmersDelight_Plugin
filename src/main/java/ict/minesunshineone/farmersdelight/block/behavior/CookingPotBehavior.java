package ict.minesunshineone.farmersdelight.block.behavior;

import ict.minesunshineone.farmersdelight.block.entity.CookingPotController;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.PlayerInventory;

/** CraftEngine behavior and GUI guard listener for Farmer's Delight Cooking Pot. */
public final class CookingPotBehavior extends CookwareBehavior {
    private final KaleidoscopeFarmersDelightPlugin plugin;
    private int controllerId;

    public CookingPotBehavior(BlockDefinition definition, KaleidoscopeFarmersDelightPlugin plugin) {
        super(definition, true);
        this.plugin = plugin;
    }

    @Override
    public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
        if (!this.plugin.isEnabled() || !FdBehaviorGuards.isMainHand(context)) {
            return InteractionResult.PASS;
        }
        var hit = FdBehaviorGuards.interact(this.plugin, context, Flag.INTERACT);
        if (hit == null) return InteractionResult.FAIL;
        CookingPotController controller = FdBehaviorGuards.controller(context, hit.pos(), CookingPotController.class, this.controllerId);
        if (controller == null) return InteractionResult.PASS;

        if (controller.tryServeInWorld(hit.player(), hit.player().getInventory().getItemInMainHand())) {
            return InteractionResult.SUCCESS_AND_CANCEL;
        }
        return controller.open(hit.player()) ? InteractionResult.SUCCESS_AND_CANCEL : InteractionResult.FAIL;
    }

    @Override
    public BlockEntityController createBlockEntityController(BlockEntity entity) {
        return new CookingPotController(entity, this.plugin);
    }

    @Override
    public void initControllerId(int id) {
        this.controllerId = id;
    }

    /** Protects decorative/indicator/meal slots inside the Cooking Pot GUI and awards XP when taking served meals. */
    public static final class GuiListener implements Listener {
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onClick(InventoryClickEvent event) {
            Inventory top = event.getView().getTopInventory();
            if (!(top.getHolder(false) instanceof CookingPotController pot)) {
                return;
            }
            if (!pot.isAccessibleTo(event.getWhoClicked())) {
                event.setCancelled(true);
                event.getWhoClicked().closeInventory();
                return;
            }
            int raw = event.getRawSlot();
            // Allow direct hotbar/offhand swaps only within the player inventory.
            // Shift transfers and double-click collection can cross inventories from either side.
            boolean swap = event.getClick() == ClickType.NUMBER_KEY || event.getClick() == ClickType.SWAP_OFFHAND;
            if (swap && event.getAction() == InventoryAction.HOTBAR_SWAP
                    && raw >= top.getSize() && event.getClickedInventory() instanceof PlayerInventory) {
                return;
            }
            if (swap || event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY
                    || event.getClick() == ClickType.DOUBLE_CLICK) {
                event.setCancelled(true);
                return;
            }
            if (raw == CookingPotController.SLOT_BOOK) {
                event.setCancelled(true);
                if (event.getClick() == ClickType.LEFT && event.getWhoClicked() instanceof Player player
                        && (event.getCursor() == null || event.getCursor().isEmpty())) pot.browseRecipes(player);
                return;
            }
            if (raw >= 0 && raw < top.getSize()) {
                if (!CookingPotController.isInteractiveSlot(raw)) {
                    event.setCancelled(true);
                    return;
                }
                if (raw == CookingPotController.SLOT_CONTAINER
                        && event.getCursor() != null && !event.getCursor().isEmpty()
                        && !pot.requiredContainer().isEmpty()
                        && !pot.requiredContainer().equals(Items.id(event.getCursor()))) {
                    event.setCancelled(true);
                    return;
                }
                if (raw == CookingPotController.SLOT_MEAL) {
                    // Meal preview slot cannot be directly placed into; if container is required, require bowl/bottle
                    if (event.getCursor() != null && !event.getCursor().isEmpty()) {
                        event.setCancelled(true);
                        return;
                    }
                    if (!pot.requiredContainer().isEmpty()) {
                        event.setCancelled(true);
                        return;
                    }
                    if (event.getCurrentItem() != null && !event.getCurrentItem().isEmpty()) {
                        pot.awardExperience(event.getWhoClicked().getLocation());
                    }
                }
                if (raw == CookingPotController.SLOT_OUTPUT) {
                    if (event.getCursor() != null && !event.getCursor().isEmpty()) {
                        event.setCancelled(true);
                        return;
                    }
                    if (event.getCurrentItem() != null && !event.getCurrentItem().isEmpty()) {
                        pot.awardExperience(event.getWhoClicked().getLocation());
                    }
                }
                pot.changed();
            }
        }

        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onDrag(InventoryDragEvent event) {
            if (!(event.getView().getTopInventory().getHolder(false) instanceof CookingPotController pot)) {
                return;
            }
            if (!pot.isAccessibleTo(event.getWhoClicked())) {
                event.setCancelled(true);
                event.getWhoClicked().closeInventory();
                return;
            }
            for (int raw : event.getRawSlots()) {
                if (raw >= 0 && raw < 27 && (!CookingPotController.isInteractiveSlot(raw)
                        || raw == CookingPotController.SLOT_OUTPUT || raw == CookingPotController.SLOT_MEAL)) {
                    event.setCancelled(true);
                    return;
                }
            }
            // The cursor is the remainder AFTER dragging; it can be empty even for an invalid deposit.
            var deposited = event.getNewItems().get(CookingPotController.SLOT_CONTAINER);
            if (deposited != null && !deposited.isEmpty() && !pot.requiredContainer().isEmpty()
                    && !pot.requiredContainer().equals(Items.id(deposited))) {
                event.setCancelled(true);
                return;
            }
            for (int raw : event.getRawSlots()) {
                if (raw >= 0 && raw < event.getView().getTopInventory().getSize()) {
                    pot.changed();
                    break;
                }
            }
        }
    }
}
