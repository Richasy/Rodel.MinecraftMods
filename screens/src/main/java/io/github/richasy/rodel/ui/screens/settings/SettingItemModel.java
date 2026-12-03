package io.github.richasy.rodel.ui.screens.settings;

import io.github.richasy.rodel.ui.core.scene.IconId;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * Pure-Java presentation model for individual setting controls rendered inside the
 * Unified Settings Workbench. Intentionally decoupled from layout and widget nodes.
 */
public sealed interface SettingItemModel permits
    SettingItemModel.ToggleItem,
    SettingItemModel.SegmentedItem,
    SettingItemModel.ComboItem,
    SettingItemModel.SliderItem,
    SettingItemModel.ActionItem {

    String id();

    SettingsCategory category();

    String groupTitle();

    String title();

    @Nullable String description();

    @Nullable String badgeText();

    IconId icon();

    boolean enabled();

    String searchKeywords();

    /**
     * Evaluates whether this item matches a lowercased, trimmed search query.
     */
    default boolean matchesQuery(String normalizedQuery) {
        if (normalizedQuery.isEmpty()) {
            return true;
        }
        if (containsFold(title(), normalizedQuery)
            || containsFold(groupTitle(), normalizedQuery)
            || containsFold(description(), normalizedQuery)
            || containsFold(badgeText(), normalizedQuery)
            || containsFold(searchKeywords(), normalizedQuery)
        ) {
            return true;
        }
        if (this instanceof SegmentedItem seg) {
            for (OptionChoice choice : seg.choices()) {
                if (containsFold(choice.label(), normalizedQuery) || containsFold(choice.subtitle(), normalizedQuery)) {
                    return true;
                }
            }
        } else if (this instanceof ComboItem combo) {
            for (OptionChoice choice : combo.choices()) {
                if (containsFold(choice.label(), normalizedQuery) || containsFold(choice.subtitle(), normalizedQuery)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean containsFold(@Nullable String text, String normalizedQuery) {
        return text != null && !text.isEmpty() && text.toLowerCase(Locale.ROOT).contains(normalizedQuery);
    }

    record OptionChoice(
        String id,
        String label,
        @Nullable String subtitle,
        @Nullable IconId icon,
        boolean enabled,
        @Nullable String tooltip
    ) {
        public OptionChoice {
            Objects.requireNonNull(id, "id");
            label = label != null ? label : "";
        }

        public static OptionChoice of(String id, String label) {
            return new OptionChoice(id, label, null, null, true, null);
        }

        public static OptionChoice of(String id, String label, @Nullable String subtitle, @Nullable IconId icon) {
            return new OptionChoice(id, label, subtitle, icon, true, null);
        }
    }

    record ToggleItem(
        String id,
        SettingsCategory category,
        String groupTitle,
        String title,
        @Nullable String description,
        @Nullable String badgeText,
        IconId icon,
        boolean enabled,
        Supplier<Boolean> getter,
        Consumer<Boolean> setter,
        @Nullable Boolean defaultValue,
        String searchKeywords
    ) implements SettingItemModel {
        public ToggleItem {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(category, "category");
            groupTitle = groupTitle != null ? groupTitle : "";
            title = title != null ? title : "";
            Objects.requireNonNull(icon, "icon");
            Objects.requireNonNull(getter, "getter");
            Objects.requireNonNull(setter, "setter");
            searchKeywords = searchKeywords != null ? searchKeywords : "";
        }
    }

    record SegmentedItem(
        String id,
        SettingsCategory category,
        String groupTitle,
        String title,
        @Nullable String description,
        @Nullable String badgeText,
        IconId icon,
        boolean enabled,
        List<OptionChoice> choices,
        Supplier<String> getter,
        Consumer<String> setter,
        String searchKeywords
    ) implements SettingItemModel {
        public SegmentedItem {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(category, "category");
            groupTitle = groupTitle != null ? groupTitle : "";
            title = title != null ? title : "";
            Objects.requireNonNull(icon, "icon");
            choices = choices != null ? List.copyOf(choices) : List.of();
            Objects.requireNonNull(getter, "getter");
            Objects.requireNonNull(setter, "setter");
            searchKeywords = searchKeywords != null ? searchKeywords : "";
        }
    }

    record ComboItem(
        String id,
        SettingsCategory category,
        String groupTitle,
        String title,
        @Nullable String description,
        @Nullable String badgeText,
        IconId icon,
        boolean enabled,
        boolean searchable,
        List<OptionChoice> choices,
        Supplier<String> getter,
        Consumer<String> setter,
        String searchKeywords
    ) implements SettingItemModel {
        public ComboItem {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(category, "category");
            groupTitle = groupTitle != null ? groupTitle : "";
            title = title != null ? title : "";
            Objects.requireNonNull(icon, "icon");
            choices = choices != null ? List.copyOf(choices) : List.of();
            Objects.requireNonNull(getter, "getter");
            Objects.requireNonNull(setter, "setter");
            searchKeywords = searchKeywords != null ? searchKeywords : "";
        }
    }

    record SliderItem(
        String id,
        SettingsCategory category,
        String groupTitle,
        String title,
        @Nullable String description,
        @Nullable String badgeText,
        IconId icon,
        boolean enabled,
        double min,
        double max,
        double step,
        boolean snapToStep,
        @Nullable Double defaultValue,
        DoubleSupplier getter,
        DoubleConsumer setter,
        DoubleFunction<String> formatter,
        String searchKeywords
    ) implements SettingItemModel {
        public SliderItem {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(category, "category");
            groupTitle = groupTitle != null ? groupTitle : "";
            title = title != null ? title : "";
            Objects.requireNonNull(icon, "icon");
            Objects.requireNonNull(getter, "getter");
            Objects.requireNonNull(setter, "setter");
            Objects.requireNonNull(formatter, "formatter");
            searchKeywords = searchKeywords != null ? searchKeywords : "";
        }
    }

    record ActionItem(
        String id,
        SettingsCategory category,
        String groupTitle,
        String title,
        @Nullable String description,
        @Nullable String badgeText,
        IconId icon,
        String buttonLabel,
        boolean accent,
        boolean enabled,
        Runnable onInvoke,
        String searchKeywords
    ) implements SettingItemModel {
        public ActionItem {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(category, "category");
            groupTitle = groupTitle != null ? groupTitle : "";
            title = title != null ? title : "";
            Objects.requireNonNull(icon, "icon");
            buttonLabel = buttonLabel != null ? buttonLabel : "";
            Objects.requireNonNull(onInvoke, "onInvoke");
            searchKeywords = searchKeywords != null ? searchKeywords : "";
        }
    }
}
