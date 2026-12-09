package io.github.richasy.seemore.fabric.ingest;

import io.github.richasy.seemore.core.voxel.MaterialPalette;
import io.github.richasy.seemore.core.voxel.TintMode;
import io.github.richasy.seemore.core.voxel.VoxelData;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe translator from Minecraft 26.3 {@link BlockState} and {@link Biome} instances into
 * compact {@link MaterialPalette} state/biome IDs and {@link VoxelData} classification flags.
 */
public final class MaterialExtractor {
    private static final ExtractedState AIR_STATE = new ExtractedState(0, 0, 0, 0);

    private final MaterialPalette palette;
    private final ConcurrentHashMap<BlockState, ExtractedState> stateCache = new ConcurrentHashMap<>(512);
    private final ConcurrentHashMap<Biome, Integer> biomeCache = new ConcurrentHashMap<>(64);

    public MaterialExtractor(MaterialPalette palette) {
        this.palette = palette;
    }

    public ExtractedState extractState(BlockState state) {
        ExtractedState cached = stateCache.get(state);
        if (cached != null) {
            return cached;
        }
        ExtractedState computed = computeState(state);
        ExtractedState existing = stateCache.putIfAbsent(state, computed);
        return existing != null ? existing : computed;
    }

    public int extractBiomeId(Holder<Biome> holder, Registry<Biome> biomeRegistry) {
        if (holder == null || !holder.isBound()) {
            return 0;
        }
        Biome biome = holder.value();
        Integer cached = biomeCache.get(biome);
        if (cached != null) {
            return cached;
        }
        Identifier id = holder.unwrapKey()
                .map(key -> key.identifier())
                .orElseGet(() -> biomeRegistry != null ? biomeRegistry.getKey(biome) : null);
        String keyStr = id != null ? id.toString() : "minecraft:plains";
        int grassRgb = quantizeRgb5(biome.getGrassColor(0.0, 0.0));
        int foliageRgb = quantizeRgb5(biome.getFoliageColor());
        int waterRgb = quantizeRgb5(biome.getWaterColor());
        int registered = palette.registerBiome(keyStr, grassRgb, foliageRgb, waterRgb);
        biomeCache.putIfAbsent(biome, registered);
        return registered;
    }

    @SuppressWarnings("deprecation")
    private ExtractedState computeState(BlockState state) {
        if (state == null || state.isAir()) {
            return AIR_STATE;
        }

        Block block = state.getBlock();
        FluidState fluid = state.getFluidState();
        boolean isWater = !fluid.isEmpty() && fluid.is(FluidTags.WATER);
        boolean isLava = !fluid.isEmpty() && fluid.is(FluidTags.LAVA);

        if (isLava) {
            int top = MaterialPalette.packRgba(236, 104, 24, 255);
            int side = MaterialPalette.packRgba(218, 86, 18, 255);
            int bottom = MaterialPalette.packRgba(185, 68, 14, 255);
            int gpuFlags = VoxelData.FLAG_OPAQUE | VoxelData.FLAG_FLUID | MaterialPalette.FLAG_EMISSIVE;
            int id = palette.registerState("minecraft:lava", top, side, bottom, gpuFlags, TintMode.NONE);
            return new ExtractedState(id, VoxelData.FLAG_OPAQUE | VoxelData.FLAG_FLUID, 15, 15);
        }

        if (isWater && (!state.isSolidRender() || state.is(Blocks.WATER))) {
            int top = MaterialPalette.packRgba(188, 208, 248, 184);
            int side = MaterialPalette.packRgba(168, 188, 232, 184);
            int bottom = MaterialPalette.packRgba(142, 164, 214, 184);
            int gpuFlags = VoxelData.FLAG_TRANSLUCENT | VoxelData.FLAG_FLUID;
            int id = palette.registerState("minecraft:water", top, side, bottom, gpuFlags, TintMode.WATER);
            return new ExtractedState(id, VoxelData.FLAG_TRANSLUCENT | VoxelData.FLAG_FLUID, 14, 0);
        }

        if (state.getRenderShape() == RenderShape.INVISIBLE) {
            return AIR_STATE;
        }

        boolean solidRender = state.isSolidRender();
        if (!solidRender && !isPreservedNonSolid(state)) {
            return AIR_STATE;
        }

        Identifier blockId = BuiltInRegistries.BLOCK.getKey(block);
        String keyStr = blockId.toString();
        int lightEmission = Math.min(15, Math.max(0, state.getLightEmission()));
        int emissiveFlag = lightEmission >= 10 ? MaterialPalette.FLAG_EMISSIVE : 0;

        if (state.is(Blocks.GRASS_BLOCK)) {
            int top = MaterialPalette.packRgba(172, 180, 168, 255);
            int side = MaterialPalette.packRgba(124, 92, 62, 255);
            int bottom = MaterialPalette.packRgba(134, 96, 67, 255);
            int gpuFlags = VoxelData.FLAG_OPAQUE | MaterialPalette.FLAG_TINTED_TOP_ONLY;
            int id = palette.registerState(keyStr, top, side, bottom, gpuFlags, TintMode.GRASS);
            return new ExtractedState(id, VoxelData.FLAG_OPAQUE, 15, 0);
        }

        if (state.is(Blocks.PODZOL)) {
            int top = MaterialPalette.packRgba(91, 63, 24, 255);
            int side = MaterialPalette.packRgba(118, 86, 56, 255);
            int bottom = MaterialPalette.packRgba(134, 96, 67, 255);
            int id = palette.registerState(keyStr, top, side, bottom, VoxelData.FLAG_OPAQUE, TintMode.NONE);
            return new ExtractedState(id, VoxelData.FLAG_OPAQUE, 15, 0);
        }

        if (state.is(Blocks.MYCELIUM)) {
            int top = MaterialPalette.packRgba(111, 98, 101, 255);
            int side = MaterialPalette.packRgba(120, 92, 74, 255);
            int bottom = MaterialPalette.packRgba(134, 96, 67, 255);
            int id = palette.registerState(keyStr, top, side, bottom, VoxelData.FLAG_OPAQUE, TintMode.NONE);
            return new ExtractedState(id, VoxelData.FLAG_OPAQUE, 15, 0);
        }

        if (state.is(Blocks.DIRT_PATH)) {
            int top = MaterialPalette.packRgba(152, 126, 76, 255);
            int side = MaterialPalette.packRgba(134, 96, 67, 255);
            int id = palette.registerState(keyStr, top, side, side, VoxelData.FLAG_OPAQUE, TintMode.NONE);
            return new ExtractedState(id, VoxelData.FLAG_OPAQUE, 14, 0);
        }

        if (state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW)) {
            int top = MaterialPalette.packRgba(240, 248, 248, 255);
            int side = MaterialPalette.packRgba(224, 236, 240, 255);
            int bottom = MaterialPalette.packRgba(210, 224, 230, 255);
            int occ = state.is(Blocks.SNOW) ? 8 : 15;
            int id = palette.registerState(keyStr, top, side, bottom, VoxelData.FLAG_OPAQUE, TintMode.NONE);
            return new ExtractedState(id, VoxelData.FLAG_OPAQUE, occ, 0);
        }

