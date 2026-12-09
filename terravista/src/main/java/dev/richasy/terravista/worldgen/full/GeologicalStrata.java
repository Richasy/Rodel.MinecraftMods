package dev.richasy.terravista.worldgen.full;

import dev.richasy.terravista.terrain.landscape.GeologicalWonders;
import dev.richasy.terravista.terrain.landscape.IslandRelief;
import dev.richasy.terravista.terrain.landscape.NaturalColumn;
import dev.richasy.terravista.worldgen.nature.NaturalBlocks;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Non-periodic, domain-warped geological rock bedding with regional dip/strike, micro-fault
 * offsets, columnar basalt joints and wonder-specific lithologies. Zero allocations per block.
 */
final class GeologicalStrata {
    private GeologicalStrata() {}

    enum Rock {
        STONE, GRANITE, DIORITE, ANDESITE, TUFF, CALCITE, DEEPSLATE,
        LIMESTONE, WEATHERED_LIMESTONE, SAND, SANDSTONE, SMOOTH_SANDSTONE,
        RED_SANDSTONE, SMOOTH_RED_SANDSTONE, TERRACOTTA, PACKED_MUD,
        ORANGE_TERRACOTTA, RED_TERRACOTTA, YELLOW_TERRACOTTA, BROWN_TERRACOTTA, WHITE_TERRACOTTA,
        GRAVEL, COBBLESTONE, MOSSY_COBBLESTONE, MOSS_BLOCK,
        BASALT, SMOOTH_BASALT, BLACKSTONE
    }

    static BlockState islandV6(IslandRelief.Skin skin, int x, int y, int z, int depthY, int waterY) {
        return toState(islandV6Rock(skin, IslandRelief.Kind.LEGACY, 0.5f, x, y, z, depthY, waterY));
    }

    static BlockState islandV6(IslandRelief.Skin skin, IslandRelief.Kind kind, float exposure,
                               int x, int y, int z, int depthY, int waterY) {
        return toState(islandV6Rock(skin, kind, exposure, x, y, z, depthY, waterY));
    }

    static Rock islandV6Rock(IslandRelief.Skin skin, int x, int y, int z, int depthY, int waterY) {
        return islandV6Rock(skin, IslandRelief.Kind.LEGACY, 0.5f, x, y, z, depthY, waterY);
    }

    static Rock islandV6Rock(IslandRelief.Skin skin, IslandRelief.Kind kind, float exposure,
                             int x, int y, int z, int depthY, int waterY) {
        if (skin == IslandRelief.Skin.ORDINARY) return null;
        if (skin == IslandRelief.Skin.SAND) {
            return islandV6BeachRock(kind, exposure, x, y, z, depthY, waterY);
        }
        float horizon = warpedHorizon(x, y, z, 1.0f);
        int bed = (int) Math.floor(horizon / 3.3f);
        int thickBed = bed >> 1;
        int h = hash(bed, 17);
        int hThick = hash(thickBed, 31);
        float micro = val2(x / 6.5f, z / 6.5f, 43);

        return switch (skin) {
            case CLIFF -> {
                // Wave-cut splash zone near waterline with cobble, gravel and dark wet rock.
                if (y <= waterY + 3 && depthY <= 1 && micro > 0.30f) {
                    yield micro > 0.52f ? Rock.GRAVEL : Rock.COBBLESTONE;
                }
                int pick = h & 31;
                if (pick == 0 || pick == 13) yield Rock.CALCITE;
                if ((hThick & 7) == 2 || pick == 5 || pick == 19) yield Rock.WEATHERED_LIMESTONE;
                if ((hThick & 7) == 5 && depthY >= 1) yield Rock.LIMESTONE;
                if ((hThick & 7) == 3 || pick == 9 || pick == 24) yield Rock.ANDESITE;
                if (pick == 27 && micro > 0.1f) yield Rock.DIORITE;
                yield Rock.STONE;
            }
            case KARST_WALL -> {
                int pick = h & 31;
                if (pick == 3 || pick == 18) yield Rock.CALCITE;
                if (y <= waterY + 18 && depthY <= 1 && micro > 0.42f) {
                    yield Rock.MOSSY_COBBLESTONE;
                }
                if ((hThick & 3) == 1) yield Rock.WEATHERED_LIMESTONE;
                yield depthY > 0 ? Rock.LIMESTONE : Rock.WEATHERED_LIMESTONE;
            }
            case VOLCANIC_ROCK -> {
                // Vertical hexagonal-like columnar basalt joints inspired by Icelandic sea cliffs.
                int col = basaltColumn(x, z);
                if (y <= waterY + 2 && depthY <= 1 && micro > 0.25f) {
                    yield micro > 0.55f ? Rock.BLACKSTONE : Rock.BASALT;
                }
                if ((col & 3) == 0 && (h & 7) < 5) yield Rock.BASALT;
                if ((col & 3) == 1 && (hThick & 3) != 0) yield Rock.SMOOTH_BASALT;
                if ((hThick & 7) == 4 && depthY >= 1) yield Rock.DEEPSLATE;
                if ((h & 15) == 11) yield Rock.BLACKSTONE;
                yield depthY > 1 ? Rock.TUFF : Rock.ANDESITE;
            }
            default -> null;
        };
    }

