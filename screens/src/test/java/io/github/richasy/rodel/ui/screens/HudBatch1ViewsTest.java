package io.github.richasy.rodel.ui.screens;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.screens.hud.DemoTimerView;
import io.github.richasy.rodel.ui.screens.hud.HudView;
import io.github.richasy.rodel.ui.screens.hud.SavingIndicatorView;
import io.github.richasy.rodel.ui.screens.hud.SpectatorHudState;
import io.github.richasy.rodel.ui.screens.hud.SpectatorHudView;
import io.github.richasy.rodel.ui.screens.hud.SubtitlesHudState;
import io.github.richasy.rodel.ui.screens.hud.SubtitlesHudView;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure-Java headless verification for Batch-1 HUD views ({@link SpectatorHudView},
 * {@link SubtitlesHudView}, {@link SavingIndicatorView}, {@link DemoTimerView}) covering
 * DARK / LIGHT / HIGH_CONTRAST themes, reduced motion, strict 0px corners, zero-layout visual
 * updates, and pixel-exact Spectator 9-slot anchor geometry.
 */
final class HudBatch1ViewsTest {
    private static final float VIEWPORT_W = 1280f;
    private static final float VIEWPORT_H = 720f;
    private static final List<UiTheme> ALL_THEMES = List.of(
        RodelThemes.DARK,
        RodelThemes.LIGHT,
        RodelThemes.HIGH_CONTRAST
    );

    private static void assertSharpCorners(RecordingCanvas canvas, String context) {
        for (DrawCommand cmd : canvas.commands()) {
            if (cmd instanceof DrawCommand.Surface s) {
                assertEquals(0f, s.cornerRadius(), 1e-4f, context + " emitted rounded Surface: " + s);
            } else if (cmd instanceof DrawCommand.Shadow s) {
                assertEquals(0f, s.cornerRadius(), 1e-4f, context + " emitted rounded Shadow: " + s);
            } else if (cmd instanceof DrawCommand.Acrylic a) {
                assertEquals(0f, a.cornerRadius(), 1e-4f, context + " emitted rounded Acrylic: " + a);
            } else if (cmd instanceof DrawCommand.Reveal r) {
                assertEquals(0f, r.cornerRadius(), 1e-4f, context + " emitted rounded Reveal: " + r);
            }
        }
    }

    private static List<DrawCommand.LocalBlur> localBlurs(RecordingCanvas canvas) {
        return canvas.commands().stream()
            .filter(DrawCommand.LocalBlur.class::isInstance)
            .map(DrawCommand.LocalBlur.class::cast)
            .toList();
    }

    private static List<DrawCommand.PushTransform> pushTransforms(RecordingCanvas canvas) {
        return canvas.commands().stream()
            .filter(DrawCommand.PushTransform.class::isInstance)
            .map(DrawCommand.PushTransform.class::cast)
            .toList();
    }

    private static Map<String, Rect> anchorBounds(RecordingCanvas canvas) {
        Map<String, Rect> map = new HashMap<>();
        for (DrawCommand cmd : canvas.commands()) {
            if (cmd instanceof DrawCommand.AnchorMarker marker) {
                map.put(marker.anchorId(), marker.bounds());
            }
        }
        return map;
    }

    private static List<SpectatorHudState.SlotEntry> sampleSpectatorSlots() {
        return List.of(
            new SpectatorHudState.SlotEntry(0, "1", true, true),
            new SpectatorHudState.SlotEntry(1, "2", true, true),
            new SpectatorHudState.SlotEntry(2, "3", false, true),
            new SpectatorHudState.SlotEntry(8, "9", true, true)
        );
    }

    private static Rect findRaisedActiveSlotRect(RecordingCanvas canvas, UiTheme theme) {
        return canvas.commands().stream()
            .filter(DrawCommand.Surface.class::isInstance)
            .map(DrawCommand.Surface.class::cast)
            .filter(s -> s.fillTop() == theme.editorialCta().fillTop()
                && Math.abs(s.bounds().width() - (HudView.HOTBAR_SLOT_SIZE + 4f)) < 0.5f
                && Math.abs(s.bounds().height() - 3.0f) < 0.5f)
            .map(DrawCommand.Surface::bounds)
            .findFirst()
            .orElse(null);
    }

