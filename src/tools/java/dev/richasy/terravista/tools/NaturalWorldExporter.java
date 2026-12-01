package dev.richasy.terravista.tools;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.richasy.terravista.terrain.landscape.SurfaceEcology;
import dev.richasy.terravista.worldgen.full.FullWorldSettings;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.JarURLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

final class NaturalWorldExporter {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<String, String> BLOCKS = new LinkedHashMap<>();
    private static final String[] CHINESE_BIOMES = {
            "繁花草甸", "混交林地", "白桦高地", "松林山麓", "雾润针叶林", "河漫滩林地", "芦岸湿地", "高地草甸",
            "岩质高地", "石灰岩丘陵", "旱生灌木原", "金色稀树草原", "热带疏林", "季雨林", "雪覆松林", "滨水荒草甸",
            "河谷草甸", "暖地草甸", "雪地林隙",
            "寒地河流", "温带河流", "暖地河流", "热带河流", "寒地湖泊", "清水湖泊", "暖地湖泊", "热带湖泊"};

    static {
        BLOCKS.put("limestone", "石灰岩");
        BLOCKS.put("weathered_limestone", "风化石灰岩");
        BLOCKS.put("alluvial_silt", "冲积粉土");
        BLOCKS.put("peat", "泥炭土");
    }

