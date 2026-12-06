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
 * Sculpted 3D miniature plinth hotbar tray, recessed carved slot wells, elevated Title-Screen-style
 * pop-up active tile with bold graphic ink contour, and borderless progressive bottom-edge atmosphere.
 */
final class HudHotbarNodes {
    static final float TRAY_PAD_X = 6f;
    static final float TRAY_PAD_TOP = 5f;
    static final float TRAY_PAD_BOTTOM = 5f;
    static final float PLINTH_DEPTH = 8f;
    static final float BOLD_INK_OUTLINE = 3.0f;
    static final float ACTIVE_LIFT_Y = 5.0f;
    static final float ACTIVE_FRONT_LIP = 5.0f;
    static final float ACTIVE_FRAME_OUTSET_X = 2.5f;
    static final float ACTIVE_FRAME_THICKNESS = 3.5f;

    private HudHotbarNodes() {}

    /**
     * Full-width, edge-anchored progressive bottom-edge optical atmosphere (Title-Screen progressive
     * blur sibling): fades seamlessly from 100% sharp transparent world to subtle creamy optical
     * depth along the bottom edge with zero rectangular box boundary.
     */
    static final class HudBottomAtmosphereNode extends UiNode<HudBottomAtmosphereNode> {
        static final float GRADIENT_HEIGHT = 180f;

        HudBottomAtmosphereNode() {
            absolute().left(0f).right(0f).bottom(0f).height(GRADIENT_HEIGHT);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            if (theme.isHighContrast()) {
                return;
            }
            HudPalette hud = theme.hud();
            float maxTint = 0.24f;
            // Negative featherPx selects edge-anchored borderless progressive bottom atmosphere mode.
            canvas.localBlur(bounds(), -1f, 0.78f, hud.blurTint(), maxTint, theme.isLight());
        }
    }

    /**
     * Sculpted 3D architectural plinth tray housing either the 9-slot main hotbar or the 1-slot
     * offhand mini-pedestal, wrapped in a unified bold graphic ink outer contour with physical 3D
     * extruded front thickness and carved stone-block seam grooves.
     */
    static final class HudHotbarTrayNode extends UiNode<HudHotbarTrayNode> {
        private final int slotCount;

