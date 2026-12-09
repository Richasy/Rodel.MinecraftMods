package dev.richasy.terravista.terrain.landscape;

public final class SurfaceMaterials {
    public enum Base { OTHER, STONE, SOIL, GRASS, GRAVEL, SAND }
    public enum Material {
        KEEP, LIMESTONE, WEATHERED_LIMESTONE, SILT, PEAT, SAND, GRAVEL, EXPOSED_STONE,
        COARSE_DIRT, ROOTED_DIRT, PODZOL, MOSS, MUD, PACKED_MUD,
        RED_SAND, TERRACOTTA, RED_SANDSTONE, SANDSTONE, TUFF, CALCITE
    }

    public static Material select(NaturalColumn column, Base base, float temperature, float moisture,
                                   int depth, int y, int waterY, boolean ocean, boolean hasWaterHead) {
        if (column == null || column.volcanic() || ocean || depth < 0 || base == Base.SAND) return Material.KEEP;
        if (!hasWaterHead && depth <= 2 && base != Base.OTHER && column.waterDistance() > 32) {
            if (column.mountainExposure() > 0.48f)
                return column.carbonate() > 0.67f ? Material.WEATHERED_LIMESTONE : Material.EXPOSED_STONE;
            if (depth <= 1 && column.mountainExposure() < -0.5f && base != Base.STONE) return Material.GRAVEL;
        }
        boolean gentle = column.groundSlope() < 0 ? column.relief() < 0.2f : column.groundSlope() < 0.10f;
        if (column.groundSlope() >= 0 && hasWaterHead && base != Base.OTHER && depth <= 1
                && column.waterDistance() < 8 && y >= waterY - 2 && y <= waterY + 3) {
            if (column.bankProcess() < -0.14f) {
                if (column.groundSlope() < 0.14f && column.bankProcess() > -0.48f) return Material.GRAVEL;
                return column.carbonate() > 0.68f ? Material.WEATHERED_LIMESTONE : Material.EXPOSED_STONE;
            }
            if (column.bankProcess() > 0.18f && gentle) {
                return temperature > 0.35f && moisture < 0 ? Material.SAND : Material.SILT;
            }
            if (y < waterY && column.groundSlope() >= 0.07f && temperature < 0.35f
                    && (base == Base.STONE || base == Base.SOIL || base == Base.GRAVEL)) {
                return Material.GRAVEL;
            }
        }
        if (depth <= 4 && base != Base.OTHER && base != Base.STONE && column.waterDistance() < 12
                && hasWaterHead && y <= waterY + 2) {
            if (temperature > 0.35f && moisture < -0.15f) return Material.SAND;
            if (temperature < -0.4f) return Material.GRAVEL;
        }
        if (base == Base.STONE && depth <= 1 && hasWaterHead && y < waterY
                && column.wetness() > 0.55f && gentle) {
            if (temperature > 0.35f && moisture < -0.15f) return Material.SAND;
            return temperature < -0.4f ? Material.GRAVEL : Material.SILT;
        }
        if (depth <= 4 && (base == Base.SOIL || base == Base.GRAVEL
                && column.wetness() > 0.55f && gentle)) {
            if (base == Base.SOIL && column.wetness() > 0.76f && column.waterDistance() < 24 && gentle
                    && (column.groundSlope() < 0 || column.bankProcess() >= -0.1f)) {
                return Material.PEAT;
            }
            if (column.waterDistance() < 12 && (depth > 0 || hasWaterHead)) return Material.SILT;
        }
        if (base == Base.STONE && y > 0 && depth > 3 && depth < 80 && column.carbonate() > 0.76f) {
            return depth < 10 ? Material.WEATHERED_LIMESTONE : Material.LIMESTONE;
        }
        return Material.KEEP;
    }

