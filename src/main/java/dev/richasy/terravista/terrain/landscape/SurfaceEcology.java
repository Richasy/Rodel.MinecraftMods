package dev.richasy.terravista.terrain.landscape;

public final class SurfaceEcology {
    public enum Habitat {
        // Temperate meadows, woodlands & floristic provinces
        WILDFLOWER_MEADOW("meadow"), MIXED_WOODLAND("forest"), BIRCH_UPLANDS("birch_forest"),
        PINE_FOOTHILLS("old_growth_pine_taiga"), MISTY_WOODLAND("old_growth_spruce_taiga"),
        FLOODPLAIN_WOODLAND("forest"), REED_MARSH("swamp"), ALPINE_MEADOW("meadow"),
        ROCKY_UPLANDS("windswept_gravelly_hills"), LIMESTONE_HILLS("windswept_hills"),
        DRY_SCRUBLAND("savanna_plateau"), GOLDEN_SAVANNA("savanna"),
        TROPICAL_WOODLAND("sparse_jungle"), MONSOON_FOREST("jungle"),
        SNOWY_PINE_WOODS("snowy_taiga"), COASTAL_HEATH("plains"),
        VALLEY_MEADOW("plains"), WARM_MEADOW("plains"), SNOWY_CLEARING("snowy_plains"),
        // Coastal & maritime belt
        ROCKY_TIDEPOOLS("stony_shore"), COASTAL_PINE_DUNES("taiga"),
        COASTAL_RAINFOREST("old_growth_spruce_taiga"), ESTUARY_MARSH("swamp"),
        // Additional temperate & boreal floristic provinces
        AUTUMNAL_WOODLAND("forest"), ASPEN_PARKLAND("birch_forest"),
        ANCIENT_OAK_WOODLAND("forest"), CLOVER_PRAIRIE("plains"),
        LARCH_TAIGA("taiga"), SUBALPINE_HEATH("taiga"), GLACIAL_TUNDRA("snowy_plains"),
        // Specialized wetlands & canyon oases
        PEAT_BOG("swamp"), FEN_MEADOW("swamp"), CANYON_OASIS("jungle"),
        // Warm, Mediterranean, rain-shadow & rainforest belt
        MEDITERRANEAN_CHAPARRAL("savanna"), CYPRESS_HILLS("forest"),
        SEMIARID_STEPPE("plains"), BLOOMING_DESERT("desert"), LUSH_RAINFOREST("jungle"),
        // Tablelands, mesas & incised gorges
        KARST_TABLELAND("meadow"), PAINTED_MESA("badlands"),
        HIGHLAND_STEPPE_PLATEAU("savanna_plateau"), GORGE_SLOPES("windswept_hills"),
        // Water bodies (ordinal >= COLD_RIVER.ordinal() indicates water)
        COLD_RIVER("frozen_river"), TEMPERATE_RIVER("river"), WARM_RIVER("river"), TROPICAL_RIVER("river"),
        CANYON_RIVER("river"),
        COLD_LAKE("frozen_river"), CLEARWATER_LAKE("river"), WARM_LAKE("river"), TROPICAL_LAKE("river"),
        GLACIAL_TARN("river");

        private final String base;

        Habitat(String base) { this.base = base; }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        public String base() { return base; }
        public boolean water() { return ordinal() >= COLD_RIVER.ordinal(); }
    }

    public enum Water { LAND, RIVER, LAKE, OCEAN }
    private static final Habitat[] HABITATS = Habitat.values();

    public static Habitat select(NaturalColumn column, float temperature, float humidity, float seaY,
                                  Water water, float region) {
        if (column == null || water == Water.OCEAN) return null;
        if (water != Water.LAND) {
            float elevation = column.rawHeight() - seaY;
            if (water == Water.RIVER && temperature >= -0.45f
                    && (column.gorgeWall() > 0.25f || column.tablelandCliff() > 0.30f)) {
                return Habitat.CANYON_RIVER;
            }
            if (water == Water.LAKE && elevation > 46f && temperature < 0.05f && temperature > -0.65f) {
                return Habitat.GLACIAL_TARN;
            }
            int band = temperature < -0.45f ? 0 : temperature < 0.25f ? 1 : humidity < 0.15f ? 2 : 3;
            return HABITATS[(water == Water.LAKE ? Habitat.COLD_LAKE : Habitat.COLD_RIVER).ordinal() + band];
        }
        float height = column.rawHeight() - seaY;
        if (height < 3 || column.volcanic()) return null;
        if (temperature < -0.55f) return height < 105 ? Habitat.SNOWY_PINE_WOODS : null;
        if (height > 90 && temperature < 0.15f) {
            return humidity > -0.25f ? Habitat.ALPINE_MEADOW : Habitat.ROCKY_UPLANDS;
        }
        if (column.waterDistance() < 22 && column.wetness() > 0.68f && column.relief() < 0.2f) {
            return temperature > -0.15f ? Habitat.REED_MARSH : Habitat.FLOODPLAIN_WOODLAND;
        }
        if (column.waterDistance() < 64 && column.wetness() > 0.5f && column.relief() < 0.32f) {
            return Habitat.FLOODPLAIN_WOODLAND;
        }
        if (column.carbonate() > 0.76f && column.relief() > 0.18f && humidity < 0.35f) {
            return Habitat.LIMESTONE_HILLS;
        }
        if (column.relief() > 0.7f && humidity < -0.2f) return Habitat.ROCKY_UPLANDS;
        if (temperature > 0.42f) {
            if (humidity < -0.32f) return region < 0.5f ? Habitat.DRY_SCRUBLAND : Habitat.GOLDEN_SAVANNA;
            return humidity > 0.4f ? Habitat.MONSOON_FOREST : Habitat.TROPICAL_WOODLAND;
        }
        if (temperature < -0.15f) {
            return humidity > 0.4f ? Habitat.MISTY_WOODLAND
                    : height > 32 ? Habitat.PINE_FOOTHILLS : Habitat.BIRCH_UPLANDS;
        }
        if (height < 18 && column.waterDistance() < 180 && humidity < 0.1f) return Habitat.COASTAL_HEATH;
        if (humidity > 0.55f) return Habitat.MISTY_WOODLAND;
        if (humidity < -0.15f || region < 0.33f) return Habitat.WILDFLOWER_MEADOW;
        return region > 0.7f && height > 22 ? Habitat.BIRCH_UPLANDS : Habitat.MIXED_WOODLAND;
    }

    public static float region(long seed, int x, int z, int scale) {
        return patch(seed, x, z, Math.max(256, scale));
    }

    public static float patch(long seed, int x, int z, int spacing) {
        int gx = Math.floorDiv(x, spacing), gz = Math.floorDiv(z, spacing);
        float fx = Math.floorMod(x, spacing) / (float) spacing, fz = Math.floorMod(z, spacing) / (float) spacing;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        float a = random(seed, gx, gz), b = random(seed, gx + 1, gz);
        float c = random(seed, gx, gz + 1), d = random(seed, gx + 1, gz + 1);
        return (a + (b - a) * fx) * (1 - fz) + (c + (d - c) * fx) * fz;
    }

    private static float random(long seed, int x, int z) {
        long value = seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
        value = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
        value = (value ^ value >>> 27) * 0x94D049BB133111EBL;
        return ((value ^ value >>> 31) >>> 40) / (float) (1 << 24);
    }

    private SurfaceEcology() { }
}