    @Test
    void spectatorHudRendersAcrossAllThemesWithExact9SlotAnchorsAndZeroLayoutVisualUpdates() {
        SpectatorHudState clamped = new SpectatorHudState(true, 2.5f, 99, "Teleport to Player", sampleSpectatorSlots(), true);
        assertEquals(1f, clamped.alpha(), 1e-4f);
        assertEquals(8, clamped.selectedSlot());
        SpectatorHudState noSel = new SpectatorHudState(true, -0.5f, -3, "", List.of(), false);
        assertEquals(0f, noSel.alpha(), 1e-4f);
        assertEquals(-1, noSel.selectedSlot());

        float expectedSlot0X = (VIEWPORT_W - HudView.CORE_WIDTH) * 0.5f;
        float expectedSlotY = VIEWPORT_H - 12f - 4.0f - HudView.HOTBAR_SLOT_SIZE;

        for (UiTheme theme : ALL_THEMES) {
            SpectatorHudView view = new SpectatorHudView();
            UiRoot ui = new UiRoot(view.root());
            ui.setTheme(theme);

            SpectatorHudState active = new SpectatorHudState(
                true,
                1.0f,
                1,
                "Teleport to Player",
                sampleSpectatorSlots(),
                true
            );
            assertTrue(view.update(active), "Opening spectator menu must report structural change");
            assertEquals(active, view.state());

            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(canvas, "Spectator(" + theme.mode() + ")");

            // Exact 9-slot anchor geometry mirroring Survival Hotbar pixel-for-pixel.
            Map<String, Rect> anchors = anchorBounds(canvas);
            assertEquals(9, anchors.size(), "Spectator menu must emit exactly 9 slot anchors");
            for (int i = 0; i < 9; i++) {
                Rect slot = anchors.get(SpectatorHudView.slotAnchorId(i));
                assertNotNull(slot, "Missing spectator anchor for slot " + i);
                assertEquals(
                    expectedSlot0X + i * (HudView.HOTBAR_SLOT_SIZE + HudView.HOTBAR_SLOT_GAP),
                    slot.x(),
                    0.5f,
                    "Spectator slot " + i + " X mismatch"
                );
                assertEquals(expectedSlotY, slot.y(), 0.5f, "Spectator slot " + i + " Y mismatch");
                assertEquals(HudView.HOTBAR_SLOT_SIZE, slot.width(), 0.01f);
                assertEquals(HudView.HOTBAR_SLOT_SIZE, slot.height(), 0.01f);
            }

            // Keybind micro-labels 1..9 rendered in UI_SEMIBOLD 10.5f + prompt banner text.
            List<DrawCommand.Text> texts = canvas.commands().stream()
                .filter(DrawCommand.Text.class::isInstance)
                .map(DrawCommand.Text.class::cast)
                .toList();
            assertTrue(
                texts.stream().anyMatch(t -> "Teleport to Player".equals(t.text()) && t.fontRole() == FontRole.UI_SEMIBOLD),
                "Expected spectator prompt banner text"
            );
            for (int i = 1; i <= 9; i++) {
                String label = Integer.toString(i);
                assertTrue(
                    texts.stream().anyMatch(t -> label.equals(t.text())
                        && t.fontRole() == FontRole.UI_SEMIBOLD
                        && Math.abs(t.size() - 10.5f) < 0.01f),
                    "Missing keybind micro-label " + label
                );
            }

            if (theme.isHighContrast()) {
                assertTrue(localBlurs(canvas).isEmpty(), "High-Contrast Spectator HUD must emit 0 LocalBlur commands");
                assertTrue(
                    canvas.commands().stream()
                        .filter(DrawCommand.Surface.class::isInstance)
                        .map(DrawCommand.Surface.class::cast)
                        .noneMatch(s -> s.bevelStyle() == BevelStyle.RAISED),
                    "High-Contrast Spectator HUD must emit 0 raised bevels"
                );
            } else {
                assertEquals(1, localBlurs(canvas).size(), "Prompt banner should emit 1 frosted LocalBlur in " + theme.mode());
                assertNotNull(findRaisedActiveSlotRect(canvas, theme), "Expected raised active slot bezel in " + theme.mode());
            }
        }
    }