    static void export(Path root) throws IOException {
        int index = 0;
        var en = readLanguage(root, "en_us");
        var zh = readLanguage(root, "zh_cn");
        for (var habitat : SurfaceEcology.Habitat.values()) {
            var biome = FullWorldSettings.vanilla("worldgen/biome/" + habitat.base());
            if (habitat == SurfaceEcology.Habitat.WARM_MEADOW) {
                biome.addProperty("temperature", 0.95);
                biome.addProperty("downfall", 0.8);
            }
            if (habitat.water()) {
                boolean cold = habitat.name().startsWith("COLD");
                boolean tropical = habitat.name().startsWith("TROPICAL");
                boolean warm = habitat.name().startsWith("WARM");
                biome.addProperty("temperature", cold ? -0.5 : warm ? 1.2 : tropical ? 0.95 : 0.55);
                biome.addProperty("downfall", warm ? 0.15 : tropical ? 0.9 : 0.7);
                biome.getAsJsonObject("effects").addProperty("water_color",
                        cold ? "#426b9e" : warm ? "#4b9b9b" : tropical ? "#368c83" : "#477da7");
            }
            write(root.resolve("data\\terravista\\worldgen\\biome\\" + habitat.id() + ".json"), biome);
            en.addProperty("biome.terravista." + habitat.id(), title(habitat.id()));
            zh.addProperty("biome.terravista." + habitat.id(), CHINESE_BIOMES[index++]);
        }
        write(root.resolve("data\\terravista\\worldgen\\feature\\natural_decorations.json"),
                GSON.fromJson("{\"type\":\"terravista:natural_decorations\",\"config\":{}}", JsonObject.class));
        write(root.resolve("data\\terravista\\worldgen\\placed_feature\\natural_decorations.json"),
                GSON.fromJson("{\"feature\":\"terravista:natural_decorations\",\"placement\":[]}", JsonObject.class));
        write(root.resolve("data\\terravista\\worldgen\\feature\\cave_mouth.json"),
                GSON.fromJson("{\"type\":\"terravista:cave_mouth\",\"config\":{}}", JsonObject.class));
        write(root.resolve("data\\terravista\\worldgen\\placed_feature\\cave_mouth.json"),
                GSON.fromJson("{\"feature\":\"terravista:cave_mouth\",\"placement\":[]}", JsonObject.class));
        en.addProperty("terravista.upstream.gui.slider.entranceVersion", "Cave entrance generation version");
        zh.addProperty("terravista.upstream.gui.slider.entranceVersion", "洞口生成版本");
        en.addProperty("terravista.upstream.gui.slider.architectureVersion", "Underground architecture version");
        zh.addProperty("terravista.upstream.gui.slider.architectureVersion", "地下建筑生成版本");
        en.addProperty("generator.terravista.survival_island", "Perfect World: Survival Island");
        zh.addProperty("generator.terravista.survival_island", "完美世界：孤岛开局");
        en.addProperty("terravista.upstream.gui.button.startingIsland", "Starting landscape");
        zh.addProperty("terravista.upstream.gui.button.startingIsland", "开局地形");
        en.addProperty("terravista.upstream.gui.button.islandLayout","Island layout");
        zh.addProperty("terravista.upstream.gui.button.islandLayout","岛屿布局");
        en.addProperty("terravista.upstream.gui.button.startingIslandSize","Home island size");
        zh.addProperty("terravista.upstream.gui.button.startingIslandSize","主岛大小");
        en.addProperty("terravista.upstream.gui.button.islandLayout.tooltip","A single home island or a local group of 3–5 islands separated by sailing water. Distant continents are unchanged.");
        zh.addProperty("terravista.upstream.gui.button.islandLayout.tooltip","选独岛，或由 3–5 座岛组成的近海群岛。各岛之间可以行船，不改变远方大陆。");
        for(String[] choice:new String[][]{{"islandlayout.single","Single island","独岛"},{"islandlayout.archipelago","Archipelago","群岛"},
                {"islandsize.small","Small","小"},{"islandsize.medium","Medium","中"},{"islandsize.large","Large","大"}}){
            en.addProperty("terravista.editor.enum."+choice[0],choice[1]);
            zh.addProperty("terravista.editor.enum."+choice[0],choice[2]);
        }
        en.addProperty("terravista.upstream.gui.slider.shorelineVersion", "Lake shoreline generation version");
        zh.addProperty("terravista.upstream.gui.slider.shorelineVersion", "湖岸生成版本");
        en.addProperty("terravista.editor.start.mainland", "Normal world");
        zh.addProperty("terravista.editor.start.mainland", "常规大陆");
        en.addProperty("terravista.editor.start.island", "Survival island");
        zh.addProperty("terravista.editor.start.island", "孤岛生存");
        en.addProperty("terravista.upstream.gui.button.startingIsland.tooltip", "Start on a seed-shaped island surrounded by open water. This controls first spawn, not beds or the world beyond the island.");
        zh.addProperty("terravista.upstream.gui.button.startingIsland.tooltip", "出生在由种子塑形、四面环海的岛上。只接管初始出生，不移动床或改造远方大陆。");
        en.addProperty("terravista.upstream.gui.slider.ecotoneVersion", "Landscape mosaic version");
        zh.addProperty("terravista.upstream.gui.slider.ecotoneVersion", "景观镶嵌版本");
        en.addProperty("terravista.upstream.gui.slider.wonderVersion", "Geological wonders version");
        zh.addProperty("terravista.upstream.gui.slider.wonderVersion", "地质奇观生成版本");
        int blockIndex = 0;
        for (var entry : BLOCKS.entrySet()) {
            String name = entry.getKey(), model = "terravista:block/" + name;
            write(root.resolve("assets\\terravista\\blockstates\\" + name + ".json"),
                    GSON.fromJson("{\"variants\":{\"\":{\"model\":\"" + model + "\"}}}", JsonObject.class));
            write(root.resolve("assets\\terravista\\models\\block\\" + name + ".json"),
                    GSON.fromJson("{\"parent\":\"minecraft:block/cube_all\",\"textures\":{\"all\":\"" + model + "\"}}", JsonObject.class));
            write(root.resolve("assets\\terravista\\items\\" + name + ".json"),
                    GSON.fromJson("{\"model\":{\"type\":\"minecraft:model\",\"model\":\"" + model + "\"}}", JsonObject.class));
            write(root.resolve("data\\terravista\\loot_table\\blocks\\" + name + ".json"), GSON.fromJson(
                    "{\"type\":\"minecraft:block\",\"pools\":[{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"terravista:"
                            + name + "\"}],\"conditions\":[{\"condition\":\"minecraft:survives_explosion\"}]}]}", JsonObject.class));
            texture(root.resolve("assets\\terravista\\textures\\block\\" + name + ".png"), blockIndex++);
            en.addProperty("block.terravista." + name, title(name));
            zh.addProperty("block.terravista." + name, entry.getValue());
        }
        en.addProperty("terravista.editor.ecosystem_marker", "Saved ecosystem generation version; not a world mode.");
        zh.addProperty("terravista.editor.ecosystem_marker", "随完整预设保存的生态生成版本，不是另一种世界模式。");
        en.addProperty("terravista.upstream.gui.slider.ecosystemVersion", "Ecosystem generation version");
        zh.addProperty("terravista.upstream.gui.slider.ecosystemVersion", "生态生成版本");
        en.addProperty("terravista.upstream.gui.slider.morphologyVersion", "River morphology version");
        zh.addProperty("terravista.upstream.gui.slider.morphologyVersion", "河段形态版本");
        write(root.resolve("assets\\terravista\\lang\\en_us.json"), en);
        write(root.resolve("assets\\terravista\\lang\\zh_cn.json"), zh);
        blockTag(root, "mineable/pickaxe", "limestone", "weathered_limestone");
        blockTag(root, "mineable/shovel", "alluvial_silt", "peat");
        blockTag(root, "dirt", "alluvial_silt", "peat");
        // Carbonate replaces otherwise minable stone. Its mined item must still work at the cobblestone tier.
        var toolStone = new JsonArray();
        toolStone.add("terravista:limestone");
        toolStone.add("terravista:weathered_limestone");
        for (String material : List.of("stone_tool_materials", "stone_crafting_materials")) {
            write(root.resolve("data\\minecraft\\tags\\item\\" + material + ".json"), tag(toolStone));
        }
        for (String tag : List.of("base_stone_overworld", "stone_ore_replaceables", "overworld_carver_replaceables")) {
            blockTag(root, tag, "limestone", "weathered_limestone");
        }
        biomeTags(root);
    }

