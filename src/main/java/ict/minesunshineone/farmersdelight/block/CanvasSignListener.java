package ict.minesunshineone.farmersdelight.block;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import net.kaleidoscope.lib.scheduler.SafeScheduler;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import net.kaleidoscope.lib.ui.input.AnvilTextPrompt;
import net.kaleidoscope.lib.ui.input.SignTextPrompt;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.momirealms.craftengine.bukkit.api.event.FurniturePlaceEvent;
import net.momirealms.craftengine.bukkit.entity.furniture.BukkitFurniture;
import net.momirealms.craftengine.bukkit.api.event.FurnitureInteractEvent;
import net.momirealms.craftengine.core.entity.furniture.Furniture;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

/**
 * Low-state-budget interactive Canvas Signs (all 17 colors x standing/wall/hanging/wall_hanging = 68 upstream variants
 * represented as 34 CraftEngine furniture definitions with 0 block states):
 * - Right-click opens AnvilTextPrompt to edit text (use '|' for line breaks)
 * - Right-click with Dye tints text color; Glow Ink Sac toggles glow; Honeycomb waxes/locks sign
 * - Automatically cleans up attached TextDisplay on furniture break
 */
public final class CanvasSignListener implements Listener {
    private static final Map<Material, Integer> DYE_RGB = Map.ofEntries(
            Map.entry(Material.WHITE_DYE, 0xF9FFFE),
            Map.entry(Material.ORANGE_DYE, 0xF9801D),
            Map.entry(Material.MAGENTA_DYE, 0xC74EBD),
            Map.entry(Material.LIGHT_BLUE_DYE, 0x3AB3DA),
            Map.entry(Material.YELLOW_DYE, 0xFED83D),
            Map.entry(Material.LIME_DYE, 0x80C71F),
            Map.entry(Material.PINK_DYE, 0xF38BAA),
            Map.entry(Material.GRAY_DYE, 0x474F52),
            Map.entry(Material.LIGHT_GRAY_DYE, 0x9D9D97),
            Map.entry(Material.CYAN_DYE, 0x169C9C),
            Map.entry(Material.PURPLE_DYE, 0x8932B8),
            Map.entry(Material.BLUE_DYE, 0x3C44AA),
            Map.entry(Material.BROWN_DYE, 0x835432),
            Map.entry(Material.GREEN_DYE, 0x5E7C16),
            Map.entry(Material.RED_DYE, 0xB02E26),
            Map.entry(Material.BLACK_DYE, 0x1D1D21)
    );

    private final KaleidoscopeFarmersDelightPlugin plugin;
    private final CanvasSignSupports supports;
    private final NamespacedKey signOwnerKey;
    private final NamespacedKey signTextKey;
    private final NamespacedKey signColorKey;
    private final NamespacedKey signGlowKey;
    private final NamespacedKey signWaxKey;

    public CanvasSignListener(KaleidoscopeFarmersDelightPlugin plugin, CanvasSignSupports supports) {
        this.supports = supports;
        this.plugin = plugin;
        this.signOwnerKey = new NamespacedKey(plugin, "canvas_sign_owner");
        this.signTextKey = new NamespacedKey(plugin, "canvas_sign_text");
        this.signColorKey = new NamespacedKey(plugin, "canvas_sign_color");
        this.signGlowKey = new NamespacedKey(plugin, "canvas_sign_glow");
        this.signWaxKey = new NamespacedKey(plugin, "canvas_sign_wax");
    }

