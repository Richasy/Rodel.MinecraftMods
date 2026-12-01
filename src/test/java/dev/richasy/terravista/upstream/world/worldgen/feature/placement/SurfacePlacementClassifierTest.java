package dev.richasy.terravista.upstream.world.worldgen.feature.placement;

import dev.richasy.terravista.worldgen.nature.CaveMouthFeature;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.feature.RootSystemFeature;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.EnvironmentScanPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.OffsetPlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("upstream")
class SurfacePlacementClassifierTest {
    @BeforeAll
    static void bootstrapMinecraftRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void rootSystemFeaturesAreRejectedFromSurfaceFeatureRescue() {
        RootSystemFeature rootSystem = new RootSystemFeature(
                Holder.direct(null),
                5, 8, 2, 3,
                HolderSet.empty(),
                Holder.direct(null),
                20, 184, 1, 1,
                Holder.direct(null),
                1, 1,
                BlockPredicate.matchesTag(BlockTags.AIR));
        PlacedFeature placed = new PlacedFeature(
                Holder.direct(rootSystem),
                List.of(
                        CountPlacement.of(UniformInt.of(1, 2)),
                        InSquarePlacement.spread(),
                        HeightRangePlacement.uniform(VerticalAnchor.aboveBottom(0), VerticalAnchor.absolute(256)),
                        EnvironmentScanPlacement.scanningFor(Direction.UP, BlockPredicate.solid(),
                                BlockPredicate.matchesTag(BlockTags.AIR), 12),
                        OffsetPlacement.vertical(ConstantInt.of(-1)),
                        BiomeFilter.biome()));

        assertFalse(SurfacePlacementClassifier.classify(placed, null).eligible(),
                "RootSystemFeature (rooted_sulfur_spring / rooted_azalea_tree) must not be rescued across the full column");
    }

    @Test
    void geothermalVentPocketsRemainSparseAndSeparatedAcrossCells() {
        long seed = 3534759869798623L;
        for (boolean islandCore : new boolean[]{true, false}) {
            int cellSize = islandCore ? 56 : 84;
            int leftMargin = (islandCore ? 17 : 24) - 8;
            int inside = 0;
            int total = 0;
            for (int cz = -2; cz <= 2; cz++) {
                for (int cx = -2; cx <= 2; cx++) {
                    int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
                    int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
                    int cellHits = 0;
                    for (int dz = 0; dz < cellSize; dz++) {
                        for (int dx = 0; dx < cellSize; dx++) {
                            int x = cx * cellSize + dx;
                            int z = cz * cellSize + dz;
                            total++;
                            if (CaveMouthFeature.inGeothermalVentPocket(seed, x, z, islandCore)) {
                                inside++;
                                cellHits++;
                                minX = Math.min(minX, dx);
                                maxX = Math.max(maxX, dx);
                                minZ = Math.min(minZ, dz);
                                maxZ = Math.max(maxZ, dz);
                            }
                        }
                    }
                    assertTrue(cellHits == 17 * 17, "Each cell must host one 17x17 vent pocket: " + cellHits);
                    assertTrue(minX >= leftMargin && (cellSize - 1 - maxX) >= leftMargin - 1,
                            "Pocket X margins must preserve inter-cell separation: " + minX + ".." + maxX);
                    assertTrue(minZ >= leftMargin && (cellSize - 1 - maxZ) >= leftMargin - 1,
                            "Pocket Z margins must preserve inter-cell separation: " + minZ + ".." + maxZ);
                }
            }
            double ratio = inside / (double) total;
            assertTrue(ratio > 0.03 && ratio < 0.12,
                    "Vent pocket density must stay sparse for islandCore=" + islandCore + ": " + ratio);
        }
    }
}
