package dev.richasy.terravista.upstream;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.richasy.terravista.terrain.landscape.SurfaceEcology.Habitat;
import dev.richasy.terravista.worldgen.full.FullWorldSettings;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.JarURLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Tag("upstream")
class BiomeDataIntegrityTest {
    private static final Gson GSON = new Gson();
    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final Path BIOMES_DIR = RESOURCES.resolve(Path.of("data", "terravista", "worldgen", "biome"));
    private static final Path PLACED_DIR = RESOURCES.resolve(Path.of("data", "terravista", "worldgen", "placed_feature"));
    private static final Path FEATURE_DIR = RESOURCES.resolve(Path.of("data", "terravista", "worldgen", "feature"));
    private static final Path BIOME_TAGS_DIR = RESOURCES.resolve(Path.of("data", "minecraft", "tags", "worldgen", "biome"));

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void all52BiomesHaveCompleteAtmosphereUniqueVegetationCleanSpawnsAndValidReferences() throws IOException {
        Map<String, JsonObject> biomes = loadAllBiomes();
        assertEquals(Habitat.values().length, biomes.size(), "Biome JSON count must match Habitat enum size");
        for (Habitat habitat : Habitat.values()) {
            assertTrue(biomes.containsKey(habitat.id()), "Missing biome JSON for " + habitat.id());
        }

        Set<String> vanillaPlacedFeatures = loadVanillaPlacedFeatures();
        Set<String> terravistaPlacedFeatures = listJsonNames(PLACED_DIR);
        Set<String> terravistaFeatures = listJsonNames(FEATURE_DIR);

        Map<List<String>, List<String>> step9Groups = new LinkedHashMap<>();
        int particleBiomes = 0;

        for (var entry : biomes.entrySet()) {
            String id = entry.getKey();
            JsonObject biome = entry.getValue();
            JsonObject attrs = biome.getAsJsonObject("attributes");
            assertNotNull(attrs, id + " must define attributes");

            // 1. Background music present and registered
            assertTrue(attrs.has("minecraft:audio/background_music"), id + " missing background_music");
            JsonObject music = attrs.getAsJsonObject("minecraft:audio/background_music");
            assertTrue(music.has("default"), id + " background_music missing default track");
            for (String slot : music.keySet()) {
                String soundId = music.getAsJsonObject(slot).get("sound").getAsString();
                assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(Identifier.parse(soundId)),
                        id + " references unknown music sound: " + soundId);
            }

            // 2. Ambient sounds present, preserve cave mood, and use valid SoundEvents
            assertTrue(attrs.has("minecraft:audio/ambient_sounds"), id + " missing ambient_sounds");
            JsonObject ambient = attrs.getAsJsonObject("minecraft:audio/ambient_sounds");
            assertTrue(ambient.has("mood"), id + " ambient_sounds must preserve cave mood");
            assertEquals("minecraft:ambient.cave", ambient.getAsJsonObject("mood").get("sound").getAsString(),
                    id + " must keep minecraft:ambient.cave mood");
            assertTrue(ambient.has("additions"), id + " ambient_sounds should include gentle ecological additions");
            JsonElement additions = ambient.get("additions");
            List<JsonObject> additionObjs = new ArrayList<>();
            if (additions.isJsonArray()) {
                for (JsonElement el : additions.getAsJsonArray()) additionObjs.add(el.getAsJsonObject());
            } else {
                additionObjs.add(additions.getAsJsonObject());
            }
            assertFalse(additionObjs.isEmpty(), id + " additions must not be empty");
            for (JsonObject add : additionObjs) {
                String soundId = add.get("sound").getAsString();
                double chance = add.get("tick_chance").getAsDouble();
                assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(Identifier.parse(soundId)),
                        id + " references unknown ambient sound: " + soundId);
                assertTrue(chance > 0 && chance <= 0.01, id + " ambient sound chance out of gentle range: " + chance);
            }

            // 3. Optional ambient particles use valid ParticleTypes
            if (attrs.has("minecraft:visual/ambient_particles")) {
                particleBiomes++;
                JsonObject pWrap = attrs.getAsJsonObject("minecraft:visual/ambient_particles");
                assertEquals("append", pWrap.get("modifier").getAsString(), id + " ambient_particles must use append");
                for (JsonElement el : pWrap.getAsJsonArray("argument")) {
                    JsonObject item = el.getAsJsonObject();
                    String pType = item.getAsJsonObject("particle").get("type").getAsString();
                    double prob = item.get("probability").getAsDouble();
                    assertTrue(BuiltInRegistries.PARTICLE_TYPE.containsKey(Identifier.parse(pType)),
                            id + " references unknown particle type: " + pType);
                    assertTrue(prob > 0 && prob <= 0.02, id + " particle probability too heavy: " + prob);
                }
            }

