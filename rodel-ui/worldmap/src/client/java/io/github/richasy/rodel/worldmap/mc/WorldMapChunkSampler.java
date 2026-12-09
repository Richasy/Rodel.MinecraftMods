package io.github.richasy.rodel.worldmap.mc;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Arrays;
import java.util.Locale;

/**
 * Live client-side chunk sampler translating loaded MC 26.3 {@link LevelChunk}s into compact
 * {@link WorldMapChunkSnapshot} multi-stratum terrain columns for both Surface and Y-Slice Cutaway
 * 3D miniature rendering.
 */
public final class WorldMapChunkSampler {
    private static final int OVERWORLD_CUTAWAY_CAP_RGB = 0x343B47;
    private static final int NETHER_CUTAWAY_CAP_RGB = 0x4C2A30;
    private static final int END_CUTAWAY_CAP_RGB = 0x39334B;

    private WorldMapChunkSampler() {}

    public static byte resolveDimensionKind(ClientLevel level) {
        String dim = level.dimension().identifier().toString().toLowerCase(Locale.ROOT);
        if (dim.contains("nether")) {
            return WorldMapMaterials.DIM_NETHER;
        }
        if (dim.contains("the_end") || dim.endsWith(":end")) {
            return WorldMapMaterials.DIM_END;
        }
        return WorldMapMaterials.DIM_OVERWORLD;
    }

