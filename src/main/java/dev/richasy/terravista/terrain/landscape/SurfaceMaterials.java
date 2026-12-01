package dev.richasy.terravista.terrain.landscape;

public final class SurfaceMaterials {
    public enum Base { OTHER, STONE, SOIL, GRASS, GRAVEL }
    public enum Material { KEEP, LIMESTONE, WEATHERED_LIMESTONE, SILT, PEAT, SAND, GRAVEL, EXPOSED_STONE }

    public static Material select(NaturalColumn column, Base base, float temperature, float moisture,
                                   int depth, int y, int waterY, boolean ocean, boolean hasWaterHead) {
        if (column == null || column.volcanic() || ocean || depth < 0) return Material.KEEP;
        if (!hasWaterHead && depth <= 2 && base != Base.OTHER && column.waterDistance() > 32) {
            if (column.mountainExposure() > 0.48f)
                return column.carbonate() > 0.67f ? Material.WEATHERED_LIMESTONE : Material.EXPOSED_STONE;
            if (depth <= 1 && column.mountainExposure() < -0.5f && base != Base.STONE) return Material.GRAVEL;
        }
        boolean gentle = column.groundSlope() < 0 ? column.relief() < 0.2f : column.groundSlope() < 0.10f;
        if (column.groundSlope() >= 0 && hasWaterHead && base != Base.OTHER && depth <= 1
                && column.waterDistance() < 8 && y >= waterY - 2 && y <= waterY + 3) {
            if (column.bankProcess() < -0.18f) {
                if (column.groundSlope() < 0.09f && column.bankProcess() > -0.48f) return Material.GRAVEL;
                return column.carbonate() > 0.68f ? Material.WEATHERED_LIMESTONE : Material.EXPOSED_STONE;
            }
            if (column.bankProcess() > 0.18f && gentle) {
                return temperature > 0.35f && moisture < 0 ? Material.SAND : Material.SILT;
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

    private SurfaceMaterials() { }
}