    static boolean isCanvasSign(Furniture furniture) {
        if (furniture == null) return false;
        String id = furniture.id().asString();
        return id.startsWith(FarmersDelightIds.NAMESPACE + ":") && id.endsWith("canvas_sign");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(FurniturePlaceEvent event) {
        var furniture = event.furniture();
        if (!isCanvasSign(furniture)) return;
        var player = event.player();
        Location loc = furniture.location().clone();
        boolean attached = furniture.currentVariant().name().equals("ceiling") && supports.centerChain(
                loc.getBlock(), player.getYaw(), player.isSneaking());
        // Wait until CE has committed the placement and consumed the item.
        SafeScheduler.runEntityDelayed(plugin, player, () -> {
            if (!Bukkit.isOwnedByCurrentRegion(loc) || !furniture.isValid() || player.getWorld() != loc.getWorld()
                    || player.getLocation().distanceSquared(loc) > 64) return;
            if (attached) furniture.setVariant("ceiling_attached", true);
            if (player.getOpenInventory().getType() == org.bukkit.event.inventory.InventoryType.CRAFTING)
                edit(player, furniture, loc, "", false);
        }, 1L);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(FurnitureInteractEvent event) {
        BukkitFurniture furniture = event.furniture();
        if (!isCanvasSign(furniture)) return;
        Player player = event.player();
        if (player == null || player.getGameMode() == GameMode.SPECTATOR || !Bukkit.isOwnedByCurrentRegion(player)) {
            return;
        }
        Location loc = furniture.location().clone();
        if (loc == null || loc.getWorld() == null || !Bukkit.isOwnedByCurrentRegion(loc)) return;

        if (!mayEdit(player, loc)) {
            event.setCancelled(true);
            return;
        }
        if (CanvasSignItemBehavior.extend(event)) {
            event.setCancelled(true);
            return;
        }
        UUID ownerId = furniture.uuid();
        TextDisplay existing = findTextDisplay(loc, ownerId);
        boolean waxed = existing != null && existing.getPersistentDataContainer().getOrDefault(this.signWaxKey, PersistentDataType.BYTE, (byte) 0) != 0;
        ItemStack held = event.hand() == InteractionHand.MAIN_HAND
                ? player.getInventory().getItemInMainHand() : player.getInventory().getItemInOffHand();

        event.setCancelled(true);
        if (waxed) {
            player.sendActionBar(Component.text("画布告示牌已涂蜡锁定", NamedTextColor.GRAY));
            return;
        }
        String currentText = existing == null ? ""
                : existing.getPersistentDataContainer().getOrDefault(this.signTextKey, PersistentDataType.STRING, "");
        Material material = held.getType();
        Integer dye = DYE_RGB.get(material);
        boolean ink = material == Material.GLOW_INK_SAC || material == Material.INK_SAC;
        if ((material == Material.HONEYCOMB || ink || dye != null) && Items.key(held).equals(Items.vanillaKey(material))) {
            Sound sound;
            if (material == Material.HONEYCOMB) {
                var td = existing != null ? existing : spawnTextDisplay(loc, furniture);
                td.getPersistentDataContainer().set(signWaxKey, PersistentDataType.BYTE, (byte) 1);
                sound = Sound.ITEM_HONEYCOMB_WAX_ON;
                player.sendActionBar(Component.text("画布告示牌已涂蜡锁定", NamedTextColor.GOLD));
            } else {
                if (currentText.isBlank()) return;
                var data = existing.getPersistentDataContainer();
                if (ink) {
                    boolean glow = material == Material.GLOW_INK_SAC;
                    if ((data.getOrDefault(signGlowKey, PersistentDataType.BYTE, (byte) 0) != 0) == glow) return;
                    data.set(signGlowKey, PersistentDataType.BYTE, glow ? (byte) 1 : (byte) 0);
                    sound = glow ? Sound.ITEM_GLOW_INK_SAC_USE : Sound.ITEM_INK_SAC_USE;
                } else {
                    if (dye.equals(data.getOrDefault(signColorKey, PersistentDataType.INTEGER, 0x1D1D21))) return;
                    data.set(signColorKey, PersistentDataType.INTEGER, dye);
                    sound = Sound.ITEM_DYE_USE;
                }
                refreshDisplay(existing);
            }
            Items.consume(player, held);
            loc.getWorld().playSound(loc, sound, SoundCategory.BLOCKS, 1.0f, 1.0f);
            return;
        }
        edit(player, furniture, loc, currentText, material == Material.FEATHER && "minecraft:feather".equals(Items.id(held)));
    }

    private static boolean mayEdit(Player player, Location loc) {
        return Bukkit.isOwnedByCurrentRegion(player) && player.isOnline() && !player.isDead()
                && player.getGameMode() != GameMode.SPECTATOR && player.getGameMode() != GameMode.ADVENTURE
                && player.getWorld() == loc.getWorld() && player.getLocation().distanceSquared(loc) <= 64
                && BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.INTERACT, loc);
    }

    private void edit(Player player, BukkitFurniture furniture, Location loc, String currentText, boolean quick) {
        UUID ownerId = furniture.uuid();
        java.util.function.Consumer<String> save = input -> {
            SafeScheduler.runRegion(this.plugin, loc, () -> {
                if (!plugin.isEnabled() || !Bukkit.isOwnedByCurrentRegion(loc) || !mayEdit(player, loc)
                        || !furniture.isValid() || !loc.equals(furniture.location())) return;
                TextDisplay current = findTextDisplay(loc, ownerId);
                if (current != null && current.getPersistentDataContainer().has(signWaxKey, PersistentDataType.BYTE)) return;
                String latest = current == null ? "" : current.getPersistentDataContainer().getOrDefault(signTextKey, PersistentDataType.STRING, "");
                if (!currentText.equals(latest)) return;
                String cleaned = input == null ? "" : input.trim();
                if (cleaned.isEmpty()) {
                    if (current != null) current.remove();
                    return;
                }
                TextDisplay td = current == null ? spawnTextDisplay(loc, furniture) : current;
                td.getPersistentDataContainer().set(this.signTextKey, PersistentDataType.STRING, cleaned);
                refreshDisplay(td);
                loc.getWorld().playSound(loc, Sound.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundCategory.BLOCKS, 0.7f, 1.1f);
            });
        };
        if (quick && SignTextPrompt.tryOpen(plugin, player, currentText.replace('|', '\n'),
                value -> save.accept(value.replace('\n', '|')))) return;
        AnvilTextPrompt.open(player, "编辑画布告示牌（用 | 换行）", currentText, save, () -> { });
    }

    static void clearText(org.bukkit.plugin.Plugin plugin, BukkitFurniture furniture) {
        Location loc = furniture.location();
        if (!Bukkit.isOwnedByCurrentRegion(loc)) return;
        var key = new NamespacedKey(plugin, "canvas_sign_owner");
        String owner = furniture.uuid().toString();
        for (var td : loc.getWorld().getNearbyEntitiesByType(TextDisplay.class, loc, 1.5)) {
            if (Bukkit.isOwnedByCurrentRegion(td) && owner.equals(td.getPersistentDataContainer().get(key, PersistentDataType.STRING))) td.remove();
        }
    }

    private TextDisplay findTextDisplay(Location loc, UUID ownerId) {
        String wanted = ownerId.toString();
        Collection<Entity> entities = loc.getWorld().getNearbyEntities(loc, 1.5, 1.5, 1.5, e -> e instanceof TextDisplay);
        for (Entity e : entities) {
            if (e instanceof TextDisplay td && Bukkit.isOwnedByCurrentRegion(td) && wanted.equals(td.getPersistentDataContainer().get(this.signOwnerKey, PersistentDataType.STRING))) {
                return td;
            }
        }
        return null;
    }

    private TextDisplay spawnTextDisplay(Location loc, Furniture furniture) {
        UUID ownerId = furniture.uuid();
        boolean hanging = furniture.id().value().endsWith("hanging_canvas_sign");
        boolean wall = furniture.currentVariant().name().equals("wall");
        double vertical = hanging ? (wall ? -.24 : -.74) : (wall ? -.055 : .76);
        double forward = hanging ? .073 : (wall ? -.395 : .052);
        Location spawnAt = loc.clone().add(0, vertical, 0);
        spawnAt.add(spawnAt.getDirection().multiply(forward));
        return loc.getWorld().spawn(spawnAt, TextDisplay.class, td -> {
            td.setPersistent(true);
            td.setBillboard(Display.Billboard.FIXED);
            td.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            td.setAlignment(TextDisplay.TextAlignment.CENTER);
            td.setSeeThrough(false);
            td.setTransformation(new Transformation(
                    new Vector3f(),
                    new AxisAngle4f(0, 0, 1, 0),
                    new Vector3f(0.45f, 0.45f, 0.45f),
                    new AxisAngle4f(0, 0, 1, 0)
            ));
            td.getPersistentDataContainer().set(this.signOwnerKey, PersistentDataType.STRING, ownerId.toString());
            td.getPersistentDataContainer().set(this.signColorKey, PersistentDataType.INTEGER, 0x1D1D21);
        });
    }

    private void refreshDisplay(TextDisplay td) {
        String raw = td.getPersistentDataContainer().getOrDefault(this.signTextKey, PersistentDataType.STRING, "");
        int rgb = td.getPersistentDataContainer().getOrDefault(this.signColorKey, PersistentDataType.INTEGER, 0x1D1D21);
        boolean glow = td.getPersistentDataContainer().getOrDefault(this.signGlowKey, PersistentDataType.BYTE, (byte) 0) != 0;
        String formatted = raw.replace("|", "\n");
        td.text(Component.text(formatted, TextColor.color(rgb)));
        td.setShadowed(glow);
        if (glow) {
            td.setBrightness(new Display.Brightness(15, 15));
        } else {
            td.setBrightness(null);
        }
    }
}
