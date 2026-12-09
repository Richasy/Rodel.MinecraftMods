package io.github.richasy.rodel.ui.screens.reporting;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Unified pure-Java presentation state for {@link AbuseReportComposerView}, powering vanilla
 * {@code ChatReportScreen}, {@code SkinReportScreen}, and {@code NameReportScreen}.
 */
public final class AbuseReportComposerState {
    public enum ReportKind {
        CHAT,
        SKIN,
        NAME
    }

    public record Strings(
        String eyebrow,
        String title,
        String selectChatLabel,
        String reasonSectionLabel,
        String selectReasonPlaceholder,
        String commentLabel,
        String commentPlaceholder,
        String attestationLabel,
        String skinDragHint,
        String backLabel,
        String sendLabel,
        String discardTitle,
        String discardMessage,
        String discardReturnLabel,
        String discardSaveDraftLabel,
        String discardLeaveLabel
    ) {
        public Strings {
            eyebrow = eyebrow != null ? eyebrow : "";
            title = title != null ? title : "";
            selectChatLabel = selectChatLabel != null ? selectChatLabel : "";
            reasonSectionLabel = reasonSectionLabel != null ? reasonSectionLabel : "";
            selectReasonPlaceholder = selectReasonPlaceholder != null ? selectReasonPlaceholder : "";
            commentLabel = commentLabel != null ? commentLabel : "";
            commentPlaceholder = commentPlaceholder != null ? commentPlaceholder : "";
            attestationLabel = attestationLabel != null ? attestationLabel : "";
            skinDragHint = skinDragHint != null ? skinDragHint : "";
            backLabel = backLabel != null ? backLabel : "";
            sendLabel = sendLabel != null ? sendLabel : "";
            discardTitle = discardTitle != null ? discardTitle : "";
            discardMessage = discardMessage != null ? discardMessage : "";
            discardReturnLabel = discardReturnLabel != null ? discardReturnLabel : "";
            discardSaveDraftLabel = discardSaveDraftLabel != null ? discardSaveDraftLabel : "";
            discardLeaveLabel = discardLeaveLabel != null ? discardLeaveLabel : "";
        }
    }

    private final ReportKind kind;
    private final Strings strings;
    private final @Nullable String reportedNameBanner;
    private final @Nullable String skinPreviewKey;
    private final int maxCommentsLength;

    private final Signal<String> selectedChatSummary = new Signal<>("");
    private final Signal<String> selectedReasonTitle = new Signal<>("");
    private final Signal<String> comments = new Signal<>("");
    private final Signal<Boolean> attested = new Signal<>(false);
    private final Signal<Boolean> canSend = new Signal<>(false);
    private final Signal<String> cannotSendReason = new Signal<>("");
    private final Signal<Boolean> hasDraftContent = new Signal<>(false);

    private final Runnable onSelectChat;
    private final Runnable onSelectReason;
    private final Consumer<String> onCommentsChanged;
    private final Consumer<Boolean> onAttestedChanged;
    private final Runnable onSend;
    private final Runnable onSaveDraftAndClose;
    private final Runnable onDiscardAndClose;
    private final Runnable onCloseDirectly;

    private @Nullable Runnable viewSyncCallback;
    private @Nullable Runnable discardPromptCallback;

    public AbuseReportComposerState(
        ReportKind kind,
        Strings strings,
        @Nullable String reportedNameBanner,
        @Nullable String skinPreviewKey,
        int maxCommentsLength,
        String initialComments,
        boolean initialAttested,
        Runnable onSelectChat,
        Runnable onSelectReason,
        Consumer<String> onCommentsChanged,
        Consumer<Boolean> onAttestedChanged,
        Runnable onSend,
        Runnable onSaveDraftAndClose,
        Runnable onDiscardAndClose,
        Runnable onCloseDirectly
    ) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.strings = Objects.requireNonNull(strings, "strings");
        this.reportedNameBanner = (reportedNameBanner != null && !reportedNameBanner.isBlank())
            ? reportedNameBanner.strip()
            : null;
        this.skinPreviewKey = (skinPreviewKey != null && !skinPreviewKey.isBlank()) ? skinPreviewKey : null;
        this.maxCommentsLength = Math.max(64, maxCommentsLength);
        this.comments.set(initialComments != null ? initialComments : "");
        this.attested.set(initialAttested);
        this.onSelectChat = onSelectChat != null ? onSelectChat : () -> {};
        this.onSelectReason = onSelectReason != null ? onSelectReason : () -> {};
        this.onCommentsChanged = onCommentsChanged != null ? onCommentsChanged : ignored -> {};
        this.onAttestedChanged = onAttestedChanged != null ? onAttestedChanged : ignored -> {};
        this.onSend = onSend != null ? onSend : () -> {};
        this.onSaveDraftAndClose = onSaveDraftAndClose != null ? onSaveDraftAndClose : () -> {};
        this.onDiscardAndClose = onDiscardAndClose != null ? onDiscardAndClose : () -> {};
        this.onCloseDirectly = onCloseDirectly != null ? onCloseDirectly : () -> {};
    }

    public ReportKind kind() {
        return kind;
    }

    public Strings strings() {
        return strings;
    }

    public @Nullable String reportedNameBanner() {
        return reportedNameBanner;
    }

    public @Nullable String skinPreviewKey() {
        return skinPreviewKey;
    }

    public int maxCommentsLength() {
        return maxCommentsLength;
    }

    public Signal<String> selectedChatSummary() {
        return selectedChatSummary;
    }

    public Signal<String> selectedReasonTitle() {
        return selectedReasonTitle;
    }

    public Signal<String> comments() {
        return comments;
    }

    public Signal<Boolean> attested() {
        return attested;
    }

    public Signal<Boolean> canSend() {
        return canSend;
    }

    public Signal<String> cannotSendReason() {
        return cannotSendReason;
    }

    public Signal<Boolean> hasDraftContent() {
        return hasDraftContent;
    }

    public void updateComputedState(
        @Nullable String chatSummary,
        @Nullable String reasonTitle,
        boolean buildable,
        @Nullable String blockerMessage,
        boolean draftHasContent
    ) {
        selectedChatSummary.set(chatSummary != null ? chatSummary : "");
        selectedReasonTitle.set(reasonTitle != null ? reasonTitle : "");
        canSend.set(buildable);
        cannotSendReason.set(blockerMessage != null ? blockerMessage : "");
        hasDraftContent.set(draftHasContent);
        syncView();
    }

    public void setCommentsFromUi(String value) {
        String safe = value != null ? value : "";
        comments.set(safe);
        onCommentsChanged.accept(safe);
    }

    public void setAttestedFromUi(boolean value) {
        attested.set(value);
        onAttestedChanged.accept(value);
    }

    public void invokeSelectChat() {
        onSelectChat.run();
    }

    public void invokeSelectReason() {
        onSelectReason.run();
    }

    public void invokeSend() {
        if (canSend.get()) {
            onSend.run();
        }
    }

    public void requestClose() {
        if (hasDraftContent.get()) {
            Runnable prompt = discardPromptCallback;
            if (prompt != null) {
                prompt.run();
                return;
            }
        }
        onCloseDirectly.run();
    }

    public void invokeSaveDraftAndClose() {
        onSaveDraftAndClose.run();
    }

    public void invokeDiscardAndClose() {
        onDiscardAndClose.run();
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public void setDiscardPromptCallback(@Nullable Runnable callback) {
        this.discardPromptCallback = callback;
    }

    public void syncView() {
        Runnable cb = viewSyncCallback;
        if (cb != null) {
            cb.run();
        }
    }
}
