package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SlotWellNodeTest {

    @Test
    void rendersSharpZeroCornerWellsAcrossAllVariantsAndThemes() {
        SlotWellNode standard = Ui.slotWell(0)
            .microBadge("1")
            .selectedHotbar(true)
            .slotHovered(true);
        SlotWellNode locked = Ui.slotWell(1)
            .locked(true);
        SlotWellNode output = Ui.slotWell(2, SlotWellNode.Variant.OUTPUT_LARGE)
            .hasItem(true)
            .slotHovered(true)
            .quickCraftTarget(true);
        SlotWellNode emptyIcon = Ui.slotWell(3, SlotWellNode.Variant.AUXILIARY)
            .emptyPlaceholderIcon(IconId.FLAME);

        Box root = Ui.row().gap(8f).children(standard, locked, output, emptyIcon);

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            UiRoot ui = new UiRoot(root);
            ui.setTheme(theme);
            ui.pointerMoved(22f, 22f);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, 320f, 120f, 0.016f, TextMeasurer.MONOSPACE_TEST);

            assertFalse(canvas.commands().isEmpty());
            for (DrawCommand cmd : canvas.commands()) {
                if (cmd instanceof DrawCommand.Surface s) {
                    assertEquals(0f, s.cornerRadius(), 1e-4f);
                } else if (cmd instanceof DrawCommand.Shadow s) {
                    assertEquals(0f, s.cornerRadius(), 1e-4f);
                } else if (cmd instanceof DrawCommand.Reveal r) {
                    assertEquals(0f, r.cornerRadius(), 1e-4f);
                }
            }
            boolean hasLockIcon = canvas.commands().stream()
                .anyMatch(c -> c instanceof DrawCommand.Icon i && i.icon() == IconId.LOCK);
            assertTrue(hasLockIcon, "Expected LOCK icon on empty locked SlotWellNode");
            boolean hasBadgeText = canvas.commands().stream()
                .anyMatch(c -> c instanceof DrawCommand.Text t && "1".equals(t.text()));
            assertTrue(hasBadgeText, "Expected microBadge text on hotbar SlotWellNode");
        }
    }

    @Test
    void inactiveSlotEmitsZeroDrawCommands() {
        SlotWellNode inactive = Ui.slotWell(0).slotActive(false);
        UiRoot ui = new UiRoot(Ui.box().children(inactive));
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 120f, 120f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().isEmpty());
    }
}
