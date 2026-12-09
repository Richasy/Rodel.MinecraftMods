package io.github.richasy.seemore.core;

import io.github.richasy.seemore.core.coord.LodSectionKey;
import io.github.richasy.seemore.core.storage.CompressionCodec;
import io.github.richasy.seemore.core.storage.RegionStorageEngine;
import io.github.richasy.seemore.core.storage.SectionCodec;
import io.github.richasy.seemore.core.voxel.LodWorld;
import io.github.richasy.seemore.core.voxel.MaterialPalette;
import io.github.richasy.seemore.core.voxel.SectionArenaPool;
import io.github.richasy.seemore.core.voxel.TintMode;
import io.github.richasy.seemore.core.voxel.VoxelData;
import io.github.richasy.seemore.core.voxel.VoxelSection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class RegionStorageTest {
    @Test
    void zstdAndLz4RoundTripWithHighCompressionAndCrc32cProtection(@TempDir Path tmpDir) throws IOException {
        MaterialPalette palette = new MaterialPalette();
        int stoneId = palette.registerState(
                "minecraft:stone",
                MaterialPalette.packRgba(120, 120, 120, 255),
                MaterialPalette.packRgba(120, 120, 120, 255),
                MaterialPalette.packRgba(120, 120, 120, 255),
                VoxelData.FLAG_OPAQUE,
                TintMode.NONE);
        int grassId = palette.registerState(
                "minecraft:grass_block",
                MaterialPalette.packRgba(255, 255, 255, 255),
                MaterialPalette.packRgba(134, 96, 67, 255),
                MaterialPalette.packRgba(134, 96, 67, 255),
                VoxelData.FLAG_OPAQUE | MaterialPalette.FLAG_TINTED_TOP_ONLY,
                TintMode.GRASS);
        palette.registerBiome("terravista:alpine_meadow", 0x6AA84F, 0x558B2F, 0x2E86C1);

        long stone = VoxelData.pack(stoneId, 1, 0, 0, VoxelData.FLAG_OPAQUE, 15, 0);
        long grass = VoxelData.pack(grassId, 1, 15, 0, VoxelData.FLAG_OPAQUE, 15, 0);

        try (LodWorld world = new LodWorld(palette)) {
            long key = LodSectionKey.pack(0, -3, 2, 7);
            world.withSectionWrite(key, sec -> {
                for (int z = 0; z < 32; z++) {
                    for (int x = 0; x < 32; x++) {
                        int h = 10 + ((x + z) & 7);
                        for (int y = 0; y < h; y++) {
                            sec.set(x, y, z, y == h - 1 ? grass : stone);
                        }
                    }
                }
                return null;
            });
            VoxelSection original = world.getSection(key);
            assertNotNull(original);

            SectionCodec.EncodedSection zstdEncoded = SectionCodec.encode(original, CompressionCodec.ZSTD);
            SectionCodec.EncodedSection lz4Encoded = SectionCodec.encode(original, CompressionCodec.LZ4);
            assertTrue(
                    zstdEncoded.payload().length < 4096,
                    "Expected high Zstd compression (< 4 KiB vs 256 KiB raw), got: " + zstdEncoded.payload().length);
            assertTrue(
                    lz4Encoded.payload().length < 8192,
                    "Expected compact LZ4 compression (< 8 KiB), got: " + lz4Encoded.payload().length);

            // Bit-flip corruption must trigger CRC32C rejection!
            byte[] tampered = zstdEncoded.payload().clone();
            tampered[tampered.length / 2] ^= 0x55;
            SectionCodec.EncodedSection bad = new SectionCodec.EncodedSection(
                    zstdEncoded.sectionKey(),
                    zstdEncoded.codec(),
                    zstdEncoded.uncompressedLength(),
                    tampered,
                    zstdEncoded.crc32c());
            try (SectionArenaPool verifyPool = new SectionArenaPool()) {
                VoxelSection dst = new VoxelSection(key, verifyPool.acquireCleared());
                assertThrows(IOException.class, () -> SectionCodec.decodeInto(bad, dst));

                // End-to-end RegionStorageEngine + Palette persistence
                RegionStorageEngine storage = new RegionStorageEngine(tmpDir, CompressionCodec.ZSTD);
                storage.savePalette(palette);
                storage.saveSections(List.of(original));

                MaterialPalette reloadedPalette = storage.loadPaletteIfPresent();
                assertNotNull(reloadedPalette);
                assertEquals(stoneId, reloadedPalette.registerState("minecraft:stone", 0, 0, 0, 0, TintMode.NONE));

                assertTrue(storage.loadSection(key, dst));
                assertEquals(original.nonEmptyCount(), dst.nonEmptyCount());
                for (int i = 0; i < VoxelSection.VOLUME; i++) {
                    assertEquals(original.getByIndex(i), dst.getByIndex(i));
                }

                // Corrupting the region file on disk must degrade safely without throwing.
                Path regionPath = storage.regionPathForSection(key);
                byte[] disk = Files.readAllBytes(regionPath);
                disk[disk.length - 1] = (byte) (disk[disk.length - 1] ^ 0xFF);
                Files.write(regionPath, disk);
                assertFalse(storage.loadSection(key, dst));
            }
        }
    }
}
