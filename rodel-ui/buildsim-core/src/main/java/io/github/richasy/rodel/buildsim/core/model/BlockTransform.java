package io.github.richasy.rodel.buildsim.core.model;

import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Pure-Java Minecraft block-state rotation (90-degree increments around Y) and axis mirroring
 * (X and Z planes) plus smart property preservation for structural block replacements.
 */
public final class BlockTransform {
    private BlockTransform() {}

    public static BlockStateSpec rotateClockwiseY(BlockStateSpec spec, int quarterTurns) {
        Objects.requireNonNull(spec, "spec");
        int turns = Math.floorMod(quarterTurns, 4);
        if (turns == 0 || spec.properties().isEmpty()) {
            return spec;
        }
        BlockStateSpec current = spec;
        for (int i = 0; i < turns; i++) {
            current = rotateOnceClockwiseY(current);
        }
        return current;
    }

    public static BlockStateSpec mirrorX(BlockStateSpec spec) {
        Objects.requireNonNull(spec, "spec");
        if (spec.properties().isEmpty()) {
            return spec;
        }
        Map<String, String> src = spec.properties();
        Map<String, String> out = new TreeMap<>(src);

        if (src.containsKey("facing")) {
            out.put("facing", flipFacingX(src.get("facing")));
        }
        if (src.containsKey("hinge")) {
            out.put("hinge", flipHinge(src.get("hinge")));
        }
        if (src.containsKey("shape")) {
            out.put("shape", mirrorShapeX(src.get("shape")));
        }
        if (src.containsKey("rotation")) {
            out.put("rotation", mirrorSignRotationX(src.get("rotation")));
        }
        swapKeys(src, out, "east", "west");
        return new BlockStateSpec(spec.blockId(), out);
    }

    public static BlockStateSpec mirrorZ(BlockStateSpec spec) {
        Objects.requireNonNull(spec, "spec");
        if (spec.properties().isEmpty()) {
            return spec;
        }
        Map<String, String> src = spec.properties();
        Map<String, String> out = new TreeMap<>(src);

        if (src.containsKey("facing")) {
            out.put("facing", flipFacingZ(src.get("facing")));
        }
        if (src.containsKey("hinge")) {
            out.put("hinge", flipHinge(src.get("hinge")));
        }
        if (src.containsKey("shape")) {
            out.put("shape", mirrorShapeZ(src.get("shape")));
        }
        if (src.containsKey("rotation")) {
            out.put("rotation", mirrorSignRotationZ(src.get("rotation")));
        }
        swapKeys(src, out, "north", "south");
        return new BlockStateSpec(spec.blockId(), out);
    }

    /**
     * Preserves compatible directional/orientation properties from an existing block when
     * replacing it with a target block (e.g., swapping oak stairs to spruce stairs keeps
     * {@code facing}, {@code half}, {@code shape}, and {@code waterlogged}).
     */
    public static BlockStateSpec preserveStructuralProperties(
        BlockStateSpec existing,
        BlockStateSpec replacement
    ) {
        Objects.requireNonNull(existing, "existing");
        Objects.requireNonNull(replacement, "replacement");
        if (existing.properties().isEmpty() || replacement.isAir()) {
            return replacement;
        }
        Map<String, String> merged = new TreeMap<>(replacement.properties());
        for (Map.Entry<String, String> entry : existing.properties().entrySet()) {
            String key = entry.getKey();
            if (!merged.containsKey(key) && isTransferableProperty(key)) {
                merged.put(key, entry.getValue());
            }
        }
        return new BlockStateSpec(replacement.blockId(), merged);
    }

    private static boolean isTransferableProperty(String key) {
        return switch (key) {
            case "facing", "axis", "half", "type", "shape", "hinge", "open", "waterlogged",
                 "north", "south", "east", "west", "up", "down", "rotation", "face" -> true;
            default -> false;
        };
    }

