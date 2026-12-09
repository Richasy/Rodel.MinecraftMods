package dev.richasy.terravista.worldgen.full;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

public final class FullWorldSettings {
    private FullWorldSettings() {
    }

    public static JsonObject vanilla(String path) {
        String resource = "/data/minecraft/" + path + ".json";
        try (var stream = FullWorldSettings.class.getResourceAsStream(resource)) {
            if (stream == null) throw new IllegalStateException("Missing vanilla worldgen resource " + resource);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read " + resource, exception);
        }
    }

    public static JsonObject noise(Preset preset, JsonElement reference) {
        validate(preset);
        JsonObject result = vanilla("worldgen/noise_settings/overworld");
        var properties = preset.world().properties;
        JsonObject noise = result.getAsJsonObject("noise");
        noise.addProperty("min_y", -properties.worldDepth);
        noise.addProperty("height", properties.worldHeight + properties.worldDepth);
        result.addProperty("sea_level", properties.seaLevel);
        JsonObject router = result.getAsJsonObject("noise_router");
        router.add("final_density", wrapper("upstream_graph", router.get("final_density"), reference));
        router.add("depth", wrapper("upstream_graph", new JsonPrimitive("minecraft:overworld/depth"), reference));
        for (String[] entry : new String[][]{{"continents", "continent"}, {"erosion", "erosion"}, {"ridges", "weirdness"},
                {"temperature", "temperature"}, {"vegetation", "moisture"}, {"chunk_surface_level", "surface"}}) {
            JsonObject field = new JsonObject();
            field.addProperty("type", "terravista:upstream_field");
            field.addProperty("field", entry[1]);
            field.add("preset", reference.deepCopy());
            router.add(entry[0], field);
        }
        JsonObject aquifers = result.getAsJsonObject("aquifers");
        for (String key : java.util.List.copyOf(aquifers.keySet())) {
            aquifers.add(key, wrapper("upstream_graph", aquifers.get(key), reference));
        }
        JsonObject material = vanilla("worldgen/material_rule/overworld");
        var rules = material.getAsJsonArray("sequence");
        if (!rules.isEmpty() && rules.get(rules.size() - 1).isJsonObject()) {
            JsonObject tail = rules.get(rules.size() - 1).getAsJsonObject();
            if (tail.has("type") && "minecraft:block".equals(tail.get("type").getAsString())
                    && tail.has("result_state") && "minecraft:stone".equals(tail.get("result_state").getAsString())) {
                rules.remove(rules.size() - 1);
            }
        }
        for (int i = 0; i < rules.size(); i++) {
            JsonElement rule = rules.get(i);
            if (rule.isJsonPrimitive() && rule.getAsString().endsWith("_ore_vein")) {
                rules.set(i, wrapper("upstream_ore_veins", rule, reference));
            }
            if (preset.terrain().general.ecosystemVersion == 1) material = expandNaturalMaterials(material).getAsJsonObject();
        }
        result.add("material_rule", wrapper("upstream_surface", material, reference));
        return result;
    }

    public static JsonObject dimension(Preset preset) {
        validate(preset);
        JsonObject result = vanilla("dimension_type/overworld");
        var properties = preset.world().properties;
        result.addProperty("min_y", -properties.worldDepth);
        result.addProperty("height", properties.worldHeight + properties.worldDepth);
        result.addProperty("logical_height", properties.worldHeight + properties.worldDepth);
        return result;
    }

    public static JsonObject biomes(JsonElement reference) {
        JsonObject vanilla = new JsonObject();
        vanilla.addProperty("type", "minecraft:multi_noise");
        vanilla.addProperty("preset", "minecraft:overworld");
        return wrapper("upstream_biomes", vanilla, reference);
    }

