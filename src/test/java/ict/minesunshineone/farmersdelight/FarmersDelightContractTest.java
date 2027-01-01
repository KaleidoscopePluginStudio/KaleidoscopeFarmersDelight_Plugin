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
import org.bukkit.configuration.file.YamlConfiguration;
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

        assertTrue(CookingPotMatcher.matchesUnordered(
                List.of("kaleidoscope_farmersdelight:tomato", "kaleidoscope_farmersdelight:tomato"), tomatoSauce, aliases));
        // Concrete tomatoes have separate recipe identities.
        assertFalse(CookingPotMatcher.matchesUnordered(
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
    void browserCoversEveryItemExactlyOnceAndSignsHaveAllMounts() throws Exception {
        var items = new YamlConfiguration();
        items.load(Path.of("pack/configuration/item/items.yml").toFile());
        var browser = new YamlConfiguration();
        browser.load(Path.of("pack/configuration/gui/categories.yml").toFile());
        var furniture = new YamlConfiguration();
        furniture.load(Path.of("pack/configuration/furniture/canvas_signs.yml").toFile());
        var groups = browser.getStringList("categories.kaleidoscope_farmersdelight:catalog.list");
        assertEquals(19, groups.size());
        var listed = new java.util.HashSet<String>();
        for (String group : groups) {
            assertTrue(group.startsWith("#"));
            var entry = browser.getConfigurationSection("categories." + group.substring(1));
            assertNotNull(entry, group);
            var ids = entry.getStringList("list");
            assertTrue(ids.contains(entry.getString("icon")), group);
            for (String id : ids) assertTrue(listed.add(id), id);
        }
        assertEquals(items.getConfigurationSection("items").getKeys(false), listed);
        int count = 0;
        for (String id : listed) {
            if (!id.endsWith("canvas_sign")) continue;
            count++;
            assertEquals("kaleidoscope_farmersdelight:canvas_sign", items.getString("items." + id + ".behavior.type"));
            assertEquals(id, items.getString("items." + id + ".behavior.furniture"));
            var mounts = furniture.getConfigurationSection("furniture." + id + ".variants");
            assertNotNull(mounts, id);
            assertEquals(id.endsWith("hanging_canvas_sign") ? Set.of("wall", "ceiling", "ceiling_attached")
                    : Set.of("ground", "wall"), mounts.getKeys(false), id);
        }
        assertEquals(34, count);
    }

    @Test
    void ropeAndVineCoveredRopeAreClimbableOnBothSides() throws Exception {
        var building = new YamlConfiguration();
        building.load(Path.of("pack/configuration/block/storage_and_building.yml").toFile());
        var crops = new YamlConfiguration();
        crops.load(Path.of("pack/configuration/crop/crops.yml").toFile());
        for (String id : List.of(FarmersDelightIds.ROPE, FarmersDelightIds.TOMATOES_ON_ROPE)) {
            boolean bare = id.equals(FarmersDelightIds.ROPE);
            var block = (bare ? building : crops).getConfigurationSection("blocks." + id);
            assertNotNull(block, id);
            assertTrue(block.getStringList("settings.tags").contains("minecraft:climbable"), id);
            var appearances = block.getConfigurationSection("states.appearances");
            assertNotNull(appearances, id);
            assertEquals(bare ? 32 : 4, appearances.getKeys(false).size());
            for (String key : appearances.getKeys(false)) {
                assertEquals("weeping_vines", appearances.getString(key + ".auto_state.type"), key);
                assertEquals("kaleidoscope/hidden_weeping_vine", appearances.getString(key + ".auto_state.id"), key);
                assertTrue(appearances.getBoolean(key + ".transparent"), key);
            }
        }
        assertFalse(building.getStringList("blocks." + FarmersDelightIds.ROPE_FENCE + ".settings.tags").contains("minecraft:climbable"));
        assertFalse(crops.getStringList("blocks." + FarmersDelightIds.TOMATOES + ".settings.tags").contains("minecraft:climbable"));
    }

    @Test
    void connectedPartsAndGateModelsCoverEveryState() throws Exception {
        var data = new YamlConfiguration();
        data.load(Path.of("pack/configuration/block/storage_and_building.yml").toFile());
        String blocks = "blocks.kaleidoscope_farmersdelight:";
        for (String name : List.of("rope", "rope_fence")) {
            boolean rope = name.equals("rope");
            String states = blocks + name + ".states.";
            for (int mask = 0; mask < 16; mask++) {
                for (int bell = 0; bell <= (rope ? 1 : 0); bell++) {
                    String key = "links=" + mask + (rope ? ",tied_to_bell=" + (bell == 1) : "");
                    assertEquals(key, data.getString(states + "variants." + key + ".appearance"));
                    if (!rope) {
                        String app = states + "appearances." + key;
                        assertTrue(data.getBoolean(app + ".transparent"));
                        assertTrue(data.getString(app + ".state").endsWith(",in_wall=false,open=false,powered=true]"));
                    }
                    int id = mask + 16 * bell;
                    String renderer = states + "appearances." + key + ".entity_renderer";
                    assertEquals("show:kaleidoscope_farmersdelight/" + name + "/links_" + id, data.getString(renderer + ".item"));
                    var path = Path.of("build/generated/connected", name + "_" + id + ".json");
                    var elements = com.google.gson.JsonParser.parseString(Files.readString(path))
                            .getAsJsonObject().getAsJsonArray("elements");
                    assertEquals(1 + bell + Integer.bitCount(mask), elements.size());
                    if (bell == 1) assertEquals(22, elements.get(1).getAsJsonObject().getAsJsonArray("to").get(1).getAsInt());
                    int index = 1 + bell;
                    for (int side = 0; side < 4; side++) {
                        if ((mask & (1 << side)) == 0) continue;
                        var arm = elements.get(index++).getAsJsonObject();
                        int axis = side % 2 == 0 ? 2 : 0;
                        boolean positive = side == 0 || side == 3;
                        assertEquals(positive ? 9 : 0, arm.getAsJsonArray("from").get(axis).getAsInt());
                        assertEquals(positive ? 16 : 7, arm.getAsJsonArray("to").get(axis).getAsInt());
                        assertEquals(axis == 2 ? Set.of("east", "west") : Set.of("north", "south"), arm.getAsJsonObject("faces").keySet());
                    }
                }
            }
        }
        for (String dir : List.of("north", "east", "south", "west")) {
            for (boolean open : List.of(true, false)) for (boolean wall : List.of(true, false)) {
                String key = "facing=" + dir + ",open=" + open + ",in_wall=" + wall;
                String states = blocks + "rope_fence_gate.states.";
                assertEquals(key, data.getString(states + "variants." + key + ".appearance"));
                String app = states + "appearances." + key;
                String axis = dir.equals("north") || dir.equals("south") ? "north" : "east";
                assertEquals("minecraft:warped_fence_gate[facing=" + axis + ",in_wall=false,open=" + open + ",powered=true]",
                        data.getString(app + ".state"));
                assertTrue(data.getBoolean(app + ".transparent"));
                assertEquals("show:kaleidoscope_farmersdelight/rope_fence_gate/" + (wall ? "wall_" : "") + (open ? "open" : "closed"),
                        data.getString(app + ".entity_renderer.item"));
            }
        }
        String pool = blocks + "full_tatami_mat.loot.pools";
        assertTrue(data.getMapList(pool).getFirst().toString().contains("part=foot"));
    }

    @Test
    void itemDisplaysFaceTheSameWayAsTheirBlockModels() throws Exception {
        int checked = 0;
        for (String file : List.of("workstations", "feasts_and_pies", "storage_and_building")) {
            var data = new YamlConfiguration();
            data.load(Path.of("pack/configuration/block/" + file + ".yml").toFile());
            for (String id : data.getConfigurationSection("blocks").getKeys(false)) {
                var states = data.getConfigurationSection("blocks." + id + ".states");
                if (states == null || !states.contains("properties.facing") || FarmersDelightIds.CABINETS.contains(id)) continue;
                var appearances = states.getConfigurationSection("appearances");
                for (String key : appearances.getKeys(false)) {
                    String facing = key.split(",")[0].substring("facing=".length());
                    int y = switch (facing) {
                        case "north", "up", "down" -> 0;
                        case "east" -> 90;
                        case "south" -> 180;
                        case "west" -> 270;
                        default -> throw new AssertionError(key);
                    };
                    // The gate and double mat models start at south. Other horizontal models start at north.
                    boolean south = id.equals(FarmersDelightIds.FULL_TATAMI_MAT) || id.equals(FarmersDelightIds.ROPE_FENCE_GATE);
                    String renderer = key + ".entity_renderer.";
                    assertEquals((y + (south ? 0 : 180)) % 360, appearances.getInt(renderer + "yaw", -1), id + key);
                    int pitch = switch (facing) {
                        case "up" -> 0;
                        case "down" -> 180;
                        default -> "6-direction".equals(states.getString("properties.facing.type")) ? 90 : 0;
                    };
                    assertEquals(pitch, appearances.getInt(renderer + "pitch"), id + key);
                    checked++;
                }
            }
        }
        assertEquals(320, checked);
    }

    @Test
    void cabinetsReuseLegacyClosedKeysAndKeepBothModels() throws Exception {
        var blocks = new YamlConfiguration();
        blocks.load(Path.of("pack/configuration/block/workstations.yml").toFile());
        var models = new YamlConfiguration();
        models.load(Path.of("pack/configuration/item/display_models.yml").toFile());
        for (String cabinet : FarmersDelightIds.CABINETS) {
            String states = "blocks." + cabinet + ".states.";
            assertEquals("4-direction", blocks.getString(states + "properties.facing.type"));
            assertEquals("kaleidoscope_farmersdelight:cabinet_door", blocks.getString(states + "properties.open.type"));
            assertFalse(blocks.contains(states + "variants"));
            assertEquals(Set.of("closed"), blocks.getConfigurationSection(states + "appearances").getKeys(false));
            assertFalse(blocks.contains(states + "appearances.closed.entity_renderer"));
            String wood = cabinet.substring(cabinet.indexOf(':') + 1, cabinet.length() - "_cabinet".length());
            for (String suffix : List.of("closed", "open")) {
                assertTrue(models.contains("items.show:kaleidoscope_farmersdelight/cabinet/" + wood + "_" + suffix));
            }
        }
    }

    @Test
    void villageTemplatesAndKnifeAllowlistArePackaged() throws Exception {
        try (var zip = new ZipFile("src/main/resources/village-data.zip")) {
            for (String biome : List.of("plains", "snowy", "taiga", "savanna", "desert")) {
                var entry = zip.getEntry("data/kaleidoscope_farmersdelight/structure/village/houses/" + biome + "_compost_pile.nbt");
                assertNotNull(entry, biome);
                try (var input = new java.util.zip.GZIPInputStream(zip.getInputStream(entry))) {
                    String nbt = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1);
                    assertTrue(nbt.contains("minecraft:building_entrance"));
                    assertFalse(nbt.contains("farmersdelight:"));
                }
            }
        }
        var tags = new YamlConfiguration();
        tags.load(Path.of("pack/configuration/tag/enchantable_knives.yml").toFile());
        assertEquals(FarmersDelightIds.KNIVES.stream().map(id -> "craftengine:" + id).toList(),
                tags.getStringList("item_tags.kaleidoscope_farmersdelight:enchantable/backstabbing"));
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
            for (String tag : List.of("in_enchanting_table", "non_treasure")) {
                var entry = zip.getEntry("data/minecraft/tags/enchantment/" + tag + ".json");
                assertNotNull(entry);
                assertTrue(new String(zip.getInputStream(entry).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)
                        .contains("kaleidoscope_farmersdelight:backstabbing"));
            }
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
