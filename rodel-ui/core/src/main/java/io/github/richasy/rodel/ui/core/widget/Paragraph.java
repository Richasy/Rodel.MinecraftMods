package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Multi-line wrapped prose widget with mixed CJK, Latin, and explicit newline wrapping
 * plus accurate intrinsic Taffy height measurement.
 */
public final class Paragraph extends UiNode<Paragraph> {
    private String text;
    private FontRole fontRole = FontRole.UI_REGULAR;
    private float fontSize = 14f;
    private float lineGap = 3f;
    private Function<UiTheme, Integer> colorResolver = UiTheme::ink;
    private DrawCommand.TextAlign align = DrawCommand.TextAlign.LEFT;

    public Paragraph(@Nullable String text) {
        this.text = text != null ? text : "";
        widthPercent(1f);
        shrink(0f);
    }

    public String text() {
        return text;
    }

    public Paragraph text(@Nullable String text) {
        String next = text != null ? text : "";
        if (!this.text.equals(next)) {
            this.text = next;
            markLayoutDirty();
        }
        return this;
    }

    public Paragraph fontRole(FontRole role) {
        if (role != null && role != this.fontRole) {
            this.fontRole = role;
            markLayoutDirty();
        }
        return this;
    }

    public Paragraph fontSize(float size) {
        if (size > 0f && Math.abs(size - this.fontSize) > 0.01f) {
            this.fontSize = size;
            markLayoutDirty();
        }
        return this;
    }

    public Paragraph lineGap(float gap) {
        float clamped = Math.max(0f, gap);
        if (Math.abs(clamped - this.lineGap) > 0.01f) {
            this.lineGap = clamped;
            markLayoutDirty();
        }
        return this;
    }

    public Paragraph color(Function<UiTheme, Integer> resolver) {
        this.colorResolver = resolver != null ? resolver : UiTheme::ink;
        markVisualDirty();
        return this;
    }

    public Paragraph muted() {
        return color(UiTheme::muted);
    }

    public Paragraph quiet() {
        return color(UiTheme::quiet);
    }

    public Paragraph align(DrawCommand.TextAlign align) {
        this.align = align != null ? align : DrawCommand.TextAlign.LEFT;
        markVisualDirty();
        return this;
    }

