package ict.minesunshineone.farmersdelight.world;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.ArrayList;
import java.util.List;
import net.kaleidoscope.lib.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Villager;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.VillagerAcquireTradeEvent;
import org.bukkit.event.entity.VillagerCareerChangeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.persistence.PersistentDataType;

/** Adds Farmer's Delight crop/seed trades to Farmer villagers and Wandering Traders. */
public final class FarmerTradeListener implements Listener {
    private final KaleidoscopeFarmersDelightPlugin plugin;
    private final NamespacedKey seededKey;

    public FarmerTradeListener(KaleidoscopeFarmersDelightPlugin plugin) {
        this.plugin = plugin;
        this.seededKey = new NamespacedKey(plugin, "fd_trades_injected");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteractMerchant(PlayerInteractEntityEvent event) {
        if (!this.plugin.features().enabled("villager-trades")) return;
        if (!Bukkit.isOwnedByCurrentRegion(event.getRightClicked())) return;
        if (event.getRightClicked() instanceof Villager villager && villager.getProfession() == Villager.Profession.FARMER) {
            if (villager.getPersistentDataContainer().has(this.seededKey, PersistentDataType.BYTE)) return;
            injectFarmerTrades(villager);
        } else if (event.getRightClicked() instanceof WanderingTrader trader) {
            if (trader.getPersistentDataContainer().has(this.seededKey, PersistentDataType.BYTE)) return;
            injectTraderTrades(trader);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCareerChange(VillagerCareerChangeEvent event) {
        if (event.getProfession() != Villager.Profession.FARMER) {
            event.getEntity().getPersistentDataContainer().remove(this.seededKey);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAcquire(VillagerAcquireTradeEvent event) {
        if (!this.plugin.features().enabled("villager-trades")) return;
        if (event.getEntity() instanceof Villager villager && villager.getProfession() == Villager.Profession.FARMER
                && !villager.getPersistentDataContainer().has(this.seededKey, PersistentDataType.BYTE)) {
            injectFarmerTrades(villager);
        }
    }

    private void injectFarmerTrades(Villager villager) {
        List<MerchantRecipe> recipes = new ArrayList<>(villager.getRecipes());
        addSellTrade(recipes, FarmersDelightIds.NAMESPACE + ":cabbage", 16, 1, 16, 2);
        addSellTrade(recipes, FarmersDelightIds.NAMESPACE + ":tomato", 16, 1, 16, 2);
        addSellTrade(recipes, FarmersDelightIds.NAMESPACE + ":onion", 16, 1, 16, 2);
        addSellTrade(recipes, FarmersDelightIds.NAMESPACE + ":rice", 20, 1, 16, 2);
        villager.setRecipes(recipes);
        villager.getPersistentDataContainer().set(this.seededKey, PersistentDataType.BYTE, (byte) 1);
    }

    private void injectTraderTrades(WanderingTrader trader) {
        List<MerchantRecipe> recipes = new ArrayList<>(trader.getRecipes());
        addBuyTrade(recipes, 1, FarmersDelightIds.NAMESPACE + ":cabbage_seeds", 1, 12);
        addBuyTrade(recipes, 1, FarmersDelightIds.NAMESPACE + ":tomato_seeds", 1, 12);
        addBuyTrade(recipes, 1, FarmersDelightIds.NAMESPACE + ":onion", 1, 12);
        addBuyTrade(recipes, 1, FarmersDelightIds.NAMESPACE + ":rice", 1, 12);
        trader.setRecipes(recipes);
        trader.getPersistentDataContainer().set(this.seededKey, PersistentDataType.BYTE, (byte) 1);
    }

    private static void addSellTrade(List<MerchantRecipe> list, String itemId, int count, int emeralds, int maxUses, int xp) {
        ItemStack ing = Items.create(itemId, count);
        if (ing == null || ing.isEmpty()) return;
        MerchantRecipe recipe = new MerchantRecipe(new ItemStack(Material.EMERALD, emeralds), maxUses);
        recipe.addIngredient(ing);
        recipe.setVillagerExperience(xp);
        recipe.setExperienceReward(true);
        list.add(recipe);
    }

    private static void addBuyTrade(List<MerchantRecipe> list, int emeralds, String itemId, int count, int maxUses) {
        ItemStack out = Items.create(itemId, count);
        if (out == null || out.isEmpty()) return;
        MerchantRecipe recipe = new MerchantRecipe(out, maxUses);
        recipe.addIngredient(new ItemStack(Material.EMERALD, emeralds));
        list.add(recipe);
    }
}
