package dev.richasy.terravista.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.Cell;
import dev.richasy.terravista.upstream.world.worldgen.densityfunction.tile.Tile;
import dev.richasy.terravista.worldgen.full.UpstreamHydrology;
import java.util.Arrays;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;

public final class TerrainPreview {
    public static final int IMAGE_SIZE = 256;

    public enum Mode {
        LANDSCAPE, TERRAIN, HEIGHT, BIOMES, TEMPERATURE, MOISTURE, RIVERS
    }

    private TerrainPreview() {
    }

    public static NativeImage render(Tile tile, GeneratorContext context, MultiNoiseBiomeSource biomes,
                                     Mode mode, boolean perspective, double yaw, float zoom, float centerX, float centerZ) {
        int side = context.generator.getTileBlockSize();
        int[] colors = new int[side * side];
        float[] heights = new float[side * side];
        for (int z = 0; z < side; z++) {
            for (int x = 0; x < side; x++) {
                Cell cell = tile.lookup(x, z);
                int index = z * side + x;
                heights[index] = context.levels.scale(cell.height);
                if (UpstreamHydrology.isWater(cell)) heights[index] = Math.max(heights[index], UpstreamHydrology.waterHeight(context, cell));
                heights[index] = Math.max(heights[index], context.levels.waterLevel);
                int wx=Math.round(centerX+(x-side*0.5f)*zoom), wz=Math.round(centerZ+(z-side*0.5f)*zoom);
                colors[index] = color(cell, context, biomes, mode, wx, wz);
            }
        }
        NativeImage image = new NativeImage(IMAGE_SIZE, IMAGE_SIZE, false);
        for (int y = 0; y < IMAGE_SIZE; y++) {
            for (int x = 0; x < IMAGE_SIZE; x++) image.setPixel(x, y, 0xff172330);
        }
        if (!perspective) {
            for (int y = 0; y < IMAGE_SIZE; y++) {
                for (int x = 0; x < IMAGE_SIZE; x++) {
                    int sx = x * side / IMAGE_SIZE, sz = y * side / IMAGE_SIZE;
                    float light = shading(heights, side, sx, sz, zoom);
                    image.setPixel(x, y, shade(colors[sz * side + sx], light));
                }
            }
            return image;
        }
        float[] depth = new float[IMAGE_SIZE * IMAGE_SIZE];
        Arrays.fill(depth, -Float.MAX_VALUE);
        Vertex[] vertices = new Vertex[side * side];
        float scale = IMAGE_SIZE / (side * 1.55f);
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        for (int z = 0; z < side; z++) {
            for (int x = 0; x < side; x++) {
                double dx = x - side * 0.5, dz = z - side * 0.5;
                double rx = dx * cos - dz * sin, rz = dx * sin + dz * cos;
                double h = (heights[z * side + x] - context.levels.waterLevel) / zoom;
                vertices[z * side + x] = new Vertex((float)(IMAGE_SIZE * 0.5 + rx * scale),
                        (float)(IMAGE_SIZE * 0.58 + (rz * 0.55 - h * 0.83) * scale),
                        (float)(rz * 0.83 + h * 0.55));
            }
        }
        for (int z = 0; z < side - 1; z++) {
            for (int x = 0; x < side - 1; x++) {
                int i = z * side + x;
                int color = shade(colors[i], shading(heights, side, x, z, zoom));
                triangle(image, depth, vertices[i], vertices[i + 1], vertices[i + side], color);
                triangle(image, depth, vertices[i + 1], vertices[i + side + 1], vertices[i + side], color);
            }
        }
        return image;
    }

    private static float shading(float[] heights, int side, int x, int z, float zoom) {
        float dx = heights[z * side + Math.min(side - 1, x + 1)] - heights[z * side + Math.max(0, x - 1)];
        float dz = heights[Math.min(side - 1, z + 1) * side + x] - heights[Math.max(0, z - 1) * side + x];
        return Math.clamp(0.85f + (dx - dz) / (zoom * 12), 0.45f, 1.15f);
    }

