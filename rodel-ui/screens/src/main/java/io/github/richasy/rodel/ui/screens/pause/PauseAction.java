package io.github.richasy.rodel.ui.screens.pause;

import io.github.richasy.rodel.ui.core.scene.IconId;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Pure-Java command descriptor rendered as a row or hero CTA inside the In-Game Pause Drawer.
 */
public record PauseAction(
    String id,
    String label,
    @Nullable String metaRight,
    IconId icon,
    boolean enabled,
    boolean critical,
    @Nullable String tooltip,
    Runnable onInvoke
) {
    public PauseAction {
        Objects.requireNonNull(id, "id");
        label = label != null ? label : "";
        Objects.requireNonNull(icon, "icon");
        onInvoke = onInvoke != null ? onInvoke : () -> {};
    }

    public static PauseAction of(
        String id,
        String label,
        @Nullable String metaRight,
        IconId icon,
        Runnable onInvoke
    ) {
        return new PauseAction(id, label, metaRight, icon, true, false, null, onInvoke);
    }

    public static PauseAction of(
        String id,
        String label,
        @Nullable String metaRight,
        IconId icon,
        boolean enabled,
        @Nullable String tooltip,
        Runnable onInvoke
    ) {
        return new PauseAction(id, label, metaRight, icon, enabled, false, tooltip, onInvoke);
    }

    public static PauseAction critical(
        String id,
        String label,
        @Nullable String metaRight,
        IconId icon,
        boolean enabled,
        @Nullable String tooltip,
        Runnable onInvoke
    ) {
        return new PauseAction(id, label, metaRight, icon, enabled, true, tooltip, onInvoke);
    }
}
