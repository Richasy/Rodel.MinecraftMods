package io.github.richasy.rodel.buildsim.core.model;

import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Inclusive axis-aligned modeling workspace bounding box in world block coordinates.
 */
public record SiteBox(BlockPos3i min, BlockPos3i max) {
    public static final int DEFAULT_WIDTH_X = 32;
    public static final int DEFAULT_HEIGHT_Y = 32;
    public static final int DEFAULT_DEPTH_Z = 32;
    public static final int MIN_WORKSPACE_SPAN = 8;
    public static final int MAX_WORKSPACE_SPAN = 128;
    public static final long MAX_WORKSPACE_VOLUME = 524_288L;
    public static final int GROUND_SNAP_MAX_DROP = 64;
    private static final int INITIAL_FLY_HEIGHT_CAP = 64;

    public SiteBox {
        Objects.requireNonNull(min, "min");
        Objects.requireNonNull(max, "max");
        int minX = Math.min(min.x(), max.x());
        int minY = Math.min(min.y(), max.y());
        int minZ = Math.min(min.z(), max.z());
        int maxX = Math.max(min.x(), max.x());
        int maxY = Math.max(min.y(), max.y());
        int maxZ = Math.max(min.z(), max.z());
        min = new BlockPos3i(minX, minY, minZ);
        max = new BlockPos3i(maxX, maxY, maxZ);
    }

    public static SiteBox centeredAt(BlockPos3i baseCenter, int widthX, int heightY, int depthZ) {
        int wx = Math.max(1, widthX);
        int hy = Math.max(1, heightY);
        int dz = Math.max(1, depthZ);
        int minX = baseCenter.x() - (wx / 2);
        int minZ = baseCenter.z() - (dz / 2);
        int minY = baseCenter.y();
        return new SiteBox(
            new BlockPos3i(minX, minY, minZ),
            new BlockPos3i(minX + wx - 1, minY + hy - 1, minZ + dz - 1)
        );
    }

    /**
     * Resolves an initial modeling workspace around a player, snapping down to solid ground when
     * hovering over nearby terrain, expanding initial height to cover hovering altitude, and
     * preserving full box height against world build-height limits.
     */
    public static SiteBox resolveInitialWorkspace(
        int playerX,
        int playerY,
        int playerZ,
        @Nullable Integer groundSolidY,
        int worldMinY,
        int worldMaxY
    ) {
        int minY;
        int heightY = DEFAULT_HEIGHT_Y;
        if (groundSolidY != null) {
            minY = groundSolidY;
            int needed = Math.max(0, playerY - groundSolidY) + 8;
            int rounded = ((needed + 7) / 8) * 8;
            heightY = Math.max(DEFAULT_HEIGHT_Y, Math.min(INITIAL_FLY_HEIGHT_CAP, rounded));
        } else {
            minY = playerY - 1;
        }
        SiteBox raw = centeredAt(new BlockPos3i(playerX, minY, playerZ), DEFAULT_WIDTH_X, heightY, DEFAULT_DEPTH_Z);
        return raw.clampToWorldHeight(worldMinY, worldMaxY);
    }

    public int sizeX() {
        return (int) Math.min(Integer.MAX_VALUE, (long) max.x() - (long) min.x() + 1L);
    }

    public int sizeY() {
        return (int) Math.min(Integer.MAX_VALUE, (long) max.y() - (long) min.y() + 1L);
    }

    public int sizeZ() {
        return (int) Math.min(Integer.MAX_VALUE, (long) max.z() - (long) min.z() + 1L);
    }

    public long volume() {
        long sx = (long) max.x() - (long) min.x() + 1L;
        long sy = (long) max.y() - (long) min.y() + 1L;
        long sz = (long) max.z() - (long) min.z() + 1L;
        if (sx > Long.MAX_VALUE / Math.max(1L, sy)) {
            return Long.MAX_VALUE;
        }
        long xy = sx * sy;
        if (xy > Long.MAX_VALUE / Math.max(1L, sz)) {
            return Long.MAX_VALUE;
        }
        return xy * sz;
    }