        HudHotbarTrayNode(int slotCount) {
            this.slotCount = Math.max(1, slotCount);
            padding(TRAY_PAD_X, TRAY_PAD_TOP, TRAY_PAD_X, TRAY_PAD_BOTTOM + PLINTH_DEPTH);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            float radius = theme.cornerRadius();
            Rect fullPlinth = bounds();
            float deckH = Math.max(4f, fullPlinth.height() - PLINTH_DEPTH);
            Rect deckRect = new Rect(fullPlinth.x(), fullPlinth.y(), fullPlinth.width(), deckH);
            Rect wallRect = new Rect(fullPlinth.x(), deckRect.bottom(), fullPlinth.width(), PLINTH_DEPTH);

            if (theme.isHighContrast()) {
                canvas.surface(
                    deckRect,
                    radius,
                    theme.surface(),
                    theme.surface(),
                    BOLD_INK_OUTLINE,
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

            // 1. Grounded studio contact drop shadow beneath the sculpted plinth.
            canvas.shadow(
                fullPlinth.outset(BOLD_INK_OUTLINE),
                radius,
                13f,
                0f,
                0f,
                6f,
                ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.44f : 0.78f),
                false,
                false
            );

            // 2. Unified chunky bold graphic ink outer contour wrapping top deck + 3D extruded wall.
            emitFlat(canvas, fullPlinth.outset(BOLD_INK_OUTLINE), radius, inkContour);

            // 3. Sculpted top architectural stone/slate deck.
            int deckTop = theme.isLight()
                ? ColorUtil.withAlpha(theme.surface(), 0.96f)
                : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.ink(), 0.15f), 0.96f);
            int deckBot = theme.isLight()
                ? ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.edge(), 0.22f), 0.96f)
                : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.ink(), 0.05f), 0.96f);
            canvas.surface(deckRect, radius, deckTop, deckBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

            // Sunlit top & left highlight bevel rim + subtle right shade rim on the deck.
            int topBevel = ColorUtil.withAlpha(
                theme.isLight() ? theme.bevelHighlight() : cta.bevelHi(),
                theme.isLight() ? 0.96f : 0.44f
            );
            emitFlat(canvas, new Rect(deckRect.x(), deckRect.y(), deckRect.width(), 2.0f), radius, topBevel);
            emitFlat(canvas, new Rect(deckRect.x(), deckRect.y(), 1.5f, deckRect.height()), radius, ColorUtil.withAlpha(topBevel, 0.72f));
            emitFlat(
                canvas,
                new Rect(deckRect.right() - 1.5f, deckRect.y(), 1.5f, deckRect.height()),
                radius,
                ColorUtil.withAlpha(inkContour, theme.isLight() ? 0.26f : 0.48f)
            );

            // 4. Genuine physical 3D extruded front plinth thickness wall beneath the deck.
            int wallTop = theme.isLight()
                ? ColorUtil.lerp(theme.edge(), theme.ink(), 0.30f)
                : ColorUtil.lerp(theme.surface(), inkContour, 0.26f);
            int wallBot = theme.isLight()
                ? ColorUtil.lerp(theme.edge(), theme.ink(), 0.50f)
                : ColorUtil.lerp(theme.surface(), inkContour, 0.58f);
            canvas.surface(wallRect, radius, wallTop, wallBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

            // Crisp chamfer catchlight lip where top deck turns down into the 3D vertical front face.
            int lipCatchlight = ColorUtil.withAlpha(
                theme.isLight() ? theme.surface() : cta.bevelHi(),
                theme.isLight() ? 0.74f : 0.36f
            );
            emitFlat(canvas, new Rect(wallRect.x(), wallRect.y(), wallRect.width(), 1.5f), radius, lipCatchlight);
            emitFlat(canvas, new Rect(wallRect.x(), wallRect.y(), 1.5f, wallRect.height()), radius, ColorUtil.withAlpha(lipCatchlight, 0.50f));
            // Subtle underside AO crease along the base of the 3D wall.
            emitFlat(
                canvas,
                new Rect(wallRect.x(), wallRect.bottom() - 1.5f, wallRect.width(), 1.5f),
                radius,
                ColorUtil.withAlpha(inkContour, 0.62f)
            );

            // Carved vertical stone-block seam grooves aligned beneath slot gaps.
            if (slotCount > 1) {
                float pitch = HudView.HOTBAR_SLOT_SIZE + HudView.HOTBAR_SLOT_GAP;
                int seamDark = ColorUtil.withAlpha(inkContour, theme.isLight() ? 0.58f : 0.80f);
                int seamLight = ColorUtil.withAlpha(lipCatchlight, theme.isLight() ? 0.85f : 0.82f);
                for (int i = 1; i < slotCount; i++) {
                    float sx = Math.round(deckRect.x() + TRAY_PAD_X + i * pitch - HudView.HOTBAR_SLOT_GAP * 0.5f);
                    emitFlat(canvas, new Rect(sx - 1.0f, wallRect.y() + 1.5f, 2.0f, Math.max(1f, wallRect.height() - 3f)), radius, seamDark);
                    emitFlat(canvas, new Rect(sx + 1.0f, wallRect.y() + 1.5f, 1.5f, Math.max(1f, wallRect.height() - 3f)), radius, seamLight);
                }
            }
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
                ? ColorUtil.lerp(theme.surface(), theme.edge(), 0.52f)
                : ColorUtil.lerp(theme.surface(), ink, 0.52f);
            int cavityBot = theme.isLight()
                ? ColorUtil.lerp(theme.surface(), theme.edge(), 0.28f)
                : ColorUtil.lerp(theme.surface(), ink, 0.30f);
            int wellBorder = ColorUtil.withAlpha(ink, theme.isLight() ? 0.48f : 0.78f);

            // Recessed carved stone cavity with top-left interior depth shadow & bottom-right catchlight.
            canvas.surface(
                bounds(),
                radius,
                cavityTop,
                cavityBot,
                1f,
                wellBorder,
                BevelStyle.INSET,
                ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.65f : 0.22f),
                ColorUtil.withAlpha(ink, theme.isLight() ? 0.32f : 0.68f),
                0
            );
            // Directional top-left carved interior cast shadow + bottom-right inner catchlight lip.
            Rect inner = new Rect(bounds().x() + 1f, bounds().y() + 1f, Math.max(0f, bounds().width() - 2f), Math.max(0f, bounds().height() - 2f));
            int castShadow = ColorUtil.withAlpha(ink, theme.isLight() ? 0.22f : 0.52f);
            int innerCatch = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.85f : 0.26f);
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

            // Elevated active miniature block rises -5.0px proud above the resting tray!
            Rect frameFace = new Rect(
                slotRect.x() - ACTIVE_FRAME_OUTSET_X,
                slotRect.y() - ACTIVE_LIFT_Y,
                slotRect.width() + ACTIVE_FRAME_OUTSET_X * 2f,
                slotRect.height() + 4f
            );
            Rect frontLip = new Rect(
                frameFace.x(),
                frameFace.bottom(),
                frameFace.width(),
                ACTIVE_FRONT_LIP
            );
            Rect activeOuter = new Rect(
                frameFace.x(),
                frameFace.y(),
                frameFace.width(),
                frameFace.height() + ACTIVE_FRONT_LIP
            );

            // 1. Grounded cast shadow separating the raised active tile from the resting plinth.
            canvas.shadow(
                activeOuter.outset(BOLD_INK_OUTLINE),
                radius,
                9f,
                0f,
                0f,
                4f,
                ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.54f : 0.88f),
                false,
                false
            );

            // 2. Chunky bold graphic ink outer contour wrapping the elevated block & its 3D front lip.
            emitFlat(canvas, activeOuter.outset(BOLD_INK_OUTLINE), radius, inkContour);

            // 3. Recessed luminous interior item window (keeps the 3D Minecraft item vivid & unobstructed).
            Rect innerWindow = new Rect(
                frameFace.x() + ACTIVE_FRAME_THICKNESS,
                frameFace.y() + ACTIVE_FRAME_THICKNESS,
                Math.max(0f, frameFace.width() - ACTIVE_FRAME_THICKNESS * 2f),
                Math.max(0f, frameFace.height() - ACTIVE_FRAME_THICKNESS * 2f)
            );
            int windowTop = theme.isLight()
                ? ColorUtil.withAlpha(theme.surface(), 0.90f)
                : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), cta.fillTop(), 0.14f), 0.90f);
            int windowBot = theme.isLight()
                ? ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), theme.edge(), 0.14f), 0.90f)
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
            int bevHi = ColorUtil.withAlpha(cta.bevelHi(), theme.isLight() ? 0.66f : 0.98f);
            int bevLo = ColorUtil.withAlpha(cta.bevelLo(), theme.isLight() ? 0.85f : 0.82f);
            emitFlat(canvas, new Rect(frameFace.x(), frameFace.y(), frameFace.width(), 1.5f), radius, bevHi);
            emitFlat(canvas, new Rect(frameFace.x(), frameFace.y(), 1.5f, frameFace.height()), radius, ColorUtil.withAlpha(bevHi, 0.78f));
            emitFlat(canvas, new Rect(frameFace.right() - 1.5f, frameFace.y() + 1.5f, 1.5f, frameFace.height() - 1.5f), radius, bevLo);
            emitFlat(canvas, new Rect(frameFace.x() + 1.5f, frameFace.bottom() - 1.5f, frameFace.width() - 1.5f, 1.5f), radius, bevLo);

            // 6. Signature Title-Screen top-left architectural L-glint on the raised active block!
            int glint = ColorUtil.withAlpha(cta.glint(), theme.isLight() ? 0.90f : 1.0f);
            float gx = frameFace.x() + 1.5f;
            float gy = frameFace.y() + 1.5f;
            emitFlat(canvas, new Rect(gx, gy, 10f, 1.5f), radius, glint);
            emitFlat(canvas, new Rect(gx, gy, 1.5f, 10f), radius, glint);

            // Subtle recessed interior depth shadow inside the sculpted bezel window.
            emitFlat(
                canvas,
                new Rect(innerWindow.x() + 1f, innerWindow.y() + 1f, Math.max(0f, innerWindow.width() - 2f), 2.0f),
                radius,
                ColorUtil.withAlpha(inkContour, theme.isLight() ? 0.16f : 0.42f)
            );
            emitFlat(
                canvas,
                new Rect(innerWindow.x() + 1f, innerWindow.y() + 3f, 1.5f, Math.max(0f, innerWindow.height() - 4f)),
                radius,
                ColorUtil.withAlpha(inkContour, theme.isLight() ? 0.11f : 0.30f)
            );

            // Crisp dark ink hairline defining the inner edge of the raised frame window.
            canvas.surface(
                innerWindow,
                radius,
                0,
                0,
                1.2f,
                ColorUtil.withAlpha(inkContour, 0.88f),
                BevelStyle.FLAT,
                0,
                0,
                0
            );

            // 7. Active block's own 3D extruded front thickness lip beneath the raised frame.
            int lipTop = theme.isLight()
                ? ColorUtil.lerp(cta.fillBot(), inkContour, 0.30f)
                : ColorUtil.lerp(cta.fillBot(), cta.border(), 0.38f);
            int lipBot = theme.isLight()
                ? ColorUtil.lerp(cta.fillBot(), inkContour, 0.65f)
                : ColorUtil.lerp(cta.fillBot(), cta.border(), 0.70f);
            canvas.surface(frontLip, radius, lipTop, lipBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            emitFlat(
                canvas,
                new Rect(frontLip.x(), frontLip.y(), frontLip.width(), 1.5f),
                radius,
                ColorUtil.withAlpha(cta.bevelHi(), theme.isLight() ? 0.42f : 0.56f)
            );
            emitFlat(
                canvas,
                new Rect(frontLip.x(), frontLip.bottom() - 1.0f, frontLip.width(), 1.0f),
                radius,
                ColorUtil.withAlpha(inkContour, 0.58f)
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
