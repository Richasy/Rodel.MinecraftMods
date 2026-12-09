package io.github.richasy.rodel.ui.mc.hud;

import io.github.richasy.rodel.ui.screens.hud.HudRichText;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Bridges Minecraft 26.3 {@link Component} and {@link FormattedCharSequence} rich text into pure-Java
 * {@link HudRichText.Line} runs for Rodel HUD overlays (Tab List, Toasts, Chat, Command Suggestions).
 */
public final class RodelRichTextConverter {
    private RodelRichTextConverter() {}

    public static HudRichText.Line fromComponent(@Nullable Component component) {
        if (component == null) {
            return HudRichText.Line.EMPTY;
        }
        return fromSequence(component.getVisualOrderText());
    }

    public static List<HudRichText.Line> splitComponent(@Nullable Component component, Font font, int maxWidthGui) {
        if (component == null) {
            return List.of();
        }
        List<FormattedCharSequence> wrapped = font.split(component, Math.max(24, maxWidthGui));
        return fromSequences(wrapped);
    }

    public static List<HudRichText.Line> fromSequences(@Nullable List<FormattedCharSequence> sequences) {
        if (sequences == null || sequences.isEmpty()) {
            return List.of();
        }
        List<HudRichText.Line> result = new ArrayList<>(sequences.size());
        for (FormattedCharSequence seq : sequences) {
            result.add(fromSequence(seq));
        }
        return result;
    }

    public static String plainText(@Nullable FormattedCharSequence sequence) {
        if (sequence == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        sequence.accept((index, style, codePoint) -> {
            sb.appendCodePoint(codePoint);
            return true;
        });
        return sb.toString();
    }

    public static HudRichText.Line fromSequence(@Nullable FormattedCharSequence sequence) {
        if (sequence == null) {
            return HudRichText.Line.EMPTY;
        }
        List<HudRichText.Run> runs = new ArrayList<>(4);
        StringBuilder buf = new StringBuilder();
        final boolean[] hasRun = {false};
        final boolean[] curHasRgb = {false};
        final int[] curRgb = {0};
        final boolean[] curBold = {false};
        final boolean[] curItalic = {false};
        final boolean[] curUnderline = {false};
        final boolean[] curStrike = {false};

        sequence.accept((index, style, codePoint) -> {
            TextColor tc = style.getColor();
            boolean hasRgb = tc != null;
            int rgb = hasRgb ? (tc.getValue() & 0x00FFFFFF) : 0;
            boolean bold = style.isBold();
            boolean italic = style.isItalic();
            boolean underline = style.isUnderlined();
            boolean strike = style.isStrikethrough();

            if (hasRun[0]
                && (hasRgb != curHasRgb[0]
                    || rgb != curRgb[0]
                    || bold != curBold[0]
                    || italic != curItalic[0]
                    || underline != curUnderline[0]
                    || strike != curStrike[0])
            ) {
                if (!buf.isEmpty()) {
                    runs.add(new HudRichText.Run(
                        buf.toString(),
                        curHasRgb[0],
                        curRgb[0],
                        curBold[0],
                        curItalic[0],
                        curUnderline[0],
                        curStrike[0]
                    ));
                    buf.setLength(0);
                }
            }
            hasRun[0] = true;
            curHasRgb[0] = hasRgb;
            curRgb[0] = rgb;
            curBold[0] = bold;
            curItalic[0] = italic;
            curUnderline[0] = underline;
            curStrike[0] = strike;
            buf.appendCodePoint(codePoint);
            return true;
        });

        if (!buf.isEmpty()) {
            runs.add(new HudRichText.Run(
                buf.toString(),
                curHasRgb[0],
                curRgb[0],
                curBold[0],
                curItalic[0],
                curUnderline[0],
                curStrike[0]
            ));
        }
        return runs.isEmpty() ? HudRichText.Line.EMPTY : new HudRichText.Line(runs);
    }
}
