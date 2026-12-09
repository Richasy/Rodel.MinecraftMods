package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.EditorialCtaPalette;
import io.github.richasy.rodel.ui.core.theme.HudPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Retained Spectator HUD view graph mirroring the Survival Hotbar architecture at bottom-center:
 * symmetric 9-slot architectural tray, carved slot anchor wells, Title-Screen-sibling spring active
 * frame, bottom-right keybind micro-labels, centered frosted prompt banner, and zero-layout
 * slide/fade transforms.
 */
public final class SpectatorHudView {
    public static final String ANCHOR_SLOT_PREFIX = "hud_spectator_slot_";

    private static final float BOTTOM_OFFSET = 12f;
    private static final float PROMPT_GAP = 6f;
    private static final float SLIDE_OFFSET_PX = 24f;
    private static final HudState.CrosshairData CROSSHAIR_ON = new HudState.CrosshairData(true, 0f, false, false);

    private final Box root;
    private final SpectatorDockNode dockNode;
    private final HudOverlayNodes.HudMessageBannerNode promptBanner;
    private final SpectatorSlotDimNode slotDimNode;
    private final SpectatorSelectionNode selectionNode;
    private final SpectatorKeyLabelsNode keyLabelsNode;
    private final HudOverlayNodes.HudCrosshairNode crosshairNode;

    private SpectatorHudState currentState = SpectatorHudState.EMPTY;

    public SpectatorHudView() {
        this.root = Ui.box().id("hud-spectator-root").fillSize();

        this.promptBanner = new HudOverlayNodes.HudMessageBannerNode(FontRole.UI_SEMIBOLD, 12.5f)
            .id("hud-spectator-prompt");

        Box slotsRow = Ui.row()
            .id("hud-spectator-slots")
            .size(HudView.CORE_WIDTH, HudView.HOTBAR_SLOT_SIZE)
            .gap(HudView.HOTBAR_SLOT_GAP)
            .alignItems(FlexAlign.CENTER);
        for (int i = 0; i < SpectatorHudState.SLOT_COUNT; i++) {
            String anchorId = slotAnchorId(i);
            slotsRow.add(new HudHotbarNodes.HudSlotNode(anchorId).id(anchorId));
        }

        this.slotDimNode = new SpectatorSlotDimNode().id("hud-spectator-slot-dim");
        this.selectionNode = new SpectatorSelectionNode().id("hud-spectator-selection");
        this.keyLabelsNode = new SpectatorKeyLabelsNode().id("hud-spectator-key-labels");
        slotsRow.add(slotDimNode);
        slotsRow.add(selectionNode);
        slotsRow.add(keyLabelsNode);

        HudHotbarNodes.HudHotbarTrayNode tray = new HudHotbarNodes.HudHotbarTrayNode(SpectatorHudState.SLOT_COUNT)
            .id("hud-spectator-tray")
            .children(slotsRow);

        this.dockNode = new SpectatorDockNode()
            .id("hud-spectator-dock")
            .absolute()
            .left(0f)
            .right(0f)
            .bottom(BOTTOM_OFFSET)
            .column()
            .alignItems(FlexAlign.CENTER)
            .gap(PROMPT_GAP)
            .visible(false)
            .children(promptBanner, tray);

        this.crosshairNode = new HudOverlayNodes.HudCrosshairNode().id("hud-spectator-crosshair");

        this.root.children(dockNode, crosshairNode);
    }

    /**
     * Returns the canonical spectator slot anchor identifier for {@code slotIndex} ({@code 0..8}).
     */
    public static String slotAnchorId(int slotIndex) {
        return ANCHOR_SLOT_PREFIX + slotIndex;
    }

    /**
     * Returns the retained root container node of this Spectator HUD.
     */
    public Box root() {
        return root;
    }

    /**
     * Returns the most recently applied Spectator HUD snapshot.
     */
    public SpectatorHudState state() {
        return currentState;
    }

