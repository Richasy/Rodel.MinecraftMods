package dev.richasy.terravista.terrain.landscape;

import java.util.Set;
import static dev.richasy.terravista.terrain.landscape.SurfaceEcology.Habitat.*;
import static dev.richasy.terravista.terrain.landscape.SurfaceEcology.Water.*;

public final class LandscapeMosaic {
    private static final Set<String> SPECIAL = Set.of("mushroom_fields", "cherry_grove", "pale_garden",
            "dappled_forest", "ice_spikes", "mangrove_swamp", "beach", "snowy_beach", "stony_shore");

    public static String biome(String original, NaturalColumn column, float temperature, float humidity,
                               float seaY, SurfaceEcology.Water water, long seed, int x, int z) {
        return biome(original,column,temperature,humidity,seaY,water,seed,x,z,null,0);
    }

    public static String biome(String original, NaturalColumn column, float temperature, float humidity,
                               float seaY, SurfaceEcology.Water water, long seed, int x, int z,
                               LivingRegions.Site region, float weight) {
        if (column == null || water == OCEAN) return original;
        if (water != LAND) {
            var habitat = SurfaceEcology.select(column, temperature, humidity, seaY, water, 0.5f);
            return habitat == null ? original : "terravista:" + habitat.id();
        }
        if (SPECIAL.contains(original) || column.volcanic() || column.rawHeight() < seaY + 3) return original;
        var chosen = selectLandHabitat(original, column, temperature, humidity, seaY, seed, x, z, region, weight);
        return chosen == null ? original : "terravista:" + chosen.id();
    }

