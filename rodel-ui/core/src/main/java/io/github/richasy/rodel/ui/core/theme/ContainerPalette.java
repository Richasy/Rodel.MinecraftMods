package io.github.richasy.rodel.ui.core.theme;

/**
 * Curated per-workstation mineral and material aura tokens powering Rodel's in-game container
 * decorative system across Dark, Light, and High-Contrast themes.
 */
public record ContainerPalette(
    int studioAzure,
    int oakAmber,
    int brassGold,
    int purpurViolet,
    int redstoneCrimson,
    int copperWarm,
    int emberOrange,
    int alchemyMagenta,
    int forgedSteel,
    int amethystTrim,
    int arcaneIndigo,
    int beaconCyan,
    int cartographyTeal,
    int emeraldJade
) {
    /**
     * Smoothly interpolates all workstation ornament tokens between two theme palettes.
     */
    public static ContainerPalette lerp(ContainerPalette a, ContainerPalette b, float t) {
        float c = Math.max(0f, Math.min(1f, t));
        if (c <= 0f) {
            return a;
        }
        if (c >= 1f) {
            return b;
        }
        return new ContainerPalette(
            ColorUtil.lerp(a.studioAzure, b.studioAzure, c),
            ColorUtil.lerp(a.oakAmber, b.oakAmber, c),
            ColorUtil.lerp(a.brassGold, b.brassGold, c),
            ColorUtil.lerp(a.purpurViolet, b.purpurViolet, c),
            ColorUtil.lerp(a.redstoneCrimson, b.redstoneCrimson, c),
            ColorUtil.lerp(a.copperWarm, b.copperWarm, c),
            ColorUtil.lerp(a.emberOrange, b.emberOrange, c),
            ColorUtil.lerp(a.alchemyMagenta, b.alchemyMagenta, c),
            ColorUtil.lerp(a.forgedSteel, b.forgedSteel, c),
            ColorUtil.lerp(a.amethystTrim, b.amethystTrim, c),
            ColorUtil.lerp(a.arcaneIndigo, b.arcaneIndigo, c),
            ColorUtil.lerp(a.beaconCyan, b.beaconCyan, c),
            ColorUtil.lerp(a.cartographyTeal, b.cartographyTeal, c),
            ColorUtil.lerp(a.emeraldJade, b.emeraldJade, c)
        );
    }
}
