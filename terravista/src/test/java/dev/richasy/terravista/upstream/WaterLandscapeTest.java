package dev.richasy.terravista.upstream;

import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Presets;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.Cell;
import dev.richasy.terravista.upstream.world.worldgen.util.PosUtil;
import java.util.ArrayList;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("upstream")
class WaterLandscapeTest {
    private static final int STEP = 16;
    private static final int RADIUS = 4096;
    private static final int SIZE = RADIUS * 2 / STEP + 1;
    private static final byte LAND = 0;
    private static final byte OCEAN = 1;
    private static final byte FRESH = 2;

    @Test
    void waterIsReachableWithoutFragmentingTheMainland() {
        var checks = new ArrayList<Executable>();
        for (int seed : new int[]{0, 18421, 9251}) {
            var preset = Presets.makePerfectWorld();
            var context = GeneratorContext.makeUncached(preset, PresetNoiseData.createLookup(preset),
                    seed, 1, 1, 1);
            var heightmap = context.generator.getHeightmap();
            long center = heightmap.continent().getNearestCenter(0, 0);
            byte[] surface = new byte[SIZE * SIZE];
            boolean[] basinLake = new boolean[surface.length];
            Cell cell = new Cell();
            int oceans = 0;
            for (int z = 0; z < SIZE; z++) {
                for (int x = 0; x < SIZE; x++) {
                    heightmap.apply(cell.reset(), PosUtil.unpackLeft(center) - RADIUS + x * STEP,
                            PosUtil.unpackRight(center) - RADIUS + z * STEP, true);
                    int waterY = cell.riverWaterLevel > 0
                            ? context.levels.scale(cell.riverWaterLevel) : context.levels.waterY;
                    if (context.levels.scale(cell.height) < waterY) {
                        boolean fresh = (cell.terrain.isRiver() || cell.terrain.isLake() || cell.terrain.isWetland())
                                && cell.riverWaterLevel > 0 && cell.continentEdge >= preset.world().controlPoints.inland;
                        surface[z * SIZE + x] = fresh ? FRESH : OCEAN;
                        basinLake[z * SIZE + x] = fresh && cell.terrain.isLake();
                        if (!fresh) oceans++;
                    }
                }
            }
            int[] waterDistance = waterDistances(surface);
            int[] landArea = connectedLandAreas(surface);
            int land = 0;
            int nearWater = 0;
            int farFromWater = 0;
            int smallLand = 0;
            int freshWater = 0;
            int lakeCores = 0;
            int basinLakeCores = 0;
            int lakeX = 0;
            int lakeZ = 0;
            long nearestLake = Long.MAX_VALUE;
            // The halo prevents water outside the measured region from looking absent.
            int margin = 1024 / STEP;
            for (int z = margin; z < SIZE - margin; z++) {
                for (int x = margin; x < SIZE - margin; x++) {
                    int index = z * SIZE + x;
                    if (surface[index] == LAND) {
                        land++;
                        if (waterDistance[index] * STEP <= 512) nearWater++;
                        if (waterDistance[index] * STEP > 1024) farFromWater++;
                        if (landArea[index] * STEP * STEP < 512 * 512) smallLand++;
                    } else if (surface[index] == FRESH) {
                        freshWater++;
                        if (isLakeCore(surface, x, z)) {
                            lakeCores++;
                            if (basinLake[index]) basinLakeCores++;
                            long dx = x - SIZE / 2;
                            long dz = z - SIZE / 2;
                            long distance = dx * dx + dz * dz;
                            if (basinLake[index] && distance < nearestLake) {
                                nearestLake = distance;
                                lakeX = PosUtil.unpackLeft(center) - RADIUS + x * STEP;
                                lakeZ = PosUtil.unpackRight(center) - RADIUS + z * STEP;
                            }
                        }
                    }
                }
            }
            String result = "seed=" + seed + " land=" + land + " ocean=" + oceans
                    + " fresh=" + freshWater + " lakeCores=" + lakeCores
                    + " basinLakeCores=" + basinLakeCores
                    + " waterWithin512=" + nearWater / (float) land
                    + " waterBeyond1024=" + farFromWater / (float) land
                    + " smallLand=" + smallLand / (float) land + " lakeAt=" + lakeX + "," + lakeZ;
            System.out.println(result);
            boolean balanced = oceans > SIZE * SIZE * 0.01 && land > 10000
                    && freshWater > 200 && lakeCores > 0 && basinLakeCores > 0
                    && nearWater >= land * 0.75 && farFromWater <= land * 0.05
                    && smallLand <= land * 0.10;
            checks.add(() -> assertTrue(balanced, result));
        }
        assertAll(checks);
    }

    private static boolean isLakeCore(byte[] surface, int x, int z) {
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                if (surface[(z + dz) * SIZE + x + dx] != FRESH) return false;
            }
        }
        return true;
    }

    private static int[] waterDistances(byte[] surface) {
        int[] distance = new int[surface.length];
        for (int i = 0; i < surface.length; i++) {
            distance[i] = surface[i] != LAND ? 0 : SIZE * 2;
        }
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                int i = z * SIZE + x;
                if (x > 0) distance[i] = Math.min(distance[i], distance[i - 1] + 1);
                if (z > 0) distance[i] = Math.min(distance[i], distance[i - SIZE] + 1);
            }
        }
        for (int z = SIZE - 1; z >= 0; z--) {
            for (int x = SIZE - 1; x >= 0; x--) {
                int i = z * SIZE + x;
                if (x + 1 < SIZE) distance[i] = Math.min(distance[i], distance[i + 1] + 1);
                if (z + 1 < SIZE) distance[i] = Math.min(distance[i], distance[i + SIZE] + 1);
            }
        }
        return distance;
    }

    private static int[] connectedLandAreas(byte[] surface) {
        int[] areas = new int[surface.length];
        int[] queue = new int[surface.length];
        for (int start = 0; start < surface.length; start++) {
            if (surface[start] != LAND || areas[start] != 0) continue;
            int size = 1;
            queue[0] = start;
            areas[start] = -1;
            for (int head = 0; head < size; head++) {
                int i = queue[head];
                int x = i % SIZE;
                int z = i / SIZE;
                for (int neighbor : new int[]{x > 0 ? i - 1 : -1, x + 1 < SIZE ? i + 1 : -1,
                        z > 0 ? i - SIZE : -1, z + 1 < SIZE ? i + SIZE : -1}) {
                    if (neighbor >= 0 && surface[neighbor] == LAND && areas[neighbor] == 0) {
                        areas[neighbor] = -1;
                        queue[size++] = neighbor;
                    }
                }
            }
            for (int i = 0; i < size; i++) areas[queue[i]] = size;
        }
        return areas;
    }
}
