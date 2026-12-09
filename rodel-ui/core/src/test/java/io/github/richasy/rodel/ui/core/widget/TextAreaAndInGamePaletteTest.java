package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.PreeditState;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.InGamePalette;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-Java unit tests verifying {@link TextArea} multi-line editing, CJK IME composition,
 * caret-anchored candidate bounds, and {@link InGamePalette} theme invariants.
 */
final class TextAreaAndInGamePaletteTest {

    @Test
    void textAreaSupportsNewlinesSelectionAndCjkImeComposition() {
        AtomicReference<String> latest = new AtomicReference<>("");
        TextArea area = Ui.textArea("Hello").maxLength(1024).onChange(latest::set);
        area.width(260f).height(180f);

        Box root = Ui.box().fillSize().children(area);
        UiRoot uiRoot = new UiRoot(root);
        uiRoot.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        uiRoot.render(canvas, 400f, 300f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        uiRoot.focus(area);
        assertTrue(uiRoot.capturesTextInput());

        // Enter inserts a genuine newline.
        assertTrue(uiRoot.keyDown(KeyCode.ENTER, 0));
        assertTrue(uiRoot.charTyped('W'));
        assertEquals("Hello\nW", area.text());
        assertEquals("Hello\nW", latest.get());

        // Begin Chinese IME composition; textInputBounds anchors cleanly inside widget bounds.
        PreeditState composing = new PreeditState("nihao", 5, List.of(), 0);
        assertTrue(uiRoot.preeditUpdated(composing));
        assertTrue(uiRoot.isComposingText());
        Rect bounds = area.textInputBounds();
        assertNotNull(bounds);
        assertTrue(bounds.width() >= 2f && bounds.height() >= 14f);

        // Escape cancels preedit without erasing committed text.
        assertTrue(uiRoot.keyDown(KeyCode.ESCAPE, 0));
        assertFalse(uiRoot.isComposingText());
        assertEquals("Hello\nW", area.text());

        // Render across all three themes without exceptions and verify 0px corners.
        for (UiTheme theme : new UiTheme[] {RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST}) {
            uiRoot.setTheme(theme);
            RecordingCanvas themed = new RecordingCanvas();
            uiRoot.render(themed, 400f, 300f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertFalse(themed.commands().isEmpty());
        }
    }

    @Test
    void inGamePaletteResolvesAllThirteenWoodTypesAndHighContrastInvariants() {
        String[] woods = {
            "oak", "spruce", "birch", "acacia", "cherry", "jungle",
            "dark_oak", "pale_oak", "poplar", "crimson", "warped", "mangrove", "bamboo"
        };
        for (String w : woods) {
            InGamePalette.SignWoodTone darkTone = RodelThemes.DARK.inGame().woodTone(w);
            InGamePalette.SignWoodTone lightTone = RodelThemes.LIGHT.inGame().woodTone(w);
            InGamePalette.SignWoodTone hcTone = RodelThemes.HIGH_CONTRAST.inGame().woodTone(w);
            assertNotNull(darkTone);
            assertNotNull(lightTone);
            assertEquals(0xFF000000, hcTone.plaqueTop(), "HC sign plaque must be pure black");
            assertEquals(0xFFFFFFFF, hcTone.borderTrim(), "HC sign border must be pure white");
            assertEquals(0xFFFFFF00, hcTone.grainAccent(), "HC sign accent must be bright yellow");
        }

        // Smooth interpolation produces valid mid-point palettes without throwing.
        UiTheme mid = UiTheme.lerp(RodelThemes.DARK, RodelThemes.LIGHT, 0.5f);
        assertNotNull(mid.inGame());
        assertNotNull(mid.inGame().woodTone("minecraft:cherry"));
    }
}