        if (state.is(BlockTags.LEAVES)) {
            return extractLeaves(state, keyStr);
        }

        if (state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE)) {
            int top = MaterialPalette.packRgba(156, 198, 252, 178);
            int side = MaterialPalette.packRgba(142, 186, 245, 178);
            int id = palette.registerState(keyStr, top, side, side, VoxelData.FLAG_TRANSLUCENT, TintMode.NONE);
            return new ExtractedState(id, VoxelData.FLAG_TRANSLUCENT, 14, 0);
        }

        if (isGlassBlock(keyStr)) {
            MapColor mapColor = block.defaultMapColor();
            int rgb = mapColor == MapColor.NONE ? 0xC8E4EE : mapColor.col;
            int alpha = mapColor == MapColor.NONE ? 96 : 152;
            int rgba = rgbToRgba(rgb, 1.0f, alpha);
            int id = palette.registerState(
                    keyStr, rgba, rgba, rgba, VoxelData.FLAG_TRANSLUCENT | emissiveFlag, TintMode.NONE);
            return new ExtractedState(id, VoxelData.FLAG_TRANSLUCENT, 12, lightEmission);
        }

        MapColor mapColor = block.defaultMapColor();
        int rgb = mapColor.col;
        if (mapColor == MapColor.NONE || rgb == 0) {
            if (!solidRender) {
                return AIR_STATE;
            }
            rgb = 0x7A7A7A;
        }

        if (state.is(BlockTags.LOGS)) {
            int top = rgbToRgba(rgb, 1.12f, 255);
            int side = rgbToRgba(rgb, 0.80f, 255);
            int id = palette.registerState(keyStr, top, side, top, VoxelData.FLAG_OPAQUE | emissiveFlag, TintMode.NONE);
            return new ExtractedState(id, VoxelData.FLAG_OPAQUE, 15, lightEmission);
        }

        int top = rgbToRgba(rgb, 1.03f, 255);
        int side = rgbToRgba(rgb, 0.94f, 255);
        int bottom = rgbToRgba(rgb, 0.84f, 255);
        int occ = solidRender ? 15 : 10;
        int id = palette.registerState(keyStr, top, side, bottom, VoxelData.FLAG_OPAQUE | emissiveFlag, TintMode.NONE);
        return new ExtractedState(id, VoxelData.FLAG_OPAQUE, occ, lightEmission);
    }

    private ExtractedState extractLeaves(BlockState state, String keyStr) {
        if (state.is(Blocks.SPRUCE_LEAVES)) {
            int c = MaterialPalette.packRgba(78, 118, 76, 255);
            int id = palette.registerState(
                    keyStr, c, scaleRgba(c, 0.92f), scaleRgba(c, 0.84f), VoxelData.FLAG_OPAQUE, TintMode.NONE);
            return new ExtractedState(id, VoxelData.FLAG_OPAQUE, 12, 0);
        }
        if (state.is(Blocks.BIRCH_LEAVES)) {
            int c = MaterialPalette.packRgba(106, 146, 72, 255);
            int id = palette.registerState(
                    keyStr, c, scaleRgba(c, 0.92f), scaleRgba(c, 0.84f), VoxelData.FLAG_OPAQUE, TintMode.NONE);
            return new ExtractedState(id, VoxelData.FLAG_OPAQUE, 12, 0);
        }
        if (state.is(Blocks.CHERRY_LEAVES)) {
            int c = MaterialPalette.packRgba(232, 162, 190, 255);
            int id = palette.registerState(
                    keyStr, c, scaleRgba(c, 0.94f), scaleRgba(c, 0.86f), VoxelData.FLAG_OPAQUE, TintMode.NONE);
            return new ExtractedState(id, VoxelData.FLAG_OPAQUE, 12, 0);
        }
        if (state.is(Blocks.AZALEA_LEAVES) || state.is(Blocks.FLOWERING_AZALEA_LEAVES)) {
            int c = MaterialPalette.packRgba(96, 128, 52, 255);
            int id = palette.registerState(
                    keyStr, c, scaleRgba(c, 0.92f), scaleRgba(c, 0.84f), VoxelData.FLAG_OPAQUE, TintMode.NONE);
            return new ExtractedState(id, VoxelData.FLAG_OPAQUE, 12, 0);
        }
        if (keyStr.contains("pale_oak_leaves")) {
            int c = MaterialPalette.packRgba(124, 130, 124, 255);
            int id = palette.registerState(
                    keyStr, c, scaleRgba(c, 0.92f), scaleRgba(c, 0.84f), VoxelData.FLAG_OPAQUE, TintMode.NONE);
            return new ExtractedState(id, VoxelData.FLAG_OPAQUE, 12, 0);
        }
        int top = MaterialPalette.packRgba(144, 158, 138, 255);
        int side = MaterialPalette.packRgba(130, 144, 124, 255);
        int bottom = MaterialPalette.packRgba(112, 126, 108, 255);
        int id = palette.registerState(keyStr, top, side, bottom, VoxelData.FLAG_OPAQUE, TintMode.FOLIAGE);
        return new ExtractedState(id, VoxelData.FLAG_OPAQUE, 12, 0);
    }

    private static boolean isPreservedNonSolid(BlockState state) {
        if (state.is(BlockTags.LEAVES)
                || state.is(BlockTags.SLABS)
                || state.is(BlockTags.STAIRS)
                || state.is(Blocks.SNOW)
                || state.is(Blocks.ICE)
                || state.is(Blocks.FROSTED_ICE)
                || state.is(Blocks.FARMLAND)
                || state.is(Blocks.DIRT_PATH)
                || state.is(Blocks.CACTUS)
                || state.is(Blocks.HONEY_BLOCK)
                || state.is(Blocks.SLIME_BLOCK)) {
            return true;
        }
        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return isGlassBlock(id.toString());
    }

    private static boolean isGlassBlock(String keyStr) {
        return keyStr.endsWith("_glass") || keyStr.equals("minecraft:glass") || keyStr.equals("minecraft:tinted_glass");
    }

    private static int quantizeRgb5(int rgb) {
        int r = ((rgb >>> 16) & 0xFF) & 0xF8;
        int g = ((rgb >>> 8) & 0xFF) & 0xF8;
        int b = (rgb & 0xFF) & 0xF8;
        return (r << 16) | (g << 8) | b;
    }

    private static int rgbToRgba(int rgb, float scale, int alpha) {
        int r = clampByte(Math.round(((rgb >>> 16) & 0xFF) * scale));
        int g = clampByte(Math.round(((rgb >>> 8) & 0xFF) * scale));
        int b = clampByte(Math.round((rgb & 0xFF) * scale));
        return MaterialPalette.packRgba(r, g, b, alpha);
    }

    private static int scaleRgba(int rgba, float scale) {
        int r = clampByte(Math.round((rgba & 0xFF) * scale));
        int g = clampByte(Math.round(((rgba >>> 8) & 0xFF) * scale));
        int b = clampByte(Math.round(((rgba >>> 16) & 0xFF) * scale));
        int a = (rgba >>> 24) & 0xFF;
        return MaterialPalette.packRgba(r, g, b, a);
    }

    private static int clampByte(int v) {
        return Math.max(0, Math.min(255, v));
    }

    public record ExtractedState(int stateId, int voxelFlags, int occupancy, int lightEmission) {
        public boolean isAir() {
            return stateId == 0;
        }
    }
}
