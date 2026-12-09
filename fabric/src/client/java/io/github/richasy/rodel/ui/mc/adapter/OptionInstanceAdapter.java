package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.screens.settings.SettingItemModel;
import io.github.richasy.rodel.ui.screens.settings.SettingItemModel.OptionChoice;
import io.github.richasy.rodel.ui.screens.settings.SettingsCategory;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Anti-corruption adapter projecting real Minecraft 26.3 {@link OptionInstance} definitions
 * into pure-Java {@link SettingItemModel} controls ({@code ToggleItem}, {@code SegmentedItem},
 * {@code ComboItem}, {@code SliderItem}) using Minecraft's own localized captions, value formatters,
 * tooltips, initial defaults, and live value-update listeners.
 */
public final class OptionInstanceAdapter {
    private static final long DEFERRED_APPLY_NANOS = 600_000_000L;

    private record DeferredCommit(long deadlineNanos, Runnable applyAction) {}

    private static final Map<OptionInstance<?>, DeferredCommit> DEFERRED_COMMITS = new LinkedHashMap<>();

    private OptionInstanceAdapter() {}

    public static void flushExpiredDeferred(long nowNanos) {
        if (DEFERRED_COMMITS.isEmpty()) {
            return;
        }
        List<OptionInstance<?>> due = new ArrayList<>();
        for (Map.Entry<OptionInstance<?>, DeferredCommit> entry : DEFERRED_COMMITS.entrySet()) {
            if (nowNanos >= entry.getValue().deadlineNanos()) {
                due.add(entry.getKey());
            }
        }
        for (OptionInstance<?> opt : due) {
            DeferredCommit commit = DEFERRED_COMMITS.remove(opt);
            if (commit != null) {
                commit.applyAction().run();
            }
        }
    }

    public static void flushAllDeferred() {
        if (DEFERRED_COMMITS.isEmpty()) {
            return;
        }
        List<DeferredCommit> pending = new ArrayList<>(DEFERRED_COMMITS.values());
        DEFERRED_COMMITS.clear();
        for (DeferredCommit commit : pending) {
            commit.applyAction().run();
        }
    }

    private static <T> void scheduleOrApply(
        OptionInstance<T> option,
        T value,
        boolean immediate,
        @Nullable Runnable onAfterChange
    ) {
        if (immediate) {
            DEFERRED_COMMITS.remove(option);
            option.set(value);
            if (onAfterChange != null) {
                onAfterChange.run();
            }
            return;
        }
        DEFERRED_COMMITS.put(option, new DeferredCommit(System.nanoTime() + DEFERRED_APPLY_NANOS, () -> {
            option.set(value);
            if (onAfterChange != null) {
                onAfterChange.run();
            }
        }));
    }

    public static <T> SettingItemModel adapt(
        String id,
        SettingsCategory category,
        String groupTitle,
        @Nullable IconId icon,
        OptionInstance<T> option,
        boolean enabled,
        @Nullable String badgeText,
        @Nullable String fallbackDescription,
        String extraKeywords,
        @Nullable Runnable onAfterChange
    ) {
        return adaptInternal(
            id,
            category,
            groupTitle,
            icon,
            option,
            enabled,
            badgeText,
            fallbackDescription,
            extraKeywords,
            false,
            onAfterChange
        );
    }

    public static <T> SettingItemModel adaptAsCombo(
        String id,
        SettingsCategory category,
        String groupTitle,
        @Nullable IconId icon,
        OptionInstance<T> option,
        boolean enabled,
        @Nullable String badgeText,
        @Nullable String fallbackDescription,
        String extraKeywords,
        @Nullable Runnable onAfterChange
    ) {
        return adaptInternal(
            id,
            category,
            groupTitle,
            icon,
            option,
            enabled,
            badgeText,
            fallbackDescription,
            extraKeywords,
            true,
            onAfterChange
        );
    }

