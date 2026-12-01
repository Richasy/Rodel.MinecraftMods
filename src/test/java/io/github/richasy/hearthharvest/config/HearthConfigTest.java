package io.github.richasy.hearthharvest.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

final class HearthConfigTest {
    @Test
    void writesDefaultsWhenMissingAndRoundTripsValidConfig(@TempDir Path tempDir) {
        Path file = tempDir.resolve("hearthharvest-common.json");
        assertFalse(Files.exists(file));

        HearthConfig first = HearthConfigLoader.loadFrom(file);
        assertEquals(HearthConfig.DEFAULTS, first);
        assertTrue(Files.exists(file));

        HearthConfig custom = new HearthConfig(false, true, false, true, 0.5F, 0.75F, 0.15F, 2.5F);
        HearthConfigLoader.saveTo(file, custom);
        assertEquals(custom, HearthConfigLoader.loadFrom(file));

        HearthConfig fullParity = new HearthConfig(true, false, true, false, false, false, true, false, 0.3F, 0.4F, 0.1F, 1.5F);
        HearthConfigLoader.saveTo(file, fullParity);
        assertEquals(fullParity, HearthConfigLoader.loadFrom(file));
    }

    @Test
    void clampsOutOfBoundsValuesAndRecoversFromCorruptJson(@TempDir Path tempDir) throws Exception {
        HearthConfig wild = new HearthConfig(true, true, true, true, 5.0F, -2.0F, Float.NaN, 100.0F).validated();
        assertEquals(1.0F, wild.richSoilBonusGrowthChance());
        assertEquals(0.0F, wild.richSoilFarmlandBonusGrowthChance());
        assertEquals(0.0F, wild.organicCompostBaseChance());
        assertEquals(10.0F, wild.cookingSpeedMultiplier());

        Path corrupt = tempDir.resolve("corrupt.json");
        Files.writeString(corrupt, "{not valid json", StandardCharsets.UTF_8);
        assertEquals(HearthConfig.DEFAULTS, HearthConfigLoader.loadFrom(corrupt));
    }
}
