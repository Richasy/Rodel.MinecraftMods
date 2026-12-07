package io.github.richasy.rodel.ui.mc.api;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Public client extension registry enabling external mods to integrate conditionally with
 * Rodel UI's pause drawer, chat console, and active theme without depending on {@code :fabric}
 * or {@code :screens} internals.
 */
public final class RodelUiExtensions {
    /**
     * Declarative action entry rendered inside Rodel's pause menu drawer when visible.
     */
    public record PauseMenuAction(
        String id,
        Supplier<Component> label,
        @Nullable Supplier<@Nullable String> metaRight,
        IconId icon,
        Predicate<Minecraft> visible,
        Predicate<Minecraft> enabled,
        @Nullable Supplier<@Nullable Component> tooltip,
        Consumer<Screen> onInvoke
    ) {
        public PauseMenuAction {
            Objects.requireNonNull(id, "id");
            if (id.isBlank()) {
                throw new IllegalArgumentException("PauseMenuAction id must not be blank");
            }
            Objects.requireNonNull(label, "label");
            Objects.requireNonNull(icon, "icon");
            visible = visible != null ? visible : mc -> true;
            enabled = enabled != null ? enabled : mc -> true;
            onInvoke = onInvoke != null ? onInvoke : screen -> {};
        }

        public static PauseMenuAction of(
            String id,
            Supplier<Component> label,
            IconId icon,
            Predicate<Minecraft> visible,
            @Nullable Supplier<@Nullable Component> tooltip,
            Consumer<Screen> onInvoke
        ) {
            return new PauseMenuAction(id, label, null, icon, visible, visible, tooltip, onInvoke);
        }
    }

    private record ChatKeepOpenRule(String id, Predicate<String> predicate) {}

    private static final CopyOnWriteArrayList<PauseMenuAction> PAUSE_ACTIONS = new CopyOnWriteArrayList<>();
    private static final CopyOnWriteArrayList<ChatKeepOpenRule> CHAT_KEEP_OPEN_RULES = new CopyOnWriteArrayList<>();

    private RodelUiExtensions() {}

    /**
     * Registers or replaces a pause-drawer action identified by {@link PauseMenuAction#id()}.
     */
    public static void registerPauseAction(PauseMenuAction action) {
        Objects.requireNonNull(action, "action");
        PAUSE_ACTIONS.removeIf(existing -> existing.id().equals(action.id()));
        PAUSE_ACTIONS.add(action);
    }

    /**
     * Removes a previously registered pause-drawer action.
     */
    public static void unregisterPauseAction(String id) {
        if (id != null && !id.isBlank()) {
            PAUSE_ACTIONS.removeIf(existing -> existing.id().equals(id));
        }
    }

    /**
     * Returns an immutable snapshot of all registered pause-drawer actions in registration order.
     */
    public static List<PauseMenuAction> pauseActions() {
        return List.copyOf(PAUSE_ACTIONS);
    }

    /**
     * Registers or replaces a predicate that keeps Rodel's chat screen open after submitting
     * matching commands (matching vanilla mods that alter {@code ChatScreen.closeOnSubmit}).
     */
    public static void registerChatKeepOpenPredicate(String id, Predicate<String> keepOpenOnSubmit) {
        Objects.requireNonNull(id, "id");
        if (id.isBlank()) {
            throw new IllegalArgumentException("Chat keep-open predicate id must not be blank");
        }
        Objects.requireNonNull(keepOpenOnSubmit, "keepOpenOnSubmit");
        CHAT_KEEP_OPEN_RULES.removeIf(existing -> existing.id().equals(id));
        CHAT_KEEP_OPEN_RULES.add(new ChatKeepOpenRule(id, keepOpenOnSubmit));
    }

    /**
     * Removes a previously registered chat keep-open predicate.
     */
    public static void unregisterChatKeepOpenPredicate(String id) {
        if (id != null && !id.isBlank()) {
            CHAT_KEEP_OPEN_RULES.removeIf(existing -> existing.id().equals(id));
        }
    }

    /**
     * Returns {@code true} if any registered extension requests keeping chat open after
     * submitting {@code submittedMessage}.
     */
    public static boolean shouldKeepChatOpen(@Nullable String submittedMessage) {
        String safe = submittedMessage != null ? submittedMessage : "";
        for (ChatKeepOpenRule rule : CHAT_KEEP_OPEN_RULES) {
            if (rule.predicate().test(safe)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Resolves Rodel UI's currently active {@link UiTheme} for custom renderers such as
     * container tooltips or overlays that do not instantiate a full {@link RodelScreenHost}.
     */
    public static UiTheme resolveActiveTheme(@Nullable Minecraft minecraft) {
        if (RodelScreenHost.isHighContrast(minecraft)) {
            return RodelThemes.HIGH_CONTRAST;
        }
        ThemeMode mode = RodelUiConfig.get().preferredThemeMode();
        if (mode == ThemeMode.HIGH_CONTRAST) {
            return RodelThemes.HIGH_CONTRAST;
        }
        return mode == ThemeMode.LIGHT ? RodelThemes.LIGHT : RodelThemes.DARK;
    }
}