    /**
     * Geomorphological coastal beach sediment zoning: keeps sheltered bays and upper berms golden sand
     * while placing natural gravel/shingle along exposed windward shores, rocky-island headlands, and
     * wave-washed waterline swash rims.
     */
    private static Rock islandV6BeachRock(IslandRelief.Kind kind, float exposure,
                                          int x, int y, int z, int depthY, int waterY) {
        float exp = Math.clamp(exposure, 0f, 1f);
        float windward = exp * exp;
        float wx = x + 7.5f * val2(x / 24f, z / 24f, 71);
        float wz = z + 7.5f * val2(x / 24f, z / 24f, 73);
        float macro = val2(wx / 32f, wz / 32f, 79);
        float meso = val2(wx / 12f, wz / 12f, 83);
        float micro = val2(x / 5.0f, z / 5.0f, 89);
        float gravelField = macro * 0.62f + meso * 0.28f + micro * 0.10f;

        float threshold = switch (kind) {
            case SAND_KEY -> 0.50f - 0.24f * windward;
            case SEA_CLIFF, RIFT_SHIELD -> 0.42f - 0.36f * windward;
            default -> 0.46f - 0.34f * windward;
        };
        // Wave-washed foreshore gathers a natural pebble rim, while dry upper beach berms stay sandy.
        if (y <= waterY + 1) threshold -= 0.09f;
        else if (y >= waterY + 4) threshold += 0.06f;

        // Organic feathered shingle-to-sand edge avoids razor-straight material seams on coastal beaches.
        float edge = gravelField - threshold;
        float pebble = val2(x / 2.2f, z / 2.2f, 97);
        boolean isGravel = edge > 0.035f || (edge > -0.040f && edge + pebble * 0.055f > 0f);
        if (isGravel) {
            if (depthY <= 1) return Rock.GRAVEL;
            if (depthY == 2 && edge > 0.18f) return Rock.GRAVEL;
            if (kind == IslandRelief.Kind.RIFT_SHIELD) return Rock.TUFF;
            return micro > 0.15f ? Rock.ANDESITE : Rock.STONE;
        }
        return depthY >= 2 ? Rock.SANDSTONE : Rock.SAND;
    }

    static BlockState continental(NaturalColumn col, int x, int y, int z, int depthY, int waterY,
                                  float temperature, float moisture) {
        return toState(continentalRock(col, x, y, z, depthY, waterY, temperature, moisture));
    }