            // 4. Deduplicated spawn entries per category
            JsonObject spawns = attrs.getAsJsonObject("minecraft:gameplay/natural_mob_spawns")
                    .getAsJsonObject("argument").getAsJsonObject("spawns_by_category");
            for (String category : spawns.keySet()) {
                Set<String> seen = new HashSet<>();
                for (JsonElement el : spawns.getAsJsonArray(category)) {
                    String mobType = el.getAsJsonObject().get("type").getAsString();
                    assertTrue(seen.add(mobType), id + " has duplicate spawn " + mobType + " in " + category);
                    assertTrue(BuiltInRegistries.ENTITY_TYPE.containsKey(Identifier.parse(mobType)),
                            id + " references unknown entity type: " + mobType);
                }
            }

            // 5. All referenced placed_features exist and step-9 list is recorded
            JsonArray steps = biome.getAsJsonArray("features");
            for (int step = 0; step < steps.size(); step++) {
                for (JsonElement el : steps.get(step).getAsJsonArray()) {
                    String fid = el.getAsString();
                    if (fid.startsWith("minecraft:")) {
                        assertTrue(vanillaPlacedFeatures.contains(fid.substring(10)),
                                id + " references missing vanilla placed_feature: " + fid);
                    } else if (fid.startsWith("terravista:")) {
                        assertTrue(terravistaPlacedFeatures.contains(fid.substring(11)),
                                id + " references missing terravista placed_feature: " + fid);
                    }
                }
            }
            List<String> step9 = new ArrayList<>();
            for (JsonElement el : steps.get(9).getAsJsonArray()) step9.add(el.getAsString());
            step9Groups.computeIfAbsent(step9, k -> new ArrayList<>()).add(id);
        }

        // Every biome must have a unique step-9 vegetation signature
        List<List<String>> duplicateGroups = step9Groups.values().stream().filter(g -> g.size() > 1).toList();
        assertTrue(duplicateGroups.isEmpty(), "Biomes must not share identical step-9 vegetation: " + duplicateGroups);
        assertTrue(particleBiomes >= 18, "Expected rich atmospheric particles across key climates: " + particleBiomes);

        // Targeted ecological assertions
        List<String> tundraStep9 = jsonStringList(biomes.get("glacial_tundra").getAsJsonArray("features").get(9).getAsJsonArray());
        assertTrue(tundraStep9.stream().noneMatch(f -> f.contains("trees_")), "Glacial tundra must remain treeless: " + tundraStep9);
        assertTrue(tundraStep9.contains("terravista:tundra_moss_stone"));

        for (String key : List.of("pine_foothills", "misty_woodland", "monsoon_forest", "golden_savanna",
                "birch_uplands", "mixed_woodland", "floodplain_woodland")) {
            List<String> s9 = jsonStringList(biomes.get(key).getAsJsonArray("features").get(9).getAsJsonArray());
            assertTrue(s9.contains("terravista:trees_" + key), key + " must use bespoke canopy terravista:trees_" + key);
        }

        // Targeted wildlife assertions
        for (String mountain : List.of("alpine_meadow", "karst_tableland", "rocky_uplands", "gorge_slopes")) {
            assertTrue(spawnTypes(biomes.get(mountain), "creature").contains("minecraft:goat"), mountain + " should spawn goats");
        }
        for (String tropical : List.of("tropical_river", "tropical_lake", "canyon_oasis", "rocky_tidepools")) {
            assertTrue(spawnTypes(biomes.get(tropical), "water_ambient").contains("minecraft:tropical_fish"),
                    tropical + " should spawn tropical fish");
        }
        assertTrue(spawnTypes(biomes.get("rocky_tidepools"), "creature").contains("minecraft:turtle"));
        assertTrue(spawnTypes(biomes.get("painted_mesa"), "creature").containsAll(List.of("minecraft:wolf", "minecraft:rabbit")));
        assertTrue(spawnTypes(biomes.get("glacial_tundra"), "creature").contains("minecraft:fox"));

        // Every terravista placed_feature -> feature and template -> .nbt must resolve cleanly
        for (String pf : terravistaPlacedFeatures) {
            JsonObject obj = GSON.fromJson(Files.readString(PLACED_DIR.resolve(pf + ".json")), JsonObject.class);
            String feat = obj.get("feature").getAsString();
            if (feat.startsWith("terravista:")) {
                assertTrue(terravistaFeatures.contains(feat.substring(11)), pf + " references missing feature " + feat);
            }
        }
        for (String feat : terravistaFeatures) {
            JsonObject obj = GSON.fromJson(Files.readString(FEATURE_DIR.resolve(feat + ".json")), JsonObject.class);
            if ("terravista:upstream/template".equals(obj.get("type").getAsString())) {
                for (JsonElement el : obj.getAsJsonObject("config").getAsJsonArray("templates")) {
                    String tpl = el.getAsString();
                    assertTrue(tpl.startsWith("terravista:"), feat + " template must be namespaced: " + tpl);
                    Path nbt = RESOURCES.resolve("data").resolve("terravista").resolve(tpl.substring(11));
                    assertTrue(Files.isRegularFile(nbt), feat + " references missing NBT template: " + nbt);
                }
            }
        }
    }

    @Test
    void combinedVanillaAndTerraVistaFeatureGraphIsGloballyAcyclicAcrossAllSteps() throws IOException {
        @SuppressWarnings("unchecked")
        Map<String, Set<String>>[] edges = new Map[11];
        @SuppressWarnings("unchecked")
        Set<String>[] nodes = new Set[11];
        for (int i = 0; i < 11; i++) {
            edges[i] = new HashMap<>();
            nodes[i] = new HashSet<>();
        }

        // 1. Add all vanilla MC 26.3 biomes
        var connection = (JarURLConnection) FullWorldSettings.class
                .getResource("/data/minecraft/worldgen/biome/forest.json").openConnection();
        connection.setUseCaches(false);
        try (var jar = connection.getJarFile()) {
            var entries = jar.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                if (!entry.getName().startsWith("data/minecraft/worldgen/biome/") || !entry.getName().endsWith(".json")) continue;
                try (var reader = new InputStreamReader(jar.getInputStream(entry), StandardCharsets.UTF_8)) {
                    addBiomeFeatureEdges(GSON.fromJson(reader, JsonObject.class), nodes, edges);
                }
            }
        }

        // 2. Add all 52 TerraVista biomes
        for (JsonObject biome : loadAllBiomes().values()) {
            addBiomeFeatureEdges(biome, nodes, edges);
        }

        // 3. Verify Kahn's topological sort succeeds on every single decoration step
        for (int step = 0; step < 11; step++) {
            Map<String, Integer> indeg = new HashMap<>();
            for (String n : nodes[step]) indeg.put(n, 0);
            for (var e : edges[step].entrySet()) {
                for (String dst : e.getValue()) indeg.merge(dst, 1, Integer::sum);
            }
            var queue = new ArrayDeque<String>();
            for (var e : indeg.entrySet()) {
                if (e.getValue() == 0) queue.add(e.getKey());
            }
            int visited = 0;
            while (!queue.isEmpty()) {
                String u = queue.poll();
                visited++;
                for (String v : edges[step].getOrDefault(u, Set.of())) {
                    if (indeg.merge(v, -1, Integer::sum) == 0) queue.add(v);
                }
            }
            int remaining = nodes[step].size() - visited;
            assertEquals(0, remaining, "FeatureSorter cycle detected at step " + step + ": "
                    + indeg.entrySet().stream().filter(e -> e.getValue() > 0).map(Map.Entry::getKey).toList());
        }
    }

    @Test
    void biomeTagsMaintainClimateDisjointnessAndStructureConsistency() throws IOException {
        Set<String> overworld = readTag("is_overworld");
        assertEquals(Habitat.values().length, overworld.size(), "is_overworld must contain all 52 biomes");

        Set<String> badlands = readTag("is_badlands");
        Set<String> savanna = readTag("is_savanna");
        assertEquals(Set.of("terravista:painted_mesa"), badlands);
        assertFalse(savanna.contains("terravista:painted_mesa"));
        assertFalse(savanna.contains("terravista:highland_steppe_plateau"));

        Set<String> warmAnimals = readTag("spawns_warm_variant_farm_animals");
        Set<String> coldAnimals = readTag("spawns_cold_variant_farm_animals");
        Set<String> warmFrogs = readTag("spawns_warm_variant_frogs");
        Set<String> coldFrogs = readTag("spawns_cold_variant_frogs");
        assertTrue(warmAnimals.stream().noneMatch(coldAnimals::contains), "Warm and cold farm animal tags must be disjoint");
        assertTrue(warmFrogs.stream().noneMatch(coldFrogs::contains), "Warm and cold frog tags must be disjoint");
        assertTrue(warmAnimals.containsAll(List.of("terravista:painted_mesa", "terravista:warm_meadow",
                "terravista:cypress_hills", "terravista:warm_river", "terravista:tropical_lake")));
        assertTrue(coldAnimals.containsAll(List.of("terravista:alpine_meadow", "terravista:glacial_tarn")));
        assertTrue(readTag("spawns_gold_rabbits").containsAll(List.of("terravista:blooming_desert", "terravista:painted_mesa")));
        assertTrue(readTag("allows_tropical_fish_spawns_at_any_height").containsAll(List.of(
                "terravista:tropical_river", "terravista:tropical_lake", "terravista:canyon_oasis", "terravista:rocky_tidepools")));

        Set<String> mineshaft = readTag("has_structure/mineshaft");
        Set<String> mineshaftMesa = readTag("has_structure/mineshaft_mesa");
        assertEquals(Set.of("terravista:painted_mesa"), mineshaftMesa);
        assertEquals(Habitat.values().length - 1, mineshaft.size());
        assertFalse(mineshaft.contains("terravista:painted_mesa"));

        Set<String> villagePlains = readTag("has_structure/village_plains");
        assertFalse(villagePlains.contains("terravista:alpine_meadow"));
        assertFalse(villagePlains.contains("terravista:karst_tableland"));
        assertFalse(readTag("has_structure/village_taiga").contains("terravista:subalpine_heath"));
        assertFalse(readTag("has_structure/village_snowy").contains("terravista:glacial_tundra"));
    }

    private static void addBiomeFeatureEdges(JsonObject biome, Set<String>[] nodes, Map<String, Set<String>>[] edges) {
        JsonArray steps = biome.getAsJsonArray("features");
        if (steps == null) return;
        for (int step = 0; step < Math.min(steps.size(), 11); step++) {
            String prev = null;
            for (JsonElement el : steps.get(step).getAsJsonArray()) {
                String cur = el.getAsString();
                nodes[step].add(cur);
                if (prev != null && !prev.equals(cur)) {
                    edges[step].computeIfAbsent(prev, k -> new HashSet<>()).add(cur);
                }
                prev = cur;
            }
        }
    }

    private static Map<String, JsonObject> loadAllBiomes() throws IOException {
        Map<String, JsonObject> result = new LinkedHashMap<>();
        try (var stream = Files.list(BIOMES_DIR)) {
            for (Path p : stream.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
                String name = p.getFileName().toString();
                result.put(name.substring(0, name.length() - 5), GSON.fromJson(Files.readString(p), JsonObject.class));
            }
        }
        return result;
    }

    private static Set<String> loadVanillaPlacedFeatures() throws IOException {
        Set<String> ids = new HashSet<>();
        String prefix = "data/minecraft/worldgen/placed_feature/";
        var connection = (JarURLConnection) FullWorldSettings.class
                .getResource("/data/minecraft/worldgen/biome/forest.json").openConnection();
        connection.setUseCaches(false);
        try (var jar = connection.getJarFile()) {
            var entries = jar.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (name.startsWith(prefix) && name.endsWith(".json")) {
                    ids.add(name.substring(prefix.length(), name.length() - 5));
                }
            }
        }
        return ids;
    }

    private static Set<String> listJsonNames(Path dir) throws IOException {
        Set<String> names = new HashSet<>();
        try (var stream = Files.list(dir)) {
            for (Path p : stream.filter(f -> f.toString().endsWith(".json")).toList()) {
                String name = p.getFileName().toString();
                names.add(name.substring(0, name.length() - 5));
            }
        }
        return names;
    }

    private static Set<String> readTag(String relPath) throws IOException {
        Path p = BIOME_TAGS_DIR.resolve(relPath + ".json");
        assertTrue(Files.isRegularFile(p), "Missing biome tag file: " + p);
        JsonObject obj = GSON.fromJson(Files.readString(p), JsonObject.class);
        Set<String> values = new LinkedHashSet<>();
        for (JsonElement el : obj.getAsJsonArray("values")) values.add(el.getAsString());
        return values;
    }

    private static Set<String> spawnTypes(JsonObject biome, String category) {
        JsonObject byCat = biome.getAsJsonObject("attributes")
                .getAsJsonObject("minecraft:gameplay/natural_mob_spawns")
                .getAsJsonObject("argument").getAsJsonObject("spawns_by_category");
        Set<String> result = new HashSet<>();
        if (!byCat.has(category)) return result;
        for (JsonElement el : byCat.getAsJsonArray(category)) {
            result.add(el.getAsJsonObject().get("type").getAsString());
        }
        return result;
    }

    private static List<String> jsonStringList(JsonArray arr) {
        List<String> list = new ArrayList<>(arr.size());
        for (JsonElement el : arr) list.add(el.getAsString());
        return list;
    }
}
