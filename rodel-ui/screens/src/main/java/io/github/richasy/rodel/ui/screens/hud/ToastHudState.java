package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.scene.IconId;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Immutable pure-Java presentation snapshot for all in-game notification toasts (advancements,
 * recipes, system alerts, tutorials, friend alerts, and the left-anchored Now Playing pill).
 */
public record ToastHudState(
    List<ToastCard> rightToasts,
    @Nullable NowPlayingCard nowPlaying,
    float topRightOffsetLogical
) {
    public static final ToastHudState EMPTY = new ToastHudState(List.of(), null, 0f);

    public ToastHudState(List<ToastCard> rightToasts, @Nullable NowPlayingCard nowPlaying) {
        this(rightToasts, nowPlaying, 0f);
    }

    /**
     * Semantic notification categories mapping each Minecraft toast family onto theme-pure accent
     * tokens and fallback vector icons.
     */
    public enum ToastKind {
        ADVANCEMENT_TASK,
        ADVANCEMENT_GOAL,
        ADVANCEMENT_CHALLENGE,
        RECIPE,
        SYSTEM_INFO,
        SYSTEM_WARNING,
        SYSTEM_CRITICAL,
        TUTORIAL,
        FRIEND
    }

    /**
     * Single right-top toast card with optional item/sub-item/face anchor markers and progress rail.
     */
    public record ToastCard(
        String anchorId,
        ToastKind kind,
        int slotIndex,
        int occupiedSlots,
        float visiblePortion,
        String title,
        List<String> bodyLines,
        boolean hasItemAnchor,
        boolean hasSecondaryItemAnchor,
        boolean hasFaceAnchor,
        @Nullable IconId fallbackIcon,
        boolean showProgress,
        float progress
    ) {
        public ToastCard {
            anchorId = anchorId != null ? anchorId : "";
            kind = kind != null ? kind : ToastKind.SYSTEM_INFO;
            slotIndex = Math.max(0, slotIndex);
            occupiedSlots = Math.max(1, occupiedSlots);
            visiblePortion = clamp01(visiblePortion);
            title = title != null ? title : "";
            bodyLines = bodyLines != null ? List.copyOf(bodyLines) : List.of();
            progress = clamp01(progress);
        }

        /**
         * Returns {@code true} when this toast card has non-zero visibility and should be painted.
         */
        public boolean isVisible() {
            return visiblePortion > 0f;
        }
    }

    /**
     * Left-anchored compact music notification pill displaying the active soundtrack title.
     */
    public record NowPlayingCard(
        float visiblePortion,
        String songTitle,
        float topOffsetLogical,
        boolean anchoredAtBottomLeft
    ) {
        public NowPlayingCard {
            visiblePortion = clamp01(visiblePortion);
            songTitle = songTitle != null ? songTitle : "";
            topOffsetLogical = Float.isFinite(topOffsetLogical) ? Math.max(0f, topOffsetLogical) : 0f;
        }

        /**
         * Returns {@code true} when this music card has non-zero visibility and a non-blank title.
         */
        public boolean isVisible() {
            return visiblePortion > 0f && !songTitle.isBlank();
        }
    }

    public ToastHudState {
        rightToasts = rightToasts != null ? List.copyOf(rightToasts) : List.of();
        topRightOffsetLogical = Float.isFinite(topRightOffsetLogical) ? Math.max(0f, topRightOffsetLogical) : 0f;
    }

    /**
     * Returns {@code true} when at least one right-side toast card or the Now Playing pill is active.
     */
    public boolean hasVisibleContent() {
        NowPlayingCard np = nowPlaying;
        if (np != null && np.isVisible()) {
            return true;
        }
        for (ToastCard card : rightToasts) {
            if (card.isVisible()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns {@code true} when transitioning between {@code this} and {@code other} preserves
     * active toast slots, line counts, progress bar presence, and Now Playing anchoring so slide
     * and progress ticks execute with zero Taffy layout recomputes.
     */
    public boolean isStructurallyCompatible(@Nullable ToastHudState other) {
        if (other == null) {
            return false;
        }
        if (Math.abs(this.topRightOffsetLogical - other.topRightOffsetLogical) > 0.5f) {
            return false;
        }
        NowPlayingCard thisNp = this.nowPlaying;
        NowPlayingCard otherNp = other.nowPlaying;
        boolean thisNpVisible = thisNp != null && thisNp.isVisible();
        boolean otherNpVisible = otherNp != null && otherNp.isVisible();
        if (thisNpVisible != otherNpVisible) {
            return false;
        }
        if (thisNp != null && otherNp != null && thisNp.isVisible() && otherNp.isVisible()
            && thisNp.anchoredAtBottomLeft() != otherNp.anchoredAtBottomLeft()
        ) {
            return false;
        }
        if (rightToasts.size() != other.rightToasts.size()) {
            return false;
        }
        for (int i = 0; i < rightToasts.size(); i++) {
            ToastCard a = rightToasts.get(i);
            ToastCard b = other.rightToasts.get(i);
            if (a.isVisible() != b.isVisible()
                || a.slotIndex() != b.slotIndex()
                || a.occupiedSlots() != b.occupiedSlots()
                || a.bodyLines().size() != b.bodyLines().size()
                || a.showProgress() != b.showProgress()) {
                return false;
            }
        }
        return true;
    }

    private static float clamp01(float value) {
        return Float.isFinite(value) ? Math.max(0f, Math.min(1f, value)) : 0f;
    }
}