    static Rock continentalRock(NaturalColumn col, int x, int y, int z, int depthY, int waterY,
                                float temperature, float moisture) {
        var wonder = col.wonderKind();
        if (wonder != GeologicalWonders.Kind.NONE && col.wonderIntensity() > 0.14f) {
            return wonderStrata(wonder, col, x, y, z, depthY, waterY, temperature, moisture);
        }
        // Flat-lying horizontal bedding on regional tableland escarpments (climate & carbonate driven).
        if (col.tablelandCliff() > 0.20f && depthY >= 0 && depthY <= 26 && !col.volcanic()) {
            float horizon = warpedHorizon(x, y, z, 0.20f);
            int bed = (int) Math.floor(horizon / 3.2f);
            int h = hash(bed, 173);
            int hThick = hash(bed >> 1, 179);
            int pick = h & 31;
            if (temperature > 0.26f && moisture < 0.08f) {
                if (pick == 3 || pick == 19) return Rock.WHITE_TERRACOTTA;
                if (pick == 11) return Rock.YELLOW_TERRACOTTA;
                return switch (hThick & 7) {
                    case 0, 5 -> Rock.TERRACOTTA;
                    case 1 -> Rock.ORANGE_TERRACOTTA;
                    case 2 -> Rock.RED_SANDSTONE;
                    case 3 -> Rock.BROWN_TERRACOTTA;
                    case 4 -> Rock.RED_TERRACOTTA;
                    case 6 -> Rock.SMOOTH_RED_SANDSTONE;
                    default -> Rock.YELLOW_TERRACOTTA;
                };
            }
            if (col.carbonate() > 0.52f) {
                if (pick == 4 || pick == 22) return Rock.CALCITE;
                if ((hThick & 3) == 1) return Rock.WEATHERED_LIMESTONE;
                if ((hThick & 3) == 2 && depthY >= 1) return Rock.LIMESTONE;
                return (hThick & 7) == 6 ? Rock.ANDESITE : Rock.STONE;
            }
            if (temperature < -0.25f) {
                if ((hThick & 7) == 1 || (hThick & 7) == 4) return Rock.SMOOTH_BASALT;
                if ((hThick & 7) == 2) return Rock.TUFF;
                if (pick == 9 || pick == 23) return Rock.DEEPSLATE;
                return Rock.ANDESITE;
            }
            if ((hThick & 7) == 1 || (hThick & 7) == 5) return Rock.SANDSTONE;
            if ((hThick & 7) == 2) return Rock.WEATHERED_LIMESTONE;
            if ((hThick & 7) == 6) return Rock.ANDESITE;
            return Rock.STONE;
        }
        // Exposed rock faces on incised G-type river gorges and wave-cut continental coastal cliffs.
        if ((col.gorgeWall() > 0.28f || col.coastalCliff() > 0.30f) && depthY >= 0 && depthY <= 22 && !col.volcanic()) {
            boolean coastal = col.coastalCliff() > col.gorgeWall();
            float horizon = warpedHorizon(x, y, z, coastal ? 0.55f : 0.26f);
            int bed = (int) Math.floor(horizon / 3.3f);
            int h = hash(bed, 191);
            int hThick = hash(bed >> 1, 197);
            int pick = h & 31;
            if (coastal && y <= waterY + 2 && depthY <= 1) {
                float micro = val2(x / 6f, z / 6f, 199);
                if (micro > 0.20f) return micro > 0.56f ? Rock.GRAVEL : Rock.COBBLESTONE;
            }
            if (!coastal && temperature > 0.32f && moisture < 0.05f) {
                if (pick == 2 || pick == 17) return Rock.WHITE_TERRACOTTA;
                return switch (hThick & 7) {
                    case 0, 4 -> Rock.TERRACOTTA;
                    case 1 -> Rock.ORANGE_TERRACOTTA;
                    case 2 -> Rock.RED_SANDSTONE;
                    case 3 -> Rock.BROWN_TERRACOTTA;
                    case 5 -> Rock.RED_TERRACOTTA;
                    case 6 -> Rock.SMOOTH_RED_SANDSTONE;
                    default -> Rock.SANDSTONE;
                };
            }
            if (col.carbonate() > 0.56f) {
                if (pick == 5) return Rock.CALCITE;
                if ((hThick & 3) == 1) return Rock.WEATHERED_LIMESTONE;
                if ((hThick & 3) == 2 && depthY >= 1) return Rock.LIMESTONE;
                return Rock.STONE;
            }
            if ((hThick & 7) == 1 || (hThick & 7) == 5) return Rock.ANDESITE;
            if ((hThick & 7) == 2 && depthY >= 1) return Rock.TUFF;
            if (pick == 14) return Rock.DIORITE;
            return Rock.STONE;
        }
        // Subtle non-periodic tilted sedimentary/metamorphic strata on steep exposed mountain faces.
        if (col.mountainExposure() > 0.44f && depthY >= 0 && depthY <= 18 && !col.volcanic()) {
            float horizon = warpedHorizon(x, y, z, 1.0f);
            int bed = (int) Math.floor(horizon / 3.8f);
            int h = hash(bed, 53);
            int hThick = hash(bed >> 1, 71);
            int pick = h & 31;
            if (col.carbonate() > 0.62f) {
                if (pick == 4) return Rock.CALCITE;
                if ((hThick & 3) == 0) return Rock.WEATHERED_LIMESTONE;
                if ((hThick & 3) == 2 && depthY >= 1) return Rock.LIMESTONE;
                return Rock.STONE;
            }
            if ((hThick & 7) == 1 || pick == 7) return Rock.ANDESITE;
            if ((hThick & 7) == 5 && depthY >= 1) return Rock.TUFF;
            if (pick == 15 || pick == 29) return Rock.DIORITE;
            return Rock.STONE;
        }
        return null;
    }