    private static JsonObject readLanguage(Path root, String language) throws IOException {
        return GSON.fromJson(Files.readString(root.resolve("assets\\terravista\\lang\\" + language + ".json")),
                JsonObject.class);
    }

    private static void blockTag(Path root, String name, String... blocks) throws IOException {
        var values = new JsonArray();
        for (String block : blocks) values.add("terravista:" + block);
        write(root.resolve("data\\minecraft\\tags\\block\\" + name.replace('/', '\\') + ".json"), tag(values));
    }

    private static void biomeTags(Path root) throws IOException {
        String prefix = "data/minecraft/tags/worldgen/biome/";
        var connection = (JarURLConnection) FullWorldSettings.class
                .getResource("/data/minecraft/worldgen/biome/forest.json").openConnection();
        connection.setUseCaches(false);
        try (var jar = connection.getJarFile()) {
            var entries = jar.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                if (!entry.getName().startsWith(prefix) || !entry.getName().endsWith(".json")) continue;
                JsonObject source;
                try (var reader = new java.io.InputStreamReader(jar.getInputStream(entry), StandardCharsets.UTF_8)) {
                    source = GSON.fromJson(reader, JsonObject.class);
                }
                var values = new JsonArray();
                for (var habitat : SurfaceEcology.Habitat.values()) {
                    if (entry.getName().equals(prefix + "is_overworld.json")
                            || source.getAsJsonArray("values").asList().stream().anyMatch(value ->
                            value.isJsonPrimitive() && value.getAsString().equals("minecraft:" + habitat.base()))) {
                        values.add("terravista:" + habitat.id());
                    }
                }
                if (!values.isEmpty()) write(root.resolve(entry.getName().replace('/', '\\')), tag(values));
            }
        }
    }

    private static JsonObject tag(JsonArray values) {
        var result = new JsonObject();
        result.addProperty("replace", false);
        result.add("values", values);
        return result;
    }

    private static void texture(Path path, int kind) throws IOException {
        int[][] palette = {{185, 183, 162}, {161, 162, 140}, {134, 119, 88}, {69, 61, 43}};
        var image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                int hash = (x * 73428767 ^ z * 912931 ^ kind * 73856093);
                hash ^= hash >>> 13;
                int variation = (hash & 15) - 7;
                if (kind < 2 && (z == 5 || z == 12) && (x + kind * 3) % 7 != 0) variation -= 10;
                if (kind == 1 && (hash & 63) < 5) variation -= 20;
                if (kind == 3 && (x + 2 * z) % 9 == 0) variation += 14;
                int[] color = palette[kind];
                int rgb = 0xff000000;
                for (int c = 0; c < 3; c++) rgb |= Math.clamp(color[c] + variation, 0, 255) << ((2 - c) * 8);
                image.setRGB(x, z, rgb);
            }
        }
        Files.createDirectories(path.getParent());
        ImageIO.write(image, "png", path.toFile());
    }

    private static String title(String id) {
        return java.util.Arrays.stream(id.split("_")).map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
                .collect(java.util.stream.Collectors.joining(" "));
    }

    private static void write(Path path, JsonObject json) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, GSON.toJson(json) + "\n", StandardCharsets.UTF_8);
    }
}
