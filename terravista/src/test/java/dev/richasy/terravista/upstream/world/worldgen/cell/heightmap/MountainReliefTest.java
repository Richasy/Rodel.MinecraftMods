package dev.richasy.terravista.upstream.world.worldgen.cell.heightmap;

import dev.richasy.terravista.terrain.landscape.DrainageBasin;
import java.util.Arrays;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("upstream")
class MountainReliefTest {
    @Test
    void flutingFollowsTheFallLineRatherThanWorldAxes() {
        int size = 49, step = 16, origin = -(size / 2) * step;
        var relief = new MountainRelief(9251, new Levels(320, 320, 64, 63), 64, 2);
        for (boolean eastFacing : new boolean[]{true, false}) {
            float[] heights = new float[size * size];
            boolean[] land = new boolean[heights.length];
            byte[] belt = new byte[heights.length];
            Arrays.fill(land, true);
            Arrays.fill(belt, (byte) 1);
            for (int z = 0; z < size; z++) for (int x = 0; x < size; x++)
                heights[z*size+x] = 154 - 0.48f * (origin + (eastFacing ? x : z) * step);
            var basin = new DrainageBasin(size, step, origin, origin, 62, heights, land, null,
                    new DrainageBasin.Parameters(0, 0, 0, 0, 0, 0, 0, 1, 0), null, belt);
            var sample = new DrainageBasin.Sample();
            var face = new MountainRelief.Face();
            double along = 0, across = 0;
            for (int i = -48; i <= 48; i += 8) for (int j = -160; j <= 160; j += 8) {
                int x = eastFacing ? i : j, z = eastFacing ? j : i;
                float center = offset(basin, relief, sample, face, x, z);
                along += Math.abs(center - offset(basin, relief, sample, face, x + (eastFacing ? 8 : 0), z + (eastFacing ? 0 : 8)));
                across += Math.abs(center - offset(basin, relief, sample, face, x + (eastFacing ? 0 : 8), z + (eastFacing ? 8 : 0)));
            }
            assertTrue(across > 2 * along && along > 0,
                    "The same ribs must run downhill when the slope rotates: " + along + " vs " + across);
        }
    }

    private static float offset(DrainageBasin basin, MountainRelief relief, DrainageBasin.Sample sample,
                                MountainRelief.Face face, int x, int z) {
        basin.sample(x, z, sample);
        basin.sampleLandform(x, z, sample);
        return relief.detail(basin, sample, x, z, sample.height, 0, face);
    }
}
