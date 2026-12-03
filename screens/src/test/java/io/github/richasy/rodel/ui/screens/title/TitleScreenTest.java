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

    private static TitleScreenState sampleState(AtomicInteger spClicks, AtomicInteger themeClicks) {
        return new TitleScreenState(
            "JAVA EDITION",
            "Minecraft",
            "Pick up a block. Make this world yours.",
            "26.3  /  Fabric  /  Vulkan",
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
                new TitleAction("theme", "Light theme", IconId.THEME_LIGHT, false, true, "Light theme", themeClicks::incrementAndGet)
            ),
            ThemeMode.DARK,
            false
        );
    }

    @Test
    void wideLayoutPlacesRegionsCleanlyWithEntranceChoreography() {
        AtomicInteger spClicks = new AtomicInteger();
        AtomicInteger themeClicks = new AtomicInteger();
        TitleScreenState state = sampleState(spClicks, themeClicks);

        Box root = TitleScreenView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        TitleScreenView.playEntrance(root, ui.motion(), false);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.05f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.isAnimating(), "Entrance choreography should be active right after attach");
        assertTrue(canvas.commands().stream().anyMatch(DrawCommand.PushTransform.class::isInstance));

        // Settle entrance animations without causing additional layout passes.
        for (int i = 0; i < 30; i++) {
            canvas.clear();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        assertEquals(1L, ui.layoutCount());
        assertFalse(ui.isAnimating());

        Rect hero = ui.findById("title-hero").bounds();
        Rect panel = ui.findById("title-action-panel").bounds();
        Rect util = ui.findById("title-utility-bar").bounds();
        Rect sp = ui.findById("singleplayer").bounds();
        Rect mp = ui.findById("multiplayer").bounds();

        assertEquals(72f, hero.x(), 1f);
        assertEquals(720f - 72f, hero.bottom(), 1f);
        assertEquals(1280f - 72f, panel.right(), 1f);
        assertEquals(1280f - 72f, util.right(), 1f);
        assertTrue(hero.intersect(panel).isEmpty());
        assertTrue(hero.intersect(util).isEmpty());
        assertTrue(panel.intersect(util).isEmpty());
        assertTrue(sp.width() > mp.width() * 1.35f);

        ui.pointerDown(sp.x() + 10f, sp.y() + 10f, 0);
        ui.pointerUp(sp.x() + 10f, sp.y() + 10f, 0);
        assertEquals(1, spClicks.get());
    }

    @Test
    void compactTwoColumnButtonsStayStrictlyInsideActionPanelWithZeroOverflow() {
        TitleScreenState state = sampleState(new AtomicInteger(), new AtomicInteger());
        UiRoot ui = new UiRoot(TitleScreenView.compose(state, 800f, 560f));
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 800f, 560f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        Rect panel = ui.findById("title-action-panel").bounds();
        Rect hero = ui.findById("title-hero").bounds();
        assertTrue(panel.bottom() < hero.y(), "Compact top action panel must stay above hero");

        // Regression guard for 2-column compact overflow: every side button MUST sit strictly inside actionCard!
        for (String id : List.of("realms", "friends", "options", "quit")) {
            Rect btn = ui.findById(id).bounds();
            assertTrue(btn.x() >= panel.x(), id + " overflows left edge of panel");
            assertTrue(btn.right() <= panel.right(), id + " overflows right edge of panel: " + btn + " vs " + panel);
            assertTrue(btn.y() >= panel.y() && btn.bottom() <= panel.bottom(), id + " overflows vertical bounds of panel");
            assertTrue(btn.width() > 200f && btn.width() < panel.width() * 0.55f, id + " should span ~half panel width");
        }

        // Left and right columns in the same row must not overlap.
        assertTrue(ui.findById("realms").bounds().intersect(ui.findById("friends").bounds()).isEmpty());
        assertTrue(ui.findById("options").bounds().intersect(ui.findById("quit").bounds()).isEmpty());
    }

    @Test
    void highContrastEliminatesShadowsAcrylicAndEntranceDelay() {
        TitleScreenState state = sampleState(new AtomicInteger(), new AtomicInteger());
        Box root = TitleScreenView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.HIGH_CONTRAST);
        TitleScreenView.playEntrance(root, ui.motion(), true);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertFalse(ui.isAnimating());
        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Shadow.class::isInstance));
        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Acrylic.class::isInstance));
    }
}
