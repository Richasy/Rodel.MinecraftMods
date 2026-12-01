package dev.richasy.terravista.terrain;

public enum TerrainProfile {
    STANDARD("standard", 7600, 1.0, 178, 28, 1.0, 240),
    GRAND("grand", 9200, 1.22, 238, 38, 1.55, 360);

    public final String id;
    final double continentScale;
    final double horizontalScale;
    final double mountainHeight;
    final double uplift;
    final double valleyScale;
    final int droplets;

    TerrainProfile(String id, double continentScale, double horizontalScale,
                   double mountainHeight, double uplift, double valleyScale, int droplets) {
        this.id = id;
        this.continentScale = continentScale;
        this.horizontalScale = horizontalScale;
        this.mountainHeight = mountainHeight;
        this.uplift = uplift;
        this.valleyScale = valleyScale;
        this.droplets = droplets;
    }

    public static TerrainProfile fromId(String id) {
        for (TerrainProfile profile : values()) {
            if (profile.id.equals(id)) {
                return profile;
            }
        }
        throw new IllegalArgumentException("Unknown TerraVista profile: " + id);
    }
}
