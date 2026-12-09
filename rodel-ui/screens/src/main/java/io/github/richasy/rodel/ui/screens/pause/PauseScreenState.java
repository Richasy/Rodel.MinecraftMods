package io.github.richasy.rodel.ui.screens.pause;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.state.Signal;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.DoubleConsumer;

/**
 * Pure-Java presentation model for the In-Game Pause Drawer.
 * Decoupled from Minecraft and widget classes so all logic remains headless-testable.
 */
public final class PauseScreenState {
    public enum BadgeKind {
        NEUTRAL,
        ACCENT,
        SUCCESS,
        WARNING,
        CRITICAL,
        INFO
    }

    public record IdentityBadge(String text, BadgeKind kind, @Nullable IconId icon) {
        public IdentityBadge {
            text = text != null ? text : "";
            kind = kind != null ? kind : BadgeKind.NEUTRAL;
        }
    }

    private static final double MUTE_EPSILON = 0.001;

    private final boolean showPauseMenu;
    private final String eyebrowLabel;
    private final String worldOrServerName;
    private final @Nullable String subtitleMeta;
    private final List<IdentityBadge> badges;
    private final PauseAction returnAction;
    private final List<PauseAction> menuActions;
    private final PauseAction disconnectAction;
    private final Signal<Double> masterVolume;
    private final DoubleConsumer onMasterVolumeChanged;
    private final Signal<ThemeMode> themeMode;
    private final Runnable onToggleTheme;
    private final PauseStrings strings;

    private double lastNonZeroVolume;
    private @Nullable Runnable viewSyncCallback;

    public PauseScreenState(
        boolean showPauseMenu,
        String eyebrowLabel,
        String worldOrServerName,
        @Nullable String subtitleMeta,
        List<IdentityBadge> badges,
        PauseAction returnAction,
        List<PauseAction> menuActions,
        PauseAction disconnectAction,
        double initialMasterVolume,
        DoubleConsumer onMasterVolumeChanged,
        ThemeMode initialThemeMode,
        Runnable onToggleTheme,
        PauseStrings strings
    ) {
        this.showPauseMenu = showPauseMenu;
        this.eyebrowLabel = eyebrowLabel != null ? eyebrowLabel : "";
        this.worldOrServerName = worldOrServerName != null ? worldOrServerName : "";
        this.subtitleMeta = subtitleMeta;
        this.badges = badges != null ? List.copyOf(badges) : List.of();
        this.returnAction = Objects.requireNonNull(returnAction, "returnAction");
        this.menuActions = menuActions != null ? List.copyOf(menuActions) : List.of();
        this.disconnectAction = Objects.requireNonNull(disconnectAction, "disconnectAction");
        double clampedVolume = clampVolume(initialMasterVolume);
        this.masterVolume = new Signal<>(clampedVolume);
        this.lastNonZeroVolume = clampedVolume > MUTE_EPSILON ? clampedVolume : 1.0;
        this.onMasterVolumeChanged = onMasterVolumeChanged != null ? onMasterVolumeChanged : v -> {};
        this.themeMode = new Signal<>(initialThemeMode != null ? initialThemeMode : ThemeMode.DARK);
        this.onToggleTheme = onToggleTheme != null ? onToggleTheme : () -> {};
        this.strings = strings != null ? strings : PauseStrings.englishDefaults();
    }

    public boolean showPauseMenu() {
        return showPauseMenu;
    }

    public String eyebrowLabel() {
        return eyebrowLabel;
    }

    public String worldOrServerName() {
        return worldOrServerName;
    }

    public @Nullable String subtitleMeta() {
        return subtitleMeta;
    }

    public List<IdentityBadge> badges() {
        return badges;
    }

    public PauseAction returnAction() {
        return returnAction;
    }

    public List<PauseAction> menuActions() {
        return menuActions;
    }

    public PauseAction disconnectAction() {
        return disconnectAction;
    }

    public Signal<Double> masterVolume() {
        return masterVolume;
    }

    public boolean isMuted() {
        return masterVolume.get() <= MUTE_EPSILON;
    }

    public void setMasterVolume(double value) {
        double clamped = clampVolume(value);
        if (clamped > MUTE_EPSILON) {
            lastNonZeroVolume = clamped;
        }
        masterVolume.set(clamped);
        onMasterVolumeChanged.accept(clamped);
        syncView();
    }

    public void toggleMute() {
        if (isMuted()) {
            double restored = lastNonZeroVolume > MUTE_EPSILON ? lastNonZeroVolume : 1.0;
            setMasterVolume(restored);
        } else {
            lastNonZeroVolume = masterVolume.get();
            setMasterVolume(0.0);
        }
    }

    public Signal<ThemeMode> themeMode() {
        return themeMode;
    }

    public PauseStrings strings() {
        return strings;
    }

    public void invokeReturn() {
        if (returnAction.enabled()) {
            returnAction.onInvoke().run();
        }
    }

    public void invokeDisconnect() {
        if (disconnectAction.enabled()) {
            disconnectAction.onInvoke().run();
        }
    }

    public void invokeToggleTheme() {
        onToggleTheme.run();
        syncView();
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

    private static double clampVolume(double v) {
        if (Double.isNaN(v)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, v));
    }
}