    /**
     * Updates the retained Spectator HUD with {@code nextState}. Alpha fades, selection changes,
     * prompt updates, slot-content changes, and crosshair toggles never trigger Taffy layout.
     *
     * @return {@code true} if structural layout changed, {@code false} for visual-only updates
     */
    public boolean update(SpectatorHudState nextState) {
        SpectatorHudState resolved = Objects.requireNonNull(nextState, "nextState");
        boolean structural = !currentState.isStructurallyCompatible(resolved);

        dockNode.visible(resolved.menuVisible());
        dockNode.updateAlpha(resolved.alpha());

        if (resolved.menuVisible()) {
            String prompt = resolved.promptText();
            promptBanner.updateMessage(prompt, prompt.isBlank() ? 0f : 1f);
            List<SpectatorHudState.SlotEntry> normalizedSlots = normalizeSlotTable(resolved.slots());
            slotDimNode.updateSlots(normalizedSlots);
            selectionNode.updateSelection(resolved.selectedSlot());
            keyLabelsNode.updateSlots(normalizedSlots, resolved.selectedSlot());
        } else {
            promptBanner.updateMessage("", 0f);
            selectionNode.reset();
        }

        crosshairNode.updateData(resolved.crosshairVisible() ? CROSSHAIR_ON : HudState.CrosshairData.EMPTY);

        this.currentState = resolved;
        return structural;
    }

    private static List<SpectatorHudState.SlotEntry> normalizeSlotTable(List<SpectatorHudState.SlotEntry> rawSlots) {
        List<SpectatorHudState.SlotEntry> table = new ArrayList<>(SpectatorHudState.SLOT_COUNT);
        for (int i = 0; i < SpectatorHudState.SLOT_COUNT; i++) {
            table.add(new SpectatorHudState.SlotEntry(i, Integer.toString(i + 1), false, false));
        }
        for (SpectatorHudState.SlotEntry entry : rawSlots) {
            int idx = entry.slotIndex();
            String label = entry.keyLabel().isBlank() ? Integer.toString(idx + 1) : entry.keyLabel();
            table.set(idx, new SpectatorHudState.SlotEntry(idx, label, entry.enabled(), entry.hasContent()));
        }
        return List.copyOf(table);
    }

    private static boolean shouldSnapMotion(UiNode<?> node, UiTheme theme) {
        if (theme.isHighContrast()) {
            return true;
        }
        UiRoot attachedRoot = node.root();
        return attachedRoot != null && attachedRoot.motion().isReducedMotion();
    }

    /**
     * Wrapper container applying the Spectator tray's vertical slide and alpha fade strictly
     * during painting via {@link SceneCanvas#pushTransform(float, float, float)}.
     */
    private static final class SpectatorDockNode extends UiNode<SpectatorDockNode> {
        private float alpha;
        private boolean transformPushed;

        void updateAlpha(float nextAlpha) {
            boolean changed = Math.abs(this.alpha - nextAlpha) > 0.0005f;
            this.alpha = nextAlpha;
            float visibleOpacity = nextAlpha <= SpectatorHudState.OPACITY_EPSILON ? 0f : 1f;
            if (Math.abs(visual().opacity() - visibleOpacity) > 0.0005f) {
                visual().opacity(visibleOpacity);
                changed = true;
            }
            if (changed) {
                markVisualDirty();
            }
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            boolean snap = shouldSnapMotion(this, ctx.theme());
            float offsetY = snap ? 0f : (1f - alpha) * SLIDE_OFFSET_PX;
            boolean push = offsetY > 0.01f || alpha < 0.999f;
            this.transformPushed = push;
            if (push) {
                canvas.pushTransform(0f, offsetY, alpha);
            }
        }

        @Override
        protected void renderAfterChildren(SceneCanvas canvas, UiContext ctx) {
            if (transformPushed) {
                canvas.popTransform();
                transformPushed = false;
            }
        }
    }

