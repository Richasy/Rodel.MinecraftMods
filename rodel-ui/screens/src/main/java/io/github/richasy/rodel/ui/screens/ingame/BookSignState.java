package io.github.richasy.rodel.ui.screens.ingame;

import java.util.function.Consumer;

/**
 * Pure-Java presentation model for {@code BookSignScreen}.
 */
public final class BookSignState {
    public static final int MAX_TITLE_LENGTH = 15;

    public record Strings(
        String eyebrow,
        String title,
        String enterTitleLabel,
        String titlePlaceholder,
        String authorLine,
        String pageCountLabel,
        String warningTitle,
        String warningMessage,
        String signAndCloseLabel,
        String cancelLabel
    ) {}

    private final Strings strings;
    private final Consumer<String> onSignAndClose;
    private final Runnable onCancel;
    private String bookTitle;

    public BookSignState(
        Strings strings,
        String initialTitle,
        Consumer<String> onSignAndClose,
        Runnable onCancel
    ) {
        this.strings = strings;
        this.bookTitle = initialTitle != null ? initialTitle : "";
        this.onSignAndClose = onSignAndClose;
        this.onCancel = onCancel;
    }

    public Strings strings() {
        return strings;
    }

    public String bookTitle() {
        return bookTitle;
    }

    public void setBookTitle(String title) {
        this.bookTitle = title != null ? title : "";
    }

    public boolean canFinalize() {
        return !bookTitle.trim().isEmpty();
    }

    public String titleCounterText() {
        return bookTitle.length() + " / " + MAX_TITLE_LENGTH;
    }

    public void signAndClose() {
        if (canFinalize()) {
            onSignAndClose.accept(bookTitle.trim());
        }
    }

    public void cancel() {
        onCancel.run();
    }
}
