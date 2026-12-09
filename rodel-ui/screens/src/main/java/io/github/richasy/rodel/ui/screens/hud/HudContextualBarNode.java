package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.HudPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;

/**
 * Contextual horizontal bar above the Hotbar rendering Experience and Mount Jump progress as
 * segmented sculpted 3D jade/amber gemstone dashes aligned with the hotbar slot rhythm, plus the
 * Waypoint Locator compass strip with zero layout recomputation.
 */
final class HudContextualBarNode extends UiNode<HudContextualBarNode> {
    static final float BAR_HEIGHT = 8f;
    static final float TOTAL_HEIGHT = 14f;
    static final int SEGMENT_COUNT = 18;
    private static final float SEGMENT_GAP = 4f;
    private static final float OUTLINE_PX = 1.5f;
    private static final float LEVEL_FONT_SIZE = 16f;
    private static final float MARKER_WIDTH = 5f;
    private static final float MARKER_HEIGHT = 8f;
    private static final float ARROW_ICON_SIZE = 10f;
    // Exact integer discrete 2px circular kernel for a crisp bold-outlined numeral with zero rounding ghosting.
    private static final float[][] BOLD_OUTLINE_OFFSETS = {
        {-2f, 0f}, {2f, 0f}, {0f, -2f}, {0f, 2f},
        {-1f, -1f}, {1f, -1f}, {-1f, 1f}, {1f, 1f},
        {-1f, 0f}, {1f, 0f}, {0f, -1f}, {0f, 1f}
    };

    private HudState.ContextualBarData data = HudState.ContextualBarData.EMPTY;

    HudContextualBarNode() {
        size(HudView.CORE_WIDTH, TOTAL_HEIGHT);
    }

