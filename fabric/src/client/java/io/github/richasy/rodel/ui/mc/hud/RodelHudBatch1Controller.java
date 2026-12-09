package io.github.richasy.rodel.ui.mc.hud;

import com.mojang.blaze3d.audio.ListenerTransform;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.api.PublishedHudFrame;
import io.github.richasy.rodel.ui.mc.api.RodelHudHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.hud.DemoTimerView;
import io.github.richasy.rodel.ui.screens.hud.SavingIndicatorView;
import io.github.richasy.rodel.ui.screens.hud.SpectatorHudState;
import io.github.richasy.rodel.ui.screens.hud.SpectatorHudView;
import io.github.richasy.rodel.ui.screens.hud.SubtitlesHudState;
import io.github.richasy.rodel.ui.screens.hud.SubtitlesHudView;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.SubtitleOverlay;
import net.minecraft.client.gui.components.spectator.SpectatorGui;
import net.minecraft.client.gui.spectator.SpectatorMenu;
import net.minecraft.client.gui.spectator.SpectatorMenuCategory;
import net.minecraft.client.gui.spectator.SpectatorMenuItem;
import net.minecraft.client.gui.spectator.categories.SpectatorPage;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.StringUtil;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Live Minecraft 26.3 gameplay controller for Batch 1 peripheral &amp; spectator HUD overlays:
 * Spectator HUD ({@code SPECTATOR_MENU} &amp; {@code SPECTATOR_TOOLTIP}), deferred Accessibility
 * Subtitles ({@code SUBTITLES}), post-screen Autosave Indicator ({@code Hud.extractSavingIndicator}),
 * and Demo Mode Countdown ({@code DEMO_TIMER}).
 */
public final class RodelHudBatch1Controller {
    private static final long DEMO_TICK_CAP = 120500L;
    private static final RodelHudBatch1Controller INSTANCE = new RodelHudBatch1Controller();

    private final RodelHudHost spectatorHost = new RodelHudHost("hud_spectator");
    private final SpectatorHudView spectatorView = new SpectatorHudView();
    private boolean spectatorMounted;
    private SpectatorHudState lastSpectatorState = SpectatorHudState.EMPTY;

    private final RodelHudHost subtitlesHost = new RodelHudHost("hud_subtitles");
    private final SubtitlesHudView subtitlesView = new SubtitlesHudView();
    private boolean subtitlesMounted;
    private SubtitlesHudState lastSubtitlesState = SubtitlesHudState.EMPTY;

    private final RodelHudHost savingHost = new RodelHudHost("hud_saving");
    private final SavingIndicatorView savingView = new SavingIndicatorView();
    private boolean savingMounted;
    private SavingIndicatorView.State lastSavingState = SavingIndicatorView.State.EMPTY;

    private final RodelHudHost demoHost = new RodelHudHost("hud_demo");
    private final DemoTimerView demoView = new DemoTimerView();
    private boolean demoMounted;
    private DemoTimerView.State lastDemoState = DemoTimerView.State.EMPTY;

    // Optional dynamic bottom clearance (logical px) supplied by F3 bottom-right charts.
    private float extraBottomRightClearanceLogical;

    // Deterministic E2E test state overrides (always null during normal gameplay).
    private @Nullable SpectatorHudState testSpectatorOverride;
    private @Nullable SubtitlesHudState testSubtitlesOverride;
    private SavingIndicatorView.@Nullable State testSavingOverride;
    private DemoTimerView.@Nullable State testDemoOverride;

    private RodelHudBatch1Controller() {}

    public static RodelHudBatch1Controller get() {
        return INSTANCE;
    }

    public boolean isEnabled() {
        return RodelUiConfig.get().ingameHudEnabled();
    }

    public void setExtraBottomRightClearanceLogical(float clearanceLogical) {
        this.extraBottomRightClearanceLogical = Math.max(0f, clearanceLogical);
    }

