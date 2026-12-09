package dev.richasy.terravista.terrain;

import java.util.SplittableRandom;

// Sediment transport adapted from FreeTerraForged's tile Erosion (MIT).
final class HydraulicErosion {
    private static final int LIFETIME = 18;
    private static final int[] DX = {-1, 0, 1, -1, 0, 1, -1, 0, 1};
    private static final int[] DZ = {-1, -1, -1, 0, 0, 0, 1, 1, 1};
    private static final float[] WEIGHTS = {1, 2, 1, 2, 4, 2, 1, 2, 1};

    private HydraulicErosion() {
    }

    static void apply(float[] heights, int size, long seed, int droplets) {
        SplittableRandom random = new SplittableRandom(seed);
        Gradient current = new Gradient();
        Gradient next = new Gradient();
        for (int i = 0; i < droplets; i++) {
            double x = random.nextDouble(2, size - 3);
            double z = random.nextDouble(2, size - 3);
            double dx = 0;
            double dz = 0;
            double sediment = 0;
            double speed = 1;
            double water = 1;
            for (int age = 0; age < LIFETIME; age++) {
                current.sample(heights, size, x, z);
                if (current.height <= 65) {
                    break;
                }
                dx = dx * 0.15 - current.dx * 0.85;
                dz = dz * 0.15 - current.dz * 0.85;
                double length = Math.hypot(dx, dz);
                if (length < 1.0e-9) {
                    break;
                }
                dx /= length;
                dz /= length;
                double nx = x + dx;
                double nz = z + dz;
                if (nx < 2 || nz < 2 || nx >= size - 3 || nz >= size - 3) {
                    break;
                }
                next.sample(heights, size, nx, nz);
                double delta = next.height - current.height;
                double capacity = Math.max(-delta * speed * water * 1.5, 0.01);
                if (delta > 0 || sediment > capacity) {
                    double amount = delta > 0
                            ? Math.min(delta, sediment)
                            : (sediment - capacity) * 0.3;
                    deposit(heights, size, x, z, amount);
                    sediment -= amount;
                } else {
                    double amount = Math.min(1.25, Math.min(-delta, (capacity - sediment) * 0.22));
                    sediment += erode(heights, size, (int) x, (int) z, amount);
                }
                speed = Math.sqrt(Math.max(0, speed * speed - delta * 0.15));
                water *= 0.97;
                x = nx;
                z = nz;
            }
            if (sediment > 0) {
                deposit(heights, size, x, z, sediment);
            }
        }
    }

    private static double erode(float[] heights, int size, int x, int z, double amount) {
        double removed = 0;
        for (int i = 0; i < DX.length; i++) {
            int index = (z + DZ[i]) * size + x + DX[i];
            double change = Math.min(Math.max(0, heights[index] - 64), amount * WEIGHTS[i] / 16);
            heights[index] -= (float) change;
            removed += change;
        }
        return removed;
    }

    private static void deposit(float[] heights, int size, double x, double z, double amount) {
        int ix = (int) x;
        int iz = (int) z;
        double fx = x - ix;
        double fz = z - iz;
        int index = iz * size + ix;
        heights[index] += (float) (amount * (1 - fx) * (1 - fz));
        heights[index + 1] += (float) (amount * fx * (1 - fz));
        heights[index + size] += (float) (amount * (1 - fx) * fz);
        heights[index + size + 1] += (float) (amount * fx * fz);
    }

    private static final class Gradient {
        double height;
        double dx;
        double dz;

        void sample(float[] values, int size, double x, double z) {
            int ix = (int) x;
            int iz = (int) z;
            double fx = x - ix;
            double fz = z - iz;
            int index = iz * size + ix;
            double nw = values[index];
            double ne = values[index + 1];
            double sw = values[index + size];
            double se = values[index + size + 1];
            dx = TerrainNoise.lerp(ne - nw, se - sw, fz);
            dz = TerrainNoise.lerp(sw - nw, se - ne, fx);
            height = TerrainNoise.lerp(TerrainNoise.lerp(nw, ne, fx), TerrainNoise.lerp(sw, se, fx), fz);
        }
    }
}
