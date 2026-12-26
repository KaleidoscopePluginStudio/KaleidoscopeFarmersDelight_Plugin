package ict.minesunshineone.farmersdelight;

import java.nio.file.Path;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class CraftingRemainderTest {
    @Test
    void craftingAndConsumptionReturnTheSameContainer() throws Exception {
        var items = new YamlConfiguration();
        items.load(Path.of("pack/configuration/item/items.yml").toFile());
        Map.of("milk_bottle", "minecraft:glass_bottle", "cooked_rice", "minecraft:bowl").forEach((id, container) -> {
            String path = "items.kaleidoscope_farmersdelight:" + id;
            assertEquals(container, items.getString(path + ".settings.craft_remainder"), id);
            assertEquals(container, items.getString(path + ".data.use_remainder.id"), id);
        });
    }
}
