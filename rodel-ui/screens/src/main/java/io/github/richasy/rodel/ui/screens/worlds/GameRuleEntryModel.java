package io.github.richasy.rodel.ui.screens.worlds;

import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Pure-Java presentation model representing a live Minecraft or mod-registered game rule
 * projected into the Create World Workbench.
 */
public record GameRuleEntryModel(
    String id,
    String categoryId,
    String categoryLabel,
    String title,
    @Nullable String description,
    ValueKind valueKind,
    boolean featured,
    String defaultValueText,
    BooleanSupplier booleanGetter,
    Consumer<Boolean> booleanSetter,
    Supplier<String> integerGetter,
    Function<String, @Nullable String> integerValidator,
    Consumer<String> integerSetter,
    BooleanSupplier isDefault,
    Runnable onReset,
    String searchKeywords
) {
    public enum ValueKind {
        BOOLEAN,
        INTEGER
    }

    public GameRuleEntryModel {
        Objects.requireNonNull(id, "id");
        categoryId = categoryId != null ? categoryId : "misc";
        categoryLabel = categoryLabel != null ? categoryLabel : categoryId;
        title = title != null ? title : id;
        Objects.requireNonNull(valueKind, "valueKind");
        defaultValueText = defaultValueText != null ? defaultValueText : "";
        booleanGetter = booleanGetter != null ? booleanGetter : () -> false;
        booleanSetter = booleanSetter != null ? booleanSetter : ignored -> {};
        integerGetter = integerGetter != null ? integerGetter : () -> "0";
        integerValidator = integerValidator != null ? integerValidator : ignored -> null;
        integerSetter = integerSetter != null ? integerSetter : ignored -> {};
        isDefault = isDefault != null ? isDefault : () -> true;
        onReset = onReset != null ? onReset : () -> {};
        searchKeywords = searchKeywords != null ? searchKeywords : "";
    }

    public static GameRuleEntryModel boolRule(
        String id,
        String categoryId,
        String categoryLabel,
        String title,
        @Nullable String description,
        boolean featured,
        boolean defaultValue,
        BooleanSupplier getter,
        Consumer<Boolean> setter,
        BooleanSupplier isDefault,
        Runnable onReset,
        String searchKeywords
    ) {
        return new GameRuleEntryModel(
            id,
            categoryId,
            categoryLabel,
            title,
            description,
            ValueKind.BOOLEAN,
            featured,
            Boolean.toString(defaultValue),
            getter,
            setter,
            () -> "",
            ignored -> null,
            ignored -> {},
            isDefault,
            onReset,
            searchKeywords
        );
    }

    public static GameRuleEntryModel intRule(
        String id,
        String categoryId,
        String categoryLabel,
        String title,
        @Nullable String description,
        boolean featured,
        int defaultValue,
        Supplier<String> getter,
        Function<String, @Nullable String> validator,
        Consumer<String> setter,
        BooleanSupplier isDefault,
        Runnable onReset,
        String searchKeywords
    ) {
        return new GameRuleEntryModel(
            id,
            categoryId,
            categoryLabel,
            title,
            description,
            ValueKind.INTEGER,
            featured,
            Integer.toString(defaultValue),
            () -> false,
            ignored -> {},
            getter,
            validator,
            setter,
            isDefault,
            onReset,
            searchKeywords
        );
    }

    public boolean matchesQuery(String normalizedQuery) {
        if (normalizedQuery.isEmpty()) {
            return true;
        }
        return id.toLowerCase(Locale.ROOT).contains(normalizedQuery)
            || title.toLowerCase(Locale.ROOT).contains(normalizedQuery)
            || categoryLabel.toLowerCase(Locale.ROOT).contains(normalizedQuery)
            || (description != null && description.toLowerCase(Locale.ROOT).contains(normalizedQuery))
            || searchKeywords.toLowerCase(Locale.ROOT).contains(normalizedQuery);
    }
}
