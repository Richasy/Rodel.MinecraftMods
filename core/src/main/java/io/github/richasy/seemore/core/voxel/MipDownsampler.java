package io.github.richasy.seemore.core.voxel;

/**
 * Allocation-free 2x2x2 surface-priority MIP downsampler.
 *
 * <p>Downsamples one 32x32x32 child section into a 16x16x16 octant of its parent section while
 * preserving exposed top surfaces (grass, snow, canopy foliage) and water silhouettes instead of
 * washing out into grey averages.
 */
public final class MipDownsampler {
    private MipDownsampler() {
    }

    /**
     * Downsamples {@code child} into octant {@code (octX, octY, octZ)} (each {@code 0} or {@code 1})
     * of {@code parent}.
     *
     * @return {@code true} if at least one parent voxel changed (requiring upward propagation).
     */
    public static boolean downsampleOctant(
            VoxelSection child,
            VoxelSection parent,
            int octX,
            int octY,
            int octZ) {
        int baseX = (octX & 1) << 4;
        int baseY = (octY & 1) << 4;
        int baseZ = (octZ & 1) << 4;
        boolean anyChanged = false;

        long[] samples = new long[8];
        for (int py = 0; py < 16; py++) {
            int cy = py << 1;
            for (int pz = 0; pz < 16; pz++) {
                int cz = pz << 1;
                for (int px = 0; px < 16; px++) {
                    int cx = px << 1;
                    long aggregated = downsampleCell(child, cx, cy, cz, samples);
                    if (parent.set(baseX + px, baseY + py, baseZ + pz, aggregated)) {
                        anyChanged = true;
                    }
                }
            }
        }
        return anyChanged;
    }

    private static long downsampleCell(VoxelSection child, int cx, int cy, int cz, long[] samples) {
        int idx = 0;
        int nonAir = 0;
        int solidCount = 0;
        int fluidCount = 0;
        int maxSkyLight = 0;
        int maxBlockLight = 0;
        int occupancySum = 0;

        // Iterate dy = 1 (top) before dy = 0 (bottom) so surface caps win ties naturally.
        for (int dy = 1; dy >= 0; dy--) {
            for (int dz = 0; dz < 2; dz++) {
                for (int dx = 0; dx < 2; dx++) {
                    long v = child.get(cx + dx, cy + dy, cz + dz);
                    samples[idx++] = v;
                    if (!VoxelData.isAir(v)) {
                        nonAir++;
                        int sky = VoxelData.skyLight(v);
                        int blk = VoxelData.blockLight(v);
                        if (sky > maxSkyLight) {
                            maxSkyLight = sky;
                        }
                        if (blk > maxBlockLight) {
                            maxBlockLight = blk;
                        }
                        occupancySum += Math.max(1, VoxelData.occupancy(v));
                        if (VoxelData.isFluid(v) || VoxelData.isTranslucent(v)) {
                            fluidCount++;
                        } else {
                            solidCount++;
                        }
                    }
                }
            }
        }

        if (nonAir == 0) {
            return VoxelData.AIR;
        }

        boolean pickSolid = solidCount >= 2 || (solidCount > 0 && fluidCount == 0);
        long winner = 0L;
        int bestScore = -1;

        for (int i = 0; i < 8; i++) {
            long candidate = samples[i];
            if (VoxelData.isAir(candidate)) {
                continue;
            }
            boolean isFluidOrTrans = VoxelData.isFluid(candidate) || VoxelData.isTranslucent(candidate);
            if (pickSolid == isFluidOrTrans) {
                continue;
            }
            int candState = VoxelData.stateId(candidate);
            int candBiome = VoxelData.biomeId(candidate);
            int score = 0;
            for (int j = 0; j < 8; j++) {
                long other = samples[j];
                if (!VoxelData.isAir(other)
                        && VoxelData.stateId(other) == candState
                        && VoxelData.biomeId(other) == candBiome) {
                    // Top layer (j < 4) gets weight 2 to preserve grass/snow/canopy caps.
                    score += (j < 4) ? 2 : 1;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                winner = candidate;
            }
        }

        if (winner == 0L) {
            return VoxelData.AIR;
        }

        int newOccupancy = Math.max(1, Math.min(15, (occupancySum + 4) / 8));
        return VoxelData.pack(
                VoxelData.stateId(winner),
                VoxelData.biomeId(winner),
                maxSkyLight,
                maxBlockLight,
                VoxelData.flags(winner),
                newOccupancy,
                VoxelData.metadata(winner));
    }
}