    @Test
    void spectatorHudSlideFadeSpringGlideReducedMotionAndNoSelectionExecuteWithZeroLayouts() {
        SpectatorHudView view = new SpectatorHudView();
        UiRoot ui = new UiRoot(view.root());
        ui.setTheme(RodelThemes.DARK);
        ui.motion().setReducedMotion(false);

        SpectatorHudState initial = new SpectatorHudState(
            true,
            1.0f,
            0,
            "Select Category",
            sampleSpectatorSlots(),
            true
        );
        assertTrue(view.update(initial));
        ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        long baselineLayouts = ui.layoutCount();
        assertEquals(1L, baselineLayouts);

        // 1. Alpha fade slides vertically by (1 - alpha) * 24f in normal motion with 0 extra layouts.
        SpectatorHudState halfFade = new SpectatorHudState(true, 0.5f, 0, "Select Category", sampleSpectatorSlots(), true);
        assertFalse(view.update(halfFade));
        assertFalse(ui.isLayoutDirty());
        RecordingCanvas fadeCanvas = new RecordingCanvas();
        ui.render(fadeCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        List<DrawCommand.PushTransform> fadeTransforms = pushTransforms(fadeCanvas);
        assertEquals(1, fadeTransforms.size());
        assertEquals(0f, fadeTransforms.getFirst().offsetX(), 0.01f);
        assertEquals(12f, fadeTransforms.getFirst().offsetY(), 0.01f);
        assertEquals(0.5f, fadeTransforms.getFirst().opacity(), 0.01f);

        // 2. Reduced motion snaps slide offset to 0 while keeping opacity fade.
        ui.motion().setReducedMotion(true);
        RecordingCanvas reducedCanvas = new RecordingCanvas();
        ui.render(reducedCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        List<DrawCommand.PushTransform> reducedTransforms = pushTransforms(reducedCanvas);
        assertEquals(1, reducedTransforms.size());
        assertEquals(0f, reducedTransforms.getFirst().offsetY(), 0.01f);
        assertEquals(0.5f, reducedTransforms.getFirst().opacity(), 0.01f);

        // 3. High-Contrast also snaps slide offset to 0 even when reducedMotion is false.
        ui.motion().setReducedMotion(false);
        ui.setTheme(RodelThemes.HIGH_CONTRAST);
        RecordingCanvas hcCanvas = new RecordingCanvas();
        ui.render(hcCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        List<DrawCommand.PushTransform> hcTransforms = pushTransforms(hcCanvas);
        assertEquals(1, hcTransforms.size());
        assertEquals(0f, hcTransforms.getFirst().offsetY(), 0.01f);
        assertEquals(0.5f, hcTransforms.getFirst().opacity(), 0.01f);

        // 4. Selection spring glides smoothly across slots in Dark normal mode and settles with 0 layouts.
        ui.setTheme(RodelThemes.DARK);
        SpectatorHudState select8 = new SpectatorHudState(true, 1.0f, 8, "", sampleSpectatorSlots(), false);
        assertFalse(view.update(select8));
        RecordingCanvas midSpring = new RecordingCanvas();
        ui.render(midSpring, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        Map<String, Rect> anchors = anchorBounds(midSpring);
        Rect midFrame = findRaisedActiveSlotRect(midSpring, RodelThemes.DARK);
        assertNotNull(midFrame);
        assertTrue(midFrame.x() < anchors.get(SpectatorHudView.slotAnchorId(8)).x(), "Selection bezel should glide via spring");
        assertTrue(localBlurs(midSpring).isEmpty(), "Blank prompt must omit frosted prompt banner");

        for (int i = 0; i < 60; i++) {
            ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        RecordingCanvas settled = new RecordingCanvas();
        ui.render(settled, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        Rect settledFrame = findRaisedActiveSlotRect(settled, RodelThemes.DARK);
        assertNotNull(settledFrame);
        assertEquals(anchors.get(SpectatorHudView.slotAnchorId(8)).x() - 2.0f, settledFrame.x(), 0.5f);

        // 5. Reduced motion snaps selection instantaneously.
        ui.motion().setReducedMotion(true);
        assertFalse(view.update(new SpectatorHudState(true, 1.0f, 2, "Prompt", sampleSpectatorSlots(), true)));
        RecordingCanvas snappedCanvas = new RecordingCanvas();
        ui.render(snappedCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        Rect snappedFrame = findRaisedActiveSlotRect(snappedCanvas, RodelThemes.DARK);
        assertNotNull(snappedFrame);
        assertEquals(anchors.get(SpectatorHudView.slotAnchorId(2)).x() - 2.0f, snappedFrame.x(), 0.5f);

        // 6. selectedSlot < 0 hides active frame cleanly.
        assertFalse(view.update(new SpectatorHudState(true, 1.0f, -1, "No Selection", sampleSpectatorSlots(), true)));
        RecordingCanvas noSelCanvas = new RecordingCanvas();
        ui.render(noSelCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertNull(findRaisedActiveSlotRect(noSelCanvas, RodelThemes.DARK), "selectedSlot < 0 must hide active slot frame");

        // 7. Zero alpha suppresses dock commands and anchors cleanly without layout churn.
        assertFalse(view.update(new SpectatorHudState(true, 0f, -1, "Hidden", sampleSpectatorSlots(), false)));
        RecordingCanvas zeroAlphaCanvas = new RecordingCanvas();
        ui.render(zeroAlphaCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(anchorBounds(zeroAlphaCanvas).isEmpty(), "Zero alpha must emit no slot anchors");
        assertTrue(zeroAlphaCanvas.commands().isEmpty(), "Zero alpha with crosshair off must emit no commands");

        assertEquals(baselineLayouts, ui.layoutCount(), "All Spectator visual/prompt/alpha/slot updates must trigger 0 extra Taffy layouts");

        // 8. Menu closed with crosshair enabled still renders center crosshair cleanly and hides slots.
        assertTrue(view.update(new SpectatorHudState(false, 0f, -1, "", List.of(), true)));
        RecordingCanvas crosshairOnly = new RecordingCanvas();
        ui.render(crosshairOnly, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertSharpCorners(crosshairOnly, "SpectatorCrosshairOnly");
        assertTrue(anchorBounds(crosshairOnly).isEmpty(), "Closed spectator menu must emit no slot anchors");
        assertTrue(
            crosshairOnly.commands().stream()
                .filter(DrawCommand.Surface.class::isInstance)
                .count() >= 4,
            "Closed spectator menu with crosshairVisible=true must still paint center crosshair arms"
        );
    }

    @Test
    void subtitlesHudRendersAcrossThemesWithDirectionalChevronsDividersAndZeroLayoutDecay() {
        // State clamping & 12-entry cap verification.
        List<SubtitlesHudState.SubtitleEntry> many = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            many.add(new SubtitlesHudState.SubtitleEntry("Sound #" + i, i == 0 ? 0.01f : 2.0f, SubtitlesHudState.Direction.CENTER));
        }
        SubtitlesHudState capped = new SubtitlesHudState(many, -10f);
        assertEquals(SubtitlesHudState.MAX_VISIBLE_ENTRIES, capped.entries().size());
        assertEquals(SubtitlesHudState.MIN_INTENSITY, capped.entries().get(0).intensity(), 1e-4f);
        assertEquals(SubtitlesHudState.MAX_INTENSITY, capped.entries().get(1).intensity(), 1e-4f);
        assertEquals(0f, capped.bottomOffsetLogical(), 1e-4f);

        List<SubtitlesHudState.SubtitleEntry> entries = List.of(
            new SubtitlesHudState.SubtitleEntry("Zombie groans", 1.0f, SubtitlesHudState.Direction.LEFT),
            new SubtitlesHudState.SubtitleEntry("Footsteps", 0.75f, SubtitlesHudState.Direction.CENTER),
            new SubtitlesHudState.SubtitleEntry("Creeper hisses", 0.45f, SubtitlesHudState.Direction.RIGHT)
        );

        for (UiTheme theme : ALL_THEMES) {
            SubtitlesHudView view = new SubtitlesHudView();
            UiRoot ui = new UiRoot(view.root());
            ui.setTheme(theme);

            SubtitlesHudState state = new SubtitlesHudState(entries, 64f);
            assertTrue(view.update(state));
            assertEquals(state, view.state());

            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(canvas, "Subtitles(" + theme.mode() + ")");

            var plateNode = ui.findById("hud-subtitles-plate");
            assertNotNull(plateNode);
            Rect plateBounds = plateNode.bounds();
            assertEquals(VIEWPORT_W - 20f, plateBounds.right(), 0.5f, "Subtitles must align right(20)");
            assertEquals(VIEWPORT_H - 64f, plateBounds.bottom(), 0.5f, "Subtitles bottom must follow bottomOffsetLogical");
            assertTrue(plateBounds.width() >= 180f && plateBounds.width() <= 340f, "Subtitles width must clamp to 180..340");
            assertEquals(4f * 2f + 3f * 24f, plateBounds.height(), 0.5f);

            if (theme.isHighContrast()) {
                assertTrue(localBlurs(canvas).isEmpty(), "High-Contrast Subtitles must emit 0 LocalBlur commands");
            } else {
                assertEquals(1, localBlurs(canvas).size(), "Subtitles plate must emit 1 frosted LocalBlur");
            }

            List<DrawCommand.Icon> icons = canvas.commands().stream()
                .filter(DrawCommand.Icon.class::isInstance)
                .map(DrawCommand.Icon.class::cast)
                .toList();
            assertEquals(2, icons.size(), "Expected left and right directional chevrons (none for CENTER)");
            assertEquals(IconId.CHEVRON_LEFT, icons.get(0).icon());
            assertEquals(IconId.CHEVRON_RIGHT, icons.get(1).icon());
            assertTrue(icons.get(0).x() < icons.get(1).x(), "Left chevron must sit in left gutter and right chevron in right gutter");

            List<DrawCommand.Text> texts = canvas.commands().stream()
                .filter(DrawCommand.Text.class::isInstance)
                .map(DrawCommand.Text.class::cast)
                .toList();
            assertEquals(3, texts.size());
            for (DrawCommand.Text textCmd : texts) {
                assertEquals(FontRole.UI_REGULAR, textCmd.fontRole());
                assertEquals(12.5f, textCmd.size(), 0.01f);
                assertEquals(DrawCommand.TextAlign.CENTER, textCmd.align());
            }
            int alphaRow0 = (texts.get(0).color() >>> 24) & 0xFF;
            int alphaRow2 = (texts.get(2).color() >>> 24) & 0xFF;
            assertTrue(alphaRow0 > alphaRow2, "Lower intensity subtitle must render with lower text alpha");

            // Zero-layout intensity decay + direction rotation loop.
            long baselineLayouts = ui.layoutCount();
            SubtitlesHudState.Direction[] dirs = SubtitlesHudState.Direction.values();
            for (int tick = 1; tick <= 60; tick++) {
                float decay = Math.max(0.2f, 1.0f - tick * 0.012f);
                SubtitlesHudState next = new SubtitlesHudState(
                    List.of(
                        new SubtitlesHudState.SubtitleEntry("Zombie groans", decay, dirs[tick % dirs.length]),
                        new SubtitlesHudState.SubtitleEntry("Footsteps", decay * 0.8f, dirs[(tick + 1) % dirs.length]),
                        new SubtitlesHudState.SubtitleEntry("Creeper hisses", 0.2f, dirs[(tick + 2) % dirs.length])
                    ),
                    64f
                );
                assertTrue(view.state().isStructurallyCompatible(next));
                assertFalse(view.update(next), "Intensity/direction tick must not trigger structural layout");
                assertFalse(ui.isLayoutDirty());
                ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            }
            assertEquals(baselineLayouts, ui.layoutCount(), "60 intensity decay ticks must trigger 0 extra Taffy layouts");

            // Changing bottomOffsetLogical or text triggers structural relayout.
            assertTrue(view.update(new SubtitlesHudState(entries, 96f)));
            ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertEquals(VIEWPORT_H - 96f, plateNode.bounds().bottom(), 0.5f);
            assertEquals(baselineLayouts + 1L, ui.layoutCount());

            // Verify tight plate width clamping at both MIN (180) and MAX (340) bounds.
            assertTrue(view.update(new SubtitlesHudState(
                List.of(new SubtitlesHudState.SubtitleEntry("Pop", 1.0f, SubtitlesHudState.Direction.CENTER)),
                58f
            )));
            ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertEquals(180f, plateNode.bounds().width(), 0.5f, "Short subtitle must clamp to MIN_WIDTH 180");

            assertTrue(view.update(new SubtitlesHudState(
                List.of(new SubtitlesHudState.SubtitleEntry(
                    "An extraordinarily verbose localized directional ambient sound subtitle entry exceeding plate width",
                    1.0f,
                    SubtitlesHudState.Direction.LEFT
                )),
                58f
            )));
            ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertEquals(340f, plateNode.bounds().width(), 0.5f, "Long subtitle must clamp to MAX_WIDTH 340");
        }
    }

    @Test
    void savingIndicatorRendersAcrossThemesWithZeroLayoutOpacityFade() {
        for (UiTheme theme : ALL_THEMES) {
            SavingIndicatorView view = new SavingIndicatorView();
            UiRoot ui = new UiRoot(view.root());
            ui.setTheme(theme);

            SavingIndicatorView.State shown = new SavingIndicatorView.State(true, 1.0f, "Saving level...");
            assertTrue(view.update(shown));
            assertEquals(shown, view.state());

            RecordingCanvas fullCanvas = new RecordingCanvas();
            ui.render(fullCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(fullCanvas, "SavingIndicator(" + theme.mode() + ")");

            var pill = ui.findById("hud-saving-pill");
            assertNotNull(pill);
            assertEquals(VIEWPORT_W - 20f, pill.bounds().right(), 0.5f);
            assertEquals(VIEWPORT_H - 18f, pill.bounds().bottom(), 0.5f);
            assertEquals(32f, pill.bounds().height(), 0.01f);
            assertTrue(pill.bounds().width() > 32f);

            if (theme.isHighContrast()) {
                assertTrue(localBlurs(fullCanvas).isEmpty(), "High-Contrast Saving indicator must emit 0 LocalBlur commands");
            } else {
                assertEquals(1, localBlurs(fullCanvas).size());
            }
            assertTrue(
                fullCanvas.commands().stream()
                    .filter(DrawCommand.Icon.class::isInstance)
                    .map(DrawCommand.Icon.class::cast)
                    .anyMatch(ic -> ic.icon() == IconId.SAVE && ic.filled() && ic.size() >= 18f),
                "Saving indicator must emit filled IconId.SAVE"
            );
            assertTrue(
                fullCanvas.commands().stream()
                    .filter(DrawCommand.Surface.class::isInstance)
                    .map(DrawCommand.Surface.class::cast)
                    .noneMatch(s -> s.bevelStyle() == BevelStyle.INSET),
                "Saving indicator must not paint a nested recessed icon box"
            );
            assertTrue(
                fullCanvas.commands().stream()
                    .filter(DrawCommand.Text.class::isInstance)
                    .map(DrawCommand.Text.class::cast)
                    .anyMatch(t -> "Saving level...".equals(t.text())
                        && t.fontRole() == FontRole.UI_SEMIBOLD
                        && Math.abs(t.size() - 12f) < 0.01f)
            );

            // Opacity fade loop must trigger 0 extra Taffy layouts and emit PushTransform(0, 0, opacity).
            long baselineLayouts = ui.layoutCount();
            for (float opacity : new float[] {0.85f, 0.55f, 0.25f}) {
                assertFalse(view.update(new SavingIndicatorView.State(true, opacity, "Saving level...")));
                assertFalse(ui.isLayoutDirty());
                RecordingCanvas fadeCanvas = new RecordingCanvas();
                ui.render(fadeCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
                List<DrawCommand.PushTransform> transforms = pushTransforms(fadeCanvas);
                assertEquals(1, transforms.size());
                assertEquals(0f, transforms.getFirst().offsetX(), 0.01f);
                assertEquals(0f, transforms.getFirst().offsetY(), 0.01f);
                assertEquals(opacity, transforms.getFirst().opacity(), 0.01f);
            }
            assertFalse(view.update(new SavingIndicatorView.State(true, 0f, "Saving level...")));
            RecordingCanvas zeroCanvas = new RecordingCanvas();
            ui.render(zeroCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertTrue(zeroCanvas.commands().isEmpty(), "Zero opacity must emit 0 draw commands");
            assertEquals(baselineLayouts, ui.layoutCount(), "Opacity fade must trigger 0 extra Taffy layouts");

            // Label change triggers structural relayout cleanly.
            assertTrue(view.update(new SavingIndicatorView.State(true, 1.0f, "Saving chunks and entities...")));
            ui.render(new RecordingCanvas(), VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertEquals(baselineLayouts + 1L, ui.layoutCount());
        }
    }

    @Test
    void demoTimerRendersAcrossThemesNormalAndExpiredWithSharpCorners() {
        for (UiTheme theme : ALL_THEMES) {
            DemoTimerView view = new DemoTimerView();
            UiRoot ui = new UiRoot(view.root());
            ui.setTheme(theme);

            DemoTimerView.State normal = new DemoTimerView.State(true, "Time remaining: 5d 00h", false);
            assertTrue(view.update(normal));
            assertEquals(normal, view.state());

            RecordingCanvas normalCanvas = new RecordingCanvas();
            ui.render(normalCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(normalCanvas, "DemoTimerNormal(" + theme.mode() + ")");

            var pill = ui.findById("hud-demo-timer-pill");
            assertNotNull(pill);
            assertEquals(VIEWPORT_W - 20f, pill.bounds().right(), 0.5f);
            assertEquals(18f, pill.bounds().y(), 0.5f);
            assertEquals(34f, pill.bounds().height(), 0.01f);

            if (theme.isHighContrast()) {
                assertTrue(localBlurs(normalCanvas).isEmpty(), "High-Contrast Demo timer must emit 0 LocalBlur commands");
            } else {
                assertEquals(1, localBlurs(normalCanvas).size());
            }

            DrawCommand.Icon normalClock = normalCanvas.commands().stream()
                .filter(DrawCommand.Icon.class::isInstance)
                .map(DrawCommand.Icon.class::cast)
                .filter(ic -> ic.icon() == IconId.CLOCK && ic.filled())
                .findFirst()
                .orElse(null);
            assertNotNull(normalClock, "Demo timer must emit filled IconId.CLOCK");
            assertTrue(normalClock.size() >= 19f, "Demo timer icon must render generously without a box");
            assertTrue(
                normalCanvas.commands().stream()
                    .filter(DrawCommand.Surface.class::isInstance)
                    .map(DrawCommand.Surface.class::cast)
                    .noneMatch(s -> s.bevelStyle() == BevelStyle.INSET),
                "Demo timer must not paint a nested recessed icon box"
            );

            DrawCommand.Text normalText = normalCanvas.commands().stream()
                .filter(DrawCommand.Text.class::isInstance)
                .map(DrawCommand.Text.class::cast)
                .findFirst()
                .orElse(null);
            assertNotNull(normalText);
            assertEquals("Time remaining: 5d 00h", normalText.text());
            assertEquals(FontRole.UI_SEMIBOLD, normalText.fontRole());
            assertEquals(12.5f, normalText.size(), 0.01f);
            assertEquals(theme.ink(), normalText.color());

            // Flipping expired without changing label is visual-only (0 extra Taffy layouts) and shifts to warning palette.
            long baselineLayouts = ui.layoutCount();
            DemoTimerView.State expired = new DemoTimerView.State(true, "Time remaining: 5d 00h", true);
            assertFalse(view.update(expired));
            assertFalse(ui.isLayoutDirty());

            RecordingCanvas expiredCanvas = new RecordingCanvas();
            ui.render(expiredCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertSharpCorners(expiredCanvas, "DemoTimerExpired(" + theme.mode() + ")");
            assertEquals(baselineLayouts, ui.layoutCount(), "Expired tone flip must trigger 0 extra Taffy layouts");

            DrawCommand.Icon expiredClock = expiredCanvas.commands().stream()
                .filter(DrawCommand.Icon.class::isInstance)
                .map(DrawCommand.Icon.class::cast)
                .filter(ic -> ic.icon() == IconId.CLOCK && ic.filled())
                .findFirst()
                .orElse(null);
            assertNotNull(expiredClock);
            DrawCommand.Text expiredText = expiredCanvas.commands().stream()
                .filter(DrawCommand.Text.class::isInstance)
                .map(DrawCommand.Text.class::cast)
                .findFirst()
                .orElse(null);
            assertNotNull(expiredText);
            assertNotEquals(normalText.color(), expiredText.color(), "Expired timer text should adopt warning semantic tint");
            if (!theme.isHighContrast()) {
                assertNotEquals(normalClock.color(), expiredClock.color(), "Expired timer icon should adopt warning semantic tint");
            }

            // Hiding demo timer emits 0 commands.
            assertTrue(view.update(DemoTimerView.State.EMPTY));
            RecordingCanvas hiddenCanvas = new RecordingCanvas();
            ui.render(hiddenCanvas, VIEWPORT_W, VIEWPORT_H, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertTrue(hiddenCanvas.commands().isEmpty());
        }
    }
}
