package dev.richasy.terravista.reference;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.richasy.terravista.reference.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.reference.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.reference.world.worldgen.GeneratorContext;
import dev.richasy.terravista.reference.world.worldgen.cell.Cell;
import dev.richasy.terravista.reference.world.worldgen.cell.CellPopulator;
import dev.richasy.terravista.reference.world.worldgen.cell.rivermap.ContinentalHydrology;
import dev.richasy.terravista.reference.world.worldgen.cell.terrain.TerrainType;
import dev.richasy.terravista.reference.world.worldgen.cell.terrain.populator.TerrainPopulator;
import dev.richasy.terravista.reference.world.worldgen.cell.terrain.region.RegionSelector;
import dev.richasy.terravista.reference.world.worldgen.noise.module.Noise;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ReferenceSceneCatalogue {
    private static final IdentityHashMap<CellPopulator, String> LABELS = new IdentityHashMap<>();
    private static final String[] BASE = {"steppe", "plains", "dales", "hills_1", "hills_2", "torridonian", "plateau", "badlands"};
    private static final String[] UNMIXED = {"badlands", "mountains_1", "mountains_2", "mountains_3", "volcano"};
    private static RegionSelector selector;
    private static Noise mountainShape;

    public static void labelMixable(List<TerrainPopulator> populators) {
        if (populators.size() != BASE.length) throw new IllegalStateException("Unexpected base terrain count");
        for (int i = 0; i < BASE.length; i++) LABELS.put(populators.get(i), BASE[i]);
    }

    public static void labelUnmixable(List<CellPopulator> populators) {
        if (populators.size() != UNMIXED.length) throw new IllegalStateException("Unexpected unmixable terrain count");
        for (int i = 0; i < UNMIXED.length; i++) LABELS.put(populators.get(i), UNMIXED[i]);
    }

    public static void bind(RegionSelector value, Noise mountains) {
        selector = value;
        mountainShape = mountains;
    }

    public static void main(String[] arguments) throws Exception {
        Path presetFile = Path.of(arguments[0]);
        long seed = Long.parseLong(arguments[1]);
        Path target = Path.of(arguments[2]);
        Preset preset = Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(presetFile))).getOrThrow();
        GeneratorContext context = GeneratorContext.makeUncached(preset, PresetNoiseData.createLookup(preset), (int)seed, 3, 1, 2);
        if (selector == null || mountainShape == null) throw new IllegalStateException("Prepare the labelled reference engine first");
        Map<String, Candidate> chosen = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        List<Candidate> rivers = new ArrayList<>();
        Cell probe = new Cell();
        int previous = 0;
        for (int extent : new int[]{4096, 8192, 16384, 32768}) {
            for (int z = -extent; z <= extent; z += 128) {
                for (int x = -extent; x <= extent; x += 128) {
                    if (previous > 0 && Math.abs(x) <= previous && Math.abs(z) <= previous) continue;
                    probe.reset();
                    var heightmap = context.generator.getHeightmap();
                    heightmap.continent().apply(probe, x, z);
                    heightmap.region().apply(probe, x, z);
                    String label = LABELS.get(selector.get(probe.terrainRegionId));
                    float mountain = mountainShape.compute(x * heightmap.terrainFrequency(), z * heightmap.terrainFrequency(), 0);
                    if (label != null && probe.continentEdge >= preset.world().controlPoints.inland
                            && probe.terrainRegionEdge >= 0.98f && mountain < 0.28f
                            && counts.getOrDefault(label, 0) < 20) {
                        Cell cell = context.climateCell(x, z);
                        float height = context.levels.scale(cell.height);
                        if (cell.terrain.isOverground() && !cell.terrain.isWetland()
                                && !cell.terrain.getName().contains("island")
                                && cell.riverMask > 0.9f && height > context.levels.waterLevel + 5
                                && height < preset.world().properties.worldHeight - 24) {
                            counts.merge(label, 1, Integer::sum);
                            choose(chosen, candidate(context, label, "base_algorithm", x, z, cell, "unmixed region; mountain-chain control < 0.28"));
                        }
                    }
                    if ((x & 255) != 0 || (z & 255) != 0) continue;
                    Cell cell = context.climateCell(x, z);
                    float height = context.levels.scale(cell.height);
                    String terrain = cell.terrain.getName();
                    if (cell.terrain == TerrainType.MOUNTAIN_CHAIN && height > 180) {
                        choose(chosen, candidate(context, "mountain_chain", "special", x, z, cell, "independent mountain belt"));
                    }
                    if (terrain.contains("island") && !terrain.contains("beach") && height > context.levels.waterLevel + 10) {
                        choose(chosen, candidate(context, "archipelago", "special", x, z, cell, "archipelago layer"));
                    }
                    if (cell.terrain == TerrainType.MUSHROOM_FIELDS && height > context.levels.waterLevel) {
                        choose(chosen, candidate(context, "mushroom_island", "special", x, z, cell, "upstream mushroom island"));
                    }
                    if (cell.terrain.isCoast() && height > context.levels.waterLevel - 2) {
                        choose(chosen, candidate(context, "coast", "special", x, z, cell, "coast/beach transition"));
                    }
                    if (cell.terrain.isDeepOcean()) {
                        choose(chosen, candidate(context, "ocean_floor", "underwater", x, z, cell, "deep-ocean hills and trenches"));
                    }
                    if (cell.terrain.isShallowOcean()) {
                        choose(chosen, candidate(context, "continental_shelf", "underwater", x, z, cell, "shallow-ocean shelf"));
                    }
                    if (cell.terrain.isWetland()) {
                        choose(chosen, candidate(context, "wetland", "hydrology", x, z, cell, "wetland terrain"));
                    }
                    if (isWater(cell) && waterY(context, cell) > context.levels.waterLevel + 12) {
                        String waterKind = cell.terrain.isLake() ? "elevated_lake" : "elevated_river";
                        Candidate river = candidate(context, waterKind, "hydrology", x, z, cell, "water table above ocean level");
                        choose(chosen, river);
                        if (rivers.size() < 80 && cell.terrain.isRiver()) rivers.add(river);
                    }
                }
            }
            System.out.println("Scanned +/-" + extent + ": " + chosen.keySet());
            previous = extent;
            long baseCount = chosen.values().stream().filter(value -> value.group.equals("base_algorithm")).count();
            if (baseCount == 12 && chosen.containsKey("elevated_lake") && chosen.containsKey("archipelago")) break;
        }
        searchWaterfalls(context, rivers, chosen);
        JsonObject report = new JsonObject();
        report.addProperty("seed", seed);
        report.addProperty("presetFile", presetFile.toString());
        report.addProperty("worldHeight", preset.world().properties.worldHeight);
        report.addProperty("worldDepth", preset.world().properties.worldDepth);
        report.addProperty("provenance", "Original numeric engine with read-only factory labels; no production terrain changes");
        JsonArray entries = new JsonArray();
        for (var entry : chosen.values()) {
            JsonObject item = new JsonObject();
            item.addProperty("id", entry.id);
            item.addProperty("group", entry.group);
            item.addProperty("x", entry.x);
            item.addProperty("z", entry.z);
            item.addProperty("surfaceY", entry.height);
            item.addProperty("waterY", entry.waterY);
            item.addProperty("terrain", entry.terrain);
            item.addProperty("relief", entry.score);
            item.addProperty("evidence", entry.evidence);
            int cameraX = entry.x + 140, cameraZ = entry.z + 140;
            float cameraGround = context.levels.scale(context.climateCell(cameraX, cameraZ).height);
            item.addProperty("cameraX", cameraX);
            item.addProperty("cameraZ", cameraZ);
            item.addProperty("cameraY", Math.max(Math.max(entry.height, entry.waterY), cameraGround) + 75);
            item.addProperty("yaw", 135);
            item.addProperty("pitch", entry.group.equals("underwater") ? 30 : 20);
            entries.add(item);
        }
        report.add("scenes", entries);
        Files.createDirectories(target.getParent());
        Files.writeString(target, new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n", StandardCharsets.UTF_8);
        System.out.println("Saved " + entries.size() + " provenance-backed scene coordinates to " + target);
    }

    private static Candidate candidate(GeneratorContext context, String id, String group, int x, int z, Cell cell, String evidence) {
        float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
        for (int dz = -128; dz <= 128; dz += 128) {
            for (int dx = -128; dx <= 128; dx += 128) {
                float height = context.levels.scale(context.climateCell(x + dx, z + dz).height);
                min = Math.min(min, height);
                max = Math.max(max, height);
            }
        }
        float height = context.levels.scale(cell.height);
        float score = max - min + height * 0.05f;
        return new Candidate(id, group, x, z, height, isWater(cell) ? waterY(context, cell) : context.levels.waterLevel,
                cell.terrain.getName(), score, evidence);
    }

    private static void choose(Map<String, Candidate> chosen, Candidate value) {
        Candidate previous = chosen.get(value.id);
        if (previous == null || value.score > previous.score) chosen.put(value.id, value);
    }

    private static boolean isWater(Cell cell) {
        return (cell.terrain.isRiver() || cell.terrain.isLake() || cell.terrain.isWetland()) && cell.riverWaterLevel > 0;
    }

    private static int waterY(GeneratorContext context, Cell cell) {
        return context.levels.scale(ContinentalHydrology.getComplexWaterHeight(
                cell.waterTable, cell.globalContinentScale, cell.continentSizeModifier) + context.levels.water);
    }

    private static void searchWaterfalls(GeneratorContext context, List<Candidate> rivers, Map<String, Candidate> chosen) {
        int[] dx = {1, -1, 0, 0}, dz = {0, 0, 1, -1};
        for (Candidate river : rivers) {
            for (int z = river.z - 256; z <= river.z + 256; z += 8) {
                for (int x = river.x - 256; x <= river.x + 256; x += 8) {
                    Cell cell = context.climateCell(x, z);
                    if (!isWater(cell)) continue;
                    int height = waterY(context, cell);
                    for (int direction = 0; direction < 4; direction++) {
                        Cell neighbor = context.climateCell(x + dx[direction], z + dz[direction]);
                        if (isWater(neighbor) && height - waterY(context, neighbor) > 1) {
                            Candidate value = candidate(context, "waterfall", "hydrology", x, z, cell,
                                    "adjacent river columns differ by " + (height - waterY(context, neighbor)) + " blocks");
                            choose(chosen, value);
                            return;
                        }
                    }
                }
            }
        }
    }

    private record Candidate(String id, String group, int x, int z, float height, int waterY,
                             String terrain, float score, String evidence) {
    }
}
