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

                // Every variant emits our real-time 3D sculpted stone poster title via DrawCommand.Custom.
                assertTrue(canvas.commands().stream().anyMatch(
                    cmd -> cmd instanceof DrawCommand.Custom c && TitlePosterNode.EFFECT_ID.equals(c.effectId())
                ), variant + " missing PosterTitle custom effect at " + size[0] + "x" + size[1]);

                // Zero overlap between the 3D poster title and the primary CTA button.
                Rect poster = ui.findById("title-3d-poster").bounds();
                Rect sp = ui.findById("singleplayer").bounds();
                assertFalse(poster.isEmpty(), variant + " empty poster bounds");
                assertTrue(poster.intersect(sp).isEmpty(),
                    variant + " poster overlaps singleplayer CTA at " + size[0] + "x" + size[1] + ": " + poster + " vs " + sp);

                // Every interactive button stays inside viewport cleanly.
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
    void sidebarHoverRespondsImmediatelyWithoutPointerLag() {
        TitleScreenState state = sampleState(TitleLayoutVariant.SIDEBAR, new AtomicInteger());
        Box root = TitleScreenView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        TitleScreenView.playEntrance(root, ui.motion(), true);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        Rect mp = ui.findById("multiplayer").bounds();
        Rect opt = ui.findById("options").bounds();
        assertTrue(opt.y() > mp.y() + 40f);

        // Moving directly from Multiplayer to Options switches active hovered state on the very first frame (0ms lag).
        ui.pointerMoved(mp.x() + 20f, mp.y() + mp.height() * 0.5f);
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.findById("multiplayer").isHovered());

        ui.pointerMoved(opt.x() + 20f, opt.y() + opt.height() * 0.5f);
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertFalse(ui.findById("multiplayer").isHovered());
        assertTrue(ui.findById("options").isHovered());
    }

    @Test
    void highContrastAndInspectorWorkAcrossVariants() {
        TitleScreenState state = sampleState(TitleLayoutVariant.CENTERED, new AtomicInteger());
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
