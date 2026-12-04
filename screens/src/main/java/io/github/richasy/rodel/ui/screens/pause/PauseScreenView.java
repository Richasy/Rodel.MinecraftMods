package io.github.richasy.rodel.ui.screens.pause;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.Slider;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.title.ProgressiveAtmosphereNode;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * Editorial left-rail In-Game Pause Drawer — direct visual sibling of
 * {@link io.github.richasy.rodel.ui.screens.title.TitleScreenView}'s sidebar layout.
 * Uses a 4-level Vulkan progressive variable-radius blur veil along the left edge so the right
 * ~70% of the live Minecraft world stays crystal clear.
 */
public final class PauseScreenView {
    private static final float WIDE_DRAWER_WIDTH = 344f;
    private static final float COMPACT_DRAWER_WIDTH = 296f;

    public enum Density {
        WIDE,
        COMPACT
    }

    private PauseScreenView() {}

    public static Density classifyDensity(float logicalWidth, float logicalHeight) {
        if (logicalWidth < 960f || logicalHeight < 580f) {
            return Density.COMPACT;
        }
        return Density.WIDE;
    }

    public static Box compose(PauseScreenState state, float logicalWidth, float logicalHeight) {
        if (!state.showPauseMenu()) {
            return buildPausedOnlyOverlay(state);
        }
        Density density = classifyDensity(logicalWidth, logicalHeight);
        return buildFullDrawer(state, density == Density.COMPACT);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant) {
        UiNode<?> atmos = root.findById("pause-atmosphere");
        if (atmos instanceof ProgressiveAtmosphereNode an) {
            an.playCurtainEntrance(instant);
        }

        UiNode<?> identity = root.findById("pause-identity-card");
        UiNode<?> returnCta = root.findById("pause-return");
        UiNode<?> actions = root.findById("pause-actions");
        UiNode<?> volumeBar = root.findById("pause-volume-bar");
        UiNode<?> footer = root.findById("pause-footer");
        UiNode<?> pausedOnly = root.findById("pause-minimal-badge");

        if (instant) {
            resetVisual(identity);
            resetVisual(returnCta);
            resetVisual(volumeBar);
            resetVisual(footer);
            resetVisual(pausedOnly);
            if (actions != null) {
                for (UiNode<?> child : actions.children()) {
                    resetVisual(child);
                }
            }
            return;
        }

        if (pausedOnly != null) {
            motion.animateEntrance(pausedOnly, 0f, -8f, 0.24f, 0.0f);
            return;
        }

        motion.animateEntrance(identity, -14f, 0f, 0.28f, 0.0f);
        motion.animateEntrance(returnCta, -16f, 0f, 0.28f, 0.04f);
        float delay = 0.07f;
        if (actions != null) {
            for (UiNode<?> child : actions.children()) {
                motion.animateEntrance(child, -12f, 0f, 0.24f, delay);
                delay += 0.025f;
            }
        }
        motion.animateEntrance(volumeBar, -10f, 4f, 0.24f, Math.min(delay, 0.24f));
        motion.animateEntrance(footer, 0f, 6f, 0.24f, Math.min(delay + 0.03f, 0.28f));
    }

    /**
     * Smoothly retracts full-screen Settings frost back into the left Pause drawer over the live
     * 3D world when returning from Settings.
     */
    public static void playReturnFromFullscreenBlur(
        Box root,
        MotionController motion,
        float startCurtain,
        boolean instant
    ) {
        boolean snap = instant || motion.isReducedMotion();
        UiNode<?> atmos = root.findById("pause-atmosphere");
        if (atmos instanceof ProgressiveAtmosphereNode an) {
            an.playRetractFromFullscreen(startCurtain, snap);
        }
        UiNode<?> drawer = root.findById("pause-drawer");
        if (snap) {
            motion.clear();
            resetVisual(drawer);
            return;
        }
        motion.animateEntrance(drawer, -8f, 0f, 0.24f, 0.02f);
    }

    private static void resetVisual(@Nullable UiNode<?> node) {
        if (node != null) {
            node.visual().offsetX(0f).offsetY(0f).opacity(1f);
        }
    }

    private static Box buildPausedOnlyOverlay(PauseScreenState state) {
        SurfacePanel pill = Ui.panel()
            .id("pause-minimal-badge")
            .acrylic(true)
            .elevatedShadow(true)
            .row()
            .padding(14f, 8f)
            .gap(8f)
            .alignItems(FlexAlign.CENTER)
            .children(
                Ui.icon(IconId.INFO).iconSize(15f).color(t -> t.primary()),
                Ui.label(state.strings().pausedOnlyBadge())
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(13.5f)
            );

        return Ui.column()
            .id("pause-root")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .padding(18f, 18f)
            .children(pill);
    }