    public static void validate(Preset preset) {
        var world = preset.world().properties;
        if (world.worldHeight < 16 || world.worldHeight > 2032 || world.worldHeight % 16 != 0
                || world.worldDepth < 0 || world.worldDepth > 2032 || world.worldDepth % 16 != 0
                || world.worldHeight + world.worldDepth > 4064) {
            throw new IllegalArgumentException("World height/depth must be multiples of 16 within Minecraft's dimension limits");
        }
        if (world.seaLevel <= -world.worldDepth || world.seaLevel >= world.worldHeight) {
            throw new IllegalArgumentException("Sea level must be inside the dimension");
        }
        if (world.startingIsland && (preset.terrain().general.landscapeVersion != 1
                || preset.terrain().general.ecosystemVersion != 1 || world.seaLevel + world.worldDepth < 24)) {
            throw new IllegalArgumentException("Survival island requires coupled natural terrain and at least 24 blocks below sea level");
        }
        if (world.livingRegionVersion > 0 && (preset.terrain().general.landscapeVersion != 1
                || preset.terrain().general.ecosystemVersion != 1 || preset.climate().ecotoneVersion < 2)) {
            throw new IllegalArgumentException("Living regions require coupled terrain and landscape mosaics");
        }
        if (preset.terrain().general.landscapeVersion == 1 && world.worldHeight - world.seaLevel < 48) {
            throw new IllegalArgumentException("Coupled landscapes require at least 48 blocks above sea level");
        }
        if (preset.terrain().general.ecosystemVersion == 1 && preset.terrain().general.landscapeVersion != 1) {
            throw new IllegalArgumentException("Natural ecosystems require the coupled landscape model");
        }
        if (preset.terrain().general.mountainReliefVersion > 0 && preset.terrain().general.landscapeVersion != 1) {
            throw new IllegalArgumentException("Mountain relief requires the coupled watershed");
        }
        if (preset.terrain().general.wonderVersion > 0 && (preset.terrain().general.landscapeVersion != 1
                || preset.terrain().general.ecosystemVersion != 1)) {
            throw new IllegalArgumentException("Geological wonders require coupled terrain and natural ecosystems");
        }
        if (preset.climate().ecotoneVersion >= 1 && (preset.terrain().general.landscapeVersion != 1
                || preset.terrain().general.ecosystemVersion != 1)) {
            throw new IllegalArgumentException("Landscape mosaics require coupled terrain and natural ecosystems");
        }
        if (preset.rivers().morphologyVersion == 1 && preset.terrain().general.landscapeVersion != 1) {
            throw new IllegalArgumentException("Natural river reaches require the coupled landscape model");
        }
        if (preset.caves().entranceVersion >= 1 && preset.terrain().general.landscapeVersion != 1) {
            throw new IllegalArgumentException("Visible cave entrances require the coupled landscape model");
        }
        if (preset.world().continent.continentScale < 64 || preset.climate().biomeShape.biomeSize < 1) {
            throw new IllegalArgumentException("Continent and biome sizes must be positive");
        }
        for (var entry : preset.structures().entries.values()) {
            if (entry.spacing < 1 || entry.separation < 0 || entry.separation >= entry.spacing) {
                throw new IllegalArgumentException("Structure spacing must be greater than separation");
            }
        }
    }

    private static JsonObject wrapper(String type, JsonElement input, JsonElement preset) {
        JsonObject result = new JsonObject();
        result.addProperty("type", "terravista:" + type);
        result.add("input", input);
        result.add("preset", preset.deepCopy());
        return result;
    }

    private static JsonElement expandNaturalMaterials(JsonElement rule) {
        if (rule.isJsonPrimitive()) {
            return expandNaturalMaterials(vanilla("worldgen/material_rule/" + rule.getAsString().split(":", 2)[1]));
        }
        JsonObject result = rule.deepCopy().getAsJsonObject();
        if (result.has("sequence")) {
            var sequence = result.getAsJsonArray("sequence");
            for (int i = 0; i < sequence.size(); i++) sequence.set(i, expandNaturalMaterials(sequence.get(i)));
        }
        if (result.has("then_run")) result.add("then_run", expandNaturalMaterials(result.get("then_run")));
        if (result.has("if_true")) extendNaturalBiomeConditions(result.get("if_true"));
        return result;
    }

    private static void extendNaturalBiomeConditions(JsonElement element) {
        if (element.isJsonObject()) {
            var object = element.getAsJsonObject();
            if (object.has("biome_is")) {
                var input = object.get("biome_is");
                var values = input.isJsonArray() ? input.getAsJsonArray() : new com.google.gson.JsonArray();
                if (!input.isJsonArray()) values.add(input);
                var existing = java.util.List.copyOf(values.asList());
                for (var habitat : dev.richasy.terravista.terrain.landscape.SurfaceEcology.Habitat.values()) {
                    if (existing.stream().anyMatch(value -> value.getAsString().equals("minecraft:" + habitat.base()))) {
                        values.add("terravista:" + habitat.id());
                    }
                }
                if (values.size() > existing.size()) object.add("biome_is", values);
            }
            for (var child : object.entrySet()) extendNaturalBiomeConditions(child.getValue());
        } else if (element.isJsonArray()) {
            for (var child : element.getAsJsonArray()) extendNaturalBiomeConditions(child);
        }
    }
}