    public boolean contains(BlockPos3i pos) {
        return pos.x() >= min.x() && pos.x() <= max.x()
            && pos.y() >= min.y() && pos.y() <= max.y()
            && pos.z() >= min.z() && pos.z() <= max.z();
    }

    public boolean contains(SiteBox other) {
        return contains(other.min) && contains(other.max);
    }

    public double centerX() {
        return (min.x() + max.x() + 1.0) * 0.5;
    }

    public double centerY() {
        return (min.y() + max.y() + 1.0) * 0.5;
    }

    public double centerZ() {
        return (min.z() + max.z() + 1.0) * 0.5;
    }

    public int chunkSpanX() {
        return max.chunkX() - min.chunkX() + 1;
    }

    public int chunkSpanZ() {
        return max.chunkZ() - min.chunkZ() + 1;
    }

    public boolean isCrossChunk() {
        return chunkSpanX() > 1 || chunkSpanZ() > 1;
    }

    /**
     * Clamps vertical bounds to {@code [worldMinY, worldMaxY]} while preserving the box's full
     * height whenever the world height span allows it.
     */
    public SiteBox clampToWorldHeight(int worldMinY, int worldMaxY) {
        int lo = Math.min(worldMinY, worldMaxY);
        int hi = Math.max(worldMinY, worldMaxY);
        int worldSpan = (int) Math.min(Integer.MAX_VALUE, (long) hi - (long) lo + 1L);
        int targetHeight = Math.max(1, Math.min(sizeY(), worldSpan));
        int clampedMinY = Math.max(lo, Math.min(hi - targetHeight + 1, min.y()));
        int clampedMaxY = clampedMinY + targetHeight - 1;
        if (clampedMinY == min.y() && clampedMaxY == max.y()) {
            return this;
        }
        return new SiteBox(
            new BlockPos3i(min.x(), clampedMinY, min.z()),
            new BlockPos3i(max.x(), clampedMaxY, max.z())
        );
    }

    /**
     * Resizes X and Z around the current horizontal center while keeping {@code min.y()} anchored,
     * clamped to workspace span and volume budgets.
     */
    public SiteBox resized(int targetX, int targetY, int targetZ) {
        int wx = clampSpan(targetX);
        int hy = clampSpan(targetY);
        int dz = clampSpan(targetZ);
        if ((long) wx * (long) hy * (long) dz > MAX_WORKSPACE_VOLUME) {
            if (targetX != sizeX() && targetY == sizeY() && targetZ == sizeZ()) {
                wx = clampSpan((int) (MAX_WORKSPACE_VOLUME / Math.max(1L, (long) hy * (long) dz)));
            } else if (targetY != sizeY() && targetX == sizeX() && targetZ == sizeZ()) {
                hy = clampSpan((int) (MAX_WORKSPACE_VOLUME / Math.max(1L, (long) wx * (long) dz)));
            } else if (targetZ != sizeZ() && targetX == sizeX() && targetY == sizeY()) {
                dz = clampSpan((int) (MAX_WORKSPACE_VOLUME / Math.max(1L, (long) wx * (long) hy)));
            } else {
                while ((long) wx * (long) hy * (long) dz > MAX_WORKSPACE_VOLUME && (wx > MIN_WORKSPACE_SPAN || hy > MIN_WORKSPACE_SPAN || dz > MIN_WORKSPACE_SPAN)) {
                    if (wx >= hy && wx >= dz && wx > MIN_WORKSPACE_SPAN) {
                        wx--;
                    } else if (dz >= hy && dz > MIN_WORKSPACE_SPAN) {
                        dz--;
                    } else if (hy > MIN_WORKSPACE_SPAN) {
                        hy--;
                    } else {
                        break;
                    }
                }
            }
        }
        int centerX = (int) Math.floor((min.x() + max.x() + 1.0) * 0.5);
        int centerZ = (int) Math.floor((min.z() + max.z() + 1.0) * 0.5);
        int newMinX = centerX - (wx / 2);
        int newMinZ = centerZ - (dz / 2);
        return new SiteBox(
            new BlockPos3i(newMinX, min.y(), newMinZ),
            new BlockPos3i(newMinX + wx - 1, min.y() + hy - 1, newMinZ + dz - 1)
        );
    }

