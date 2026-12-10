package io.github.richasy.rodel.buildsim.core.grammar;

import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;
import io.github.richasy.rodel.buildsim.core.model.BlockTransform;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Pure-Java parametric architectural roof generator supporting Gable, Hip, Shed, and Pyramid roofs
 * with accurate Minecraft stair facing directions, ridge slab caps, overhang eaves, and gable fill.
 */
public final class RoofGenerator {
    public static final String GENERATOR_KIND = "rodel:roof/1";
    private static final int MAX_SAFE_WORLD_COORD = 30_000_000;

    private RoofGenerator() {}

    public static GrammarPreview generate(RoofParams params) {
        Objects.requireNonNull(params, "params");
        int ox = params.origin().x();
        int oy = params.origin().y();
        int oz = params.origin().z();
        if (Math.abs((long) ox) > MAX_SAFE_WORLD_COORD
            || Math.abs((long) oy) > MAX_SAFE_WORLD_COORD
            || Math.abs((long) oz) > MAX_SAFE_WORLD_COORD) {
            throw new IllegalArgumentException("Roof origin out of safe world bounds: " + params.origin());
        }

        int spanX = params.widthX() + params.overhang() * 2;
        int spanZ = params.depthZ() + params.overhang() * 2;
        Map<BlockPos3i, CellProposal> local = new LinkedHashMap<>();

        BlockStateSpec gableState = BlockStateSpec.of(params.gableBlockId());
        BlockStateSpec ridgeState = slabState(params.ridgeSlabBlockId());

        switch (params.style()) {
            case GABLE -> buildGable(local, spanX, spanZ, params, gableState, ridgeState);
            case HIP -> buildHipOrPyramid(local, spanX, spanZ, params, ridgeState, false);
            case PYRAMID -> {
                int sq = Math.max(spanX, spanZ);
                buildHipOrPyramid(local, sq, sq, params, ridgeState, true);
            }
            case SHED -> buildShed(local, spanX, spanZ, params, gableState);
        }

        // Rotate locally around roof footprint center when quarterTurns != 0, then translate to world.
        int localMaxX = 0;
        int localMaxZ = 0;
        for (BlockPos3i p : local.keySet()) {
            localMaxX = Math.max(localMaxX, p.x());
            localMaxZ = Math.max(localMaxZ, p.z());
        }
        int baseOffsetX = -params.overhang();
        int baseOffsetZ = -params.overhang();

        Map<BlockPos3i, CellProposal> world = new LinkedHashMap<>(local.size());
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;

        for (CellProposal entry : local.values()) {
            int lx = entry.pos().x();
            int ly = entry.pos().y();
            int lz = entry.pos().z();
            int sx = localMaxX + 1;
            int sz = localMaxZ + 1;
            BlockStateSpec state = entry.state();
            for (int t = 0; t < params.quarterTurns(); t++) {
                int nx = (sz - 1) - lz;
                int nz = lx;
                lx = nx;
                lz = nz;
                int swap = sx;
                sx = sz;
                sz = swap;
                state = BlockTransform.rotateClockwiseY(state, 1);
            }
            int wx = Math.addExact(ox, baseOffsetX + lx);
            int wy = Math.addExact(oy, ly);
            int wz = Math.addExact(oz, baseOffsetZ + lz);
            BlockPos3i wpos = new BlockPos3i(wx, wy, wz);
            world.putIfAbsent(wpos, new CellProposal(wpos, state, entry.structuralTag()));
            minX = Math.min(minX, wx);
            minY = Math.min(minY, wy);
            minZ = Math.min(minZ, wz);
            maxX = Math.max(maxX, wx);
            maxY = Math.max(maxY, wy);
            maxZ = Math.max(maxZ, wz);
        }

        List<CellProposal> ordered = new ArrayList<>(world.values());
        ordered.sort((a, b) -> a.pos().compareTo(b.pos()));
        Map<String, Integer> tally = new TreeMap<>();
        for (CellProposal p : ordered) {
            tally.merge(p.state().blockId(), 1, Integer::sum);
        }
        SiteBox bounds = ordered.isEmpty()
            ? new SiteBox(params.origin(), params.origin())
            : new SiteBox(new BlockPos3i(minX, minY, minZ), new BlockPos3i(maxX, maxY, maxZ));
        String summary = params.style().name() + " (" + params.widthX() + "×" + params.depthZ() + ", +" + params.overhang() + ")";
        return new GrammarPreview(ordered, bounds, tally, summary, GENERATOR_KIND, params.toParameterMap());
    }

