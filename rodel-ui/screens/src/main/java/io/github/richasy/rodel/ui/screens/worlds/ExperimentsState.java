package io.github.richasy.rodel.ui.screens.worlds;

import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Pure-Java presentation state for the World Experiments workbench replacing vanilla
 * {@code ExperimentsScreen}. Decoupled from widgets and layout nodes.
 */
public final class ExperimentsState {
    public record ExperimentOption(String id, String title, String description, boolean initialEnabled) {}

    private final List<ExperimentOption> options;
    private final Map<String, Boolean> enabledById = new LinkedHashMap<>();
    private final @Nullable Runnable onCancel;
    private final @Nullable Consumer<Map<String, Boolean>> onDone;
    private final ExperimentsStrings strings;

    private @Nullable Runnable viewSyncCallback;

    public ExperimentsState(
        List<ExperimentOption> options,
        @Nullable Runnable onCancel,
        @Nullable Consumer<Map<String, Boolean>> onDone,
        ExperimentsStrings strings
    ) {
        this.options = options != null ? List.copyOf(options) : List.of();
        for (ExperimentOption opt : this.options) {
            this.enabledById.put(opt.id(), opt.initialEnabled());
        }
        this.onCancel = onCancel;
        this.onDone = onDone;
        this.strings = Objects.requireNonNull(strings, "strings");
    }

    public List<ExperimentOption> options() {
        return options;
    }

    public boolean isEnabled(String id) {
        return Boolean.TRUE.equals(enabledById.get(id));
    }

    public void setEnabled(String id, boolean enabled) {
        if (enabledById.containsKey(id)) {
            enabledById.put(id, enabled);
            syncView();
        }
    }

    public int enabledCount() {
        int count = 0;
        for (Boolean v : enabledById.values()) {
            if (Boolean.TRUE.equals(v)) {
                count++;
            }
        }
        return count;
    }

    public ExperimentsStrings strings() {
        return strings;
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public void syncView() {
        Runnable cb = viewSyncCallback;
        if (cb != null) {
            cb.run();
        }
    }

    public void invokeCancel() {
        if (onCancel != null) {
            onCancel.run();
        }
    }

    public void invokeDone() {
        if (onDone != null) {
            onDone.accept(Map.copyOf(enabledById));
        }
    }
}