    /**
     * Detects whether the player is currently enclosed under a natural or built roof (adapted from
     * Memory Atlas's multi-point overhead roof check) so the UI can suggest or snap Cutaway mode.
     */
    public static boolean detectUnderground(ClientLevel level, int playerX, int playerY, int playerZ) {
        byte dim = resolveDimensionKind(level);
        if (dim == WorldMapMaterials.DIM_NETHER) {
            return playerY < 126;
        }
        if (dim == WorldMapMaterials.DIM_END) {
            return false;
        }
        int[][] offsets = {{0, 0}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}};
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int covered = 0;
        int minY = level.getMinY();
        int maxY = level.getMaxY();
        for (int[] off : offsets) {
            int wx = playerX + off[0];
            int wz = playerZ + off[1];
            int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz);
            if (surfaceY <= playerY + 3) {
                continue;
            }
            int solidThickness = 0;
            int scanTop = Math.min(maxY, Math.min(surfaceY, playerY + 48));
            for (int y = Math.max(minY, playerY + 2); y <= scanTop; y++) {
                BlockState st = level.getBlockState(pos.set(wx, y, wz));
                if (!st.isAir() && st.isSolidRender()) {
                    solidThickness++;
                    if (solidThickness >= 2) {
                        covered++;
                        break;
                    }
                }
            }
        }
        return covered >= 4;
    }

    public static WorldMapChunkSnapshot sampleSurface(ClientLevel level, LevelChunk chunk, int playerYHint) {
        byte dim = resolveDimensionKind(level);
        // In the Nether, automatically slice beneath the bedrock roof unless the player is on the roof.
        if (dim == WorldMapMaterials.DIM_NETHER && playerYHint < 125) {
            int autoSlice = Math.max(36, Math.min(118, playerYHint + 10));
            return sampleCutaway(level, chunk, autoSlice);
        }
        return sampleSurfaceInternal(level, chunk, dim);
    }

    public static WorldMapChunkSnapshot sampleCutaway(ClientLevel level, LevelChunk chunk, int sliceY) {
        byte dim = resolveDimensionKind(level);
        int cx = chunk.getPos().x();
        int cz = chunk.getPos().z();
        int baseX = cx << 4;
        int baseZ = cz << 4;
        int minWorldY = level.getMinY();
        int maxWorldY = level.getMaxY();
        int clampedSlice = Math.max(minWorldY + 2, Math.min(maxWorldY, sliceY));

        short[] groundY = new short[WorldMapChunkSnapshot.COLUMNS];
        int[] groundRgb = new int[WorldMapChunkSnapshot.COLUMNS];
        byte[] groundShape = new byte[WorldMapChunkSnapshot.COLUMNS];
        byte[] groundMat = new byte[WorldMapChunkSnapshot.COLUMNS];
        short[] waterY = new short[WorldMapChunkSnapshot.COLUMNS];
        int[] waterRgb = new int[WorldMapChunkSnapshot.COLUMNS];
        short[] canopyY = new short[WorldMapChunkSnapshot.COLUMNS];
        int[] canopyRgb = new int[WorldMapChunkSnapshot.COLUMNS];
        byte[] canopyMat = new byte[WorldMapChunkSnapshot.COLUMNS];
        byte[] canopyThickness = new byte[WorldMapChunkSnapshot.COLUMNS];
        short[] accentY = new short[WorldMapChunkSnapshot.COLUMNS];
        int[] accentRgb = new int[WorldMapChunkSnapshot.COLUMNS];
        byte[] accentShape = new byte[WorldMapChunkSnapshot.COLUMNS];
        byte[] accentMat = new byte[WorldMapChunkSnapshot.COLUMNS];

        Arrays.fill(groundY, WorldMapChunkSnapshot.NO_HEIGHT);
        Arrays.fill(waterY, WorldMapChunkSnapshot.NO_HEIGHT);
        Arrays.fill(canopyY, WorldMapChunkSnapshot.NO_HEIGHT);
        Arrays.fill(accentY, WorldMapChunkSnapshot.NO_HEIGHT);

        int capRgb = dim == WorldMapMaterials.DIM_NETHER
            ? NETHER_CUTAWAY_CAP_RGB
            : (dim == WorldMapMaterials.DIM_END ? END_CUTAWAY_CAP_RGB : OVERWORLD_CUTAWAY_CAP_RGB);

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BiomeSampleGrid biomeGrid = sampleChunkBiomes(level, baseX, clampedSlice, baseZ);

        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int idx = WorldMapChunkSnapshot.colIndex(lx, lz);
                int wx = baseX + lx;
                int wz = baseZ + lz;
                int bi = ((lz >> 2) << 2) | (lx >> 2);
                String biomeId = biomeGrid.ids[bi];
                int biomeGrassRgb = biomeGrid.grassRgb[bi];
                int biomeFoliageRgb = biomeGrid.foliageRgb[bi];
                int biomeWaterRgb = biomeGrid.waterRgb[bi];

                BlockState atSlice = chunk.getBlockState(pos.set(wx, clampedSlice, wz));
                WorldMapBlockPalette.VoxelSpec sliceSpec = resolveBlock(atSlice, biomeId, biomeGrassRgb, biomeFoliageRgb, biomeWaterRgb);

                // If the cut plane slices right through solid terrain/ceiling, check if open space exists right beneath.
                if (isSolidWall(sliceSpec.shape())) {
                    boolean exposedCavernBelow = false;
                    int openY = clampedSlice - 1;
                    int probeBottom = Math.max(minWorldY, clampedSlice - 3);
                    for (int y = clampedSlice - 1; y >= probeBottom; y--) {
                        WorldMapBlockPalette.VoxelSpec sp = resolveBlock(
                            chunk.getBlockState(pos.set(wx, y, wz)), biomeId, biomeGrassRgb, biomeFoliageRgb, biomeWaterRgb
                        );
                        if (!isSolidWall(sp.shape())) {
                            exposedCavernBelow = true;
                            openY = y;
                            break;
                        }
                    }
                    if (!exposedCavernBelow) {
                        // Solid cutaway wall cap!
                        groundY[idx] = (short) clampedSlice;
                        groundRgb[idx] = blendCutawayRgb(sliceSpec.rgb(), capRgb);
                        groundShape[idx] = WorldMapMaterials.SHAPE_FULL;
                        groundMat[idx] = WorldMapChunkSnapshot.MAT_CUTAWAY_CAP;
                        continue;
                    }
                    scanColumnDown(
                        chunk, pos, wx, wz, openY, Math.max(minWorldY, openY - 128), minWorldY,
                        biomeId, biomeGrassRgb, biomeFoliageRgb, biomeWaterRgb, idx,
                        groundY, groundRgb, groundShape, groundMat,
                        waterY, waterRgb,
                        canopyY, canopyRgb, canopyMat, canopyThickness,
                        accentY, accentRgb, accentShape, accentMat
                    );
                } else {
                    // Fast-skip empty open sky when the cut plane sits above the terrain surface
                    // (e.g. toggling Cutaway while flying high in Creative mode).
                    int surfaceHint = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz) + 1;
                    int startY = Math.min(clampedSlice, Math.max(minWorldY, surfaceHint));
                    scanColumnDown(
                        chunk, pos, wx, wz, startY, Math.max(minWorldY, startY - 128), minWorldY,
                        biomeId, biomeGrassRgb, biomeFoliageRgb, biomeWaterRgb, idx,
                        groundY, groundRgb, groundShape, groundMat,
                        waterY, waterRgb,
                        canopyY, canopyRgb, canopyMat, canopyThickness,
                        accentY, accentRgb, accentShape, accentMat
                    );
                }
            }
        }

        return new WorldMapChunkSnapshot(
            cx, cz, dim, true, clampedSlice,
            groundY, groundRgb, groundShape, groundMat,
            waterY, waterRgb,
            canopyY, canopyRgb, canopyMat, canopyThickness,
            accentY, accentRgb, accentShape, accentMat
        );
    }

    private static WorldMapChunkSnapshot sampleSurfaceInternal(ClientLevel level, LevelChunk chunk, byte dim) {
        int cx = chunk.getPos().x();
        int cz = chunk.getPos().z();
        int baseX = cx << 4;
        int baseZ = cz << 4;
        int minWorldY = level.getMinY();
        int maxWorldY = level.getMaxY();

        short[] groundY = new short[WorldMapChunkSnapshot.COLUMNS];
        int[] groundRgb = new int[WorldMapChunkSnapshot.COLUMNS];
        byte[] groundShape = new byte[WorldMapChunkSnapshot.COLUMNS];
        byte[] groundMat = new byte[WorldMapChunkSnapshot.COLUMNS];
        short[] waterY = new short[WorldMapChunkSnapshot.COLUMNS];
        int[] waterRgb = new int[WorldMapChunkSnapshot.COLUMNS];
        short[] canopyY = new short[WorldMapChunkSnapshot.COLUMNS];
        int[] canopyRgb = new int[WorldMapChunkSnapshot.COLUMNS];
        byte[] canopyMat = new byte[WorldMapChunkSnapshot.COLUMNS];
        byte[] canopyThickness = new byte[WorldMapChunkSnapshot.COLUMNS];
        short[] accentY = new short[WorldMapChunkSnapshot.COLUMNS];
        int[] accentRgb = new int[WorldMapChunkSnapshot.COLUMNS];
        byte[] accentShape = new byte[WorldMapChunkSnapshot.COLUMNS];
        byte[] accentMat = new byte[WorldMapChunkSnapshot.COLUMNS];

        Arrays.fill(groundY, WorldMapChunkSnapshot.NO_HEIGHT);
        Arrays.fill(waterY, WorldMapChunkSnapshot.NO_HEIGHT);
        Arrays.fill(canopyY, WorldMapChunkSnapshot.NO_HEIGHT);
        Arrays.fill(accentY, WorldMapChunkSnapshot.NO_HEIGHT);

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int midH = Math.max(minWorldY, Math.min(maxWorldY, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, 8, 8)));
        BiomeSampleGrid biomeGrid = sampleChunkBiomes(level, baseX, midH, baseZ);

        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int idx = WorldMapChunkSnapshot.colIndex(lx, lz);
                int wx = baseX + lx;
                int wz = baseZ + lz;
                int bi = ((lz >> 2) << 2) | (lx >> 2);
                int topY = Math.min(maxWorldY, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz) + 1);
                if (topY < minWorldY) {
                    continue;
                }
                scanColumnDown(
                    chunk, pos, wx, wz, topY, minWorldY, minWorldY,
                    biomeGrid.ids[bi], biomeGrid.grassRgb[bi], biomeGrid.foliageRgb[bi], biomeGrid.waterRgb[bi], idx,
                    groundY, groundRgb, groundShape, groundMat,
                    waterY, waterRgb,
                    canopyY, canopyRgb, canopyMat, canopyThickness,
                    accentY, accentRgb, accentShape, accentMat
                );
            }
        }

        return new WorldMapChunkSnapshot(
            cx, cz, dim, false, 0,
            groundY, groundRgb, groundShape, groundMat,
            waterY, waterRgb,
            canopyY, canopyRgb, canopyMat, canopyThickness,
            accentY, accentRgb, accentShape, accentMat
        );
    }

    private static void scanColumnDown(
        LevelChunk chunk,
        BlockPos.MutableBlockPos pos,
        int wx,
        int wz,
        int topY,
        int bottomY,
        int minWorldY,
        String biomeId,
        int dynamicGrassRgb,
        int dynamicFoliageRgb,
        int dynamicWaterRgb,
        int idx,
        short[] groundY,
        int[] groundRgb,
        byte[] groundShape,
        byte[] groundMat,
        short[] waterY,
        int[] waterRgb,
        short[] canopyY,
        int[] canopyRgb,
        byte[] canopyMat,
        byte[] canopyThickness,
        short[] accentY,
        int[] accentRgb,
        byte[] accentShape,
        byte[] accentMat
    ) {
        boolean trackingCanopy = false;
        int canopyTop = Integer.MIN_VALUE;
        int canopyBottom = Integer.MIN_VALUE;
        int canopyColor = 0;
        byte canopyMaterial = WorldMapMaterials.MAT_FOLIAGE;

        // Allow deep ocean trenches & aquifers to continue scanning cleanly to minWorldY once inside water.
        int activeBottomY = bottomY;
        for (int y = topY; y >= activeBottomY; y--) {
            BlockState st = chunk.getBlockState(pos.set(wx, y, wz));
            if (st.isAir()) {
                if (trackingCanopy) {
                    // Finalize floating canopy/tree crown above open air and keep scanning for terrain below!
                    canopyY[idx] = (short) canopyBottom;
                    canopyRgb[idx] = canopyColor;
                    canopyMat[idx] = canopyMaterial;
                    canopyThickness[idx] = (byte) Math.max(1, Math.min(8, canopyTop - canopyBottom + 1));
                    trackingCanopy = false;
                }
                continue;
            }

            WorldMapBlockPalette.VoxelSpec spec = resolveBlock(st, biomeId, dynamicGrassRgb, dynamicFoliageRgb, dynamicWaterRgb);
            byte sh = spec.shape();
            if (sh == WorldMapMaterials.SHAPE_AIR) {
                continue;
            }

            // Accent layer (torches, lanterns, flowers, carpets, snow layers, bamboo, fences)
            if (sh == WorldMapMaterials.SHAPE_TORCH
                || sh == WorldMapMaterials.SHAPE_PLANT
                || sh == WorldMapMaterials.SHAPE_CARPET
                || sh == WorldMapMaterials.SHAPE_POST
                || sh == WorldMapMaterials.SHAPE_STALK) {
                if (accentY[idx] == WorldMapChunkSnapshot.NO_HEIGHT) {
                    accentY[idx] = (short) y;
                    accentRgb[idx] = spec.rgb();
                    accentShape[idx] = sh;
                    accentMat[idx] = spec.material();
                }
                continue;
            }

            // Translucent water layer: record surface height and continue down to find the riverbed!
            if (sh == WorldMapMaterials.SHAPE_WATER) {
                if (waterY[idx] == WorldMapChunkSnapshot.NO_HEIGHT) {
                    waterY[idx] = (short) y;
                    waterRgb[idx] = spec.rgb();
                    activeBottomY = minWorldY;
                }
                continue;
            }

            // Tree foliage canopy: track vertical thickness so canopies float naturally above grass/ground!
            if (sh == WorldMapMaterials.SHAPE_FOLIAGE && canopyY[idx] == WorldMapChunkSnapshot.NO_HEIGHT && waterY[idx] == WorldMapChunkSnapshot.NO_HEIGHT) {
                if (!trackingCanopy) {
                    trackingCanopy = true;
                    canopyTop = y;
                    canopyBottom = y;
                    canopyColor = spec.rgb();
                    canopyMaterial = spec.material();
                } else {
                    canopyBottom = y;
                }
                continue;
            }

            // First solid ground / structure / glass block stops the scan!
            if (trackingCanopy) {
                canopyY[idx] = (short) canopyBottom;
                canopyRgb[idx] = canopyColor;
                canopyMat[idx] = canopyMaterial;
                canopyThickness[idx] = (byte) Math.max(1, Math.min(8, canopyTop - canopyBottom + 1));
                trackingCanopy = false;
            }
            groundY[idx] = (short) y;
            groundRgb[idx] = spec.rgb();
            groundShape[idx] = sh;
            groundMat[idx] = spec.material();
            return;
        }

        // If column was pure foliage/water with no ground reached within scan window, promote cleanly.
        if (trackingCanopy && groundY[idx] == WorldMapChunkSnapshot.NO_HEIGHT) {
            groundY[idx] = (short) canopyTop;
            groundRgb[idx] = canopyColor;
            groundShape[idx] = WorldMapMaterials.SHAPE_FOLIAGE;
            groundMat[idx] = canopyMaterial;
        } else if (waterY[idx] != WorldMapChunkSnapshot.NO_HEIGHT && groundY[idx] == WorldMapChunkSnapshot.NO_HEIGHT) {
            groundY[idx] = (short) Math.max(bottomY, waterY[idx] - 6);
            groundRgb[idx] = 0x7A8478;
            groundShape[idx] = WorldMapMaterials.SHAPE_FULL;
            groundMat[idx] = WorldMapMaterials.MAT_STONE;
        }
    }

    private record BiomeSampleGrid(String[] ids, int[] grassRgb, int[] foliageRgb, int[] waterRgb) {}

    private static BiomeSampleGrid sampleChunkBiomes(ClientLevel level, int baseX, int refY, int baseZ) {
        String[] ids = new String[16];
        int[] grassRgb = new int[16];
        int[] foliageRgb = new int[16];
        int[] waterRgb = new int[16];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int bz = 0; bz < 4; bz++) {
            for (int bx = 0; bx < 4; bx++) {
                pos.set(baseX + bx * 4 + 2, refY, baseZ + bz * 4 + 2);
                int gi = (bz << 2) | bx;
                ids[gi] = level.getBiome(pos)
                    .unwrapKey()
                    .map(k -> k.identifier().toString())
                    .orElse("minecraft:plains");
                try {
                    grassRgb[gi] = BiomeColors.getAverageGrassColor(level, pos) & 0xFFFFFF;
                    foliageRgb[gi] = BiomeColors.getAverageFoliageColor(level, pos) & 0xFFFFFF;
                    waterRgb[gi] = BiomeColors.getAverageWaterColor(level, pos) & 0xFFFFFF;
                } catch (RuntimeException ignored) {
                    // Fallback to palette heuristics if biome colors are not yet bound.
                }
            }
        }
        return new BiomeSampleGrid(ids, grassRgb, foliageRgb, waterRgb);
    }

    private static WorldMapBlockPalette.VoxelSpec resolveBlock(
        BlockState state,
        String biomeId,
        int dynamicGrassRgb,
        int dynamicFoliageRgb,
        int dynamicWaterRgb
    ) {
        if (state.isAir()) {
            return WorldMapBlockPalette.VoxelSpec.AIR;
        }
        Identifier blockKey = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String halfOrType = "";
        if (state.hasProperty(BlockStateProperties.SLAB_TYPE)) {
            halfOrType = state.getValue(BlockStateProperties.SLAB_TYPE).getSerializedName();
        } else if (state.hasProperty(BlockStateProperties.HALF)) {
            halfOrType = state.getValue(BlockStateProperties.HALF).getSerializedName();
        }
        return WorldMapBlockPalette.resolve(
            blockKey.toString(), halfOrType, biomeId,
            dynamicGrassRgb, dynamicFoliageRgb, dynamicWaterRgb
        );
    }

    private static boolean isSolidWall(byte shape) {
        return shape == WorldMapMaterials.SHAPE_FULL
            || shape == WorldMapMaterials.SHAPE_EMISSIVE_FULL
            || shape == WorldMapMaterials.SHAPE_FOLIAGE;
    }

    private static int blendCutawayRgb(int blockRgb, int capRgb) {
        int br = (blockRgb >>> 16) & 0xFF;
        int bg = (blockRgb >>> 8) & 0xFF;
        int bb = blockRgb & 0xFF;
        int cr = (capRgb >>> 16) & 0xFF;
        int cg = (capRgb >>> 8) & 0xFF;
        int cb = capRgb & 0xFF;
        int r = (cr * 3 + br) >>> 2;
        int g = (cg * 3 + bg) >>> 2;
        int b = (cb * 3 + bb) >>> 2;
        return (r << 16) | (g << 8) | b;
    }
}
