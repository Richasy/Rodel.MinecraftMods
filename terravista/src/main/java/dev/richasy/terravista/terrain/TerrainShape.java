package dev.richasy.terravista.terrain;

import java.util.ArrayList;
import java.util.List;

import static dev.richasy.terravista.terrain.TerrainNoise.*;

final class TerrainShape {
    private final long seed;
    private final TerrainProfile profile;
    private final BoundedCache<RiverNetwork> rivers;

    TerrainShape(long seed, TerrainProfile profile) {
        this.seed = seed;
        this.profile = profile;
        this.rivers = new BoundedCache<>(32, this::createRivers);
    }

    Sampler sampler() {
        return new Sampler();
    }

    final class Sampler {
        private final Site continent = new Site();
        private final Site mountain = new Site();
        private long riverKey = Long.MIN_VALUE;
        private RiverNetwork riverNetwork;
        final float[] values = new float[TerrainKernel.Channel.values().length];

        void sample(double x, double z) {
            double scale = profile.continentScale;
            double wx = x + fractal(seed + 11, x, z, scale * 0.225, 3) * scale * 0.13;
            double wz = z + fractal(seed + 19, x, z, scale * 0.225, 3) * scale * 0.13;
            cellular(seed, wx, wz, scale, continent);
            long continentHash = hash(seed, continent.x, continent.z);
            double gradient = unit(mix(continentHash + 23)) < 0.10 ? 0 : continent.gradient;
            double landAlpha = smooth(0.15, 0.26, gradient);
            double oceanHeight = lerp(22 + fractal(seed + 31, x, z, 180, 2) * 5,
                    63, smooth(0.02, 0.15, gradient));

            double mountainX = x + fractal(seed + 43, x, z, 420, 2) * 170;
            double mountainZ = z + fractal(seed + 47, x, z, 420, 2) * 170;
            cellular(seed + 53, mountainX, mountainZ, 1800 * profile.horizontalScale, mountain);
            double chain = 1 - smooth(0.025, 0.16, mountain.edge);
            double ridged = ridge(seed + 61, mountainX, mountainZ, 610 * profile.horizontalScale, 4);
            double region = fractal(seed + 73, x, z, 1200 * profile.horizontalScale, 2) * 0.5 + 0.5;
            double hills = smooth(0.40, 0.72, region) * ridge(seed + 79, x, z, 340, 3) * 38;
            double plains = 66 + fractal(seed + 83, x, z, 270, 3) * 7;
            double upliftInput = smooth(0.24, 0.9, gradient) * profile.uplift;
            double uplift = lerp(upliftInput, terrace(upliftInput, 6, 0.65), 0.5);
            double peaks = 19 + Math.pow(ridged, 2.4) * profile.mountainHeight;
            double height = plains + uplift + lerp(hills, peaks, chain);

            double wonder = smooth(0.60, 0.77, region) * smooth(0.25, 0.5, gradient);
            if (profile == TerrainProfile.GRAND) {
                double mesa = 30 + ridge(seed + 89, x, z, 850, 3) * 75;
                double pillars = Math.pow(ridge(seed + 97, x, z, 95, 3), 5) * 32;
                height = lerp(height, plains + uplift + terrace(mesa, 18, 0.28) + pillars, wonder * (1 - chain));
            } else {
                height = lerp(height, terrace(height, 10, 0.75), wonder * 0.3);
            }
            height = lerp(oceanHeight, height, landAlpha);

            double riverMask = 0;
            double valleyMask = 0;
            if (landAlpha > 0) {
                long key = TerrainKernel.pack(continent.x, continent.z);
                if (key != riverKey || riverNetwork == null) {
                    riverNetwork = rivers.get(key);
                    riverKey = key;
                }
                double rx = wx + fractal(seed + 101, x, z, 400, 2) * 42;
                double rz = wz + fractal(seed + 107, x, z, 400, 2) * 42;
                for (RiverSegment river : riverNetwork.segments) {
                    double t = ((rx - river.x1) * river.dx + (rz - river.z1) * river.dz) / river.lengthSquared;
                    double clamped = clamp(t, 0, 1);
                    double distance = Math.hypot(rx - river.x1 - river.dx * clamped,
                            rz - river.z1 - river.dz * clamped);
                    double fade = smooth(0, 0.17, clamped) * landAlpha;
                    double bed = river.width * lerp(0.65, 1, clamped);
                    double bank = bed + 12;
                    double floodplain = bank + 24 * profile.valleyScale;
                    double outer = floodplain + 112 * profile.valleyScale;
                    if (distance >= outer || fade == 0) {
                        continue;
                    }
                    double target;
                    if (distance < bed) {
                        target = 57 - 2 * clamped;
                    } else if (distance < bank) {
                        target = lerp(57 - 2 * clamped, 65, smooth(bed, bank, distance));
                    } else if (distance < floodplain) {
                        target = lerp(65, 67, smooth(bank, floodplain, distance));
                    } else {
                        target = lerp(67, height, smooth(floodplain, outer, distance));
                    }
                    height = lerp(height, Math.min(height, target), fade);
                    riverMask = Math.max(riverMask, (1 - smooth(bed, bank, distance)) * fade);
                    valleyMask = Math.max(valleyMask, (1 - smooth(bank, outer, distance)) * fade);
                }
            }

            double continents = clamp((gradient - 0.15) * 2.4 - 0.19, -1.1, 1);
            if (landAlpha < 0.5) {
                continents = lerp(-0.9, -0.11, smooth(25, 66, height));
            }
            double erosion = lerp(0.55 + fractal(seed + 113, x, z, 700, 2) * 0.25,
                    -0.78 + (1 - ridged) * 0.35, chain * landAlpha);
            erosion = lerp(erosion, -0.05, valleyMask);
            double weirdness = fractal(seed + 127, x, z, 550, 3);
            double peakRidges = weirdness < 0 ? -0.67 : 0.67;
            weirdness = lerp(weirdness, peakRidges, chain * landAlpha * 0.8);
            weirdness = lerp(weirdness, -0.03, riverMask);

            values[TerrainKernel.Channel.HEIGHT.ordinal()] = (float) clamp(height, 8, 304);
            values[TerrainKernel.Channel.CONTINENT.ordinal()] = (float) continents;
            values[TerrainKernel.Channel.EROSION.ordinal()] = (float) clamp(erosion, -1, 1);
            values[TerrainKernel.Channel.RIDGES.ordinal()] = (float) clamp(weirdness, -1, 1);
            values[TerrainKernel.Channel.RIVER.ordinal()] = (float) riverMask;
            values[TerrainKernel.Channel.LANDFORM.ordinal()] = (float) (wonder * (1 - chain));
        }
    }

