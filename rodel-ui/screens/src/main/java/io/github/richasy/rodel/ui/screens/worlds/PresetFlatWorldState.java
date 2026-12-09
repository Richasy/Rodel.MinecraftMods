package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Pure-Java presentation state for the Superflat Presets browser replacing vanilla
 * {@code PresetFlatWorldScreen}.
 */
public final class PresetFlatWorldState {
    public record PresetEntry(
        String id,
        String name,
        String iconItemId,
        String biomeName,
        String layerSummary,
        String presetCode
    ) {
        public PresetEntry {
            id = id != null ? id : "";
            name = name != null ? name : "";
            iconItemId = iconItemId != null ? iconItemId : "";
            biomeName = biomeName != null ? biomeName : "";
            layerSummary = layerSummary != null ? layerSummary : "";
            presetCode = presetCode != null ? presetCode : "";
        }

        public boolean matchesQuery(String query) {
            if (query == null || query.isBlank()) {
                return true;
            }
            String q = query.trim().toLowerCase(Locale.ROOT);
            return name.toLowerCase(Locale.ROOT).contains(q)
                || biomeName.toLowerCase(Locale.ROOT).contains(q)
                || layerSummary.toLowerCase(Locale.ROOT).contains(q)
                || id.toLowerCase(Locale.ROOT).contains(q);
        }
    }

    public record Strings(
        String eyebrow,
        String title,
        String backLabel,
        String cancelLabel,
        String applyLabel,
        String codeTitle,
        String codeSubtitle,
        String searchPlaceholder,
        String copyLabel,
        String copiedLabel,
        String statusFormat,
        String emptyTitle,
        String emptyDesc
    ) {
        public String formatStatus(int count) {
            try {
                return String.format(statusFormat, count);
            } catch (Exception e) {
                return statusFormat + " " + count;
            }
        }

        public static Strings englishDefaults() {
            return new Strings(
                "Superflat Presets",
                "Select a Preset",
                "Back",
                "Cancel",
                "Use Preset",
                "Preset Code",
                "Paste or edit a shareable Superflat preset string",
                "Filter presets by name or biome…",
                "Copy",
                "Copied",
                "%d presets available",
                "No Matching Presets",
                "Try a different preset name or biome filter."
            );
        }
    }

    private final Signal<String> presetCode;
    private final Signal<String> searchQuery = new Signal<>("");
    private final Signal<String> selectedPresetId;
    private final List<PresetEntry> presets;
    private final Strings strings;
    private final @Nullable Consumer<String> onApplyPresetCode;
    private final @Nullable Runnable onCancel;
    private @Nullable Runnable viewSyncHook;

    public PresetFlatWorldState(
        String initialPresetCode,
        List<PresetEntry> presets,
        Strings strings,
        @Nullable Consumer<String> onApplyPresetCode,
        @Nullable Runnable onCancel
    ) {
        String initialCode = initialPresetCode != null ? initialPresetCode : "";
        this.presetCode = new Signal<>(initialCode);
        this.presets = presets != null ? List.copyOf(presets) : List.of();
        String matchedId = "";
        for (PresetEntry entry : this.presets) {
            if (entry.presetCode().equals(initialCode)) {
                matchedId = entry.id();
                break;
            }
        }
        this.selectedPresetId = new Signal<>(matchedId);
        this.strings = Objects.requireNonNull(strings, "strings");
        this.onApplyPresetCode = onApplyPresetCode;
        this.onCancel = onCancel;
    }

    public Signal<String> presetCode() {
        return presetCode;
    }

    public Signal<String> searchQuery() {
        return searchQuery;
    }

    public Signal<String> selectedPresetId() {
        return selectedPresetId;
    }

    public List<PresetEntry> presets() {
        return presets;
    }

    public List<PresetEntry> filteredPresets() {
        String q = searchQuery.get();
        if (q == null || q.isBlank()) {
            return presets;
        }
        return presets.stream().filter(p -> p.matchesQuery(q)).toList();
    }

    public Strings strings() {
        return strings;
    }

    public boolean canApply() {
        String code = presetCode.get();
        return code != null && !code.isBlank();
    }

    public void setViewSyncHook(@Nullable Runnable hook) {
        this.viewSyncHook = hook;
    }

    public void syncView() {
        if (viewSyncHook != null) {
            viewSyncHook.run();
        }
    }

    public void selectPreset(PresetEntry entry) {
        selectedPresetId.set(entry.id());
        presetCode.set(entry.presetCode());
        syncView();
    }

    public void updatePresetCode(String code) {
        String next = code != null ? code : "";
        presetCode.set(next);
        String matched = "";
        for (PresetEntry entry : presets) {
            if (entry.presetCode().equals(next)) {
                matched = entry.id();
                break;
            }
        }
        selectedPresetId.set(matched);
        syncView();
    }

    public void updateSearchQuery(String query) {
        searchQuery.set(query != null ? query : "");
        syncView();
    }

    public void invokeApply() {
        if (!canApply()) {
            return;
        }
        if (onApplyPresetCode != null) {
            onApplyPresetCode.accept(presetCode.get().trim());
        }
    }

    public void invokeCancel() {
        if (onCancel != null) {
            onCancel.run();
        }
    }
}
