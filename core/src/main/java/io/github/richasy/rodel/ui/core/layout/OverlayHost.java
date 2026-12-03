package io.github.richasy.rodel.ui.core.layout;

import io.github.richasy.rodel.ui.core.scene.Rect;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Manages stacked popups and modal dialogs layered above a {@link UiRoot}'s primary scene graph.
 */
public final class OverlayHost {
    public static final float DEFAULT_ANCHOR_GAP = 4f;

    private final UiRoot root;
    private final List<OverlayEntry> entries = new ArrayList<>();

    OverlayHost(UiRoot root) {
        this.root = Objects.requireNonNull(root, "root");
    }

    public OverlayEntry showPopup(
        String id,
        UiNode<?> content,
        Rect anchor,
        boolean matchAnchorWidth,
        boolean lightDismiss,
        @Nullable Runnable onDismiss
    ) {
        return showPopup(id, content, anchor, DEFAULT_ANCHOR_GAP, matchAnchorWidth, lightDismiss, onDismiss);
    }

    public OverlayEntry showPopup(
        String id,
        UiNode<?> content,
        Rect anchor,
        float anchorGap,
        boolean matchAnchorWidth,
        boolean lightDismiss,
        @Nullable Runnable onDismiss
    ) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(anchor, "anchor");
        UiNode<?> previousFocus = replaceExistingAndCapturePreviousFocus(id);
        OverlayEntry entry = new OverlayEntry(
            id,
            content,
            false,
            lightDismiss,
            anchor,
            anchorGap,
            matchAnchorWidth,
            previousFocus,
            onDismiss
        );
        attachEntry(entry);
        return entry;
    }

    public OverlayEntry showModal(
        String id,
        UiNode<?> content,
        boolean lightDismiss,
        @Nullable Runnable onDismiss
    ) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(content, "content");
        UiNode<?> previousFocus = replaceExistingAndCapturePreviousFocus(id);
        OverlayEntry entry = new OverlayEntry(
            id,
            content,
            true,
            lightDismiss,
            null,
            0f,
            false,
            previousFocus,
            onDismiss
        );
        attachEntry(entry);
        return entry;
    }

    private @Nullable UiNode<?> replaceExistingAndCapturePreviousFocus(String id) {
        UiNode<?> preservedFocus = root.focusedNode();
        for (int i = entries.size() - 1; i >= 0; i--) {
            OverlayEntry existing = entries.get(i);
            if (existing.id().equals(id)) {
                entries.remove(i);
                existing.markDismissed();
                if (preservedFocus == null || preservedFocus.isDescendantOf(existing.content())) {
                    preservedFocus = existing.previousFocus();
                }
                root.clearInteractionStateInside(existing.content());
                existing.content().attachRoot(null);
            }
        }
        return preservedFocus;
    }

    private void attachEntry(OverlayEntry entry) {
        entry.content().attachRoot(root);
        entries.add(entry);
        root.markLayoutDirty();
        if (entry.modal()) {
            root.onModalOpened(entry.content());
        }
    }

    public boolean dismiss(String id) {
        if (id == null) {
            return false;
        }
        int index = -1;
        for (int i = entries.size() - 1; i >= 0; i--) {
            if (entries.get(i).id().equals(id)) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            return false;
        }
        boolean wasTop = index == entries.size() - 1;
        OverlayEntry removed = entries.remove(index);
        removed.markDismissed();
        UiNode<?> currentFocus = root.focusedNode();
        boolean focusWasInside = currentFocus != null && currentFocus.isDescendantOf(removed.content());
        root.clearInteractionStateInside(removed.content());
        removed.content().attachRoot(null);
        root.markLayoutDirty();

        UiNode<?> previousFocus = removed.previousFocus();
        if ((wasTop || focusWasInside)
            && previousFocus != null
            && previousFocus.isAttached()
            && previousFocus.isVisible()
            && previousFocus.isFocusable()
        ) {
            root.focus(previousFocus);
        }

        Runnable callback = removed.onDismiss();
        if (callback != null) {
            callback.run();
        }
        return true;
    }

    public boolean dismissTop() {
        if (entries.isEmpty()) {
            return false;
        }
        return dismiss(entries.getLast().id());
    }

    public void dismissAll() {
        while (!entries.isEmpty()) {
            dismissTop();
        }
    }

    public boolean isOpen(String id) {
        if (id == null) {
            return false;
        }
        for (OverlayEntry entry : entries) {
            if (entry.id().equals(id)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasOverlays() {
        return !entries.isEmpty();
    }

    public boolean hasModal() {
        for (OverlayEntry entry : entries) {
            if (entry.modal()) {
                return true;
            }
        }
        return false;
    }

    public @Nullable OverlayEntry top() {
        return entries.isEmpty() ? null : entries.getLast();
    }

    public @Nullable OverlayEntry topModal() {
        for (int i = entries.size() - 1; i >= 0; i--) {
            OverlayEntry entry = entries.get(i);
            if (entry.modal()) {
                return entry;
            }
        }
        return null;
    }

    public List<OverlayEntry> entries() {
        return Collections.unmodifiableList(entries);
    }
}
