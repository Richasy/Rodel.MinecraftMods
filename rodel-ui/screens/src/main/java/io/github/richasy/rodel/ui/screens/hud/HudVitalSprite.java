package io.github.richasy.rodel.ui.screens.hud;

/**
 * Fixed catalog of 3D micro-relief survival vital sprites baked once per theme into a single
 * premultiplied-alpha GPU atlas ({@code 8 x 4} grid of {@code 64 x 64} cells = {@code 512 x 256}).
 */
public enum HudVitalSprite {
    // Row 0: standard, hardcore, and absorption hearts
    HEART_EMPTY(0, 0),
    HEART_FULL(1, 0),
    HEART_HALF(2, 0),
    HEART_HARDCORE_FULL(3, 0),
    HEART_HARDCORE_HALF(4, 0),
    HEART_ABSORPTION_FULL(5, 0),
    HEART_ABSORPTION_HALF(6, 0),
    HEART_BLINKING_EMPTY(7, 0),

    // Row 1: status-afflicted, frozen, and mount hearts
    HEART_POISON_FULL(0, 1),
    HEART_POISON_HALF(1, 1),
    HEART_WITHER_FULL(2, 1),
    HEART_WITHER_HALF(3, 1),
    HEART_FROZEN_FULL(4, 1),
    HEART_FROZEN_HALF(5, 1),
    HEART_MOUNT_FULL(6, 1),
    HEART_MOUNT_HALF(7, 1),

    // Row 2: armor breastplates and damage-flash hearts
    ARMOR_EMPTY(0, 2),
    ARMOR_FULL(1, 2),
    ARMOR_HALF(2, 2),
    HEART_FULL_FLASH(3, 2),
    HEART_HALF_FLASH(4, 2),
    // 3D miniature telemetry emblems sharing the exact same 8x4 GPU voxel atlas
    TELEMETRY_COMPASS(5, 2),
    TELEMETRY_SUN(6, 2),
    TELEMETRY_RAIN(7, 2),

    // Row 3: hunger drumsticks and crystal air bubbles
    FOOD_EMPTY(0, 3),
    FOOD_FULL(1, 3),
    FOOD_HALF(2, 3),
    FOOD_HUNGER_FULL(3, 3),
    FOOD_HUNGER_HALF(4, 3),
    AIR_FULL(5, 3),
    AIR_POPPING(6, 3),
    TELEMETRY_STORM(7, 3);

    public static final int ATLAS_COLS = 8;
    public static final int ATLAS_ROWS = 4;
    public static final int CELL_SIZE_PX = 64;
    public static final int ATLAS_WIDTH_PX = ATLAS_COLS * CELL_SIZE_PX;
    public static final int ATLAS_HEIGHT_PX = ATLAS_ROWS * CELL_SIZE_PX;

    private final int col;
    private final int row;

    HudVitalSprite(int col, int row) {
        this.col = col;
        this.row = row;
    }

    public int col() {
        return col;
    }

    public int row() {
        return row;
    }
}
