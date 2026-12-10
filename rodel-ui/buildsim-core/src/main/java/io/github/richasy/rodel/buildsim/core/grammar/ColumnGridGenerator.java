package io.github.richasy.rodel.buildsim.core.grammar;

import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Pure deterministic structural grammar generator for architectural column-and-beam bay grids.
 *
 * <p>Resolves unique ownership per coordinate before emitting proposals (foundation piers &lt;
 * ground plinth &lt; vertical timber columns &lt; top perimeter &amp; cross tie-beams) with
 * log axis properties properly oriented along X, Y, and Z.
 */
public final class ColumnGridGenerator {
    public static final String GENERATOR_KIND = "rodel:column_grid/1";
    private static final int MAX_SAFE_WORLD_COORD = 30_000_000;

    private ColumnGridGenerator() {}

    public static GrammarPreview generate(ColumnGridParams params) {
        Objects.requireNonNull(params, "params");
        Map<BlockPos3i, CellProposal> cells = new LinkedHashMap<>();

        int ox = params.origin().x();
        int oy = params.origin().y();
        int oz = params.origin().z();
        int widthX = params.totalWidthX();
        int depthZ = params.totalDepthZ();
        if (Math.abs((long) ox) > MAX_SAFE_WORLD_COORD
            || Math.abs((long) oz) > MAX_SAFE_WORLD_COORD
            || Math.abs((long) oy) > MAX_SAFE_WORLD_COORD) {
            throw new IllegalArgumentException("ColumnGrid origin out of safe world bounds: " + params.origin());
        }
        int maxX = Math.addExact(ox, widthX - 1);
        int maxZ = Math.addExact(oz, depthZ - 1);
        int minY = Math.subtractExact(oy, params.foundationDepth());
        int topBeamY = Math.addExact(oy, params.wallHeight() - 1);

        BlockStateSpec pillarState = axisAwareState(params.pillarBlockId(), "y");
        BlockStateSpec beamXState = axisAwareState(params.beamBlockId(), "x");
        BlockStateSpec beamZState = axisAwareState(params.beamBlockId(), "z");
        BlockStateSpec plinthState = BlockStateSpec.of(params.plinthBlockId());

        // 1. Perimeter foundation piers & vertical columns at bay intersections along perimeter.
        for (int ix = 0; ix <= params.baysX(); ix++) {
            int x = Math.addExact(ox, ix * params.baySpanX());
            for (int iz = 0; iz <= params.baysZ(); iz++) {
                boolean onPerimeter = ix == 0 || ix == params.baysX() || iz == 0 || iz == params.baysZ();
                if (!onPerimeter) {
                    continue;
                }
                int z = Math.addExact(oz, iz * params.baySpanZ());
                for (int dy = 1; dy <= params.foundationDepth(); dy++) {
                    putUnique(cells, new BlockPos3i(x, Math.subtractExact(oy, dy), z), plinthState, "foundation");
                }
                for (int dy = 0; dy < params.wallHeight(); dy++) {
                    putUnique(cells, new BlockPos3i(x, Math.addExact(oy, dy), z), pillarState, "pillar");
                }
            }
        }

        // 2. Ground-level perimeter stone plinth connecting column bases.
        if (params.includePlinth()) {
            for (int dx = 0; dx < widthX; dx++) {
                int x = ox + dx;
                putIfAbsent(cells, new BlockPos3i(x, oy, oz), plinthState, "plinth");
                putIfAbsent(cells, new BlockPos3i(x, oy, maxZ), plinthState, "plinth");
            }
            for (int dz = 0; dz < depthZ; dz++) {
                int z = oz + dz;
                putIfAbsent(cells, new BlockPos3i(ox, oy, z), plinthState, "plinth");
                putIfAbsent(cells, new BlockPos3i(maxX, oy, z), plinthState, "plinth");
            }
        }

        // 3. Top perimeter tie-beams spanning between columns along X and Z.
        if (params.includePerimeterBeams()) {
            for (int dx = 0; dx < widthX; dx++) {
                int x = ox + dx;
                putIfAbsent(cells, new BlockPos3i(x, topBeamY, oz), beamXState, "perimeter_beam");
                putIfAbsent(cells, new BlockPos3i(x, topBeamY, maxZ), beamXState, "perimeter_beam");
            }
            for (int dz = 0; dz < depthZ; dz++) {
                int z = oz + dz;
                putIfAbsent(cells, new BlockPos3i(ox, topBeamY, z), beamZState, "perimeter_beam");
                putIfAbsent(cells, new BlockPos3i(maxX, topBeamY, z), beamZState, "perimeter_beam");
            }
        }

        // 4. Optional interior structural cross-beams connecting intermediate bay columns.
        if (params.includeCrossBeams()) {
            for (int ix = 1; ix < params.baysX(); ix++) {
                int x = ox + ix * params.baySpanX();
                for (int dz = 1; dz < depthZ - 1; dz++) {
                    putIfAbsent(cells, new BlockPos3i(x, topBeamY, oz + dz), beamZState, "cross_beam");
                }
            }
            for (int iz = 1; iz < params.baysZ(); iz++) {
                int z = oz + iz * params.baySpanZ();
                for (int dx = 1; dx < widthX - 1; dx++) {
                    putIfAbsent(cells, new BlockPos3i(ox + dx, topBeamY, z), beamXState, "cross_beam");
                }
            }
        }

        List<CellProposal> ordered = new ArrayList<>(cells.values());
        ordered.sort((a, b) -> a.pos().compareTo(b.pos()));

        Map<String, Integer> tally = new TreeMap<>();
        for (CellProposal p : ordered) {
            tally.merge(p.state().blockId(), 1, Integer::sum);
        }

        SiteBox bounds = new SiteBox(
            new BlockPos3i(ox, minY, oz),
            new BlockPos3i(maxX, topBeamY, maxZ)
        );

        String symmetry = (params.isOddWidthX() ? "Odd X" : "Even X")
            + " (" + widthX + ") · "
            + (params.isOddDepthZ() ? "Odd Z" : "Even Z")
            + " (" + depthZ + ")";

        return new GrammarPreview(
            ordered,
            bounds,
            tally,
            symmetry,
            GENERATOR_KIND,
            params.toParameterMap()
        );
    }

    private static void putUnique(
        Map<BlockPos3i, CellProposal> cells,
        BlockPos3i pos,
        BlockStateSpec state,
        String tag
    ) {
        cells.put(pos, new CellProposal(pos, state, tag));
    }

    private static void putIfAbsent(
        Map<BlockPos3i, CellProposal> cells,
        BlockPos3i pos,
        BlockStateSpec state,
        String tag
    ) {
        cells.putIfAbsent(pos, new CellProposal(pos, state, tag));
    }

    private static BlockStateSpec axisAwareState(String blockId, String axis) {
        if (blockId.endsWith("_log")
            || blockId.endsWith("_wood")
            || blockId.endsWith("_stem")
            || blockId.endsWith("_hyphae")
            || blockId.endsWith("_pillar")
            || blockId.equals("minecraft:bamboo_block")
            || blockId.equals("minecraft:stripped_bamboo_block")
        ) {
            return BlockStateSpec.of(blockId, "axis", axis);
        }
        return BlockStateSpec.of(blockId);
    }
}