    @SuppressWarnings("unchecked")
    private static <T> SettingItemModel adaptInternal(
        String id,
        SettingsCategory category,
        String groupTitle,
        @Nullable IconId icon,
        OptionInstance<T> option,
        boolean enabled,
        @Nullable String badgeText,
        @Nullable String fallbackDescription,
        String extraKeywords,
        boolean forceCombo,
        @Nullable Runnable onAfterChange
    ) {
        String title = extractCaption(option);
        String tooltipDesc = extractTooltip(option);
        String description = (tooltipDesc != null && !tooltipDesc.isBlank()) ? tooltipDesc : fallbackDescription;
        String keywords = buildKeywords(id, title, description, extraKeywords);

        // 1. Boolean options -> ToggleSwitch
        if (option.initialValue instanceof Boolean) {
            OptionInstance<Boolean> boolOpt = (OptionInstance<Boolean>) option;
            String trueLabel = extractValueOnly(boolOpt, Boolean.TRUE);
            String falseLabel = extractValueOnly(boolOpt, Boolean.FALSE);
            String stdOn = CommonComponents.OPTION_ON.getString();
            String stdOff = CommonComponents.OPTION_OFF.getString();
            String toggleDesc = description;
            if (!trueLabel.equalsIgnoreCase(stdOn) || !falseLabel.equalsIgnoreCase(stdOff)) {
                String modeHint = stdOn + ": " + trueLabel + " · " + stdOff + ": " + falseLabel;
                toggleDesc = (toggleDesc == null || toggleDesc.isBlank()) ? modeHint : (modeHint + " — " + toggleDesc);
            }
            return new SettingItemModel.ToggleItem(
                id,
                category,
                groupTitle,
                title,
                toggleDesc,
                badgeText,
                icon,
                enabled,
                boolOpt::get,
                val -> {
                    boolOpt.set(val);
                    if (onAfterChange != null) {
                        onAfterChange.run();
                    }
                },
                boolOpt.initialValue,
                keywords + " " + trueLabel + " " + falseLabel
            );
        }

        OptionInstance.ValueSet<T> values = option.values();

        // 2. SliderableEnum (e.g., GraphicsPreset: Fast / Fancy / Fabulous / Custom) -> SegmentedControl / ComboBox
        if (values instanceof OptionInstance.SliderableEnum<T> sliderEnum) {
            List<T> list = sliderEnum.values();
            return buildDiscrete(
                id, category, groupTitle, title, description, badgeText, icon, enabled,
                option, list, forceCombo, keywords, onAfterChange
            );
        }

        // 3. Discrete integer range sliders (renderDistance, simulationDistance, fov, mipmapLevels, etc.)
        if (values instanceof OptionInstance.IntRangeBase intRange) {
            OptionInstance<Integer> intOpt = (OptionInstance<Integer>) option;
            int min = intRange.minInclusive();
            int max = intRange.maxInclusive();
            boolean immediate = intRange.applyValueImmediately();
            Double def = intOpt.initialValue != null ? intOpt.initialValue.doubleValue() : null;
            int[] pendingValue = new int[] {intOpt.get()};
            return new SettingItemModel.SliderItem(
                id,
                category,
                groupTitle,
                title,
                description,
                badgeText,
                icon,
                enabled,
                min,
                Math.max(min + 1, max),
                1.0,
                true,
                def,
                () -> DEFERRED_COMMITS.containsKey(intOpt) ? pendingValue[0] : intOpt.get().doubleValue(),
                val -> {
                    int next = Math.max(min, Math.min(max, (int) Math.round(val)));
                    pendingValue[0] = next;
                    scheduleOrApply(intOpt, next, immediate, onAfterChange);
                },
                val -> extractValueOnly(intOpt, Math.max(min, Math.min(max, (int) Math.round(val)))),
                keywords
            );
        }

        // 5. Cycleable enums & lazy enums (preferredGraphicsBackend, cloudStatus, soundDevice, etc.)
        if (values instanceof OptionInstance.CycleableValueSet<T> cycleSet) {
            List<T> list = cycleSet.valueListSupplier().getSelectedList();
            return buildDiscrete(
                id, category, groupTitle, title, description, badgeText, icon, enabled,
                option, list, forceCombo, keywords, onAfterChange
            );
        }

        // 6. Continuous / xmap SliderableValueSet (UnitDouble volumes/sensitivity/gamma, framerateLimit, etc.)
        if (values instanceof OptionInstance.SliderableValueSet<T> sliderSet) {
            double step = detectSliderStep(sliderSet);
            Double def = option.initialValue != null ? clamp01(sliderSet.toSliderValue(option.initialValue)) : null;
            return new SettingItemModel.SliderItem(
                id,
                category,
                groupTitle,
                title,
                description,
                badgeText,
                icon,
                enabled,
                0.0,
                1.0,
                step,
                false,
                def,
                () -> clamp01(sliderSet.toSliderValue(option.get())),
                val -> {
                    T mapped = sliderSet.fromSliderValue(clamp01(val));
                    option.set(mapped);
                    if (onAfterChange != null) {
                        onAfterChange.run();
                    }
                },
                val -> extractValueOnly(option, sliderSet.fromSliderValue(clamp01(val))),
                keywords
            );
        }

        // Defensive fallback: single-value read-only action item
        return new SettingItemModel.ActionItem(
            id,
            category,
            groupTitle,
            title,
            description,
            badgeText,
            icon,
            extractValueOnly(option, option.get()),
            false,
            false,
            () -> {},
            keywords
        );
    }