    private RiverNetwork createRivers(long key) {
        int cx = (int) (key >> 32);
        int cz = (int) key;
        long siteHash = hash(seed, cx, cz);
        double scale = profile.continentScale;
        double centerX = cx + 0.15 + unit(siteHash) * 0.7;
        double centerZ = cz + 0.15 + unit(mix(siteHash)) * 0.7;
        int count = 6 + (int) (unit(mix(siteHash + 1)) * 3);
        double rotation = unit(mix(siteHash + 2)) * Math.TAU;
        List<RiverSegment> segments = new ArrayList<>(count * 2);
        for (int i = 0; i < count; i++) {
            long branchSeed = mix(siteHash + i * 31L + 3);
            double angle = rotation + Math.TAU * (i + unit(branchSeed) * 0.25) / count;
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            double boundary = Double.POSITIVE_INFINITY;
            for (int nz = -1; nz <= 1; nz++) {
                for (int nx = -1; nx <= 1; nx++) {
                    if (nx == 0 && nz == 0) {
                        continue;
                    }
                    long neighbor = hash(seed, cx + nx, cz + nz);
                    double vx = cx + nx + 0.15 + unit(neighbor) * 0.7 - centerX;
                    double vz = cz + nz + 0.15 + unit(mix(neighbor)) * 0.7 - centerZ;
                    double along = vx * dx + vz * dz;
                    if (along > 0) {
                        boundary = Math.min(boundary, (vx * vx + vz * vz) / (2 * along));
                    }
                }
            }
            double radius = boundary * scale;
            double originX = centerX * scale;
            double originZ = centerZ * scale;
            double start = 0.14 + unit(mix(branchSeed)) * 0.12;
            double width = 10 + unit(mix(branchSeed + 1)) * 7;
            segments.add(new RiverSegment(originX + dx * radius * start, originZ + dz * radius * start,
                    originX + dx * radius * 1.04, originZ + dz * radius * 1.04, width));
            double side = (i & 1) == 0 ? 1 : -1;
            double sourceAngle = angle + side * 0.4;
            segments.add(new RiverSegment(
                    originX + Math.cos(sourceAngle) * radius * 0.46,
                    originZ + Math.sin(sourceAngle) * radius * 0.46,
                    originX + dx * radius * 0.67, originZ + dz * radius * 0.67, width * 0.7));
        }
        return new RiverNetwork(segments.toArray(RiverSegment[]::new));
    }

    private record RiverNetwork(RiverSegment[] segments) {
    }

    private static final class RiverSegment {
        final double x1;
        final double z1;
        final double dx;
        final double dz;
        final double lengthSquared;
        final double width;

        RiverSegment(double x1, double z1, double x2, double z2, double width) {
            this.x1 = x1;
            this.z1 = z1;
            this.dx = x2 - x1;
            this.dz = z2 - z1;
            this.lengthSquared = dx * dx + dz * dz;
            this.width = width;
        }
    }
}