    @Override
    public Paragraph grow(float grow) {
        if (grow > 0f) {
            widthAuto();
            shrink(1f);
        }
        return super.grow(grow);
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(
        Size2f knownDimensions,
        LayoutConstraint constraint,
        TextMeasurer measurer
    ) {
        float maxW = knownDimensions.hasWidth()
            ? knownDimensions.width()
            : (constraint.definiteWidth() ? Math.max(80f, constraint.availableWidth()) : 680f);
        List<String> lines = wrapLines(text, maxW, measurer, fontRole, fontSize);
        float textLineH = measurer.lineHeight(fontRole, fontSize);
        float naturalH = lines.isEmpty()
            ? 0f
            : lines.size() * textLineH + Math.max(0, lines.size() - 1) * lineGap;
        float h = knownDimensions.hasHeight()
            ? knownDimensions.height()
            : naturalH;
        return new Size2f((float) Math.ceil(maxW), (float) Math.ceil(h));
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        if (text.isEmpty() || bounds().isEmpty()) {
            return;
        }
        List<String> lines = wrapLines(
            text,
            Math.max(40f, bounds().width()),
            ctx.textMeasurer(),
            fontRole,
            fontSize
        );
        if (lines.isEmpty()) {
            return;
        }
        float textLineH = ctx.textMeasurer().lineHeight(fontRole, fontSize);
        float step = textLineH + lineGap;
        float contentH = lines.size() * textLineH + Math.max(0, lines.size() - 1) * lineGap;
        float y = bounds().y() + (bounds().height() - contentH) * 0.5f;
        int color = colorResolver.apply(ctx.theme());
        for (String line : lines) {
            canvas.text(
                line,
                bounds().x(),
                y,
                bounds().width(),
                fontRole,
                fontSize,
                color,
                align,
                false
            );
            y += step;
        }
    }

    public static List<String> wrapLines(
        String raw,
        float maxWidth,
        TextMeasurer measurer,
        FontRole role,
        float size
    ) {
        List<String> out = new ArrayList<>();
        if (raw.isEmpty()) {
            return out;
        }
        int len = raw.length();
        int start = 0;
        while (start <= len) {
            int nl = raw.indexOf('\n', start);
            String paragraph = nl < 0 ? raw.substring(start) : raw.substring(start, nl);
            wrapParagraph(paragraph.replace("\r", ""), maxWidth, measurer, role, size, out);
            if (nl < 0) {
                break;
            }
            start = nl + 1;
        }
        return out;
    }

    private static void wrapParagraph(
        String paragraph,
        float maxWidth,
        TextMeasurer measurer,
        FontRole role,
        float size,
        List<String> out
    ) {
        if (paragraph.isEmpty()) {
            out.add("");
            return;
        }
        if (measurer.measureWidth(paragraph, role, size) <= maxWidth) {
            out.add(paragraph);
            return;
        }
        List<String> tokens = tokenizeForWrap(paragraph);
        StringBuilder line = new StringBuilder();
        for (String rawToken : tokens) {
            String token = rawToken;
            String candidate = line + token;
            if (!line.isEmpty() && measurer.measureWidth(candidate.stripTrailing(), role, size) > maxWidth) {
                out.add(line.toString().stripTrailing());
                line.setLength(0);
                token = token.stripLeading();
            }
            if (measurer.measureWidth(token.stripTrailing(), role, size) > maxWidth) {
                for (int c = 0; c < token.length(); c++) {
                    char ch = token.charAt(c);
                    if (!line.isEmpty() && measurer.measureWidth(line.toString() + ch, role, size) > maxWidth) {
                        out.add(line.toString().stripTrailing());
                        line.setLength(0);
                    }
                    line.append(ch);
                }
            } else {
                line.append(token);
            }
        }
        if (!line.isEmpty()) {
            out.add(line.toString().stripTrailing());
        }
    }

    private static List<String> tokenizeForWrap(String text) {
        List<String> tokens = new ArrayList<>();
        int len = text.length();
        int i = 0;
        while (i < len) {
            char ch = text.charAt(i);
            if (Character.isWhitespace(ch)) {
                int start = i;
                while (i < len && Character.isWhitespace(text.charAt(i))) {
                    i++;
                }
                tokens.add(text.substring(start, i));
            } else if (isCjk(ch)) {
                int start = i++;
                while (i < len && isClosingPunctuation(text.charAt(i))) {
                    i++;
                }
                tokens.add(text.substring(start, i));
            } else {
                int start = i;
                while (i < len && !Character.isWhitespace(text.charAt(i)) && !isCjk(text.charAt(i))) {
                    i++;
                }
                tokens.add(text.substring(start, i));
            }
        }
        return tokens;
    }

    private static boolean isCjk(char ch) {
        Character.UnicodeBlock block = Character.UnicodeBlock.of(ch);
        return Objects.equals(block, Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS)
            || Objects.equals(block, Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A)
            || Objects.equals(block, Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS)
            || Objects.equals(block, Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION)
            || Objects.equals(block, Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS)
            || Objects.equals(block, Character.UnicodeBlock.HIRAGANA)
            || Objects.equals(block, Character.UnicodeBlock.KATAKANA)
            || Objects.equals(block, Character.UnicodeBlock.HANGUL_SYLLABLES);
    }

    private static boolean isClosingPunctuation(char ch) {
        return ch == '，' || ch == '。' || ch == '！' || ch == '？' || ch == '、'
            || ch == '：' || ch == '；' || ch == '）' || ch == '】' || ch == '》'
            || ch == '”' || ch == '’' || ch == ',' || ch == '.' || ch == '!'
            || ch == '?' || ch == ')' || ch == ']' || ch == ':' || ch == ';';
    }
}
