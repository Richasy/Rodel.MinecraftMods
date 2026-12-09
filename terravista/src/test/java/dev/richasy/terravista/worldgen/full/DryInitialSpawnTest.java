package dev.richasy.terravista.worldgen.full;

import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Presets;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

@Tag("upstream")
class DryInitialSpawnTest {
    @Test
    void deepOceanFallbackUsesActualDryLandWithoutLoadingTilesOrChangingAGoodSpawn() {
        var p = Presets.makePerfectWorld();
        var c = GeneratorContext.makeUncached(p, PresetNoiseData.createLookup(p), 314159, 1, 1, 1);
        var drowned = new BlockPos(-4904, 0, 1544);
        assertTrue(c.climateCell(drowned.getX(), drowned.getZ()).terrain.isDeepOcean());
        var shore = UpstreamSpawnFinder.dryStart(c, drowned);
        assertNotEquals(drowned, shore);
        for (int dz = -16; dz <= 16; dz += 16) for (int dx = -16; dx <= 16; dx += 16) {
            var cell = c.climateCell(shore.getX() + dx, shore.getZ() + dz);
            assertTrue(cell.natural.rawHeight() >= Math.max(c.levels.waterLevel,
                    cell.riverWaterLevel * c.levels.terrainScaleFactor) + 4);
        }
        assertEquals(shore, UpstreamSpawnFinder.dryStart(c, shore));
    }
}
