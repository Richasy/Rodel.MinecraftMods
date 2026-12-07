package io.github.richasy.rodel.ui.screens.hud;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Immutable pure-Java presentation models for the unfocused HUD chat feed, focused chat screen,
 * in-bed chat overlay, and command suggestions popup / syntax usage bar.
 */
public final class ChatHudState {
    public static final float DEFAULT_WIDTH_LOGICAL = 380f;
    public static final float DEFAULT_MAX_HEIGHT_LOGICAL = 220f;
    public static final float DEFAULT_BOTTOM_OFFSET_LOGICAL = 96f;
    public static final float OPACITY_EPSILON = 0.005f;

    private ChatHudState() {}

    /**
     * Semantic trust classification derived from vanilla {@code GuiMessageTag}.
     */
    public enum TagTone {
        NONE,
        SYSTEM,
        NOT_SECURE,
        MODIFIED,
        ERROR
    }

    /**
     * One wrapped visual chat line ordered bottom-up ({@code index 0} is the newest bottom line).
     */
    public record ChatLineEntry(
        int lineIndex,
        HudRichText.Line content,
        float opacity,
        TagTone tagTone,
        boolean showModifiedIcon,
        boolean endOfEntry
    ) {
        public ChatLineEntry {
            lineIndex = Math.max(0, lineIndex);
            content = content != null ? content : HudRichText.Line.EMPTY;
            opacity = Float.isFinite(opacity) ? Math.max(0f, Math.min(1f, opacity)) : 0f;
            tagTone = tagTone != null ? tagTone : TagTone.NONE;
        }
    }

    /**
     * Immutable state snapshot of the chat message feed shared between the unfocused HUD and the
     * focused chat screen.
     */
    public record ChatFeedState(
        boolean visible,
        boolean focused,
        float widthLogical,
        float maxHeightLogical,
        float bottomOffsetLogical,
        List<ChatLineEntry> visibleLines,
        int totalLines,
        int scrollOffsetLines,
        int visibleCapacityLines,
        boolean newMessagesBelow,
        @Nullable String restrictedNotice,
        @Nullable String queueNotice,
        @Nullable String hoveredTagTooltip
    ) {
        public static final ChatFeedState EMPTY = new ChatFeedState(
            false,
            false,
            DEFAULT_WIDTH_LOGICAL,
            DEFAULT_MAX_HEIGHT_LOGICAL,
            DEFAULT_BOTTOM_OFFSET_LOGICAL,
            List.of(),
            0,
            0,
            0,
            false,
            null,
            null,
            null
        );

        public ChatFeedState {
            widthLogical = Float.isFinite(widthLogical)
                ? Math.max(120f, widthLogical)
                : DEFAULT_WIDTH_LOGICAL;
            maxHeightLogical = Float.isFinite(maxHeightLogical)
                ? Math.max(24f, maxHeightLogical)
                : DEFAULT_MAX_HEIGHT_LOGICAL;
            bottomOffsetLogical = Float.isFinite(bottomOffsetLogical)
                ? Math.max(0f, bottomOffsetLogical)
                : DEFAULT_BOTTOM_OFFSET_LOGICAL;
            visibleLines = copyNonNull(visibleLines);
            totalLines = Math.max(0, totalLines);
            scrollOffsetLines = Math.max(0, scrollOffsetLines);
            visibleCapacityLines = Math.max(0, visibleCapacityLines);
            restrictedNotice = blankToNull(restrictedNotice);
            queueNotice = blankToNull(queueNotice);
            hoveredTagTooltip = blankToNull(hoveredTagTooltip);
        }

        /**
         * Returns the highest opacity across {@link #visibleLines()}, or {@code 0f} when empty.
         */
        public float maxLineOpacity() {
            float max = 0f;
            for (ChatLineEntry entry : visibleLines) {
                if (entry.opacity() > max) {
                    max = entry.opacity();
                }
            }
            return max;
        }

        /**
         * Returns {@code true} when this feed has any visible content to render in unfocused HUD mode.
         */
        public boolean hasUnfocusedContent() {
            if (!visible) {
                return false;
            }
            if (restrictedNotice != null || queueNotice != null) {
                return true;
            }
            return !visibleLines.isEmpty() && maxLineOpacity() > OPACITY_EPSILON;
        }

        /**
         * Returns {@code true} when layout-affecting geometry matches {@code other}, allowing
         * opacity decay and same-count line updates to execute with zero extra Taffy layouts.
         */
        public boolean isStructurallyCompatible(@Nullable ChatFeedState other) {
            if (other == null) {
                return false;
            }
            if (this.hasUnfocusedContent() != other.hasUnfocusedContent()) {
                return false;
            }
            if (this.visibleLines.size() != other.visibleLines.size()) {
                return false;
            }
            if ((this.restrictedNotice != null) != (other.restrictedNotice != null)) {
                return false;
            }
            if ((this.queueNotice != null) != (other.queueNotice != null)) {
                return false;
            }
            if (Math.abs(this.widthLogical - other.widthLogical) > 0.01f) {
                return false;
            }
            if (Math.abs(this.maxHeightLogical - other.maxHeightLogical) > 0.01f) {
                return false;
            }
            return Math.abs(this.bottomOffsetLogical - other.bottomOffsetLogical) <= 0.01f;
        }
    }