    void updateData(HudState.ContextualBarData next) {
        if (!data.equals(next)) {
            this.data = next;
            markVisualDirty();
        }
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        if (!data.isActive() || bounds().isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        HudPalette hud = theme.hud();
        float radius = theme.cornerRadius();
        Rect barRect = new Rect(
            bounds().x(),
            bounds().y() + (bounds().height() - BAR_HEIGHT) * 0.5f,
            bounds().width(),
            BAR_HEIGHT
        );

        switch (data.mode()) {
            case EXPERIENCE -> renderExperience(canvas, ctx, hud, barRect, radius);
            case JUMP -> renderSegmentedGemBar(canvas, theme, barRect, radius, data.progress(), hud.jumpFill());
            case LOCATOR -> {
                int outerInk = HudOverlayNodes.boldInkContour(theme, 0.95f);
                emitFlat(canvas, barRect.outset(OUTLINE_PX), radius, outerInk);
                canvas.surface(
                    barRect,
                    radius,
                    hud.barTrack(),
                    hud.barTrack(),
                    1f,
                    hud.barBorder(),
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
                renderLocator(canvas, theme, hud, barRect, radius);
            }
            case NONE -> {}
        }
    }

    private void renderExperience(
        SceneCanvas canvas,
        UiContext ctx,
        HudPalette hud,
        Rect barRect,
        float radius
    ) {
        UiTheme theme = ctx.theme();
        renderSegmentedGemBar(canvas, theme, barRect, radius, data.progress(), hud.xpFill());
        if (data.showLevelText() && data.experienceLevel() > 0) {
            String levelText = Integer.toString(data.experienceLevel());
            float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_BOLD, LEVEL_FONT_SIZE);
            float barCenterY = barRect.y() + barRect.height() * 0.5f;
            float textY = Math.round(barCenterY - lineH * 0.5f) - 1f;
            int haloColor = theme.isHighContrast()
                ? theme.surface()
                : HudOverlayNodes.boldInkContour(theme, 1.0f);
            if ((haloColor >>> 24) > 0) {
                for (float[] o : BOLD_OUTLINE_OFFSETS) {
                    canvas.text(
                        levelText,
                        bounds().x() + o[0],
                        textY + o[1],
                        bounds().width(),
                        FontRole.UI_BOLD,
                        LEVEL_FONT_SIZE,
                        haloColor,
                        DrawCommand.TextAlign.CENTER,
                        false
                    );
                }
            }
            int levelInk = theme.isHighContrast()
                ? hud.xpFill()
                : ColorUtil.lerp(hud.xpFill(), theme.bevelHighlight(), theme.isLight() ? 0.34f : 0.38f);
            canvas.text(
                levelText,
                bounds().x(),
                textY,
                bounds().width(),
                FontRole.UI_BOLD,
                LEVEL_FONT_SIZE,
                levelInk,
                DrawCommand.TextAlign.CENTER,
                false
            );
        }
    }

    /**
     * Renders 18 dashed, individually outlined sculpted 3D jade/gemstone segments aligned cleanly
     * to the 428px core width (each pair of 20px jade tiles + 4px gaps matches one 48px slot pitch).
     */
    private void renderSegmentedGemBar(
        SceneCanvas canvas,
        UiTheme theme,
        Rect barRect,
        float radius,
        float progress,
        int gemBaseColor
    ) {
        float totalGap = SEGMENT_GAP * (SEGMENT_COUNT - 1);
        float segW = (barRect.width() - totalGap) / SEGMENT_COUNT;
        float clampedProgress = Math.max(0f, Math.min(1f, progress));
        float scaled = clampedProgress * SEGMENT_COUNT;
        int inkOutline = HudOverlayNodes.boldInkContour(theme, 0.98f);
        int segOutline = theme.isLight()
            ? ColorUtil.lerp(theme.edge(), theme.ink(), 0.36f)
            : inkOutline;
        float segOutlinePx = theme.isLight() ? 1.0f : OUTLINE_PX;
        int brightHighlight = theme.bevelHighlight();
        HudPalette hud = theme.hud();

        int emptyTop = theme.isLight()
            ? ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.edge(), 0.36f), 0.92f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), inkOutline, 0.52f), 0.88f);
        int emptyBot = theme.isLight()
            ? ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.edge(), 0.18f), 0.92f)
            : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), inkOutline, 0.34f), 0.88f);

        // Translucent carved jade optical layers: bright celadon top -> deep imperial jade base + luminous core.
        int jadeTop = ColorUtil.lerp(gemBaseColor, brightHighlight, theme.isLight() ? 0.28f : 0.24f);
        int jadeBot = ColorUtil.lerp(gemBaseColor, inkOutline, theme.isLight() ? 0.34f : 0.42f);
        int jadeCoreGlow = ColorUtil.withAlpha(
            ColorUtil.lerp(gemBaseColor, brightHighlight, 0.62f),
            theme.isLight() ? 0.52f : 0.56f
        );
        int jadeSpec = ColorUtil.withAlpha(
            ColorUtil.lerp(gemBaseColor, brightHighlight, 0.82f),
            theme.isLight() ? 0.90f : 0.92f
        );
        int jadeGlint = ColorUtil.withAlpha(brightHighlight, 0.92f);
        int jadeShade = ColorUtil.withAlpha(ColorUtil.lerp(gemBaseColor, inkOutline, 0.62f), 0.88f);

        for (int i = 0; i < SEGMENT_COUNT; i++) {
            float sx = barRect.x() + i * (segW + SEGMENT_GAP);
            Rect seg = new Rect(sx, barRect.y(), segW, barRect.height());
            float segFill = Math.max(0f, Math.min(1f, scaled - i));

            if (theme.isHighContrast()) {
                canvas.surface(
                    seg,
                    radius,
                    hud.barTrack(),
                    hud.barTrack(),
                    1.5f,
                    hud.barBorder(),
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
                if (segFill > 0.02f) {
                    float fw = Math.max(2f, (seg.width() - 2f) * segFill);
                    emitFlat(
                        canvas,
                        new Rect(seg.x() + 1f, seg.y() + 1f, fw, Math.max(1f, seg.height() - 2f)),
                        radius,
                        gemBaseColor
                    );
                }
                continue;
            }

            // 1. Grounded subtle drop shadow + theme-calibrated outline separating each dashed tile cleanly.
            emitFlat(
                canvas,
                new Rect(seg.x() - segOutlinePx, seg.y() - segOutlinePx + 1.25f, seg.width() + segOutlinePx * 2f, seg.height() + segOutlinePx * 2f),
                radius,
                ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.18f : 0.45f)
            );
            emitFlat(canvas, seg.outset(segOutlinePx), radius, segOutline);

            // 2. Carved dark recessed socket bed inside each dash segment.
            canvas.surface(seg, radius, emptyTop, emptyBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            emitFlat(
                canvas,
                new Rect(seg.x(), seg.y(), seg.width(), 1.5f),
                radius,
                ColorUtil.withAlpha(segOutline, theme.isLight() ? 0.22f : 0.48f)
            );
            emitFlat(
                canvas,
                new Rect(seg.x(), seg.bottom() - 1.0f, seg.width(), 1.0f),
                radius,
                ColorUtil.withAlpha(brightHighlight, theme.isLight() ? 0.55f : 0.16f)
            );

            // 3. Sculpted 3D translucent emerald-jade gemstone piece inlaid into active segments.
            if (segFill > 0.02f) {
                float fw = Math.min(seg.width(), Math.max(2.5f, seg.width() * segFill));
                Rect gem = new Rect(seg.x(), seg.y(), fw, seg.height());
                canvas.surface(gem, radius, jadeTop, jadeBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

                // Translucent inner jade subsurface scattering glow ("water-drop" luminous core).
                if (gem.width() >= 4f) {
                    emitFlat(
                        canvas,
                        new Rect(gem.x() + 1.5f, gem.y() + 3.5f, Math.max(1f, gem.width() - 3f), 2.5f),
                        radius,
                        jadeCoreGlow
                    );
                }
                // Crisp cut-stone top & left specular bevel facets.
                emitFlat(canvas, new Rect(gem.x(), gem.y(), gem.width(), 1.5f), radius, jadeSpec);
                emitFlat(canvas, new Rect(gem.x(), gem.y(), 1.5f, gem.height()), radius, ColorUtil.withAlpha(jadeSpec, 0.82f));
                // Polished top-left gemstone specular glint.
                emitFlat(canvas, new Rect(gem.x() + 1.5f, gem.y() + 1.0f, Math.min(4.5f, Math.max(1f, gem.width() - 2f)), 1.25f), radius, jadeGlint);
                // Sculpted deep jade bottom & right thickness bevel facets.
                emitFlat(canvas, new Rect(gem.x(), gem.bottom() - 1.5f, gem.width(), 1.5f), radius, jadeShade);
                emitFlat(canvas, new Rect(gem.right() - 1.25f, gem.y() + 1.5f, 1.25f, Math.max(0f, gem.height() - 1.5f)), radius, jadeShade);

                // Luminous jade leading-edge catchlight on partially filled frontier segment.
                if (segFill < 0.98f) {
                    emitFlat(
                        canvas,
                        new Rect(gem.right() - 1.25f, gem.y() + 1.0f, 1.25f, Math.max(1f, gem.height() - 2.0f)),
                        radius,
                        jadeGlint
                    );
                }
            }
        }
    }

    private static void emitFlat(SceneCanvas canvas, Rect rect, float radius, int color) {
        if (rect.isEmpty() || ((color >>> 24) & 0xFF) == 0) {
            return;
        }
        canvas.surface(rect, radius, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }

    private void renderLocator(
        SceneCanvas canvas,
        UiTheme theme,
        HudPalette hud,
        Rect barRect,
        float radius
    ) {
        int trackWash = ColorUtil.withAlpha(hud.locatorFill(), theme.isHighContrast() ? 0.35f : 0.18f);
        canvas.surface(barRect, radius, trackWash, trackWash, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

        float centerX = Math.round(barRect.x() + barRect.width() * 0.5f);
        Rect cardinal = new Rect(centerX, barRect.y() - 1f, 1f, barRect.height() + 2f);
        canvas.surface(cardinal, radius, hud.barBorder(), hud.barBorder(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);

        for (HudState.LocatorMarker marker : data.locatorMarkers()) {
            float mx = Math.round(barRect.x() + marker.normalizedX() * barRect.width());
            int markerColor = resolveLocatorMarkerColor(theme, marker.styleIndex());
            Rect tick = new Rect(
                mx - MARKER_WIDTH * 0.5f,
                barRect.y() - (MARKER_HEIGHT - barRect.height()) * 0.5f,
                MARKER_WIDTH,
                MARKER_HEIGHT
            );
            canvas.surface(tick, radius, markerColor, markerColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

            if (marker.above()) {
                canvas.icon(
                    IconId.ARROW_UP,
                    mx - ARROW_ICON_SIZE * 0.5f,
                    tick.y() - ARROW_ICON_SIZE - 1f,
                    ARROW_ICON_SIZE,
                    markerColor,
                    false
                );
            }
            if (marker.below()) {
                canvas.icon(
                    IconId.ARROW_DOWN,
                    mx - ARROW_ICON_SIZE * 0.5f,
                    tick.bottom() + 1f,
                    ARROW_ICON_SIZE,
                    markerColor,
                    false
                );
            }
        }
    }

    private static int resolveLocatorMarkerColor(UiTheme theme, int styleIndex) {
        int index = Math.floorMod(styleIndex, 5);
        return switch (index) {
            case 0 -> theme.hud().locatorFill();
            case 1 -> theme.semantics().info();
            case 2 -> theme.semantics().warning();
            case 3 -> theme.semantics().success();
            default -> theme.semantics().critical();
        };
    }
}
