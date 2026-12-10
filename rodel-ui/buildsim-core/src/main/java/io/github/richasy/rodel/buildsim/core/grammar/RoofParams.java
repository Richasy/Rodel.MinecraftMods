package io.github.richasy.rodel.buildsim.core.grammar;

import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Parametric architectural roof specification supporting Gable, Hip, Shed, and Pyramid roofs with
 * customizable stair cladding, ridge slabs, gable wall fill, overhang, and 90-degree orientation.
 */
public record RoofParams(
    BlockPos3i origin,
    RoofStyle style,
    int widthX,
    int depthZ,
    int overhang,
    int quarterTurns,
    boolean includeGableFill,
    boolean includeRidgeCap,
    String roofStairBlockId,
    String ridgeSlabBlockId,
    String gableBlockId
) {
    public enum RoofStyle {
        GABLE("gable"),
        HIP("hip"),
        SHED("shed"),
        PYRAMID("pyramid");

        private final String id;

        RoofStyle(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }
    }

    public RoofParams {
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(style, "style");
        widthX = Math.max(3, Math.min(33, widthX));
        depthZ = Math.max(3, Math.min(33, depthZ));
        overhang = Math.max(0, Math.min(2, overhang));
        quarterTurns = Math.floorMod(quarterTurns, 4);
        roofStairBlockId = roofStairBlockId != null && !roofStairBlockId.isBlank()
            ? roofStairBlockId
            : "minecraft:deepslate_tile_stairs";
        ridgeSlabBlockId = ridgeSlabBlockId != null && !ridgeSlabBlockId.isBlank()
            ? ridgeSlabBlockId
            : "minecraft:deepslate_tile_slab";
        gableBlockId = gableBlockId != null && !gableBlockId.isBlank()
            ? gableBlockId
            : "minecraft:spruce_planks";
    }

    public static RoofParams defaultsAt(BlockPos3i origin) {
        return new RoofParams(
            origin,
            RoofStyle.GABLE,
            9,
            9,
            1,
            0,
            true,
            true,
            "minecraft:deepslate_tile_stairs",
            "minecraft:deepslate_tile_slab",
            "minecraft:spruce_planks"
        );
    }

    /**
     * Neutral, opt-in roof configuration without pre-enabled gable walls, ridge caps, or hardcoded
     * medieval material presets.
     */
    public static RoofParams neutralAt(BlockPos3i origin, String blockId) {
        String mat = blockId != null && !blockId.isBlank() ? blockId : "minecraft:stone_bricks";
        return new RoofParams(
            origin,
            RoofStyle.GABLE,
            9,
            9,
            0,
            0,
            false,
            false,
            mat,
            mat,
            mat
        );
    }

    public RoofParams withOrigin(BlockPos3i v) {
        return new RoofParams(v, style, widthX, depthZ, overhang, quarterTurns, includeGableFill, includeRidgeCap, roofStairBlockId, ridgeSlabBlockId, gableBlockId);
    }

    public RoofParams withStyle(RoofStyle v) {
        return new RoofParams(origin, v, widthX, depthZ, overhang, quarterTurns, includeGableFill, includeRidgeCap, roofStairBlockId, ridgeSlabBlockId, gableBlockId);
    }

    public RoofParams withWidthX(int v) {
        return new RoofParams(origin, style, v, depthZ, overhang, quarterTurns, includeGableFill, includeRidgeCap, roofStairBlockId, ridgeSlabBlockId, gableBlockId);
    }

    public RoofParams withDepthZ(int v) {
        return new RoofParams(origin, style, widthX, v, overhang, quarterTurns, includeGableFill, includeRidgeCap, roofStairBlockId, ridgeSlabBlockId, gableBlockId);
    }

    public RoofParams withOverhang(int v) {
        return new RoofParams(origin, style, widthX, depthZ, v, quarterTurns, includeGableFill, includeRidgeCap, roofStairBlockId, ridgeSlabBlockId, gableBlockId);
    }

    public RoofParams withQuarterTurns(int v) {
        return new RoofParams(origin, style, widthX, depthZ, overhang, v, includeGableFill, includeRidgeCap, roofStairBlockId, ridgeSlabBlockId, gableBlockId);
    }

    public RoofParams withIncludeGableFill(boolean v) {
        return new RoofParams(origin, style, widthX, depthZ, overhang, quarterTurns, v, includeRidgeCap, roofStairBlockId, ridgeSlabBlockId, gableBlockId);
    }

    public RoofParams withIncludeRidgeCap(boolean v) {
        return new RoofParams(origin, style, widthX, depthZ, overhang, quarterTurns, includeGableFill, v, roofStairBlockId, ridgeSlabBlockId, gableBlockId);
    }

    public RoofParams withRoofStairBlockId(String v) {
        return new RoofParams(origin, style, widthX, depthZ, overhang, quarterTurns, includeGableFill, includeRidgeCap, v, ridgeSlabBlockId, gableBlockId);
    }

    public RoofParams withRidgeSlabBlockId(String v) {
        return new RoofParams(origin, style, widthX, depthZ, overhang, quarterTurns, includeGableFill, includeRidgeCap, roofStairBlockId, v, gableBlockId);
    }

    public RoofParams withGableBlockId(String v) {
        return new RoofParams(origin, style, widthX, depthZ, overhang, quarterTurns, includeGableFill, includeRidgeCap, roofStairBlockId, ridgeSlabBlockId, v);
    }

    public Map<String, String> toParameterMap() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("origin", origin.x() + "," + origin.y() + "," + origin.z());
        map.put("style", style.id());
        map.put("width_x", Integer.toString(widthX));
        map.put("depth_z", Integer.toString(depthZ));
        map.put("overhang", Integer.toString(overhang));
        map.put("quarter_turns", Integer.toString(quarterTurns));
        map.put("gable_fill", Boolean.toString(includeGableFill));
        map.put("ridge_cap", Boolean.toString(includeRidgeCap));
        map.put("roof_stair", roofStairBlockId);
        map.put("ridge_slab", ridgeSlabBlockId);
        map.put("gable_block", gableBlockId);
        return map;
    }
}
