package ict.minesunshineone.farmersdelight.block;

import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.plugin.KaleidoscopeFarmersDelightPlugin;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import net.kaleidoscope.lib.scheduler.SafeScheduler;
import net.kaleidoscope.lib.ui.input.AnvilTextPrompt;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.momirealms.craftengine.bukkit.api.event.FurnitureBreakEvent;
import net.momirealms.craftengine.bukkit.api.event.FurnitureInteractEvent;
import net.momirealms.craftengine.core.entity.furniture.Furniture;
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
    private final NamespacedKey signOwnerKey;
    private final NamespacedKey signTextKey;
    private final NamespacedKey signColorKey;
    private final NamespacedKey signGlowKey;
    private final NamespacedKey signWaxKey;

    public CanvasSignListener(KaleidoscopeFarmersDelightPlugin plugin) {
        this.plugin = plugin;
        this.signOwnerKey = new NamespacedKey(plugin, "canvas_sign_owner");
        this.signTextKey = new NamespacedKey(plugin, "canvas_sign_text");
        this.signColorKey = new NamespacedKey(plugin, "canvas_sign_color");
        this.signGlowKey = new NamespacedKey(plugin, "canvas_sign_glow");
        this.signWaxKey = new NamespacedKey(plugin, "canvas_sign_wax");
    }

    private static boolean isCanvasSign(Furniture furniture) {
        if (furniture == null) return false;
        String id = furniture.id().asString();
        return id.startsWith(FarmersDelightIds.NAMESPACE + ":") && id.endsWith("canvas_sign");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(FurnitureInteractEvent event) {
        Furniture furniture = event.furniture();
        if (!isCanvasSign(furniture)) return;
        Player player = event.player();
        if (player == null || player.getGameMode() == GameMode.SPECTATOR || !Bukkit.isOwnedByCurrentRegion(player)) {
            return;
        }
        Location loc = event.location();
        if (loc == null || loc.getWorld() == null || !Bukkit.isOwnedByCurrentRegion(loc)) return;

        UUID ownerId = furniture.uuid();
        TextDisplay existing = findTextDisplay(loc, ownerId);
        boolean waxed = existing != null && existing.getPersistentDataContainer().getOrDefault(this.signWaxKey, PersistentDataType.BYTE, (byte) 0) != 0;
        ItemStack held = player.getInventory().getItemInMainHand();

        if (held.getType() == Material.HONEYCOMB && !waxed) {
            TextDisplay td = existing != null ? existing : spawnTextDisplay(loc, ownerId, furniture.id().value().contains("hanging"));
            td.getPersistentDataContainer().set(this.signWaxKey, PersistentDataType.BYTE, (byte) 1);
            if (player.getGameMode() != GameMode.CREATIVE) held.setAmount(held.getAmount() - 1);
            loc.getWorld().playSound(loc, Sound.ITEM_HONEYCOMB_WAX_ON, SoundCategory.BLOCKS, 1.0f, 1.0f);
            player.sendActionBar(Component.text("画布告示牌已涂蜡锁定", NamedTextColor.GOLD));
            event.setCancelled(true);
            return;
        }

        if (waxed) {
            player.sendActionBar(Component.text("画布告示牌已涂蜡锁定", NamedTextColor.GRAY));
            event.setCancelled(true);
            return;
        }

        if (held.getType() == Material.GLOW_INK_SAC) {
            TextDisplay td = existing != null ? existing : spawnTextDisplay(loc, ownerId, furniture.id().value().contains("hanging"));
            td.getPersistentDataContainer().set(this.signGlowKey, PersistentDataType.BYTE, (byte) 1);
            refreshDisplay(td);
            if (player.getGameMode() != GameMode.CREATIVE) held.setAmount(held.getAmount() - 1);
            loc.getWorld().playSound(loc, Sound.ITEM_GLOW_INK_SAC_USE, SoundCategory.BLOCKS, 1.0f, 1.0f);
            event.setCancelled(true);
            return;
        }

        if (held.getType() == Material.INK_SAC) {
            if (existing != null) {
                existing.getPersistentDataContainer().set(this.signGlowKey, PersistentDataType.BYTE, (byte) 0);
                refreshDisplay(existing);
                if (player.getGameMode() != GameMode.CREATIVE) held.setAmount(held.getAmount() - 1);
                loc.getWorld().playSound(loc, Sound.ITEM_INK_SAC_USE, SoundCategory.BLOCKS, 1.0f, 1.0f);
                event.setCancelled(true);
            }
            return;
        }

        Integer dyeRgb = DYE_RGB.get(held.getType());
        if (dyeRgb != null) {
            TextDisplay td = existing != null ? existing : spawnTextDisplay(loc, ownerId, furniture.id().value().contains("hanging"));
            td.getPersistentDataContainer().set(this.signColorKey, PersistentDataType.INTEGER, dyeRgb);
            refreshDisplay(td);
            if (player.getGameMode() != GameMode.CREATIVE) held.setAmount(held.getAmount() - 1);
            loc.getWorld().playSound(loc, Sound.ITEM_DYE_USE, SoundCategory.BLOCKS, 1.0f, 1.0f);
            event.setCancelled(true);
            return;
        }

        String currentText = existing == null ? ""
                : existing.getPersistentDataContainer().getOrDefault(this.signTextKey, PersistentDataType.STRING, "");
        boolean hanging = furniture.id().value().contains("hanging");
        event.setCancelled(true);
        AnvilTextPrompt.open(player, "编辑画布告示牌（用 | 换行）", currentText, input -> {
            SafeScheduler.runRegion(this.plugin, loc, () -> {
                if (!this.plugin.isEnabled() || !Bukkit.isOwnedByCurrentRegion(loc)) return;
                String cleaned = input == null ? "" : input.trim();
                if (cleaned.isEmpty()) {
                    TextDisplay td = findTextDisplay(loc, ownerId);
                    if (td != null) td.remove();
                    return;
                }
                TextDisplay td = findTextDisplay(loc, ownerId);
                if (td == null) {
                    td = spawnTextDisplay(loc, ownerId, hanging);
                }
                td.getPersistentDataContainer().set(this.signTextKey, PersistentDataType.STRING, cleaned);
                refreshDisplay(td);
                loc.getWorld().playSound(loc, Sound.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundCategory.BLOCKS, 0.7f, 1.1f);
            });
        }, () -> { });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(FurnitureBreakEvent event) {
        Furniture furniture = event.furniture();
        if (!isCanvasSign(furniture)) return;
        Location loc = event.location();
        if (loc == null || loc.getWorld() == null || !Bukkit.isOwnedByCurrentRegion(loc)) return;
        TextDisplay td = findTextDisplay(loc, furniture.uuid());
        if (td != null) {
            td.remove();
        }
    }

    private TextDisplay findTextDisplay(Location loc, UUID ownerId) {
        String wanted = ownerId.toString();
        Collection<Entity> entities = loc.getWorld().getNearbyEntities(loc, 1.5, 1.5, 1.5, e -> e instanceof TextDisplay);
        for (Entity e : entities) {
            if (e instanceof TextDisplay td && wanted.equals(td.getPersistentDataContainer().get(this.signOwnerKey, PersistentDataType.STRING))) {
                return td;
            }
        }
        return null;
    }

    private TextDisplay spawnTextDisplay(Location loc, UUID ownerId, boolean hanging) {
        double yOffset = hanging ? -0.35 : 0.78;
        Location spawnAt = loc.clone().add(0.0, yOffset, 0.0);
        return loc.getWorld().spawn(spawnAt, TextDisplay.class, td -> {
            td.setPersistent(true);
            td.setBillboard(Display.Billboard.FIXED);
            td.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            td.setAlignment(TextDisplay.TextAlignment.CENTER);
            td.setSeeThrough(false);
            td.setTransformation(new Transformation(
                    new Vector3f(0f, 0f, 0.09f),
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
