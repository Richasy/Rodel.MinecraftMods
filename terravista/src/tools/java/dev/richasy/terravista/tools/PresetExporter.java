package dev.richasy.terravista.tools;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Presets;
import dev.richasy.terravista.worldgen.full.FullWorldSettings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class PresetExporter {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static void main(String[] arguments) throws IOException {
        Path root = Path.of(arguments[0]);
        NaturalWorldExporter.export(root);
        Map<String, Preset> presets = new LinkedHashMap<>();
        presets.put("perfect_world", Presets.makePerfectWorld());
        presets.put("survival_island", Presets.makeSurvivalIsland());
        presets.put("full_default", Presets.makeFTFDefault());
        presets.put("full_modern_rivers", Presets.modernDefaultWithRivers());
        presets.put("full_community", Presets.makeCommunityPreset1());
        presets.put("full_legacy", Presets.makeLegacyDefault());
        presets.put("full_vanillaish", Presets.makeLegacyVanillaish());
        presets.put("full_beautiful", Presets.makeLegacyBeautiful());
        presets.put("full_lite", Presets.makeLegacyLite());
        presets.put("full_huge_biomes", Presets.makeLegacyHugeBiomes());
        JsonArray values = new JsonArray();
        for (var entry : presets.entrySet()) {
            String name = entry.getKey();
            String id = "terravista:" + name;
            Preset preset = entry.getValue();
            preset.presentation().lastModified = "";
            JsonElement reference = new JsonPrimitive(id);
            write(root.resolve("data\\terravista\\terravista\\upstream_preset\\" + name + ".json"),
                    Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, preset).getOrThrow());
            write(root.resolve("data\\terravista\\worldgen\\noise_settings\\" + name + ".json"),
                    FullWorldSettings.noise(preset, reference));
            write(root.resolve("data\\terravista\\dimension_type\\" + name + ".json"), FullWorldSettings.dimension(preset));
            JsonObject world = FullWorldSettings.vanilla("worldgen/world_preset/normal");
            JsonObject overworld = world.getAsJsonObject("dimensions").getAsJsonObject("minecraft:overworld");
            overworld.addProperty("type", id);
            JsonObject generator = overworld.getAsJsonObject("generator");
            generator.addProperty("settings", id);
            generator.add("biome_source", FullWorldSettings.biomes(reference));
            write(root.resolve("data\\terravista\\worldgen\\world_preset\\" + name + ".json"), world);
            if (name.equals("perfect_world")) values.add(id);
            System.out.println(id + ": Y=" + -preset.world().properties.worldDepth + ".."
                    + (preset.world().properties.worldHeight - 1));
        }
        JsonObject tag = new JsonObject();
        tag.addProperty("replace", false);
        tag.add("values", values);
        write(root.resolve("data\\minecraft\\tags\\worldgen\\world_preset\\normal.json"), tag);
        for (String[] tagValues : new String[][]{
                {"soil", "minecraft:dirt", "minecraft:coarse_dirt"},
                {"clay", "minecraft:clay"},
                {"sediment", "minecraft:sand", "minecraft:gravel"},
                {"rock", "minecraft:granite", "minecraft:andesite", "minecraft:stone", "minecraft:diorite"},
                {"erodible", "minecraft:snow_block", "minecraft:powder_snow", "minecraft:gravel", "#minecraft:dirt"}}) {
            JsonArray blocks = new JsonArray();
            for (int i = 1; i < tagValues.length; i++) blocks.add(tagValues[i]);
            JsonObject blockTag = new JsonObject();
            blockTag.addProperty("replace", false);
            blockTag.add("values", blocks);
            write(root.resolve("data\\terravista\\tags\\block\\" + tagValues[0] + ".json"), blockTag);
        }
    }

    private static void write(Path path, JsonElement json) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, GSON.toJson(json) + "\n", StandardCharsets.UTF_8);
    }
}
