package io.github.richasy.hearthharvest.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

final class HearthConfigTest {
    @Test
    void writesDefaultsWhenMissingAndRoundTripsGroupedConfig(@TempDir Path tempDir) {
        Path file = tempDir.resolve("hearthharvest-common.json");
        assertFalse(Files.exists(file));

        HearthConfig first = HearthConfigLoader.loadFrom(file);
        assertEquals(HearthConfig.DEFAULTS, first);
        assertTrue(Files.exists(file));

        HearthConfig custom = new HearthConfig(
            new HearthConfig.WorldConfig(false, true, false, false, true, false, false, 900),
            new HearthConfig.FarmingConfig(0.5F, 0.75F, 0.15F, false, 6, 120, 0.40F, 8, 0.35F, 0.45F),
            new HearthConfig.CookingConfig(2.5F, false, true, 3, 0.25F, 12, 1.5F, true),
            new HearthConfig.BrewingConfig(1.75F, 0.22F, false, 1.5F, false, false, 2.5F),
            new HearthConfig.CulinaryConfig(false, true, true, false, false, 4, 10),
            new HearthConfig.TasteJournalConfig(true, false, 4, 8, false),
            new HearthConfig.ClientVisualConfig(true, true, 1.25F, false),
            new HearthConfig.FishingConfig("relaxed", false, 0.50F, 0.12F, 0.30F, 96, 800, 10, false, false, 12),
            new HearthConfig.ScenarioEffectsConfig(true, 1.5F, true, false, true, false, true)
        );
        HearthConfigLoader.saveTo(file, custom);
        assertEquals(custom, HearthConfigLoader.loadFrom(file));
    }

    @Test
    void completesMissingSectionsAndMigratesLegacyV01FlatJson(@TempDir Path tempDir) throws Exception {
        Path partial = tempDir.resolve("partial.json");
        Files.writeString(partial, """
            {
              "cooking": {
                "cookingSpeedMultiplier": 3.0
              }
            }
            """, StandardCharsets.UTF_8);
        HearthConfig loadedPartial = HearthConfigLoader.loadFrom(partial);
        assertEquals(3.0F, loadedPartial.cooking().cookingSpeedMultiplier(), 1e-5F);
        assertTrue(loadedPartial.cooking().enableWorkstationSlotLocking(), "Missing booleans must default to true");
        assertEquals(HearthConfig.BrewingConfig.DEFAULTS, loadedPartial.brewing(), "Missing Phase 2 brewing section must default cleanly");
        assertTrue(loadedPartial.world().enableCulinaryStructures(), "Missing Phase 2 world flags must default to true");
        assertTrue(loadedPartial.world().enableChefVillager());
        assertEquals(600, loadedPartial.world().crabTrapBaseCatchTicks());
        assertTrue(loadedPartial.tasteJournal().enabled(), "Missing sections must default cleanly");
        assertEquals(5, loadedPartial.tasteJournal().maxBonusHearts());
        assertTrue(loadedPartial.farming().enableRightClickHarvest(), "Missing Phase 3 harvest toggle must default to true");
        assertEquals(4, loadedPartial.farming().sprinklerRadius());
        assertEquals(60, loadedPartial.farming().sprinklerGrowthIntervalTicks());
        assertEquals(0.25F, loadedPartial.farming().sprinklerGrowthChance(), 1e-5F);
        assertEquals(6, loadedPartial.farming().scarecrowRadius());
        assertEquals(0.25F, loadedPartial.farming().scarecrowGrowthChance(), 1e-5F);
        assertEquals(0.30F, loadedPartial.farming().wateringCanGrowthChance(), 1e-5F);
        assertEquals(HearthConfig.FishingConfig.DEFAULTS, loadedPartial.fishing(), "Missing Phase 4 fishing section must default cleanly");
        assertEquals(HearthConfig.ScenarioEffectsConfig.DEFAULTS, loadedPartial.scenarioEffects(), "Missing v0.6 scenarioEffects section must default cleanly");
        assertTrue(loadedPartial.brewing().enableCellarVintageAging());
        assertEquals(1.0F, loadedPartial.brewing().cellarAgingSpeedMultiplier(), 1e-5F);
        assertTrue(loadedPartial.culinary().enableTableBanquetSynergy());
        assertEquals(3, loadedPartial.culinary().banquetMinCategories());
        assertEquals(6, loadedPartial.culinary().banquetShareRadius());
        assertTrue(loadedPartial.visuals().enableDynamicPotBroth());
        assertTrue(loadedPartial.fishing().enableBlindBoxPity());
        assertEquals(8, loadedPartial.fishing().blindBoxPityThreshold());

        Path legacy = tempDir.resolve("legacy-v01.json");
        Files.writeString(legacy, """
            {
              "enableKnifeStrawDrops": false,
              "enableWildCropWorldGen": false,
              "enableVanillaSoupEffects": false,
              "richSoilBonusGrowthChance": 0.45,
              "cookingSpeedMultiplier": 2.0
            }
            """, StandardCharsets.UTF_8);
        HearthConfig migrated = HearthConfigLoader.loadFrom(legacy);
        assertFalse(migrated.world().enableKnifeStrawDrops());
        assertFalse(migrated.world().enableWildCropWorldGen());
        assertFalse(migrated.culinary().enableVanillaSoupEffects());
        assertEquals(0.45F, migrated.farming().richSoilBonusGrowthChance(), 1e-5F);
        assertEquals(2.0F, migrated.cooking().cookingSpeedMultiplier(), 1e-5F);
        assertEquals(HearthConfig.BrewingConfig.DEFAULTS, migrated.brewing());
        assertTrue(migrated.tasteJournal().enabled());
    }

