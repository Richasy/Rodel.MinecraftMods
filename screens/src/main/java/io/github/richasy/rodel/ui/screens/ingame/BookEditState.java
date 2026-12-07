package io.github.richasy.rodel.ui.screens.ingame;

import java.util.function.Consumer;

/**
 * Pure-Java presentation model for {@code BookEditScreen}.
 */
public final class BookEditState {
    public static final int MAX_PAGE_CHARS = 1024;
    public static final int MAX_PAGES = 100;

    public record Strings(
        String eyebrow,
        String title,
        String editorPlaceholder,
        String prevPage,
        String nextPage,
        String newPageLabel,
        String signLabel,
        String doneLabel,
        String pageIndicatorFormat,
        String charBudgetFormat
    ) {}

    private final Strings strings;
    private final Consumer<String> onPageTextChanged;
    private final Runnable onPrevPage;
    private final Runnable onNextPage;
    private final Runnable onSign;
    private final Runnable onDone;

    private int currentPage;
    private int pageCount;
    private String currentText;

    public BookEditState(
        Strings strings,
        int currentPage,
        int pageCount,
        String initialText,
        Consumer<String> onPageTextChanged,
        Runnable onPrevPage,
        Runnable onNextPage,
        Runnable onSign,
        Runnable onDone
    ) {
        this.strings = strings;
        this.currentPage = Math.max(0, currentPage);
        this.pageCount = Math.max(1, pageCount);
        this.currentText = initialText != null ? initialText : "";
        this.onPageTextChanged = onPageTextChanged;
        this.onPrevPage = onPrevPage;
        this.onNextPage = onNextPage;
        this.onSign = onSign;
        this.onDone = onDone;
    }

    public Strings strings() {
        return strings;
    }

    public int currentPage() {
        return currentPage;
    }

    public int pageCount() {
        return pageCount;
    }

    public String currentText() {
        return currentText;
    }

    public boolean hasPrevPage() {
        return currentPage > 0;
    }

    public boolean canAdvancePage() {
        return currentPage < MAX_PAGES - 1 && (currentPage < pageCount - 1 || !currentText.isEmpty());
    }

    public boolean willAppendNewPage() {
        return currentPage == pageCount - 1 && currentPage < MAX_PAGES - 1 && !currentText.isEmpty();
    }

    public void syncPage(int nextPage, int nextCount, String nextText) {
        this.currentPage = Math.max(0, nextPage);
        this.pageCount = Math.max(1, nextCount);
        this.currentText = nextText != null ? nextText : "";
    }

    public void updateText(String text) {
        this.currentText = text != null ? text : "";
        onPageTextChanged.accept(this.currentText);
    }

    public String pageIndicatorText() {
        return String.format(java.util.Locale.ROOT, strings.pageIndicatorFormat(), currentPage + 1, pageCount);
    }

    public String charBudgetText() {
        return String.format(java.util.Locale.ROOT, strings.charBudgetFormat(), currentText.length(), MAX_PAGE_CHARS);
    }

    public void prevPage() {
        if (hasPrevPage()) {
            onPrevPage.run();
        }
    }

    public void nextPage() {
        if (canAdvancePage()) {
            onNextPage.run();
        }
    }

    public void sign() {
        onSign.run();
    }

    public void done() {
        onDone.run();
    }
}
