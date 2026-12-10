package io.github.richasy.rodel.buildsim.core.tools;

/**
 * High-frequency architectural modeling tools bound to dedicated single-letter hotkeys so number
 * keys {@code 1}–{@code 9} stay dedicated to the bottom 9-slot block hotbar.
 */
public enum BuildTool {
    SELECT("select", "V"),
    PLACE("place", "B"),
    LINE_WALL("line_wall", "L"),
    BOX("box", "C"),
    BRUSH("brush", "U"),
    EYEDROPPER("eyedropper", "I"),
    COLUMN_GRID("column_grid", "T"),
    ROOF("roof", "O"),
    PASTE("paste", "Y");

    private final String id;
    private final String shortcut;

    BuildTool(String id, String shortcut) {
        this.id = id;
        this.shortcut = shortcut;
    }

    public String id() {
        return id;
    }

    public String shortcut() {
        return shortcut;
    }

    public enum FillStyle {
        SOLID,
        WALLS,
        HOLLOW
    }

    public enum BrushShape {
        SPHERE,
        CYLINDER,
        CUBE
    }

    public enum PlaceMode {
        /** Minecraft-standard mapping: LMB breaks, RMB places (RMB drag rotates camera). */
        MC_STANDARD,
        /** CAD-style swapped mapping: LMB places (with guarded flat drag), RMB breaks. */
        CAD_SWAP
    }

    public enum PlaceFacing {
        AUTO,
        NORTH,
        EAST,
        SOUTH,
        WEST,
        UP,
        DOWN
    }

    public enum PlaceHalf {
        AUTO,
        BOTTOM,
        TOP
    }

    public enum PlaceOpen {
        CLOSED,
        OPEN
    }

    public enum BrushAction {
        ADD,
        CARVE,
        PAINT,
        FLATTEN
    }

    public enum BrushMask {
        ALL,
        AIR_ONLY,
        SOLID_ONLY,
        TARGET_BLOCK
    }

    public enum StackDirection {
        POS_X(1, 0, 0, "+X"),
        NEG_X(-1, 0, 0, "-X"),
        POS_Y(0, 1, 0, "+Y"),
        NEG_Y(0, -1, 0, "-Y"),
        POS_Z(0, 0, 1, "+Z"),
        NEG_Z(0, 0, -1, "-Z");

        private final int dx;
        private final int dy;
        private final int dz;
        private final String label;

        StackDirection(int dx, int dy, int dz, String label) {
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
            this.label = label;
        }

        public int dx() {
            return dx;
        }

        public int dy() {
            return dy;
        }

        public int dz() {
            return dz;
        }

        public String label() {
            return label;
        }
    }
}