    public void setTestSpectatorOverride(@Nullable SpectatorHudState override) {
        this.testSpectatorOverride = override;
    }

    public void setTestSubtitlesOverride(@Nullable SubtitlesHudState override) {
        this.testSubtitlesOverride = override;
    }

    public void setTestSavingOverride(SavingIndicatorView.@Nullable State override) {
        this.testSavingOverride = override;
    }

    public void setTestDemoOverride(DemoTimerView.@Nullable State override) {
        this.testDemoOverride = override;
    }

    public void clearTestOverrides() {
        this.testSpectatorOverride = null;
        this.testSubtitlesOverride = null;
        this.testSavingOverride = null;
        this.testDemoOverride = null;
    }

    public SpectatorHudView spectatorView() {
        return spectatorView;
    }

    public SubtitlesHudView subtitlesView() {
        return subtitlesView;
    }

    public SavingIndicatorView savingView() {
        return savingView;
    }

    public DemoTimerView demoView() {
        return demoView;
    }

    /**
     * Replaces {@code VanillaHudElements.SPECTATOR_MENU} with Rodel's 9-slot architectural tray
     * and native {@link SpectatorMenuItem} icon overlays.
     */
    public boolean renderSpectatorMenu(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!isEnabled()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui == null || mc.gui.hud == null || mc.gui.hud.isHidden()) {
            return true;
        }
        SpectatorGui spectatorGui = mc.gui.hud.getSpectatorGui();
        SpectatorHudState testOverride = this.testSpectatorOverride;
        SpectatorPage livePage = null;
        SpectatorHudState nextState;
        float alpha;

        if (testOverride != null) {
            nextState = testOverride;
            alpha = testOverride.alpha();
        } else {
            SpectatorMenu menu = spectatorGui.menu;
            if (menu == null) {
                lastSpectatorState = SpectatorHudState.EMPTY;
                return true;
            }
            alpha = spectatorGui.getHotbarAlpha();
            if (alpha <= 0f) {
                menu.exit();
                lastSpectatorState = SpectatorHudState.EMPTY;
                return true;
            }
            livePage = menu.getCurrentPage();
            int selectedSlot = livePage.getSelectedSlot();
            String prompt = resolveSpectatorPrompt(menu, selectedSlot);
            List<SpectatorHudState.SlotEntry> slots = new ArrayList<>(SpectatorHudState.SLOT_COUNT);
            for (int i = 0; i < SpectatorHudState.SLOT_COUNT; i++) {
                SpectatorMenuItem item = livePage.getItem(i);
                boolean hasContent = item != SpectatorMenu.EMPTY_SLOT;
                String keyLabel = mc.options.keyHotbarSlots[i].getTranslatedKeyMessage().getString();
                slots.add(new SpectatorHudState.SlotEntry(i, keyLabel, hasContent && item.isEnabled(), hasContent));
            }
            nextState = new SpectatorHudState(true, alpha, selectedSlot, prompt, slots, false);
        }

        if (!nextState.menuVisible() || nextState.alpha() <= 0.002f) {
            lastSpectatorState = SpectatorHudState.EMPTY;
            return true;
        }

        if (!spectatorMounted) {
            spectatorHost.setRoot(spectatorView.root());
            spectatorMounted = true;
        }
        boolean structural = spectatorView.update(nextState);
        if (structural) {
            spectatorHost.markStructuralDirty();
        } else if (lastSpectatorState.selectedSlot() != nextState.selectedSlot()
            || !lastSpectatorState.promptText().equals(nextState.promptText())
        ) {
            spectatorHost.markImmediateDirty();
        } else if (!nextState.equals(lastSpectatorState)) {
            spectatorHost.markVisualDirty();
        }
        lastSpectatorState = nextState;