    /**
     * Paints a clean translucent dim overlay inside disabled slot wells underneath the raised
     * active selection frame so disabled Spectator actions read unambiguously across all themes.
     */
    private static final class SpectatorSlotDimNode extends UiNode<SpectatorSlotDimNode> {
        private List<SpectatorHudState.SlotEntry> slots = List.of();

        SpectatorSlotDimNode() {
            absolute().left(0f).top(0f).fillSize();
        }

        void updateSlots(List<SpectatorHudState.SlotEntry> nextSlots) {
            if (!this.slots.equals(nextSlots)) {
                this.slots = nextSlots;
                markVisualDirty();
            }
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (slots.isEmpty() || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            float radius = theme.cornerRadius();
            float pitch = HudView.HOTBAR_SLOT_SIZE + HudView.HOTBAR_SLOT_GAP;

            for (int i = 0; i < slots.size(); i++) {
                SpectatorHudState.SlotEntry entry = slots.get(i);
                if (entry.enabled()) {
                    continue;
                }
                Rect wellInner = new Rect(
                    bounds().x() + i * pitch + 1f,
                    bounds().y() + 1f,
                    Math.max(0f, HudView.HOTBAR_SLOT_SIZE - 2f),
                    Math.max(0f, HudView.HOTBAR_SLOT_SIZE - 2f)
                );
                if (theme.isHighContrast()) {
                    if (entry.hasContent()) {
                        canvas.surface(
                            wellInner,
                            radius,
                            theme.surfaceDisabled(),
                            theme.surfaceDisabled(),
                            1.0f,
                            theme.quiet(),
                            BevelStyle.FLAT,
                            0,
                            0,
                            0
                        );
                    }
                    continue;
                }
                float veilAlpha = entry.hasContent()
                    ? (theme.isLight() ? 0.24f : 0.22f)
                    : (theme.isLight() ? 0.14f : 0.16f);
                HudWidgetNodes.emitFlat(
                    canvas,
                    wellInner,
                    radius,
                    ColorUtil.withAlpha(theme.surfaceDisabled(), veilAlpha)
                );
            }
        }
    }

    /**
     * Title-Screen-sibling raised active slot bezel animated smoothly via {@link SpringMotion},
     * snapping instantaneously in reduced-motion or High-Contrast mode and hiding cleanly when
     * {@code selectedSlot < 0}.
     */
    private static final class SpectatorSelectionNode extends UiNode<SpectatorSelectionNode> {
        private final SpringMotion selectionSpring = new SpringMotion(0f, SpringSpec.SNAPPY);
        private int selectedSlot = -1;
        private boolean hasActiveSpring;

        SpectatorSelectionNode() {
            absolute().left(0f).top(0f).fillSize();
        }

        void updateSelection(int nextSelectedSlot) {
            if (nextSelectedSlot < 0) {
                if (this.selectedSlot != -1 || this.hasActiveSpring) {
                    this.selectedSlot = -1;
                    this.hasActiveSpring = false;
                    markVisualDirty();
                }
                return;
            }
            if (!hasActiveSpring) {
                selectionSpring.snap(nextSelectedSlot);
                selectionSpring.setTarget(nextSelectedSlot);
                this.hasActiveSpring = true;
                this.selectedSlot = nextSelectedSlot;
                markVisualDirty();
                return;
            }
            float previousTarget = selectionSpring.target();
            selectionSpring.setTarget(nextSelectedSlot);
            if (this.selectedSlot != nextSelectedSlot || Math.abs(previousTarget - nextSelectedSlot) > 0.001f) {
                this.selectedSlot = nextSelectedSlot;
                markVisualDirty();
            }
        }