    private static Rock wonderStrata(GeologicalWonders.Kind wonder, NaturalColumn col,
                                     int x, int y, int z, int depthY, int waterY,
                                     float temperature, float moisture) {
        switch (wonder) {
            case SANDSTONE_PILLARS -> {
                // Keep natural mossy/grassy crowns on flat pillar tops; expose dramatic warm quartzite strata on vertical faces.
                boolean insideGate = col.deepPassage() != null && depthY > 2;
                if (!col.wonderCliff() && !insideGate && depthY <= 2) return null;
                float horizon = warpedHorizon(x, y, z, 0.35f);
                int bed = (int) Math.floor(horizon / 3.2f);
                int h = hash(bed, 83);
                int hThick = hash(bed >> 1, 89);
                int pick = h & 31;
                if (pick == 2 || pick == 17) return Rock.CALCITE;
                if ((hThick & 7) == 1 || (hThick & 7) == 4) return Rock.SMOOTH_SANDSTONE;
                if ((hThick & 7) == 2 || pick == 9) return Rock.SANDSTONE;
                if ((hThick & 7) == 5) return Rock.WEATHERED_LIMESTONE;
                if (pick == 13 || pick == 24) return Rock.PACKED_MUD;
                if ((hThick & 7) == 6) return Rock.ANDESITE;
                return Rock.STONE;
            }
            case TEPUI_MESA -> {
                // Preserve natural mossy/meadow summit plateau surface; paint bold flat-lying Roraima strata on the escarpment.
                if (!col.wonderCliff() && depthY <= 2) return null;
                float horizon = warpedHorizon(x, y, z, 0.18f); // Precambrian flat-lying beds
                int bed = (int) Math.floor(horizon / 3.4f);
                int h = hash(bed, 97);
                int hThick = hash(bed >> 1, 101);
                int pick = h & 31;
                boolean warm = temperature > 0.25f || moisture < 0.05f;
                if (warm) {
                    if (pick == 3 || pick == 19) return Rock.RED_SANDSTONE;
                    if ((hThick & 7) == 1 || (hThick & 7) == 5) return Rock.TERRACOTTA;
                    if ((hThick & 7) == 2) return Rock.SMOOTH_RED_SANDSTONE;
                    if ((hThick & 7) == 4) return Rock.SANDSTONE;
                    if ((hThick & 7) == 6) return Rock.TUFF;
                    return Rock.STONE;
                }
                if (pick == 5) return Rock.CALCITE;
                if ((hThick & 7) == 1 || (hThick & 7) == 4) return Rock.WEATHERED_LIMESTONE;
                if ((hThick & 7) == 2) return Rock.SANDSTONE;
                if ((hThick & 7) == 5) return Rock.DIORITE;
                if ((hThick & 7) == 6) return Rock.TUFF;
                return Rock.STONE;
            }
            case ALPINE_CIRQUE -> {
                if (!col.wonderCliff() && depthY <= 2 && !Float.isFinite(col.wonderWaterLevel())) return null;
                if (Float.isFinite(col.wonderWaterLevel()) && depthY <= 1) {
                    return val2(x / 7f, z / 7f, 109) > 0.15f ? Rock.GRAVEL : Rock.STONE;
                }
                float horizon = warpedHorizon(x, y, z, 1.15f);
                int bed = (int) Math.floor(horizon / 3.6f);
                int h = hash(bed, 113);
                int hThick = hash(bed >> 1, 127);
                int pick = h & 31;
                if (pick == 1 || pick == 14) return Rock.CALCITE;
                if ((hThick & 7) == 1 || (hThick & 7) == 4) return Rock.DIORITE;
                if ((hThick & 7) == 2) return Rock.LIMESTONE;
                if ((hThick & 7) == 5) return Rock.WEATHERED_LIMESTONE;
                if (pick == 9 || pick == 25) return Rock.DEEPSLATE;
                if ((hThick & 7) == 6) return Rock.ANDESITE;
                return Rock.STONE;
            }
            case KARST_CENOTE -> {
                boolean insideVault = col.deepPassage() != null || col.wonderCliff() || col.wonderCenoteRim();
                if (!insideVault && depthY <= 0) return null;
                float micro = val2(x / 6f, z / 6f, 131);
                if (col.wonderCenoteRim() && depthY == 0 && micro > 0.05f) {
                    return micro > 0.42f ? Rock.MOSS_BLOCK : Rock.WEATHERED_LIMESTONE;
                }
                float horizon = warpedHorizon(x, y, z, 0.45f);
                int bed = (int) Math.floor(horizon / 3.0f);
                int h = hash(bed, 137);
                int pick = h & 15;
                if (Float.isFinite(col.wonderWaterLevel()) && Math.abs(y - col.wonderWaterLevel()) <= 1 && micro > -0.1f) {
                    return Rock.CALCITE;
                }
                if (pick == 2 || pick == 11) return Rock.CALCITE;
                if (pick == 6 && micro > 0.25f) return Rock.MOSSY_COBBLESTONE;
                return (bed & 1) == 0 ? Rock.LIMESTONE : Rock.WEATHERED_LIMESTONE;
            }
            case TRAVERTINE_TERRACES -> {
                if (col.wonderIntensity() < 0.30f) return null;
                float micro = val2(x / 5.5f, z / 5.5f, 149);
                // Realistic 3-block-thick surface calcite sinter/travertine crust resting over stratified karst limestone.
                if (depthY <= 3) {
                    if (col.wonderTerraceRim()) {
                        if (micro > -0.35f) return Rock.CALCITE;
                        return micro > -0.65f ? Rock.WEATHERED_LIMESTONE : Rock.DIORITE;
                    }
                    if (Float.isFinite(col.wonderWaterLevel())) {
                        if (micro > 0.20f) return Rock.CALCITE;
                        if (micro > -0.25f) return Rock.SMOOTH_SANDSTONE;
                        return Rock.WEATHERED_LIMESTONE;
                    }
                    if (depthY <= 1) return Rock.WEATHERED_LIMESTONE;
                }
                float horizon = warpedHorizon(x, y, z, 0.35f);
                int bed = (int) Math.floor(horizon / 3.4f);
                int h = hash(bed, 163);
                if ((h & 15) == 3) return Rock.CALCITE;
                return (bed & 1) == 0 ? Rock.LIMESTONE : Rock.WEATHERED_LIMESTONE;
            }
            case INCISED_GORGE -> {
                if (!col.wonderCliff() && depthY <= 2) return null;
                float horizon = warpedHorizon(x, y, z, 0.22f); // bold horizontal canyon wall strata
                int bed = (int) Math.floor(horizon / 3.1f);
                int h = hash(bed, 151);
                int hThick = hash(bed >> 1, 157);
                int pick = h & 31;
                boolean redCanyon = temperature > 0.32f && moisture < 0.1f;
                if (redCanyon) {
                    if (pick == 2 || pick == 18) return Rock.RED_SANDSTONE;
                    if ((hThick & 7) == 1 || (hThick & 7) == 4) return Rock.TERRACOTTA;
                    if ((hThick & 7) == 2) return Rock.SMOOTH_RED_SANDSTONE;
                    if ((hThick & 7) == 5) return Rock.SANDSTONE;
                    return Rock.SMOOTH_SANDSTONE;
                }
                if (pick == 4 || pick == 21) return Rock.CALCITE;
                if ((hThick & 7) == 1 || (hThick & 7) == 5) return Rock.WEATHERED_LIMESTONE;
                if ((hThick & 7) == 2) return Rock.LIMESTONE;
                if ((hThick & 7) == 4) return Rock.ANDESITE;
                if ((hThick & 7) == 6) return Rock.SANDSTONE;
                return Rock.STONE;
            }
            default -> {
                return null;
            }
        }
    }