        graphics.nextStratum();
        PublishedHudFrame frame = spectatorHost.prepareAndEmitBackdropBlur(mc, graphics);
        if (frame.hasForeground()) {
            graphics.nextStratum();
            spectatorHost.emitForeground(graphics, frame, 1.0f);
            if (livePage != null) {
                graphics.nextStratum();
                ThemeMode mode = spectatorHost.uiRoot().theme() != null
                    ? spectatorHost.uiRoot().theme().mode()
                    : ThemeMode.DARK;
                for (int i = 0; i < SpectatorHudState.SLOT_COUNT; i++) {
                    SpectatorMenuItem item = livePage.getItem(i);
                    if (item == SpectatorMenu.EMPTY_SLOT) {
                        continue;
                    }
                    Rect anchor = frame.anchor(SpectatorHudView.slotAnchorId(i));
                    if (anchor == null || anchor.isEmpty()) {
                        continue;
                    }
                    boolean enabled = item.isEnabled();
                    float brightness = enabled ? 1.0f : (mode == ThemeMode.HIGH_CONTRAST ? 0.90f : 0.96f);
                    float iconAlpha = enabled
                        ? alpha
                        : alpha * switch (mode) {
                            case LIGHT -> 0.65f;
                            case HIGH_CONTRAST -> 0.82f;
                            default -> 0.72f;
                        };
                    float iconX = Math.round(anchor.x() + (anchor.width() - 16f) * 0.5f);
                    float iconY = Math.round(anchor.y() + (anchor.height() - 16f) * 0.5f);
                    graphics.pose().pushMatrix();
                    graphics.pose().translate(iconX, iconY);
                    item.extractIcon(graphics, brightness, iconAlpha);
                    graphics.pose().popMatrix();
                }
            }
        }
        return true;
    }

    /**
     * Replaces {@code VanillaHudElements.SPECTATOR_TOOLTIP}. Prompt banners are integrated directly
     * above the spectator tray in {@link #renderSpectatorMenu} to guarantee crisp spacing and zero
     * double-rendering; returns {@code true} to suppress vanilla's duplicate tooltip.
     */
    public boolean renderSpectatorTooltip(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        return isEnabled();
    }

    /**
     * Replaces {@code VanillaHudElements.SUBTITLES}, preserving vanilla's lazy {@link SoundManager}
     * listener lifecycle, brightness decay, directional dot products, and deferred top-stratum order.
     */
    public boolean renderSubtitles(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!isEnabled()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui == null || mc.gui.hud == null) {
            return true;
        }
        SubtitleOverlay overlay = mc.gui.hud.subtitleOverlay;
        SubtitlesHudState testOverride = this.testSubtitlesOverride;
        SubtitlesHudState nextState;

        if (testOverride != null) {
            nextState = testOverride;
        } else {
            nextState = captureSubtitlesState(mc, overlay);
        }

        if (nextState.entries().isEmpty()) {
            lastSubtitlesState = SubtitlesHudState.EMPTY;
            return true;
        }

        if (!subtitlesMounted) {
            subtitlesHost.setRoot(subtitlesView.root());
            subtitlesMounted = true;
        }
        boolean structural = subtitlesView.update(nextState);
        if (structural) {
            subtitlesHost.markStructuralDirty();
        } else if (!nextState.equals(lastSubtitlesState)) {
            subtitlesHost.markVisualDirty();
        }
        lastSubtitlesState = nextState;

        graphics.nextStratum();
        PublishedHudFrame frame = subtitlesHost.prepareAndEmitBackdropBlur(mc, graphics);
        if (frame.hasForeground()) {
            graphics.nextStratum();
            subtitlesHost.emitForeground(graphics, frame, 1.0f);
        }
        return true;
    }

    /**
     * Replaces {@code Hud.extractSavingIndicator} via {@code HudSavingIndicatorMixin}.
     */
    public boolean renderSavingIndicator(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!isEnabled()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui == null || mc.gui.hud == null || mc.options == null) {
            return true;
        }
        SavingIndicatorView.State nextState;
        SavingIndicatorView.State testOverride = this.testSavingOverride;
        if (testOverride != null) {
            nextState = testOverride;
        } else {
            if (!Boolean.TRUE.equals(mc.options.showAutosaveIndicator().get())) {
                lastSavingState = SavingIndicatorView.State.EMPTY;
                return true;
            }
            float cur = mc.gui.hud.autosaveIndicatorValue;
            float prev = mc.gui.hud.lastAutosaveIndicatorValue;
            if (cur <= 0f && prev <= 0f) {
                lastSavingState = SavingIndicatorView.State.EMPTY;
                return true;
            }
            float realtimeDelta = deltaTracker != null ? deltaTracker.getRealtimeDeltaTicks() : 1f;
            float opacity = Math.clamp(Mth.lerp(realtimeDelta, prev, cur), 0f, 1f);
            if (opacity <= 0.01f) {
                lastSavingState = SavingIndicatorView.State.EMPTY;
                return true;
            }
            nextState = new SavingIndicatorView.State(
                true,
                opacity,
                Component.translatable("menu.savingLevel").getString()
            );
        }

        if (!nextState.visible() || nextState.opacity() <= 0.01f) {
            lastSavingState = SavingIndicatorView.State.EMPTY;
            return true;
        }

        if (!savingMounted) {
            savingHost.setRoot(savingView.root());
            savingMounted = true;
        }
        boolean structural = savingView.update(nextState);
        if (structural) {
            savingHost.markStructuralDirty();
        } else if (!nextState.equals(lastSavingState)) {
            savingHost.markVisualDirty();
        }
        lastSavingState = nextState;

        graphics.nextStratum();
        PublishedHudFrame frame = savingHost.prepareAndEmitBackdropBlur(mc, graphics);
        if (frame.hasForeground()) {
            graphics.nextStratum();
            savingHost.emitForeground(graphics, frame, 1.0f);
        }
        return true;
    }

    /**
     * Replaces {@code VanillaHudElements.DEMO_TIMER} with Rodel's compact architectural countdown pill.
     */
    public boolean renderDemoTimer(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!isEnabled()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            return true;
        }
        DemoTimerView.State nextState;
        DemoTimerView.State testOverride = this.testDemoOverride;
        if (testOverride != null) {
            nextState = testOverride;
        } else if (!mc.isDemo()) {
            lastDemoState = DemoTimerView.State.EMPTY;
            return true;
        } else {
            long gameTime = mc.level.getGameTime();
            boolean expired = gameTime >= DEMO_TICK_CAP;
            String label;
            if (expired) {
                label = Component.translatable("demo.demoExpired").getString();
            } else {
                String duration = StringUtil.formatTickDuration(
                    (int) (DEMO_TICK_CAP - gameTime),
                    mc.level.tickRateManager().tickrate()
                );
                label = Component.translatable("demo.remainingTime", duration).getString();
            }
            nextState = new DemoTimerView.State(true, label, expired);
        }

        if (!nextState.visible() || nextState.label().isBlank()) {
            lastDemoState = DemoTimerView.State.EMPTY;
            return true;
        }

        if (!demoMounted) {
            demoHost.setRoot(demoView.root());
            demoMounted = true;
        }
        boolean structural = demoView.update(nextState);
        if (structural) {
            demoHost.markStructuralDirty();
        } else if (!nextState.equals(lastDemoState)) {
            demoHost.markVisualDirty();
        }
        lastDemoState = nextState;

        graphics.nextStratum();
        PublishedHudFrame frame = demoHost.prepareAndEmitBackdropBlur(mc, graphics);
        if (frame.hasForeground()) {
            graphics.nextStratum();
            demoHost.emitForeground(graphics, frame, 1.0f);
        }
        return true;
    }

    public void onDisconnect() {
        clearTestOverrides();
        extraBottomRightClearanceLogical = 0f;
        lastSpectatorState = SpectatorHudState.EMPTY;
        lastSubtitlesState = SubtitlesHudState.EMPTY;
        lastSavingState = SavingIndicatorView.State.EMPTY;
        lastDemoState = DemoTimerView.State.EMPTY;
        spectatorView.update(SpectatorHudState.EMPTY);
        subtitlesView.update(SubtitlesHudState.EMPTY);
        savingView.update(SavingIndicatorView.State.EMPTY);
        demoView.update(DemoTimerView.State.EMPTY);
    }

    private static String resolveSpectatorPrompt(SpectatorMenu menu, int selectedSlot) {
        SpectatorMenuItem selectedItem = menu.getSelectedItem();
        if (selectedSlot >= 0 && selectedItem != SpectatorMenu.EMPTY_SLOT) {
            return selectedItem.getName().getString();
        }
        SpectatorMenuCategory category = menu.getSelectedCategory();
        return category != null ? category.getPrompt().getString() : "";
    }

    private SubtitlesHudState captureSubtitlesState(Minecraft mc, @Nullable SubtitleOverlay overlay) {
        if (overlay == null || mc.options == null) {
            return SubtitlesHudState.EMPTY;
        }
        SoundManager soundManager = mc.getSoundManager();
        boolean enabled = Boolean.TRUE.equals(mc.options.showSubtitles().get());
        if (!overlay.isListening && enabled) {
            soundManager.addListener(overlay);
            overlay.isListening = true;
        } else if (overlay.isListening && !enabled) {
            soundManager.removeListener(overlay);
            overlay.isListening = false;
        }
        if (!overlay.isListening) {
            return SubtitlesHudState.EMPTY;
        }

        ListenerTransform listener = soundManager.getListenerTransform();
        Vec3 pos = listener.position();
        Vec3 forward = listener.forward();
        Vec3 right = listener.right();
        double multiplier = mc.options.notificationDisplayTime().get();

        overlay.audibleSubtitles.clear();
        for (SubtitleOverlay.Subtitle subtitle : overlay.subtitles) {
            if (!subtitle.playedAt.isEmpty()) {
                subtitle.purgeOldInstances(3000.0 * multiplier);
            }
            if (subtitle.isAudibleFrom(pos) && subtitle.isStillActive()) {
                overlay.audibleSubtitles.add(subtitle);
            }
        }
        if (overlay.audibleSubtitles.isEmpty()) {
            return SubtitlesHudState.EMPTY;
        }

        List<SubtitlesHudState.SubtitleEntry> entries = new ArrayList<>(overlay.audibleSubtitles.size());
        for (SubtitleOverlay.Subtitle subtitle : overlay.audibleSubtitles) {
            SubtitleOverlay.SoundPlayedAt candidate = subtitle.getBestSubtitleCandidate(pos);
            if (candidate == null) {
                continue;
            }
            int brightness = subtitle.getBrightness(candidate, multiplier);
            float intensity = Math.clamp(brightness / 255.0f, 0.25f, 1.0f);
            Vec3 delta = candidate.location().subtract(pos);
            SubtitlesHudState.Direction dir = SubtitlesHudState.Direction.CENTER;
            if (delta.lengthSqr() > 1.0E-5) {
                Vec3 norm = delta.normalize();
                double forwardDot = forward.dot(norm);
                double rightDot = right.dot(norm);
                if (forwardDot <= 0.5) {
                    if (rightDot > 0.0) {
                        dir = SubtitlesHudState.Direction.RIGHT;
                    } else if (rightDot < 0.0) {
                        dir = SubtitlesHudState.Direction.LEFT;
                    }
                }
            }
            entries.add(new SubtitlesHudState.SubtitleEntry(subtitle.getText().getString(), intensity, dir));
        }
        if (entries.isEmpty()) {
            return SubtitlesHudState.EMPTY;
        }
        float bottomOffset = Math.max(SubtitlesHudState.DEFAULT_BOTTOM_OFFSET, extraBottomRightClearanceLogical + 20f);
        return new SubtitlesHudState(entries, bottomOffset);
    }
}
