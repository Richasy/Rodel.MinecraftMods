package io.github.richasy.rodel.ui.screens.gallery;

import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.AbstractButtonNode;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

final class WidgetGalleryTest {

    @Test
    void widgetGalleryRendersCleanlyAcrossDarkLightAndHighContrastThemes() {
        for (UiTheme theme : new UiTheme[] {RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST}) {
            for (float[] viewport : new float[][] {{1280f, 720f}, {860f, 600f}}) {
                WidgetGalleryState state = new WidgetGalleryState(theme.mode(), null, null);
                Box root = WidgetGalleryView.compose(state, viewport[0], viewport[1]);
                UiRoot ui = new UiRoot(root);
                ui.setTheme(theme);
                WidgetGalleryView.playEntrance(root, ui.motion(), true);

                RecordingCanvas canvas = new RecordingCanvas();
                ui.render(canvas, viewport[0], viewport[1], 0.016f, TextMeasurer.MONOSPACE_TEST);

                assertFalse(canvas.commands().isEmpty());
                LivingBackdropNode galleryBackdrop = assertInstanceOf(LivingBackdropNode.class, ui.findById("gallery-backdrop"));
                assertEquals(LivingBackdropNode.Style.FULLSCREEN_EXPAND, galleryBackdrop.style());
                assertNotNull(ui.findById("gallery-nav"));
                assertNotNull(ui.findById("gallery-search"));
                assertNotNull(ui.findById("gallery-text-input"));
                assertNotNull(ui.findById("gallery-segmented"));
                assertNotNull(ui.findById("gallery-combobox"));
                assertNotNull(ui.findById("gallery-slider-distance"));
                assertNotNull(ui.findById("gallery-toggle-vsync"));
                assertNotNull(ui.findById("gallery-open-flyout"));
                assertNotNull(ui.findById("gallery-open-modal"));

                if (theme.isHighContrast()) {
                    assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Shadow.class::isInstance),
                        "High Contrast must emit zero shadows");
                    assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Acrylic.class::isInstance),
                        "High Contrast must emit zero acrylic blur");
                }
            }
        }
    }

    @Test
    void widgetGalleryInteractiveControlsFilterOverlaysAndThemeToggleUpdateState() {
        AtomicInteger backClicks = new AtomicInteger();
        WidgetGalleryState state = new WidgetGalleryState(ThemeMode.DARK, null, backClicks::incrementAndGet);
        Box root = WidgetGalleryView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Typing into TextInput updates state.profileName().
        TextInput textInput = assertInstanceOf(TextInput.class, ui.findById("gallery-text-input"));
        ui.focus(textInput);
        textInput.selectAll();
        for (char c : "Creative Lab".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        assertEquals("Creative Lab", state.profileName().get());

        // SearchBox filters rows & shows EmptyState when unmatched.
        TextInput search = assertInstanceOf(TextInput.class, ui.findById("gallery-search"));
        ui.focus(search);
        for (char c : "zzzz_no_match".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.findById("gallery-search-empty").isVisible());

        // Escape clears search and restores cards.
        assertTrue(ui.keyDown(io.github.richasy.rodel.ui.core.input.KeyCode.ESCAPE, 0));
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertFalse(ui.findById("gallery-search-empty").isVisible());
        assertTrue(ui.findById("gallery-card-selection").isVisible());

        // ToggleSwitch updates state.vsyncEnabled().
        ToggleSwitch vsync = assertInstanceOf(ToggleSwitch.class, ui.findById("gallery-toggle-vsync"));
        assertTrue(state.vsyncEnabled().get());
        vsync.toggle();
        assertFalse(state.vsyncEnabled().get());

        // ComboBox opens popup cleanly.
        ComboBox<?> combo = assertInstanceOf(ComboBox.class, ui.findById("gallery-combobox"));
        ScrollArea scroll = assertInstanceOf(ScrollArea.class, ui.findById("gallery-scroll"));
        assertTrue(scroll.maxScrollY() > 100f, "Gallery scroll area must preserve natural card heights and scroll cleanly");
        scroll.scrollIntoView(combo);
        combo.openPopup();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.overlays().hasOverlays());
        combo.closePopup();

        // Flyout & ModalDialog open and update state counters.
        BevelButton flyoutBtn = assertInstanceOf(BevelButton.class, ui.findById("gallery-open-flyout"));
        scroll.scrollIntoView(flyoutBtn);
        flyoutBtn.triggerClick();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.overlays().isOpen("gallery-flyout"));
        BevelButton flyoutAction = assertInstanceOf(BevelButton.class, ui.findById("gallery-flyout-action"));
        flyoutAction.triggerClick();
        assertEquals(1, state.flyoutActionCount().get());
        assertFalse(ui.overlays().isOpen("gallery-flyout"));

        BevelButton modalBtn = assertInstanceOf(BevelButton.class, ui.findById("gallery-open-modal"));
        modalBtn.triggerClick();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.overlays().hasModal());
        UiNode<?> modalCard = ui.findById("gallery-modal-card");
        assertNotNull(modalCard);
        ui.overlays().dismiss("gallery-modal");
        assertFalse(ui.overlays().hasModal());

        // Theme toggle & back callbacks fire cleanly.
        AbstractButtonNode<?> themeBtn = assertInstanceOf(AbstractButtonNode.class, ui.findById("gallery-theme-toggle"));
        themeBtn.triggerClick();
        assertEquals(ThemeMode.LIGHT, state.themeMode().get());

        AbstractButtonNode<?> backBtn = assertInstanceOf(AbstractButtonNode.class, ui.findById("gallery-back"));
        backBtn.triggerClick();
        assertEquals(1, backClicks.get());
    }
}
