package dev.richasy.terravista.terrain.landscape;

public record NaturalColumn(float rawHeight, float waterDistance, float relief, float carbonate,
                            float wetness, boolean volcanic, float tubeDistanceSquared,
                            float tubeHeight, float mouthWeight, float roomDistanceSquared, float roomHeight,
                            float localRelief, float terrainPosition, float groundSlope, float bankProcess, float mountainExposure,
                            CaveGallery.Section passage, CaveGallery.Section joiningPassage,
                            CaveGallery.DeepSection deepPassage, float deepCaveBias,
                            GeologicalWonders.Kind wonderKind, float wonderIntensity, float wonderWaterLevel,
                            boolean wonderCliff, boolean wonderTerraceRim, boolean wonderCenoteRim,
                            float tablelandTop, float tablelandCliff, float coastalCliff,
                            float valleyTerrace, float gorgeWall, float continentality, float rainShadow) {
    public NaturalColumn(float rawHeight, float waterDistance, float relief, float carbonate,
                         float wetness, boolean volcanic, float tubeDistanceSquared,
                         float tubeHeight, float mouthWeight, float roomDistanceSquared, float roomHeight,
                         float localRelief, float terrainPosition, float groundSlope, float bankProcess, float mountainExposure,
                         CaveGallery.Section passage, CaveGallery.Section joiningPassage,
                         CaveGallery.DeepSection deepPassage, float deepCaveBias,
                         GeologicalWonders.Kind wonderKind, float wonderIntensity, float wonderWaterLevel,
                         boolean wonderCliff, boolean wonderTerraceRim, boolean wonderCenoteRim) {
        this(rawHeight, waterDistance, relief, carbonate, wetness, volcanic, tubeDistanceSquared,
                tubeHeight, mouthWeight, roomDistanceSquared, roomHeight, localRelief, terrainPosition,
                groundSlope, bankProcess, mountainExposure, passage, joiningPassage, deepPassage, deepCaveBias,
                wonderKind, wonderIntensity, wonderWaterLevel, wonderCliff, wonderTerraceRim, wonderCenoteRim,
                0, 0, 0, 0, 0, 0.5f, 0);
    }
    public NaturalColumn(float rawHeight, float waterDistance, float relief, float carbonate,
                         float wetness, boolean volcanic, float tubeDistanceSquared,
                         float tubeHeight, float mouthWeight, float roomDistanceSquared, float roomHeight,
                         float localRelief, float terrainPosition, float groundSlope, float bankProcess, float mountainExposure,
                         CaveGallery.Section passage, CaveGallery.Section joiningPassage,
                         CaveGallery.DeepSection deepPassage, float deepCaveBias) {
        this(rawHeight, waterDistance, relief, carbonate, wetness, volcanic, tubeDistanceSquared,
                tubeHeight, mouthWeight, roomDistanceSquared, roomHeight, localRelief, terrainPosition,
                groundSlope, bankProcess, mountainExposure, passage, joiningPassage, deepPassage, deepCaveBias,
                GeologicalWonders.Kind.NONE, 0, Float.NaN, false, false, false);
    }

    public NaturalColumn(float rawHeight, float waterDistance, float relief, float carbonate,
                         float wetness, boolean volcanic, float tubeDistanceSquared, float tubeHeight,
                         float mouthWeight, float roomDistanceSquared, float roomHeight,
                         float localRelief, float terrainPosition, float groundSlope, float bankProcess, float mountainExposure,
                         CaveGallery.Section passage, CaveGallery.Section joiningPassage) {
        this(rawHeight, waterDistance, relief, carbonate, wetness, volcanic, tubeDistanceSquared, tubeHeight,
                mouthWeight, roomDistanceSquared, roomHeight, localRelief, terrainPosition, groundSlope, bankProcess,
                mountainExposure, passage, joiningPassage, null, 0);
    }

    public NaturalColumn(float rawHeight, float waterDistance, float relief, float carbonate,
                         float wetness, boolean volcanic, float tubeDistanceSquared, float tubeHeight,
                         float mouthWeight, float roomDistanceSquared, float roomHeight,
                         float localRelief, float terrainPosition, float groundSlope, float bankProcess,
                         CaveGallery.Section passage, CaveGallery.Section joiningPassage) {
        this(rawHeight, waterDistance, relief, carbonate, wetness, volcanic, tubeDistanceSquared, tubeHeight,
                mouthWeight, roomDistanceSquared, roomHeight, localRelief, terrainPosition, groundSlope, bankProcess,
                0, passage, joiningPassage, null, 0);
    }

    public NaturalColumn(float rawHeight, float waterDistance, float relief, float carbonate,
                         float wetness, boolean volcanic, float tubeDistanceSquared, float tubeHeight,
                         float mouthWeight, float roomDistanceSquared, float roomHeight,
                         float localRelief, float terrainPosition, float groundSlope, float bankProcess) {
        this(rawHeight, waterDistance, relief, carbonate, wetness, volcanic, tubeDistanceSquared,
                tubeHeight, mouthWeight, roomDistanceSquared, roomHeight, localRelief, terrainPosition, groundSlope, bankProcess, 0, null, null);
    }
    public NaturalColumn(float rawHeight, float waterDistance, float relief, float carbonate,
                         float wetness, boolean volcanic, float tubeDistanceSquared, float tubeHeight,
                         float mouthWeight, float roomDistanceSquared, float roomHeight,
                         float localRelief, float terrainPosition) {
        this(rawHeight, waterDistance, relief, carbonate, wetness, volcanic, tubeDistanceSquared,
                tubeHeight, mouthWeight, roomDistanceSquared, roomHeight, localRelief, terrainPosition, -1, 0);
    }

    public NaturalColumn(float rawHeight, float waterDistance, float relief, float carbonate,
                         float wetness, boolean volcanic, float tubeDistanceSquared, float tubeHeight,
                         float mouthWeight, float roomDistanceSquared, float roomHeight) {
        this(rawHeight, waterDistance, relief, carbonate, wetness, volcanic, tubeDistanceSquared,
                tubeHeight, mouthWeight, roomDistanceSquared, roomHeight, 0, 0);
    }
    public float roofDepth() {
        return 16 + 8 * wetness + 4 * carbonate;
    }

    public float portalDensity(int y, int actualSurfaceY) {
        if (passage != null) {
            float shift = actualSurfaceY - rawHeight;
            float first = passage.air(y, actualSurfaceY, shift);
            return joiningPassage == null ? first : Math.min(first, joiningPassage.air(y, actualSurfaceY, shift));
        }
        float tubeY = tubeHeight + (actualSurfaceY - rawHeight) * mouthWeight;
        float tubeVertical = (y - tubeY) / 3.25f;
        float roomVertical = (y - roomHeight) / (8 + 3 * carbonate);
        return Math.min(1, Math.min(tubeDistanceSquared + tubeVertical * tubeVertical - 1,
                roomDistanceSquared + roomVertical * roomVertical - 1));
    }

    public float seal(float originalDensity, int y, int actualSurfaceY) {
        return seal(originalDensity, y, actualSurfaceY, -64);
    }

    public float seal(float originalDensity, int y, int actualSurfaceY, int minY) {
        return seal(originalDensity, 0, y, 0, actualSurfaceY, 63, minY, false);
    }

    public float seal(float originalDensity, int x, int y, int z, int actualSurfaceY, int waterY, int minY, boolean sculpt3d) {
        // Never modify density inside the bedrock floor slide so deep cave bias cannot breach Y=minY.
        if (y <= minY + 6) {
            return originalDensity;
        }
        float clearance = actualSurfaceY - y;
        float shell = Math.min(0.5f, Math.min(clearance, roofDepth() - clearance) / 6);
        if (passage != null) {
            float shift = actualSurfaceY - rawHeight;
            shell = Math.max(shell, passage.bench(y, shift));
            if (joiningPassage != null) shell = Math.max(shell, joiningPassage.bench(y, shift));
        }
        if (deepPassage != null) {
            shell = Math.max(shell, deepPassage.bench(y));
        }
        float adjusted = originalDensity;
        if (deepCaveBias > 0 && clearance > roofDepth() + 6 && y <= 18) {
            float floorFade = Math.clamp((y - (minY + 12)) / 10f, 0, 1);
            float depthFactor = Math.clamp((18 - y) / 16f, 0, 1)
                    * Math.clamp((clearance - roofDepth() - 6) / 10f, 0, 1)
                    * floorFade;
            adjusted -= deepCaveBias * depthFactor;
        }
        float result = Math.min(Math.max(adjusted, shell), portalDensity(y, actualSurfaceY));
        if (deepPassage != null) {
            result = Math.min(result, deepPassage.air(y, actualSurfaceY));
        }
        // Bounded 3D differential-weathering cliff relief on steep tableland escarpments, coastal cliffs,
        // incised river gorges and exposed mountain rock ribs. Strictly below surface crest and above water
        // so heightmaps, shorelines, trees and structures remain completely intact.
        if (sculpt3d && passage == null && joiningPassage == null && deepPassage == null
                && tubeDistanceSquared > 2.2f && roomDistanceSquared > 2.2f
                && waterDistance > 8f && y > waterY + 3 && y < actualSurfaceY - 3) {
            float cliff = Math.max(Math.max(tablelandCliff, coastalCliff),
                    Math.max(gorgeWall, Math.max(0f, (mountainExposure - 0.54f) * 1.4f)));
            if (cliff > 0.22f) {
                float depthBelowTop = actualSurfaceY - y;
                if (depthBelowTop < 22f && result > -0.35f && result < 0.35f) {
                    float verticalFade = smooth((depthBelowTop - 3f) / 4f)
                            * (1f - smooth((depthBelowTop - 14f) / 8f))
                            * smooth((y - (waterY + 3)) / 4f);
                    float bedding = cliffBeddingRelief(x, y, z, tablelandCliff > 0.25f);
                    result += bedding * cliff * verticalFade * 0.11f;
                }
            }
        }
        return result;
    }

    private static float cliffBeddingRelief(int x, int y, int z, boolean horizontalStrata) {
        float dip = horizontalStrata ? (x * 0.012f - z * 0.009f) : (x * 0.055f + z * 0.042f);
        float wave = (float) (Math.sin(x * 0.065 + z * 0.051) * 1.4 + Math.cos(x * 0.031 - z * 0.073) * 0.9);
        float bedCoord = (y + dip + wave) * 0.62f;
        float strataWave = (float) Math.sin(bedCoord) * 0.65f + (float) Math.sin(bedCoord * 2.13f + 1.1f) * 0.35f;
        float lateral = (float) (Math.sin(x * 0.14 - z * 0.11 + y * 0.09) * 0.5
                + Math.cos(x * 0.08 + z * 0.16 - y * 0.05) * 0.5);
        return Math.clamp(strataWave * 0.72f + lateral * 0.28f - 0.12f, -1f, 1f);
    }

    private static float smooth(float t) {
        t = Math.clamp(t, 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
