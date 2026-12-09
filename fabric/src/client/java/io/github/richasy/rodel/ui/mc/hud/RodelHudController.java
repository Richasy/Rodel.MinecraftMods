package io.github.richasy.rodel.ui.mc.hud;

import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.api.PublishedHudFrame;
import io.github.richasy.rodel.ui.mc.api.RodelContainerScreenMarker;
import io.github.richasy.rodel.ui.mc.api.RodelHudHost;
import io.github.richasy.rodel.ui.mc.api.RodelScreen;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import io.github.richasy.rodel.ui.mc.compat.jei.RodelRecipeStudioScreen;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.mixin.BossHealthOverlayAccessor;
import io.github.richasy.rodel.ui.mc.mixin.HudAccessor;
import io.github.richasy.rodel.ui.screens.hud.HudState;
import io.github.richasy.rodel.ui.screens.hud.HudStrings;
import io.github.richasy.rodel.ui.screens.hud.HudView;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.TeamColor;
import net.minecraft.world.waypoints.TrackedWaypoint;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Live Minecraft 26.3 gameplay controller for Rodel's redesigned Survival HUD.
 *
 * <p>Projects live player, world, telemetry, status effect, boss bar, scoreboard, crosshair, and
 * message state into {@link HudState}, classifies dirty cadence (zero-layout visual updates vs
 * immediate interactive updates vs structural updates), and drives the two-hook rendering pipeline:
 * <ol>
 *   <li>{@link #renderBackdropBlur} attached BEFORE {@code VanillaHudElements.MISC_OVERLAYS} so
 *       vanilla corner vignette applies uniformly across both the 3D world and localized blur pads.</li>
 *   <li>{@link #renderForegroundAndItems} attached AFTER {@code VanillaHudElements.HOTBAR} to draw
 *       the cached premultiplied-alpha foreground followed by Stratum 3 native 3D {@link ItemStack}s
 *       and Stratum 4 crisp over-item decorations.</li>
 * </ol>
 */
public final class RodelHudController {
    private static final int EXPERIENCE_BAR_DISPLAY_TICKS = 100;
    private static final float WAYPOINT_HALF_FOV_DEG = 61f;
    private static final List<String> THIRD_PARTY_MINIMAP_MOD_IDS = List.of(
        "xaerominimap",
        "xaerominimapfair",
        "journeymap",
        "voxelmap",
        "ftbchunks"
    );
    private static final Comparator<PlayerScoreEntry> SCORE_DISPLAY_ORDER = Comparator
        .comparingInt(PlayerScoreEntry::value)
        .reversed()
        .thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER);

    private static final RodelHudController INSTANCE = new RodelHudController();

    private final RodelHudHost host = new RodelHudHost("ingame_hud");
    private final HudView hudView = new HudView();

    private PublishedHudFrame currentFrame = PublishedHudFrame.EMPTY;
    private HudState lastState = HudState.EMPTY;
    private HudStrings lastStrings = HudStrings.ENGLISH_DEFAULT;
    private boolean mounted;
    private boolean hasStateSnapshot;

    // Self-maintained hurt blink & flash tracker (vanilla extractPlayerHealth is bypassed when active).
    private int lastTrackedHealth = -1;
    private int displayHealth = -1;
    private long lastHealthChangeMs;
    private long healthBlinkUntilTick;

    // Cached telemetry values to avoid unnecessary per-frame string allocation.
    private @Nullable BlockPos lastBiomePos;
    private String cachedBiomeName = "";
    private int lastClockMinuteKey = Integer.MIN_VALUE;
    private String cachedClockText = "06:00";
    private boolean minimapProbeInitialized;
    private boolean thirdPartyMinimapLoaded;

    private RodelHudController() {}

    public static RodelHudController get() {
        return INSTANCE;
    }

    public RodelHudHost host() {
        return host;
    }

    public HudView hudView() {
        return hudView;
    }

    public PublishedHudFrame currentFrame() {
        return currentFrame;
    }

    /**
     * Returns the estimated logical vertical clearance occupied by the active bottom-center HUD
     * stack (hotbar, contextual bar, vitals, held-item label, and action bar), or {@code 0f} when
     * the Rodel HUD is not active.
     */
    public float activeBottomCenterStackHeightLogical() {
        if (!hasStateSnapshot || !isEnabled()) {
            return 0f;
        }
        return HudView.estimateBottomCenterStackHeightLogical(lastState);
    }

    public boolean isEnabled() {
        return RodelUiConfig.get().ingameHudEnabled();
    }

    /**
     * Returns whether a specific vanilla HUD element should be suppressed in favor of Rodel HUD.
     */
    public boolean shouldSuppressVanilla(Identifier vanillaElementId) {
        if (!isEnabled()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.level == null) {
            return false;
        }
        return true;
    }

    /**
     * Phase 1 hook attached BEFORE {@code VanillaHudElements.MISC_OVERLAYS}.
     * Synchronizes {@link HudState}, conditionally updates the cached foreground texture, and emits
     * real-time localized progressive blur pads underneath Minecraft's vignette.
     */
    public void renderBackdropBlur(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (!shouldRenderActiveHud(mc)) {
            currentFrame = PublishedHudFrame.EMPTY;
            RodelUiExtensions.publishRodelHudState(false, 0);
            return;
        }

        ensureMounted();
        DeltaTracker deltaTracker = graphics.deltaTracker();
        float partialTick = deltaTracker != null ? deltaTracker.getGameTimeDeltaPartialTick(false) : 0f;
        HudStrings strings = buildLocalizedStrings();
        HudState nextState = captureHudState(mc, partialTick);
        int bossBarHeightGuiPx = computeActiveBossBarHeightGuiPx(nextState);
        RodelUiExtensions.publishRodelHudState(true, bossBarHeightGuiPx);
        if (bossBarHeightGuiPx > 0) {
            JadeHudCompat.reportTopCenterReservation(bossBarHeightGuiPx + 4);
        }

        boolean structural = hudView.update(nextState, strings);
        if (!hasStateSnapshot || structural) {
            host.markStructuralDirty();
        } else if (isInteractiveImmediateChange(lastState, nextState)) {
            host.markImmediateDirty();
        } else if (!nextState.equals(lastState) || !strings.equals(lastStrings)) {
            host.markVisualDirty();
        }
        lastState = nextState;
        lastStrings = strings;
        hasStateSnapshot = true;

        currentFrame = host.prepareAndEmitBackdropBlur(mc, graphics);
    }

    /**
     * Phase 2 hook attached AFTER {@code VanillaHudElements.HOTBAR}.
     * Blits the cached premultiplied-alpha HUD foreground and draws Stratum 3 native 3D hotbar
     * items plus Stratum 4 crisp stack counts, durability bars, and cooldown wipes.
     */
    public void renderForegroundAndItems(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (!shouldRenderActiveHud(mc)) {
            return;
        }
        PublishedHudFrame frame = currentFrame;
        if (frame == null || !frame.hasForeground()) {
            return;
        }

        host.emitForeground(graphics, frame, 1.0f);

        Player cameraPlayer = resolveCameraPlayer(mc);
        if (cameraPlayer != null && lastState.hotbar().visible()) {
            DeltaTracker deltaTracker = graphics.deltaTracker();
            float partialTick = deltaTracker != null ? deltaTracker.getGameTimeDeltaPartialTick(false) : 0f;
            ThemeMode mode = host.uiRoot().theme() != null ? host.uiRoot().theme().mode() : ThemeMode.DARK;
            graphics.nextStratum();
            HudHotbarItemOverlay.render(
                mc,
                graphics,
                frame,
                cameraPlayer,
                partialTick,
                mode,
                HudView.ANCHOR_HOTBAR_PREFIX,
                HudView.ANCHOR_OFFHAND
            );
        }
    }

    /**
     * Computes left-side status bar height in vanilla GUI pixels for {@code HudStatusBarHeightRegistry}
     * compatibility with third-party Fabric HUD mods.
     */
    public int leftStatusBarHeightGuiPx(Player player) {
        if (!isEnabled() || player == null) {
            return 0;
        }
        HudState.VitalsData vitals = lastState.vitals();
        if (!vitals.survivalVisible()) {
            return 0;
        }
        int rows = vitals.leftRowCount();
        if (rows <= 0) {
            return 0;
        }
        float satExtra = vitals.hasSaturationBar() ? 7f : 0f;
        int rodelHeight = Math.round((rows * 20f + Math.max(0, rows - 1) * 2f + satExtra + 6f) * RodelHudHost.DESIGN_SCALE);
        int vanillaApprox = rows * 10;
        return Math.max(0, rodelHeight - vanillaApprox);
    }

    /**
     * Computes right-side status bar height in vanilla GUI pixels for {@code HudStatusBarHeightRegistry}
     * compatibility with third-party Fabric HUD mods.
     */
    public int rightStatusBarHeightGuiPx(Player player) {
        if (!isEnabled() || player == null) {
            return 0;
        }
        HudState.VitalsData vitals = lastState.vitals();
        if (!vitals.survivalVisible()) {
            return 0;
        }
        int rows = vitals.rightRowCount();
        if (rows <= 0) {
            return 0;
        }
        float satExtra = vitals.hasSaturationBar() ? 7f : 0f;
        int rodelHeight = Math.round((rows * 20f + Math.max(0, rows - 1) * 2f + satExtra + 6f) * RodelHudHost.DESIGN_SCALE);
        int vanillaApprox = rows * 10;
        return Math.max(0, rodelHeight - vanillaApprox);
    }

    /**
     * Resets transient world HUD state cleanly when disconnecting from a world/server.
     */
    public void onDisconnect() {
        currentFrame = PublishedHudFrame.EMPTY;
        RodelUiExtensions.publishRodelHudState(false, 0);
        lastState = HudState.EMPTY;
        hasStateSnapshot = false;
        lastTrackedHealth = -1;
        displayHealth = -1;
        lastHealthChangeMs = 0L;
        healthBlinkUntilTick = 0L;
        lastBiomePos = null;
        cachedBiomeName = "";
        lastClockMinuteKey = Integer.MIN_VALUE;
        hudView.update(HudState.EMPTY, lastStrings);
        if (mounted) {
            host.setRoot(hudView.root());
        }
    }

    private void ensureMounted() {
        if (!mounted) {
            host.setRoot(hudView.root());
            mounted = true;
        }
    }

    private boolean shouldRenderActiveHud(@Nullable Minecraft mc) {
        if (!isEnabled() || mc == null || mc.player == null || mc.level == null) {
            return false;
        }
        if (mc.gui == null || mc.gui.hud == null || mc.gui.hud.isHidden()) {
            return false;
        }
        if (mc.player.isScoping()) {
            return false;
        }
        Screen screen = mc.gui.screen();
        if (screen instanceof PauseScreen
            || screen instanceof RodelScreen
            || screen instanceof RodelContainerScreenMarker
            || screen instanceof RodelRecipeStudioScreen
        ) {
            return false;
        }
        return true;
    }

    private static boolean isInteractiveImmediateChange(HudState prev, HudState next) {
        return prev.hotbar().selectedSlot() != next.hotbar().selectedSlot()
            || prev.vitals().hurtBlink() != next.vitals().hurtBlink()
            || prev.vitals().health() != next.vitals().health()
            || prev.vitals().absorption() != next.vitals().absorption()
            || prev.vitals().armor() != next.vitals().armor()
            || prev.vitals().food() != next.vitals().food()
            || prev.vitals().showSaturation() != next.vitals().showSaturation()
            || Math.abs(prev.vitals().saturation() - next.vitals().saturation()) > 0.04f
            || prev.vitals().previewFood() != next.vitals().previewFood()
            || Math.abs(prev.vitals().previewSaturation() - next.vitals().previewSaturation()) > 0.04f
            || prev.vitals().vitals3dEnabled() != next.vitals().vitals3dEnabled()
            || prev.crosshair().visible() != next.crosshair().visible()
            || prev.crosshair().showAttackBar() != next.crosshair().showAttackBar()
            || prev.crosshair().targetReadyIndicator() != next.crosshair().targetReadyIndicator()
            || !prev.messages().heldItemName().equals(next.messages().heldItemName())
            || !prev.messages().actionBarText().equals(next.messages().actionBarText())
            || !prev.messages().titleText().equals(next.messages().titleText())
            || !prev.messages().subtitleText().equals(next.messages().subtitleText());
    }

    private HudStrings buildLocalizedStrings() {
        Language lang = Language.getInstance();
        return new HudStrings(
            lang.getOrDefault("rodel_ui.hud.weather.clear", "Clear"),
            lang.getOrDefault("rodel_ui.hud.weather.rain", "Rain"),
            lang.getOrDefault("rodel_ui.hud.weather.storm", "Storm"),
            lang.getOrDefault("rodel_ui.hud.day", "Day %s"),
            "\u221e"
        );
    }

    private HudState captureHudState(Minecraft mc, float partialTick) {
        LocalPlayer localPlayer = mc.player;
        ClientLevel level = mc.level;
        Player player = resolveCameraPlayer(mc);
        if (localPlayer == null || level == null || player == null) {
            return HudState.EMPTY;
        }

        int guiTicks = mc.gui.hud.getGuiTicks();
        boolean fullDebugOpen = mc.debugEntries != null && mc.debugEntries.isOverlayVisible();
        boolean debugCrosshair = fullDebugOpen
            || (mc.debugEntries != null
                && mc.debugEntries.isCurrentlyEnabled(DebugScreenEntries.THREE_DIMENSIONAL_CROSSHAIR));
        boolean spectator = mc.gameMode != null && mc.gameMode.isSpectator();

        HudState.TelemetryData telemetry = captureTelemetry(mc, player, level, fullDebugOpen);
        HudState.VitalsData vitals = captureVitals(mc, player, level, guiTicks, partialTick, spectator);
        HudState.HotbarData hotbar = captureHotbar(player, spectator);
        HudState.ContextualBarData contextualBar = captureContextualBar(mc, localPlayer, level, guiTicks, partialTick, spectator);
        // User-confirmed Option A: temporarily hide Boss Bars & Scoreboard while full F3 is open
        // so right-column F3 cards and top-center hotkey strip never collide with survival chrome.
        List<HudState.StatusEffectEntry> statusEffects = fullDebugOpen ? List.of() : captureStatusEffects(localPlayer);
        List<HudState.BossBarEntry> bossBars = fullDebugOpen ? List.of() : captureBossBars(mc);
        HudState.ScoreboardData scoreboard = fullDebugOpen ? null : captureScoreboard(level, localPlayer);
        HudState.CrosshairData crosshair = captureCrosshair(mc, localPlayer, debugCrosshair, spectator);
        HudState.MessageOverlayData messages = captureMessages(mc, partialTick, spectator);

        return new HudState(
            telemetry,
            vitals,
            hotbar,
            contextualBar,
            statusEffects,
            bossBars,
            scoreboard,
            crosshair,
            messages
        );
    }

    private HudState.TelemetryData captureTelemetry(
        Minecraft mc,
        Player player,
        ClientLevel level,
        boolean debugOpen
    ) {
        boolean enabled = RodelUiConfig.get().hudTelemetryEnabled();
        if (!enabled || debugOpen) {
            return new HudState.TelemetryData(
                enabled,
                debugOpen,
                0,
                0,
                0,
                "",
                "",
                HudState.WeatherKind.CLEAR,
                0L
            );
        }

        boolean showCoordinates = !isExternalMinimapActive(mc);
        int blockX = 0;
        int blockY = 0;
        int blockZ = 0;
        String biomeName = "";
        if (showCoordinates) {
            BlockPos pos = player.blockPosition();
            blockX = pos.getX();
            blockY = pos.getY();
            blockZ = pos.getZ();
            if (!pos.equals(lastBiomePos)) {
                lastBiomePos = pos.immutable();
                cachedBiomeName = resolveBiomeDisplayName(level, pos);
            }
            biomeName = cachedBiomeName;
        }

        long worldTicks = level.getOverworldClockTime();
        long dayNumber = Math.max(1L, (worldTicks / 24000L) + 1L);
        float rawDayProgress = Math.floorMod(worldTicks, 24000L) / 24000f;
        float dayProgress = Math.round(rawDayProgress * 96f) / 96f;
        long timeOfDay = Math.floorMod(worldTicks + 6000L, 24000L);
        int hour = (int) (timeOfDay / 1000L);
        int minute = (int) ((timeOfDay % 1000L) * 60L / 1000L);
        int minuteKey = hour * 60 + minute;
        if (minuteKey != lastClockMinuteKey) {
            lastClockMinuteKey = minuteKey;
            cachedClockText = String.format(Locale.ROOT, "%02d:%02d", hour, minute);
        }

        HudState.WeatherKind weather;
        if (level.isThundering()) {
            weather = HudState.WeatherKind.THUNDER;
        } else if (level.isRaining()) {
            weather = HudState.WeatherKind.RAIN;
        } else {
            weather = HudState.WeatherKind.CLEAR;
        }

        return new HudState.TelemetryData(
            true,
            false,
            blockX,
            blockY,
            blockZ,
            biomeName,
            cachedClockText,
            weather,
            dayNumber,
            dayProgress,
            showCoordinates
        );
    }

    private static int computeActiveBossBarHeightGuiPx(HudState state) {
        int count = state.visibleBossBarCount();
        if (count <= 0) {
            return 0;
        }
        float bottomLogical = 16f + count * 38f + Math.max(0, count - 1) * 10f;
        return Math.round(bottomLogical * RodelHudHost.DESIGN_SCALE);
    }

    /**
     * Detects when a Rodel-integrated minimap (registered via {@link RodelUiExtensions.HudZone#TOP_RIGHT_MINIMAP})
     * or a third-party minimap mod is active so the top-left coordinates/biome card yields cleanly.
     */
    private boolean isExternalMinimapActive(Minecraft mc) {
        if (RodelUiExtensions.hasActiveHudReservation(RodelUiExtensions.HudZone.TOP_RIGHT_MINIMAP, mc)) {
            return true;
        }
        if (!minimapProbeInitialized) {
            minimapProbeInitialized = true;
            FabricLoader loader = FabricLoader.getInstance();
            for (String modId : THIRD_PARTY_MINIMAP_MOD_IDS) {
                if (loader.isModLoaded(modId)) {
                    thirdPartyMinimapLoaded = true;
                    break;
                }
            }
        }
        return thirdPartyMinimapLoaded;
    }

    private static String resolveBiomeDisplayName(ClientLevel level, BlockPos pos) {
        Holder<Biome> holder = level.getBiome(pos);
        return holder.unwrapKey()
            .map(key -> {
                String translationKey = Util.makeDescriptionId("biome", key.identifier());
                if (Language.getInstance().has(translationKey)) {
                    return I18n.get(translationKey);
                }
                return humanizePath(key.identifier().getPath());
            })
            .orElse("");
    }

    private static String humanizePath(String path) {
        if (path == null || path.isBlank()) {
            return "";
        }
        String[] parts = path.split("_");
        StringBuilder sb = new StringBuilder(path.length());
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                sb.append(part.substring(1));
            }
        }
        return sb.toString();
    }

    private HudState.VitalsData captureVitals(
        Minecraft mc,
        Player player,
        ClientLevel level,
        int guiTicks,
        float partialTick,
        boolean spectator
    ) {
        boolean survivalVisible = !spectator && mc.gameMode != null && mc.gameMode.canHurtPlayer();
        boolean vitals3d = RodelUiConfig.get().hudVitals3dEnabled();
        if (!survivalVisible) {
            return new HudState.VitalsData(
                false,
                vitals3d,
                0,
                0,
                20,
                0,
                HudState.HeartStyle.NORMAL,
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
                false
            );
        }

        int health = Mth.ceil(player.getHealth());
        int maxHealth = Math.max(2, Mth.ceil(player.getMaxHealth()));
        int absorption = Mth.ceil(player.getAbsorptionAmount());

        long nowMs = Util.getMillis();
        if (lastTrackedHealth < 0) {
            lastTrackedHealth = health;
            displayHealth = health;
            lastHealthChangeMs = nowMs;
        } else if (health < lastTrackedHealth && player.getInvulnerableTime() > 0) {
            lastHealthChangeMs = nowMs;
            healthBlinkUntilTick = guiTicks + 20L;
        } else if (health > lastTrackedHealth && player.getInvulnerableTime() > 0) {
            lastHealthChangeMs = nowMs;
            healthBlinkUntilTick = guiTicks + 10L;
        }
        if (nowMs - lastHealthChangeMs > 1000L) {
            displayHealth = health;
            lastHealthChangeMs = nowMs;
        }
        lastTrackedHealth = health;

        boolean hurtBlink = healthBlinkUntilTick > guiTicks && ((healthBlinkUntilTick - guiTicks) / 3L) % 2L == 1L;
        boolean lowHealthPulse = (health + absorption) <= 4;
        float pulsePhase = lowHealthPulse ? ((guiTicks + partialTick) * 0.48f) : 0f;

        HudState.HeartStyle heartStyle;
        if (player.hasEffect(MobEffects.POISON)) {
            heartStyle = HudState.HeartStyle.POISON;
        } else if (player.hasEffect(MobEffects.WITHER)) {
            heartStyle = HudState.HeartStyle.WITHER;
        } else if (player.isFullyFrozen()) {
            heartStyle = HudState.HeartStyle.FROZEN;
        } else if (level.getLevelData().isHardcore()) {
            heartStyle = HudState.HeartStyle.HARDCORE;
        } else {
            heartStyle = HudState.HeartStyle.NORMAL;
        }

        int armor = player.getArmorValue();
        LivingEntity mount = resolveVehicleWithHealth(player);
        boolean showMount = mount != null;
        int mountHealth = showMount ? Mth.ceil(mount.getHealth()) : 0;
        int mountMaxHealth = showMount ? Mth.ceil(mount.getMaxHealth()) : 0;
        int food = showMount ? -1 : player.getFoodData().getFoodLevel();
        boolean hungerEffect = !showMount && player.hasEffect(MobEffects.HUNGER);
        boolean showSaturation = !showMount && RodelUiConfig.get().hudSaturationEnabled();
        float rawSat = showSaturation ? player.getFoodData().getSaturationLevel() : 0f;
        float saturation = showSaturation ? Math.round(Math.max(0f, Math.min(20f, rawSat)) * 20f) / 20f : 0f;
        int previewFood = Math.max(0, food);
        float previewSaturation = saturation;
        float foodPreviewPulse = 0f;
        if (showSaturation && food >= 0) {
            FoodProperties heldFood = resolveHeldFood(player);
            if (heldFood != null && (food < 20 || heldFood.canAlwaysEat())) {
                int candidateFood = Math.min(20, food + Math.max(0, heldFood.nutrition()));
                float candidateSat = Math.min(
                    (float) candidateFood,
                    saturation + Math.max(0f, heldFood.saturation())
                );
                previewFood = Math.max(food, candidateFood);
                previewSaturation = Math.max(saturation, Math.round(candidateSat * 20f) / 20f);
                if (previewFood > food || previewSaturation > saturation + 0.05f) {
                    double phase = (guiTicks + partialTick) * 0.22;
                    float rawPulse = (float) (0.5 + 0.5 * Math.sin(phase));
                    foodPreviewPulse = Math.round(rawPulse * 24f) / 24f;
                }
            }
        }

        int maxAir = Math.max(1, player.getMaxAirSupply());
        int air = Math.min(player.getAirSupply(), maxAir);
        @SuppressWarnings("deprecation")
        boolean showAir = player.isEyeInFluid(FluidTags.WATER) || air < maxAir;

        return new HudState.VitalsData(
            true,
            vitals3d,
            health,
            Math.max(health, displayHealth),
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
            showSaturation,
            saturation,
            previewFood,
            previewSaturation,
            foodPreviewPulse
        );
    }

    private static @Nullable FoodProperties resolveHeldFood(Player player) {
        FoodProperties main = foodOf(player.getMainHandItem());
        if (main != null) {
            return main;
        }
        return foodOf(player.getOffhandItem());
    }

    private static @Nullable FoodProperties foodOf(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        FoodProperties props = stack.get(DataComponents.FOOD);
        if (props == null || (props.nutrition() <= 0 && props.saturation() <= 0f)) {
            return null;
        }
        return props;
    }

    private static @Nullable LivingEntity resolveVehicleWithHealth(Player player) {
        Entity vehicle = player.getVehicle();
        if (vehicle instanceof LivingEntity living && living.showVehicleHealth()) {
            return living;
        }
        return null;
    }

    private static HudState.HotbarData captureHotbar(Player player, boolean spectator) {
        if (spectator) {
            return HudState.HotbarData.EMPTY;
        }
        int selectedSlot = player.getInventory().getSelectedSlot();
        boolean offhandVisible = !player.getOffhandItem().isEmpty();
        boolean offhandOnRight = player.getMainArm() == HumanoidArm.LEFT;
        return new HudState.HotbarData(true, selectedSlot, offhandVisible, offhandOnRight, selectedSlot);
    }

    private HudState.ContextualBarData captureContextualBar(
        Minecraft mc,
        LocalPlayer player,
        ClientLevel level,
        int guiTicks,
        float partialTick,
        boolean spectator
    ) {
        if (spectator) {
            return HudState.ContextualBarData.EMPTY;
        }

        if (player.jumpableVehicle() != null
            && (mc.options.keyJump.isDown() || player.getJumpRidingScale() > 0f)
        ) {
            return new HudState.ContextualBarData(
                HudState.ContextualBarMode.JUMP,
                player.getJumpRidingScale(),
                0,
                false,
                List.of()
            );
        }

        ClientPacketListener connection = mc.getConnection();
        boolean xpRecentlyGained = player.experienceDisplayStartTick > 0
            && (guiTicks - player.experienceDisplayStartTick) < EXPERIENCE_BAR_DISPLAY_TICKS;
        if (connection != null
            && connection.getWaypointManager() != null
            && connection.getWaypointManager().hasWaypoints()
            && !xpRecentlyGained
        ) {
            List<HudState.LocatorMarker> markers = captureLocatorMarkers(mc, player, level, connection, partialTick);
            return new HudState.ContextualBarData(
                HudState.ContextualBarMode.LOCATOR,
                0f,
                player.experienceLevel,
                false,
                markers
            );
        }

        if (mc.gameMode != null && mc.gameMode.hasExperience()) {
            return new HudState.ContextualBarData(
                HudState.ContextualBarMode.EXPERIENCE,
                player.experienceProgress,
                player.experienceLevel,
                player.experienceLevel > 0,
                List.of()
            );
        }

        return HudState.ContextualBarData.EMPTY;
    }

    private static List<HudState.LocatorMarker> captureLocatorMarkers(
        Minecraft mc,
        LocalPlayer player,
        ClientLevel level,
        ClientPacketListener connection,
        float partialTick
    ) {
        Entity cameraEntity = mc.getCameraEntity() != null ? mc.getCameraEntity() : player;
        Camera camera = mc.gameRenderer != null ? mc.gameRenderer.mainCamera() : null;
        if (camera == null) {
            return List.of();
        }
        List<HudState.LocatorMarker> markers = new ArrayList<>();
        connection.getWaypointManager().forEachWaypoint(cameraEntity, waypoint -> {
            if (waypoint.id().left().map(uuid -> uuid.equals(cameraEntity.getUUID())).orElse(false)) {
                return;
            }
            double angle = waypoint.yawAngleToCamera(level, camera, entity -> partialTick);
            if (angle <= -WAYPOINT_HALF_FOV_DEG || angle >= WAYPOINT_HALF_FOV_DEG) {
                return;
            }
            float normalizedX = (float) ((angle + WAYPOINT_HALF_FOV_DEG) / (WAYPOINT_HALF_FOV_DEG * 2.0));
            TrackedWaypoint.PitchDirection pitchDir = waypoint.pitchDirectionToCamera(
                level,
                mc.gameRenderer,
                entity -> partialTick
            );
            int styleIndex = Math.abs(waypoint.id().map(UUID::hashCode, String::hashCode)) % 5;
            markers.add(new HudState.LocatorMarker(
                normalizedX,
                styleIndex,
                pitchDir == TrackedWaypoint.PitchDirection.UP,
                pitchDir == TrackedWaypoint.PitchDirection.DOWN
            ));
        });
        return markers;
    }

    private static List<HudState.StatusEffectEntry> captureStatusEffects(LocalPlayer player) {
        Collection<MobEffectInstance> raw = player.getActiveEffects();
        if (raw.isEmpty()) {
            return List.of();
        }
        List<MobEffectInstance> visible = new ArrayList<>(raw.size());
        for (MobEffectInstance effect : raw) {
            if (effect.showIcon()) {
                visible.add(effect);
            }
        }
        if (visible.isEmpty()) {
            return List.of();
        }
        visible.sort(Comparator.reverseOrder());

        List<HudState.StatusEffectEntry> entries = new ArrayList<>(visible.size());
        for (MobEffectInstance effect : visible) {
            boolean infinite = effect.isInfiniteDuration();
            int durationTicks = Math.max(0, effect.getDuration());
            entries.add(new HudState.StatusEffectEntry(
                effect.getDescriptionId(),
                effect.getEffect().value().getDisplayName().getString(),
                formatRomanAmplifier(effect.getAmplifier()),
                infinite ? "" : formatDurationTicks(durationTicks),
                !infinite && durationTicks <= 200,
                effect.getEffect().value().isBeneficial(),
                effect.isAmbient()
            ));
        }
        return entries;
    }

    private static List<HudState.BossBarEntry> captureBossBars(Minecraft mc) {
        Map<UUID, LerpingBossEvent> events =
            ((BossHealthOverlayAccessor) mc.gui.hud.getBossOverlay()).rodel$events();
        if (events == null || events.isEmpty()) {
            return List.of();
        }
        List<HudState.BossBarEntry> result = new ArrayList<>(Math.min(HudState.MAX_BOSS_BARS, events.size()));
        for (LerpingBossEvent event : events.values()) {
            if (result.size() >= HudState.MAX_BOSS_BARS) {
                break;
            }
            result.add(new HudState.BossBarEntry(
                event.getId().toString(),
                event.getName().getString(),
                event.getProgress(),
                mapBossColor(event.getColor()),
                mapBossOverlay(event.getOverlay())
            ));
        }
        return result;
    }

    private static HudState.BossColorTone mapBossColor(BossEvent.BossBarColor color) {
        if (color == null) {
            return HudState.BossColorTone.PURPLE;
        }
        return switch (color) {
            case PINK -> HudState.BossColorTone.PINK;
            case BLUE -> HudState.BossColorTone.BLUE;
            case RED -> HudState.BossColorTone.RED;
            case GREEN -> HudState.BossColorTone.GREEN;
            case YELLOW -> HudState.BossColorTone.YELLOW;
            case PURPLE -> HudState.BossColorTone.PURPLE;
            case WHITE -> HudState.BossColorTone.WHITE;
        };
    }

    private static HudState.BossOverlayStyle mapBossOverlay(BossEvent.BossBarOverlay overlay) {
        if (overlay == null) {
            return HudState.BossOverlayStyle.PROGRESS;
        }
        return switch (overlay) {
            case PROGRESS -> HudState.BossOverlayStyle.PROGRESS;
            case NOTCHED_6 -> HudState.BossOverlayStyle.NOTCHED_6;
            case NOTCHED_10 -> HudState.BossOverlayStyle.NOTCHED_10;
            case NOTCHED_12 -> HudState.BossOverlayStyle.NOTCHED_12;
            case NOTCHED_20 -> HudState.BossOverlayStyle.NOTCHED_20;
        };
    }

    private static HudState.@Nullable ScoreboardData captureScoreboard(ClientLevel level, LocalPlayer player) {
        Scoreboard scoreboard = level.getScoreboard();
        if (scoreboard == null) {
            return null;
        }
        Objective objective = null;
        PlayerTeam playerTeam = scoreboard.getPlayersTeam(player.getScoreboardName());
        if (playerTeam != null) {
            Optional<TeamColor> teamColor = playerTeam.getColor();
            if (teamColor.isPresent()) {
                DisplaySlot teamSlot = teamColor.get().displaySlot();
                if (teamSlot != null) {
                    objective = scoreboard.getDisplayObjective(teamSlot);
                }
            }
        }
        if (objective == null) {
            objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
        }
        if (objective == null) {
            return null;
        }

        Collection<PlayerScoreEntry> rawScores = scoreboard.listPlayerScores(objective);
        if (rawScores.isEmpty()) {
            return null;
        }

        NumberFormat numberFormat = objective.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);
        List<PlayerScoreEntry> sorted = rawScores.stream()
            .filter(entry -> !entry.isHidden())
            .sorted(SCORE_DISPLAY_ORDER)
            .limit(HudState.MAX_SCOREBOARD_ENTRIES)
            .toList();
        if (sorted.isEmpty()) {
            return null;
        }

        List<HudState.ScoreboardEntry> entries = new ArrayList<>(sorted.size());
        for (PlayerScoreEntry score : sorted) {
            PlayerTeam ownerTeam = scoreboard.getPlayersTeam(score.owner());
            String displayName = PlayerTeam.formatNameForTeam(ownerTeam, score.ownerName()).getString();
            String scoreText = score.formatValue(numberFormat).getString();
            entries.add(new HudState.ScoreboardEntry(displayName, scoreText));
        }
        return new HudState.ScoreboardData(objective.getDisplayName().getString(), entries);
    }

    private static HudState.CrosshairData captureCrosshair(
        Minecraft mc,
        LocalPlayer player,
        boolean debugOpen,
        boolean spectator
    ) {
        boolean spectatorCrosshairAllowed = !spectator
            || (mc.gui != null && mc.gui.hud != null && mc.gui.hud.canRenderCrosshairForSpectator(mc.hitResult));
        boolean visible = spectatorCrosshairAllowed
            && !debugOpen
            && mc.gui.screen() == null
            && mc.options.getCameraType().isFirstPerson()
            && !player.isScoping();
        if (!visible) {
            return HudState.CrosshairData.EMPTY;
        }
        if (spectator) {
            return new HudState.CrosshairData(true, 1.0f, false, false);
        }

        boolean attackCrosshair = mc.options.attackIndicator().get() == AttackIndicatorStatus.CROSSHAIR;
        float attackScale = player.getAttackStrengthScale(0f);
        boolean showAttackBar = attackCrosshair && attackScale < 1.0f;
        boolean targetReady = attackCrosshair
            && attackScale >= 1.0f
            && mc.crosshairPickEntity instanceof LivingEntity living
            && living.isAlive()
            && player.getCurrentItemAttackStrengthDelay() > 5.0f;

        return new HudState.CrosshairData(true, attackScale, showAttackBar, targetReady);
    }

    private static HudState.MessageOverlayData captureMessages(
        Minecraft mc,
        float partialTick,
        boolean spectator
    ) {
        HudAccessor accessor = (HudAccessor) mc.gui.hud;

        String heldItemName = "";
        float heldItemOpacity = 0f;
        int toolTimer = accessor.rodel$toolHighlightTimer();
        ItemStack lastTool = accessor.rodel$lastToolHighlight();
        if (!spectator && toolTimer > 0 && lastTool != null && !lastTool.isEmpty()) {
            int alpha = Math.min(255, (int) (toolTimer * 256.0f / 10.0f));
            if (alpha > 0) {
                heldItemName = lastTool.getHoverName().getString();
                heldItemOpacity = alpha / 255.0f;
            }
        }

        String actionBarText = "";
        float actionBarOpacity = 0f;
        Component overlayMessage = accessor.rodel$overlayMessageString();
        int overlayTime = accessor.rodel$overlayMessageTime();
        if (overlayMessage != null && overlayTime > 0) {
            float remaining = overlayTime - partialTick;
            int alpha = Math.clamp((int) (remaining * 255.0f / 20.0f), 0, 255);
            if (alpha > 8) {
                actionBarText = overlayMessage.getString();
                actionBarOpacity = alpha / 255.0f;
            }
        }

        String titleText = "";
        String subtitleText = "";
        float titleOpacity = 0f;
        Component titleComp = accessor.rodel$title();
        Component subtitleComp = accessor.rodel$subtitle();
        int titleTime = accessor.rodel$titleTime();
        if ((titleComp != null || subtitleComp != null) && titleTime > 0) {
            int fadeIn = accessor.rodel$titleFadeInTime();
            int stay = accessor.rodel$titleStayTime();
            int fadeOut = accessor.rodel$titleFadeOutTime();
            float remaining = titleTime - partialTick;
            int alpha = 255;
            if (titleTime > fadeOut + stay) {
                float elapsed = (float) (fadeIn + stay + fadeOut) - remaining;
                alpha = fadeIn > 0 ? (int) (elapsed * 255.0f / fadeIn) : 255;
            } else if (titleTime <= fadeOut) {
                alpha = fadeOut > 0 ? (int) (remaining * 255.0f / fadeOut) : 0;
            }
            alpha = Math.clamp(alpha, 0, 255);
            if (alpha > 8) {
                titleText = titleComp != null ? titleComp.getString() : "";
                subtitleText = subtitleComp != null ? subtitleComp.getString() : "";
                titleOpacity = alpha / 255.0f;
            }
        }

        return new HudState.MessageOverlayData(
            heldItemName,
            heldItemOpacity,
            actionBarText,
            actionBarOpacity,
            titleText,
            subtitleText,
            titleOpacity
        );
    }

    private static @Nullable Player resolveCameraPlayer(Minecraft mc) {
        Entity camera = mc.getCameraEntity();
        if (camera instanceof Player player) {
            return player;
        }
        return mc.player;
    }

    private static String formatRomanAmplifier(int amplifier) {
        return switch (amplifier) {
            case 0 -> "";
            case 1 -> "II";
            case 2 -> "III";
            case 3 -> "IV";
            case 4 -> "V";
            case 5 -> "VI";
            case 6 -> "VII";
            case 7 -> "VIII";
            case 8 -> "IX";
            case 9 -> "X";
            default -> amplifier > 9 ? Integer.toString(amplifier + 1) : "";
        };
    }

    private static String formatDurationTicks(int ticks) {
        int totalSeconds = Math.max(0, ticks / 20);
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return String.format(Locale.ROOT, "%d:%02d", minutes, seconds);
    }
}
