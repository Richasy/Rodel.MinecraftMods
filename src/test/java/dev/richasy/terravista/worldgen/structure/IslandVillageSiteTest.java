package dev.richasy.terravista.worldgen.structure;

import dev.richasy.terravista.terrain.landscape.SurvivalIsland.IslandSize;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Presets;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

@Tag("upstream")
class IslandVillageSiteTest {
    @Test void levelDuneLotsPassButOffshoreAndSteepDryLotsDoNot() {
        var preset=Presets.makeSurvivalIsland();
        preset.world().properties.startingIslandSize=IslandSize.LARGE;
        var dunes=GeneratorContext.makeUncached(preset,PresetNoiseData.createLookup(preset),60L,1,1,1);
        assertTrue(IslandVillageSite.fitsLot(dunes,new BoundingBox(96,0,-864,112,0,-848)));
        assertFalse(IslandVillageSite.fitsLot(dunes,new BoundingBox(770,0,-682,786,0,-666)));

        preset=Presets.makeSurvivalIsland();
        var cliff=GeneratorContext.makeUncached(preset,PresetNoiseData.createLookup(preset),18421L,1,1,1);
        assertFalse(IslandVillageSite.fitsLot(cliff,new BoundingBox(608,0,-1232,624,0,-1216)),
                "This dry footprint spans fifty vertical blocks; a dry starting block alone is insufficient");
    }
}
