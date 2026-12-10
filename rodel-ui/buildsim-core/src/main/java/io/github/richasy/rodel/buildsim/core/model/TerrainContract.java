package io.github.richasy.rodel.buildsim.core.model;

import java.util.List;
import java.util.Objects;

/**
 * Terrain adaptation, excavation CarveMask, and Jigsaw worldgen contract associated with a site.
 */
public record TerrainContract(
    SiteBox siteBox,
    int datumY,
    String terrainAdaptation,
    String liquidSettings,
    List<BlockPos3i> carveMaskCells,
    List<BlockPos3i> requiredEmptyCells
) {
    public TerrainContract {
        Objects.requireNonNull(siteBox, "siteBox");
        Objects.requireNonNull(terrainAdaptation, "terrainAdaptation");
        Objects.requireNonNull(liquidSettings, "liquidSettings");
        carveMaskCells = carveMaskCells != null ? List.copyOf(carveMaskCells) : List.of();
        requiredEmptyCells = requiredEmptyCells != null ? List.copyOf(requiredEmptyCells) : List.of();
    }

    public static TerrainContract defaultFor(SiteBox siteBox, int datumY) {
        return new TerrainContract(
            siteBox,
            datumY,
            "beard_thin",
            "ignore_waterlogging",
            List.of(),
            List.of()
        );
    }
}
