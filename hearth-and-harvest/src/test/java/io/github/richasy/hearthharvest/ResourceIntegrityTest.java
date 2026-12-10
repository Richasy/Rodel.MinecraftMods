package io.github.richasy.hearthharvest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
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
            assertEquals(199, list.size(), "Expected 199 blockstates, found " + list.size());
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
            assertEquals(438, list.size(), "Expected 438 26.3 item definitions, found " + list.size());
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
                String type = obj.get("type").getAsString();
                if (("minecraft:crafting_shaped".equals(type) || "minecraft:crafting_shapeless".equals(type))
                    && obj.has("category")
                    && "food".equals(obj.get("category").getAsString())) {
                    failures.add(file + " uses invalid crafting recipe category 'food' (use 'misc')");
                }
                if ("hearthharvest:kettle_brewing".equals(type)) {
                    int count = obj.getAsJsonArray("ingredients").size();
                    if (count < 1 || count > 2) {
                        failures.add(file + " has " + count + " kettle ingredients (expected 1-2)");
                    }
                }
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
            assertEquals(199, list.size(), "Every registered block must have a loot table");
            for (Path file : list) {
                String raw = Files.readString(file, StandardCharsets.UTF_8);
                assertFalse(raw.contains("\"conditions\""), file + " uses legacy plural 'conditions'");
                assertFalse(raw.contains("\"functions\""), file + " uses legacy plural 'functions'");
                assertFalse(raw.contains("block_state_property"), file + " uses legacy block_state_property");
                parseJson(file);
            }
        }

        // Structure chest loot tables (4 culinary & coastal exploration structures)
        Path chestLootDir = DATA.resolve("loot_table/chests");
        assertTrue(Files.isDirectory(chestLootDir), "Missing structure chest loot tables");
        try (Stream<Path> files = Files.list(chestLootDir)) {
            List<Path> list = files.filter(p -> p.toString().endsWith(".json")).toList();
            assertEquals(4, list.size(), "Expected 4 culinary/coastal structure chest loot tables");
            for (Path file : list) {
                String raw = Files.readString(file, StandardCharsets.UTF_8);
                assertFalse(raw.contains("\"conditions\""), file + " uses legacy plural 'conditions'");
                assertFalse(raw.contains("\"functions\""), file + " uses legacy plural 'functions'");
                parseJson(file);
            }
        }

        // Worldgen (26.3 uses worldgen/feature, worldgen/placed_feature, worldgen/structure & structure_set)
        assertEquals(21, Files.list(DATA.resolve("worldgen/feature")).count());
        assertEquals(21, Files.list(DATA.resolve("worldgen/placed_feature")).count());
        assertEquals(4, Files.list(DATA.resolve("worldgen/structure")).count());
        assertEquals(1, Files.list(DATA.resolve("worldgen/structure_set")).count());
        parseJson(DATA.resolve("worldgen/structure/farmstead_kitchen.json"));
        parseJson(DATA.resolve("worldgen/structure/garden_waystation.json"));
        parseJson(DATA.resolve("worldgen/structure/coastal_crab_shack.json"));
        parseJson(DATA.resolve("worldgen/structure/angler_wharf.json"));
        parseJson(DATA.resolve("worldgen/structure_set/hearth_structures.json"));

        // Data-driven v0.5.0 fish species definitions (22 total: 18 new + 4 vanilla)
        try (Stream<Path> species = Files.list(DATA.resolve("fishing/species"))) {
            List<Path> list = species.filter(p -> p.toString().endsWith(".json")).toList();
            assertEquals(22, list.size(), "Expected 22 fish species JSON definitions");
            for (Path file : list) {
                JsonObject obj = parseJson(file);
                assertTrue(obj.has("id") && obj.has("habitat") && obj.has("fluid"), "Invalid species JSON: " + file);
            }
        }

        // Data-driven 26.3 Villager & Wandering Trader trades
        try (Stream<Path> trades = Files.walk(DATA.resolve("villager_trade"))) {
            List<Path> list = trades.filter(p -> p.toString().endsWith(".json")).toList();
            assertEquals(34, list.size(), "Expected 34 villager/wandering trader trade definitions");
            for (Path file : list) {
                JsonObject obj = parseJson(file);
                assertTrue(obj.has("wants") && obj.has("gives"), "Invalid trade JSON: " + file);
            }
        }
        assertTrue(Files.exists(RESOURCES.resolve("data/minecraft/tags/villager_trade/farmer/level_1.json")));
        assertTrue(Files.exists(RESOURCES.resolve("data/minecraft/tags/villager_trade/farmer/level_2.json")));
        assertTrue(Files.exists(RESOURCES.resolve("data/minecraft/tags/villager_trade/wandering_trader/common.json")));
        assertTrue(Files.exists(RESOURCES.resolve("data/minecraft/tags/point_of_interest_type/acquirable_job_site.json")));
        for (int lvl = 1; lvl <= 5; lvl++) {
            parseJson(DATA.resolve("trade_set/chef/level_" + lvl + ".json"));
            parseJson(DATA.resolve("tags/villager_trade/chef/level_" + lvl + ".json"));
        }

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
        assertEquals(en.keySet(), zh.keySet(), "en_us.json and zh_cn.json must have identical translation keys");
        String enRaw = Files.readString(ASSETS.resolve("lang/en_us.json"), StandardCharsets.UTF_8);
        String zhRaw = Files.readString(ASSETS.resolve("lang/zh_cn.json"), StandardCharsets.UTF_8);
        assertFalse(enRaw.contains("farmersdelight"), "en_us.json must not contain legacy farmersdelight references");
        assertFalse(zhRaw.contains("farmersdelight"), "zh_cn.json must not contain legacy farmersdelight references");
        assertFalse(en.has("item.hearthharvest.earthworm"), "Unregistered legacy earthworm key must stay removed");
        assertFalse(en.has("block.hearthharvest.bamboo_basket"), "Unregistered legacy bamboo_basket key must stay removed");
        assertEquals("Hearth & Harvest", en.get("itemGroup.hearthharvest").getAsString());
        assertEquals("炉灶与丰收", zh.get("itemGroup.hearthharvest").getAsString());
        assertTrue(en.has("effect.hearthharvest.nourishment"));
        assertTrue(zh.has("effect.hearthharvest.nourishment"));
        assertTrue(en.has("effect.hearthharvest.comfort"));
        assertTrue(zh.has("effect.hearthharvest.comfort"));
        assertTrue(en.has("effect.hearthharvest.tipsy"));
        assertTrue(zh.has("effect.hearthharvest.tipsy"));
        assertTrue(en.has("effect.hearthharvest.caffeinated"));
        assertTrue(zh.has("effect.hearthharvest.caffeinated"));
        for (String effectId : List.of(
            "sea_stride",
            "angler_instinct",
            "hearth_warmth",
            "void_grace",
            "artisan_reach",
            "homestead_banquet"
        )) {
            String nameKey = "effect.hearthharvest." + effectId;
            String descKey = nameKey + ".description";
            assertTrue(en.has(nameKey), "Missing en_us effect translation: " + nameKey);
            assertTrue(zh.has(nameKey), "Missing zh_cn effect translation: " + nameKey);
            assertTrue(en.has(descKey), "Missing en_us effect description: " + descKey);
            assertTrue(zh.has(descKey), "Missing zh_cn effect description: " + descKey);
        }
        assertTrue(en.has("entity.minecraft.villager.hearthharvest.chef"));
        assertTrue(zh.has("entity.minecraft.villager.hearthharvest.chef"));
        assertTrue(en.has("block.hearthharvest.plated_dish"));
        assertTrue(zh.has("block.hearthharvest.plated_dish"));
        assertTrue(en.has("hearthharvest.banquet.triggered"));
        assertTrue(zh.has("hearthharvest.banquet.triggered"));
        assertTrue(en.has("tooltip.hearthharvest.banquet_hint"));
        assertTrue(zh.has("tooltip.hearthharvest.banquet_hint"));
        assertTrue(en.has("item.hearthharvest.taste_journal"));
        assertTrue(zh.has("item.hearthharvest.taste_journal"));
        assertTrue(en.has("block.hearthharvest.pale_oak_cabinet"));
        assertTrue(zh.has("block.hearthharvest.pale_oak_cabinet"));
        assertTrue(en.has("enchantment.hearthharvest.backstabbing"));
        assertTrue(zh.has("enchantment.hearthharvest.backstabbing"));
        assertTrue(en.has("hearthharvest.container.recipe_book.toggle"));
        assertTrue(zh.has("hearthharvest.container.recipe_book.toggle"));
        assertTrue(en.has("block.hearthharvest.copper_sprinkler"));
        assertTrue(zh.has("block.hearthharvest.copper_sprinkler"));
        assertTrue(en.has("block.hearthharvest.wooden_trellis"));
        assertTrue(zh.has("block.hearthharvest.wooden_trellis"));
        assertTrue(en.has("block.hearthharvest.planter_box"));
        assertTrue(zh.has("block.hearthharvest.planter_box"));
        assertTrue(en.has("block.hearthharvest.scarecrow"));
        assertTrue(zh.has("block.hearthharvest.scarecrow"));
        assertTrue(en.has("item.hearthharvest.copper_scythe"));
        assertTrue(zh.has("item.hearthharvest.copper_scythe"));
        assertTrue(en.has("item.hearthharvest.mapo_tofu"));
        assertTrue(zh.has("item.hearthharvest.mapo_tofu"));
        assertTrue(en.has("item.hearthharvest.peach_oolong_tea"));
        assertTrue(zh.has("item.hearthharvest.peach_oolong_tea"));
        for (String m5Key : List.of(
            "item.hearthharvest.chili_oil",
            "item.hearthharvest.garlic_herb_butter",
            "item.hearthharvest.honey_lemon_glaze",
            "item.hearthharvest.aged_fish_sauce",
            "tag.item.hearthharvest.seasonings",
            "vintage.hearthharvest.fresh",
            "vintage.hearthharvest.aged",
            "vintage.hearthharvest.reserve",
            "tooltip.hearthharvest.vintage.aged",
            "tooltip.hearthharvest.vintage.reserve",
            "hearthharvest.container.keg.cellar_aging",
            "hearthharvest.container.keg.cellar_ready",
            "hearthharvest.container.keg.cellar_paused",
            "seasoning.hearthharvest.chili_oil",
            "seasoning.hearthharvest.garlic_herb_butter",
            "seasoning.hearthharvest.honey_lemon_glaze",
            "seasoning.hearthharvest.aged_fish_sauce",
            "tooltip.hearthharvest.seasoned_with",
            "tooltip.hearthharvest.seasoning.hint",
            "hearthharvest.seasoning.applied"
        )) {
            assertTrue(en.has(m5Key), "Missing en_us Module 5 translation: " + m5Key);
            assertTrue(zh.has(m5Key), "Missing zh_cn Module 5 translation: " + m5Key);
        }
        Path modIcon = ASSETS.resolve("icon.png");
        assertTrue(Files.exists(modIcon));
        BufferedImage iconImage = ImageIO.read(modIcon.toFile());
        assertNotNull(iconImage, "Mod icon.png must be a valid readable PNG image");
        assertEquals(256, iconImage.getWidth(), "Mod icon.png should be 256px wide");
        assertEquals(256, iconImage.getHeight(), "Mod icon.png should be 256px tall");
        Path websiteIcon = Path.of("website/public/assets/icon.png");
        if (Files.exists(websiteIcon)) {
            assertTrue(
                Arrays.equals(Files.readAllBytes(modIcon), Files.readAllBytes(websiteIcon)),
                "Mod icon.png should be synced with website/public/assets/icon.png"
            );
        }
        assertTrue(Files.exists(ASSETS.resolve("textures/gui/cooking_pot.png")));
        assertTrue(Files.exists(ASSETS.resolve("textures/gui/keg.png")));
        assertTrue(Files.exists(ASSETS.resolve("textures/gui/kettle.png")));
        assertTrue(Files.exists(ASSETS.resolve("textures/gui/crab_trap.png")));
        assertTrue(Files.exists(ASSETS.resolve("textures/gui/tackle_box.png")));
        assertTrue(Files.exists(ASSETS.resolve("textures/gui/pond_core.png")));
        assertTrue(Files.exists(ASSETS.resolve("textures/gui/aquaculture_cage.png")));
        assertTrue(Files.exists(ASSETS.resolve("textures/gui/fishing_reel_hud.png")));
        assertTrue(Files.exists(ASSETS.resolve("textures/gui/angler_journal.png")));
        assertTrue(Files.exists(ASSETS.resolve("textures/gui/taste_journal.png")));
        assertTrue(Files.exists(ASSETS.resolve("textures/gui/recipe_guide_panel.png")));
        assertTrue(en.has("block.hearthharvest.pond_core"));
        assertTrue(zh.has("block.hearthharvest.pond_core"));
        assertTrue(en.has("item.hearthharvest.angler_journal"));
        assertTrue(zh.has("item.hearthharvest.angler_journal"));
        assertTrue(en.has("item.hearthharvest.pearl_oyster"));
        assertTrue(zh.has("item.hearthharvest.pearl_oyster"));
        assertTrue(en.has("block.hearthharvest.sunken_crate"));
        assertTrue(zh.has("block.hearthharvest.sunken_crate"));
        assertTrue(Files.exists(ASSETS.resolve("textures/mob_effect/tipsy.png")));
        assertTrue(Files.exists(ASSETS.resolve("textures/mob_effect/caffeinated.png")));
        for (String effectId : List.of(
            "sea_stride",
            "angler_instinct",
            "hearth_warmth",
            "void_grace",
            "artisan_reach",
            "homestead_banquet"
        )) {
            Path iconPath = ASSETS.resolve("textures/mob_effect/" + effectId + ".png");
            assertTrue(Files.exists(iconPath), "Missing mob effect icon: " + iconPath);
        }
        assertTrue(Files.exists(ASSETS.resolve("textures/entity/villager/profession/chef.png")));
        assertTrue(Files.exists(ASSETS.resolve("textures/entity/villager/profession/chef.png.mcmeta")));
        assertTrue(Files.exists(ASSETS.resolve("textures/entity/zombie_villager/profession/chef.png")));
        assertTrue(Files.exists(ASSETS.resolve("textures/entity/zombie_villager/profession/chef.png.mcmeta")));
        assertTrue(Files.exists(ASSETS.resolve("textures/item/taste_journal.png")));
        assertTrue(Files.exists(ASSETS.resolve("textures/block/cooking_pot_broth.png")));
        assertTrue(Files.exists(DATA.resolve("tags/block/scorching_sources.json")));
        assertTrue(Files.exists(DATA.resolve("tags/block/cold_sources.json")));
        assertTrue(Files.exists(DATA.resolve("tags/block/frigid_sources.json")));
        assertTrue(Files.exists(DATA.resolve("tags/item/tools/stirring_utensils.json")));
        assertTrue(Files.exists(DATA.resolve("tags/item/tools/flipping_utensils.json")));

        // Data-driven Backstabbing enchantment & vanilla enchantment tag integration
        JsonObject backstab = parseJson(DATA.resolve("enchantment/backstabbing.json"));
        assertEquals(3, backstab.get("max_level").getAsInt());
        assertEquals("#hearthharvest:enchantable/knife", backstab.get("supported_items").getAsString());
        for (String mcEnchTag : List.of("in_enchanting_table", "non_treasure", "tradeable", "on_random_loot")) {
            Path tagFile = RESOURCES.resolve("data/minecraft/tags/enchantment/" + mcEnchTag + ".json");
            assertTrue(Files.exists(tagFile), "Missing vanilla enchantment tag: " + mcEnchTag);
            assertTrue(parseJson(tagFile).toString().contains("hearthharvest:backstabbing"));
        }

        // Fabric Conventional Tags v2 (data/c/tags/) bridge integrity
        Path convItemDir = RESOURCES.resolve("data/c/tags/item");
        Path convBlockDir = RESOURCES.resolve("data/c/tags/block");
        assertTrue(Files.isDirectory(convItemDir), "Missing data/c/tags/item directory");
        assertTrue(Files.isDirectory(convBlockDir), "Missing data/c/tags/block directory");
        try (Stream<Path> cItems = Files.walk(convItemDir)) {
            List<Path> list = cItems.filter(p -> p.toString().endsWith(".json")).toList();
            assertTrue(list.size() >= 30, "Expected >= 30 c:item conventional tags, found " + list.size());
            for (Path file : list) {
                JsonObject obj = parseJson(file);
                assertFalse(obj.get("replace").getAsBoolean(), "Conventional tag must not replace existing entries: " + file);
                assertTrue(obj.getAsJsonArray("values").size() > 0, "Empty conventional tag: " + file);
            }
        }
        try (Stream<Path> cBlocks = Files.walk(convBlockDir)) {
            List<Path> list = cBlocks.filter(p -> p.toString().endsWith(".json")).toList();
            assertTrue(list.size() >= 4, "Expected >= 4 c:block conventional tags, found " + list.size());
            for (Path file : list) {
                JsonObject obj = parseJson(file);
                assertFalse(obj.get("replace").getAsBoolean(), "Conventional block tag must not replace existing entries: " + file);
            }
        }

        // Every blockstate and client item definition must have bilingual localization
        try (Stream<Path> bs = Files.list(ASSETS.resolve("blockstates"))) {
            for (Path f : bs.filter(p -> p.toString().endsWith(".json")).toList()) {
                String name = f.getFileName().toString().replace(".json", "");
                String key = "block.hearthharvest." + name;
                assertTrue(en.has(key), "Missing en_us block translation: " + key);
                assertTrue(zh.has(key), "Missing zh_cn block translation: " + key);
            }
        }
        // Every Hearth & Harvest block & item tag must have bilingual translations (avoids Fabric missingTagTranslationWarning)
        for (String tagKind : List.of("block", "item")) {
            Path tagRoot = DATA.resolve("tags/" + tagKind);
            try (Stream<Path> tagFiles = Files.walk(tagRoot)) {
                for (Path f : tagFiles.filter(p -> p.toString().endsWith(".json")).toList()) {
                    String rel = tagRoot.relativize(f).toString().replace('\\', '/');
                    String key = "tag." + tagKind + ".hearthharvest." + rel.substring(0, rel.length() - 5).replace('/', '.');
                    assertTrue(en.has(key), "Missing en_us tag translation: " + key);
                    assertTrue(zh.has(key), "Missing zh_cn tag translation: " + key);
                }
            }
        }
        try (Stream<Path> its = Files.list(ASSETS.resolve("items"))) {
            for (Path f : its.filter(p -> p.toString().endsWith(".json")).toList()) {
                String name = f.getFileName().toString().replace(".json", "");
                String itemKey = "item.hearthharvest." + name;
                String blockKey = "block.hearthharvest." + name;
                assertTrue(en.has(itemKey) || en.has(blockKey), "Missing en_us item translation for: " + name);
                assertTrue(zh.has(itemKey) || zh.has(blockKey), "Missing zh_cn item translation for: " + name);
            }
        }

        // Full 40-advancement tree (26.3 schema + en_us & zh_cn translations)
        try (Stream<Path> advs = Files.list(DATA.resolve("advancement/main"))) {
            List<Path> list = advs.filter(p -> p.toString().endsWith(".json")).toList();
            assertEquals(40, list.size(), "Expected 40 survival advancements");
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