    /**
     * Single completion row in the command suggestions dropdown.
     */
    public record SuggestionEntry(
        String text,
        @Nullable String tooltip,
        boolean selected
    ) {
        public SuggestionEntry {
            text = text != null ? text : "";
            tooltip = blankToNull(tooltip);
        }
    }

    /**
     * Immutable state snapshot of the command completion popup and syntax usage strip.
     */
    public record SuggestionsState(
        boolean visible,
        float anchorXLogical,
        List<SuggestionEntry> items,
        int scrollOffset,
        int totalCount,
        List<HudRichText.Line> usageLines,
        @Nullable String activeTooltip
    ) {
        public static final SuggestionsState EMPTY = new SuggestionsState(
            false,
            0f,
            List.of(),
            0,
            0,
            List.of(),
            null
        );

        public SuggestionsState {
            anchorXLogical = Float.isFinite(anchorXLogical) ? Math.max(0f, anchorXLogical) : 0f;
            items = copyNonNull(items);
            scrollOffset = Math.max(0, scrollOffset);
            totalCount = Math.max(items.size(), totalCount);
            usageLines = copyNonNull(usageLines);
            activeTooltip = blankToNull(activeTooltip);
        }

        public boolean hasPopupItems() {
            return visible && !items.isEmpty();
        }

        public boolean hasUsageBar() {
            return visible && items.isEmpty() && !usageLines.isEmpty();
        }
    }

    /**
     * Complete immutable presentation state for {@link ChatScreenView} (normal chat and in-bed chat).
     */
    public record ChatScreenState(
        ChatFeedState feed,
        SuggestionsState suggestions,
        boolean inBedMode,
        String inputPlaceholder,
        String leaveBedLabel,
        String newMessagesLabel,
        boolean draftActive,
        String chatTabLabel,
        String commandTabLabel
    ) {
        public static final ChatScreenState EMPTY = new ChatScreenState(
            ChatFeedState.EMPTY,
            SuggestionsState.EMPTY,
            false,
            "",
            "",
            "",
            false,
            "Chat",
            "Command"
        );

        public ChatScreenState(
            ChatFeedState feed,
            SuggestionsState suggestions,
            boolean inBedMode,
            String inputPlaceholder,
            String leaveBedLabel,
            String newMessagesLabel,
            boolean draftActive
        ) {
            this(feed, suggestions, inBedMode, inputPlaceholder, leaveBedLabel, newMessagesLabel, draftActive, "Chat", "Command");
        }

        public ChatScreenState {
            feed = feed != null ? feed : ChatFeedState.EMPTY;
            suggestions = suggestions != null ? suggestions : SuggestionsState.EMPTY;
            inputPlaceholder = inputPlaceholder != null ? inputPlaceholder : "";
            leaveBedLabel = leaveBedLabel != null ? leaveBedLabel : "";
            newMessagesLabel = newMessagesLabel != null ? newMessagesLabel : "";
            chatTabLabel = (chatTabLabel == null || chatTabLabel.isBlank()) ? "Chat" : chatTabLabel;
            commandTabLabel = (commandTabLabel == null || commandTabLabel.isBlank()) ? "Command" : commandTabLabel;
        }
    }

    private static <T> List<T> copyNonNull(@Nullable List<T> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<T> cleaned = new ArrayList<>(raw.size());
        for (T item : raw) {
            if (item != null) {
                cleaned.add(item);
            }
        }
        return cleaned.isEmpty() ? List.of() : List.copyOf(cleaned);
    }

    private static @Nullable String blankToNull(@Nullable String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}