        void reset() {
            this.selectedSlot = -1;
            this.hasActiveSpring = false;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            if (selectedSlot >= 0 && selectionSpring.advance(deltaSeconds, instant)) {
                markVisualDirty();
            }
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (selectedSlot < 0 || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            boolean snap = shouldSnapMotion(this, theme);
            float visualSlot = snap ? selectedSlot : selectionSpring.value();
            float clampedSlot = Math.max(0f, Math.min(SpectatorHudState.SLOT_COUNT - 1, visualSlot));
            float pitch = HudView.HOTBAR_SLOT_SIZE + HudView.HOTBAR_SLOT_GAP;
            Rect slotRect = new Rect(
                bounds().x() + clampedSlot * pitch,
                bounds().y(),
                HudView.HOTBAR_SLOT_SIZE,
                HudView.HOTBAR_SLOT_SIZE
            );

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
            float outset = HudHotbarNodes.ACTIVE_FRAME_OUTSET_X;
            float thickness = HudHotbarNodes.ACTIVE_FRAME_THICKNESS;

            Rect frameFace = new Rect(
                slotRect.x() - outset,
                slotRect.y() - outset,
                slotRect.width() + outset * 2f,
                slotRect.height() + outset * 2f
            );
            float activeOutline = theme.isLight() ? 1.0f : 1.5f;
            int activeBorderColor = theme.isLight()
                ? ColorUtil.lerp(cta.fillBot(), theme.ink(), 0.25f)
                : inkContour;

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
            HudWidgetNodes.emitFlat(canvas, frameFace.outset(activeOutline), radius, activeBorderColor);

            Rect innerWindow = new Rect(
                frameFace.x() + thickness,
                frameFace.y() + thickness,
                Math.max(0f, frameFace.width() - thickness * 2f),
                Math.max(0f, frameFace.height() - thickness * 2f)
            );
            int windowTop = theme.isLight()
                ? ColorUtil.withAlpha(theme.bevelHighlight(), 0.95f)
                : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), cta.fillTop(), 0.14f), 0.90f);
            int windowBot = theme.isLight()
                ? ColorUtil.withAlpha(theme.surface(), 0.95f)
                : ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), inkContour, 0.22f), 0.92f);
            canvas.surface(innerWindow, radius, windowTop, windowBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

            int rimTop = cta.fillTop();
            int rimBot = cta.fillBot();
            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(frameFace.x(), frameFace.y(), frameFace.width(), thickness),
                radius,
                rimTop
            );
            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(frameFace.x(), frameFace.bottom() - thickness, frameFace.width(), thickness),
                radius,
                rimBot
            );
            canvas.surface(
                new Rect(frameFace.x(), frameFace.y() + thickness, thickness, Math.max(0f, frameFace.height() - thickness * 2f)),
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
                new Rect(frameFace.right() - thickness, frameFace.y() + thickness, thickness, Math.max(0f, frameFace.height() - thickness * 2f)),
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

            int bevHi = ColorUtil.withAlpha(cta.bevelHi(), theme.isLight() ? 0.58f : 0.98f);
            int bevLo = ColorUtil.withAlpha(cta.bevelLo(), theme.isLight() ? 0.85f : 0.82f);
            HudWidgetNodes.emitFlat(canvas, new Rect(frameFace.x(), frameFace.y(), frameFace.width(), 1.5f), radius, bevHi);
            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(frameFace.x(), frameFace.y(), 1.5f, frameFace.height()),
                radius,
                ColorUtil.withAlpha(bevHi, 0.78f)
            );
            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(frameFace.right() - 1.5f, frameFace.y() + 1.5f, 1.5f, frameFace.height() - 1.5f),
                radius,
                bevLo
            );
            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(frameFace.x() + 1.5f, frameFace.bottom() - 1.5f, frameFace.width() - 1.5f, 1.5f),
                radius,
                bevLo
            );

            int glint = ColorUtil.withAlpha(cta.glint(), theme.isLight() ? 0.90f : 1.0f);
            float gx = frameFace.x() + 1.5f;
            float gy = frameFace.y() + 1.5f;
            HudWidgetNodes.emitFlat(canvas, new Rect(gx, gy, 9f, 1.5f), radius, glint);
            HudWidgetNodes.emitFlat(canvas, new Rect(gx, gy, 1.5f, 9f), radius, glint);

            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(innerWindow.x() + 1f, innerWindow.y() + 1f, Math.max(0f, innerWindow.width() - 2f), 2.0f),
                radius,
                ColorUtil.withAlpha(theme.isLight() ? theme.edge() : inkContour, theme.isLight() ? 0.36f : 0.42f)
            );
            HudWidgetNodes.emitFlat(
                canvas,
                new Rect(innerWindow.x() + 1f, innerWindow.y() + 3f, 1.5f, Math.max(0f, innerWindow.height() - 4f)),
                radius,
                ColorUtil.withAlpha(theme.isLight() ? theme.edge() : inkContour, theme.isLight() ? 0.24f : 0.30f)
            );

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

    /**
     * Renders subtle crisp keybind index micro-labels ({@code 1..9}, {@link FontRole#UI_SEMIBOLD},
     * {@code 10.5f}) in the bottom-right corner of each slot with soft shadow/halo legibility.
     */
    private static final class SpectatorKeyLabelsNode extends UiNode<SpectatorKeyLabelsNode> {
        private static final float KEY_FONT_SIZE = 10.5f;
        private static final float KEY_INSET_RIGHT = 4f;
        private static final float KEY_INSET_BOTTOM = 2.5f;

        private List<SpectatorHudState.SlotEntry> slots = List.of();
        private int selectedSlot = -1;

        SpectatorKeyLabelsNode() {
            absolute().left(0f).top(0f).fillSize();
        }

        void updateSlots(List<SpectatorHudState.SlotEntry> nextSlots, int nextSelected) {
            if (!this.slots.equals(nextSlots) || this.selectedSlot != nextSelected) {
                this.slots = nextSlots;
                this.selectedSlot = nextSelected;
                markVisualDirty();
            }
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (slots.isEmpty() || bounds().isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            float pitch = HudView.HOTBAR_SLOT_SIZE + HudView.HOTBAR_SLOT_GAP;
            float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, KEY_FONT_SIZE);
            float labelWidth = HudView.HOTBAR_SLOT_SIZE - KEY_INSET_RIGHT * 2f;
            int shadowColor = theme.isHighContrast()
                ? theme.surface()
                : (theme.isLight()
                    ? ColorUtil.withAlpha(theme.hud().blurTint(), 0.86f)
                    : HudOverlayNodes.boldInkContour(theme, 0.84f));

            for (int i = 0; i < slots.size(); i++) {
                SpectatorHudState.SlotEntry entry = slots.get(i);
                String label = entry.keyLabel();
                if (label.isBlank()) {
                    continue;
                }
                boolean selected = i == selectedSlot;
                int textColor;
                if (entry.enabled()) {
                    if (selected) {
                        textColor = theme.isHighContrast() ? theme.primary() : theme.ink();
                    } else {
                        textColor = theme.isHighContrast()
                            ? theme.ink()
                            : ColorUtil.lerp(theme.ink(), theme.muted(), 0.30f);
                    }
                } else {
                    textColor = theme.isHighContrast()
                        ? theme.quiet()
                        : ColorUtil.withAlpha(theme.quiet(), entry.hasContent() ? 0.88f : 0.68f);
                }

                float slotX = bounds().x() + i * pitch;
                float textX = slotX + KEY_INSET_RIGHT;
                float textY = Math.round(bounds().y() + HudView.HOTBAR_SLOT_SIZE - lineH - KEY_INSET_BOTTOM);

                HudOverlayNodes.drawShadowedText(
                    canvas,
                    label,
                    textX,
                    textY,
                    labelWidth,
                    FontRole.UI_SEMIBOLD,
                    KEY_FONT_SIZE,
                    textColor,
                    entry.enabled() ? shadowColor : ColorUtil.withAlpha(shadowColor, 0.55f),
                    DrawCommand.TextAlign.RIGHT,
                    false
                );
            }
        }
    }
}
