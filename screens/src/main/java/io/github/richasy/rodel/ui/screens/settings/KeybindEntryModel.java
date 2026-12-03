package io.github.richasy.rodel.ui.screens.settings;

import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * Pure-Java presentation model representing a single rebindable keyboard or mouse action.
 */
public record KeybindEntryModel(
    String id,
    String categoryId,
    String categoryLabel,
    String actionLabel,
    Supplier<String> bindingLabel,
    String defaultLabel,
    BooleanSupplier isDefault,
    BooleanSupplier hasConflict,
    Supplier<@Nullable String> conflictTooltip,
    BiConsumer<Integer, Integer> onKeyCapture,
    IntConsumer onMouseCapture,
    Runnable onUnbind,
    Runnable onReset,
    String searchKeywords
) {
    public KeybindEntryModel {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(categoryId, "categoryId");
        categoryLabel = categoryLabel != null ? categoryLabel : "";
        actionLabel = actionLabel != null ? actionLabel : "";
        Objects.requireNonNull(bindingLabel, "bindingLabel");
        defaultLabel = defaultLabel != null ? defaultLabel : "";
        Objects.requireNonNull(isDefault, "isDefault");
        Objects.requireNonNull(hasConflict, "hasConflict");
        Objects.requireNonNull(conflictTooltip, "conflictTooltip");
        Objects.requireNonNull(onKeyCapture, "onKeyCapture");
        Objects.requireNonNull(onMouseCapture, "onMouseCapture");
        Objects.requireNonNull(onUnbind, "onUnbind");
        Objects.requireNonNull(onReset, "onReset");
        searchKeywords = searchKeywords != null ? searchKeywords : "";
    }

    public boolean matchesQuery(String normalizedQuery) {
        if (normalizedQuery.isEmpty()) {
            return true;
        }
        String current = bindingLabel.get();
        return actionLabel.toLowerCase(Locale.ROOT).contains(normalizedQuery)
            || categoryLabel.toLowerCase(Locale.ROOT).contains(normalizedQuery)
            || (current != null && current.toLowerCase(Locale.ROOT).contains(normalizedQuery))
            || searchKeywords.toLowerCase(Locale.ROOT).contains(normalizedQuery);
    }
}
