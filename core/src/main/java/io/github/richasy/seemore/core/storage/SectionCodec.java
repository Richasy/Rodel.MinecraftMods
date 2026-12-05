package io.github.richasy.seemore.core.storage;

import com.github.luben.zstd.Zstd;
import io.github.richasy.seemore.core.voxel.VoxelSection;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.jpountz.lz4.LZ4Compressor;
import net.jpountz.lz4.LZ4Factory;
import net.jpountz.lz4.LZ4FastDecompressor;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.zip.CRC32C;

/**
 * High-ratio section encoder combining per-section local palette bit-packing with off-heap Zstd/LZ4
 * compression and hardware-accelerated {@link CRC32C} integrity checks.
 */
public final class SectionCodec {
    private static final int ZSTD_DEFAULT_LEVEL = 3;
    private static final LZ4Factory LZ4 = LZ4Factory.fastestInstance();
    private static final LZ4Compressor LZ4_COMPRESSOR = LZ4.fastCompressor();
    private static final LZ4FastDecompressor LZ4_DECOMPRESSOR = LZ4.fastDecompressor();
    private static final int MAX_REUSED_DIRECT_BYTES = 512 * 1024;
    private static final ThreadLocal<ByteBuffer> RAW_SCRATCH = new ThreadLocal<>();
    private static final ThreadLocal<ByteBuffer> COMP_SCRATCH = new ThreadLocal<>();

    private SectionCodec() {
    }

    private static ByteBuffer borrowDirect(ThreadLocal<ByteBuffer> slot, int minCapacity) {
        ByteBuffer buf = slot.get();
        if (buf == null || buf.capacity() < minCapacity) {
            int cap = Math.max(minCapacity, 64 * 1024);
            buf = ByteBuffer.allocateDirect(cap).order(ByteOrder.LITTLE_ENDIAN);
            if (cap <= MAX_REUSED_DIRECT_BYTES) {
                slot.set(buf);
            }
        }
        buf.clear().limit(minCapacity);
        return buf;
    }

    /**
     * Encodes a 32x32x32 section into a palette-packed, compressed byte payload with CRC32C metadata.
     */
    public static EncodedSection encode(VoxelSection section, CompressionCodec codec) {
        Long2IntOpenHashMap paletteMap = new Long2IntOpenHashMap(64);
        paletteMap.defaultReturnValue(-1);
        long[] paletteEntries = new long[64];
        int paletteSize = 0;
        int[] indices = new int[VoxelSection.VOLUME];

        for (int i = 0; i < VoxelSection.VOLUME; i++) {
            long v = section.getByIndex(i);
            int idx = paletteMap.get(v);
            if (idx < 0) {
                idx = paletteSize++;
                if (idx == paletteEntries.length) {
                    paletteEntries = java.util.Arrays.copyOf(paletteEntries, paletteEntries.length << 1);
                }
                paletteEntries[idx] = v;
                paletteMap.put(v, idx);
            }
            indices[i] = idx;
        }

        int bitsPerEntry = paletteSize <= 1 ? 0 : 32 - Integer.numberOfLeadingZeros(paletteSize - 1);
        int packedLongs = bitsPerEntry == 0 ? 0 : (int) (((long) VoxelSection.VOLUME * bitsPerEntry + 63L) >>> 6);
        int uncompressedLen = 4 + 1 + (paletteSize * Long.BYTES) + (packedLongs * Long.BYTES);

        ByteBuffer raw = borrowDirect(RAW_SCRATCH, uncompressedLen);
        raw.putInt(paletteSize);
        raw.put((byte) bitsPerEntry);
        for (int i = 0; i < paletteSize; i++) {
            raw.putLong(paletteEntries[i]);
        }
        if (bitsPerEntry > 0) {
            long bitMask = (1L << bitsPerEntry) - 1L;
            long acc = 0L;
            int bitPos = 0;
            for (int i = 0; i < VoxelSection.VOLUME; i++) {
                long val = indices[i] & bitMask;
                acc |= val << bitPos;
                bitPos += bitsPerEntry;
                if (bitPos >= 64) {
                    raw.putLong(acc);
                    bitPos -= 64;
                    acc = bitPos > 0 ? (val >>> (bitsPerEntry - bitPos)) : 0L;
                }
            }
            if (bitPos > 0) {
                raw.putLong(acc);
            }
        }
        raw.flip();

        byte[] compressed = switch (codec) {
            case NONE -> {
                byte[] out = new byte[uncompressedLen];
                raw.get(out);
                yield out;
            }
            case LZ4 -> {
                int maxLen = LZ4_COMPRESSOR.maxCompressedLength(uncompressedLen);
                ByteBuffer dst = borrowDirect(COMP_SCRATCH, maxLen);
                LZ4_COMPRESSOR.compress(raw, dst);
                dst.flip();
                byte[] out = new byte[dst.remaining()];
                dst.get(out);
                yield out;
            }
            case ZSTD -> {
                long bound = Zstd.compressBound(uncompressedLen);
                ByteBuffer dst = borrowDirect(COMP_SCRATCH, (int) bound);
                long written = Zstd.compressDirectByteBuffer(dst, 0, (int) bound, raw, 0, uncompressedLen, ZSTD_DEFAULT_LEVEL);
                if (Zstd.isError(written)) {
                    throw new IllegalStateException("Zstd compression failed: " + Zstd.getErrorName(written));
                }
                byte[] out = new byte[(int) written];
                dst.position(0).limit((int) written);
                dst.get(out);
                yield out;
            }
        };

        CRC32C crc = new CRC32C();
        crc.update(compressed);
        return new EncodedSection(section.key(), codec, uncompressedLen, compressed, (int) crc.getValue());
    }

