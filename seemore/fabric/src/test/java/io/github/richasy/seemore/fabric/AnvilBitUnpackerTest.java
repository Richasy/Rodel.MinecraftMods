package io.github.richasy.seemore.fabric;

import io.github.richasy.seemore.fabric.ingest.AnvilWorldImporter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AnvilBitUnpackerTest {
    @Test
    void bitsForPaletteSizeMatchesMinecraftPaddedBitWidths() {
        assertEquals(0, AnvilWorldImporter.bitsForPaletteSize(1));
        assertEquals(1, AnvilWorldImporter.bitsForPaletteSize(2));
        assertEquals(2, AnvilWorldImporter.bitsForPaletteSize(3));
        assertEquals(2, AnvilWorldImporter.bitsForPaletteSize(4));
        assertEquals(3, AnvilWorldImporter.bitsForPaletteSize(5));
        assertEquals(4, AnvilWorldImporter.bitsForPaletteSize(16));
        assertEquals(5, AnvilWorldImporter.bitsForPaletteSize(17));
        assertEquals(9, AnvilWorldImporter.bitsForPaletteSize(512));
    }

    @Test
    void unpacksPaddedLongArraysWithoutCrossLongSpanning() {
        // 5-bit entries -> 64 / 5 = 12 entries per long (4 unused high padding bits per long)
        int bits = 5;
        int perLong = 64 / bits;
        long mask = (1L << bits) - 1L;
        int totalEntries = 30;
        long[] packed = new long[(totalEntries + perLong - 1) / perLong];
        for (int i = 0; i < totalEntries; i++) {
            int val = (i * 7 + 3) & 31;
            int longIdx = i / perLong;
            int bitOff = (i % perLong) * bits;
            packed[longIdx] |= ((long) val) << bitOff;
        }
        for (int i = 0; i < totalEntries; i++) {
            int expected = (i * 7 + 3) & 31;
            assertEquals(expected, AnvilWorldImporter.unpackPaddedIndex(packed, i, bits, perLong, mask));
        }
    }
}
