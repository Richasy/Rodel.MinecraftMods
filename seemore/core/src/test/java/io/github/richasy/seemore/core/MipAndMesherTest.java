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

    @Test
    void sealedDarkCavesCullBelowSeaLevelWhileWorldEdgeAndOpenSkyCliffsReceiveDaylight() {
        MaterialPalette palette = new MaterialPalette();
        int stoneId = palette.registerState(
                "minecraft:stone",
                MaterialPalette.packRgba(125, 125, 125, 255),
                MaterialPalette.packRgba(125, 125, 125, 255),
                MaterialPalette.packRgba(125, 125, 125, 255),
                VoxelData.FLAG_OPAQUE,
                TintMode.NONE);
        long darkStone = VoxelData.pack(stoneId, 0, 0, 0, VoxelData.FLAG_OPAQUE, 15, 0);
        long litStone = VoxelData.pack(stoneId, 0, 0, 12, VoxelData.FLAG_OPAQUE, 15, 0);

        try (LodWorld world = new LodWorld(palette)) {
            // Section at Y=0..31 (below sea level)
            long k = LodSectionKey.pack(0, 0, 0, 0);
            world.withSectionWrite(k, sec -> {
                // Sealed subterranean cave box: solid dark stone walls + roof + floor around air (10,10,10)
                for (int y = 9; y <= 11; y++) {
                    for (int z = 9; z <= 11; z++) {
                        for (int x = 9; x <= 11; x++) {
                            if (x != 10 || y != 10 || z != 10) {
                                sec.set(x, y, z, darkStone);
                            }
                        }
                    }
                }
                // Lit interior stone block at (20, 10, 20)
                sec.set(20, 10, 20, litStone);
                // World-edge stone block at x=0 bordering missing -X neighbor
                sec.set(0, 15, 15, darkStone);
                // Interior world-edge vertical cliff at z=16 bordering completely empty column z=15
                sec.set(5, 15, 16, darkStone);
                return null;
            });
            VoxelSection sec = world.getSection(k);
            assertNotNull(sec);
            SectionMeshData mesh = GreedyMesher.mesh(
                    sec, palette, null, null, null, null, null, null, new GreedyMesher.Scratch(), true);

            // Verify ZERO interior cave faces emitted into the sealed air cavity at (10,10,10)
            for (long q : mesh.quads()) {
                int qx = PackedQuad.x(q);
                int qy = PackedQuad.y(q);
                int qz = PackedQuad.z(q);
                int dir = PackedQuad.faceDir(q);
                boolean facesCavity = (dir == PackedQuad.FACE_POS_Y && qx == 10 && qy == 9 && qz == 10)
                        || (dir == PackedQuad.FACE_NEG_Y && qx == 10 && qy == 11 && qz == 10)
                        || (dir == PackedQuad.FACE_POS_Z && qx == 10 && qy == 10 && qz == 9)
                        || (dir == PackedQuad.FACE_NEG_Z && qx == 10 && qy == 10 && qz == 11)
                        || (dir == PackedQuad.FACE_POS_X && qx == 9 && qy == 10 && qz == 10)
                        || (dir == PackedQuad.FACE_NEG_X && qx == 11 && qy == 10 && qz == 10);
                assertFalse(facesCavity, "Sealed subterranean cave interior face must be culled");
            }

            int negXStart = 0;
            for (int b = 0; b < PackedQuad.FACE_NEG_X; b++) {
                negXStart += mesh.bucketCount(b);
            }
            boolean foundDaylitEdge = false;
            for (int i = 0; i < mesh.bucketCount(PackedQuad.FACE_NEG_X); i++) {
                long q = mesh.quads()[negXStart + i];
                if (PackedQuad.x(q) == 0 && PackedQuad.y(q) == 15 && PackedQuad.z(q) == 15) {
                    assertEquals(15, PackedQuad.skyLight(q));
                    foundDaylitEdge = true;
                }
            }
            assertTrue(foundDaylitEdge, "Exposed world-edge cliff face must receive daylight fallback");

            int negZStart = 0;
            for (int b = 0; b < PackedQuad.FACE_NEG_Z; b++) {
                negZStart += mesh.bucketCount(b);
            }
            boolean foundInteriorCliff = false;
            for (int i = 0; i < mesh.bucketCount(PackedQuad.FACE_NEG_Z); i++) {
                long q = mesh.quads()[negZStart + i];
                if (PackedQuad.x(q) == 5 && PackedQuad.y(q) == 15 && PackedQuad.z(q) == 16) {
                    assertEquals(15, PackedQuad.skyLight(q));
                    foundInteriorCliff = true;
                }
            }
            assertTrue(foundInteriorCliff, "Interior world-edge cliff bordering empty column must receive daylight");

            // Section at Y=64..95 (above sea level): roofed cave stays dark, open-sky chunk-border step gets sky=15
            long hiKey = LodSectionKey.pack(0, 0, 2, 0);
            world.withSectionWrite(hiKey, sec2 -> {
                // Chunk-border cliff step at z=16 with floor below at z=15, y=4 and open sky above y=5..31
                sec2.set(8, 5, 16, darkStone);
                sec2.set(8, 4, 15, darkStone);
                // Roofed dark cave face at (20, 5, 16) with opaque ceiling directly above air (20, 5, 15)
                sec2.set(20, 5, 16, darkStone);
                sec2.set(20, 8, 15, darkStone);
                return null;
            });
            SectionMeshData hiMesh = GreedyMesher.mesh(
                    world.getSection(hiKey), palette, null, null, null, null, null, null, new GreedyMesher.Scratch(), true);
            int hiNegZStart = 0;
            for (int b = 0; b < PackedQuad.FACE_NEG_Z; b++) {
                hiNegZStart += hiMesh.bucketCount(b);
            }
            int stepSky = -1;
            int caveSky = -1;
            for (int i = 0; i < hiMesh.bucketCount(PackedQuad.FACE_NEG_Z); i++) {
                long q = hiMesh.quads()[hiNegZStart + i];
                if (PackedQuad.x(q) == 8 && PackedQuad.y(q) == 5 && PackedQuad.z(q) == 16) {
                    stepSky = PackedQuad.skyLight(q);
                } else if (PackedQuad.x(q) == 20 && PackedQuad.y(q) == 5 && PackedQuad.z(q) == 16) {
                    caveSky = PackedQuad.skyLight(q);
                }
            }
            assertEquals(15, stepSky, "Open-sky chunk-border hillside step above sea level must get daylight");
            assertEquals(0, caveSky, "Roofed mountain cave interior must remain dark");
        }
    }

    @Test
    void coarserLodSurfaceBoundaryEmitsWatertightSkirtWhileSubsurfaceRemainsCulled() {
        MaterialPalette palette = new MaterialPalette();
        int stoneId = palette.registerState(
                "minecraft:stone",
                MaterialPalette.packRgba(125, 125, 125, 255),
                MaterialPalette.packRgba(125, 125, 125, 255),
                MaterialPalette.packRgba(125, 125, 125, 255),
                VoxelData.FLAG_OPAQUE,
                TintMode.NONE);
        long stone = VoxelData.pack(stoneId, 0, 15, 0, VoxelData.FLAG_OPAQUE, 15, 0);

        try (LodWorld world = new LodWorld(palette)) {
            long kCenter = LodSectionKey.pack(1, 0, 1, 0);
            long kNegX = LodSectionKey.pack(1, -1, 1, 0);
            world.withSectionWrite(kCenter, sec -> {
                // Subsurface block at y=5 and exposed surface block at y=6 along x=0
                sec.set(0, 5, 10, stone);
                sec.set(0, 6, 10, stone);
                return null;
            });
            world.withSectionWrite(kNegX, sec -> {
                sec.set(31, 5, 10, stone);
                sec.set(31, 6, 10, stone);
                return null;
            });

            SectionMeshData mesh = GreedyMesher.mesh(
                    world.getSection(kCenter),
                    palette,
                    null,
                    null,
                    null,
                    null,
                    null,
                    world.getSection(kNegX),
                    new GreedyMesher.Scratch(),
                    true);
            // Surface voxel y=6 emits a watertight -X boundary skirt; buried y=5 remains culled.
            assertEquals(1, mesh.bucketCount(PackedQuad.FACE_NEG_X));
            int negXStart = 0;
            for (int b = 0; b < PackedQuad.FACE_NEG_X; b++) {
                negXStart += mesh.bucketCount(b);
            }
            long skirt = mesh.quads()[negXStart];
            assertEquals(0, PackedQuad.x(skirt));
            assertEquals(6, PackedQuad.y(skirt));
            assertEquals(10, PackedQuad.z(skirt));
        }
    }
}
