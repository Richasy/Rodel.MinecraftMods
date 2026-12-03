package io.github.richasy.rodel.ui.screens.packs;

import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Objects;

/**
 * Pure-Java immutable presentation model for a resource pack or data pack entry.
 */
public record PackEntryModel(
    String id,
    String title,
    String description,
    String sourceLabel,
    boolean selected,
    boolean fixedPosition,
    boolean required,
    boolean canSelect,
    boolean canUnselect,
    boolean canMoveUp,
    boolean canMoveDown,
    boolean compatible,
    String compatibilityHint,
    @Nullable TextureHandle iconHandle,
    String searchKeywords
) {
    public PackEntryModel {
        Objects.requireNonNull(id, "id");
        title = title != null ? title : "";
        description = description != null ? description : "";
        sourceLabel = sourceLabel != null ? sourceLabel : "";
        compatibilityHint = compatibilityHint != null ? compatibilityHint : "";
        searchKeywords = searchKeywords != null ? searchKeywords : "";
    }

    public boolean matchesQuery(String lowerQuery) {
        if (lowerQuery == null || lowerQuery.isEmpty()) {
            return true;
        }
        return id.toLowerCase(Locale.ROOT).contains(lowerQuery)
            || title.toLowerCase(Locale.ROOT).contains(lowerQuery)
            || description.toLowerCase(Locale.ROOT).contains(lowerQuery)
            || sourceLabel.toLowerCase(Locale.ROOT).contains(lowerQuery)
            || searchKeywords.toLowerCase(Locale.ROOT).contains(lowerQuery);
    }
}
