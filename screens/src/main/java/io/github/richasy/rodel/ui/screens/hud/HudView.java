package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.DynamicLabel;
import io.github.richasy.rodel.ui.core.widget.LocalBlurPanel;
import io.github.richasy.rodel.ui.core.widget.Ui;

import java.util.Objects;

/**
 * Retained Phase-1 Survival HUD view graph engineered for zero-layout visual updates across
 * continuous gameplay ticks.
 */
public final class HudView {
    public static final String ANCHOR_HOTBAR_PREFIX = "hud_hotbar_";
    public static final String ANCHOR_OFFHAND = "hud_offhand";

    public static final int HOTBAR_SLOT_COUNT = 9;
    public static final float HOTBAR_SLOT_SIZE = 44f;
    public static final float HOTBAR_SLOT_GAP = 4f;
    public static final float CORE_WIDTH =
        HOTBAR_SLOT_COUNT * HOTBAR_SLOT_SIZE + (HOTBAR_SLOT_COUNT - 1) * HOTBAR_SLOT_GAP;

    private static final float HOTBAR_PAD_X = HudHotbarNodes.TRAY_PAD_X;
    private static final float HOTBAR_PAD_TOP = HudHotbarNodes.TRAY_PAD_TOP;
    private static final float HOTBAR_PAD_BOTTOM = HudHotbarNodes.TRAY_PAD_BOTTOM + HudHotbarNodes.PLINTH_DEPTH;
    private static final float HOTBAR_PANEL_HEIGHT = HOTBAR_SLOT_SIZE + HOTBAR_PAD_TOP + HOTBAR_PAD_BOTTOM;
    private static final float OFFHAND_PANEL_WIDTH = HOTBAR_SLOT_SIZE + HOTBAR_PAD_X * 2f;
    private static final float OFFHAND_GAP = 15f;

    private final Box root;
    private final HudHotbarNodes.HudBottomAtmosphereNode bottomAtmosphereNode;

    // Top-left telemetry cluster
    private final LocalBlurPanel topLeftTelemetryPanel;
    private final HudOverlayNodes.HudVitalEmblemNode compassEmblemNode;
    private final DynamicLabel coordsLabel;
    private final DynamicLabel biomeLabel;

    // Top-right telemetry cluster
    private final LocalBlurPanel topRightTelemetryPanel;
    private final HudOverlayNodes.HudVitalEmblemNode weatherEmblemNode;
    private final DynamicLabel clockLabel;
    private final DynamicLabel weatherSubtitleLabel;

    // Mid-left status effects
    private final LocalBlurPanel statusEffectsPanel;
    private final HudOverlayNodes.HudStatusEffectsNode statusEffectsNode;

    // Top-center boss bars
    private final LocalBlurPanel bossBarsPanel;
    private final HudOverlayNodes.HudBossBarsNode bossBarsNode;

    // Mid-right scoreboard
    private final LocalBlurPanel scoreboardPanel;
    private final HudOverlayNodes.HudScoreboardNode scoreboardNode;

    // Center crosshair & title overlays
    private final HudOverlayNodes.HudCrosshairNode crosshairNode;
    private final HudOverlayNodes.HudTitleOverlayNode titleOverlayNode;

    // Bottom-center core stack
    private final HudOverlayNodes.HudMessageBannerNode actionBarBanner;
    private final HudOverlayNodes.HudMessageBannerNode heldItemBanner;
    private final HudVitalsNode vitalsNode;
    private final HudContextualBarNode contextualBarNode;
    private final Box hotbarDock;
    private final Box offhandLeftHolder;
    private final Box offhandRightHolder;
    private final HudHotbarNodes.HudHotbarTrayNode offhandTray;
    private final HudHotbarNodes.HudHotbarSelectionNode hotbarSelectionNode;

    private HudState currentState = HudState.EMPTY;
    private HudStrings currentStrings = HudStrings.ENGLISH_DEFAULT;
    private boolean offhandMountedOnRight;

