package io.github.richasy.seemore.core.mesh;

import io.github.richasy.seemore.core.coord.LodSectionKey;

/**
 * Compact greedy-meshed geometry payload for one 32x32x32 LOD section ready for GPU Arena upload.
 *
 * <p>Quads are ordered strictly into 7 contiguous buckets:
 * {@code [0:+Y, 1:-Y, 2:+Z, 3:-Z, 4:+X, 5:-X, 6:translucent]}.
 */
public final class SectionMeshData {
    public static final int BUCKET_TRANSLUCENT = PackedQuad.FACE_COUNT;
    public static final int BUCKET_COUNT = PackedQuad.FACE_COUNT + 1;

    private final long sectionKey;
    private final int sectionRevision;
    private final int minX;
    private final int minY;
    private final int minZ;
    private final int maxX;
    private final int maxY;
    private final int maxZ;
    private final int[] bucketCounts;
    private final long[] quads;

    public SectionMeshData(
            long sectionKey,
            int sectionRevision,
            int minX,
            int minY,
            int minZ,
            int maxX,
            int maxY,
            int maxZ,
            int[] bucketCounts,
            long[] quads) {
        if (bucketCounts.length != BUCKET_COUNT) {
            throw new IllegalArgumentException("Expected " + BUCKET_COUNT + " bucket counts");
        }
        this.sectionKey = sectionKey;
        this.sectionRevision = sectionRevision;
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
        this.bucketCounts = bucketCounts;
        this.quads = quads;
    }

    public static SectionMeshData empty(long sectionKey, int sectionRevision) {
        return new SectionMeshData(sectionKey, sectionRevision, 0, 0, 0, 0, 0, 0, new int[BUCKET_COUNT], new long[0]);
    }

    public long sectionKey() {
        return sectionKey;
    }

    public int lodLevel() {
        return LodSectionKey.lodLevel(sectionKey);
    }

    public int sectionRevision() {
        return sectionRevision;
    }

    public int minX() {
        return minX;
    }

    public int minY() {
        return minY;
    }

    public int minZ() {
        return minZ;
    }

    public int maxX() {
        return maxX;
    }

    public int maxY() {
        return maxY;
    }

    public int maxZ() {
        return maxZ;
    }

    public int bucketCount(int bucket) {
        return bucketCounts[bucket];
    }

    public int opaqueQuadCount() {
        return bucketCounts[0]
                + bucketCounts[1]
                + bucketCounts[2]
                + bucketCounts[3]
                + bucketCounts[4]
                + bucketCounts[5];
    }

    public int translucentQuadCount() {
        return bucketCounts[BUCKET_TRANSLUCENT];
    }

    public int totalQuadCount() {
        return quads.length;
    }

    public boolean isEmpty() {
        return quads.length == 0;
    }

    public long[] quads() {
        return quads;
    }
}
