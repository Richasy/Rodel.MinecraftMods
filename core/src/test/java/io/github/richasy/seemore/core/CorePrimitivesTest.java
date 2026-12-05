package io.github.richasy.seemore.core;

import io.github.richasy.seemore.core.coord.LodSectionKey;
import io.github.richasy.seemore.core.mesh.PackedQuad;
import io.github.richasy.seemore.core.voxel.SectionArenaPool;
import io.github.richasy.seemore.core.voxel.VoxelData;
import io.github.richasy.seemore.core.voxel.VoxelSection;
import org.junit.jupiter.api.Test;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class CorePrimitivesTest {
    @Test
    void lodSectionKeyRoundTripsExtremesAndParent() {
        long negKey = LodSectionKey.pack(0, -123456, -128, -987654);
        assertEquals(0, LodSectionKey.lodLevel(negKey));
        assertEquals(-123456, LodSectionKey.sectionX(negKey));
        assertEquals(-128, LodSectionKey.sectionY(negKey));
        assertEquals(-987654, LodSectionKey.sectionZ(negKey));

        long parent = LodSectionKey.parentKey(negKey);
        assertEquals(1, LodSectionKey.lodLevel(parent));
        assertEquals(-123456 >> 1, LodSectionKey.sectionX(parent));
        assertEquals(-128 >> 1, LodSectionKey.sectionY(parent));
        assertEquals(-987654 >> 1, LodSectionKey.sectionZ(parent));

        long maxLod = LodSectionKey.pack(LodSectionKey.MAX_LOD, LodSectionKey.MAX_XZ, LodSectionKey.MAX_Y, LodSectionKey.MIN_XZ);
        assertEquals(LodSectionKey.MAX_LOD, LodSectionKey.lodLevel(maxLod));
        assertEquals(LodSectionKey.MAX_XZ, LodSectionKey.sectionX(maxLod));
        assertEquals(LodSectionKey.MAX_Y, LodSectionKey.sectionY(maxLod));
        assertEquals(LodSectionKey.MIN_XZ, LodSectionKey.sectionZ(maxLod));
        assertThrows(IllegalArgumentException.class, () -> LodSectionKey.parentKey(maxLod));
    }

    @Test
    void voxelDataRoundTripsOffHeapSegment() {
        assertTrue(VoxelData.isAir(VoxelData.AIR));

        long stone = VoxelData.pack(4097, 512, 15, 7, VoxelData.FLAG_OPAQUE | VoxelData.FLAG_FLUID, 14, 0xA5);
        assertFalse(VoxelData.isAir(stone));
        assertEquals(4097, VoxelData.stateId(stone));
        assertEquals(512, VoxelData.biomeId(stone));
        assertEquals(15, VoxelData.skyLight(stone));
        assertEquals(7, VoxelData.blockLight(stone));
        assertTrue(VoxelData.isOpaque(stone));
        assertTrue(VoxelData.isFluid(stone));
        assertFalse(VoxelData.isTranslucent(stone));
        assertEquals(14, VoxelData.occupancy(stone));
        assertEquals(0xA5, VoxelData.metadata(stone));

        try (Arena arena = Arena.ofConfined()) {
            MemorySegment section = arena.allocate(ValueLayout.JAVA_LONG, 32L * 32L * 32L);
            assertTrue(VoxelData.isAir(section.getAtIndex(ValueLayout.JAVA_LONG, 0)));
            section.setAtIndex(ValueLayout.JAVA_LONG, 1024, stone);
            assertEquals(stone, section.getAtIndex(ValueLayout.JAVA_LONG, 1024));
        }
    }

    @Test
    void packedQuadRoundTripsExact64BitLayout() {
        long quad = PackedQuad.pack(31, 17, 0, 32, 16, PackedQuad.FACE_NEG_Z, 12, 9, 1048575, 0xF3);
        assertEquals(8, PackedQuad.BYTES);
        assertEquals(31, PackedQuad.x(quad));
        assertEquals(17, PackedQuad.y(quad));
        assertEquals(0, PackedQuad.z(quad));
        assertEquals(32, PackedQuad.width(quad));
        assertEquals(16, PackedQuad.height(quad));
        assertEquals(PackedQuad.FACE_NEG_Z, PackedQuad.faceDir(quad));
        assertEquals(12, PackedQuad.skyLight(quad));
        assertEquals(9, PackedQuad.blockLight(quad));
        assertEquals(1048575, PackedQuad.materialId(quad));
        assertEquals(0xF3, PackedQuad.shadingFlags(quad));
    }

    @Test
    void adaptivePalettedVoxelSectionPromotesAcrossAllTiersAndSavesMemory() {
        try (SectionArenaPool pool = new SectionArenaPool()) {
            long key = LodSectionKey.pack(0, 1, 2, 3);
            VoxelSection sec = new VoxelSection(key, pool);
            assertEquals(0L, pool.allocatedBytes(), "Uniform air section must allocate 0 off-heap bytes");
            assertTrue(sec.isEmpty());

            // Promote 0 -> 4-bit (1..15 distinct non-air states)
            for (int i = 1; i <= 15; i++) {
                long v = VoxelData.pack(i, 0, 15, 0, VoxelData.FLAG_OPAQUE, 15, 0);
                assertTrue(sec.set(i, 0, 0, v));
            }
            assertEquals(15, sec.nonEmptyCount());

            // Promote 4-bit -> 8-bit (16..255 distinct non-air states)
            for (int i = 16; i <= 255; i++) {
                long v = VoxelData.pack(i, 0, 15, 0, VoxelData.FLAG_OPAQUE, 15, 0);
                assertTrue(sec.set(i & 31, (i >>> 5) & 31, 1, v));
            }
            assertEquals(255, sec.nonEmptyCount());

            // Promote 8-bit -> 16-bit (>256 distinct non-air states)
            for (int i = 256; i <= 400; i++) {
                long v = VoxelData.pack(i, 0, 15, 0, VoxelData.FLAG_OPAQUE, 15, 0);
                assertTrue(sec.set(i & 31, (i >>> 5) & 31, 2, v));
            }
            assertEquals(400, sec.nonEmptyCount());

            // Verify exact round-trip of every written voxel across all tier promotions
            for (int i = 1; i <= 15; i++) {
                assertEquals(i, VoxelData.stateId(sec.get(i, 0, 0)));
            }
            for (int i = 16; i <= 255; i++) {
                assertEquals(i, VoxelData.stateId(sec.get(i & 31, (i >>> 5) & 31, 1)));
            }
            for (int i = 256; i <= 400; i++) {
                assertEquals(i, VoxelData.stateId(sec.get(i & 31, (i >>> 5) & 31, 2)));
            }
            assertTrue(VoxelData.isAir(sec.get(31, 31, 31)));
        }
    }
}
