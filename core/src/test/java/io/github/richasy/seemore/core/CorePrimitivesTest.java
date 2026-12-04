package io.github.richasy.seemore.core;

import io.github.richasy.seemore.core.coord.LodSectionKey;
import io.github.richasy.seemore.core.mesh.PackedQuad;
import io.github.richasy.seemore.core.voxel.VoxelData;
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
}
