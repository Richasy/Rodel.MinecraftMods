package io.github.richasy.rodel.ui.screens.ingame;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.IntConsumer;

/**
 * Pure-Java presentation model shared by {@code BookViewScreen} and {@code LecternScreen}.
 */
public final class BookViewState {
    public record TextSpan(
        String text,
        @Nullable Integer customColorRgb,
        boolean bold,
        boolean italic,
        boolean underlined,
        boolean strikethrough,
        int clickActionId
    ) {}

    public record TextLine(List<TextSpan> spans) {}

    public record Strings(
        String eyebrow,
        String title,
        String prevPage,
        String nextPage,
        String doneLabel,
        String takeBookLabel,
        String emptyPageHint,
        String pageIndicatorFormat
    ) {}

    private final Strings strings;
    private final boolean lecternMode;
    private final boolean canTakeBook;
    private final Runnable onPrevPage;
    private final Runnable onNextPage;
    private final IntConsumer onClickSpan;
    private final Runnable onTakeBook;
    private final Runnable onClose;

    private int currentPage;
    private int pageCount;
    private List<TextLine> lines;
    private int lastTurnDirection;
    private int turnNonce;

    public BookViewState(
        Strings strings,
        boolean lecternMode,
        boolean canTakeBook,
        int currentPage,
        int pageCount,
        List<TextLine> lines,
        Runnable onPrevPage,
        Runnable onNextPage,
        IntConsumer onClickSpan,
        Runnable onTakeBook,
        Runnable onClose
    ) {
        this.strings = strings;
        this.lecternMode = lecternMode;
        this.canTakeBook = canTakeBook;
        this.currentPage = Math.max(0, currentPage);
        this.pageCount = Math.max(1, pageCount);
        this.lines = List.copyOf(lines);
        this.onPrevPage = onPrevPage;
        this.onNextPage = onNextPage;
        this.onClickSpan = onClickSpan;
        this.onTakeBook = onTakeBook;
        this.onClose = onClose;
    }

    public Strings strings() {
        return strings;
    }

    public boolean isLecternMode() {
        return lecternMode;
    }

    public boolean canTakeBook() {
        return lecternMode && canTakeBook;
    }

    public int currentPage() {
        return currentPage;
    }

    public int pageCount() {
        return pageCount;
    }

    public List<TextLine> lines() {
        return lines;
    }

    public boolean hasPrevPage() {
        return currentPage > 0;
    }

    public boolean hasNextPage() {
        return currentPage < pageCount - 1;
    }

    public int lastTurnDirection() {
        return lastTurnDirection;
    }

    public int turnNonce() {
        return turnNonce;
    }

    public void updatePage(int nextPage, int nextPageCount, List<TextLine> nextLines) {
        int clampedCount = Math.max(1, nextPageCount);
        int clampedPage = Math.max(0, Math.min(clampedCount - 1, nextPage));
        int dir = Integer.compare(clampedPage, this.currentPage);
        this.currentPage = clampedPage;
        this.pageCount = clampedCount;
        this.lines = List.copyOf(nextLines);
        if (dir != 0) {
            this.lastTurnDirection = dir;
            this.turnNonce++;
        }
    }

    public String pageIndicatorText() {
        return String.format(java.util.Locale.ROOT, strings.pageIndicatorFormat(), currentPage + 1, pageCount);
    }

    public void prevPage() {
        if (hasPrevPage()) {
            onPrevPage.run();
        }
    }

    public void nextPage() {
        if (hasNextPage()) {
            onNextPage.run();
        }
    }

    public void clickSpan(int actionId) {
        if (actionId >= 0) {
            onClickSpan.accept(actionId);
        }
    }

    public void takeBook() {
        onTakeBook.run();
    }

    public void close() {
        onClose.run();
    }
}
