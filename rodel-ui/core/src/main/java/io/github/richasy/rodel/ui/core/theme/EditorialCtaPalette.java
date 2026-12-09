package io.github.richasy.rodel.ui.core.theme;

/**
 * Connected RMCL-craftsmanship primary CTA palette (top-left L-glint + 4-sided raised/recessed bevel).
 */
public record EditorialCtaPalette(
    int fillTop,
    int fillBot,
    int fillHoverTop,
    int fillHoverBot,
    int fillPressedTop,
    int fillPressedBot,
    int ink,
    int metaInk,
    int metaInkHover,
    int border,
    int borderHover,
    int bevelHi,
    int bevelHiHover,
    int bevelLo,
    int bevelLoHover,
    int bevelPressedHi,
    int bevelPressedLo,
    int glint,
    int glintHover,
    int shadow
) {
    public static EditorialCtaPalette lerp(EditorialCtaPalette a, EditorialCtaPalette b, float t) {
        return new EditorialCtaPalette(
            ColorUtil.lerp(a.fillTop, b.fillTop, t),
            ColorUtil.lerp(a.fillBot, b.fillBot, t),
            ColorUtil.lerp(a.fillHoverTop, b.fillHoverTop, t),
            ColorUtil.lerp(a.fillHoverBot, b.fillHoverBot, t),
            ColorUtil.lerp(a.fillPressedTop, b.fillPressedTop, t),
            ColorUtil.lerp(a.fillPressedBot, b.fillPressedBot, t),
            ColorUtil.lerp(a.ink, b.ink, t),
            ColorUtil.lerp(a.metaInk, b.metaInk, t),
            ColorUtil.lerp(a.metaInkHover, b.metaInkHover, t),
            ColorUtil.lerp(a.border, b.border, t),
            ColorUtil.lerp(a.borderHover, b.borderHover, t),
            ColorUtil.lerp(a.bevelHi, b.bevelHi, t),
            ColorUtil.lerp(a.bevelHiHover, b.bevelHiHover, t),
            ColorUtil.lerp(a.bevelLo, b.bevelLo, t),
            ColorUtil.lerp(a.bevelLoHover, b.bevelLoHover, t),
            ColorUtil.lerp(a.bevelPressedHi, b.bevelPressedHi, t),
            ColorUtil.lerp(a.bevelPressedLo, b.bevelPressedLo, t),
            ColorUtil.lerp(a.glint, b.glint, t),
            ColorUtil.lerp(a.glintHover, b.glintHover, t),
            ColorUtil.lerp(a.shadow, b.shadow, t)
        );
    }
}
