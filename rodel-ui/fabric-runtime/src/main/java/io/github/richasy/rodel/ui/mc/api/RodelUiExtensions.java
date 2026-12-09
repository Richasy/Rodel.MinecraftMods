package io.github.richasy.rodel.ui.mc.api;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.TokenOverrides;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveSceneProfile;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveUiFraming;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.config.TokenHotReloader;
import io.github.richasy.rodel.ui.mc.immersive.ImmersiveCameraController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * Public client extension registry enabling external mods to integrate conditionally with
 * Rodel UI's pause drawer, chat console, HUD zones, Create World preset detection, architectural
 * tooltip styling, and active theme without depending on {@code :fabric} or {@code :screens}
 * internals.
 */
public final class RodelUiExtensions {
    /**
     * Shared viewport anchor zones coordinated between {@code rodel_ui} HUD and external mods.
     */
    public enum HudZone {
        TOP_LEFT_TELEMETRY,
        TOP_CENTER_BANNER,
        TOP_RIGHT_MINIMAP,
        BOTTOM_CENTER_BAR
    }

    /**
     * Declarative HUD space reservation contributed by an external mod.
     */
    public record HudReservation(
        String id,
        HudZone zone,
        Predicate<Minecraft> active,
        ToIntFunction<Minecraft> reservedHeightGuiPx
    ) {
        public HudReservation {
            Objects.requireNonNull(id, "id");
            if (id.isBlank()) {
                throw new IllegalArgumentException("HudReservation id must not be blank");
            }
            Objects.requireNonNull(zone, "zone");
            active = active != null ? active : mc -> true;
            reservedHeightGuiPx = reservedHeightGuiPx != null ? reservedHeightGuiPx : mc -> 0;
        }

        public static HudReservation of(
            String id,
            HudZone zone,
            Predicate<Minecraft> active,
            int fixedHeightGuiPx
        ) {
            int clamped = Math.max(0, fixedHeightGuiPx);
            return new HudReservation(id, zone, active, mc -> clamped);
        }
    }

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

    private record PresetCustomizerRule(String id, Predicate<Holder<WorldPreset>> predicate) {}

    private record TooltipStyleRule(String id, Predicate<Screen> predicate) {}

    private record ImmersiveProfileRule(
        String id,
        Function<Screen, @Nullable ImmersiveSceneProfile> resolver
    ) {}

    private static final CopyOnWriteArrayList<PauseMenuAction> PAUSE_ACTIONS = new CopyOnWriteArrayList<>();
    private static final CopyOnWriteArrayList<ChatKeepOpenRule> CHAT_KEEP_OPEN_RULES = new CopyOnWriteArrayList<>();
    private static final CopyOnWriteArrayList<HudReservation> HUD_RESERVATIONS = new CopyOnWriteArrayList<>();
    private static final CopyOnWriteArrayList<PresetCustomizerRule> PRESET_CUSTOMIZER_RULES = new CopyOnWriteArrayList<>();
    private static final CopyOnWriteArrayList<TooltipStyleRule> TOOLTIP_STYLE_RULES = new CopyOnWriteArrayList<>();
    private static final CopyOnWriteArrayList<ImmersiveProfileRule> IMMERSIVE_PROFILE_RULES = new CopyOnWriteArrayList<>();

