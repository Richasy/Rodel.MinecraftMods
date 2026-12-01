package dev.richasy.terravista.terrain.landscape;

public record NaturalColumn(float rawHeight, float waterDistance, float relief, float carbonate,
                            float wetness, boolean volcanic, float tubeDistanceSquared,
                            float tubeHeight, float mouthWeight, float roomDistanceSquared, float roomHeight,
                            float localRelief, float terrainPosition, float groundSlope, float bankProcess, float mountainExposure,
                            CaveGallery.Section passage, CaveGallery.Section joiningPassage,
                            CaveGallery.DeepSection deepPassage, float deepCaveBias,
                            GeologicalWonders.Kind wonderKind, float wonderIntensity, float wonderWaterLevel,
                            boolean wonderCliff, boolean wonderTerraceRim, boolean wonderCenoteRim) {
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
        return result;
    }
}