    private static int color(Cell cell, GeneratorContext context, MultiNoiseBiomeSource biomes, Mode mode, int x, int z) {
        var island=context.startingIsland();
        if ((mode==Mode.LANDSCAPE || mode==Mode.BIOMES) && island!=null && island.weight(x,z)==1
                && !cell.terrain.isRiver() && !cell.terrain.isLake() && !cell.terrain.isDeepOcean() && !cell.terrain.isShallowOcean()) {
            String habitat=island.landBiome(x,z,cell.natural.rawHeight(),cell.temperature);
            if ("minecraft:cherry_grove".equals(habitat)) return 0xffdf9bad;
            if ("minecraft:dappled_forest".equals(habitat)) return 0xffbc783e;
            if (habitat!=null && mode==Mode.BIOMES) return hue((habitat.hashCode() & 65535) / 65536.0f);
            if (habitat!=null && island.scenic()) {
                return switch(habitat) {
                    case "minecraft:beach" -> 0xffd9c892;
                    case "terravista:rocky_uplands", "minecraft:stony_shore" -> 0xff92958c;
                    case "terravista:limestone_hills" -> 0xffc1bf9d;
                    case "terravista:alpine_meadow" -> 0xff9da979;
                    case "terravista:pine_foothills", "terravista:misty_woodland" -> 0xff496a5d;
                    case "terravista:mixed_woodland", "terravista:floodplain_woodland", "terravista:tropical_woodland" -> 0xff597d52;
                    default -> 0xff97a568;
                };
            }
        }
        return switch (mode) {
            case HEIGHT -> blend(0xff172b49, 0xffeff4ed, context.levels.scale(cell.height) / (float)context.levels.worldHeight);
            case TEMPERATURE -> blend(0xff398aca, 0xffd35b39, cell.temperature);
            case MOISTURE -> blend(0xffae8653, 0xff279bab, cell.moisture);
            case TERRAIN -> hue((cell.terrain.getRenderHue() + 1) * 0.5f);
            case BIOMES -> {
                var point = Climate.target(cell.temperature, cell.moisture,
                        continentalness(cell, context), cell.erosion, 0, cell.weirdness);
                String name = biomes.getNoiseBiome(point).unwrapKey().orElseThrow().identifier().toString();
                yield hue((name.hashCode() & 65535) / 65536.0f);
            }
            case RIVERS -> UpstreamHydrology.isWater(cell) ? 0xff51d1e0
                    : blend(0xff233e32, 0xffbfaa73, 1 - cell.riverMask);
            case LANDSCAPE -> {
                if (cell.terrain.isDeepOcean() || cell.terrain.isShallowOcean()) yield cell.terrain.isDeepOcean() ? 0xff254f78 : 0xff347d96;
                if (UpstreamHydrology.isWater(cell)) yield 0xff3ca9b9;
                if (cell.terrain.isVolcano()) yield 0xff65595a;
                if (cell.temperature < 0.25f && cell.height > 0.7f) yield 0xffe6eeeb;
                if (cell.terrain.isMountain()) yield blend(0xff6e8262, 0xffc8c7b6, cell.height);
                yield blend(0xffb5a46b, 0xff507b51, cell.moisture);
            }
        };
    }

    private static float continentalness(Cell cell, GeneratorContext context) {
        return dev.richasy.terravista.worldgen.full.UpstreamField.continent(cell, context);
    }

    private static int hue(float hue) {
        return java.awt.Color.HSBtoRGB(hue, 0.42f, 0.83f) | 0xff000000;
    }

    private static int blend(int a, int b, float factor) {
        float t = Math.clamp(factor, 0, 1);
        int red = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int green = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int blue = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return 0xff000000 | red << 16 | green << 8 | blue;
    }

    private static int shade(int color, float shade) {
        int red = Math.clamp(Math.round(((color >> 16) & 255) * shade), 0, 255);
        int green = Math.clamp(Math.round(((color >> 8) & 255) * shade), 0, 255);
        int blue = Math.clamp(Math.round((color & 255) * shade), 0, 255);
        return 0xff000000 | red << 16 | green << 8 | blue;
    }

    private static void triangle(NativeImage image, float[] depth, Vertex a, Vertex b, Vertex c, int color) {
        float area = edge(a, b, c.x, c.y);
        if (Math.abs(area) < 0.00001f) return;
        int minX = Math.max(0, (int)Math.floor(Math.min(a.x, Math.min(b.x, c.x))));
        int maxX = Math.min(IMAGE_SIZE - 1, (int)Math.ceil(Math.max(a.x, Math.max(b.x, c.x))));
        int minY = Math.max(0, (int)Math.floor(Math.min(a.y, Math.min(b.y, c.y))));
        int maxY = Math.min(IMAGE_SIZE - 1, (int)Math.ceil(Math.max(a.y, Math.max(b.y, c.y))));
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                float u = edge(b, c, x + 0.5f, y + 0.5f) / area;
                float v = edge(c, a, x + 0.5f, y + 0.5f) / area;
                float w = 1 - u - v;
                if (u < 0 || v < 0 || w < 0) continue;
                float z = u * a.depth + v * b.depth + w * c.depth;
                int index = y * IMAGE_SIZE + x;
                if (z > depth[index]) {
                    depth[index] = z;
                    image.setPixel(x, y, color);
                }
            }
        }
    }

    private static float edge(Vertex a, Vertex b, float x, float y) {
        return (x - a.x) * (b.y - a.y) - (y - a.y) * (b.x - a.x);
    }

    private record Vertex(float x, float y, float depth) {
    }
}
