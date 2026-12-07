package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import io.github.richasy.rodel.ui.mc.config.RodelOverhaulConfig;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.mc.render.diorama.WorldDioramaLiveCapture;
import io.github.richasy.rodel.ui.screens.pause.PauseAction;
import io.github.richasy.rodel.ui.screens.pause.PauseScreenState;
import io.github.richasy.rodel.ui.screens.pause.PauseScreenState.BadgeKind;
import io.github.richasy.rodel.ui.screens.pause.PauseScreenState.IdentityBadge;
import io.github.richasy.rodel.ui.screens.pause.PauseScreenView;
import io.github.richasy.rodel.ui.screens.pause.PauseStrings;
import io.github.richasy.rodel.ui.screens.settings.SettingsCategory;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.NowPlayingToast;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.Dialogs;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DialogTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Thin standalone replacement In-Game Pause Drawer extending {@link PauseScreen} so
 * {@code screen instanceof PauseScreen}, {@link #isPauseScreen()}, {@link #showsPauseMenu()},
 * and {@link #rendersNowPlayingToast()} remain 100% compatible with Fabric mods and GameTests.
 *
 * <p>Overrides {@link #extractBackground} to NO-OP so the live 3D Minecraft world stays razor-clear
 * on the right ~70% while {@code ProgressiveAtmosphereNode} provides our 4-level Vulkan progressive
 * variable-radius blur smoothly across the left drawer.
 */
public final class RodelPauseScreen extends PauseScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");

    private final RodelScreenHost host = new RodelScreenHost();
    private PauseScreenState state;
    private PauseScreenView.Density builtDensity;
    private boolean playedEntrance;
    private float pendingReturnBlurCurtain;
    private boolean volumeDirty;
    private boolean disconnectTriggered;

    public RodelPauseScreen(boolean showPauseMenu) {
        super(showPauseMenu);
    }

    public void prepareReturnFromFullscreenBlur(float startCurtain) {
        this.pendingReturnBlurCurtain = Math.max(0f, Math.min(1f, startCurtain));
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public PauseScreenState state() {
        return state;
    }

    public ThemeMode preferredMode() {
        return state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();
    }

    public void setThemeMode(ThemeMode mode) {
        if (mode != ThemeMode.LIGHT && mode != ThemeMode.DARK) {
            return;
        }
        RodelUiConfig cfg = RodelUiConfig.get();
        cfg.setThemeMode(mode);
        saveConfigQuietly(cfg);
        if (state != null) {
            state.themeMode().set(mode);
            state.syncView();
        }
        host.transitionTheme(host.resolveTheme(minecraft, mode));
    }

    public void toggleTheme() {
        setThemeMode(preferredMode() == ThemeMode.DARK ? ThemeMode.LIGHT : ThemeMode.DARK);
    }

    @Override
    public void added() {
        // Standalone replacement: avoid registering vanilla PauseScreen's unused FriendsButton listener.
    }

    @Override
    protected void init() {
        disconnectTriggered = false;
        host.bindMinecraft(minecraft);
        TitleEffectsRegistrar.ensureRegistered();

        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        boolean first = state == null;
        ThemeMode theme = first ? RodelUiConfig.get().preferredThemeMode() : state.themeMode().get();
        if (first && minecraft != null) {
            WorldDioramaLiveCapture.captureCurrentWorld(minecraft);
        }

        state = buildState(theme);
        builtDensity = PauseScreenView.classifyDensity(w, h);
        Box tree = PauseScreenView.compose(state, w, h);
        host.attachTree(tree, first ? host.resolveTheme(minecraft, theme) : null, w, h);

        if (pendingReturnBlurCurtain > 0.01f) {
            float startCurtain = pendingReturnBlurCurtain;
            pendingReturnBlurCurtain = 0f;
            playedEntrance = true;
            PauseScreenView.playReturnFromFullscreenBlur(
                tree,
                host.uiRoot().motion(),
                startCurtain,
                RodelScreenHost.isHighContrast(minecraft)
            );
        } else if (!playedEntrance) {
            PauseScreenView.playEntrance(tree, host.uiRoot().motion(), RodelScreenHost.isHighContrast(minecraft));
            playedEntrance = true;
        }
    }

    @Override
    public void tick() {
        if (minecraft != null && rendersNowPlayingToast()) {
            NowPlayingToast.tickMusicNotes();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Keep the live 3D Minecraft world crystal clear on the right ~70%; ProgressiveAtmosphereNode
        // handles our 4-level Vulkan variable-radius blur (and solid surface in High Contrast).
        if (showsPauseMenu() && minecraft != null && minecraft.gui != null && minecraft.gui.hud != null) {
            minecraft.gui.hud.extractDeferredSubtitles();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (state == null) {
            init();
        }
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredMode(),
            () -> "RodelPauseScreen · Backend: " + RodelPipelines.backendName()
                + " · Blur: " + (RodelPipelines.progressiveBlurAvailable() ? "Progressive4L" : "Fallback"),
            (w, h) -> {
                PauseScreenView.Density next = PauseScreenView.classifyDensity(w, h);
                if (next != builtDensity) {
                    builtDensity = next;
                    return PauseScreenView.compose(state, w, h);
                }
                return null;
            }
        );

        if (minecraft != null && rendersNowPlayingToast()) {
            NowPlayingToast.extractToast(graphics, font);
        }
    }

    @Override
    public void clearFocus() {
        host.clearFocus();
        super.clearFocus();
    }

    @Override
    public void removed() {
        if (volumeDirty && minecraft != null && minecraft.options != null) {
            volumeDirty = false;
            minecraft.options.save();
        }
        host.onRemoved(minecraft);
        super.removed();
    }

    @Override
    public void onClose() {
        returnToGame();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return host.mouseClicked(event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return host.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return host.mouseDragged(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return host.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (host.keyPressed(event)) {
            return true;
        }
        if (host.capturesTextInput()) {
            if (event.isEscape() && shouldCloseOnEsc()) {
                onClose();
                return true;
            }
            return false;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        return host.keyReleased(event) || super.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return host.charTyped(event) || super.charTyped(event);
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        return host.preeditUpdated(event) || super.preeditUpdated(event);
    }

    @Override
    public boolean capturesInput() {
        return host.capturesTextInput() || super.capturesInput();
    }

    @Override
    public boolean isInputCaptured() {
        return host.capturesTextInput() || super.isInputCaptured();
    }

    private PauseScreenState buildState(ThemeMode themeMode) {
        PauseStrings strings = buildStrings();
        IntegratedServer integrated = minecraft != null ? minecraft.getSingleplayerServer() : null;
        ServerData currentServer = minecraft != null ? minecraft.getCurrentServer() : null;

        String eyebrow = resolveEyebrow(integrated, currentServer);
        String worldOrServerName = resolveWorldOrServerName(integrated, currentServer);
        String subtitleMeta = resolveSubtitleMeta(integrated, currentServer);
        List<IdentityBadge> badges = buildIdentityBadges(integrated, strings);

        PauseAction returnAction = PauseAction.of(
            "pause-return",
            cleanCaption(Component.translatable("menu.returnToGame").getString()),
            strings.returnToGameHint(),
            IconId.PLAY,
            this::returnToGame
        );

        List<PauseAction> menuActions = buildMenuActions(integrated);

        boolean localServer = minecraft != null && minecraft.isLocalServer();
        String disconnectLabel = cleanCaption(CommonComponents.disconnectButtonLabel(localServer).getString());
        PauseAction disconnectAction = PauseAction.critical(
            "pause-disconnect",
            disconnectLabel,
            null,
            IconId.EXIT,
            true,
            null,
            this::disconnectSafely
        );

        OptionInstance<Double> masterVolumeOpt = minecraft != null && minecraft.options != null
            ? minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER)
            : null;
        double initialVolume = masterVolumeOpt != null ? masterVolumeOpt.get() : 1.0;

        return new PauseScreenState(
            showsPauseMenu(),
            eyebrow,
            worldOrServerName,
            subtitleMeta,
            badges,
            returnAction,
            menuActions,
            disconnectAction,
            initialVolume,
            value -> {
                if (masterVolumeOpt != null) {
                    masterVolumeOpt.set(value);
                    volumeDirty = true;
                }
            },
            themeMode,
            () -> {
                playClickSound();
                toggleTheme();
            },
            strings
        );
    }

    private List<PauseAction> buildMenuActions(IntegratedServer integrated) {
        List<PauseAction> actions = new ArrayList<>();
        if (minecraft == null) {
            return actions;
        }

        // 1. Settings Workbench / Options
        if (minecraft.level != null) {
            actions.add(PauseAction.of(
                "pause-settings",
                cleanCaption(Component.translatable("menu.options").getString()),
                null,
                IconId.SETTINGS,
                () -> openScreen(
                    RodelOverhaulConfig.get().settingsWorkbenchEnabled()
                        ? new RodelSettingsScreen(this, SettingsCategory.VIDEO)
                        : new OptionsScreen(this, minecraft.options)
                )
            ));

            // 2. World Options / Open to LAN
            actions.add(PauseAction.of(
                "pause-world-options",
                cleanCaption(Component.translatable("options.worldOptions.button").getString()),
                integrated != null && integrated.isPublished() ? "LAN" : null,
                IconId.WORLD,
                () -> openScreen(
                    RodelOverhaulConfig.get().worldOptionsEnabled()
                        ? new RodelWorldOptionsScreen(this, minecraft.level)
                        : new WorldOptionsScreen(this, minecraft.level)
                )
            ));
        }

        // 3. Advancements & Statistics
        if (minecraft.player != null) {
            actions.add(PauseAction.of(
                "pause-advancements",
                cleanCaption(Component.translatable("gui.advancements").getString()),
                null,
                IconId.TROPHY,
                () -> openScreen(new AdvancementsScreen(minecraft.player.connection.getAdvancements(), this))
            ));
            actions.add(PauseAction.of(
                "pause-stats",
                cleanCaption(Component.translatable("gui.stats").getString()),
                null,
                IconId.STATS,
                () -> openScreen(new StatsScreen(this, minecraft.player.getStats()))
            ));
        }

        // 4. Friends (matches MC 26.3 PauseScreen demo/offline developer check)
        boolean friendsEnabled = !minecraft.isDemo() && !minecraft.isOfflineDeveloperMode();
        if (friendsEnabled) {
            actions.add(PauseAction.of(
                "pause-friends",
                cleanCaption(Component.translatable("gui.friends.open").getString()),
                null,
                IconId.PEOPLE,
                () -> {
                    playClickSound();
                    OnlineOptionsScreen.confirmFriendsListEnabled(
                        minecraft,
                        () -> minecraft.gui.setScreen(new FriendsOverlayScreen(this)),
                        this
                    );
                }
            ));
        }

        // 5. Player Reporting (matches MC 26.3 PauseScreen seen-players gating)
        boolean reportingEnabled = true;
        String reportingTooltip = null;
        if (integrated != null && minecraft.player != null) {
            boolean hasOtherPlayers = minecraft.player.connection.getSeenPlayers().keySet().stream()
                .anyMatch(uuid -> !uuid.equals(minecraft.player.getUUID()));
            if (!hasOtherPlayers) {
                reportingEnabled = false;
                reportingTooltip = Component.translatable("menu.playerReporting.no_players").getString();
            }
        }
        if (reportingEnabled || !minecraft.isLocalServer()) {
            actions.add(PauseAction.of(
                "pause-reporting",
                cleanCaption(Component.translatable("menu.playerReporting").getString()),
                null,
                IconId.SHIELD,
                reportingEnabled,
                reportingTooltip,
                () -> openScreen(new SocialInteractionsScreen(this))
            ));
        }

        // 6. Mod Menu (optional reflection integration matching RodelTitleScreen)
        if (FabricLoader.getInstance().isModLoaded("modmenu")) {
            actions.add(PauseAction.of(
                "pause-mods",
                cleanCaption(Component.translatable("modmenu.title").getString()),
                null,
                IconId.PACK,
                this::openModMenuScreen
            ));
        }

        // 7. Custom Server Dialog Additions (preserves MC 26.3 PauseScreen.getCustomAdditions())
        Optional<? extends Holder<Dialog>> customDialog = resolveCustomAdditions();
        if (customDialog.isPresent() && minecraft.player != null) {
            Holder<Dialog> holder = customDialog.get();
            String dialogTitle = cleanCaption(holder.value().common().computeExternalTitle().getString());
            String dialogTooltip = Component.translatable("menu.custom_options.tooltip").getString();
            actions.add(PauseAction.of(
                "pause-custom-dialog",
                dialogTitle,
                null,
                IconId.LINK,
                true,
                dialogTooltip,
                () -> {
                    playClickSound();
                    minecraft.player.connection.showDialog(holder, this);
                }
            ));
        }

        // 8. External Mod Pause Extensions registered via RodelUiExtensions
        for (RodelUiExtensions.PauseMenuAction extension : RodelUiExtensions.pauseActions()) {
            if (!extension.visible().test(minecraft)) {
                continue;
            }
            Component labelComp = extension.label().get();
            String label = cleanCaption(labelComp != null ? labelComp.getString() : extension.id());
            String metaRight = extension.metaRight() != null ? extension.metaRight().get() : null;
            Component tooltipComp = extension.tooltip() != null ? extension.tooltip().get() : null;
            String tooltip = tooltipComp != null ? tooltipComp.getString() : null;
            boolean enabled = extension.enabled().test(minecraft);
            actions.add(PauseAction.of(
                "pause-ext-" + extension.id(),
                label,
                metaRight,
                extension.icon(),
                enabled,
                tooltip,
                () -> {
                    playClickSound();
                    extension.onInvoke().accept(this);
                }
            ));
        }

        return actions;
    }

    private Optional<? extends Holder<Dialog>> resolveCustomAdditions() {
        if (minecraft == null || minecraft.player == null || minecraft.player.connection == null) {
            return Optional.empty();
        }
        Registry<Dialog> registry = minecraft.player.connection.registryAccess().lookupOrThrow(Registries.DIALOG);
        Optional<HolderSet.Named<Dialog>> additions = registry.get(DialogTags.PAUSE_SCREEN_ADDITIONS);
        if (additions.isPresent()) {
            HolderSet<Dialog> set = additions.get();
            if (set.size() > 0) {
                if (set.size() == 1) {
                    return Optional.of(set.get(0));
                }
                return registry.get(Dialogs.CUSTOM_OPTIONS);
            }
        }
        if (!minecraft.player.connection.serverLinks().isEmpty()) {
            return registry.get(Dialogs.SERVER_LINKS);
        }
        return Optional.empty();
    }

    private String resolveEyebrow(IntegratedServer integrated, ServerData currentServer) {
        if (integrated != null) {
            if (integrated.isPublished()
                && integrated.getMultiplayerScope() == MinecraftServer.MultiplayerScope.LAN
                && integrated.getPort() > 0
            ) {
                return Component.translatable("rodel_ui.pause.eyebrow.lan_port", integrated.getPort()).getString();
            }
            return Component.translatable("rodel_ui.pause.eyebrow.singleplayer").getString();
        }
        if (currentServer != null && currentServer.isRealm()) {
            return Component.translatable("rodel_ui.pause.eyebrow.realms").getString();
        }
        if (currentServer != null && currentServer.isLan()) {
            return Component.translatable("rodel_ui.pause.eyebrow.lan").getString();
        }
        return Component.translatable("rodel_ui.pause.eyebrow.multiplayer").getString();
    }

    private String resolveWorldOrServerName(IntegratedServer integrated, ServerData currentServer) {
        if (integrated != null) {
            String levelName = integrated.getWorldData().getLevelName();
            if (levelName != null && !levelName.isBlank()) {
                return levelName;
            }
        }
        if (currentServer != null) {
            if (currentServer.name != null && !currentServer.name.isBlank()) {
                return currentServer.name;
            }
            if (currentServer.ip != null && !currentServer.ip.isBlank()) {
                return currentServer.ip;
            }
        }
        return Component.translatable("menu.game").getString();
    }

    private String resolveSubtitleMeta(IntegratedServer integrated, ServerData currentServer) {
        if (integrated == null && currentServer != null && currentServer.ip != null && !currentServer.ip.isBlank()
            && !currentServer.ip.equals(currentServer.name)
        ) {
            return currentServer.ip;
        }
        return null;
    }

    private List<IdentityBadge> buildIdentityBadges(IntegratedServer integrated, PauseStrings strings) {
        List<IdentityBadge> badges = new ArrayList<>();
        if (minecraft == null) {
            return badges;
        }

        // Game Mode badge
        if (minecraft.gameMode != null) {
            GameType mode = minecraft.gameMode.getPlayerMode();
            if (mode != null) {
                BadgeKind kind = switch (mode) {
                    case CREATIVE -> BadgeKind.ACCENT;
                    case SPECTATOR -> BadgeKind.INFO;
                    case ADVENTURE -> BadgeKind.WARNING;
                    case SURVIVAL -> BadgeKind.NEUTRAL;
                };
                badges.add(new IdentityBadge(mode.getShortDisplayName().getString(), kind, IconId.GAMEPAD));
            }
        }

        // Difficulty / Hardcore badge
        if (minecraft.level != null) {
            if (minecraft.level.getLevelData().isHardcore()) {
                badges.add(new IdentityBadge(
                    Component.translatable("gameMode.hardcore").getString(),
                    BadgeKind.CRITICAL,
                    IconId.SHIELD
                ));
            } else {
                Difficulty diff = minecraft.level.getDifficulty();
                BadgeKind kind = switch (diff) {
                    case PEACEFUL -> BadgeKind.SUCCESS;
                    case HARD -> BadgeKind.WARNING;
                    case EASY, NORMAL -> BadgeKind.NEUTRAL;
                };
                badges.add(new IdentityBadge(diff.getDisplayName().getString(), kind, IconId.SHIELD));
            }
        }

        // Local / Online / LAN status badge
        if (integrated != null && integrated.isPublished()) {
            badges.add(new IdentityBadge(
                Component.translatable("rodel_ui.pause.status.lan").getString(),
                BadgeKind.SUCCESS,
                IconId.WIFI
            ));
        } else if (minecraft.isLocalServer()) {
            badges.add(new IdentityBadge(
                Component.translatable("rodel_ui.pause.status.local").getString(),
                BadgeKind.NEUTRAL,
                IconId.HOME
            ));
        } else {
            badges.add(new IdentityBadge(
                Component.translatable("rodel_ui.pause.status.online").getString(),
                BadgeKind.INFO,
                IconId.GLOBE
            ));
        }

        // Draft report reminder badge (mirrors vanilla PauseScreen draft report icon indicator)
        if (minecraft.getReportingContext().hasDraftReport()) {
            badges.add(new IdentityBadge(strings.draftReportBadge(), BadgeKind.WARNING, IconId.WARNING));
        }

        return badges;
    }

    private PauseStrings buildStrings() {
        return new PauseStrings(
            Component.translatable("rodel_ui.pause.eyebrow.paused").getString(),
            cleanCaption(Component.translatable("menu.returnToGame").getString()),
            "ESC",
            Component.translatable("soundCategory.master").getString(),
            Component.translatable("rodel_ui.pause.volume.mute").getString(),
            Component.translatable("rodel_ui.pause.volume.unmute").getString(),
            Component.translatable("options.off").getString(),
            Component.translatable("rodel_ui.theme.light").getString(),
            Component.translatable("rodel_ui.theme.dark").getString(),
            Component.translatable("menu.paused").getString(),
            Component.translatable("rodel_ui.pause.badge.draft_report").getString()
        );
    }

    private void returnToGame() {
        if (minecraft == null) {
            return;
        }
        playClickSound();
        minecraft.gui.setScreen(null);
        minecraft.mouseHandler.grabMouse();
    }

    private void disconnectSafely() {
        if (disconnectTriggered || minecraft == null) {
            return;
        }
        disconnectTriggered = true;
        playClickSound();
        minecraft.getReportingContext().draftReportHandled(
            minecraft,
            this,
            () -> minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE),
            true
        );
    }

    private void openScreen(Screen target) {
        if (minecraft == null) {
            return;
        }
        playClickSound();
        minecraft.gui.setScreen(target);
    }

    private void openModMenuScreen() {
        if (minecraft == null) {
            return;
        }
        playClickSound();
        try {
            Class<?> cls = Class.forName("com.terraformersmc.modmenu.gui.ModsScreen");
            minecraft.gui.setScreen((Screen) cls.getConstructor(Screen.class).newInstance(this));
        } catch (Throwable t) {
            LOGGER.warn("Failed to open ModMenu ModsScreen", t);
        }
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private void saveConfigQuietly(RodelUiConfig cfg) {
        try {
            cfg.save();
        } catch (IOException e) {
            LOGGER.warn("Failed to persist Rodel UI config", e);
        }
    }

    private static String cleanCaption(String raw) {
        return RodelBackdropScreen.cleanCaption(raw);
    }
}