    private static void buildGable(
        Map<BlockPos3i, CellProposal> cells,
        int spanX,
        int spanZ,
        RoofParams params,
        BlockStateSpec gableState,
        BlockStateSpec ridgeState
    ) {
        int layers = (spanX + 1) / 2;
        BlockStateSpec eastUp = stairState(params.roofStairBlockId(), "east");
        BlockStateSpec westUp = stairState(params.roofStairBlockId(), "west");
        int gableStartZ = params.overhang();
        int gableEndZ = spanZ - 1 - params.overhang();

        for (int y = 0; y < layers; y++) {
            int leftX = y;
            int rightX = spanX - 1 - y;
            if (leftX > rightX) {
                break;
            }
            if (leftX == rightX) {
                if (params.includeRidgeCap()) {
                    for (int z = 0; z < spanZ; z++) {
                        cells.put(new BlockPos3i(leftX, y, z), new CellProposal(new BlockPos3i(leftX, y, z), ridgeState, "roof_ridge"));
                    }
                }
            } else {
                for (int z = 0; z < spanZ; z++) {
                    cells.put(new BlockPos3i(leftX, y, z), new CellProposal(new BlockPos3i(leftX, y, z), eastUp, "roof_slope"));
                    cells.put(new BlockPos3i(rightX, y, z), new CellProposal(new BlockPos3i(rightX, y, z), westUp, "roof_slope"));
                }
                if (params.includeGableFill() && y > 0 && gableEndZ >= gableStartZ) {
                    for (int x = leftX + 1; x < rightX; x++) {
                        BlockPos3i front = new BlockPos3i(x, y, gableStartZ);
                        BlockPos3i back = new BlockPos3i(x, y, gableEndZ);
                        cells.putIfAbsent(front, new CellProposal(front, gableState, "roof_gable"));
                        cells.putIfAbsent(back, new CellProposal(back, gableState, "roof_gable"));
                    }
                }
            }
        }
    }

    private static void buildHipOrPyramid(
        Map<BlockPos3i, CellProposal> cells,
        int spanX,
        int spanZ,
        RoofParams params,
        BlockStateSpec ridgeState,
        boolean pyramid
    ) {
        int maxLayers = (Math.min(spanX, spanZ) + 1) / 2;
        BlockStateSpec eastUp = stairState(params.roofStairBlockId(), "east");
        BlockStateSpec westUp = stairState(params.roofStairBlockId(), "west");
        BlockStateSpec southUp = stairState(params.roofStairBlockId(), "south");
        BlockStateSpec northUp = stairState(params.roofStairBlockId(), "north");

        for (int y = 0; y < maxLayers; y++) {
            int x0 = y;
            int x1 = spanX - 1 - y;
            int z0 = y;
            int z1 = spanZ - 1 - y;
            if (x0 > x1 || z0 > z1) {
                break;
            }
            if (x0 == x1 && z0 == z1) {
                if (params.includeRidgeCap()) {
                    BlockPos3i peak = new BlockPos3i(x0, y, z0);
                    cells.put(peak, new CellProposal(peak, ridgeState, "roof_ridge"));
                }
                break;
            }
            if (x0 == x1 || z0 == z1) {
                if (params.includeRidgeCap()) {
                    for (int x = x0; x <= x1; x++) {
                        for (int z = z0; z <= z1; z++) {
                            BlockPos3i p = new BlockPos3i(x, y, z);
                            cells.put(p, new CellProposal(p, ridgeState, "roof_ridge"));
                        }
                    }
                }
                break;
            }
            for (int x = x0; x <= x1; x++) {
                cells.put(new BlockPos3i(x, y, z0), new CellProposal(new BlockPos3i(x, y, z0), southUp, pyramid ? "roof_pyramid" : "roof_hip"));
                cells.put(new BlockPos3i(x, y, z1), new CellProposal(new BlockPos3i(x, y, z1), northUp, pyramid ? "roof_pyramid" : "roof_hip"));
            }
            for (int z = z0 + 1; z < z1; z++) {
                cells.put(new BlockPos3i(x0, y, z), new CellProposal(new BlockPos3i(x0, y, z), eastUp, pyramid ? "roof_pyramid" : "roof_hip"));
                cells.put(new BlockPos3i(x1, y, z), new CellProposal(new BlockPos3i(x1, y, z), westUp, pyramid ? "roof_pyramid" : "roof_hip"));
            }
        }
    }

    private static void buildShed(
        Map<BlockPos3i, CellProposal> cells,
        int spanX,
        int spanZ,
        RoofParams params,
        BlockStateSpec gableState
    ) {
        BlockStateSpec southUp = stairState(params.roofStairBlockId(), "south");
        int maxRise = Math.min(spanZ, 10);
        int gableStartX = params.overhang();
        int gableEndX = spanX - 1 - params.overhang();
        for (int z = 0; z < spanZ; z++) {
            int y = (z * maxRise) / Math.max(1, spanZ);
            for (int x = 0; x < spanX; x++) {
                BlockPos3i p = new BlockPos3i(x, y, z);
                cells.put(p, new CellProposal(p, southUp, "roof_shed"));
            }
            if (params.includeGableFill() && y > 0 && gableEndX >= gableStartX) {
                for (int fy = 0; fy < y; fy++) {
                    cells.putIfAbsent(new BlockPos3i(gableStartX, fy, z), new CellProposal(new BlockPos3i(gableStartX, fy, z), gableState, "roof_gable"));
                    cells.putIfAbsent(new BlockPos3i(gableEndX, fy, z), new CellProposal(new BlockPos3i(gableEndX, fy, z), gableState, "roof_gable"));
                }
            }
        }
    }

    private static BlockStateSpec stairState(String blockId, String facing) {
        if (blockId.endsWith("_stairs")) {
            return new BlockStateSpec(blockId, Map.of("facing", facing, "half", "bottom"));
        }
        return BlockStateSpec.of(blockId);
    }

    private static BlockStateSpec slabState(String blockId) {
        if (blockId.endsWith("_slab")) {
            return BlockStateSpec.of(blockId, "type", "bottom");
        }
        return BlockStateSpec.of(blockId);
    }
}
