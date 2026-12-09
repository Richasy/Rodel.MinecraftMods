package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java rich text run model, theme-adaptive contrast resolver, and multi-run line renderer for
 * HUD surfaces such as the Player Tab List. Preserves Minecraft run hues while enforcing legibility
 * across Light porcelain glass, Dark slate glass, and High-Contrast themes.
 */
public final class HudRichText {
    private static final int RGB_MASK = 16777215;
    private static final int CHANNEL_MASK = 255;
    private static final String ELLIPSIS = "\u2026";

    private HudRichText() {}

    /**
     * Single styled text span within a {@link Line}. When {@code hasExplicitRgb} is {@code false},
     * rendering resolves directly to the caller's {@code defaultInk}.
     */
    public record Run(
        String text,
        boolean hasExplicitRgb,
        int explicitRgb,
        boolean bold,
        boolean italic,
        boolean underlined,
        boolean strikethrough
    ) {
        public Run {
            text = text != null ? text : "";
            explicitRgb = hasExplicitRgb ? (explicitRgb & RGB_MASK) : 0;
        }

        /**
         * Creates an unstyled plain-text run that inherits the caller's default ink color.
         */
        public static Run plain(String text) {
            return new Run(text, false, 0, false, false, false, false);
        }
    }

    /**
     * Ordered sequence of rich text {@link Run}s forming a single rendered line.
     */
    public record Line(List<Run> runs) {
        public static final Line EMPTY = new Line(List.of());

        public Line {
            runs = runs != null ? List.copyOf(runs) : List.of();
        }

        /**
         * Creates a single-run plain line, returning {@link #EMPTY} when {@code text} is empty.
         */
        public static Line plain(String text) {
            if (text == null || text.isEmpty()) {
                return EMPTY;
            }
            return new Line(List.of(Run.plain(text)));
        }

        /**
         * Concatenates the plain character contents of every run in this line.
         */
        public String plainText() {
            if (runs.isEmpty()) {
                return "";
            }
            if (runs.size() == 1) {
                return runs.getFirst().text();
            }
            StringBuilder sb = new StringBuilder();
            for (Run run : runs) {
                sb.append(run.text());
            }
            return sb.toString();
        }

