package io.github.richasy.rodel.ui.screens.common;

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
import java.util.function.ToIntFunction;

/**
 * Multi-line wrapped prose node supporting mixed CJK, Latin, and URL tokenization with accurate
 * intrinsic height measurement and zero hardcoded colors.
 */
public final class WrappedParagraphNode extends UiNode<WrappedParagraphNode> {
    private String text;
    private final float fontSize;
    private final FontRole fontRole;
    private final @Nullable ToIntFunction<UiTheme> colorProvider;

    public WrappedParagraphNode(String text, float fontSize) {
        this(text, fontSize, FontRole.UI_REGULAR, null);
    }

    public WrappedParagraphNode(
        String text,
        float fontSize,
        FontRole fontRole,
        @Nullable ToIntFunction<UiTheme> colorProvider
    ) {
        this.text = text != null ? text : "";
        this.fontSize = fontSize;
        this.fontRole = fontRole != null ? fontRole : FontRole.UI_REGULAR;
        this.colorProvider = colorProvider;
        widthPercent(1f);
        shrink(0f);
    }

    public String text() {
        return text;
    }

    public WrappedParagraphNode text(@Nullable String text) {
        String next = text != null ? text : "";
        if (!this.text.equals(next)) {
            this.text = next;
            markLayoutDirty();
        }
        return this;
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        float maxW = known.hasWidth()
            ? known.width()
            : (constraint.definiteWidth() ? Math.max(120f, constraint.availableWidth()) : 680f);
        List<String> lines = wrapLines(text, maxW, measurer, fontRole, fontSize);
        float lineH = measurer.lineHeight(fontRole, fontSize) + 3f;
        float h = known.hasHeight()
            ? known.height()
            : (text.isEmpty() ? 0f : Math.max(lineH, lines.size() * lineH));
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
        float lineH = ctx.textMeasurer().lineHeight(fontRole, fontSize) + 3f;
        float y = bounds().y();
        int color = colorProvider != null ? colorProvider.applyAsInt(ctx.theme()) : ctx.theme().ink();
        for (String line : lines) {
            canvas.text(
                line,
                bounds().x(),
                y,
                bounds().width(),
                fontRole,
                fontSize,
                color,
                DrawCommand.TextAlign.LEFT,
                false
            );
            y += lineH;
        }
    }

    private static List<String> wrapLines(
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
            if (line.length() > 0 && measurer.measureWidth(candidate.stripTrailing(), role, size) > maxWidth) {
                out.add(line.toString().stripTrailing());
                line.setLength(0);
                token = token.stripLeading();
            }
            if (measurer.measureWidth(token.stripTrailing(), role, size) > maxWidth) {
                for (int c = 0; c < token.length(); c++) {
                    char ch = token.charAt(c);
                    if (line.length() > 0 && measurer.measureWidth(line.toString() + ch, role, size) > maxWidth) {
                        out.add(line.toString().stripTrailing());
                        line.setLength(0);
                    }
                    line.append(ch);
                }
            } else {
                line.append(token);
            }
        }
        if (line.length() > 0) {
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
