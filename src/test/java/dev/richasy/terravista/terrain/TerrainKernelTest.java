package dev.richasy.terravista.terrain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

import static dev.richasy.terravista.terrain.TerrainKernel.Channel.*;
import static org.junit.jupiter.api.Assertions.*;

class TerrainKernelTest {
    @Test
    void distantClimateQueriesDoNotPopulateErosionTiles() {
        TerrainKernel kernel = new TerrainKernel(81973, TerrainProfile.STANDARD);
        TerrainKernel.Cursor cursor = kernel.cursor();
        for (int i = -10; i <= 10; i++) {
            float surface = cursor.estimate(HEIGHT, i * 1337, i * -1927);
            assertTrue(Float.isFinite(surface) && surface >= 8 && surface <= 304);
            assertTrue(Float.isFinite(cursor.estimate(CONTINENT, i * 1337, i * -1927)));
        }
        assertEquals(0, kernel.generatedTiles(), "Spawn/biome searches must not allocate distant erosion tiles");
    }

    @Test
    void generationIsIndependentOfOrderEvictionAndReload() {
        int[][] points = {{-129, -128}, {-1, 0}, {0, 0}, {127, 128}, {384, -257}};
        TerrainKernel original = new TerrainKernel(0x123456789abcdefL, TerrainProfile.GRAND, 4);
        float[][] expected = new float[points.length][TerrainKernel.Channel.values().length];
        for (int i = 0; i < points.length; i++) {
            TerrainKernel.Cursor cursor = original.cursor();
            for (TerrainKernel.Channel channel : TerrainKernel.Channel.values()) {
                expected[i][channel.ordinal()] = cursor.sample(channel, points[i][0], points[i][1]);
            }
            assertTrue(original.cachedTiles() <= 4);
        }
        TerrainKernel reopened = new TerrainKernel(0x123456789abcdefL, TerrainProfile.GRAND, 4);
        for (int i = points.length - 1; i >= 0; i--) {
            for (TerrainKernel.Channel channel : TerrainKernel.Channel.values()) {
                assertEquals(expected[i][channel.ordinal()],
                        reopened.sample(channel, points[i][0], points[i][1]), 0,
                        "A saved seed/profile must reproduce every field");
                assertEquals(expected[i][channel.ordinal()],
                        original.sample(channel, points[i][0], points[i][1]), 0,
                        "Eviction must not change terrain");
            }
        }
    }

    @Test
    void parallelColdRequestsShareWorkAndProduceIdenticalColumns() throws Exception {
        TerrainKernel kernel = new TerrainKernel(381267, TerrainProfile.STANDARD);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(8)) {
            List<Callable<Float>> work = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                work.add(() -> {
                    start.await();
                    return kernel.sample(HEIGHT, -41, 79);
                });
            }
            var results = work.stream().map(executor::submit).toList();
            start.countDown();
            float expected = results.getFirst().get();
            for (var result : results) {
                assertEquals(expected, result.get(), 0);
            }
            assertEquals(4, kernel.generatedTiles(), "Concurrent requests should not duplicate tile erosion");
        }
    }

    @Test
    void chunkAndTileBoundariesRemainContinuousAtNegativeAndFarCoordinates() {
        TerrainKernel kernel = new TerrainKernel(9845721, TerrainProfile.GRAND, 12);
        int[][] centers = {{-128, -128}, {0, 0}, {128, 128}, {29999872, -29999872}};
        for (int[] center : centers) {
            TerrainKernel.Cursor cursor = kernel.cursor();
            for (int offset = -8; offset <= 8; offset++) {
                int x = center[0] + offset;
                int z = center[1] + offset;
                float height = cursor.sample(HEIGHT, x, z);
                assertTrue(Float.isFinite(height) && height >= 8 && height <= 304);
                assertTrue(Math.abs(height - cursor.sample(HEIGHT, x + 1, z)) < 16,
                        "A tile/chunk boundary must not introduce a vertical wall");
                assertTrue(Math.abs(height - cursor.sample(HEIGHT, x, z + 1)) < 16);
            }
        }
    }

    @Test
    void highSeedBitsAndProfilesAffectTerrain() {
        TerrainKernel first = new TerrainKernel(42, TerrainProfile.STANDARD);
        TerrainKernel highBits = new TerrainKernel(42L | (1L << 48), TerrainProfile.STANDARD);
        TerrainKernel grand = new TerrainKernel(42, TerrainProfile.GRAND);
        assertNotEquals(first.sample(HEIGHT, 2085, 1941), highBits.sample(HEIGHT, 2085, 1941));
        assertNotEquals(first.sample(HEIGHT, 2085, 1941), grand.sample(HEIGHT, 2085, 1941));
    }

    @Test
    void reorderedConcurrentColumnsMatchSequentialSampling() throws Exception {
        TerrainKernel sequential = new TerrainKernel(123987, TerrainProfile.STANDARD);
        TerrainKernel parallel = new TerrainKernel(123987, TerrainProfile.STANDARD, 8);
        List<Integer> positions = new ArrayList<>();
        float[] expected = new float[64];
        for (int i = 0; i < expected.length; i++) {
            positions.add(i);
            expected[i] = sequential.sample(HEIGHT, i * 7 - 160, 122 - i * 3);
        }
        Collections.shuffle(positions, new Random(7));
        try (var executor = Executors.newFixedThreadPool(4)) {
            var jobs = positions.stream().<Callable<Void>>map(i -> () -> {
                assertEquals(expected[i], parallel.sample(HEIGHT, i * 7 - 160, 122 - i * 3), 0);
                return null;
            }).toList();
            for (var result : executor.invokeAll(jobs)) {
                result.get();
            }
        }
        assertTrue(parallel.cachedTiles() <= 8);
    }

    @Test
    void grandTerrainContainsOceanLowlandHighPeaksAndTerracedRegions() {
        TerrainShape standard = new TerrainShape(12345, TerrainProfile.STANDARD);
        TerrainShape grand = new TerrainShape(12345, TerrainProfile.GRAND);
        TerrainShape.Sampler normal = standard.sampler();
        TerrainShape.Sampler dramatic = grand.sampler();
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        float standardMax = -Float.MAX_VALUE;
        int lowlands = 0;
        int terraces = 0;
        int rivers = 0;
        for (int z = -8192; z <= 8192; z += 128) {
            for (int x = -8192; x <= 8192; x += 128) {
                normal.sample(x, z);
                dramatic.sample(x, z);
                float h = dramatic.values[HEIGHT.ordinal()];
                min = Math.min(min, h);
                max = Math.max(max, h);
                standardMax = Math.max(standardMax, normal.values[HEIGHT.ordinal()]);
                if (h >= 64 && h < 90) lowlands++;
                if (dramatic.values[LANDFORM.ordinal()] > 0.1) terraces++;
                if (dramatic.values[RIVER.ordinal()] > 0.5) rivers++;
            }
        }
        assertTrue(min < 50 && max > 240 && max > standardMax,
                "Grand must expand relief without eliminating oceans");
        assertTrue(lowlands > 50 && terraces > 10 && rivers > 5,
                "The world needs buildable valleys, rare landforms and flowing river corridors");
    }
}
