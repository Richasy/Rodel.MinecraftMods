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
 * Sharp 0px contextual bar above the Hotbar rendering Experience (with centered shadowed level
 * numeral), Mount Jump charge, or Waypoint Locator ticks with zero layout recomputation.
 */
final class HudContextualBarNode extends UiNode<HudContextualBarNode> {
    static final float BAR_HEIGHT = 6f;
    static final float TOTAL_HEIGHT = 22f;
    private static final float OUTLINE_PX = 1.5f;
    private static final float LEVEL_FONT_SIZE = 15f;
    private static final float MARKER_WIDTH = 5f;
    private static final float MARKER_HEIGHT = 8f;
    private static final float ARROW_ICON_SIZE = 10f;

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
            bounds().bottom() - BAR_HEIGHT - OUTLINE_PX,
            bounds().width(),
            BAR_HEIGHT
        );

        int outerInk = HudOverlayNodes.boldInkContour(theme, 0.95f);
        canvas.surface(
            barRect.outset(OUTLINE_PX),
            radius,
            outerInk,
            outerInk,
            0f,
            0,
            BevelStyle.FLAT,
            0,
            0,
            0
        );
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

        switch (data.mode()) {
            case EXPERIENCE -> renderExperience(canvas, ctx, hud, barRect, radius);
            case JUMP -> renderJump(canvas, hud, barRect, radius);
            case LOCATOR -> renderLocator(canvas, theme, hud, barRect, radius);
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
        float fillW = Math.round(barRect.width() * data.progress());
        if (fillW > 0.5f) {
            Rect fillRect = new Rect(barRect.x(), barRect.y(), fillW, barRect.height());
            canvas.surface(fillRect, radius, hud.xpFill(), hud.xpFill(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            if (!ctx.theme().isHighContrast()) {
                int spec = ColorUtil.withAlpha(ctx.theme().ink(), 0.28f);
                canvas.surface(
                    new Rect(fillRect.x(), fillRect.y(), fillRect.width(), 1.5f),
                    radius,
                    spec,
                    spec,
                    0f,
                    0,
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
            }
        }
        if (data.showLevelText() && data.experienceLevel() > 0) {
            String levelText = Integer.toString(data.experienceLevel());
            float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, LEVEL_FONT_SIZE);
            float textY = barRect.y() - lineH - 2f;
            int haloColor = ctx.theme().isHighContrast()
                ? ctx.theme().surface()
                : HudOverlayNodes.boldInkContour(ctx.theme(), 0.96f);
            if ((haloColor >>> 24) > 0) {
                float d = 1.25f;
                float[][] offsets = {
                    {-d, 0f}, {d, 0f}, {0f, -d}, {0f, d},
                    {-d, -d}, {d, -d}, {-d, d}, {d, d}
                };
                for (float[] o : offsets) {
                    canvas.text(
                        levelText,
                        bounds().x() + o[0],
                        textY + o[1],
                        bounds().width(),
                        FontRole.UI_SEMIBOLD,
                        LEVEL_FONT_SIZE,
                        haloColor,
                        DrawCommand.TextAlign.CENTER,
                        false
                    );
                }
            }
            canvas.text(
                levelText,
                bounds().x(),
                textY,
                bounds().width(),
                FontRole.UI_SEMIBOLD,
                LEVEL_FONT_SIZE,
                hud.xpFill(),
                DrawCommand.TextAlign.CENTER,
                false
            );
        }
    }

    private void renderJump(SceneCanvas canvas, HudPalette hud, Rect barRect, float radius) {
        float fillW = Math.round(barRect.width() * data.progress());
        if (fillW > 0.5f) {
            Rect fillRect = new Rect(barRect.x(), barRect.y(), fillW, barRect.height());
            canvas.surface(fillRect, radius, hud.jumpFill(), hud.jumpFill(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
        for (int i = 1; i < 4; i++) {
            float tickX = Math.round(barRect.x() + barRect.width() * (i * 0.25f));
            Rect tick = new Rect(tickX, barRect.y(), 1.5f, barRect.height());
            int tickInk = hud.barBorder();
            canvas.surface(tick, radius, tickInk, tickInk, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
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
