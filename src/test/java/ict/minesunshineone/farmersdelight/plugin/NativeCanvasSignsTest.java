package ict.minesunshineone.farmersdelight.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

final class NativeCanvasSignsTest {
    @Test void projectsAllColorsAndPreservesPlacementOrder() throws Exception {
        String items = Files.readString(Path.of("pack/configuration/item/items.yml"));
        String blueprint = Files.readString(Path.of("src/main/resources/native-canvas-signs.yml"));
        var config = new YamlConfiguration();
        config.loadFromString(NativeCanvasSigns.project(items, blueprint));
        var factory = config.getConfigurationSection("config_factory#native_canvas_signs");
        assertNotNull(factory);
        assertEquals(17, factory.getMapList("instances").size());
        assertEquals(4, factory.getConfigurationSection("blueprint.blocks").getKeys(false).size());
        for (var color : factory.getMapList("instances")) {
            String prefix = "kaleidoscope_farmersdelight:" + color.get("prefix");
            for (String suffix : List.of("canvas_sign", "hanging_canvas_sign")) {
                String block = prefix + suffix, wall = prefix + "wall_" + suffix;
                assertEquals(List.of(Map.of("type", "wall_block_item", "block", wall),
                        Map.of("type", "block_item", "block", block), Map.of("type", "block_item", "block", wall)),
                        config.getMapList("items." + block + ".behavior"));
            }
        }
        assertThrows(IOException.class, () -> NativeCanvasSigns.project(
                items.replace("furniture: kaleidoscope_farmersdelight:red_canvas_sign", "furniture: missing"), blueprint));
    }
}
