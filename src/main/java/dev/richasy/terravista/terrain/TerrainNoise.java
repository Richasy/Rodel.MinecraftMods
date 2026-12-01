package dev.richasy.terravista.terrain;

// Perlin, ridge feedback and cellular planes adapted from FreeTerraForged (MIT).
final class TerrainNoise {
    private TerrainNoise() {
    }

    static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }

    static long hash(long seed, int x, int z) {
        return mix(seed ^ (x * 0x9e3779b97f4a7c15L) ^ (z * 0xc2b2ae3d27d4eb4fL));
    }

    static double unit(long bits) {
        return (bits >>> 11) * 0x1.0p-53;
    }

    static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    static double lerp(double a, double b, double alpha) {
        return a + (b - a) * alpha;
    }

    static double smooth(double low, double high, double value) {
        double t = clamp((value - low) / (high - low), 0, 1);
        return t * t * (3 - 2 * t);
    }

    static double terrace(double value, double step, double ramp) {
        double floor = Math.floor(value / step);
        return (floor + smooth(1 - ramp, 1, value / step - floor)) * step;
    }

    static double perlin(long seed, double x, double z) {
        int ix = (int) Math.floor(x);
        int iz = (int) Math.floor(z);
        double fx = x - ix;
        double fz = z - iz;
        double sx = quintic(fx);
        double sz = quintic(fz);
        double north = lerp(gradient(hash(seed, ix, iz), fx, fz),
                gradient(hash(seed, ix + 1, iz), fx - 1, fz), sx);
        double south = lerp(gradient(hash(seed, ix, iz + 1), fx, fz - 1),
                gradient(hash(seed, ix + 1, iz + 1), fx - 1, fz - 1), sx);
        return lerp(north, south, sz);
    }

    static double fractal(long seed, double x, double z, double scale, int octaves) {
        x /= scale;
        z /= scale;
        double amplitude = 1;
        double sum = 0;
        double bound = 0;
        for (int i = 0; i < octaves; i++) {
            sum += perlin(seed + i, x, z) * amplitude;
            bound += amplitude;
            amplitude *= 0.5;
            x *= 2.15;
            z *= 2.15;
        }
        return clamp(sum * 1.55 / bound, -1, 1);
    }

    static double ridge(long seed, double x, double z, double scale, int octaves) {
        x /= scale;
        z /= scale;
        double weight = 1;
        double feedback = 2;
        double spectralWeight = 1;
        double sum = 0;
        double bound = 0;
        for (int i = 0; i < octaves; i++) {
            double signal = 1 - Math.abs(perlin(seed + i, x, z));
            signal = signal * signal * weight;
            weight = clamp(signal * feedback, 0, 1);
            sum += signal * spectralWeight;
            bound += spectralWeight;
            spectralWeight /= 2.35;
            feedback *= 1.15;
            x *= 2.35;
            z *= 2.35;
        }
        return sum / bound;
    }

    static void cellular(long seed, double blockX, double blockZ, double scale, Site result) {
        double x = blockX / scale;
        double z = blockZ / scale;
        int ix = (int) Math.floor(x);
        int iz = (int) Math.floor(z);
        double nearest = Double.POSITIVE_INFINITY;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int cx = ix + dx;
                int cz = iz + dz;
                long hash = hash(seed, cx, cz);
                double px = cx + 0.15 + unit(hash) * 0.7;
                double pz = cz + 0.15 + unit(mix(hash)) * 0.7;
                double distance = square(x - px) + square(z - pz);
                if (distance < nearest) {
                    nearest = distance;
                    result.x = cx;
                    result.z = cz;
                    result.centerX = px;
                    result.centerZ = pz;
                }
            }
        }
        double gradient = 1;
        double edge = Double.POSITIVE_INFINITY;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                long hash = hash(seed, result.x + dx, result.z + dz);
                double vx = result.x + dx + 0.15 + unit(hash) * 0.7 - result.centerX;
                double vz = result.z + dz + 0.15 + unit(mix(hash)) * 0.7 - result.centerZ;
                double lengthSquared = vx * vx + vz * vz;
                // Relative coordinates avoid cancellation near the world border.
                double plane = lengthSquared * 0.5
                        - ((x - result.centerX) * vx + (z - result.centerZ) * vz);
                gradient = Math.min(gradient, 2 * plane / lengthSquared);
                edge = Math.min(edge, plane / Math.sqrt(lengthSquared));
            }
        }
        result.gradient = clamp(gradient, 0, 1);
        result.edge = Math.max(0, edge);
        result.centerX *= scale;
        result.centerZ *= scale;
    }

    private static double gradient(long hash, double x, double z) {
        return switch ((int) hash & 7) {
            case 0 -> x + z;
            case 1 -> -x + z;
            case 2 -> x - z;
            case 3 -> -x - z;
            case 4 -> x;
            case 5 -> -x;
            case 6 -> z;
            default -> -z;
        };
    }

    private static double quintic(double t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    private static double square(double value) {
        return value * value;
    }

    static final class Site {
        int x;
        int z;
        double centerX;
        double centerZ;
        double gradient;
        double edge;
    }
}