    private static Box buildFullDrawer(PauseScreenState state, boolean compact) {
        PauseStrings strings = state.strings();
        float drawerW = compact ? COMPACT_DRAWER_WIDTH : WIDE_DRAWER_WIDTH;
        float leftPad = compact ? 18f : 32f;
        float topPad = compact ? 18f : 28f;
        float bottomPad = compact ? 16f : 24f;

        Box root = Ui.box().id("pause-root").fillSize();

        // Full-viewport 4-level Vulkan Progressive Variable-Radius Blur veil on the left rail
        // (styleMode = 1f by default, leaving ~70% of the live world completely unobstructed).
        ProgressiveAtmosphereNode atmosphere = new ProgressiveAtmosphereNode()
            .id("pause-atmosphere")
            .absolute()
            .left(0f)
            .right(0f)
            .top(0f)
            .bottom(0f);

        // --- 1. World / Session Identity Card ---
        Box badgeStrip = Ui.row()
            .id("pause-identity-badges")
            .widthPercent(1f)
            .wrap()
            .gap(6f)
            .alignItems(FlexAlign.CENTER);
        for (PauseScreenState.IdentityBadge b : state.badges()) {
            badgeStrip.add(
                Ui.badge(b.text(), mapBadgeTone(b.kind()))
                    .icon(b.icon())
                    .fontSize(10.5f)
            );
        }

        String eyebrowText = state.eyebrowLabel().isBlank()
            ? strings.gamePausedEyebrow()
            : state.eyebrowLabel();

        Box eyebrowRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .gap(8f)
            .children(
                Ui.label(eyebrowText.toUpperCase(Locale.ROOT))
                    .id("pause-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(t -> t.semantics().editorialMetaActive()),
                Ui.label(strings.gamePausedEyebrow().toUpperCase(Locale.ROOT))
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(10f)
                    .color(t -> t.semantics().editorialMeta())
            );

        SurfacePanel identityCard = Ui.panel()
            .id("pause-identity-card")
            .acrylic(false)
            .elevatedShadow(false)
            .column()
            .widthPercent(1f)
            .shrink(0f)
            .padding(compact ? 12f : 14f, compact ? 10f : 12f)
            .gap(6f)
            .children(
                eyebrowRow,
                Ui.label(state.worldOrServerName())
                    .id("pause-world-name")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(compact ? 16f : 18f)
                    .widthPercent(1f)
            );

        String subtitleMeta = state.subtitleMeta();
        if (subtitleMeta != null && !subtitleMeta.isBlank()) {
            identityCard.add(
                Ui.label(subtitleMeta)
                    .id("pause-world-subtitle")
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(11.5f)
                    .muted()
                    .widthPercent(1f)
            );
        }
        if (!state.badges().isEmpty()) {
            identityCard.add(badgeStrip);
        }

        // --- 2. Primary Hero CTA: Return to Game ---
        PauseAction ret = state.returnAction();
        String rawRetHint = ret.metaRight();
        String retHint = rawRetHint != null ? rawRetHint : strings.returnToGameHint();
        EditorialButton returnCta = Ui.editorialButton(ret.label())
            .id("pause-return")
            .variant(Variant.PRIMARY_SOLID)
            .icon(ret.icon())
            .metaRight(retHint)
            .enabled(ret.enabled())
            .tooltip(ret.tooltip())
            .fontSize(compact ? 15.5f : 17f)
            .iconSize(17f)
            .height(compact ? 44f : 50f)
            .widthPercent(1f)
            .shrink(0f)
            .onClick(state::invokeReturn);

        // --- 3. Zero-Latency Vertical Action Stack ---
        Box actionsList = Ui.column()
            .id("pause-actions")
            .widthPercent(1f)
            .shrink(0f)
            .gap(compact ? 3f : 4f);
        for (PauseAction spec : state.menuActions()) {
            String specMeta = spec.metaRight();
            actionsList.add(
                Ui.editorialButton(spec.label())
                    .id(spec.id())
                    .variant(Variant.TYPO_VERTICAL)
                    .critical(spec.critical())
                    .icon(spec.icon())
                    .metaRight(specMeta != null ? specMeta : "")
                    .enabled(spec.enabled())
                    .tooltip(spec.tooltip())
                    .fontSize(compact ? 14f : 15f)
                    .iconSize(16f)
                    .height(compact ? 36f : 40f)
                    .widthPercent(1f)
                    .onClick(spec.onInvoke())
            );
        }

        ScrollArea actionsScroll = Ui.scrollArea()
            .id("pause-actions-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(actionsList);

        // --- 4. Minimalist 1-Row Master Volume Quick Bar ---
        boolean[] syncing = {false};
        boolean initialMuted = state.isMuted();
        BevelButton muteButton = Ui.iconButton(
            initialMuted ? IconId.VOLUME_MUTE : IconId.VOLUME,
            initialMuted ? strings.unmuteTooltip() : strings.muteTooltip()
        )
            .id("pause-volume-mute")
            .subtle()
            .iconSize(16f)
            .size(30f, 30f)
            .shrink(0f)
            .onClick(state::toggleMute);

        Slider volumeSlider = Ui.slider(state.masterVolume().get(), 0.0, 1.0)
            .id("pause-volume-slider")
            .step(0.05)
            .defaultValue(1.0)
            .grow(1f)
            .minWidth(80f)
            .tooltip(strings.masterVolumeLabel())
            .valueFormatter(v -> v <= 0.001 ? strings.mutedReadout() : Math.round(v * 100.0) + "%")
            .onChange(v -> {
                if (!syncing[0]) {
                    state.setMasterVolume(v);
                }
            });

        SurfacePanel volumeBar = Ui.panel()
            .id("pause-volume-bar")
            .acrylic(false)
            .elevatedShadow(false)
            .row()
            .widthPercent(1f)
            .shrink(0f)
            .padding(10f, 7f)
            .gap(8f)
            .alignItems(FlexAlign.CENTER)
            .children(muteButton, volumeSlider);

        // --- 5. Bottom Footer: Critical Save & Quit / Disconnect + Theme Toggle ---
        PauseAction disc = state.disconnectAction();
        String discMeta = disc.metaRight();
        EditorialButton disconnectBtn = Ui.editorialButton(disc.label())
            .id("pause-disconnect")
            .variant(Variant.TYPO_VERTICAL)
            .critical(true)
            .icon(disc.icon())
            .metaRight(discMeta != null ? discMeta : "")
            .enabled(disc.enabled())
            .tooltip(disc.tooltip())
            .fontSize(compact ? 14f : 15f)
            .iconSize(16f)
            .height(compact ? 38f : 42f)
            .grow(1f)
            .minWidth(0f)
            .onClick(state::invokeDisconnect);

        boolean initialDark = state.themeMode().get() == ThemeMode.DARK;
        String initialThemeTip = initialDark ? strings.themeToLightTooltip() : strings.themeToDarkTooltip();
        EditorialButton themeButton = Ui.editorialButton(initialThemeTip)
            .id("pause-theme-toggle")
            .variant(Variant.MINIMAL_ICON)
            .icon(initialDark ? IconId.THEME_LIGHT : IconId.THEME_DARK)
            .tooltip(initialThemeTip)
            .size(36f, 36f)
            .iconSize(17f)
            .shrink(0f)
            .onClick(state::invokeToggleTheme);

        Box footerRow = Ui.row()
            .id("pause-footer")
            .widthPercent(1f)
            .shrink(0f)
            .gap(6f)
            .alignItems(FlexAlign.CENTER)
            .children(disconnectBtn, themeButton);

        // Synchronize live controls whenever state changes (mute toggle, slider, theme toggle).
        state.setViewSyncCallback(() -> {
            if (syncing[0]) {
                return;
            }
            syncing[0] = true;
            try {
                double vol = state.masterVolume().get();
                boolean muted = state.isMuted();
                volumeSlider.value(vol);
                String muteTip = muted ? strings.unmuteTooltip() : strings.muteTooltip();
                muteButton
                    .leadingIcon(muted ? IconId.VOLUME_MUTE : IconId.VOLUME)
                    .label(muteTip)
                    .tooltip(muteTip);

                boolean dark = state.themeMode().get() == ThemeMode.DARK;
                String themeTip = dark ? strings.themeToLightTooltip() : strings.themeToDarkTooltip();
                themeButton
                    .icon(dark ? IconId.THEME_LIGHT : IconId.THEME_DARK)
                    .label(themeTip)
                    .tooltip(themeTip);
            } finally {
                syncing[0] = false;
            }
        });

        Box drawer = Ui.column()
            .id("pause-drawer")
            .absolute()
            .left(leftPad)
            .top(topPad)
            .bottom(bottomPad)
            .width(drawerW)
            .gap(compact ? 10f : 12f)
            .children(
                identityCard,
                returnCta,
                hairline(),
                actionsScroll,
                volumeBar,
                hairline(),
                footerRow
            );

        return root.children(atmosphere, drawer);
    }

    private static Box hairline() {
        return Ui.box()
            .widthPercent(1f)
            .height(1f)
            .shrink(0f)
            .background(t -> t.semantics().divider());
    }

    private static Badge.Tone mapBadgeTone(PauseScreenState.BadgeKind kind) {
        return switch (kind) {
            case NEUTRAL -> Badge.Tone.NEUTRAL;
            case ACCENT -> Badge.Tone.ACCENT;
            case SUCCESS -> Badge.Tone.SUCCESS;
            case WARNING -> Badge.Tone.WARNING;
            case CRITICAL -> Badge.Tone.CRITICAL;
            case INFO -> Badge.Tone.INFO;
        };
    }
}