    @Test
    void clampsOutOfBoundsValuesAndRecoversFromCorruptJson(@TempDir Path tempDir) throws Exception {
        HearthConfig wild = new HearthConfig(
            new HearthConfig.WorldConfig(true, true, true, true, true, true, true, 5),
            new HearthConfig.FarmingConfig(5.0F, -2.0F, Float.NaN, true, 99, 1, -0.5F, 0, 2.0F, Float.POSITIVE_INFINITY),
            new HearthConfig.CookingConfig(100.0F, true, true, 99, 2.0F, 0, 0.2F, true),
            new HearthConfig.BrewingConfig(50.0F, -1.0F, true, 0.01F, true, true, 99.0F),
            new HearthConfig.CulinaryConfig(true, true, true, true, true, 99, -4),
            new HearthConfig.TasteJournalConfig(true, true, 0, -5, true),
            new HearthConfig.ClientVisualConfig(true, true, 9.0F),
            new HearthConfig.FishingConfig("bogus_mode", true, 5.0F, 2.0F, -1.0F, 999, 5, 99, true, true, 99),
            new HearthConfig.ScenarioEffectsConfig(true, 99.0F, true, true, true, true, true)
        ).validated();

        assertEquals(60, wild.world().crabTrapBaseCatchTicks());
        assertEquals(1.0F, wild.farming().richSoilBonusGrowthChance());
        assertEquals(0.0F, wild.farming().richSoilFarmlandBonusGrowthChance());
        assertEquals(HearthConfig.FarmingConfig.DEFAULTS.organicCompostBaseChance(), wild.farming().organicCompostBaseChance());
        assertEquals(8, wild.farming().sprinklerRadius());
        assertEquals(20, wild.farming().sprinklerGrowthIntervalTicks());
        assertEquals(0.0F, wild.farming().sprinklerGrowthChance());
        assertEquals(2, wild.farming().scarecrowRadius());
        assertEquals(1.0F, wild.farming().scarecrowGrowthChance());
        assertEquals(HearthConfig.FarmingConfig.DEFAULTS.wateringCanGrowthChance(), wild.farming().wateringCanGrowthChance());
        assertEquals(10.0F, wild.cooking().cookingSpeedMultiplier());
        assertEquals(5, wild.cooking().cuttingBoardChopsRequired());
        assertEquals(0.5F, wild.cooking().potStirProgressBoostRatio());
        assertEquals(2, wild.cooking().potStirCooldownTicks());
        assertEquals(1.0F, wild.cooking().skilletFlipSpeedBonusMultiplier());
        assertEquals(10.0F, wild.brewing().kegFermentSpeedMultiplier());
        assertEquals(0.0F, wild.brewing().cheeseAgingChance());
        assertEquals(0.1F, wild.brewing().kettleBrewSpeedMultiplier());
        assertEquals(10.0F, wild.brewing().cellarAgingSpeedMultiplier());
        assertEquals(1, wild.tasteJournal().dishesPerBonusHeart());
        assertEquals(0, wild.tasteJournal().maxBonusHearts());
        assertEquals(2.0F, wild.visuals().eatingAnimationIntensity());
        assertEquals("interactive", wild.fishing().reelMode());
        assertEquals(1.0F, wild.fishing().shoalSpawnChance());
        assertEquals(0.5F, wild.fishing().rareVariantBaseChance());
        assertEquals(0.0F, wild.fishing().treasureBubbleChance());
        assertEquals(256, wild.fishing().pondScanMaxBlocks());
        assertEquals(100, wild.fishing().pondCycleTicks());
        assertEquals(24, wild.fishing().aquariumMaxVisualFish());
        assertEquals(25, wild.fishing().blindBoxPityThreshold());
        assertEquals(3.0F, wild.scenarioEffects().durationMultiplier(), 1e-5F);
        assertEquals(5, wild.culinary().banquetMinCategories());
        assertEquals(0, wild.culinary().banquetShareRadius());

        Path corrupt = tempDir.resolve("corrupt.json");
        Files.writeString(corrupt, "{not valid json", StandardCharsets.UTF_8);
        assertEquals(HearthConfig.DEFAULTS, HearthConfigLoader.loadFrom(corrupt));
    }
}
