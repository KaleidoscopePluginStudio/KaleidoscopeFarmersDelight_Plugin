package ict.minesunshineone.farmersdelight.block.behavior;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import net.kaleidoscope.lib.compat.GameRuleCompat;
import net.kaleidoscope.lib.item.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.property.IntegerProperty;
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
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Farmer's Delight Feast blocks: serve bowl portions (or handheld rice rolls) step by step down to empty tray. */
public final class FeastBehavior extends BukkitBlockBehavior {
    private final String blockPath;
    private final int maxServings;
    private final boolean hasLeftovers;
    private final boolean requiresBowl;

    public FeastBehavior(BlockDefinition definition) {
        super(definition);
        this.blockPath = definition.id().value();
        this.maxServings = "rice_roll_medley_block".equals(this.blockPath) ? 8 : 4;
        this.hasLeftovers = !"stuffed_pumpkin_block".equals(this.blockPath);
        this.requiresBowl = !"rice_roll_medley_block".equals(this.blockPath);
    }

    @Override
    public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
        ImmutableBlockState next = state;
        var facing = next.<Direction>getProperty("facing");
        if (facing != null) {
            next = next.with(facing, context.getHorizontalDirection().opposite());
        }
        IntegerProperty servings = (IntegerProperty) next.<Integer>getProperty("servings");
        if (servings != null) {
            next = next.with(servings, this.maxServings);
        }
        return next;
    }

    @Override
    public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
        if (context.getPlayer() == null || context.getHand() != InteractionHand.MAIN_HAND) {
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

        IntegerProperty servingsProp = (IntegerProperty) state.<Integer>getProperty("servings");
        if (servingsProp == null) return InteractionResult.PASS;
        int servings = state.get(servingsProp);
        if (servings <= 0) {
            if (!BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.BREAK, loc)) {
                return InteractionResult.FAIL;
            }
            // Clear leftover empty tray and return bowl
            loc.getBlock().setType(Material.AIR, true);
            if (GameRuleCompat.blockDrops(world)) {
                world.dropItem(loc.clone().add(0.5, 0.3, 0.5), new ItemStack(Material.BOWL));
            }
            world.playSound(loc.clone().add(0.5, 0.3, 0.5), Sound.BLOCK_WOOD_BREAK, SoundCategory.BLOCKS, 0.8f, 1.0f);
            return InteractionResult.SUCCESS_AND_CANCEL;
        }

        ItemStack held = player.getInventory().getItemInMainHand();
        if (this.requiresBowl) {
            if (held.getType() != Material.BOWL) {
                player.sendActionBar(Component.text("需要用碗来盛取这份盛宴", NamedTextColor.YELLOW));
                return InteractionResult.SUCCESS_AND_CANCEL;
            }
        }

        int nextServings = servings - 1;
        if (nextServings <= 0 && !this.hasLeftovers
                && !BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.BREAK, loc)) {
            return InteractionResult.FAIL;
        }

        if (nextServings > 0 || this.hasLeftovers) {
            if (!CraftEngineBlocks.place(loc, state.with(servingsProp, nextServings), false)) {
                return InteractionResult.FAIL;
            }
        } else {
            loc.getBlock().setType(Material.AIR, true);
        }

        if (this.requiresBowl && player.getGameMode() != GameMode.CREATIVE) {
            held.setAmount(held.getAmount() - 1);
        }

        String servingId = servingItemId(servings);
        ItemStack dish = Items.create(servingId, 1);
        if (dish != null && !dish.isEmpty()) {
            player.getInventory().addItem(dish).values().forEach(left -> world.dropItemNaturally(player.getLocation(), left));
        }
        world.playSound(loc.clone().add(0.5, 0.3, 0.5), Sound.ITEM_ARMOR_EQUIP_GENERIC, SoundCategory.BLOCKS, 0.8f, 1.0f);
        return InteractionResult.SUCCESS_AND_CANCEL;
    }

    private String servingItemId(int currentServings) {
        if ("rice_roll_medley_block".equals(this.blockPath)) {
            if (currentServings > 5) return FarmersDelightIds.NAMESPACE + ":kelp_roll_slice";
            if (currentServings > 2) return FarmersDelightIds.NAMESPACE + ":salmon_roll";
            return FarmersDelightIds.NAMESPACE + ":cod_roll";
        }
        String base = this.blockPath.endsWith("_block")
                ? this.blockPath.substring(0, this.blockPath.length() - "_block".length())
                : this.blockPath;
        return FarmersDelightIds.NAMESPACE + ":" + base;
    }
}
