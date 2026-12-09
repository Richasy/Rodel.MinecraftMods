package dev.richasy.terravista.terrain.landscape;

public enum CaveHabitat {
    NONE, LUSH, DRIPSTONE, SULFUR;

    public static CaveHabitat select(NaturalColumn column, float clearance, float temperature,
                                     float surfaceMoisture, float coverage) {
        return select(column, clearance, temperature, surfaceMoisture, coverage, 1);
    }

    public static CaveHabitat select(NaturalColumn column, float clearance, float temperature,
                                     float surfaceMoisture, float coverage, float climateInfluence) {
        return select(column, clearance, temperature, surfaceMoisture, coverage, climateInfluence, true);
    }

    public static CaveHabitat select(NaturalColumn column, float clearance, float temperature,
                                     float surfaceMoisture, float coverage, float climateInfluence,
                                     boolean allowSulfur) {
        if (column == null || coverage <= 0 || clearance < 24) return NONE;
        if (allowSulfur && column.volcanic() && clearance >= 36) return SULFUR;
        float riparian = (float) Math.exp(-column.waterDistance() / 240);
        float moisture = riparian + (column.wetness() - riparian) * climateInfluence;
        float wet = Math.clamp((moisture * 2 + (surfaceMoisture * climateInfluence + 1) * 0.5f) / 3, 0, 1);
        float affinity = column.carbonate() * (0.55f + 0.45f * wet);
        float depthFade = Math.clamp((clearance - 24) / 24, 0, 1);
        if (affinity * depthFade <= 1 - Math.sqrt(Math.clamp(coverage, 0, 1))) return NONE;
        if (wet >= 0.55f && surfaceMoisture * climateInfluence > -0.3f
                && temperature * climateInfluence > -0.7f && clearance < 160) return LUSH;
        return column.carbonate() > 0.5f ? DRIPSTONE : NONE;
    }
}