    private static <T> SettingItemModel buildDiscrete(
        String id,
        SettingsCategory category,
        String groupTitle,
        String title,
        @Nullable String description,
        @Nullable String badgeText,
        @Nullable IconId icon,
        boolean enabled,
        OptionInstance<T> option,
        List<T> rawValues,
        boolean forceCombo,
        String keywords,
        @Nullable Runnable onAfterChange
    ) {
        List<T> values = rawValues != null ? List.copyOf(rawValues) : List.of();
        List<OptionChoice> choices = new ArrayList<>(values.size());
        StringBuilder choiceKeywords = new StringBuilder(keywords);
        for (int i = 0; i < values.size(); i++) {
            T val = values.get(i);
            String label = extractValueOnly(option, val);
            // Avoid attaching redundant tooltips to discrete option choices when the option
            // description is already displayed inline in SettingRow; overflow tooltips remain automatic.
            choices.add(new OptionChoice(String.valueOf(i), label, null, null, true, null));
            choiceKeywords.append(' ').append(label);
        }

        java.util.function.Supplier<String> getter = () -> {
            T cur = option.get();
            for (int i = 0; i < values.size(); i++) {
                if (Objects.equals(values.get(i), cur)) {
                    return String.valueOf(i);
                }
            }
            return values.isEmpty() ? "" : "0";
        };

        java.util.function.Consumer<String> consumer = chosenId -> {
            try {
                int idx = Integer.parseInt(chosenId);
                if (idx >= 0 && idx < values.size()) {
                    option.set(values.get(idx));
                    if (onAfterChange != null) {
                        onAfterChange.run();
                    }
                }
            } catch (NumberFormatException ignored) {
                // Ignore malformed selection id.
            }
        };

        boolean useCombo = forceCombo || choices.size() >= 5 || hasLongChoiceLabel(choices);
        if (useCombo) {
            return new SettingItemModel.ComboItem(
                id,
                category,
                groupTitle,
                title,
                description,
                badgeText,
                icon,
                enabled,
                choices.size() > 6,
                choices,
                getter,
                consumer,
                choiceKeywords.toString()
            );
        }

        return new SettingItemModel.SegmentedItem(
            id,
            category,
            groupTitle,
            title,
            description,
            badgeText,
            icon,
            enabled,
            choices,
            getter,
            consumer,
            choiceKeywords.toString()
        );
    }

    private static boolean hasLongChoiceLabel(List<OptionChoice> choices) {
        int totalChars = 0;
        for (OptionChoice choice : choices) {
            int len = choice.label().length();
            if (len > 18) {
                return true;
            }
            totalChars += len;
        }
        return choices.size() >= 4 && totalChars > 40;
    }

    private static <T> double detectSliderStep(OptionInstance.SliderableValueSet<T> sliderSet) {
        try {
            T first = sliderSet.fromSliderValue(0.0);
            Optional<T> next = sliderSet.next(first);
            if (next.isPresent()) {
                double delta = Math.abs(sliderSet.toSliderValue(next.get()) - sliderSet.toSliderValue(first));
                if (delta > 1e-4 && delta <= 0.5) {
                    return delta;
                }
            }
        } catch (RuntimeException ignored) {
            // Fall back to standard desktop slider increment.
        }
        return 0.05;
    }

    public static String extractCaption(OptionInstance<?> option) {
        Component cap = option.caption;
        return cap != null ? cleanSingleLine(cap.getString()) : "";
    }

    public static <T> String extractValueOnly(OptionInstance<T> option, T value) {
        try {
            Component formatted = option.toString.apply(value);
            if (formatted == null) {
                return String.valueOf(value);
            }
            String raw = cleanSingleLine(formatted.getString());
            String caption = extractCaption(option);
            if (!caption.isEmpty() && raw.startsWith(caption)) {
                String rest = raw.substring(caption.length()).stripLeading();
                if (rest.startsWith(":") || rest.startsWith("：")) {
                    String stripped = rest.substring(1).strip();
                    if (!stripped.isEmpty()) {
                        return stripped;
                    }
                }
            }
            return raw;
        } catch (RuntimeException e) {
            return String.valueOf(value);
        }
    }

    public static <T> @Nullable String extractTooltip(OptionInstance<T> option) {
        return extractTooltipForValue(option, option.get());
    }

    public static <T> @Nullable String extractTooltipForValue(OptionInstance<T> option, T value) {
        try {
            Tooltip tip = option.tooltip.apply(value);
            return extractTooltipText(tip);
        } catch (RuntimeException ignored) {
            // Some options only expose dynamic tooltips under specific states.
        }
        return null;
    }

    public static @Nullable String extractTooltipText(@Nullable Tooltip tip) {
        if (tip == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        if (tip.title != null) {
            String title = cleanSingleLine(tip.title.getString());
            if (!title.isBlank()) {
                sb.append(title);
            }
        }
        if (tip.messages != null) {
            for (Component msg : tip.messages) {
                if (msg == null) {
                    continue;
                }
                String line = cleanSingleLine(msg.getString());
                if (!line.isBlank()) {
                    if (!sb.isEmpty()) {
                        sb.append(' ');
                    }
                    sb.append(line);
                }
            }
        }
        return sb.isEmpty() ? null : sb.toString();
    }

    private static String cleanSingleLine(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace('\r', ' ').replace('\n', ' ').replaceAll("\\s+", " ").strip();
    }

    private static String buildKeywords(
        String id,
        String title,
        @Nullable String description,
        String extraKeywords
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append(id.replace('_', ' ').replace('.', ' '));
        if (!title.isEmpty()) {
            sb.append(' ').append(title);
        }
        if (description != null && !description.isEmpty()) {
            sb.append(' ').append(description);
        }
        if (extraKeywords != null && !extraKeywords.isEmpty()) {
            sb.append(' ').append(extraKeywords);
        }
        return sb.toString();
    }

    private static double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