    private static BlockState toState(Rock rock) {
        if (rock == null) return null;
        return (switch (rock) {
            case STONE -> Blocks.STONE;
            case GRANITE -> Blocks.GRANITE;
            case DIORITE -> Blocks.DIORITE;
            case ANDESITE -> Blocks.ANDESITE;
            case TUFF -> Blocks.TUFF;
            case CALCITE -> Blocks.CALCITE;
            case DEEPSLATE -> Blocks.DEEPSLATE;
            case LIMESTONE -> NaturalBlocks.LIMESTONE;
            case WEATHERED_LIMESTONE -> NaturalBlocks.WEATHERED_LIMESTONE;
            case SAND -> Blocks.SAND;
            case SANDSTONE -> Blocks.SANDSTONE;
            case SMOOTH_SANDSTONE -> Blocks.SMOOTH_SANDSTONE;
            case RED_SANDSTONE -> Blocks.RED_SANDSTONE;
            case SMOOTH_RED_SANDSTONE -> Blocks.SMOOTH_RED_SANDSTONE;
            case TERRACOTTA -> Blocks.TERRACOTTA;
            case ORANGE_TERRACOTTA -> Blocks.DYED_TERRACOTTA.orange();
            case RED_TERRACOTTA -> Blocks.DYED_TERRACOTTA.red();
            case YELLOW_TERRACOTTA -> Blocks.DYED_TERRACOTTA.yellow();
            case BROWN_TERRACOTTA -> Blocks.DYED_TERRACOTTA.brown();
            case WHITE_TERRACOTTA -> Blocks.DYED_TERRACOTTA.white();
            case PACKED_MUD -> Blocks.PACKED_MUD;
            case GRAVEL -> Blocks.GRAVEL;
            case COBBLESTONE -> Blocks.COBBLESTONE;
            case MOSSY_COBBLESTONE -> Blocks.MOSSY_COBBLESTONE;
            case MOSS_BLOCK -> Blocks.MOSS_BLOCK;
            case BASALT -> Blocks.BASALT;
            case SMOOTH_BASALT -> Blocks.SMOOTH_BASALT;
            case BLACKSTONE -> Blocks.BLACKSTONE;
        }).defaultBlockState();
    }

