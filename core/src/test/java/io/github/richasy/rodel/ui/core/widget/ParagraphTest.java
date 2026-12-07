package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ParagraphTest {
    @Test
    void wrapsMixedLatinCjkAndExplicitNewlines() {
        List<String> lines = Paragraph.wrapLines(
            "Keep this world's settings and rules.\n在村庄附近安全出生并准备世界。",
            160f,
            TextMeasurer.MONOSPACE_TEST,
            FontRole.UI_REGULAR,
            14f
        );
        assertTrue(lines.size() >= 3, "Expected multi-line wrapping across explicit newline and width limit");
    }

    @Test
    void emptyParagraphMeasuresZeroHeight() {
        Paragraph p = Ui.paragraph("");
        Size2f size = p.measureIntrinsic(
            new Size2f(Float.NaN, Float.NaN),
            new LayoutConstraint(240f, true, 100f, true),
            TextMeasurer.MONOSPACE_TEST
        );
        assertEquals(0f, size.height(), 0.01f);
    }
}