    /**
     * Pure TerraVista habitat resolution for mainland columns (returns null when native biome is retained).
     * Combines macro climate, continental floristic provinces, continentality, orographic rain shadow,
     * tableland/gorge/coastal landforms, and local woodland cover into coherent ecological mosaics.
     */
    public static SurfaceEcology.Habitat selectLandHabitat(String original, NaturalColumn column,
                                                           float temperature, float humidity, float seaY,
                                                           long seed, int x, int z,
                                                           LivingRegions.Site region, float weight) {
        if (column == null || column.volcanic() || column.rawHeight() < seaY + 3) return null;
        if (original != null && SPECIAL.contains(original)) return null;

        float cover = cover(seed, x, z);
        // Mild coordinate domain warp breaks axis-aligned value-noise grid contours on macro provinces.
        int warpX = Math.round((SurfaceEcology.patch(seed ^ 0x6D4E9A13L, x, z, 512) - 0.5f) * 360f);
        int warpZ = Math.round((SurfaceEcology.patch(seed ^ 0x2F7B4C85L, x + 271, z - 193, 512) - 0.5f) * 360f);
        int wx = x + warpX;
        int wz = z + warpZ;
        float rawProvince = SurfaceEcology.region(seed + 0x3A81D5L, wx, wz, 1280);
        float rawCharacter = SurfaceEcology.region(seed + 0x5C913B, wx, wz, 1024);
        // Two-scale organic ecotone feathering produces natural mixed transition bands between adjacent provinces.
        float pJitter = (SurfaceEcology.patch(seed ^ 0x4E91C7B3L, x, z, 96) - 0.5f) * 0.085f
                + (SurfaceEcology.patch(seed ^ 0x7A3D15E9L, x + 37, z - 53, 32) - 0.5f) * 0.035f;
        float cJitter = (SurfaceEcology.patch(seed ^ 0x3B62F19DL, x - 41, z + 67, 96) - 0.5f) * 0.085f
                + (SurfaceEcology.patch(seed ^ 0x1D85A4C7L, x + 19, z + 29, 32) - 0.5f) * 0.035f;
        float province = Math.clamp(rawProvince + pJitter, 0f, 1f);
        float character = Math.clamp(rawCharacter + cJitter, 0f, 1f);
        float height = column.rawHeight() - seaY;
        boolean exposed = column.localRelief() > 24 && column.terrainPosition() > 0.12f;

        if (original != null) {
            if (original.endsWith("_peaks") && height > 70 && exposed) return null;
            if (original.contains("badlands") && temperature > 0.35f && humidity < -0.3f
                    && exposed && character > 0.48f && column.tablelandTop() < 0.25f) return null;
            if (original.equals("desert") && temperature > 0.45f && humidity < -0.65f && cover > 0.55f) return null;
        }
        if (region != null && weight > 0) {
            cover = Math.clamp(cover + region.canopyBias(x, z, weight, column.terrainPosition(), seed), 0, 1);
        }

        boolean open = margin(cover, humidity, column.terrainPosition()) < 0;
        boolean coastal = column.continentality() > 0f && column.continentality() < 0.22f;
        boolean deepInland = column.continentality() > 0.48f;
        boolean rainShadowDry = column.rainShadow() < -0.14f;
        boolean windwardWet = column.rainShadow() > 0.14f;

        // 1. Coastal rocky cliff shelves & tidepool headlands.
        if (column.coastalCliff() > 0.24f && temperature > -0.45f) {
            return height < 22f ? ROCKY_TIDEPOOLS : COASTAL_HEATH;
        }

        // 2. Incised river gorge canyon slopes.
        if (column.gorgeWall() > 0.28f && height > 12f && temperature > -0.55f) {
            return temperature > 0.32f && humidity < -0.25f ? PAINTED_MESA : GORGE_SLOPES;
        }

        // 3. Regional continental tablelands / karst mesas.
        if (column.tablelandTop() > 0.34f || column.tablelandCliff() > 0.34f) {
            if (temperature > 0.26f && humidity < -0.10f) return PAINTED_MESA;
            if (column.carbonate() > 0.48f || humidity > 0.18f) return KARST_TABLELAND;
            return HIGHLAND_STEPPE_PLATEAU;
        }

        // 4. Polar & permafrost belt.
        if (temperature < -0.65f) {
            if (open && (humidity < -0.15f || province > 0.58f)) return GLACIAL_TUNDRA;
            return open ? SNOWY_CLEARING : SNOWY_PINE_WOODS;
        }

        // 5. High-altitude alpine & subalpine belt.
        if (height > 58 && temperature < -0.15f && column.localRelief() > 12) {
            if (exposed && cover < 0.32f) return ROCKY_UPLANDS;
            if (open) return province > 0.68f && humidity < 0.05f ? SUBALPINE_HEATH : ALPINE_MEADOW;
            return height > 84 && province > 0.62f ? SUBALPINE_HEATH : PINE_FOOTHILLS;
        }

        // 6. Canyon oases & wetlands (estuaries, peat bogs, fens, reed marshes).
        if (column.waterDistance() < 26 && column.wetness() > 0.55f && temperature > 0.36f && humidity < -0.25f) {
            return CANYON_OASIS;
        }
        if (column.waterDistance() < 20 && column.wetness() > 0.66f && column.localRelief() < 15) {
            if (coastal && height < 14 && temperature > -0.25f) return ESTUARY_MARSH;
            if (temperature < -0.10f) return PEAT_BOG;
            if (open) return FEN_MEADOW;
            return REED_MARSH;
        }

        // 7. Maritime coastal belt (rocky tidepools, coastal pine dunes, temperate coastal rainforest, coastal heath).
        if (coastal && height < 24 && column.localRelief() < 22) {
            if (height < 9 && character < 0.28f && temperature > -0.45f) return ROCKY_TIDEPOOLS;
            if (temperature >= -0.20f && temperature <= 0.42f && (humidity > 0.36f || windwardWet) && !open) {
                return COASTAL_RAINFOREST;
            }
            if (temperature >= -0.35f && temperature <= 0.25f && humidity < 0.15f) {
                return open ? COASTAL_HEATH : COASTAL_PINE_DUNES;
            }
        }

        // 8. Open lands: deserts, savannas, steppes, prairies, meadows.
        if (open) {
            if (temperature > 0.42f) {
                if (humidity < -0.52f) return BLOOMING_DESERT;
                if (humidity < -0.28f) return province > 0.58f && rainShadowDry ? SEMIARID_STEPPE : GOLDEN_SAVANNA;
                return WARM_MEADOW;
            }
            if (temperature > 0.18f && (humidity < -0.28f || (rainShadowDry && humidity < -0.10f))) {
                return province < 0.45f ? MEDITERRANEAN_CHAPARRAL : SEMIARID_STEPPE;
            }
            if (height > 38 && temperature < 0.35f) return WILDFLOWER_MEADOW;
            if (deepInland && humidity < 0.18f && province > 0.55f) return CLOVER_PRAIRIE;
            if (height < 18 && column.waterDistance() < 160 && humidity < 0.05f && province < 0.32f) return COASTAL_HEATH;
            return VALLEY_MEADOW;
        }

        // 9. Exposed carbonate ridges.
        if (exposed && column.carbonate() > 0.76f && cover < 0.6f && humidity < 0.35f) {
            return LIMESTONE_HILLS;
        }

        // 10. Warm, Mediterranean, arid & tropical woodlands.
        if (temperature > 0.42f) {
            if (humidity < -0.52f) return BLOOMING_DESERT;
            if (humidity < -0.30f) {
                return province < 0.36f ? MEDITERRANEAN_CHAPARRAL : DRY_SCRUBLAND;
            }
            if (humidity > 0.40f && cover > 0.67f) {
                return (windwardWet || province > 0.56f) && cover > 0.72f ? LUSH_RAINFOREST : MONSOON_FOREST;
            }
            return TROPICAL_WOODLAND;
        }

        // 11. Warm-temperate Mediterranean foothills & cypress hills.
        if (temperature > 0.22f && humidity < -0.12f) {
            return province < 0.52f ? CYPRESS_HILLS : MEDITERRANEAN_CHAPARRAL;
        }

        // 12. Riparian valley woodlands.
        if (column.waterDistance() < 64 && column.wetness() > 0.5f) {
            return FLOODPLAIN_WOODLAND;
        }

        // 13. Cool-boreal forests (Misty woodland, Larch taiga, Pine foothills).
        if (temperature < -0.15f) {
            if ((humidity > 0.40f || windwardWet) && character > 0.60f) return MISTY_WOODLAND;
            if (province > 0.62f && humidity < 0.25f) return LARCH_TAIGA;
            return PINE_FOOTHILLS;
        }

        // 14. Temperate floristic provinces (Mixed, Autumnal, Aspen Parkland, Ancient Oak, Birch Uplands, Dark Forest).
        if (original != null && original.equals("dark_forest") && cover > 0.65f && character > 0.5f) return null;
        if (province < 0.22f && temperature < 0.26f) return AUTUMNAL_WOODLAND;
        if (province < 0.38f && temperature < 0.14f) return ASPEN_PARKLAND;
        if (province > 0.78f && humidity > 0.05f && height < 48f) return ANCIENT_OAK_WOODLAND;
        return character > 0.62f ? BIRCH_UPLANDS : MIXED_WOODLAND;
    }

    public static float cover(long seed, int x, int z) {
        return SurfaceEcology.region(seed + 0x7ACE91, x, z, 256) * 0.8f
                + SurfaceEcology.region(seed + 0x19FB31, x, z, 512) * 0.2f;
    }

    public static float margin(float cover, float humidity, float position) {
        float woodland = cover + humidity * 0.10f - Math.max(0, position) * 0.10f;
        return woodland - (0.48f + Math.max(0, -position) * 0.08f);
    }

    private LandscapeMosaic() { }
}