    /**
     * Verifies {@link CRC32C}, decompresses, and decodes directly into {@code target}.
     */
    public static void decodeInto(EncodedSection encoded, VoxelSection target) throws IOException {
        CRC32C crc = new CRC32C();
        crc.update(encoded.payload());
        if ((int) crc.getValue() != encoded.crc32c()) {
            throw new IOException("CRC32C verification failed for section " + encoded.sectionKey());
        }

        ByteBuffer raw = borrowDirect(RAW_SCRATCH, encoded.uncompressedLength());
        switch (encoded.codec()) {
            case NONE -> raw.put(encoded.payload());
            case LZ4 -> {
                ByteBuffer src = borrowDirect(COMP_SCRATCH, encoded.payload().length);
                src.put(encoded.payload()).flip();
                LZ4_DECOMPRESSOR.decompress(src, 0, raw, 0, encoded.uncompressedLength());
                raw.position(encoded.uncompressedLength());
            }
            case ZSTD -> {
                ByteBuffer src = borrowDirect(COMP_SCRATCH, encoded.payload().length);
                src.put(encoded.payload()).flip();
                long res = Zstd.decompressDirectByteBuffer(
                        raw, 0, encoded.uncompressedLength(), src, 0, encoded.payload().length);
                if (Zstd.isError(res) || res != encoded.uncompressedLength()) {
                    throw new IOException("Zstd decompression failed: " + Zstd.getErrorName(res));
                }
                raw.position(encoded.uncompressedLength());
            }
        }
        raw.flip();

        int paletteSize = raw.getInt();
        int bitsPerEntry = raw.get() & 0xFF;
        if (paletteSize <= 0 || paletteSize > VoxelSection.VOLUME || bitsPerEntry > 16) {
            throw new IOException("Invalid palette header: size=" + paletteSize + " bits=" + bitsPerEntry);
        }
        long[] palette = new long[paletteSize];
        for (int i = 0; i < paletteSize; i++) {
            palette[i] = raw.getLong();
        }

        if (bitsPerEntry == 0) {
            long fill = palette[0];
            for (int i = 0; i < VoxelSection.VOLUME; i++) {
                target.setRawByIndex(i, fill);
            }
            target.recomputeNonEmptyCount();
            return;
        }

        long bitMask = (1L << bitsPerEntry) - 1L;
        long current = raw.getLong();
        int bitPos = 0;
        for (int i = 0; i < VoxelSection.VOLUME; i++) {
            long idx;
            if (bitPos + bitsPerEntry <= 64) {
                idx = (current >>> bitPos) & bitMask;
                bitPos += bitsPerEntry;
                if (bitPos == 64 && i + 1 < VoxelSection.VOLUME) {
                    current = raw.getLong();
                    bitPos = 0;
                }
            } else {
                int lowBits = 64 - bitPos;
                long lowPart = current >>> bitPos;
                current = raw.getLong();
                int highBits = bitsPerEntry - lowBits;
                long highPart = current & ((1L << highBits) - 1L);
                idx = lowPart | (highPart << lowBits);
                bitPos = highBits;
            }
            target.setRawByIndex(i, palette[(int) idx]);
        }
        target.recomputeNonEmptyCount();
    }

    public static final class EncodedSection {
        private final long sectionKey;
        private final CompressionCodec codec;
        private final int uncompressedLength;
        private final byte[] payload;
        private final int crc32c;

        public EncodedSection(
                long sectionKey,
                CompressionCodec codec,
                int uncompressedLength,
                byte[] payload,
                int crc32c) {
            this.sectionKey = sectionKey;
            this.codec = codec;
            this.uncompressedLength = uncompressedLength;
            this.payload = payload;
            this.crc32c = crc32c;
        }

        public long sectionKey() {
            return sectionKey;
        }

        public CompressionCodec codec() {
            return codec;
        }

        public int uncompressedLength() {
            return uncompressedLength;
        }

        public byte[] payload() {
            return payload;
        }

        public int crc32c() {
            return crc32c;
        }
    }
}