        /**
         * Returns {@code true} when this line contains no non-empty runs.
         */
        public boolean isEmpty() {
            for (Run run : runs) {
                if (!run.text().isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        /**
         * Returns {@code true} when every run in this line is blank.
         */
        public boolean isBlank() {
            for (Run run : runs) {
                if (!run.text().isBlank()) {
                    return false;
                }
            }
            return true;
        }
    }

    private record PreparedSegment(
        String text,
        FontRole role,
        int color,
        float width,
        boolean underlined,
        boolean strikethrough
    ) {}

    /**
     * Resolves an ARGB text color for {@code run} adapted for WCAG legibility under {@code theme}
     * while preserving the alpha channel carried by {@code defaultInk}.
     */
    public static int resolveRunColor(UiTheme theme, Run run, int defaultInk) {
        if (!run.hasExplicitRgb() || theme.isHighContrast()) {
            return defaultInk;
        }

        int rgb = run.explicitRgb();
        int r = (rgb >>> 16) & CHANNEL_MASK;
        int g = (rgb >>> 8) & CHANNEL_MASK;
        int b = rgb & CHANNEL_MASK;
        int alpha = (defaultInk >>> 24) & CHANNEL_MASK;
        float lum = 0.2126f * r + 0.7152f * g + 0.0722f * b;

        if (theme.isLight()) {
            int maxChannel = Math.max(r, Math.max(g, b));
            int minChannel = Math.min(r, Math.min(g, b));
            if ((maxChannel - minChannel) < 28 && lum > 200f) {
                return defaultInk;
            }
            if (lum > 115f) {
                float factor = Math.max(0.34f, Math.min(1.0f, 110f / lum));
                r = clampChannel(Math.round(r * factor));
                g = clampChannel(Math.round(g * factor));
                b = clampChannel(Math.round(b * factor));
            }
            return composeArgb(alpha, r, g, b);
        }

        int resolved = composeArgb(alpha, r, g, b);
        if (lum < 68f) {
            float deficit = (68f - lum) / 68f;
            float lift = 0.28f + 0.36f * deficit;
            int targetInk = ColorUtil.setAlpha(theme.ink(), alpha);
            resolved = ColorUtil.lerp(resolved, targetInk, lift);
        }
        return resolved;
    }

    /**
     * Measures the cumulative logical width of all runs in {@code line} at {@code fontSize}.
     */
    public static float measureLineWidth(Line line, TextMeasurer measurer, float fontSize) {
        if (line == null || line.runs().isEmpty() || fontSize <= 0f) {
            return 0f;
        }
        float total = 0f;
        for (Run run : line.runs()) {
            if (!run.text().isEmpty()) {
                total += measurer.measureWidth(run.text(), roleFor(run), fontSize);
            }
        }
        return total;
    }

    /**
     * Renders a multi-run rich text {@link Line} within {@code maxWidth}, supporting bold weight
     * selection, 1px sharp underline and strikethrough bars, alignment, and clean clipping or
     * ellipsis truncation.
     */
    public static void renderLine(
        SceneCanvas canvas,
        TextMeasurer measurer,
        UiTheme theme,
        Line line,
        float x,
        float y,
        float maxWidth,
        float fontSize,
        int defaultInk,
        DrawCommand.TextAlign align,
        boolean ellipsis
    ) {
        if (line == null || line.runs().isEmpty() || maxWidth <= 0f || fontSize <= 0f) {
            return;
        }
        int alpha = (defaultInk >>> 24) & CHANNEL_MASK;
        if (alpha == 0) {
            return;
        }

        @Nullable Run singleRun = findSingleNonEmptyRun(line);
        if (singleRun != null && !singleRun.underlined() && !singleRun.strikethrough()) {
            FontRole role = roleFor(singleRun);
            int color = resolveRunColor(theme, singleRun, defaultInk);
            float width = measurer.measureWidth(singleRun.text(), role, fontSize);
            if (!ellipsis && width > maxWidth) {
                String clipped = fitPrefix(singleRun.text(), role, fontSize, maxWidth, measurer);
                if (!clipped.isEmpty()) {
                    canvas.text(clipped, x, y, maxWidth, role, fontSize, color, align, false);
                }
            } else {
                canvas.text(singleRun.text(), x, y, maxWidth, role, fontSize, color, align, ellipsis);
            }
            return;
        }

        float totalWidth = measureLineWidth(line, measurer, fontSize);
        if (totalWidth <= 0f) {
            return;
        }

        List<PreparedSegment> segments;
        float drawnWidth;
        if (totalWidth <= maxWidth) {
            segments = new ArrayList<>(line.runs().size());
            for (Run run : line.runs()) {
                if (run.text().isEmpty()) {
                    continue;
                }
                FontRole role = roleFor(run);
                int color = resolveRunColor(theme, run, defaultInk);
                float runW = measurer.measureWidth(run.text(), role, fontSize);
                segments.add(new PreparedSegment(
                    run.text(),
                    role,
                    color,
                    runW,
                    run.underlined(),
                    run.strikethrough()
                ));
            }
            drawnWidth = totalWidth;
        } else {
            segments = buildTruncatedSegments(line, measurer, theme, maxWidth, fontSize, defaultInk, ellipsis);
            drawnWidth = 0f;
            for (PreparedSegment seg : segments) {
                drawnWidth += seg.width();
            }
        }

        if (segments.isEmpty()) {
            return;
        }

        float cursorX = switch (align) {
            case LEFT -> x;
            case CENTER -> x + Math.max(0f, (maxWidth - drawnWidth) * 0.5f);
            case RIGHT -> x + Math.max(0f, maxWidth - drawnWidth);
        };

        float lineHeight = measurer.lineHeight(FontRole.UI_REGULAR, fontSize);
        float underlineY = Math.round(y + lineHeight - 1.5f);
        float strikeY = Math.round(y + lineHeight * 0.48f);
        float radius = theme.cornerRadius();
        float rightEdge = x + maxWidth;

        for (PreparedSegment seg : segments) {
            float segBoxW = Math.max(seg.width(), Math.max(1f, rightEdge - cursorX));
            canvas.text(
                seg.text(),
                cursorX,
                y,
                segBoxW,
                seg.role(),
                fontSize,
                seg.color(),
                DrawCommand.TextAlign.LEFT,
                false
            );
            float barW = Math.min(seg.width(), Math.max(0f, rightEdge - cursorX));
            if (barW > 0f) {
                if (seg.underlined()) {
                    HudWidgetNodes.emitFlat(canvas, new Rect(cursorX, underlineY, barW, 1f), radius, seg.color());
                }
                if (seg.strikethrough()) {
                    HudWidgetNodes.emitFlat(canvas, new Rect(cursorX, strikeY, barW, 1f), radius, seg.color());
                }
            }
            cursorX += seg.width();
        }
    }

    private static List<PreparedSegment> buildTruncatedSegments(
        Line line,
        TextMeasurer measurer,
        UiTheme theme,
        float maxWidth,
        float fontSize,
        int defaultInk,
        boolean ellipsis
    ) {
        List<PreparedSegment> out = new ArrayList<>();
        float ellWidth = ellipsis ? measurer.measureWidth(ELLIPSIS, FontRole.UI_REGULAR, fontSize) : 0f;
        float budget = ellipsis ? Math.max(0f, maxWidth - ellWidth) : maxWidth;
        float used = 0f;
        @Nullable Run firstNonEmpty = null;

        for (Run run : line.runs()) {
            if (run.text().isEmpty()) {
                continue;
            }
            if (firstNonEmpty == null) {
                firstNonEmpty = run;
            }
            FontRole role = roleFor(run);
            int color = resolveRunColor(theme, run, defaultInk);
            float runW = measurer.measureWidth(run.text(), role, fontSize);
            if (used + runW <= budget) {
                out.add(new PreparedSegment(
                    run.text(),
                    role,
                    color,
                    runW,
                    run.underlined(),
                    run.strikethrough()
                ));
                used += runW;
                continue;
            }

            float avail = Math.max(0f, budget - used);
            String prefix = fitPrefix(run.text(), role, fontSize, avail, measurer);
            if (ellipsis) {
                String withEllipsis = prefix + ELLIPSIS;
                float segW = measurer.measureWidth(withEllipsis, role, fontSize);
                if (used + segW <= maxWidth + 0.5f) {
                    out.add(new PreparedSegment(
                        withEllipsis,
                        role,
                        color,
                        Math.min(segW, Math.max(0f, maxWidth - used)),
                        run.underlined(),
                        run.strikethrough()
                    ));
                } else if (ellWidth <= maxWidth && out.isEmpty()) {
                    out.add(new PreparedSegment(
                        ELLIPSIS,
                        role,
                        color,
                        Math.min(ellWidth, maxWidth),
                        run.underlined(),
                        run.strikethrough()
                    ));
                }
            } else if (!prefix.isEmpty()) {
                float prefixW = measurer.measureWidth(prefix, role, fontSize);
                out.add(new PreparedSegment(
                    prefix,
                    role,
                    color,
                    Math.min(prefixW, Math.max(0f, maxWidth - used)),
                    run.underlined(),
                    run.strikethrough()
                ));
            }
            return out;
        }

        if (ellipsis && firstNonEmpty != null && used + ellWidth <= maxWidth + 0.5f) {
            FontRole role = roleFor(firstNonEmpty);
            int color = resolveRunColor(theme, firstNonEmpty, defaultInk);
            out.add(new PreparedSegment(
                ELLIPSIS,
                role,
                color,
                Math.min(ellWidth, Math.max(0f, maxWidth - used)),
                false,
                false
            ));
        }
        return out;
    }

    private static String fitPrefix(
        String text,
        FontRole role,
        float fontSize,
        float maxWidth,
        TextMeasurer measurer
    ) {
        if (text.isEmpty() || maxWidth <= 0f) {
            return "";
        }
        if (measurer.measureWidth(text, role, fontSize) <= maxWidth) {
            return text;
        }
        int lo = 0;
        int hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            float w = measurer.measureWidth(text.substring(0, mid), role, fontSize);
            if (w <= maxWidth) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        if (lo > 0 && lo < text.length() && Character.isHighSurrogate(text.charAt(lo - 1))) {
            lo--;
        }
        return lo > 0 ? text.substring(0, lo) : "";
    }

    private static @Nullable Run findSingleNonEmptyRun(Line line) {
        @Nullable Run found = null;
        for (Run run : line.runs()) {
            if (!run.text().isEmpty()) {
                if (found != null) {
                    return null;
                }
                found = run;
            }
        }
        return found;
    }

    private static FontRole roleFor(Run run) {
        return run.bold() ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR;
    }

    private static int clampChannel(int value) {
        return Math.max(0, Math.min(CHANNEL_MASK, value));
    }

    private static int composeArgb(int alpha, int r, int g, int b) {
        return ((alpha & CHANNEL_MASK) << 24)
            | ((r & CHANNEL_MASK) << 16)
            | ((g & CHANNEL_MASK) << 8)
            | (b & CHANNEL_MASK);
    }
}
