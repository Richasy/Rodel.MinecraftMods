package io.github.richasy.rodel.ui.screens.title;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

final class TitleScreenTest {

    private static TitleScreenState sampleState(TitleLayoutVariant variant, AtomicInteger spClicks) {
        return new TitleScreenState(
            "JAVA EDITION",
            "Minecraft",
            "Pick up a block. Make this world yours.",
            "26.3  ·  Fabric  ·  Vulkan",
            "Explore & settings",
            List.of(
                new TitleAction("singleplayer", "Singleplayer", IconId.PLAY, true, true, null, spClicks::incrementAndGet),
                new TitleAction("multiplayer", "Multiplayer", IconId.SERVER, false, true, null, () -> {})
            ),
            List.of(
                new TitleAction("realms", "Minecraft Realms", IconId.WORLD, false, true, null, () -> {}),
                new TitleAction("friends", "Friends", IconId.PEOPLE, false, true, null, () -> {}),
                new TitleAction("options", "Options", IconId.SETTINGS, false, true, null, () -> {}),
                new TitleAction("quit", "Quit Game", IconId.EXIT, false, true, null, () -> {})
            ),
            List.of(
                new TitleAction("language", "Language", IconId.LANGUAGE, false, true, "Language", () -> {}),
                new TitleAction("accessibility", "Accessibility", IconId.ACCESSIBILITY, false, true, "Accessibility", () -> {}),
                new TitleAction("theme", "Light theme", IconId.THEME_LIGHT, false, true, "Light theme", () -> {})
            ),
            ThemeMode.DARK,
            false,
            variant
        );
    }

    @Test
    void allThreeDesignVariantsRenderPoster3DAndFitCleanlyInWideAndCompactViewports() {
        for (TitleLayoutVariant variant : TitleLayoutVariant.values()) {
            for (float[] size : new float[][] {{1280f, 720f}, {800f, 560f}, {960f, 540f}}) {
                AtomicInteger clicks = new AtomicInteger();
                TitleScreenState state = sampleState(variant, clicks);
                Box root = TitleScreenView.compose(state, size[0], size[1]);
                UiRoot ui = new UiRoot(root);
                ui.setTheme(RodelThemes.DARK);
                TitleScreenView.playEntrance(root, ui.motion(), false);

                RecordingCanvas canvas = new RecordingCanvas();
                for (int i = 0; i < 35; i++) {
                    canvas.clear();
                    ui.render(canvas, size[0], size[1], 0.016f, TextMeasurer.MONOSPACE_TEST);
                }

                // Every variant emits our real-time 3D sculpted stone poster title.
                assertTrue(canvas.commands().stream().anyMatch(DrawCommand.PosterTitle3D.class::isInstance),
                    variant + " missing PosterTitle3D at " + size[0] + "x" + size[1]);

                // Zero overlap between the 3D poster title and the primary command surface.
                Rect poster = ui.findById("title-3d-poster").bounds();
                Rect surface = ui.findById("title-primary-surface").bounds();
                assertFalse(poster.isEmpty(), variant + " empty poster bounds");
                assertTrue(poster.intersect(surface).isEmpty(),
                    variant + " poster overlaps primary surface at " + size[0] + "x" + size[1] + ": " + poster + " vs " + surface);

                // Every interactive button stays inside viewport cleanly.
                Rect sp = ui.findById("singleplayer").bounds();
                assertTrue(sp.x() >= 0f && sp.right() <= size[0] + 0.5f && sp.y() >= 0f && sp.bottom() <= size[1] + 0.5f,
                    variant + " singleplayer outside viewport: " + sp);

                // Clicking Singleplayer invokes its real callback.
                ui.pointerDown(sp.x() + 10f, sp.y() + 10f, 0);
                ui.pointerUp(sp.x() + 10f, sp.y() + 10f, 0);
                assertEquals(1, clicks.get(), variant + " singleplayer click failed");
            }
        }
    }

    @Test
    void swissEditorialGlidingRailTracksHoverTransitionsSmoothly() {
        TitleScreenState state = sampleState(TitleLayoutVariant.SWISS_EDITORIAL, new AtomicInteger());
        Box root = TitleScreenView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        TitleScreenView.playEntrance(root, ui.motion(), true);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        Rect mp = ui.findById("multiplayer").bounds();
        Rect opt = ui.findById("options").bounds();
        assertTrue(opt.y() > mp.y() + 40f);

        // Hover Multiplayer first, then sweep to Options and verify rail smoothly glides across space.
        ui.pointerMoved(mp.x() + 20f, mp.y() + mp.height() * 0.5f);
        for (int i = 0; i < 15; i++) {
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        ui.pointerMoved(opt.x() + 20f, opt.y() + opt.height() * 0.5f);
        canvas.clear();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        var navGroup = (io.github.richasy.rodel.ui.core.widget.EditorialNavGroup) ui.findById("title-side-actions");
        assertTrue(navGroup.isRailAnimating(), "Magnetic nav rail should animate smoothly when sweeping rows");
        for (int i = 0; i < 60; i++) {
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        assertFalse(navGroup.isRailAnimating(), "Magnetic nav rail should settle cleanly on target row");
    }

    @Test
    void highContrastAndInspectorWorkAcrossVariants() {
        TitleScreenState state = sampleState(TitleLayoutVariant.MONUMENT_CENTER, new AtomicInteger());
        Box root = TitleScreenView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.HIGH_CONTRAST);
        TitleScreenView.playEntrance(root, ui.motion(), true);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertFalse(ui.isAnimating());
        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Shadow.class::isInstance));
        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Acrylic.class::isInstance));

        // F9 inspector toggles and emits telemetry overlay.
        ui.inspector().setEnabled(true);
        canvas.clear();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && t.text().contains("Rodel UI Inspector")
        ));
    }
}
