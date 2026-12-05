package io.github.richasy.rodel.ui.screens.reporting;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.IntConsumer;

/**
 * Pure-Java presentation state for {@link ChatSelectionView}, replacing vanilla
 * {@code ChatSelectionScreen}.
 */
public final class ChatSelectionState {
    public sealed interface Entry permits MessageEntry, DividerEntry {}

    public record MessageEntry(
        int chatId,
        String senderName,
        String heading,
        String content,
        boolean reportable,
        boolean selected,
        @Nullable String tagLabel
    ) implements Entry {
        public MessageEntry {
            senderName = senderName != null ? senderName : "";
            heading = heading != null ? heading : "";
            content = content != null ? content : "";
            tagLabel = (tagLabel != null && !tagLabel.isBlank()) ? tagLabel.strip() : null;
        }
    }

    public record DividerEntry(String id, String text) implements Entry {
        public DividerEntry {
            Objects.requireNonNull(id, "id");
            text = text != null ? text : "";
        }
    }

    public record Strings(
        String eyebrow,
        String title,
        String contextNotice,
        String loadMoreLabel,
        String emptyTitle,
        String emptyDescription,
        String contextTagLabel,
        String confirmLabel,
        String backLabel
    ) {
        public Strings {
            eyebrow = eyebrow != null ? eyebrow : "";
            title = title != null ? title : "";
            contextNotice = contextNotice != null ? contextNotice : "";
            loadMoreLabel = loadMoreLabel != null ? loadMoreLabel : "";
            emptyTitle = emptyTitle != null ? emptyTitle : "";
            emptyDescription = emptyDescription != null ? emptyDescription : "";
            contextTagLabel = contextTagLabel != null ? contextTagLabel : "";
            confirmLabel = confirmLabel != null ? confirmLabel : "";
            backLabel = backLabel != null ? backLabel : "";
        }
    }

    private final Strings strings;
    private final Signal<List<Entry>> entries = new Signal<>(List.of());
    private final Signal<String> selectedBadgeText = new Signal<>("");
    private final Signal<Boolean> canConfirm = new Signal<>(false);
    private final Signal<Boolean> hasMoreHistory = new Signal<>(false);
    private final IntConsumer onToggleMessage;
    private final Runnable onLoadMore;
    private final Runnable onConfirm;
    private final Runnable onBack;

    private @Nullable Runnable viewSyncCallback;

    public ChatSelectionState(
        Strings strings,
        IntConsumer onToggleMessage,
        Runnable onLoadMore,
        Runnable onConfirm,
        Runnable onBack
    ) {
        this.strings = Objects.requireNonNull(strings, "strings");
        this.onToggleMessage = onToggleMessage != null ? onToggleMessage : ignored -> {};
        this.onLoadMore = onLoadMore != null ? onLoadMore : () -> {};
        this.onConfirm = onConfirm != null ? onConfirm : () -> {};
        this.onBack = onBack != null ? onBack : () -> {};
    }

    public Strings strings() {
        return strings;
    }

    public Signal<List<Entry>> entries() {
        return entries;
    }

    public Signal<String> selectedBadgeText() {
        return selectedBadgeText;
    }

    public Signal<Boolean> canConfirm() {
        return canConfirm;
    }

    public Signal<Boolean> hasMoreHistory() {
        return hasMoreHistory;
    }

    public void updateEntries(
        List<Entry> nextEntries,
        String badgeText,
        boolean confirmEnabled,
        boolean moreAvailable
    ) {
        entries.set(nextEntries != null ? new ArrayList<>(nextEntries) : List.of());
        selectedBadgeText.set(badgeText != null ? badgeText : "");
        canConfirm.set(confirmEnabled);
        hasMoreHistory.set(moreAvailable);
        syncView();
    }

    public void invokeToggle(int chatId) {
        onToggleMessage.accept(chatId);
    }

    public void invokeLoadMore() {
        onLoadMore.run();
    }

    public void invokeConfirm() {
        if (canConfirm.get()) {
            onConfirm.run();
        }
    }

    public void invokeBack() {
        onBack.run();
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public void syncView() {
        Runnable cb = viewSyncCallback;
        if (cb != null) {
            cb.run();
        }
    }
}
