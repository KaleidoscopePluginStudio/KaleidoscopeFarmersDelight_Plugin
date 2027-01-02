package ict.minesunshineone.farmersdelight.item;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kaleidoscope.lib.compat.RegistryCompat;
import net.kaleidoscope.lib.item.AnvilMaterialRepair;
import net.kaleidoscope.lib.plugin.EnchantmentSettings;
import net.kaleidoscope.lib.item.Items;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.Wolf;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/**
 * Handles Farmer's Delight special items:
 * - Rotten Tomato throwable projectile
 * - Milk Bottle, Hot Cocoa, Melon Juice, Melon Popsicle consumption effects
 * - Vanilla stew Nourishment hook (Mushroom Stew, Beetroot Soup, Rabbit Stew)
 * - Dog Food (wolves) & Horse Feed (horses/donkeys/mules/llamas)
 * - Knife Backstabbing enchantment & Anvil repair
 * - Handheld Skillet clang + knockback
 */
public final class FarmersDelightItemListener implements Listener {
    private static final Attribute MAX_HEALTH = RegistryCompat.maxHealth();

    private final KaleidoscopeFarmersDelightPlugin plugin;
    private final NamespacedKey rottenTomatoTag;
    private final NamespacedKey backstabbingKey;
    private volatile Enchantment backstabbingEnchantment;

    public FarmersDelightItemListener(KaleidoscopeFarmersDelightPlugin plugin) {
        this.plugin = plugin;
        this.rottenTomatoTag = new NamespacedKey(plugin, "rotten_tomato_proj");
        this.backstabbingKey = new NamespacedKey(FarmersDelightIds.NAMESPACE, "backstabbing");
    }