    /**
     * Expands each face outward by the specified non-negative block amounts, clamped to workspace
     * span and volume limits.
     */
    public SiteBox expanded(int negX, int posX, int negY, int posY, int negZ, int posZ) {
        int nx = Math.max(0, negX);
        int px = Math.max(0, posX);
        int ny = Math.max(0, negY);
        int py = Math.max(0, posY);
        int nz = Math.max(0, negZ);
        int pz = Math.max(0, posZ);

        int addX = Math.min(nx + px, Math.max(0, MAX_WORKSPACE_SPAN - sizeX()));
        int addY = Math.min(ny + py, Math.max(0, MAX_WORKSPACE_SPAN - sizeY()));
        int addZ = Math.min(nz + pz, Math.max(0, MAX_WORKSPACE_SPAN - sizeZ()));

        int actualNegX = nx + px == 0 ? 0 : (int) Math.round(addX * ((double) nx / (nx + px)));
        int actualPosX = addX - actualNegX;
        int actualNegY = ny + py == 0 ? 0 : (int) Math.round(addY * ((double) ny / (ny + py)));
        int actualPosY = addY - actualNegY;
        int actualNegZ = nz + pz == 0 ? 0 : (int) Math.round(addZ * ((double) nz / (nz + pz)));
        int actualPosZ = addZ - actualNegZ;

        SiteBox candidate = new SiteBox(
            new BlockPos3i(min.x() - actualNegX, min.y() - actualNegY, min.z() - actualNegZ),
            new BlockPos3i(max.x() + actualPosX, max.y() + actualPosY, max.z() + actualPosZ)
        );
        if (candidate.volume() <= MAX_WORKSPACE_VOLUME) {
            return candidate;
        }
        // Respect max volume budget while keeping directional anchoring intact.
        while ((actualNegX > 0 || actualPosX > 0 || actualNegY > 0 || actualPosY > 0 || actualNegZ > 0 || actualPosZ > 0)
            && candidate.volume() > MAX_WORKSPACE_VOLUME) {
            if (actualPosY > 0) {
                actualPosY--;
            } else if (actualNegY > 0) {
                actualNegY--;
            } else if (actualPosX > 0 || actualNegX > 0) {
                if (actualPosX >= actualNegX && actualPosX > 0) {
                    actualPosX--;
                } else if (actualNegX > 0) {
                    actualNegX--;
                }
            } else if (actualPosZ > 0 || actualNegZ > 0) {
                if (actualPosZ >= actualNegZ && actualPosZ > 0) {
                    actualPosZ--;
                } else if (actualNegZ > 0) {
                    actualNegZ--;
                }
            }
            candidate = new SiteBox(
                new BlockPos3i(min.x() - actualNegX, min.y() - actualNegY, min.z() - actualNegZ),
                new BlockPos3i(max.x() + actualPosX, max.y() + actualPosY, max.z() + actualPosZ)
            );
        }
        return candidate;
    }

    /**
     * Shifts the workspace vertically to {@code targetMinY} while keeping all dimensions unchanged.
     */
    public SiteBox translatedY(int targetMinY) {
        int dy = targetMinY - min.y();
        if (dy == 0) {
            return this;
        }
        return new SiteBox(
            new BlockPos3i(min.x(), min.y() + dy, min.z()),
            new BlockPos3i(max.x(), max.y() + dy, max.z())
        );
    }

    private static int clampSpan(int value) {
        return Math.max(MIN_WORKSPACE_SPAN, Math.min(MAX_WORKSPACE_SPAN, value));
    }
}
