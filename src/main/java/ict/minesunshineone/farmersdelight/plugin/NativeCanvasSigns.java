package ict.minesunshineone.farmersdelight.plugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashSet;
import java.util.regex.Pattern;
import net.kaleidoscope.lib.plugin.ContentInstaller;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import org.bukkit.plugin.Plugin;

/** New placements only. Keep the furniture definitions and callbacks for signs in existing worlds. */
final class NativeCanvasSigns {
    private static final String NS = FarmersDelightIds.NAMESPACE + ":";
    private static final Pattern PLACEMENT = Pattern.compile("(?m)^      type: " + NS + "canvas_sign\\R"
            + "      furniture: " + NS + "([a-z_]*?)(hanging_)?canvas_sign$");

    private NativeCanvasSigns() { }

    static ContentInstaller.EntryFilter filter(Plugin plugin, ContentInstaller.EntryFilter base) throws IOException {
        if (!plugin.getConfig().getBoolean("native-canvas-signs", false)) return base;
        var templates = plugin.getDataFolder().toPath().resolveSibling("CraftEngine")
                .resolve("resources/default_templates/configuration/templates");
        if (BukkitCraftEngine.class.getClassLoader().getResource(
                "net/momirealms/craftengine/bukkit/block/behavior/SignBlockBehavior.class") == null
                || !hasTemplate(templates.resolve("block_states.yml"), "default:block_state/hanging_sign:")
                || !hasTemplate(templates.resolve("block_settings.yml"), "default:settings/sign:")) {
            plugin.getLogger().warning("Native canvas signs require CraftEngine 26.12.2+ and updated default_templates. Keeping furniture placement.");
            return base;
        }
        try (var resource = plugin.getResource("native-canvas-signs.yml")) {
            if (resource == null) throw new IOException("Missing native canvas sign blueprint");
            String blueprint = new String(resource.readAllBytes(), StandardCharsets.UTF_8);
            return (name, bytes) -> {
                byte[] original = base.apply(name, bytes);
                if (original == null || !name.equals("configuration/item/items.yml")) return original;
                return project(new String(original, StandardCharsets.UTF_8), blueprint).getBytes(StandardCharsets.UTF_8);
            };
        }
    }

    private static boolean hasTemplate(java.nio.file.Path file, String name) throws IOException {
        return Files.isRegularFile(file) && Files.readString(file).contains(name);
    }

    // Keep both the new block definitions and their items in one managed file. If it has
    // local edits the installer emits a single .new instead of activating half of the pair.
    static String project(String source, String blueprint) throws IOException {
        var standing = new LinkedHashSet<String>();
        var hanging = new LinkedHashSet<String>();
        String items = PLACEMENT.matcher(source).replaceAll(match -> {
            String prefix = match.group(1);
            boolean suspended = match.group(2) != null;
            (suspended ? hanging : standing).add(prefix);
            String suffix = suspended ? "hanging_canvas_sign" : "canvas_sign";
            String block = NS + prefix + suffix;
            String wall = NS + prefix + "wall_" + suffix;
            return "      - type: wall_block_item\n        block: " + wall
                    + "\n      - type: block_item\n        block: " + block
                    + "\n      - type: block_item\n        block: " + wall;
        });
        if (standing.size() != 17 || !standing.equals(hanging)) throw new IOException("Incomplete canvas sign color pairs");
        var out = new StringBuilder(items).append("\nconfig_factory#native_canvas_signs:\n  instances:\n");
        for (String prefix : standing) {
            String color = prefix.isEmpty() ? "default" : prefix.substring(0, prefix.length() - 1);
            out.append("    - {prefix: '").append(prefix).append("', color: '").append(color).append("'}\n");
        }
        return out.append(blueprint).toString();
    }
}
