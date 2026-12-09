package io.github.richasy.seemore.core.storage;

/**
 * Supported payload compression codecs for SeeMore {@code .smr} region files.
 */
public enum CompressionCodec {
    NONE((byte) 0),
    LZ4((byte) 1),
    ZSTD((byte) 2);

    private final byte id;

    CompressionCodec(byte id) {
        this.id = id;
    }

    public byte id() {
        return id;
    }

    public static CompressionCodec fromId(byte id) {
        return switch (id) {
            case 0 -> NONE;
            case 1 -> LZ4;
            case 2 -> ZSTD;
            default -> throw new IllegalArgumentException("Unknown compression codec id: " + id);
        };
    }
}
