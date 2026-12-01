package io.github.richasy.hearthharvest.content.building;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/** Enumerates the uncolored Canvas Sign plus all 16 dyed Canvas Sign variants. */
public enum CanvasSignColor {
    PLAIN(null, "", MapColor.TERRACOTTA_WHITE),
    WHITE(DyeColor.WHITE, "white_", MapColor.SNOW),
    ORANGE(DyeColor.ORANGE, "orange_", MapColor.COLOR_ORANGE),
    MAGENTA(DyeColor.MAGENTA, "magenta_", MapColor.COLOR_MAGENTA),
    LIGHT_BLUE(DyeColor.LIGHT_BLUE, "light_blue_", MapColor.COLOR_LIGHT_BLUE),
    YELLOW(DyeColor.YELLOW, "yellow_", MapColor.COLOR_YELLOW),
    LIME(DyeColor.LIME, "lime_", MapColor.COLOR_LIGHT_GREEN),
    PINK(DyeColor.PINK, "pink_", MapColor.COLOR_PINK),
    GRAY(DyeColor.GRAY, "gray_", MapColor.COLOR_GRAY),
    LIGHT_GRAY(DyeColor.LIGHT_GRAY, "light_gray_", MapColor.COLOR_LIGHT_GRAY),
    CYAN(DyeColor.CYAN, "cyan_", MapColor.COLOR_CYAN),
    PURPLE(DyeColor.PURPLE, "purple_", MapColor.COLOR_PURPLE),
    BLUE(DyeColor.BLUE, "blue_", MapColor.COLOR_BLUE),
    BROWN(DyeColor.BROWN, "brown_", MapColor.COLOR_BROWN),
    GREEN(DyeColor.GREEN, "green_", MapColor.COLOR_GREEN),
    RED(DyeColor.RED, "red_", MapColor.COLOR_RED),
    BLACK(DyeColor.BLACK, "black_", MapColor.COLOR_BLACK);

    private static final Set<DyeColor> DARK_BACKGROUNDS = Set.of(
        DyeColor.GRAY, DyeColor.PURPLE, DyeColor.BLUE, DyeColor.BROWN, DyeColor.GREEN, DyeColor.RED, DyeColor.BLACK
    );

    private final @Nullable DyeColor dyeColor;
    private final String prefix;
    private final MapColor mapColor;

    CanvasSignColor(@Nullable DyeColor dyeColor, String prefix, MapColor mapColor) {
        this.dyeColor = dyeColor;
        this.prefix = prefix;
        this.mapColor = mapColor;
    }

    public @Nullable DyeColor dyeColor() {
        return dyeColor;
    }

    public MapColor mapColor() {
        return mapColor;
    }

    public boolean isDarkBackground() {
        return dyeColor != null && DARK_BACKGROUNDS.contains(dyeColor);
    }

    public String standingId() {
        return prefix + "canvas_sign";
    }

    public String wallId() {
        return prefix + "canvas_wall_sign";
    }

    public String hangingId() {
        return prefix + "hanging_canvas_sign";
    }

    public String wallHangingId() {
        return prefix + "wall_hanging_canvas_sign";
    }
}