    /**
     * Zero-allocation multi-scale biome soil painting and slope-driven rock/scree exposure.
     * Applies only to shallow top layers (depth 0..2) on dry mainland surfaces, adding natural
     * ecological ground textures (moss, podzol, coarse/rooted dirt, peat, mud, karst/sandstone outcrops)
     * and preventing steep grassy cliffs.
     */
    public static Material paintBiomeSurface(SurfaceEcology.Habitat habitat, NaturalColumn column, Base base,
                                             long seed, int x, int y, int z, int depth, int waterY,
                                             float temperature, float moisture, boolean hasWaterHead) {
        if (habitat == null || column == null || column.volcanic() || depth < 0 || depth > 2 || base == Base.OTHER) {
            return Material.KEEP;
        }
        // Smooth two-scale organic patch field (macro ~26 blocks + detail ~7 blocks) with zero allocation.
        float macro = SurfaceEcology.patch(seed ^ 0x51A7C3E1L, x, z, 26);
        float fine = SurfaceEcology.patch(seed ^ 0x2B94D817L, x + 13, z - 19, 7);
        float blend = macro * 0.68f + fine * 0.32f;
        float slope = column.groundSlope();

        // 1. Slope-driven exposed rock & loose scree on steep non-bank slopes (prevents vertical grass walls).
        if (!hasWaterHead && slope > 0.32f && column.waterDistance() > 12f) {
            if (slope > 0.44f || (slope > 0.36f && blend > 0.56f)) {
                if (habitat == SurfaceEcology.Habitat.PAINTED_MESA) {
                    return (y & 3) == 0 ? Material.RED_SANDSTONE : Material.TERRACOTTA;
                }
                if (column.carbonate() > 0.60f || habitat == SurfaceEcology.Habitat.KARST_TABLELAND
                        || habitat == SurfaceEcology.Habitat.LIMESTONE_HILLS) {
                    return fine > 0.80f ? Material.CALCITE : Material.WEATHERED_LIMESTONE;
                }
                if (temperature < -0.35f || habitat == SurfaceEcology.Habitat.GLACIAL_TUNDRA
                        || habitat == SurfaceEcology.Habitat.SUBALPINE_HEATH) {
                    return fine > 0.55f ? Material.TUFF : Material.EXPOSED_STONE;
                }
                return Material.EXPOSED_STONE;
            }
            if (depth == 0 && base == Base.GRASS && blend > 0.62f) {
                return temperature < -0.15f ? Material.GRAVEL : Material.COARSE_DIRT;
            }
        }

        if (depth > 1 && base != Base.SAND) return Material.KEEP;
        boolean topSoil = (base == Base.GRASS || base == Base.SOIL);

        return switch (habitat) {
            case AUTUMNAL_WOODLAND -> {
                if (!topSoil) yield Material.KEEP;
                if (depth == 0 && blend > 0.68f) yield Material.PODZOL;
                if (blend < 0.24f) yield Material.COARSE_DIRT;
                if (depth == 0 && macro > 0.50f && fine > 0.78f && moisture > 0.1f) yield Material.MOSS;
                yield Material.KEEP;
            }
            case ANCIENT_OAK_WOODLAND -> {
                if (!topSoil) yield Material.KEEP;
                if (depth == 0 && blend > 0.64f) yield Material.MOSS;
                if (blend < 0.26f) yield Material.ROOTED_DIRT;
                if (depth == 0 && fine > 0.76f && macro < 0.45f) yield Material.PODZOL;
                yield Material.KEEP;
            }
            case ASPEN_PARKLAND -> {
                if (!topSoil) yield Material.KEEP;
                if (depth == 0 && blend > 0.74f) yield Material.PODZOL;
                if (blend < 0.20f) yield Material.COARSE_DIRT;
                yield Material.KEEP;
            }
            case COASTAL_RAINFOREST, LUSH_RAINFOREST -> {
                if (!topSoil) yield Material.KEEP;
                if (depth == 0 && blend > 0.48f) yield Material.MOSS;
                if (depth == 0 && blend < 0.26f) yield Material.PODZOL;
                if (fine > 0.78f) yield Material.ROOTED_DIRT;
                yield Material.KEEP;
            }
            case MISTY_WOODLAND -> {
                if (!topSoil) yield Material.KEEP;
                if (depth == 0 && blend > 0.56f) yield Material.MOSS;
                if (depth == 0 && blend < 0.34f) yield Material.PODZOL;
                yield Material.KEEP;
            }
            case PINE_FOOTHILLS, LARCH_TAIGA -> {
                if (!topSoil) yield Material.KEEP;
                if (depth == 0 && blend > 0.60f) yield Material.PODZOL;
                if (blend < 0.22f) yield Material.COARSE_DIRT;
                yield Material.KEEP;
            }
            case PEAT_BOG -> {
                if (!topSoil) yield Material.KEEP;
                if (blend > 0.58f) yield Material.PEAT;
                if (depth == 0 && blend < 0.34f) yield Material.MOSS;
                if (fine > 0.74f && y <= waterY + 4) yield Material.MUD;
                yield Material.KEEP;
            }
            case ESTUARY_MARSH -> {
                if (!topSoil) yield Material.KEEP;
                if (y <= waterY + 3 && blend > 0.50f) yield Material.MUD;
                if (blend < 0.28f) yield Material.SILT;
                yield Material.KEEP;
            }
            case FEN_MEADOW -> {
                if (!topSoil) yield Material.KEEP;
                if (depth == 0 && blend > 0.66f) yield Material.MOSS;
                if (y <= waterY + 3 && blend < 0.26f) yield Material.SILT;
                yield Material.KEEP;
            }
            case CANYON_OASIS -> {
                if (base == Base.SAND && depth == 0 && blend > 0.45f) yield Material.MOSS;
                if (topSoil && depth == 0 && blend > 0.62f) yield Material.MOSS;
                yield Material.KEEP;
            }
            case COASTAL_PINE_DUNES -> {
                if (!topSoil && base != Base.SAND) yield Material.KEEP;
                if (blend > 0.56f && y <= waterY + 14) yield depth == 0 ? Material.SAND : Material.SANDSTONE;
                if (topSoil && blend < 0.28f) yield Material.COARSE_DIRT;
                yield Material.KEEP;
            }
            case ROCKY_TIDEPOOLS -> {
                if (y <= waterY + 5) {
                    if (blend > 0.64f) yield Material.TUFF;
                    if (blend < 0.26f) yield Material.GRAVEL;
                    if (fine > 0.84f && column.carbonate() > 0.45f) yield Material.CALCITE;
                    yield Material.EXPOSED_STONE;
                }
                if (topSoil && blend > 0.68f) yield Material.GRAVEL;
                yield Material.KEEP;
            }
            case MEDITERRANEAN_CHAPARRAL -> {
                if (!topSoil) yield Material.KEEP;
                if (blend > 0.64f) yield Material.COARSE_DIRT;
                if (blend < 0.24f) yield Material.PACKED_MUD;
                if (depth == 0 && fine > 0.84f) yield Material.WEATHERED_LIMESTONE;
                yield Material.KEEP;
            }
            case CYPRESS_HILLS -> {
                if (!topSoil) yield Material.KEEP;
                if (blend > 0.74f) yield Material.COARSE_DIRT;
                if (depth == 0 && fine > 0.86f) yield Material.WEATHERED_LIMESTONE;
                yield Material.KEEP;
            }
            case SEMIARID_STEPPE, HIGHLAND_STEPPE_PLATEAU, DRY_SCRUBLAND -> {
                if (!topSoil) yield Material.KEEP;
                if (blend > 0.66f) yield Material.COARSE_DIRT;
                if (blend < 0.22f) yield Material.PACKED_MUD;
                yield Material.KEEP;
            }
            case BLOOMING_DESERT -> {
                if (base == Base.SAND && depth == 0) {
                    if (blend > 0.74f) yield Material.COARSE_DIRT;
                    if (blend < 0.20f) yield Material.RED_SAND;
                    if (fine > 0.86f) yield Material.PACKED_MUD;
                }
                if (topSoil && blend > 0.56f) yield Material.SAND;
                yield Material.KEEP;
            }
            case PAINTED_MESA -> {
                if (depth == 0) {
                    if (slope > 0.22f || blend > 0.50f) yield (y & 3) == 0 ? Material.RED_SANDSTONE : Material.TERRACOTTA;
                    if (blend < 0.34f) yield Material.RED_SAND;
                    if (topSoil && fine > 0.68f) yield Material.COARSE_DIRT;
                    yield base == Base.SAND ? Material.RED_SAND : Material.KEEP;
                }
                if (depth == 1 && (base == Base.SOIL || base == Base.SAND || base == Base.GRASS)) yield Material.RED_SANDSTONE;
                yield Material.KEEP;
            }
            case KARST_TABLELAND, LIMESTONE_HILLS -> {
                if (!topSoil) yield Material.KEEP;
                if (depth == 0 && blend > 0.68f) yield fine > 0.76f ? Material.CALCITE : Material.WEATHERED_LIMESTONE;
                if (blend < 0.20f) yield Material.COARSE_DIRT;
                yield Material.KEEP;
            }
            case GORGE_SLOPES -> {
                if (!topSoil) yield Material.KEEP;
                if (blend > 0.58f) yield temperature > 0.25f ? Material.SANDSTONE : Material.EXPOSED_STONE;
                if (blend < 0.34f) yield Material.GRAVEL;
                yield Material.KEEP;
            }
            case SUBALPINE_HEATH -> {
                if (!topSoil) yield Material.KEEP;
                if (depth == 0 && blend > 0.66f) yield Material.PODZOL;
                if (blend < 0.28f) yield Material.COARSE_DIRT;
                if (depth == 0 && fine > 0.85f) yield Material.TUFF;
                yield Material.KEEP;
            }
            case GLACIAL_TUNDRA -> {
                if (!topSoil) yield Material.KEEP;
                if (blend > 0.60f) yield Material.GRAVEL;
                if (blend < 0.28f) yield Material.COARSE_DIRT;
                if (depth == 0 && fine > 0.84f) yield Material.TUFF;
                yield Material.KEEP;
            }
            case MIXED_WOODLAND -> {
                if (!topSoil) yield Material.KEEP;
                if (depth == 0 && blend > 0.72f) yield Material.PODZOL;
                if (blend < 0.18f) yield Material.COARSE_DIRT;
                if (depth == 0 && fine > 0.84f && macro > 0.50f && moisture > 0.25f) yield Material.MOSS;
                yield Material.KEEP;
            }
            case BIRCH_UPLANDS -> {
                if (!topSoil) yield Material.KEEP;
                if (blend > 0.76f) yield Material.COARSE_DIRT;
                if (depth == 0 && fine > 0.84f && macro < 0.35f) yield Material.PODZOL;
                yield Material.KEEP;
            }
            case FLOODPLAIN_WOODLAND -> {
                if (!topSoil) yield Material.KEEP;
                if (y <= waterY + 5 && blend > 0.66f) yield Material.SILT;
                if (depth == 0 && blend > 0.70f) yield Material.MOSS;
                if (blend < 0.20f) yield Material.ROOTED_DIRT;
                yield Material.KEEP;
            }
            case VALLEY_MEADOW -> {
                if (!topSoil) yield Material.KEEP;
                if (y <= waterY + 4 && blend > 0.78f) yield Material.SILT;
                if (blend < 0.16f && fine < 0.30f) yield Material.COARSE_DIRT;
                yield Material.KEEP;
            }
            case WARM_MEADOW -> {
                if (!topSoil) yield Material.KEEP;
                if (blend > 0.76f) yield Material.COARSE_DIRT;
                if (depth == 0 && blend < 0.14f && fine < 0.30f) yield Material.PACKED_MUD;
                yield Material.KEEP;
            }
            case WILDFLOWER_MEADOW -> {
                if (!topSoil) yield Material.KEEP;
                if (blend < 0.15f && fine < 0.28f) yield Material.COARSE_DIRT;
                if (depth == 0 && blend > 0.80f && moisture > 0.25f) yield Material.MOSS;
                yield Material.KEEP;
            }
            case ALPINE_MEADOW -> {
                if (!topSoil) yield Material.KEEP;
                if (slope > 0.16f && blend > 0.64f) yield Material.GRAVEL;
                if (depth == 0 && blend > 0.78f) {
                    yield column.carbonate() > 0.55f ? Material.WEATHERED_LIMESTONE : Material.TUFF;
                }
                if (blend < 0.18f) yield Material.COARSE_DIRT;
                yield Material.KEEP;
            }
            case GOLDEN_SAVANNA -> {
                if (!topSoil) yield Material.KEEP;
                if (blend > 0.70f) yield Material.COARSE_DIRT;
                if (blend < 0.20f) yield Material.PACKED_MUD;
                yield Material.KEEP;
            }
            case COASTAL_HEATH -> {
                if (!topSoil) yield Material.KEEP;
                if (blend > 0.70f) yield Material.COARSE_DIRT;
                if (depth == 0 && blend < 0.22f) yield Material.GRAVEL;
                if (depth == 0 && y <= waterY + 10 && fine > 0.84f) yield Material.SAND;
                yield Material.KEEP;
            }
            case MONSOON_FOREST -> {
                if (!topSoil) yield Material.KEEP;
                if (depth == 0 && blend > 0.58f) yield Material.MOSS;
                if (blend < 0.24f) yield Material.ROOTED_DIRT;
                if (depth == 0 && macro < 0.35f && fine > 0.76f) yield Material.PODZOL;
                yield Material.KEEP;
            }
            case TROPICAL_WOODLAND -> {
                if (!topSoil) yield Material.KEEP;
                if (depth == 0 && blend > 0.66f) yield Material.MOSS;
                if (blend < 0.22f) yield Material.COARSE_DIRT;
                if (fine > 0.82f && macro < 0.40f) yield Material.ROOTED_DIRT;
                yield Material.KEEP;
            }
            case SNOWY_PINE_WOODS -> {
                if (!topSoil) yield Material.KEEP;
                if (depth == 0 && blend > 0.64f) yield Material.PODZOL;
                if (blend < 0.22f) yield Material.COARSE_DIRT;
                yield Material.KEEP;
            }
            case REED_MARSH -> {
                if (!topSoil) yield Material.KEEP;
                if (y <= waterY + 3 && blend > 0.54f) yield Material.MUD;
                if (blend < 0.26f) yield Material.PEAT;
                if (depth == 0 && fine > 0.80f) yield Material.MOSS;
                yield Material.KEEP;
            }
            case CLOVER_PRAIRIE -> {
                if (!topSoil) yield Material.KEEP;
                if (blend < 0.14f && fine < 0.32f) yield Material.COARSE_DIRT;
                if (depth == 0 && blend > 0.84f) yield Material.ROOTED_DIRT;
                yield Material.KEEP;
            }
            case ROCKY_UPLANDS -> {
                if (!topSoil) yield Material.KEEP;
                if (blend > 0.62f) yield Material.GRAVEL;
                if (depth == 0 && fine > 0.80f) yield Material.EXPOSED_STONE;
                if (blend < 0.22f) yield Material.COARSE_DIRT;
                yield Material.KEEP;
            }
            case SNOWY_CLEARING -> {
                if (!topSoil) yield Material.KEEP;
                if (blend > 0.74f) yield Material.COARSE_DIRT;
                if (depth == 0 && blend < 0.18f) yield Material.GRAVEL;
                yield Material.KEEP;
            }
            default -> Material.KEEP;
        };
    }

    private SurfaceMaterials() { }
}
