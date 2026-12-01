package io.github.richasy.hearthharvest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Exhaustive offline integrity test verifying every asset, blockstate, model, texture, sound,
 * 26.3 item definition, recipe tag/schema, loot table schema, worldgen feature, and localization key.
 */
final class ResourceIntegrityTest {
    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Path ASSETS = RESOURCES.resolve("assets/hearthharvest");
    private static final Path DATA = RESOURCES.resolve("data/hearthharvest");

    @Test
    void allBlockstatesReferenceExistingBlockModels() throws IOException {
        Path bsDir = ASSETS.resolve("blockstates");
        assertTrue(Files.isDirectory(bsDir), "Missing blockstates directory");
        List<String> failures = new ArrayList<>();
        try (Stream<Path> files = Files.list(bsDir)) {
            List<Path> list = files.filter(p -> p.toString().endsWith(".json")).toList();
            assertEquals(131, list.size(), "Expected 131 blockstates, found " + list.size());
            for (Path file : list) {
                JsonObject root = parseJson(file);
                if (root.has("variants")) {
                    for (var entry : root.getAsJsonObject("variants").entrySet()) {
                        checkVariantModels(file, entry.getValue(), failures);
                    }
                }
                if (root.has("multipart")) {
                    for (JsonElement part : root.getAsJsonArray("multipart")) {
                        checkVariantModels(file, part.getAsJsonObject().get("apply"), failures);
                    }
                }
            }
        }
        assertTrue(failures.isEmpty(), "Missing block models referenced by blockstates:\n" + String.join("\n", failures));
    }

