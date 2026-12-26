package ict.minesunshineone.farmersdelight.block.behavior;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import net.kaleidoscope.lib.item.Items;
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
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Farmer's Delight Pie blocks (4 bites): right-click to eat (with Speed I) or slice with any knife into pie slices. */
public final class PieBehavior extends BukkitBlockBehavior {
    private final String sliceItemId;

    public PieBehavior(BlockDefinition definition) {
        super(definition);
        String blockName = definition.id().value();
        this.sliceItemId = FarmersDelightIds.NAMESPACE + ":" + blockName + "_slice";
    }

    @Override
    public ImmutableBlockState updateStateForPlacement(BlockPlaceContext context, ImmutableBlockState state) {
        var facing = state.<Direction>getProperty("facing");
        return facing != null ? state.with(facing, context.getHorizontalDirection()) : state;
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

        IntegerProperty bitesProp = (IntegerProperty) state.<Integer>getProperty("bites");
        if (bitesProp == null) return InteractionResult.PASS;
        int bites = state.get(bitesProp);
        ItemStack held = player.getInventory().getItemInMainHand();

        if (FarmersDelightIds.isAnyKnife(held)) {
            if (!BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.BREAK, loc)) {
                return InteractionResult.FAIL;
            }
            if (!advanceBite(loc, state, bitesProp, bites)) {
                return InteractionResult.FAIL;
            }
            ItemStack slice = Items.create(this.sliceItemId, 1);
            if (slice != null && !slice.isEmpty()) {
                world.dropItem(loc.clone().add(0.5, 0.3, 0.5), slice);
            }
            if (player.getGameMode() != GameMode.CREATIVE) {
                player.damageItemStack(EquipmentSlot.HAND, 1);
            }
            world.playSound(loc.clone().add(0.5, 0.3, 0.5), Sound.BLOCK_WOOL_BREAK, SoundCategory.BLOCKS, 0.8f, 0.8f);
            return InteractionResult.SUCCESS_AND_CANCEL;
        }

        if (player.getFoodLevel() >= 20 && player.getGameMode() != GameMode.CREATIVE) {
            return InteractionResult.PASS;
        }
        if (bites >= 3 && !BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.BREAK, loc)) {
            return InteractionResult.FAIL;
        }
        if (!advanceBite(loc, state, bitesProp, bites)) {
            return InteractionResult.FAIL;
        }
        player.setFoodLevel(Math.min(20, player.getFoodLevel() + 3));
        player.setSaturation(Math.min(player.getFoodLevel(), player.getSaturation() + 1.8f));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 600, 0, false, false));
        world.playSound(loc.clone().add(0.5, 0.3, 0.5), Sound.ENTITY_GENERIC_EAT, SoundCategory.PLAYERS, 0.8f, 1.0f);
        return InteractionResult.SUCCESS_AND_CANCEL;
    }

    private static boolean advanceBite(Location loc, ImmutableBlockState state, IntegerProperty bitesProp, int bites) {
        if (bites < 3) {
            return CraftEngineBlocks.place(loc, state.with(bitesProp, bites + 1), false);
        }
        loc.getBlock().setType(Material.AIR, true);
        return true;
    }
}
