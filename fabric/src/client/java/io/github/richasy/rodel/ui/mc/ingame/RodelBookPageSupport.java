package io.github.richasy.rodel.ui.mc.ingame;

import io.github.richasy.rodel.ui.screens.ingame.BookViewState;
import io.github.richasy.rodel.ui.screens.ingame.BookViewState.TextLine;
import io.github.richasy.rodel.ui.screens.ingame.BookViewState.TextSpan;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Converts a Minecraft {@link BookViewScreen.BookAccess} page into pure-Java
 * {@link BookViewState.TextLine} rows while collecting interactive {@link ClickEvent} targets.
 */
final class RodelBookPageSupport {
    private static final int VANILLA_WRAP_WIDTH = 164;

    private RodelBookPageSupport() {}

    record ConvertedPage(List<TextLine> lines, List<ClickEvent> clickEvents) {}

    static ConvertedPage convertPage(Font font, BookViewScreen.BookAccess access, int pageIndex) {
        if (access == null || access.getPageCount() <= 0) {
            return new ConvertedPage(List.of(), List.of());
        }
        int clamped = Math.max(0, Math.min(access.getPageCount() - 1, pageIndex));
        Component pageComp = access.getPage(clamped);
        if (pageComp == null) {
            return new ConvertedPage(List.of(), List.of());
        }
        List<FormattedCharSequence> split = font.split(pageComp, VANILLA_WRAP_WIDTH);
        List<TextLine> lines = new ArrayList<>(split.size());
        List<ClickEvent> clickEvents = new ArrayList<>();

        for (FormattedCharSequence seq : split) {
            List<TextSpan> spans = new ArrayList<>();
            StringBuilder buf = new StringBuilder();
            final Integer[] curRgb = {null};
            final boolean[] curBold = {false};
            final boolean[] curItalic = {false};
            final boolean[] curUnder = {false};
            final boolean[] curStrike = {false};
            final int[] curAction = {-1};
            final ClickEvent[] curClickObj = {null};
            final boolean[] hasRun = {false};

            seq.accept((index, style, codePoint) -> {
                TextColor tc = style.getColor();
                Integer rgb = tc != null ? (tc.getValue() & 0x00FFFFFF) : null;
                boolean bold = style.isBold();
                boolean italic = style.isItalic();
                boolean under = style.isUnderlined();
                boolean strike = style.isStrikethrough();
                ClickEvent click = style.getClickEvent();

                if (hasRun[0]
                    && (!Objects.equals(rgb, curRgb[0])
                        || bold != curBold[0]
                        || italic != curItalic[0]
                        || under != curUnder[0]
                        || strike != curStrike[0]
                        || !Objects.equals(click, curClickObj[0]))
                ) {
                    if (!buf.isEmpty()) {
                        spans.add(new TextSpan(buf.toString(), curRgb[0], curBold[0], curItalic[0], curUnder[0], curStrike[0], curAction[0]));
                        buf.setLength(0);
                    }
                }
                if (!hasRun[0] || !Objects.equals(click, curClickObj[0])) {
                    curClickObj[0] = click;
                    if (click != null) {
                        curAction[0] = clickEvents.size();
                        clickEvents.add(click);
                    } else {
                        curAction[0] = -1;
                    }
                }
                hasRun[0] = true;
                curRgb[0] = rgb;
                curBold[0] = bold;
                curItalic[0] = italic;
                curUnder[0] = under;
                curStrike[0] = strike;
                buf.appendCodePoint(codePoint);
                return true;
            });

            if (!buf.isEmpty()) {
                spans.add(new TextSpan(buf.toString(), curRgb[0], curBold[0], curItalic[0], curUnder[0], curStrike[0], curAction[0]));
            }
            lines.add(new TextLine(List.copyOf(spans)));
        }
        return new ConvertedPage(List.copyOf(lines), List.copyOf(clickEvents));
    }
}
