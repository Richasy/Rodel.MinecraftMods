package io.github.richasy.rodel.buildsim.core.grammar;

import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Parametric configuration for an architectural column-and-beam timber bay frame.
 *
 * <p>Uses doubled integer coordinates ({@code 2 * x}) for symmetry axis calculations so both odd
 * spans (axis on block center) and even spans (axis on block boundary) remain exact.
 */
public record ColumnGridParams(
    BlockPos3i origin,
    int baysX,
    int baysZ,
    int baySpanX,
    int baySpanZ,
    int wallHeight,
    int foundationDepth,
    String pillarBlockId,
    String beamBlockId,
    String plinthBlockId,
    boolean includePerimeterBeams,
    boolean includeCrossBeams,
    boolean includePlinth
) {
    public ColumnGridParams {
        Objects.requireNonNull(origin, "origin");
        baysX = Math.max(1, Math.min(8, baysX));
        baysZ = Math.max(1, Math.min(8, baysZ));
        baySpanX = Math.max(2, Math.min(10, baySpanX));
        baySpanZ = Math.max(2, Math.min(10, baySpanZ));
        wallHeight = Math.max(2, Math.min(16, wallHeight));
        foundationDepth = Math.max(0, Math.min(6, foundationDepth));
        pillarBlockId = pillarBlockId != null && !pillarBlockId.isBlank() ? pillarBlockId : "minecraft:stripped_spruce_log";
        beamBlockId = beamBlockId != null && !beamBlockId.isBlank() ? beamBlockId : "minecraft:spruce_log";
        plinthBlockId = plinthBlockId != null && !plinthBlockId.isBlank() ? plinthBlockId : "minecraft:stone_bricks";
    }

    public static ColumnGridParams defaultsAt(BlockPos3i origin) {
        return new ColumnGridParams(
            origin,
            2,
            2,
            4,
            4,
            5,
            1,
            "minecraft:stripped_spruce_log",
            "minecraft:spruce_log",
            "minecraft:stone_bricks",
            true,
            true,
            true
        );
    }

    /**
     * Neutral, opt-in column grid configuration without pre-enabled architectural embellishments
     * (plinth, perimeter beams, cross-beams, or subterranean foundation excavation) and aligned to
     * the builder's chosen block.
     */
    public static ColumnGridParams neutralAt(BlockPos3i origin, String blockId) {
        String mat = blockId != null && !blockId.isBlank() ? blockId : "minecraft:stone_bricks";
        return new ColumnGridParams(
            origin,
            2,
            2,
            4,
            4,
            5,
            0,
            mat,
            mat,
            mat,
            false,
            false,
            false
        );
    }

    /**
     * Total outer width along X in blocks (inclusive of both outer columns).
     */
    public int totalWidthX() {
        return baysX * baySpanX + 1;
    }

    /**
     * Total outer depth along Z in blocks (inclusive of both outer columns).
     */
    public int totalDepthZ() {
        return baysZ * baySpanZ + 1;
    }

    /**
     * Doubled X coordinate of the exact center symmetry axis ({@code 2 * minX + totalWidthX - 1}).
     * Even value means the symmetry axis falls on a single center block; odd means between two blocks.
     */
    public int doubledSymmetryAxisX() {
        return origin.x() * 2 + totalWidthX() - 1;
    }

    public int doubledSymmetryAxisZ() {
        return origin.z() * 2 + totalDepthZ() - 1;
    }

    public boolean isOddWidthX() {
        return (totalWidthX() & 1) == 1;
    }

    public boolean isOddDepthZ() {
        return (totalDepthZ() & 1) == 1;
    }

    public ColumnGridParams withOrigin(BlockPos3i nextOrigin) {
        return new ColumnGridParams(
            nextOrigin, baysX, baysZ, baySpanX, baySpanZ, wallHeight, foundationDepth,
            pillarBlockId, beamBlockId, plinthBlockId, includePerimeterBeams, includeCrossBeams, includePlinth
        );
    }

    public ColumnGridParams withBaysX(int value) {
        return new ColumnGridParams(
            origin, value, baysZ, baySpanX, baySpanZ, wallHeight, foundationDepth,
            pillarBlockId, beamBlockId, plinthBlockId, includePerimeterBeams, includeCrossBeams, includePlinth
        );
    }

    public ColumnGridParams withBaysZ(int value) {
        return new ColumnGridParams(
            origin, baysX, value, baySpanX, baySpanZ, wallHeight, foundationDepth,
            pillarBlockId, beamBlockId, plinthBlockId, includePerimeterBeams, includeCrossBeams, includePlinth
        );
    }

    public ColumnGridParams withBaySpanX(int value) {
        return new ColumnGridParams(
            origin, baysX, baysZ, value, baySpanZ, wallHeight, foundationDepth,
            pillarBlockId, beamBlockId, plinthBlockId, includePerimeterBeams, includeCrossBeams, includePlinth
        );
    }

    public ColumnGridParams withBaySpanZ(int value) {
        return new ColumnGridParams(
            origin, baysX, baysZ, baySpanX, value, wallHeight, foundationDepth,
            pillarBlockId, beamBlockId, plinthBlockId, includePerimeterBeams, includeCrossBeams, includePlinth
        );
    }

    public ColumnGridParams withWallHeight(int value) {
        return new ColumnGridParams(
            origin, baysX, baysZ, baySpanX, baySpanZ, value, foundationDepth,
            pillarBlockId, beamBlockId, plinthBlockId, includePerimeterBeams, includeCrossBeams, includePlinth
        );
    }

    public ColumnGridParams withFoundationDepth(int value) {
        return new ColumnGridParams(
            origin, baysX, baysZ, baySpanX, baySpanZ, wallHeight, value,
            pillarBlockId, beamBlockId, plinthBlockId, includePerimeterBeams, includeCrossBeams, includePlinth
        );
    }

    public ColumnGridParams withIncludePerimeterBeams(boolean value) {
        return new ColumnGridParams(
            origin, baysX, baysZ, baySpanX, baySpanZ, wallHeight, foundationDepth,
            pillarBlockId, beamBlockId, plinthBlockId, value, includeCrossBeams, includePlinth
        );
    }

    public ColumnGridParams withIncludeCrossBeams(boolean value) {
        return new ColumnGridParams(
            origin, baysX, baysZ, baySpanX, baySpanZ, wallHeight, foundationDepth,
            pillarBlockId, beamBlockId, plinthBlockId, includePerimeterBeams, value, includePlinth
        );
    }

    public ColumnGridParams withIncludePlinth(boolean value) {
        return new ColumnGridParams(
            origin, baysX, baysZ, baySpanX, baySpanZ, wallHeight, foundationDepth,
            pillarBlockId, beamBlockId, plinthBlockId, includePerimeterBeams, includeCrossBeams, value
        );
    }

    public ColumnGridParams withPillarBlockId(String value) {
        return new ColumnGridParams(
            origin, baysX, baysZ, baySpanX, baySpanZ, wallHeight, foundationDepth,
            value, beamBlockId, plinthBlockId, includePerimeterBeams, includeCrossBeams, includePlinth
        );
    }

    public ColumnGridParams withBeamBlockId(String value) {
        return new ColumnGridParams(
            origin, baysX, baysZ, baySpanX, baySpanZ, wallHeight, foundationDepth,
            pillarBlockId, value, plinthBlockId, includePerimeterBeams, includeCrossBeams, includePlinth
        );
    }

    public ColumnGridParams withPlinthBlockId(String value) {
        return new ColumnGridParams(
            origin, baysX, baysZ, baySpanX, baySpanZ, wallHeight, foundationDepth,
            pillarBlockId, beamBlockId, value, includePerimeterBeams, includeCrossBeams, includePlinth
        );
    }

    public Map<String, String> toParameterMap() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("origin", origin.x() + "," + origin.y() + "," + origin.z());
        map.put("bays_x", Integer.toString(baysX));
        map.put("bays_z", Integer.toString(baysZ));
        map.put("bay_span_x", Integer.toString(baySpanX));
        map.put("bay_span_z", Integer.toString(baySpanZ));
        map.put("wall_height", Integer.toString(wallHeight));
        map.put("foundation_depth", Integer.toString(foundationDepth));
        map.put("pillar_block", pillarBlockId);
        map.put("beam_block", beamBlockId);
        map.put("plinth_block", plinthBlockId);
        map.put("perimeter_beams", Boolean.toString(includePerimeterBeams));
        map.put("cross_beams", Boolean.toString(includeCrossBeams));
        map.put("plinth", Boolean.toString(includePlinth));
        return map;
    }
}
