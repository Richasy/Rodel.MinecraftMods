package io.github.richasy.rodel.ui.screens.pause;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Pure-Java presentation model for the Chat &amp; Social Restrictions screen
 * ({@code RestrictionsScreen}), separating active restriction reasons (with optional remediation
 * actions) from the four session chat permission indicators.
 */
public final class RestrictionsState {
    public record RestrictionEntry(
        String id,
        String description,
        @Nullable String actionLabel,
        @Nullable Runnable onAction
    ) {
        public RestrictionEntry {
            id = id != null ? id : "";
            description = description != null ? description : "";
            actionLabel = (actionLabel != null && !actionLabel.isBlank()) ? actionLabel : null;
        }

        public boolean hasAction() {
            return actionLabel != null && onAction != null;
        }
    }

    public record PermissionEntry(
        String id,
        String label,
        boolean allowed
    ) {
        public PermissionEntry {
            id = id != null ? id : "";
            label = label != null ? label : "";
        }
    }

    private final List<RestrictionEntry> restrictions;
    private final List<PermissionEntry> permissions;
    private final Runnable onClose;
    private final RestrictionsStrings strings;

    public RestrictionsState(
        List<RestrictionEntry> restrictions,
        List<PermissionEntry> permissions,
        Runnable onClose,
        RestrictionsStrings strings
    ) {
        this.restrictions = restrictions != null ? List.copyOf(restrictions) : List.of();
        this.permissions = permissions != null ? List.copyOf(permissions) : List.of();
        this.onClose = onClose != null ? onClose : () -> {};
        this.strings = Objects.requireNonNull(strings, "strings");
    }

    public List<RestrictionEntry> restrictions() {
        return restrictions;
    }

    public boolean hasAnyRestrictions() {
        return !restrictions.isEmpty();
    }

    public List<PermissionEntry> permissions() {
        return permissions;
    }

    public int allowedPermissionCount() {
        int count = 0;
        for (PermissionEntry p : permissions) {
            if (p.allowed()) {
                count++;
            }
        }
        return count;
    }

    public RestrictionsStrings strings() {
        return strings;
    }

    public void invokeClose() {
        onClose.run();
    }
}
