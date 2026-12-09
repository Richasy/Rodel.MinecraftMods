package dev.richasy.terravista.terrain.landscape;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DrainageBasinTest {
    @Test
    void shelteredShoalCanEmergeButNotCrossTheShoreOrLiftTheSpillHead() {
        SpillPool.Bed bed=(x,z)->(float)(Math.hypot(x-160,z-160)>125 ? 110
                : 76+5*Math.exp(-((x-185.)*(x-185.)+(z-165.)*(z-165.))/1300));
        var old=new SpillPool(0,0,320,320,6,135,150,90,62,bed);
        boolean emerged=false, ordinary=false;
        for(int seed=0;seed<24 && !(emerged && ordinary);seed++){
            var pool=new SpillPool(0,0,320,320,6,135,150,90,62,bed,true,seed);
            assertEquals(old.head,pool.head);
            int dry=0;
            for(int z=6;z<320;z+=3)for(int x=6;x<320;x+=3){
                assertEquals(old.contains(x,z),pool.contains(x,z));
                if(!(pool.isletFloor(x,z)>pool.head+2))continue;
                dry++;
                for(int[] d:new int[][]{{18,0},{-18,0},{0,18},{0,-18}})
                    assertTrue(old.contains(x+d[0],z+d[1]),"A dry crown must not unite the shores");
                assertTrue(Float.isNaN(old.isletFloor(x,z)));
            }
            if(dry>0){assertTrue(dry>=4);emerged=true;}else ordinary=true;
        }
        assertTrue(emerged && ordinary,"Suitable lakes aren't all assigned a landmark");
    }

    @Test
    void landformPositionSeparatesRidgesAndValleysWithoutMistakingAUniformSlopeForEither() {
        int size = 19;
        var sample = new DrainageBasin.Sample();
        for (int shape : new int[]{-1, 0, 1}) {
            float[] heights = new float[size * size];
            for (int z = 0; z < size; z++) {
                for (int x = 0; x < size; x++) {
                    heights[z * size + x] = shape == 0 ? 100 + x * 0.3f + z * 0.2f
                            : 150 + shape * ((x - 9) * (x - 9) + (z - 9) * (z - 9)) * 0.4f;
                }
            }
            build(size, heights, 0).sampleLandform(9 * 32, 9 * 32, sample);
            assertTrue(sample.localRelief > 0);
            if (shape == 0) assertEquals(0, sample.terrainPosition, 0.001f);
            else assertTrue(sample.terrainPosition * shape < -0.5f);
        }
    }

    @Test
    void rainfallWeightedDischargeConservesRunoffAndChangesHeadwaterInitiation() {
        int size = 19;
        float[] heights = new float[size * size], dry = new float[heights.length], wet = new float[heights.length];
        boolean[] land = new boolean[heights.length];
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                int i = z * size + x;
                heights[i] = (float) (5 + Math.min(Math.min(x, size - x - 1), Math.min(z, size - z - 1)) * 3
                        + Math.sin(x * 0.8) + Math.cos(z * 0.6));
                land[i] = x > 0 && z > 0 && x < size - 1 && z < size - 1;
                dry[i] = 0.35f;
                wet[i] = 1.4f;
            }
        }
        var parameters = new DrainageBasin.Parameters(3, 2, 4, 0, 0, 1_000_000, 0, 1, 18421);
        var arid = new DrainageBasin(size, 32, 0, 0, 0, heights, land, dry, parameters);
        var rainy = new DrainageBasin(size, 32, 0, 0, 0, heights, land, wet, parameters);
        int dryChannels = 0, wetChannels = 0;
        float rainfall = 0, outlet = 0;
        for (int i = 0; i < heights.length; i++) {
            if (arid.channel(i)) dryChannels++;
            if (rainy.channel(i)) wetChannels++;
            rainfall += rainy.runoff(i);
            if (rainy.parent(i) < 0) outlet += rainy.discharge(i);
            else assertTrue(rainy.discharge(rainy.parent(i)) >= rainy.discharge(i));
            assertEquals(arid.parent(i), rainy.parent(i), "Rain must change runoff, not invent another terrain topology");
            assertEquals(arid.discharge(i) * 4, rainy.discharge(i), 0.001f);
        }
        assertEquals(rainfall, outlet, 0.005f);
        assertTrue(wetChannels > dryChannels);
        assertDrainage(rainy);
        int junctions = 0;
        var sample = new DrainageBasin.Sample();
        for (int node = 0; node < heights.length; node++) {
            int parent = rainy.parent(node);
            if (!rainy.channel(node) || parent < 0 || !rainy.channel(parent)) continue;
            int incoming = 0;
            for (int child = 0; child < heights.length; child++) {
                if (rainy.channel(child) && rainy.parent(child) == parent) incoming++;
            }
            if (incoming < 2) continue;
            rainy.sample((node % size + parent % size) * 16, (node / size + parent / size) * 16, sample);
            assertEquals(0, sample.riverDistance, 0.001f);
            assertEquals(rainy.discharge(node), sample.discharge, 0.001f,
                    "Another tributary's discharge must not appear upstream of its actual junction");
            junctions++;
        }
        assertTrue(junctions > 0);
    }

    @Test
    void aClosedDepressionUsesItsLowestSpillAndKeepsTheOutletDownhill() {
        int size = 11;
        float[] heights = bowl(size, false);
        DrainageBasin basin = build(size, heights, 1);
        int center = 5 * size + 5;
        assertEquals(9, basin.spillHeight(center), 0);
        assertTrue(basin.lakeCount() > 0);
        var sample = new DrainageBasin.Sample();
        basin.sample(5 * 32, 5 * 32, sample);
        assertEquals(9, sample.lakeLevel, 0);
        assertTrue(sample.height < sample.lakeLevel);
        basin.sample(5 * 32, 1 * 32, sample);
        assertFalse(Float.isFinite(sample.lakeLevel), "A lake must not continue down its dry outlet slope");
        assertDrainage(basin);
    }

    @Test
    void changingTheTerrainSaddleChangesTheDrainageRatherThanReusingRandomRiverDirections() {
        int size = 11;
        DrainageBasin north = build(size, bowl(size, false), 0);
        DrainageBasin east = build(size, bowl(size, true), 0);
        int northExit = exit(north, 5 * size + 5);
        int eastExit = exit(east, 5 * size + 5);
        assertEquals(0, northExit / size);
        assertEquals(size - 1, eastExit % size);
        assertNotEquals(northExit, eastExit);
        assertDrainage(north);
        assertDrainage(east);
    }

    @Test
    void channelBendsAreRoundedWithoutDisconnectingEdgesOrChangingTheirSharedWaterHead() {
        int size = 19;
        float[] heights = new float[size * size];
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                heights[z * size + x] = (float) (10 + 7 * Math.sin(x * 0.6) + 8 * Math.cos(z * 0.5)
                        + Math.min(Math.min(x, size - x - 1), Math.min(z, size - z - 1)) * 2);
            }
        }
        var basin = build(size, heights, 0);
        var sample = new DrainageBasin.Sample();
        int bends = 0;
        for (int node = 0; node < basin.nodeCount(); node++) {
            int parent = basin.parent(node);
            if (!basin.channel(node) || parent < 0 || !basin.channel(parent)) continue;
            float mx = (node % size + parent % size) * 16;
            float mz = (node / size + parent / size) * 16;
            basin.sample(mx, mz, sample);
            assertEquals(0, sample.riverDistance, 0.001f, "Adjacent channel halves must meet");
            assertEquals((basin.waterHeight(node) + basin.waterHeight(parent)) * 0.5f,
                    sample.riverLevel, 0.001f, "Both halves must use the same head at their join");
            int child = -1, children = 0;
            for (int i = 0; i < basin.nodeCount(); i++) {
                if (basin.channel(i) && basin.parent(i) == node) { child = i; children++; }
            }
            if (children != 1) continue;
            int ax = node % size - child % size, az = node / size - child / size;
            int bx = parent % size - node % size, bz = parent / size - node / size;
            if (ax * bz == az * bx) continue;
            float x = (child % size + 6 * (node % size) + parent % size) * 4;
            float z = (child / size + 6 * (node / size) + parent / size) * 4;
            basin.sample(x, z, sample);
            assertEquals(0, sample.riverDistance, 0.001f, "The bend must follow a curve, not a grid corner");
            assertEquals((basin.waterHeight(child) + 2 * basin.waterHeight(node) + basin.waterHeight(parent)) * 0.25f,
                    sample.riverLevel, 0.001f);
            bends++;
        }
        assertTrue(bends > 0, "Exercise actual bends in the routed catchment");
    }

    @Test
    void allRunoffReachesAnOutletWithoutCyclesOrUphillWaterAndSamplingIsOrderIndependent() {
        int size = 19;
        float[] height = new float[size * size];
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                height[z * size + x] = (float) (10 + 7 * Math.sin(x * 0.6) + 8 * Math.cos(z * 0.5)
                        + Math.min(Math.min(x, size - x - 1), Math.min(z, size - z - 1)) * 2);
            }
        }
        DrainageBasin first = build(size, height, 0.5f);
        DrainageBasin second = build(size, height, 0.5f);
        var a = new DrainageBasin.Sample();
        var b = new DrainageBasin.Sample();
        first.sample(235.25f, 182.75f, a);
        second.sample(100, 300, b);
        second.sample(235.25f, 182.75f, b);
        assertEquals(a.height, b.height, 0);
        assertEquals(a.riverLevel, b.riverLevel, 0);
        assertEquals(a.riverDistance, b.riverDistance, 0);
        assertEquals(a.lakeLevel, b.lakeLevel);
        assertDrainage(first);
        int land = 0, discharge = 0;
        for (int i = 0; i < first.nodeCount(); i++) {
            if (first.land(i)) land++;
            if (first.parent(i) < 0) discharge += first.accumulation(i);
        }
        assertEquals(land, discharge);
    }

    @Test
    void orographicRainShadowSeparatesWindwardAndLeewardFlanksOfAMountainRidge() {
        int size = 25;
        float[] heights = new float[size * size];
        boolean[] land = new boolean[size * size];
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                int i = z * size + x;
                land[i] = x > 0 && z > 0 && x < size - 1 && z < size - 1;
                float ridge = (float) Math.exp(-Math.pow((x - 12) / 2.2, 2)) * 120f;
                heights[i] = land[i] ? 70f + ridge : 40f;
            }
        }
        var basin = new DrainageBasin(size, 64, 0, 0, 63, heights, land,
                new DrainageBasin.Parameters(3, 2, 4, 0, 0, 1_000_000, 0, 1, 18421));
        var west = new DrainageBasin.Sample();
        var east = new DrainageBasin.Sample();
        basin.sample(8 * 64, 12 * 64, west);
        basin.sample(16 * 64, 12 * 64, east);
        assertTrue(Math.abs(west.rainShadow - east.rainShadow) > 0.15f,
                "Expected opposite windward/leeward rain-shadow contrast across ridge: west=" + west.rainShadow + " east=" + east.rainShadow);
        assertTrue(west.rainShadow * east.rainShadow < 0f,
                "One flank should receive windward lift and the other leeward drying: west=" + west.rainShadow + " east=" + east.rainShadow);
    }

    @Test
    void variedBrookChannelsMeanderSmoothlyInsteadOfLockingToStraightDiagonals() {
        int size = 35;
        int spacing = 10;
        float[] heights = new float[size * size];
        float[] runoff = new float[size * size];
        boolean[] land = new boolean[size * size];
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                int i = z * size + x;
                // Gentle diagonal valley trough sloping monotonically toward the (0,0) sea outlet so D8 locks
                // onto a straight 45-degree diagonal down the center of the trough.
                float along = (x + z) * 0.5f;
                float across = (x - z) * 0.5f;
                land[i] = along >= 3.5f;
                heights[i] = land[i] ? 64f + along * 0.55f + Math.abs(across) * 1.15f : 58f;
                runoff[i] = land[i] ? 1.0f : 0f;
            }
        }
        var basin = new DrainageBasin(size, spacing, 0, 0, 62f, heights, land, runoff,
                new DrainageBasin.Parameters(1, 1.3f, 2.4f, 0f, 64, 4300, 0, 1, 18421));
        assertDrainage(basin);
        var sample = new DrainageBasin.Sample();
        float minCross = Float.POSITIVE_INFINITY, maxCross = Float.NEGATIVE_INFINITY;
        double minAngle = Double.POSITIVE_INFINITY, maxAngle = Double.NEGATIVE_INFINITY;
        int traced = 0;
        for (float d = 70f; d <= 260f; d += 6f) {
            // Find the nearest channel centerline across the diagonal valley transect.
            float bestDist = Float.POSITIVE_INFINITY;
            float bestCross = 0f;
            double bestAngle = 0;
            for (float c = -36f; c <= 36f; c += 1.5f) {
                float wx = d + c * 0.7071f;
                float wz = d - c * 0.7071f;
                basin.sample(wx, wz, sample);
                if (sample.riverDistance < bestDist) {
                    bestDist = sample.riverDistance;
                    bestCross = c;
                    bestAngle = Math.atan2(sample.flowZ, sample.flowX);
                }
            }
            if (bestDist < 2.5f) {
                minCross = Math.min(minCross, bestCross);
                maxCross = Math.max(maxCross, bestCross);
                minAngle = Math.min(minAngle, bestAngle);
                maxAngle = Math.max(maxAngle, bestAngle);
                traced++;
            }
        }
        assertTrue(traced >= 18, "Expected continuous traced diagonal brook: traced=" + traced);
        assertTrue(maxCross - minCross >= 5.0f,
                "Meandering brook must swing smoothly off the straight 45-degree D8 axis: lateralSpan=" + (maxCross - minCross));
        assertTrue(maxAngle - minAngle >= 0.22,
                "Meandering brook flow angle must curve instead of locking to one diagonal: angleSpan=" + (maxAngle - minAngle));
    }

    private static void assertDrainage(DrainageBasin basin) {
        for (int i = 0; i < basin.nodeCount(); i++) {
            int parent = basin.parent(i);
            if (parent >= 0) {
                assertTrue(basin.waterHeight(i) >= basin.waterHeight(parent),
                        "A drainage edge cannot require upstream water flow");
                assertTrue(basin.waterHeight(i) <= basin.spillHeight(i) + 0.001f);
            }
            exit(basin, i);
        }
    }

    private static int exit(DrainageBasin basin, int start) {
        int current = start;
        for (int step = 0; step < basin.nodeCount(); step++) {
            if (basin.parent(current) < 0) return current;
            current = basin.parent(current);
        }
        fail("Drainage parent graph contains a cycle");
        return -1;
    }

    private static float[] bowl(int size, boolean east) {
        float[] heights = new float[size * size];
        Arrays.fill(heights, 20);
        for (int i = 0; i < size; i++) {
            heights[i] = heights[(size - 1) * size + i] = 0;
            heights[i * size] = heights[i * size + size - 1] = 0;
        }
        for (int z = 4; z <= 6; z++) {
            for (int x = 4; x <= 6; x++) heights[z * size + x] = 4;
        }
        if (east) {
            heights[5 * size + 7] = 9;
            heights[5 * size + 8] = 8;
            heights[5 * size + 9] = 6;
        } else {
            heights[3 * size + 5] = 9;
            heights[2 * size + 5] = 8;
            heights[1 * size + 5] = 6;
        }
        return heights;
    }

    private static DrainageBasin build(int size, float[] height, float lakeChance) {
        boolean[] land = new boolean[height.length];
        for (int i = 0; i < land.length; i++) land[i] = height[i] > 0;
        return new DrainageBasin(size, 32, 0, 0, 0, height, land,
                new DrainageBasin.Parameters(3, 2, 4, lakeChance, 0, 1_000_000, 0, 1, 18421));
    }
}
