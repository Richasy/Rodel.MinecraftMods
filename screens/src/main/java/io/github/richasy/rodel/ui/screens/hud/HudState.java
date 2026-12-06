package io.github.richasy.rodel.ui.screens.hud;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Immutable pure-Java presentation snapshot representing one complete frame of the in-game
 * Survival HUD. Structural compatibility checks let {@link HudView} separate zero-layout visual
 * updates from layout-affecting structural changes.
 */
public record HudState(
    TelemetryData telemetry,
    VitalsData vitals,
    HotbarData hotbar,
    ContextualBarData contextualBar,
    List<StatusEffectEntry> statusEffects,
    List<BossBarEntry> bossBars,
    @Nullable ScoreboardData scoreboard,
    CrosshairData crosshair,
    MessageOverlayData messages
) {
    public static final int MAX_HEART_ROWS = 3;
    public static final int MAX_MOUNT_ROWS = 3;
    public static final int MAX_BOSS_BARS = 3;
    public static final int MAX_SCOREBOARD_ENTRIES = 15;
    public static final float OPACITY_EPSILON = 0.001f;

    public enum WeatherKind {
        CLEAR,
        RAIN,
        THUNDER
    }

    public enum HeartStyle {
        NORMAL,
        HARDCORE,
        POISON,
        WITHER,
        FROZEN
    }

    public enum ContextualBarMode {
        NONE,
        EXPERIENCE,
        JUMP,
        LOCATOR
    }

    public enum BossColorTone {
        PINK,
        BLUE,
        RED,
        GREEN,
        YELLOW,
        PURPLE,
        WHITE
    }

    public enum BossOverlayStyle {
        PROGRESS,
        NOTCHED_6,
        NOTCHED_10,
        NOTCHED_12,
        NOTCHED_20
    }

    public record TelemetryData(
        boolean enabled,
        boolean debugHudOpen,
        int blockX,
        int blockY,
        int blockZ,
        String biomeName,
        String clockText,
        WeatherKind weather,
        long dayNumber,
        float dayProgress,
        boolean showCoordinates
    ) {
        public static final TelemetryData EMPTY = new TelemetryData(
            false,
            false,
            0,
            0,
            0,
            "",
            "",
            WeatherKind.CLEAR,
            0L,
            0f,
            true
        );

        public TelemetryData(
            boolean enabled,
            boolean debugHudOpen,
            int blockX,
            int blockY,
            int blockZ,
            String biomeName,
            String clockText,
            WeatherKind weather,
            long dayNumber
        ) {
            this(enabled, debugHudOpen, blockX, blockY, blockZ, biomeName, clockText, weather, dayNumber, 0.25f, true);
        }

        public TelemetryData(
            boolean enabled,
            boolean debugHudOpen,
            int blockX,
            int blockY,
            int blockZ,
            String biomeName,
            String clockText,
            WeatherKind weather,
            long dayNumber,
            float dayProgress
        ) {
            this(enabled, debugHudOpen, blockX, blockY, blockZ, biomeName, clockText, weather, dayNumber, dayProgress, true);
        }

        public TelemetryData {
            biomeName = biomeName != null ? biomeName : "";
            clockText = clockText != null ? clockText : "";
            weather = weather != null ? weather : WeatherKind.CLEAR;
            dayNumber = Math.max(0L, dayNumber);
            dayProgress = clamp01(dayProgress);
        }

        public boolean isVisible() {
            return enabled && !debugHudOpen;
        }

        public boolean isCoordinatesVisible() {
            return isVisible() && showCoordinates;
        }
    }

    public record VitalsData(
        boolean survivalVisible,
        boolean vitals3dEnabled,
        int health,
        int displayHealth,
        int maxHealth,
        int absorption,
        HeartStyle heartStyle,
        boolean hurtBlink,
        boolean lowHealthPulse,
        float pulsePhase,
        int armor,
        int food,
        boolean hungerEffect,
        int air,
        int maxAir,
        boolean showAir,
        int mountHealth,
        int mountMaxHealth,
        boolean showMount,
        boolean showSaturation,
        float saturation,
        int previewFood,
        float previewSaturation,
        float foodPreviewPulse
    ) {
        public static final VitalsData EMPTY = new VitalsData(
            false,
            true,
            0,
            0,
            20,
            0,
            HeartStyle.NORMAL,
            false,
            false,
            0f,
            0,
            20,
            false,
            300,
            300,
            false,
            0,
            0,
            false,
            false,
            0f,
            20,
            0f,
            0f
        );

        public VitalsData(
            boolean survivalVisible,
            boolean vitals3dEnabled,
            int health,
            int displayHealth,
            int maxHealth,
            int absorption,
            HeartStyle heartStyle,
            boolean hurtBlink,
            boolean lowHealthPulse,
            float pulsePhase,
            int armor,
            int food,
            boolean hungerEffect,
            int air,
            int maxAir,
            boolean showAir,
            int mountHealth,
            int mountMaxHealth,
            boolean showMount
        ) {
            this(
                survivalVisible,
                vitals3dEnabled,
                health,
                displayHealth,
                maxHealth,
                absorption,
                heartStyle,
                hurtBlink,
                lowHealthPulse,
                pulsePhase,
                armor,
                food,
                hungerEffect,
                air,
                maxAir,
                showAir,
                mountHealth,
                mountMaxHealth,
                showMount,
                false,
                0f,
                Math.max(0, food),
                0f,
                0f
            );
        }

        public VitalsData {
            health = Math.max(0, health);
            displayHealth = Math.max(0, displayHealth);
            maxHealth = Math.max(0, maxHealth);
            absorption = Math.max(0, absorption);
            heartStyle = heartStyle != null ? heartStyle : HeartStyle.NORMAL;
            pulsePhase = Float.isFinite(pulsePhase) ? pulsePhase : 0f;
            armor = Math.max(0, armor);
            air = Math.max(0, air);
            maxAir = Math.max(0, maxAir);
            mountHealth = Math.max(0, mountHealth);
            mountMaxHealth = Math.max(0, mountMaxHealth);
            saturation = Float.isFinite(saturation) ? Math.max(0f, Math.min(20f, saturation)) : 0f;
            int baseFood = Math.max(0, food);
            previewFood = Math.max(baseFood, Math.min(20, previewFood));
            previewSaturation = Float.isFinite(previewSaturation)
                ? Math.max(saturation, Math.min(20f, previewSaturation))
                : saturation;
            foodPreviewPulse = clamp01(foodPreviewPulse);
        }

        /**
         * Returns the number of stacked heart rows (health + absorption, 10 icons per row, up to 3 rows).
         */
        public int heartRowCount() {
            int normalHearts = (maxHealth + 1) / 2;
            int absorptionHearts = (absorption + 1) / 2;
            int totalHearts = Math.min(MAX_HEART_ROWS * 10, normalHearts + absorptionHearts);
            return totalHearts <= 0 ? 0 : (totalHearts + 9) / 10;
        }

        /**
         * Returns the number of stacked mount health rows on the right side (10 icons per row, up to 3 rows).
         */
        public int mountRowCount() {
            if (!showMount || mountMaxHealth <= 0) {
                return 0;
            }
            int mountHearts = Math.min(MAX_MOUNT_ROWS * 10, (mountMaxHealth + 1) / 2);
            return mountHearts <= 0 ? 0 : (mountHearts + 9) / 10;
        }

        /**
         * Returns whether a hunger row is rendered on the right side.
         */
        public boolean hasFoodRow() {
            return food >= 0;
        }

        /**
         * Returns whether the sculpted segmented golden saturation micro-bar is active beneath hunger.
         */
        public boolean hasSaturationBar() {
            return survivalVisible && showSaturation && hasFoodRow();
        }

        /**
         * Returns whether an air-bubble row is rendered on the right side.
         */
        public boolean hasAirRow() {
            return showAir && maxAir > 0;
        }

        /**
         * Returns total vertical rows occupied on the left side (hearts + optional armor row).
         */
        public int leftRowCount() {
            return heartRowCount() + (armor > 0 ? 1 : 0);
        }

        /**
         * Returns total vertical rows occupied on the right side (hunger + optional mount + optional air).
         */
        public int rightRowCount() {
            return (hasFoodRow() ? 1 : 0) + mountRowCount() + (hasAirRow() ? 1 : 0);
        }

        /**
         * Returns the active vertical row count governing the vitals container height.
         */
        public int visibleRowCount() {
            if (!survivalVisible) {
                return 0;
            }
            return Math.max(1, Math.max(leftRowCount(), rightRowCount()));
        }
    }

    public record HotbarData(
        boolean visible,
        int selectedSlot,
        boolean offhandVisible,
        boolean offhandOnRight,
        float selectionVisualSlot
    ) {
        public static final HotbarData EMPTY = new HotbarData(false, 0, false, false, 0f);

        public HotbarData {
            selectedSlot = Math.max(0, Math.min(8, selectedSlot));
            selectionVisualSlot = Float.isFinite(selectionVisualSlot)
                ? Math.max(0f, Math.min(8f, selectionVisualSlot))
                : selectedSlot;
        }
    }

    public record LocatorMarker(
        float normalizedX,
        int styleIndex,
        boolean above,
        boolean below
    ) {
        public LocatorMarker {
            normalizedX = Float.isFinite(normalizedX) ? Math.max(0f, Math.min(1f, normalizedX)) : 0.5f;
        }
    }

    public record ContextualBarData(
        ContextualBarMode mode,
        float progress,
        int experienceLevel,
        boolean showLevelText,
        List<LocatorMarker> locatorMarkers
    ) {
        public static final ContextualBarData EMPTY = new ContextualBarData(
            ContextualBarMode.NONE,
            0f,
            0,
            false,
            List.of()
        );

        public ContextualBarData {
            mode = mode != null ? mode : ContextualBarMode.NONE;
            progress = Float.isFinite(progress) ? Math.max(0f, Math.min(1f, progress)) : 0f;
            experienceLevel = Math.max(0, experienceLevel);
            locatorMarkers = locatorMarkers != null ? List.copyOf(locatorMarkers) : List.of();
        }

        public boolean isActive() {
            return mode != ContextualBarMode.NONE;
        }
    }

    public record StatusEffectEntry(
        String id,
        String displayName,
        String amplifierRoman,
        String durationText,
        boolean lowDurationWarning,
        boolean beneficial,
        boolean ambient
    ) {
        public StatusEffectEntry {
            id = id != null ? id : "";
            displayName = displayName != null ? displayName : "";
            amplifierRoman = amplifierRoman != null ? amplifierRoman : "";
            durationText = durationText != null ? durationText : "";
        }
    }

    public record BossBarEntry(
        String id,
        String title,
        float progress,
        BossColorTone tone,
        BossOverlayStyle style
    ) {
        public BossBarEntry {
            id = id != null ? id : "";
            title = title != null ? title : "";
            progress = Float.isFinite(progress) ? Math.max(0f, Math.min(1f, progress)) : 0f;
            tone = tone != null ? tone : BossColorTone.PURPLE;
            style = style != null ? style : BossOverlayStyle.PROGRESS;
        }
    }

    public record ScoreboardEntry(
        String name,
        String scoreText
    ) {
        public ScoreboardEntry {
            name = name != null ? name : "";
            scoreText = scoreText != null ? scoreText : "";
        }
    }

    public record ScoreboardData(
        String title,
        List<ScoreboardEntry> entries
    ) {
        public ScoreboardData {
            title = title != null ? title : "";
            entries = entries != null ? List.copyOf(entries) : List.of();
        }
    }

    public record CrosshairData(
        boolean visible,
        float attackChargeProgress,
        boolean showAttackBar,
        boolean targetReadyIndicator
    ) {
        public static final CrosshairData EMPTY = new CrosshairData(false, 0f, false, false);

        public CrosshairData {
            attackChargeProgress = Float.isFinite(attackChargeProgress)
                ? Math.max(0f, Math.min(1f, attackChargeProgress))
                : 0f;
        }
    }

    public record MessageOverlayData(
        String heldItemName,
        float heldItemOpacity,
        String actionBarText,
        float actionBarOpacity,
        String titleText,
        String subtitleText,
        float titleOpacity
    ) {
        public static final MessageOverlayData EMPTY = new MessageOverlayData("", 0f, "", 0f, "", "", 0f);

        public MessageOverlayData {
            heldItemName = heldItemName != null ? heldItemName : "";
            heldItemOpacity = clamp01(heldItemOpacity);
            actionBarText = actionBarText != null ? actionBarText : "";
            actionBarOpacity = clamp01(actionBarOpacity);
            titleText = titleText != null ? titleText : "";
            subtitleText = subtitleText != null ? subtitleText : "";
            titleOpacity = clamp01(titleOpacity);
        }

        public boolean hasHeldItem() {
            return !heldItemName.isBlank() && heldItemOpacity > OPACITY_EPSILON;
        }

        public boolean hasActionBar() {
            return !actionBarText.isBlank() && actionBarOpacity > OPACITY_EPSILON;
        }

        public boolean hasTitle() {
            return (!titleText.isBlank() || !subtitleText.isBlank()) && titleOpacity > OPACITY_EPSILON;
        }
    }

    public static final HudState EMPTY = new HudState(
        TelemetryData.EMPTY,
        VitalsData.EMPTY,
        HotbarData.EMPTY,
        ContextualBarData.EMPTY,
        List.of(),
        List.of(),
        null,
        CrosshairData.EMPTY,
        MessageOverlayData.EMPTY
    );

    public HudState {
        telemetry = telemetry != null ? telemetry : TelemetryData.EMPTY;
        vitals = vitals != null ? vitals : VitalsData.EMPTY;
        hotbar = hotbar != null ? hotbar : HotbarData.EMPTY;
        contextualBar = contextualBar != null ? contextualBar : ContextualBarData.EMPTY;
        statusEffects = statusEffects != null ? List.copyOf(statusEffects) : List.of();
        bossBars = bossBars != null ? List.copyOf(bossBars) : List.of();
        crosshair = crosshair != null ? crosshair : CrosshairData.EMPTY;
        messages = messages != null ? messages : MessageOverlayData.EMPTY;
    }

    /**
     * Returns whether the sidebar scoreboard currently has content to display.
     */
    public boolean hasScoreboard() {
        return scoreboard != null && !scoreboard.entries().isEmpty();
    }

    /**
     * Returns the visible entry count of the scoreboard (0 when hidden or null, capped at {@link #MAX_SCOREBOARD_ENTRIES}).
     */
    public int visibleScoreboardRowCount() {
        return scoreboard == null ? 0 : Math.min(MAX_SCOREBOARD_ENTRIES, scoreboard.entries().size());
    }

    /**
     * Returns the visible boss bar count (capped at {@link #MAX_BOSS_BARS}).
     */
    public int visibleBossBarCount() {
        return Math.min(MAX_BOSS_BARS, bossBars.size());
    }

    /**
     * Returns {@code true} when transitioning between {@code this} and {@code other} preserves
     * every cluster's visibility, row count, and offhand placement, enabling a zero-layout visual-only update.
     */
    public boolean isStructurallyCompatible(@Nullable HudState other) {
        if (other == null) {
            return false;
        }
        return telemetry.isVisible() == other.telemetry.isVisible()
            && telemetry.isCoordinatesVisible() == other.telemetry.isCoordinatesVisible()
            && vitals.survivalVisible() == other.vitals.survivalVisible()
            && vitals.visibleRowCount() == other.vitals.visibleRowCount()
            && vitals.hasSaturationBar() == other.vitals.hasSaturationBar()
            && hotbar.visible() == other.hotbar.visible()
            && hotbar.offhandVisible() == other.hotbar.offhandVisible()
            && hotbar.offhandOnRight() == other.hotbar.offhandOnRight()
            && contextualBar.isActive() == other.contextualBar.isActive()
            && statusEffects.size() == other.statusEffects.size()
            && visibleBossBarCount() == other.visibleBossBarCount()
            && visibleScoreboardRowCount() == other.visibleScoreboardRowCount()
            && messages.hasHeldItem() == other.messages.hasHeldItem()
            && messages.hasActionBar() == other.messages.hasActionBar()
            && messages.hasTitle() == other.messages.hasTitle();
    }

    private static float clamp01(float value) {
        return Float.isFinite(value) ? Math.max(0f, Math.min(1f, value)) : 0f;
    }
}
