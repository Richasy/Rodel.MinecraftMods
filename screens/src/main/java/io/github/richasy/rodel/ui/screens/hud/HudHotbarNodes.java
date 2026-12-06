package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.EditorialCtaPalette;
import io.github.richasy.rodel.ui.core.theme.HudPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.AnchorSlot;

/**
 * Symmetric architectural hotbar tray, recessed slot wells, and Title-Screen-sibling raised
 * active selection frame with crisp equal-margin 4-sided bevels.
 */
final class HudHotbarNodes {
    static final float TRAY_PAD_X = 4f;
    static final float TRAY_PAD_TOP = 4f;
    static final float TRAY_PAD_BOTTOM = 4f;
    static final float PLINTH_DEPTH = 0f;
    static final float TRAY_OUTLINE = 1.5f;
    static final float ACTIVE_FRAME_OUTSET_X = 2.0f;
    static final float ACTIVE_FRAME_THICKNESS = 3.0f;

    private HudHotbarNodes() {}

    /**
     * Symmetric architectural tray housing either the 9-slot main hotbar or the 1-slot offhand
     * companion dock with crisp equal-thickness 4-sided studio bevels and theme-calibrated border.
     */
    static final class HudHotbarTrayNode extends UiNode<HudHotbarTrayNode> {
        HudHotbarTrayNode(int slotCount) {
            padding(TRAY_PAD_X, TRAY_PAD_TOP, TRAY_PAD_X, TRAY_PAD_BOTTOM);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            float radius = theme.cornerRadius();
            Rect trayRect = bounds();

            if (theme.isHighContrast()) {
                canvas.surface(
                    trayRect,
                    radius,
                    theme.surface(),
                    theme.surface(),
                    2.0f,
                    theme.edge(),
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
                return;
            }

            int inkContour = HudOverlayNodes.boldInkContour(theme, 1.0f);
            EditorialCtaPalette cta = theme.editorialCta();
            int outerBorder = theme.isLight()
                ? ColorUtil.lerp(theme.edge(), theme.ink(), 0.28f)
                : inkContour;

            // 1. Soft grounded studio contact drop shadow (never heavy solid black block in Light mode).
            canvas.shadow(
                trayRect.outset(TRAY_OUTLINE),
                radius,
                9f,
                0f,
                0f,
                3f,
                ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.24f : 0.72f),
                false,
                false
            );

            // 2. Crisp symmetric 4-sided outer frame border (slate-silver in Light, deep ink in Dark).
            emitFlat(canvas, trayRect.outset(TRAY_OUTLINE), radius, outerBorder);

            // 3. Symmetric architectural stone/porcelain tray body with studio top-to-bottom tone.
            int deckTop = theme.isLight()
                ? ColorUtil.withAlpha(theme.surface(), 0.97f)
                : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.ink(), 0.15f), 0.96f);
            int deckBot = theme.isLight()
                ? ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.edge(), 0.18f), 0.97f)
                : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.ink(), 0.04f), 0.96f);
            canvas.surface(trayRect, radius, deckTop, deckBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

            // 4. Crisp symmetric 4-sided raised studio bevels (top/left catchlight + bottom/right shade).
            int topBevel = ColorUtil.withAlpha(
                theme.isLight() ? theme.bevelHighlight() : cta.bevelHi(),
                theme.isLight() ? 0.96f : 0.40f
            );
            int botBevel = theme.isLight()
                ? ColorUtil.withAlpha(ColorUtil.lerp(theme.edge(), theme.ink(), 0.22f), 0.52f)
                : ColorUtil.withAlpha(inkContour, 0.54f);
            emitFlat(canvas, new Rect(trayRect.x(), trayRect.y(), trayRect.width(), 1.5f), radius, topBevel);
            emitFlat(canvas, new Rect(trayRect.x(), trayRect.y(), 1.5f, trayRect.height()), radius, ColorUtil.withAlpha(topBevel, 0.76f));
            emitFlat(canvas, new Rect(trayRect.x(), trayRect.bottom() - 1.5f, trayRect.width(), 1.5f), radius, botBevel);
            emitFlat(canvas, new Rect(trayRect.right() - 1.5f, trayRect.y(), 1.5f, trayRect.height()), radius, ColorUtil.withAlpha(botBevel, 0.84f));
        }
    }

    /**
     * Individual 44x44 deeply carved recessed slot well inside the sculpted 3D hotbar plinth,
     * emitting an atomic {@link io.github.richasy.rodel.ui.core.scene.DrawCommand.AnchorMarker}.
     */
    static final class HudSlotNode extends AnchorSlot {
        HudSlotNode(String anchorId) {
            super(anchorId);
            size(HudView.HOTBAR_SLOT_SIZE, HudView.HOTBAR_SLOT_SIZE).shrink(0f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            HudPalette hud = theme.hud();
            float radius = theme.cornerRadius();

            if (theme.isHighContrast()) {
                canvas.surface(
                    bounds(),
                    radius,
                    hud.slotFill(),
                    hud.slotFill(),
                    1.5f,
                    hud.slotBorder(),
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
                super.render(canvas, ctx);
                return;
            }

            int ink = HudOverlayNodes.boldInkContour(theme, 1.0f);
            int cavityTop = theme.isLight()
                ? ColorUtil.lerp(theme.surface(), theme.edge(), 0.34f)
                : ColorUtil.lerp(theme.surface(), ink, 0.52f);
            int cavityBot = theme.isLight()
                ? ColorUtil.lerp(theme.surface(), theme.edge(), 0.16f)
                : ColorUtil.lerp(theme.surface(), ink, 0.30f);
            int wellBorder = theme.isLight()
                ? ColorUtil.withAlpha(ColorUtil.lerp(theme.edge(), theme.ink(), 0.18f), 0.72f)
                : ColorUtil.withAlpha(ink, 0.76f);
            int shadowTint = theme.isLight()
                ? ColorUtil.lerp(theme.edge(), theme.ink(), 0.22f)
                : ink;

            // Recessed carved stone cavity with top-left interior depth shadow & bottom-right catchlight.
            canvas.surface(
                bounds(),
                radius,
                cavityTop,
                cavityBot,
                1f,
                wellBorder,
                BevelStyle.INSET,
                ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.85f : 0.22f),
                ColorUtil.withAlpha(shadowTint, theme.isLight() ? 0.30f : 0.64f),
                0
            );
            // Directional top-left carved interior cast shadow + bottom-right inner catchlight lip.
            Rect inner = new Rect(bounds().x() + 1f, bounds().y() + 1f, Math.max(0f, bounds().width() - 2f), Math.max(0f, bounds().height() - 2f));
            int castShadow = ColorUtil.withAlpha(shadowTint, theme.isLight() ? 0.20f : 0.48f);
            int innerCatch = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.90f : 0.24f);
            emitFlat(
                canvas,
                new Rect(inner.x(), inner.y(), inner.width(), 2.5f),
                radius,
                castShadow
            );
            emitFlat(
                canvas,
                new Rect(inner.x(), inner.y() + 2.5f, 2.0f, Math.max(0f, inner.height() - 2.5f)),
                radius,
                ColorUtil.withAlpha(castShadow, 0.72f)
            );
            emitFlat(
                canvas,
                new Rect(inner.x(), inner.bottom() - 1.5f, inner.width(), 1.5f),
                radius,
                innerCatch
            );
            emitFlat(
                canvas,
                new Rect(inner.right() - 1.5f, inner.y(), 1.5f, inner.height()),
                radius,
                ColorUtil.withAlpha(innerCatch, 0.75f)
            );
            super.render(canvas, ctx);
        }
    }

    /**
     * Gliding Title-Screen-sibling elevated 3D pop-up active slot block animated via
     * {@link SpringMotion} strictly during painting (0 Taffy layout recomputations): physically
     * lifts proud above the resting tray with its own 3D bottom extrusion lip, warm alabaster/slate
     * raised bevel frame, top-left architectural L-glint, and chunky bold graphic ink outer contour.
     */
    static final class HudHotbarSelectionNode extends UiNode<HudHotbarSelectionNode> {
        private final SpringMotion selectionSpring = new SpringMotion(0f, SpringSpec.SNAPPY);
        private boolean initialized;

        HudHotbarSelectionNode() {
            absolute().left(0f).top(0f).fillSize();
        }

        void updateSelection(int selectedSlot, float visualSlot) {
            if (!initialized) {
                selectionSpring.snap(visualSlot);
                selectionSpring.setTarget(selectedSlot);
                initialized = true;
                markVisualDirty();
                return;
            }
            float previousTarget = selectionSpring.target();
            selectionSpring.setTarget(selectedSlot);
            if (Math.abs(previousTarget - selectedSlot) > 0.001f) {
                markVisualDirty();
            }
        }

        void reset() {
            initialized = false;
        }

        float currentVisualSlot() {
            return selectionSpring.value();
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            if (selectionSpring.advance(deltaSeconds, instant)) {
                markVisualDirty();
            }
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (bounds().isEmpty()) {
                return;
            }
            float clampedSlot = Math.max(0f, Math.min(HudView.HOTBAR_SLOT_COUNT - 1, selectionSpring.value()));
            float pitch = HudView.HOTBAR_SLOT_SIZE + HudView.HOTBAR_SLOT_GAP;
            Rect slotRect = new Rect(
                bounds().x() + clampedSlot * pitch,
                bounds().y(),
                HudView.HOTBAR_SLOT_SIZE,
                HudView.HOTBAR_SLOT_SIZE
            );
            UiTheme theme = ctx.theme();
            HudPalette hud = theme.hud();
            float radius = theme.cornerRadius();

            if (theme.isHighContrast()) {
                canvas.surface(
                    slotRect.outset(1.5f),
                    radius,
                    hud.slotActiveFill(),
                    hud.slotActiveFill(),
                    2.5f,
                    hud.slotActiveBorder(),
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
                return;
            }

            EditorialCtaPalette cta = theme.editorialCta();
            int inkContour = HudOverlayNodes.boldInkContour(theme, 1.0f);

            // Symmetric Title-Screen raised active frame wrapping the slot evenly on all 4 sides.
            Rect frameFace = new Rect(
                slotRect.x() - ACTIVE_FRAME_OUTSET_X,
                slotRect.y() - ACTIVE_FRAME_OUTSET_X,
                slotRect.width() + ACTIVE_FRAME_OUTSET_X * 2f,
                slotRect.height() + ACTIVE_FRAME_OUTSET_X * 2f
            );
            float activeOutline = theme.isLight() ? 1.0f : 1.5f;
            int activeBorderColor = theme.isLight()
                ? ColorUtil.lerp(cta.fillBot(), theme.ink(), 0.25f)
                : inkContour;

            // 1. Subtle studio elevation shadow separating the active tile from neighboring slots.
            canvas.shadow(
                frameFace.outset(activeOutline),
                radius,
                7f,
                0f,
                0f,
                2f,
                ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.28f : 0.78f),
                false,
                false
            );

            // 2. Crisp symmetric outer contour around the raised active frame.
            emitFlat(canvas, frameFace.outset(activeOutline), radius, activeBorderColor);

            // 3. Recessed luminous interior item window (keeps the 3D Minecraft item vivid & unobstructed).
            Rect innerWindow = new Rect(
                frameFace.x() + ACTIVE_FRAME_THICKNESS,
                frameFace.y() + ACTIVE_FRAME_THICKNESS,
                Math.max(0f, frameFace.width() - ACTIVE_FRAME_THICKNESS * 2f),
                Math.max(0f, frameFace.height() - ACTIVE_FRAME_THICKNESS * 2f)
            );
            int windowTop = theme.isLight()
                ? ColorUtil.withAlpha(theme.bevelHighlight(), 0.95f)
                : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), cta.fillTop(), 0.14f), 0.90f);
            int windowBot = theme.isLight()
                ? ColorUtil.withAlpha(theme.surface(), 0.95f)
                : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), inkContour, 0.22f), 0.92f);
            canvas.surface(innerWindow, radius, windowTop, windowBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

            // 4. Sculpted 3D Title-Screen raised alabaster/slate bezel frame (4 solid walls around window).
            int rimTop = cta.fillTop();
            int rimBot = cta.fillBot();
            float t = ACTIVE_FRAME_THICKNESS;
            // Top & bottom walls
            emitFlat(canvas, new Rect(frameFace.x(), frameFace.y(), frameFace.width(), t), radius, rimTop);
            emitFlat(canvas, new Rect(frameFace.x(), frameFace.bottom() - t, frameFace.width(), t), radius, rimBot);
            // Left & right walls (gradient from rimTop -> rimBot)
            canvas.surface(
                new Rect(frameFace.x(), frameFace.y() + t, t, Math.max(0f, frameFace.height() - t * 2f)),
                radius,
                rimTop,
                rimBot,
                0f,
                0,
                BevelStyle.FLAT,
                0,
                0,
                0
            );
            canvas.surface(
                new Rect(frameFace.right() - t, frameFace.y() + t, t, Math.max(0f, frameFace.height() - t * 2f)),
                radius,
                rimTop,
                rimBot,
                0f,
                0,
                BevelStyle.FLAT,
                0,
                0,
                0
            );

            // 5. Crisp studio bevel highlights on top/left & shade on right/bottom of the raised bezel.
            int bevHi = ColorUtil.withAlpha(cta.bevelHi(), theme.isLight() ? 0.58f : 0.98f);
            int bevLo = ColorUtil.withAlpha(cta.bevelLo(), theme.isLight() ? 0.85f : 0.82f);
            emitFlat(canvas, new Rect(frameFace.x(), frameFace.y(), frameFace.width(), 1.5f), radius, bevHi);
            emitFlat(canvas, new Rect(frameFace.x(), frameFace.y(), 1.5f, frameFace.height()), radius, ColorUtil.withAlpha(bevHi, 0.78f));
            emitFlat(canvas, new Rect(frameFace.right() - 1.5f, frameFace.y() + 1.5f, 1.5f, frameFace.height() - 1.5f), radius, bevLo);
            emitFlat(canvas, new Rect(frameFace.x() + 1.5f, frameFace.bottom() - 1.5f, frameFace.width() - 1.5f, 1.5f), radius, bevLo);

            // 6. Signature Title-Screen top-left architectural L-glint on the raised active block!
            int glint = ColorUtil.withAlpha(cta.glint(), theme.isLight() ? 0.90f : 1.0f);
            float gx = frameFace.x() + 1.5f;
            float gy = frameFace.y() + 1.5f;
            emitFlat(canvas, new Rect(gx, gy, 9f, 1.5f), radius, glint);
            emitFlat(canvas, new Rect(gx, gy, 1.5f, 9f), radius, glint);

            // Subtle recessed interior depth shadow inside the sculpted bezel window.
            emitFlat(
                canvas,
                new Rect(innerWindow.x() + 1f, innerWindow.y() + 1f, Math.max(0f, innerWindow.width() - 2f), 2.0f),
                radius,
                ColorUtil.withAlpha(theme.isLight() ? theme.edge() : inkContour, theme.isLight() ? 0.36f : 0.42f)
            );
            emitFlat(
                canvas,
                new Rect(innerWindow.x() + 1f, innerWindow.y() + 3f, 1.5f, Math.max(0f, innerWindow.height() - 4f)),
                radius,
                ColorUtil.withAlpha(theme.isLight() ? theme.edge() : inkContour, theme.isLight() ? 0.24f : 0.30f)
            );

            // Crisp dark ink hairline defining the inner edge of the raised frame window.
            canvas.surface(
                innerWindow,
                radius,
                0,
                0,
                1.2f,
                ColorUtil.withAlpha(activeBorderColor, theme.isLight() ? 0.72f : 0.88f),
                BevelStyle.FLAT,
                0,
                0,
                0
            );
        }
    }

    private static void emitFlat(SceneCanvas canvas, Rect rect, float radius, int color) {
        if (rect.isEmpty() || ((color >>> 24) & 0xFF) == 0) {
            return;
        }
        canvas.surface(rect, radius, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }
}