    private static BlockStateSpec rotateOnceClockwiseY(BlockStateSpec spec) {
        Map<String, String> src = spec.properties();
        Map<String, String> out = new TreeMap<>(src);

        if (src.containsKey("facing")) {
            out.put("facing", rotateFacingCw(src.get("facing")));
        }
        if (src.containsKey("axis")) {
            out.put("axis", rotateAxisCw(src.get("axis")));
        }
        if (src.containsKey("rotation")) {
            out.put("rotation", rotateSignRotationCw(src.get("rotation")));
        }
        if (src.containsKey("shape")) {
            out.put("shape", rotateRailShapeCw(src.get("shape")));
        }
        if (src.containsKey("north") && src.containsKey("east") && src.containsKey("south") && src.containsKey("west")) {
            out.put("east", src.get("north"));
            out.put("south", src.get("east"));
            out.put("west", src.get("south"));
            out.put("north", src.get("west"));
        }
        return new BlockStateSpec(spec.blockId(), out);
    }

    private static String rotateFacingCw(String facing) {
        return switch (facing) {
            case "north" -> "east";
            case "east" -> "south";
            case "south" -> "west";
            case "west" -> "north";
            default -> facing;
        };
    }

    private static String flipFacingX(String facing) {
        return switch (facing) {
            case "east" -> "west";
            case "west" -> "east";
            default -> facing;
        };
    }

    private static String flipFacingZ(String facing) {
        return switch (facing) {
            case "north" -> "south";
            case "south" -> "north";
            default -> facing;
        };
    }

    private static String rotateAxisCw(String axis) {
        return switch (axis) {
            case "x" -> "z";
            case "z" -> "x";
            default -> axis;
        };
    }

    private static String flipHinge(String hinge) {
        return switch (hinge) {
            case "left" -> "right";
            case "right" -> "left";
            default -> hinge;
        };
    }

    private static String mirrorShapeX(String shape) {
        return switch (shape) {
            case "inner_left" -> "inner_right";
            case "inner_right" -> "inner_left";
            case "outer_left" -> "outer_right";
            case "outer_right" -> "outer_left";
            case "ascending_east" -> "ascending_west";
            case "ascending_west" -> "ascending_east";
            case "north_east" -> "north_west";
            case "north_west" -> "north_east";
            case "south_east" -> "south_west";
            case "south_west" -> "south_east";
            default -> shape;
        };
    }

    private static String mirrorShapeZ(String shape) {
        return switch (shape) {
            case "inner_left" -> "inner_right";
            case "inner_right" -> "inner_left";
            case "outer_left" -> "outer_right";
            case "outer_right" -> "outer_left";
            case "ascending_north" -> "ascending_south";
            case "ascending_south" -> "ascending_north";
            case "north_east" -> "south_east";
            case "south_east" -> "north_east";
            case "north_west" -> "south_west";
            case "south_west" -> "north_west";
            default -> shape;
        };
    }

    private static String rotateRailShapeCw(String shape) {
        return switch (shape) {
            case "north_south" -> "east_west";
            case "east_west" -> "north_south";
            case "ascending_north" -> "ascending_east";
            case "ascending_east" -> "ascending_south";
            case "ascending_south" -> "ascending_west";
            case "ascending_west" -> "ascending_north";
            case "north_east" -> "south_east";
            case "south_east" -> "south_west";
            case "south_west" -> "north_west";
            case "north_west" -> "north_east";
            default -> shape;
        };
    }

    private static String rotateSignRotationCw(String raw) {
        try {
            int v = Integer.parseInt(raw);
            return Integer.toString(Math.floorMod(v + 4, 16));
        } catch (NumberFormatException ex) {
            return raw;
        }
    }

    private static String mirrorSignRotationX(String raw) {
        try {
            int v = Integer.parseInt(raw);
            return Integer.toString(Math.floorMod(16 - v, 16));
        } catch (NumberFormatException ex) {
            return raw;
        }
    }

    private static String mirrorSignRotationZ(String raw) {
        try {
            int v = Integer.parseInt(raw);
            return Integer.toString(Math.floorMod(8 - v, 16));
        } catch (NumberFormatException ex) {
            return raw;
        }
    }

    private static void swapKeys(Map<String, String> src, Map<String, String> out, String a, String b) {
        if (src.containsKey(a) && src.containsKey(b)) {
            out.put(a, src.get(b));
            out.put(b, src.get(a));
        }
    }
}
