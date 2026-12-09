package io.github.richasy.rodel.ui.screens.settings;

import java.util.Locale;
import java.util.Objects;

/**
 * Pure-Java presentation model representing an available display language pack entry.
 */
public record LanguageEntryModel(
    String code,
    String name,
    String region,
    boolean bidirectional,
    String searchKeywords
) {
    public LanguageEntryModel {
        Objects.requireNonNull(code, "code");
        name = name != null ? name : "";
        region = region != null ? region : "";
        searchKeywords = searchKeywords != null ? searchKeywords : "";
    }

    public boolean matchesQuery(String normalizedQuery) {
        if (normalizedQuery.isEmpty()) {
            return true;
        }
        return code.toLowerCase(Locale.ROOT).contains(normalizedQuery)
            || name.toLowerCase(Locale.ROOT).contains(normalizedQuery)
            || region.toLowerCase(Locale.ROOT).contains(normalizedQuery)
            || searchKeywords.toLowerCase(Locale.ROOT).contains(normalizedQuery);
    }
}
