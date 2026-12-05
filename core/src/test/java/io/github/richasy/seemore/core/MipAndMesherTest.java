package io.github.richasy.seemore.core;

import io.github.richasy.seemore.core.coord.LodSectionKey;
import io.github.richasy.seemore.core.mesh.GreedyMesher;
import io.github.richasy.seemore.core.mesh.PackedQuad;
import io.github.richasy.seemore.core.mesh.SectionMeshData;
import io.github.richasy.seemore.core.voxel.LodWorld;
import io.github.richasy.seemore.core.voxel.MaterialPalette;
import io.github.richasy.seemore.core.voxel.TintMode;
import io.github.richasy.seemore.core.voxel.VoxelData;
import io.github.richasy.seemore.core.voxel.VoxelSection;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class MipAndMesherTest {
    @Test
    void greedyMesherMergesFlat32x32LayerIntoSixQuads() {
        MaterialPalette palette = new MaterialPalette();
        int grassId = palette.registerState(
                "minecraft:grass_block",
                MaterialPalette.packRgba(255, 255, 255, 255),
                MaterialPalette.packRgba(134, 96, 67, 255),
                MaterialPalette.packRgba(134, 96, 67, 255),
                VoxelData.FLAG_OPAQUE | MaterialPalette.FLAG_TINTED_TOP_ONLY,
                TintMode.GRASS);
        int plainsId = palette.registerBiome("minecraft:plains", 0x91BD59, 0x77AB2F, 0x3F76E4);
        long grassVoxel = VoxelData.pack(grassId, plainsId, 15, 0, VoxelData.FLAG_OPAQUE, 15, 0);

        try (LodWorld world = new LodWorld(palette)) {
            long key = LodSectionKey.pack(0, 0, 2, 0);
            world.withSectionWrite(key, sec -> {
                for (int z = 0; z < 32; z++) {
                    for (int x = 0; x < 32; x++) {
                        sec.set(x, 0, z, grassVoxel);
                    }
                }
                return null;
            });

            VoxelSection sec = world.getSection(key);
            assertNotNull(sec);
            SectionMeshData mesh = GreedyMesher.mesh(
                    sec, palette, null, null, null, null, null, null, new GreedyMesher.Scratch());

            // 1 top 32x32 + 1 bottom 32x32 + 4 side 32x1 strips = 6 quads total!
            assertEquals(6, mesh.totalQuadCount());
            assertEquals(1, mesh.bucketCount(PackedQuad.FACE_POS_Y));
            assertEquals(1, mesh.bucketCount(PackedQuad.FACE_NEG_Y));
            assertEquals(0, mesh.translucentQuadCount());
            long topQuad = mesh.quads()[0];
            assertEquals(32, PackedQuad.width(topQuad));
            assertEquals(32, PackedQuad.height(topQuad));
            assertEquals(0, mesh.minX());
            assertEquals(32, mesh.maxX());
            assertEquals(0, mesh.minY());
            assertEquals(1, mesh.maxY());
            assertEquals(0, mesh.minZ());
            assertEquals(32, mesh.maxZ());
        }
    }

    @Test
    void neighborHaloCullsSharedBoundaryAndPreservesWaterOverStone() {
        MaterialPalette palette = new MaterialPalette();
        int stoneId = palette.registerState(
                "minecraft:stone",
                MaterialPalette.packRgba(125, 125, 125, 255),
                MaterialPalette.packRgba(125, 125, 125, 255),
                MaterialPalette.packRgba(125, 125, 125, 255),
                VoxelData.FLAG_OPAQUE,
                TintMode.NONE);
        int waterId = palette.registerState(
                "minecraft:water",
                MaterialPalette.packRgba(255, 255, 255, 180),
                MaterialPalette.packRgba(255, 255, 255, 180),
                MaterialPalette.packRgba(255, 255, 255, 180),
                VoxelData.FLAG_TRANSLUCENT | VoxelData.FLAG_FLUID,
                TintMode.WATER);
        long stone = VoxelData.pack(stoneId, 0, 15, 0, VoxelData.FLAG_OPAQUE, 15, 0);
        long water = VoxelData.pack(waterId, 0, 15, 0, VoxelData.FLAG_TRANSLUCENT | VoxelData.FLAG_FLUID, 15, 0);

        try (LodWorld world = new LodWorld(palette)) {
            long k0 = LodSectionKey.pack(0, 0, 0, 0);
            long kTop = LodSectionKey.pack(0, 0, 1, 0);
            world.withSectionWrite(k0, sec -> {
                sec.set(5, 31, 5, stone);
                sec.set(10, 0, 10, stone);
                sec.set(10, 1, 10, water);
                return null;
            });
            world.withSectionWrite(kTop, sec -> {
                sec.set(5, 0, 5, stone);
                return null;
            });

            VoxelSection sec0 = world.getSection(k0);
            VoxelSection secTop = world.getSection(kTop);
            assertNotNull(sec0);
            assertNotNull(secTop);

            SectionMeshData withNeighbor = GreedyMesher.mesh(
                    sec0, palette, secTop, null, null, null, null, null, new GreedyMesher.Scratch());
            // Stone at (5,31,5) loses its +Y face against secTop(5,0,5); stone at (10,0,10) keeps +Y under translucent water!
            assertEquals(1, withNeighbor.bucketCount(PackedQuad.FACE_POS_Y));
            // Water at (10,1,10) has 5 exposed translucent faces (bottom hidden against opaque stone).
            assertEquals(5, withNeighbor.translucentQuadCount());
        }
    }

    @Test
    void mipPropagationPreservesSurfaceCapAndEarlyTerminatesWhenUnchanged() {
        MaterialPalette palette = new MaterialPalette();
        int dirtId = palette.registerState(
                "minecraft:dirt",
                MaterialPalette.packRgba(134, 96, 67, 255),
                MaterialPalette.packRgba(134, 96, 67, 255),
                MaterialPalette.packRgba(134, 96, 67, 255),
                VoxelData.FLAG_OPAQUE,
                TintMode.NONE);
        int grassId = palette.registerState(
                "minecraft:grass_block",
                MaterialPalette.packRgba(255, 255, 255, 255),
                MaterialPalette.packRgba(134, 96, 67, 255),
                MaterialPalette.packRgba(134, 96, 67, 255),
                VoxelData.FLAG_OPAQUE | MaterialPalette.FLAG_TINTED_TOP_ONLY,
                TintMode.GRASS);
        long dirt = VoxelData.pack(dirtId, 0, 0, 0, VoxelData.FLAG_OPAQUE, 15, 0);
        long grass = VoxelData.pack(grassId, 0, 15, 0, VoxelData.FLAG_OPAQUE, 15, 0);

        try (LodWorld world = new LodWorld(palette)) {
            long l0 = LodSectionKey.pack(0, 0, 0, 0);
            world.withSectionWrite(l0, sec -> {
                // Fill bottom y=0 with dirt and top y=1 with grass across 2x2x2 cells.
                for (int z = 0; z < 32; z++) {
                    for (int x = 0; x < 32; x++) {
                        sec.set(x, 0, z, dirt);
                        sec.set(x, 1, z, grass);
                    }
                }
                return null;
            });

            List<Long> modified = new ArrayList<>();
            world.propagateUpward(l0, 4, modified::add);
            assertEquals(4, modified.size()); // L1, L2, L3, L4

            VoxelSection l1 = world.getSection(LodSectionKey.parentKey(l0));
            assertNotNull(l1);
            long sample = l1.get(0, 0, 0);
            assertFalse(VoxelData.isAir(sample));
            assertEquals(grassId, VoxelData.stateId(sample), "Top grass cap must win over buried dirt");
            assertEquals(15, VoxelData.skyLight(sample));

            // Re-running with no changes must early-terminate with 0 modified parents!
            List<Long> secondRun = new ArrayList<>();
            world.propagateUpward(l0, 4, secondRun::add);
            assertTrue(secondRun.isEmpty());
        }
    }
}
