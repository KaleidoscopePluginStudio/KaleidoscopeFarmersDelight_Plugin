package ict.minesunshineone.farmersdelight;

import static org.junit.jupiter.api.Assertions.*;

import ict.minesunshineone.farmersdelight.interop.CookeryInterop;
import ict.minesunshineone.farmersdelight.plugin.FarmersDelightIds;
import ict.minesunshineone.farmersdelight.recipe.CookingPotMatcher;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;

final class FarmersDelightContractTest {

    @Test
    void cookingPotMatchesUnorderedAndInteropAliases() {
        List<Set<String>> beefStew = List.of(
                Set.of("minecraft:beef", "kaleidoscope_farmersdelight:minced_beef"),
                Set.of("minecraft:carrot"),
                Set.of("minecraft:potato")
        );
        List<Set<String>> tomatoSauce = List.of(
                Set.of("kaleidoscope_farmersdelight:tomato"),
                Set.of("kaleidoscope_farmersdelight:tomato")
        );
        Map<String, Set<String>> aliases = CookeryInterop.reverseAliases();

        // Unordered match
        assertTrue(CookingPotMatcher.matchesUnordered(
                List.of("minecraft:potato", "kaleidoscope_farmersdelight:minced_beef", "minecraft:carrot"),
                beefStew, aliases));

        // Wrong count rejected
        assertFalse(CookingPotMatcher.matchesUnordered(
                List.of("minecraft:potato", "minecraft:carrot"),
                beefStew, aliases));

        // Wrong ingredient rejected
        assertFalse(CookingPotMatcher.matchesUnordered(
                List.of("minecraft:potato", "minecraft:apple", "minecraft:carrot"),
                beefStew, aliases));

        // Bidirectional interop alias match (Cookery tomato + FD tomato)
        assertTrue(CookingPotMatcher.matchesUnordered(
                List.of("kaleidoscopecookery:tomato", "kaleidoscope_farmersdelight:tomato"),
                tomatoSauce, aliases));

        // Grilling beef_chunks & sweet_potato interop into FD Beef Stew
        assertTrue(CookingPotMatcher.matchesUnordered(
                List.of("kaleidoscope_grilling:beef_chunks", "minecraft:carrot", "kaleidoscope_grilling:sweet_potato"),
                beefStew, aliases));

        // Grilling and Nether concrete aliases stay explicit; ChineseFood eggplant is not a cabbage alias
        assertTrue(aliases.containsKey("kaleidoscope_grilling:onion"));
        assertTrue(aliases.containsKey("kaleidoscope_nether:ham"));
        assertTrue(aliases.containsKey("kaleidoscope_nether:roasted_ham"));
        assertFalse(aliases.containsKey("kaleidoscope_chinesefood:eggplant"));
    }

    @Test
    void packAssetsAndEnchantmentDatapackExist() throws IOException {
        Path projectDir = Path.of("").toAbsolutePath();
        assertTrue(Files.isRegularFile(projectDir.resolve("pack/pack.yml")));
        assertTrue(Files.isRegularFile(projectDir.resolve("pack/configuration/item/items.yml")));
        assertTrue(Files.isRegularFile(projectDir.resolve("pack/configuration/block/workstations.yml")));
        assertTrue(Files.isRegularFile(projectDir.resolve("pack/configuration/furniture/canvas_signs.yml")));
        assertTrue(Files.isRegularFile(projectDir.resolve("pack/configuration/recipe/cooking_pot.yml")));
        assertTrue(Files.isRegularFile(projectDir.resolve("pack/configuration/recipe/cutting_board.yml")));
        assertTrue(Files.isRegularFile(projectDir.resolve("pack/compat/cookery.yml")));
        assertTrue(Files.isRegularFile(projectDir.resolve("pack/configuration/recipe/conditional_crafting.yml")));
        String itemsYml = Files.readString(projectDir.resolve("pack/configuration/item/items.yml"));
        assertTrue(itemsYml.contains("farmersdelight:feasts"));
        assertFalse(itemsYml.contains("<lang:item.kaleidoscope_farmersdelight.skillet>"));
        assertTrue(itemsYml.contains("<lang:block.kaleidoscope_farmersdelight.skillet>"));
        String displayModelsYml = Files.readString(projectDir.resolve("pack/configuration/item/display_models.yml"));
        assertFalse(displayModelsYml.contains("onions_stage4"));
        assertFalse(displayModelsYml.contains("organic_compost_stage4"));
        assertFalse(displayModelsYml.contains("budding_tomatoes_stage4"));
        assertTrue(Files.isRegularFile(projectDir.resolve("pack/resourcepack/assets/kaleidoscope_farmersdelight/lang/zh_cn.json")));
        assertTrue(Files.isRegularFile(projectDir.resolve("pack/resourcepack/assets/kaleidoscope_farmersdelight/lang/zh_tw.json")));
        assertTrue(Files.isRegularFile(projectDir.resolve("pack/resourcepack/assets/kaleidoscope_farmersdelight/lang/en_us.json")));

        Path encZip = projectDir.resolve("src/main/resources/enchantment-data.zip");
        assertTrue(Files.isRegularFile(encZip));
        try (ZipFile zip = new ZipFile(encZip.toFile())) {
            assertNotNull(zip.getEntry("pack.mcmeta"));
            assertNotNull(zip.getEntry("data/kaleidoscope_farmersdelight/enchantment/backstabbing.json"));
        }

        assertEquals(5, FarmersDelightIds.KNIVES.size());
        assertEquals(11, FarmersDelightIds.CABINETS.size());
        assertEquals(4, FarmersDelightIds.PIES.size());
        assertEquals(6, FarmersDelightIds.FEASTS.size());

        String loot = Files.readString(projectDir.resolve("pack/configuration/loot/source_materials.yml"));
        assertEquals(5, loot.split("key: knife-scavenging", -1).length - 1);
    }
}