    public HudView() {
        this.root = Ui.box().id("hud-root").fillSize();
        this.bottomAtmosphereNode = new HudHotbarNodes.HudBottomAtmosphereNode()
            .id("hud-bottom-atmosphere")
            .visible(false);

        // 1. Top-left Telemetry (left 24, top 20)
        this.compassEmblemNode = new HudOverlayNodes.HudVitalEmblemNode(
            HudVitalSprite.TELEMETRY_COMPASS,
            26f,
            UiTheme::primary
        ).id("hud-compass-emblem");
        this.coordsLabel = Ui.dynamicLabel("")
            .id("hud-coords-label")
            .sampleText("X -12345  Y 256  Z -12345")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(13f)
            .color(UiTheme::ink)
            .textShadow(true);
        this.biomeLabel = Ui.dynamicLabel("")
            .id("hud-biome-label")
            .sampleText("Windswept Forest")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12.5f)
            .color(UiTheme::muted)
            .textShadow(true);
        this.topLeftTelemetryPanel = Ui.localBlurPanel()
            .id("hud-telemetry-left")
            .absolute()
            .left(24f)
            .top(20f)
            .feather(18f)
            .padding(10f, 8f, 14f, 8f)
            .row()
            .alignItems(FlexAlign.CENTER)
            .gap(10f)
            .minWidth(220f)
            .visible(false)
            .children(
                compassEmblemNode,
                Ui.column().gap(4f).children(
                    coordsLabel,
                    Ui.divider(),
                    Ui.row().alignItems(FlexAlign.CENTER).gap(6f).children(
                        new HudOverlayNodes.HudIconNode(IconId.MOUNTAIN, 13f, UiTheme::muted),
                        biomeLabel
                    )
                )
            );