    static float warpedHorizon(int x, int y, int z, float dipScale) {
        // Translation-invariant regional tectonic anticline/syncline undulation (~240-block wavelength)
        // so strata dip smoothly everywhere in the world without distance-from-origin amplification.
        float regionalTilt = 22.0f * dipScale * val2(x / 220f, z / 220f, 11)
                + 11.0f * dipScale * val2((x + 137) / 145f, (z - 89) / 145f, 13);
        float qx = val2(x / 68f, z / 68f, 19);
        float qz = val2(x / 68f, z / 68f, 23);
        float fold = 5.8f * dipScale * val2(x / 52f + 0.55f * qx, z / 52f + 0.55f * qz, 29)
                + 2.0f * val2(x / 19f, z / 19f, 37)
                + 0.65f * val2(x / 7f, z / 7f, 41);
        // Subtle geological fault throws offset strata cleanly across fracture planes.
        float fault = val2(x / 115f + 0.35f * qx, z / 115f - 0.35f * qz, 47);
        float faultThrow = 5.2f * smooth((fault - 0.18f) / 0.09f);
        return y + regionalTilt + fold + faultThrow;
    }

    private static int basaltColumn(int x, int z) {
        // Approximate 2.8-block hexagonal-like Voronoi column ID for vertical basalt joints.
        float u = x / 2.8f, v = z / 2.8f;
        int ix = (int) Math.floor(u), iz = (int) Math.floor(v);
        float best = Float.POSITIVE_INFINITY;
        int bestId = 0;
        for (int oz = -1; oz <= 1; oz++) {
            for (int ox = -1; ox <= 1; ox++) {
                int cx = ix + ox, cz = iz + oz;
                int h = hash2(cx, cz, 61);
                float jx = cx + 0.15f + 0.70f * ((h & 255) / 255f);
                float jz = cz + 0.15f + 0.70f * (((h >>> 8) & 255) / 255f);
                float d = (u - jx) * (u - jx) + (v - jz) * (v - jz);
                if (d < best) {
                    best = d;
                    bestId = h >>> 16;
                }
            }
        }
        return bestId;
    }

    private static float val2(float x, float z, int lane) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        float fx = smooth(x - ix), fz = smooth(z - iz);
        float a = signed(ix, iz, lane), b = signed(ix + 1, iz, lane);
        float c = signed(ix, iz + 1, lane), d = signed(ix + 1, iz + 1, lane);
        return a + (b - a) * fx + (c - a + (a - b - c + d) * fx) * fz;
    }

    private static float signed(int x, int z, int lane) {
        return ((hash2(x, z, lane) >>> 8) / 8388608f) - 1f;
    }

    private static int hash(int v, int lane) {
        int h = v * 0x7feb352d ^ lane * 0x9e3779b9;
        h = (h ^ (h >>> 16)) * 0x7feb352d;
        h = (h ^ (h >>> 15)) * 0x846ca68b;
        return h ^ (h >>> 16);
    }

    private static int hash2(int x, int z, int lane) {
        int h = x * 0x7feb352d ^ z * 0x846ca68b ^ lane * 0x9e3779b9;
        h = (h ^ (h >>> 16)) * 0x7feb352d;
        h = (h ^ (h >>> 15)) * 0x846ca68b;
        return h ^ (h >>> 16);
    }

    private static float smooth(float t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}