    private static volatile boolean rodelHudActive;
    private static volatile int activeBossBarHeightGuiPx;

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
     * Registers or replaces a HUD region reservation identified by {@link HudReservation#id()}.
     */
    public static void registerHudReservation(HudReservation reservation) {
        Objects.requireNonNull(reservation, "reservation");
        HUD_RESERVATIONS.removeIf(existing -> existing.id().equals(reservation.id()));
        HUD_RESERVATIONS.add(reservation);
    }

    /**
     * Removes a previously registered HUD reservation.
     */
    public static void unregisterHudReservation(String id) {
        if (id != null && !id.isBlank()) {
            HUD_RESERVATIONS.removeIf(existing -> existing.id().equals(id));
        }
    }

    /**
     * Returns an immutable snapshot of all registered HUD reservations.
     */
    public static List<HudReservation> hudReservations() {
        return List.copyOf(HUD_RESERVATIONS);
    }

    /**
     * Returns {@code true} when at least one registered reservation for {@code zone} is currently
     * active for {@code minecraft}.
     */
    public static boolean hasActiveHudReservation(HudZone zone, @Nullable Minecraft minecraft) {
        if (zone == null) {
            return false;
        }
        for (HudReservation reservation : HUD_RESERVATIONS) {
            if (reservation.zone() == zone && reservation.active().test(minecraft)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the cumulative vertical height in GUI pixels reserved by all active reservations in
     * {@code zone}. Stacking multiple mods sums non-negative heights to prevent vertical overlap.
     */
    public static int reservedHudHeightGuiPx(HudZone zone, @Nullable Minecraft minecraft) {
        if (zone == null) {
            return 0;
        }
        int total = 0;
        for (HudReservation reservation : HUD_RESERVATIONS) {
            if (reservation.zone() == zone && reservation.active().test(minecraft)) {
                total += Math.max(0, reservation.reservedHeightGuiPx().applyAsInt(minecraft));
            }
        }
        return total;
    }

    /**
     * Publishes live Rodel Survival HUD state for external HUD overlays so they can coordinate
     * boss-bar clearance and vanilla element shifts without depending on {@code :fabric}.
     */
    public static void publishRodelHudState(boolean active, int bossBarHeightGuiPx) {
        rodelHudActive = active;
        activeBossBarHeightGuiPx = active ? Math.max(0, bossBarHeightGuiPx) : 0;
    }

    /**
     * Returns {@code true} when {@code rodel_ui}'s redesigned Survival HUD is currently active.
     */
    public static boolean isRodelHudActive() {
        return rodelHudActive;
    }

    /**
     * Returns the live top-center vertical clearance (in GUI pixels from screen top) currently
     * occupied by Rodel's Boss Bars when {@link #isRodelHudActive()} is {@code true}, or {@code 0}.
     */
    public static int activeBossBarHeightGuiPx() {
        return rodelHudActive ? activeBossBarHeightGuiPx : 0;
    }

    /**
     * Registers or replaces a predicate identifying {@link WorldPreset} entries that provide a
     * custom preset editor outside vanilla's static {@code PresetEditor.EDITORS} map.
     */
    public static void registerPresetCustomizerPredicate(
        String id,
        Predicate<Holder<WorldPreset>> predicate
    ) {
        Objects.requireNonNull(id, "id");
        if (id.isBlank()) {
            throw new IllegalArgumentException("Preset customizer predicate id must not be blank");
        }
        Objects.requireNonNull(predicate, "predicate");
        PRESET_CUSTOMIZER_RULES.removeIf(existing -> existing.id().equals(id));
        PRESET_CUSTOMIZER_RULES.add(new PresetCustomizerRule(id, predicate));
    }

    /**
     * Removes a previously registered preset customizer predicate.
     */
    public static void unregisterPresetCustomizerPredicate(String id) {
        if (id != null && !id.isBlank()) {
            PRESET_CUSTOMIZER_RULES.removeIf(existing -> existing.id().equals(id));
        }
    }

    /**
     * Returns {@code true} if any registered extension reports that {@code preset} supports a
     * custom world preset editor.
     */
    public static boolean hasCustomPresetEditor(@Nullable Holder<WorldPreset> preset) {
        if (preset == null) {
            return false;
        }
        for (PresetCustomizerRule rule : PRESET_CUSTOMIZER_RULES) {
            if (rule.predicate().test(preset)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Registers or replaces an opt-in predicate enabling Rodel's architectural smoked-glass
     * tooltip frames and FreeType 2 MiSans tooltip text for matching screens.
     */
    public static void registerTooltipStylePredicate(String id, Predicate<Screen> predicate) {
        Objects.requireNonNull(id, "id");
        if (id.isBlank()) {
            throw new IllegalArgumentException("Tooltip style predicate id must not be blank");
        }
        Objects.requireNonNull(predicate, "predicate");
        TOOLTIP_STYLE_RULES.removeIf(existing -> existing.id().equals(id));
        TOOLTIP_STYLE_RULES.add(new TooltipStyleRule(id, predicate));
    }

    /**
     * Removes a previously registered tooltip style predicate.
     */
    public static void unregisterTooltipStylePredicate(String id) {
        if (id != null && !id.isBlank()) {
            TOOLTIP_STYLE_RULES.removeIf(existing -> existing.id().equals(id));
        }
    }

    /**
     * Returns {@code true} if any registered tooltip style predicate opts {@code screen} into
     * Rodel architectural tooltips.
     */
    public static boolean shouldStyleTooltipsFor(@Nullable Screen screen) {
        if (screen == null) {
            return false;
        }
        for (TooltipStyleRule rule : TOOLTIP_STYLE_RULES) {
            if (rule.predicate().test(screen)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Registers or replaces an immersive camera &amp; pose profile resolver identified by {@code id},
     * allowing external mods (such as custom workstations or field journals) to reuse Rodel's
     * 3A camera orbit, collision fallback, and client-side character pose engine without mixins.
     */
    public static void registerImmersiveProfileResolver(
        String id,
        Function<Screen, @Nullable ImmersiveSceneProfile> resolver
    ) {
        Objects.requireNonNull(id, "id");
        if (id.isBlank()) {
            throw new IllegalArgumentException("Immersive profile resolver id must not be blank");
        }
        Objects.requireNonNull(resolver, "resolver");
        IMMERSIVE_PROFILE_RULES.removeIf(existing -> existing.id().equals(id));
        IMMERSIVE_PROFILE_RULES.add(new ImmersiveProfileRule(id, resolver));
    }

    /**
     * Removes a previously registered immersive profile resolver.
     */
    public static void unregisterImmersiveProfileResolver(String id) {
        if (id != null && !id.isBlank()) {
            IMMERSIVE_PROFILE_RULES.removeIf(existing -> existing.id().equals(id));
        }
    }

    /**
     * Resolves the {@link ImmersiveSceneProfile} requested for {@code screen} by consulting
     * registered extension resolvers first and falling back to {@link ImmersiveScreenMarker}.
     */
    public static ImmersiveSceneProfile resolveImmersiveProfile(@Nullable Screen screen) {
        if (screen == null) {
            return ImmersiveSceneProfile.NONE;
        }
        for (int i = IMMERSIVE_PROFILE_RULES.size() - 1; i >= 0; i--) {
            ImmersiveSceneProfile resolved = IMMERSIVE_PROFILE_RULES.get(i).resolver().apply(screen);
            if (resolved != null) {
                return resolved;
            }
        }
        if (screen instanceof ImmersiveScreenMarker marker) {
            ImmersiveSceneProfile marked = marker.immersiveSceneProfile();
            return marked != null ? marked : ImmersiveSceneProfile.NONE;
        }
        return ImmersiveSceneProfile.NONE;
    }

    /**
     * Returns the live read-only UI framing snapshot emitted by Rodel's immersive camera engine.
     */
    public static ImmersiveUiFraming immersiveUiFraming() {
        return ImmersiveCameraController.get().uiFraming();
    }

    /**
     * Triggers a brief, purely visual hand-reach &amp; gaze micro-impulse on the local player avatar
     * while an immersive container or workstation pose is active.
     */
    public static void pulseImmersiveInteraction() {
        ImmersiveCameraController.get().pulseInteraction();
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
        UiTheme base = mode == ThemeMode.LIGHT ? RodelThemes.LIGHT : RodelThemes.DARK;
        TokenOverrides overrides = TokenHotReloader.poll();
        return overrides.applyTo(base);
    }
}