    /** Called via ConsumptionService when any entity finishes eating/drinking. */
    public void onConsumed(LivingEntity actor, ItemStack food) {
        if (!this.plugin.isEnabled() || actor == null || food == null || food.isEmpty()) {
            return;
        }
        if (!Bukkit.isOwnedByCurrentRegion(actor)) return;

        String id = Items.id(food);
        if (FarmersDelightIds.MILK_BOTTLE.equals(id)) {
            List<PotionEffect> active = new ArrayList<>(actor.getActivePotionEffects());
            if (!active.isEmpty()) {
                PotionEffect pick = active.get(ThreadLocalRandom.current().nextInt(active.size()));
                actor.removePotionEffect(pick.getType());
            }
            return;
        }
        if (FarmersDelightIds.HOT_COCOA.equals(id)) {
            List<PotionEffect> harmful = actor.getActivePotionEffects().stream()
                    .filter(e -> e.getType().getEffectCategory() == PotionEffectType.Category.HARMFUL)
                    .toList();
            if (!harmful.isEmpty()) {
                PotionEffect pick = harmful.get(ThreadLocalRandom.current().nextInt(harmful.size()));
                actor.removePotionEffect(pick.getType());
            }
            return;
        }
        if (FarmersDelightIds.MELON_JUICE.equals(id)) {
            AttributeInstance maxInst = MAX_HEALTH == null ? null : actor.getAttribute(MAX_HEALTH);
            double max = maxInst == null ? 20.0 : maxInst.getValue();
            if (actor.getHealth() > 0) {
                actor.setHealth(Math.min(max, actor.getHealth() + 2.0));
            }
            return;
        }
        if (FarmersDelightIds.MELON_POPSICLE.equals(id)) {
            actor.setFireTicks(0);
            return;
        }
        if (this.plugin.features().enabled("vanilla-soup-nourishment") && this.plugin.effects() != null) {
            if ("minecraft:mushroom_stew".equals(id) || "minecraft:beetroot_soup".equals(id)) {
                this.plugin.effects().apply(actor, FarmersDelightIds.NOURISHMENT, 3600, 0);
            } else if ("minecraft:rabbit_stew".equals(id)) {
                this.plugin.effects().apply(actor, FarmersDelightIds.NOURISHMENT, 6000, 0);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onThrowRottenTomato(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.useItemInHand() == Event.Result.DENY) return;
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack held = event.getItem();
        if (held == null || !FarmersDelightIds.ROTTEN_TOMATO.equals(Items.id(held))) return;

        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR || !Bukkit.isOwnedByCurrentRegion(player)) return;
        if (action == Action.RIGHT_CLICK_BLOCK && !player.isSneaking()
                && event.getClickedBlock() != null && event.getClickedBlock().getType().isInteractable()) {
            return;
        }
        event.setCancelled(true);
        Snowball proj = player.launchProjectile(Snowball.class);
        proj.setItem(held.asOne());
        proj.getPersistentDataContainer().set(this.rottenTomatoTag, PersistentDataType.BYTE, (byte) 1);
        player.getWorld().playSound(player.getLocation(), "kaleidoscope_farmersdelight:entity.rotten_tomato.throw", SoundCategory.PLAYERS, 0.5f, 0.9f);
        Items.consume(player, held);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRottenTomatoHit(ProjectileHitEvent event) {
        Projectile proj = event.getEntity();
        if (!proj.getPersistentDataContainer().has(this.rottenTomatoTag, PersistentDataType.BYTE)) return;
        if (event.getHitEntity() instanceof org.bukkit.entity.Raider && proj.getShooter() instanceof Player shooter) {
            net.kaleidoscope.lib.scheduler.SafeScheduler.runEntity(this.plugin, shooter,
                    () -> ict.minesunshineone.farmersdelight.progress.FarmProgress.award(shooter, "hit_raider_with_rotten_tomato"));
        }
        Location at = proj.getLocation();
        if (at.getWorld() == null) return;
        at.getWorld().playSound(at, "kaleidoscope_farmersdelight:entity.rotten_tomato.hit", SoundCategory.NEUTRAL, 0.8f, 1.0f);
        ItemStack icon = Items.create(FarmersDelightIds.ROTTEN_TOMATO, 1);
        if (icon != null) {
            at.getWorld().spawnParticle(Particle.ITEM, at, 8, 0.2, 0.2, 0.2, 0.08, icon);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFeedPet(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Player player = event.getPlayer();
        if (!Bukkit.isOwnedByCurrentRegion(player) || !Bukkit.isOwnedByCurrentRegion(event.getRightClicked())) return;
        ItemStack held = player.getInventory().getItemInMainHand();
        if (held.isEmpty()) return;
        String id = Items.id(held);

        if (FarmersDelightIds.DOG_FOOD.equals(id) && event.getRightClicked() instanceof Wolf wolf && wolf.isTamed()) {
            event.setCancelled(true);
            AttributeInstance maxInst = MAX_HEALTH == null ? null : wolf.getAttribute(MAX_HEALTH);
            double max = maxInst == null ? 20.0 : maxInst.getValue();
            wolf.setHealth(max);
            wolf.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 6000, 0));
            wolf.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 6000, 0));
            wolf.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 6000, 0));
            wolf.getWorld().spawnParticle(Particle.HEART, wolf.getLocation().add(0, 0.8, 0), 5, 0.3, 0.3, 0.3, 0);
            wolf.getWorld().playSound(wolf.getLocation(), Sound.ENTITY_GENERIC_EAT, SoundCategory.NEUTRAL, 0.8f, 1.0f);
            if (player.getGameMode() != GameMode.CREATIVE) {
                held.setAmount(held.getAmount() - 1);
                Items.give(player, new ItemStack(Material.BOWL));
            }
            return;
        }

        if (FarmersDelightIds.HORSE_FEED.equals(id) && event.getRightClicked() instanceof AbstractHorse horse && horse.isTamed()) {
            event.setCancelled(true);
            AttributeInstance maxInst = MAX_HEALTH == null ? null : horse.getAttribute(MAX_HEALTH);
            double max = maxInst == null ? 30.0 : maxInst.getValue();
            horse.setHealth(max);
            horse.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 6000, 1));
            horse.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 6000, 0));
            horse.getWorld().spawnParticle(Particle.HEART, horse.getLocation().add(0, 1.2, 0), 5, 0.4, 0.3, 0.4, 0);
            horse.getWorld().playSound(horse.getLocation(), Sound.ENTITY_HORSE_EAT, SoundCategory.NEUTRAL, 0.8f, 1.0f);
            Items.consume(player, held);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCombatHit(EntityDamageByEntityEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || !(event.getDamager() instanceof Player attacker)
                || !(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        ItemStack weapon = attacker.getInventory().getItemInMainHand();
        if (weapon.isEmpty()) return;
        String id = Items.id(weapon);

        // Handheld Skillet metallic bonk + knockback
        if (FarmersDelightIds.SKILLET.equals(id)) {
            target.getWorld().playSound(target.getLocation(), "kaleidoscope_farmersdelight:item.skillet.attack.strong", SoundCategory.PLAYERS, 0.9f, 1.0f);
            Vector push = target.getLocation().toVector().subtract(attacker.getLocation().toVector()).setY(0);
            if (push.lengthSquared() > 1.0E-6) {
                push.normalize().multiply(0.65).setY(0.25);
                if (Double.isFinite(push.getX()) && Double.isFinite(push.getZ())) {
                    target.setVelocity(target.getVelocity().add(push));
                }
            }
            return;
        }

        // Backstabbing enchantment bonus damage when striking from behind target's look vector
        if (!FarmersDelightIds.KNIFE_SET.contains(id) || !EnchantmentSettings.enabled("kaleidoscope_farmersdelight:backstabbing")) return;
        int level = backstabbingLevel(weapon);
        if (level > 0) {
            Vector targetLook = target.getLocation().getDirection().setY(0);
            Vector attackDir = target.getLocation().toVector().subtract(attacker.getLocation().toVector()).setY(0);
            if (targetLook.lengthSquared() > 1.0E-6 && attackDir.lengthSquared() > 1.0E-6
                    && targetLook.normalize().dot(attackDir.normalize()) > 0.5) {
                double bonusPerLevel = this.plugin.backstabbingBonusPerLevel();
                event.setDamage(event.getDamage() * (1.0 + bonusPerLevel * (1.0 + (level - 1) * 0.5)));
                target.getWorld().playSound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 1.0f, 1.2f);
            }
        }
    }

    private int backstabbingLevel(ItemStack weapon) {
        Enchantment cached = this.backstabbingEnchantment;
        if (cached == null) {
            cached = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(this.backstabbingKey);
            if (cached != null) {
                this.backstabbingEnchantment = cached;
            }
        }
        return cached == null ? 0 : weapon.getEnchantmentLevel(cached);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onKnifeAnvilRepair(PrepareAnvilEvent event) {
        ItemStack left = event.getInventory().getItem(0);
        if (left == null || left.isEmpty()) return;
        String leftId = Items.id(left);
        String repairMat = FarmersDelightIds.KNIFE_REPAIR_MATERIALS.get(leftId);
        if (repairMat == null) return;
        AnvilMaterialRepair.prepare(event, leftId, repairMat);
    }
}
