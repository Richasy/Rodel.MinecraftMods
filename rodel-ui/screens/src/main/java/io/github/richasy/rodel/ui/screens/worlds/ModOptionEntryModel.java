package io.github.richasy.rodel.ui.screens.worlds;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Pure-Java presentation model representing a third-party mod option dynamically harvested from
 * Minecraft's {@code CreateWorldScreen} tabs ({@code GameTab}, {@code WorldTab}, {@code MoreTab})
 * and projected natively as a desktop Rodel UI control.
 */
public record ModOptionEntryModel(
    String id,
    CreateWorldSection section,
    String title,
    @Nullable String description,
    ControlKind kind,
    BooleanSupplier enabledGetter,
    BooleanSupplier booleanGetter,
    Consumer<Boolean> booleanSetter,
    List<String> cycleOptions,
    IntSupplier cycleIndexGetter,
    IntConsumer cycleIndexSetter,
    Supplier<String> actionLabelGetter,
    Runnable onAction
) {
    public enum ControlKind {
        TOGGLE,
        CYCLE,
        ACTION
    }

    public ModOptionEntryModel {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(section, "section");
        title = title != null ? title : id;
        Objects.requireNonNull(kind, "kind");
        enabledGetter = enabledGetter != null ? enabledGetter : () -> true;
        booleanGetter = booleanGetter != null ? booleanGetter : () -> false;
        booleanSetter = booleanSetter != null ? booleanSetter : ignored -> {};
        cycleOptions = cycleOptions != null ? List.copyOf(cycleOptions) : List.of();
        cycleIndexGetter = cycleIndexGetter != null ? cycleIndexGetter : () -> 0;
        cycleIndexSetter = cycleIndexSetter != null ? cycleIndexSetter : ignored -> {};
        actionLabelGetter = actionLabelGetter != null ? actionLabelGetter : () -> "";
        onAction = onAction != null ? onAction : () -> {};
    }

    public static ModOptionEntryModel toggle(
        String id,
        CreateWorldSection section,
        String title,
        @Nullable String description,
        BooleanSupplier enabledGetter,
        BooleanSupplier getter,
        Consumer<Boolean> setter
    ) {
        return new ModOptionEntryModel(
            id,
            section,
            title,
            description,
            ControlKind.TOGGLE,
            enabledGetter,
            getter,
            setter,
            List.of(),
            () -> 0,
            ignored -> {},
            () -> "",
            () -> {}
        );
    }

    public static ModOptionEntryModel cycle(
        String id,
        CreateWorldSection section,
        String title,
        @Nullable String description,
        BooleanSupplier enabledGetter,
        List<String> options,
        IntSupplier selectedIndexGetter,
        IntConsumer selectedIndexSetter
    ) {
        return new ModOptionEntryModel(
            id,
            section,
            title,
            description,
            ControlKind.CYCLE,
            enabledGetter,
            () -> false,
            ignored -> {},
            options,
            selectedIndexGetter,
            selectedIndexSetter,
            () -> "",
            () -> {}
        );
    }

    public static ModOptionEntryModel action(
        String id,
        CreateWorldSection section,
        String title,
        @Nullable String description,
        BooleanSupplier enabledGetter,
        Supplier<String> buttonLabelGetter,
        Runnable onInvoke
    ) {
        return new ModOptionEntryModel(
            id,
            section,
            title,
            description,
            ControlKind.ACTION,
            enabledGetter,
            () -> false,
            ignored -> {},
            List.of(),
            () -> 0,
            ignored -> {},
            buttonLabelGetter,
            onInvoke
        );
    }
}