        // 2. Top-right Telemetry (right 24, top 20)
        this.weatherEmblemNode = new HudOverlayNodes.HudVitalEmblemNode(
            HudVitalSprite.TELEMETRY_SUN,
            26f,
            theme -> theme.hud().vitalAbsorption()
        ).id("hud-weather-emblem");
        this.clockLabel = Ui.dynamicLabel("")
            .id("hud-clock-label")
            .sampleText("12:00 PM")
            .fontRole(FontRole.UI_SEMIBOLD)
            .fontSize(15f)
            .color(UiTheme::ink)
            .align(DrawCommand.TextAlign.RIGHT)
            .textShadow(true);
        this.weatherSubtitleLabel = Ui.dynamicLabel("")
            .id("hud-weather-subtitle")
            .sampleText("Storm \u00b7 Day 999")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12f)
            .color(UiTheme::muted)
            .align(DrawCommand.TextAlign.RIGHT)
            .textShadow(true);
        this.topRightTelemetryPanel = Ui.localBlurPanel()
            .id("hud-telemetry-right")
            .absolute()
            .right(24f)
            .top(20f)
            .feather(18f)
            .padding(14f, 8f, 10f, 8f)
            .row()
            .alignItems(FlexAlign.CENTER)
            .gap(10f)
            .minWidth(152f)
            .visible(false)
            .children(
                Ui.column().gap(3f).alignItems(FlexAlign.END).children(
                    clockLabel,
                    weatherSubtitleLabel
                ),
                weatherEmblemNode
            );

        // 3. Mid-left Active Status Effects (left 24, top 132)
        this.statusEffectsNode = new HudOverlayNodes.HudStatusEffectsNode().id("hud-status-effects-list");
        this.statusEffectsPanel = Ui.localBlurPanel()
            .id("hud-status-effects")
            .absolute()
            .left(24f)
            .top(132f)
            .feather(16f)
            .padding(10f, 8f, 12f, 8f)
            .visible(false)
            .children(statusEffectsNode);

        // 4. Top-center Boss Bars (top 18, centered, 420w)
        this.bossBarsNode = new HudOverlayNodes.HudBossBarsNode().id("hud-boss-bars-list");
        this.bossBarsPanel = Ui.localBlurPanel()
            .id("hud-boss-bars")
            .feather(16f)
            .padding(14f, 9f, 14f, 10f)
            .visible(false)
            .children(bossBarsNode);
        Box bossWrapper = Ui.box()
            .id("hud-boss-wrapper")
            .absolute()
            .left(0f)
            .right(0f)
            .top(18f)
            .column()
            .alignItems(FlexAlign.CENTER)
            .children(bossBarsPanel);

        // 5. Mid-right Scoreboard (right 24, vertically centered)
        this.scoreboardNode = new HudOverlayNodes.HudScoreboardNode().id("hud-scoreboard-content");
        this.scoreboardPanel = Ui.localBlurPanel()
            .id("hud-scoreboard")
            .feather(18f)
            .padding(12f, 10f, 12f, 10f)
            .visible(false)
            .children(scoreboardNode);
        Box scoreboardWrapper = Ui.box()
            .id("hud-scoreboard-wrapper")
            .absolute()
            .top(0f)
            .bottom(0f)
            .right(24f)
            .column()
            .justifyContent(Justify.CENTER)
            .alignItems(FlexAlign.END)
            .children(scoreboardPanel);

        // 6. Bottom-center core stack (bottom 18)
        this.actionBarBanner = new HudOverlayNodes.HudMessageBannerNode(FontRole.UI_SEMIBOLD, 13f, 14f)
            .id("hud-action-bar")
            .visible(false);
        this.heldItemBanner = new HudOverlayNodes.HudMessageBannerNode(FontRole.UI_SEMIBOLD, 13.5f, 14f)
            .id("hud-held-item-name")
            .visible(false);
        this.vitalsNode = new HudVitalsNode()
            .id("hud-vitals")
            .margin(0f, 4f, 0f, 0f)
            .visible(false);
        this.contextualBarNode = new HudContextualBarNode()
            .id("hud-contextual-bar")
            .visible(false);

        Box hotbarSlotsRow = Ui.row()
            .id("hud-hotbar-slots")
            .size(CORE_WIDTH, HOTBAR_SLOT_SIZE)
            .gap(HOTBAR_SLOT_GAP)
            .alignItems(FlexAlign.CENTER);
        for (int i = 0; i < HOTBAR_SLOT_COUNT; i++) {
            String anchorId = hotbarAnchorId(i);
            hotbarSlotsRow.add(new HudHotbarNodes.HudSlotNode(anchorId).id(anchorId));
        }
        this.hotbarSelectionNode = new HudHotbarNodes.HudHotbarSelectionNode().id("hud-hotbar-selection");
        hotbarSlotsRow.add(hotbarSelectionNode);

        HudHotbarNodes.HudHotbarTrayNode hotbarTray = new HudHotbarNodes.HudHotbarTrayNode(HOTBAR_SLOT_COUNT)
            .id("hud-hotbar-panel")
            .children(hotbarSlotsRow);

        HudHotbarNodes.HudSlotNode offhandSlot = new HudHotbarNodes.HudSlotNode(ANCHOR_OFFHAND);
        offhandSlot.id(ANCHOR_OFFHAND);
        this.offhandTray = new HudHotbarNodes.HudHotbarTrayNode(1)
            .id("hud-offhand-panel")
            .visible(false)
            .children(offhandSlot);

        this.offhandLeftHolder = Ui.box()
            .id("hud-offhand-left")
            .size(OFFHAND_PANEL_WIDTH, HOTBAR_PANEL_HEIGHT)
            .shrink(0f)
            .children(offhandTray);
        this.offhandRightHolder = Ui.box()
            .id("hud-offhand-right")
            .size(OFFHAND_PANEL_WIDTH, HOTBAR_PANEL_HEIGHT)
            .shrink(0f);

        this.hotbarDock = Ui.row()
            .id("hud-hotbar-dock")
            .alignItems(FlexAlign.CENTER)
            .margin(0f, 4f, 0f, 0f)
            .gap(OFFHAND_GAP)
            .visible(false)
            .children(offhandLeftHolder, hotbarTray, offhandRightHolder);

        Box bottomWrapper = Ui.box()
            .id("hud-bottom-wrapper")
            .absolute()
            .left(0f)
            .right(0f)
            .bottom(12f)
            .column()
            .alignItems(FlexAlign.CENTER)
            .gap(4f)
            .children(
                actionBarBanner,
                heldItemBanner,
                vitalsNode,
                contextualBarNode,
                hotbarDock
            );

        // 7. Center Crosshair & Title overlays
        this.crosshairNode = new HudOverlayNodes.HudCrosshairNode().id("hud-crosshair");
        this.titleOverlayNode = new HudOverlayNodes.HudTitleOverlayNode()
            .id("hud-title-overlay")
            .visible(false);

        this.root.children(
            bottomAtmosphereNode,
            topLeftTelemetryPanel,
            topRightTelemetryPanel,
            statusEffectsPanel,
            bossWrapper,
            scoreboardWrapper,
            bottomWrapper,
            crosshairNode,
            titleOverlayNode
        );
    }

    /**
     * Returns the canonical hotbar slot anchor identifier for {@code slotIndex} ({@code 0..8}).
     */
    public static String hotbarAnchorId(int slotIndex) {
        return ANCHOR_HOTBAR_PREFIX + slotIndex;
    }

    /**
     * Returns the retained root container node of this HUD.
     */
    public Box root() {
        return root;
    }

    /**
     * Returns the most recently applied HUD state snapshot.
     */
    public HudState state() {
        return currentState;
    }

    /**
     * Returns the most recently applied HUD localized string table.
     */
    public HudStrings strings() {
        return currentStrings;
    }

    /**
     * Updates the retained HUD with {@code nextState} using the previously supplied {@link HudStrings}.
     *
     * @return {@code true} if structural layout changed, {@code false} for visual-only updates
     */
    public boolean update(HudState nextState) {
        return update(nextState, currentStrings);
    }

    /**
     * Applies a new HUD snapshot and localized label table. When {@code nextState} is structurally
     * compatible with the previous snapshot, only visual dirty flags are touched (0 Taffy layouts).
     *
     * @return {@code true} if structural layout changed (and {@code markLayoutDirty()} was triggered),
     *     or {@code false} if only visual content changed
     */
    public boolean update(HudState nextState, HudStrings strings) {
        HudState resolvedState = Objects.requireNonNull(nextState, "nextState");
        HudStrings resolvedStrings = strings != null ? strings : HudStrings.ENGLISH_DEFAULT;
        boolean structural = !currentState.isStructurallyCompatible(resolvedState);

        // 1. Telemetry
        HudState.TelemetryData telemetry = resolvedState.telemetry();
        boolean telemetryVisible = telemetry.isVisible();
        topLeftTelemetryPanel.visible(telemetryVisible);
        topRightTelemetryPanel.visible(telemetryVisible);
        if (telemetryVisible) {
            boolean use3d = resolvedState.vitals().vitals3dEnabled();
            compassEmblemNode.update(HudVitalSprite.TELEMETRY_COMPASS, use3d);
            coordsLabel.setDynamicText(
                "X " + telemetry.blockX() + "  Y " + telemetry.blockY() + "  Z " + telemetry.blockZ()
            );
            biomeLabel.setDynamicText(telemetry.biomeName());
            weatherEmblemNode.update(resolveWeatherSprite(telemetry.weather()), use3d);
            clockLabel.setDynamicText(telemetry.clockText());
            weatherSubtitleLabel.setDynamicText(
                resolvedStrings.formatWeather(telemetry.weather())
                    + " \u00b7 "
                    + resolvedStrings.formatDay(telemetry.dayNumber())
            );
        }

        // 2. Status effects
        boolean hasStatusEffects = !resolvedState.statusEffects().isEmpty();
        statusEffectsNode.updateEntries(resolvedState.statusEffects(), resolvedStrings);
        statusEffectsPanel.visible(hasStatusEffects);

        // 3. Boss bars
        boolean hasBossBars = resolvedState.visibleBossBarCount() > 0;
        bossBarsNode.updateBars(resolvedState.bossBars());
        bossBarsPanel.visible(hasBossBars);

        // 4. Scoreboard
        boolean hasScoreboard = resolvedState.hasScoreboard();
        scoreboardNode.updateScoreboard(resolvedState.scoreboard());
        scoreboardPanel.visible(hasScoreboard);

        // 5. Bottom-center messages
        HudState.MessageOverlayData messages = resolvedState.messages();
        boolean hasActionBar = messages.hasActionBar();
        actionBarBanner.visible(hasActionBar);
        actionBarBanner.updateMessage(messages.actionBarText(), messages.actionBarOpacity());

        boolean hasHeldItem = messages.hasHeldItem();
        heldItemBanner.visible(hasHeldItem);
        heldItemBanner.updateMessage(messages.heldItemName(), messages.heldItemOpacity());

        // 6. Vitals
        HudState.VitalsData vitals = resolvedState.vitals();
        vitalsNode.updateData(vitals);
        vitalsNode.visible(vitals.survivalVisible());

        // 7. Contextual bar
        HudState.ContextualBarData contextual = resolvedState.contextualBar();
        contextualBarNode.visible(contextual.isActive());
        contextualBarNode.updateData(contextual);

        // 8. Hotbar & Offhand
        HudState.HotbarData hotbar = resolvedState.hotbar();
        bottomAtmosphereNode.visible(hotbar.visible());
        hotbarDock.visible(hotbar.visible());
        if (hotbar.offhandOnRight() != offhandMountedOnRight) {
            if (hotbar.offhandOnRight()) {
                offhandRightHolder.add(offhandTray);
            } else {
                offhandLeftHolder.add(offhandTray);
            }
            offhandMountedOnRight = hotbar.offhandOnRight();
        }
        offhandTray.visible(hotbar.visible() && hotbar.offhandVisible());
        if (hotbar.visible()) {
            hotbarSelectionNode.updateSelection(hotbar.selectedSlot(), hotbar.selectionVisualSlot());
        } else {
            hotbarSelectionNode.reset();
        }

        // 9. Crosshair & Title overlay
        crosshairNode.updateData(resolvedState.crosshair());
        boolean hasTitle = messages.hasTitle();
        titleOverlayNode.visible(hasTitle);
        titleOverlayNode.updateTitle(messages.titleText(), messages.subtitleText(), messages.titleOpacity());

        this.currentState = resolvedState;
        this.currentStrings = resolvedStrings;
        return structural;
    }

    private static HudVitalSprite resolveWeatherSprite(HudState.WeatherKind weather) {
        return switch (weather) {
            case CLEAR -> HudVitalSprite.TELEMETRY_SUN;
            case RAIN -> HudVitalSprite.TELEMETRY_RAIN;
            case THUNDER -> HudVitalSprite.TELEMETRY_STORM;
        };
    }
}
