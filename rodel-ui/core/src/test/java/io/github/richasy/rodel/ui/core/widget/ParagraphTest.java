package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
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

    @Test
    void singleLineOmitsTrailingLineGapAndCentersVerticallyInsideBounds() {
        Paragraph p = Ui.paragraph("单行提示文本").fontSize(12f).lineGap(4f);
        Size2f size = p.measureIntrinsic(
            new Size2f(Float.NaN, Float.NaN),
            new LayoutConstraint(400f, true, 100f, true),
            TextMeasurer.MONOSPACE_TEST
        );
        float expectedLineH = TextMeasurer.MONOSPACE_TEST.lineHeight(FontRole.UI_REGULAR, 12f);
        assertEquals((float) Math.ceil(expectedLineH), size.height(), 0.01f);

        Paragraph tall = Ui.paragraph("单行提示文本").fontSize(12f).height(30f);
        UiRoot root = new UiRoot(Ui.column().fillSize().children(tall));
        root.setTheme(RodelThemes.DARK);
        List<DrawCommand> cmds = new ArrayList<>();
        SceneCanvas canvas = cmds::add;
        root.render(canvas, 400f, 100f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        DrawCommand.Text drawn = cmds.stream()
            .filter(DrawCommand.Text.class::isInstance)
            .map(DrawCommand.Text.class::cast)
            .findFirst()
            .orElseThrow();
        assertEquals((30f - expectedLineH) * 0.5f, drawn.y(), 0.05f);
    }
}
