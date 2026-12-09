package io.github.richasy.rodel.ui.core.layout;

import io.github.richasy.rodel.ui.core.scene.Rect;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Descriptor and layout/dismiss state for an overlay (anchored popup or centered modal)
 * hosted above the primary {@link UiRoot} tree.
 */
public final class OverlayEntry {
    private final String id;
    private final UiNode<?> content;
    private final boolean modal;
    private final boolean lightDismiss;
    private final @Nullable Rect anchor;
    private final float anchorGap;
    private final boolean matchAnchorWidth;
    private final @Nullable UiNode<?> previousFocus;
    private final @Nullable Runnable onDismiss;
    private final TaffyLayoutEngine layoutEngine = new TaffyLayoutEngine();

    private boolean dismissed;
    private float placedX;
    private float placedY;

    OverlayEntry(
        String id,
        UiNode<?> content,
        boolean modal,
        boolean lightDismiss,
        @Nullable Rect anchor,
        float anchorGap,
        boolean matchAnchorWidth,
        @Nullable UiNode<?> previousFocus,
        @Nullable Runnable onDismiss
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.content = Objects.requireNonNull(content, "content");
        this.modal = modal;
        this.lightDismiss = lightDismiss;
        this.anchor = anchor;
        this.anchorGap = Math.max(0f, anchorGap);
        this.matchAnchorWidth = matchAnchorWidth;
        this.previousFocus = previousFocus;
        this.onDismiss = onDismiss;
    }

    public String id() {
        return id;
    }

    public UiNode<?> content() {
        return content;
    }

    public boolean modal() {
        return modal;
    }

    public boolean lightDismiss() {
        return lightDismiss;
    }

    public @Nullable Rect anchor() {
        return anchor;
    }

    public float anchorGap() {
        return anchorGap;
    }

    public boolean matchAnchorWidth() {
        return matchAnchorWidth;
    }

    public @Nullable UiNode<?> previousFocus() {
        return previousFocus;
    }

    public @Nullable Runnable onDismiss() {
        return onDismiss;
    }

    public Rect bounds() {
        return content.bounds();
    }

    public boolean isDismissed() {
        return dismissed;
    }

    TaffyLayoutEngine layoutEngine() {
        return layoutEngine;
    }

    float placedX() {
        return placedX;
    }

    float placedY() {
        return placedY;
    }

    void setPlacement(float x, float y) {
        this.placedX = x;
        this.placedY = y;
    }

    void markDismissed() {
        this.dismissed = true;
    }
}