    @Test
    void allModelsReferenceExistingHearthHarvestTexturesAndParents() throws IOException {
        List<String> failures = new ArrayList<>();
        for (String sub : List.of("models/block", "models/item")) {
            Path dir = ASSETS.resolve(sub);
            assertTrue(Files.isDirectory(dir), "Missing " + sub);
            try (Stream<Path> files = Files.walk(dir)) {
                for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                    JsonObject obj = parseJson(file);
                    if (obj.has("parent")) {
                        String parent = obj.get("parent").getAsString();
                        if (parent.startsWith("hearthharvest:")) {
                            Path target = ASSETS.resolve("models/" + parent.substring("hearthharvest:".length()) + ".json");
                            if (!Files.exists(target)) {
                                failures.add(file.getFileName() + " -> missing parent " + parent);
                            }
                        }
                    }
                    if (obj.has("textures")) {
                        for (var tex : obj.getAsJsonObject("textures").entrySet()) {
                            String val = tex.getValue().getAsString();
                            if (val.startsWith("hearthharvest:")) {
                                Path target = ASSETS.resolve("textures/" + val.substring("hearthharvest:".length()) + ".png");
                                if (!Files.exists(target)) {
                                    failures.add(file.getFileName() + " -> missing texture " + val);
                                }
                            }
                        }
                    }
                }
            }
        }
        assertTrue(failures.isEmpty(), "Model asset integrity failures:\n" + String.join("\n", failures));
    }

    @Test
    void allClientItemDefinitionsReferenceValidItemModels() throws IOException {
        Path itemsDir = ASSETS.resolve("items");
        assertTrue(Files.isDirectory(itemsDir), "Missing 26.3 items directory");
        List<String> failures = new ArrayList<>();
        try (Stream<Path> files = Files.list(itemsDir)) {
            List<Path> list = files.filter(p -> p.toString().endsWith(".json")).toList();
            assertEquals(184, list.size(), "Expected 184 26.3 item definitions, found " + list.size());
            for (Path file : list) {
                JsonObject obj = parseJson(file);
                JsonObject model = obj.getAsJsonObject("model");
                assertNotNull(model, "Missing model block in " + file);
                String modelId = model.get("model").getAsString();
                if (modelId.startsWith("hearthharvest:")) {
                    Path target = ASSETS.resolve("models/" + modelId.substring("hearthharvest:".length()) + ".json");
                    if (!Files.exists(target)) {
                        failures.add(file.getFileName() + " -> missing item model " + modelId);
                    }
                }
            }
        }
        assertTrue(failures.isEmpty(), "Missing item models:\n" + String.join("\n", failures));
    }

    @Test
    void allRecipesUse263SchemaAndValidHearthTags() throws IOException {
        Set<String> validItemTags = new HashSet<>();
        Path tagDir = DATA.resolve("tags/item");
        try (Stream<Path> tags = Files.walk(tagDir)) {
            for (Path t : tags.filter(p -> p.toString().endsWith(".json")).toList()) {
                String rel = tagDir.relativize(t).toString().replace('\\', '/');
                validItemTags.add("#hearthharvest:" + rel.substring(0, rel.length() - 5));
            }
        }

        List<String> failures = new ArrayList<>();
        Path recipeDir = DATA.resolve("recipe");
        try (Stream<Path> files = Files.walk(recipeDir)) {
            List<Path> list = files.filter(p -> p.toString().endsWith(".json")).toList();
            assertTrue(list.size() >= 200, "Expected >= 200 recipes, found " + list.size());
            for (Path file : list) {
                String raw = Files.readString(file, StandardCharsets.UTF_8);
                if (raw.contains("farmersdelight:")) {
                    failures.add(file + " still references farmersdelight:");
                }
                if (raw.contains("\"#c:")) {
                    failures.add(file + " still references NeoForge #c: tag");
                }
                JsonObject obj = parseJson(file);
                assertTrue(obj.has("type"), "Missing recipe type in " + file);
                collectHearthTags(obj, validItemTags, file.toString(), failures);
            }
        }
        assertTrue(failures.isEmpty(), "Recipe integrity failures:\n" + String.join("\n", failures));
    }

    @Test
    void allLootTablesAndWorldgenAndLangAndSoundsAreValid263Json() throws IOException {
        // Loot tables
        Path lootDir = DATA.resolve("loot_table/blocks");
        try (Stream<Path> files = Files.list(lootDir)) {
            List<Path> list = files.filter(p -> p.toString().endsWith(".json")).toList();
            assertEquals(131, list.size(), "Every registered block must have a loot table");
            for (Path file : list) {
                String raw = Files.readString(file, StandardCharsets.UTF_8);
                assertFalse(raw.contains("\"conditions\""), file + " uses legacy plural 'conditions'");
                assertFalse(raw.contains("\"functions\""), file + " uses legacy plural 'functions'");
                assertFalse(raw.contains("block_state_property"), file + " uses legacy block_state_property");
                parseJson(file);
            }
        }

        // Worldgen (26.3 uses worldgen/feature and worldgen/placed_feature)
        assertEquals(7, Files.list(DATA.resolve("worldgen/feature")).count());
        assertEquals(7, Files.list(DATA.resolve("worldgen/placed_feature")).count());

        // Data-driven 26.3 Villager & Wandering Trader trades
        try (Stream<Path> trades = Files.walk(DATA.resolve("villager_trade"))) {
            List<Path> list = trades.filter(p -> p.toString().endsWith(".json")).toList();
            assertEquals(8, list.size(), "Expected 8 villager/wandering trader trade definitions");
            for (Path file : list) {
                JsonObject obj = parseJson(file);
                assertTrue(obj.has("wants") && obj.has("gives"), "Invalid trade JSON: " + file);
            }
        }
        assertTrue(Files.exists(RESOURCES.resolve("data/minecraft/tags/villager_trade/farmer/level_1.json")));
        assertTrue(Files.exists(RESOURCES.resolve("data/minecraft/tags/villager_trade/farmer/level_2.json")));
        assertTrue(Files.exists(RESOURCES.resolve("data/minecraft/tags/villager_trade/wandering_trader/common.json")));

        // Sounds
        JsonObject sounds = parseJson(ASSETS.resolve("sounds.json"));
        assertTrue(sounds.size() >= 15);
        for (var entry : sounds.entrySet()) {
            for (JsonElement s : entry.getValue().getAsJsonObject().getAsJsonArray("sounds")) {
                if (s.isJsonPrimitive()) {
                    String sid = s.getAsString();
                    if (sid.startsWith("hearthharvest:")) {
                        Path ogg = ASSETS.resolve("sounds/" + sid.substring("hearthharvest:".length()) + ".ogg");
                        assertTrue(Files.exists(ogg), "Missing sound file " + ogg);
                    }
                }
            }
        }

        // English & Chinese translations
        JsonObject en = parseJson(ASSETS.resolve("lang/en_us.json"));
        JsonObject zh = parseJson(ASSETS.resolve("lang/zh_cn.json"));
        assertEquals("Hearth & Harvest", en.get("itemGroup.hearthharvest").getAsString());
        assertEquals("炉灶与丰收", zh.get("itemGroup.hearthharvest").getAsString());
        assertTrue(en.has("effect.hearthharvest.nourishment"));
        assertTrue(zh.has("effect.hearthharvest.nourishment"));
        assertTrue(en.has("effect.hearthharvest.comfort"));
        assertTrue(zh.has("effect.hearthharvest.comfort"));
        assertTrue(Files.exists(ASSETS.resolve("icon.png")));
        assertTrue(Files.exists(ASSETS.resolve("textures/gui/cooking_pot.png")));

        // Full 21-advancement tree (26.3 schema + en_us & zh_cn translations)
        try (Stream<Path> advs = Files.list(DATA.resolve("advancement/main"))) {
            List<Path> list = advs.filter(p -> p.toString().endsWith(".json")).toList();
            assertEquals(21, list.size(), "Expected 21 survival advancements");
            for (Path file : list) {
                String raw = Files.readString(file, StandardCharsets.UTF_8);
                assertFalse(raw.contains("farmersdelight"), file + " still references farmersdelight");
                assertFalse(raw.contains("block_state_property"), file + " uses legacy block_state_property");
                JsonObject obj = parseJson(file);
                JsonObject display = obj.getAsJsonObject("display");
                String titleKey = display.getAsJsonObject("title").get("translate").getAsString();
                String descKey = display.getAsJsonObject("description").get("translate").getAsString();
                assertTrue(en.has(titleKey), "Missing en_us key: " + titleKey);
                assertTrue(zh.has(titleKey), "Missing zh_cn key: " + titleKey);
                assertTrue(en.has(descKey), "Missing en_us key: " + descKey);
                assertTrue(zh.has(descKey), "Missing zh_cn key: " + descKey);
            }
        }
    }

    private static void checkVariantModels(Path source, JsonElement elem, List<String> failures) {
        if (elem.isJsonArray()) {
            for (JsonElement item : elem.getAsJsonArray()) {
                checkVariantModels(source, item, failures);
            }
            return;
        }
        String model = elem.getAsJsonObject().get("model").getAsString();
        if (model.startsWith("hearthharvest:")) {
            Path target = ASSETS.resolve("models/" + model.substring("hearthharvest:".length()) + ".json");
            if (!Files.exists(target)) {
                failures.add(source.getFileName() + " -> missing model " + model);
            }
        }
    }

    private static void collectHearthTags(JsonElement elem, Set<String> validTags, String file, List<String> failures) {
        if (elem.isJsonPrimitive() && elem.getAsJsonPrimitive().isString()) {
            String s = elem.getAsString();
            if (s.startsWith("#hearthharvest:") && !validTags.contains(s)) {
                failures.add(file + " -> undefined tag " + s);
            }
        } else if (elem.isJsonArray()) {
            for (JsonElement child : elem.getAsJsonArray()) {
                collectHearthTags(child, validTags, file, failures);
            }
        } else if (elem.isJsonObject()) {
            for (var e : elem.getAsJsonObject().entrySet()) {
                collectHearthTags(e.getValue(), validTags, file, failures);
            }
        }
    }

    private static JsonObject parseJson(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
    }
}
