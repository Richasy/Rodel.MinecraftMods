package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState.DifficultyOption;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState.GameModeOption;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState.MultiplayerScopeOption;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsStrings;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsView;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.RestrictionsScreen;
import net.minecraft.client.gui.screens.options.HasDifficultyReaction;
import net.minecraft.client.gui.screens.options.HasGamemasterPermissionReaction;
import net.minecraft.client.gui.screens.options.InWorldGameRulesScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.protocol.game.ServerboundChangeDifficultyPacket;
import net.minecraft.network.protocol.game.ServerboundLockDifficultyPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.HttpUtil;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.EnumMap;

/**
 * Thin Minecraft 26.3 Fabric client adapter for the World Options screen.
 * Mirrors vanilla {@code WorldOptionsScreen} permissions, hardcore locks, difficulty packets,
 * {@link InWorldGameRulesScreen}, {@link RestrictionsScreen}, and LAN publishing semantics
 * while implementing {@link HasGamemasterPermissionReaction} and {@link HasDifficultyReaction}.
 */
public final class RodelWorldOptionsScreen extends RodelBackdropScreen
    implements HasGamemasterPermissionReaction, HasDifficultyReaction {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");

    private final Screen parentScreen;
    private final Level level;
    private WorldOptionsState state;

    public RodelWorldOptionsScreen(Screen parent, Level level) {
        super(Component.translatable("options.worldOptions.title"), parent);
        this.parentScreen = parent;
        this.level = level;
    }

    public WorldOptionsState state() {
        return state;
    }

    public void toggleTheme() {
        ThemeMode cur = state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();
        ThemeMode next = cur == ThemeMode.DARK ? ThemeMode.LIGHT : ThemeMode.DARK;
        RodelUiConfig cfg = RodelUiConfig.get();
        cfg.setThemeMode(next);
        saveConfigQuietly(cfg);
        if (state != null) {
            state.themeMode().set(next);
            state.syncView();
        }
        host.transitionTheme(host.resolveTheme(minecraft, next));
    }

    @Override
    protected ThemeMode themeMode() {
        return state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();
    }

    @Override
    protected void init() {
        if (state == null) {
            state = buildState(RodelUiConfig.get().preferredThemeMode());
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = buildState(RodelUiConfig.get().preferredThemeMode());
        }
        return WorldOptionsView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        WorldOptionsView.playEntrance(root, uiRoot().motion(), isHighContrast());
    }

    @Override
    public void onGamemasterPermissionChanged(boolean hasPermission) {
        if (state != null) {
            state.onExternalGamemasterPermissionChanged(hasPermission, computeCanEditDifficulty());
        }
        if (!hasPermission && minecraft != null && !minecraft.hasSingleplayerServer()) {
            minecraft.gui.setScreen(parentScreen);
            if (minecraft.gui.screen() instanceof HasGamemasterPermissionReaction reaction) {
                reaction.onGamemasterPermissionChanged(false);
            }
        }
    }

    @Override
    public void onDifficultyChanged() {
        if (state != null && level != null) {
            state.onExternalDifficultyUpdated(
                toDifficultyOption(level.getDifficulty()),
                level.getLevelData().isDifficultyLocked() || level.getLevelData().isHardcore(),
                computeCanEditDifficulty()
            );
        }
    }

    private WorldOptionsState buildState(ThemeMode themeMode) {
        IntegratedServer integrated = minecraft != null ? minecraft.getSingleplayerServer() : null;
        boolean isOwner = integrated != null
            && minecraft.player != null
            && integrated.isSingleplayerOwner(minecraft.player.nameAndId());
        boolean hardcore = (integrated != null && integrated.isHardcore())
            || (level != null && level.getLevelData().isHardcore());
        boolean demo = integrated != null && integrated.isDemo();
        boolean hasGamemaster = minecraft != null
            && minecraft.player != null
            && minecraft.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
        boolean hasOwnerPerm = minecraft != null
            && minecraft.player != null
            && minecraft.player.permissions().hasPermission(Permissions.COMMANDS_OWNER);
        boolean canEditDiff = computeCanEditDifficulty();

        DifficultyOption initialDiff = level != null
            ? toDifficultyOption(level.getDifficulty())
            : DifficultyOption.NORMAL;
        boolean initialLocked = level != null
            && (level.getLevelData().isDifficultyLocked() || level.getLevelData().isHardcore());

        GameModeOption initialDefaultMode = integrated != null
            ? toGameModeOption(integrated.getWorldData().getGameType())
            : GameModeOption.SURVIVAL;
        GameType rawPersonal = isOwner ? integrated.getPersonalGameMode() : null;
        GameModeOption initialPersonalMode = rawPersonal != null ? toGameModeOption(rawPersonal) : null;
        boolean initialAllowCommands = isOwner && integrated.getWorldData().isAllowCommands();

        MultiplayerScopeOption initialScope = integrated != null
            ? toScopeOption(integrated.getMultiplayerScope())
            : MultiplayerScopeOption.OFF;
        int initialPort = (integrated != null && initialScope == MultiplayerScopeOption.LAN)
            ? integrated.getPort()
            : -1;
        int suggestedPort = initialScope == MultiplayerScopeOption.LAN && initialPort > 0
            ? initialPort
            : HttpUtil.getAvailablePort();
        boolean initialGuestCommands = integrated != null && integrated.getGuestCommandAccess();
        boolean initialForceMode = integrated != null && integrated.forceGameMode();

        String worldName = integrated != null ? integrated.getWorldData().getLevelName() : null;
        Runnable openRestrictions = (minecraft != null && minecraft.player != null)
            ? () -> {
                playClickSound();
                minecraft.gui.setScreen(new RestrictionsScreen(this, minecraft.player.chatAbilities()));
            }
            : null;

        return new WorldOptionsState(
            worldName,
            integrated != null,
            isOwner,
            hardcore,
            demo,
            canEditDiff,
            hasGamemaster,
            hasOwnerPerm,
            initialDiff,
            initialLocked,
            initialDefaultMode,
            initialPersonalMode,
            initialAllowCommands,
            initialScope,
            initialPort,
            suggestedPort,
            initialGuestCommands,
            initialForceMode,
            HttpUtil::isPortAvailable,
            HttpUtil::getAvailablePort,
            themeMode,
            () -> {
                playClickSound();
                toggleTheme();
            },
            () -> {
                playClickSound();
                onClose();
            },
            this::applyChangesAndClose,
            this::openGameRules,
            openRestrictions,
            buildStrings()
        );
    }

    private boolean computeCanEditDifficulty() {
        if (minecraft == null || minecraft.player == null) {
            return false;
        }
        if (minecraft.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            return true;
        }
        IntegratedServer integrated = minecraft.getSingleplayerServer();
        return integrated != null && integrated.isSingleplayerOwner(minecraft.player.nameAndId());
    }

    private void openGameRules() {
        if (minecraft == null || minecraft.player == null) {
            return;
        }
        playClickSound();
        minecraft.gui.setScreen(
            new InWorldGameRulesScreen(
                minecraft.player.connection,
                ignored -> minecraft.gui.setScreen(this),
                this
            )
        );
    }

    private void applyChangesAndClose() {
        if (minecraft == null || state == null) {
            return;
        }
        playClickSound();
        IntegratedServer integrated = minecraft.getSingleplayerServer();

        if (state.wantedDifficulty() != state.initialDifficulty() && minecraft.getConnection() != null) {
            minecraft.getConnection().send(
                new ServerboundChangeDifficultyPacket(fromDifficultyOption(state.wantedDifficulty()))
            );
        }

        if (state.wantedDifficultyLocked() != state.initialDifficultyLocked()
            && state.wantedDifficultyLocked()
            && minecraft.getConnection() != null
        ) {
            minecraft.getConnection().send(new ServerboundLockDifficultyPacket(true));
        }

        if (integrated != null) {
            if (state.isSingleplayerOwner()) {
                if (state.wantedAllowCommands() != state.initialAllowCommands()) {
                    integrated.setWorldAllowCommands(state.wantedAllowCommands());
                }
                if (state.wantedDefaultGameMode() != state.initialDefaultGameMode()) {
                    integrated.setWorldGameType(fromGameModeOption(state.wantedDefaultGameMode()));
                }
                if (state.wantedPersonalGameMode() != null
                    && state.wantedPersonalGameMode() != state.initialPersonalGameMode()
                ) {
                    integrated.setPersonalGameType(fromGameModeOption(state.wantedPersonalGameMode()));
                }
            }

            boolean forceMode = state.effectiveForceGameMode();
            if (forceMode != state.initialForceGameMode()) {
                integrated.setForceGameMode(forceMode);
            }

            boolean guestCmds = state.effectiveGuestCommands();
            if (guestCmds != state.initialGuestCommandAccess()) {
                integrated.setGuestCommandAccess(guestCmds);
            }

            if (state.wantedMultiplayerScope() != state.initialMultiplayerScope() || state.lanPortChanged()) {
                changeMultiplayerScope(integrated, fromScopeOption(state.wantedMultiplayerScope()), state.resolvedPort());
            }
        }

        minecraft.gui.setScreen(parentScreen);
    }

    private void changeMultiplayerScope(
        IntegratedServer server,
        MinecraftServer.MultiplayerScope targetScope,
        int port
    ) {
        if (server.unpublishServer()) {
            sendPublishMessage(Component.translatable("menu.multiplayerOptions.publish.stopped"));
        }
        if (targetScope != MinecraftServer.MultiplayerScope.OFF) {
            if (!server.publishServer(targetScope, port)) {
                sendPublishMessage(Component.translatable("commands.publish.failed"));
            } else {
                Component msg = targetScope == MinecraftServer.MultiplayerScope.LAN
                    ? Component.translatable(
                        "menu.multiplayerOptions.publish.started.lan",
                        ComponentUtils.copyOnClickText(String.valueOf(port))
                    )
                    : Component.translatable("menu.multiplayerOptions.publish.started.online");
                sendPublishMessage(msg);
            }
        }
        if (minecraft != null) {
            minecraft.getPlayerSocialManager().getPresenceHandler().tryUpdatePresence();
        }
    }

    private void sendPublishMessage(Component message) {
        if (minecraft == null) {
            return;
        }
        minecraft.gui.hud.getChat().addClientSystemMessage(message);
        minecraft.getNarrator().saySystemQueued(message);
        minecraft.updateTitle();
    }

    private WorldOptionsStrings buildStrings() {
        EnumMap<DifficultyOption, String> diffLabels = new EnumMap<>(DifficultyOption.class);
        diffLabels.put(DifficultyOption.PEACEFUL, Difficulty.PEACEFUL.getDisplayName().getString());
        diffLabels.put(DifficultyOption.EASY, Difficulty.EASY.getDisplayName().getString());
        diffLabels.put(DifficultyOption.NORMAL, Difficulty.NORMAL.getDisplayName().getString());
        diffLabels.put(DifficultyOption.HARD, Difficulty.HARD.getDisplayName().getString());

        EnumMap<GameModeOption, String> modeLabels = new EnumMap<>(GameModeOption.class);
        modeLabels.put(GameModeOption.SURVIVAL, GameType.SURVIVAL.getShortDisplayName().getString());
        modeLabels.put(GameModeOption.CREATIVE, GameType.CREATIVE.getShortDisplayName().getString());
        modeLabels.put(GameModeOption.ADVENTURE, GameType.ADVENTURE.getShortDisplayName().getString());
        modeLabels.put(GameModeOption.SPECTATOR, GameType.SPECTATOR.getShortDisplayName().getString());

        EnumMap<MultiplayerScopeOption, String> scopeLabels = new EnumMap<>(MultiplayerScopeOption.class);
        scopeLabels.put(MultiplayerScopeOption.OFF, MinecraftServer.MultiplayerScope.OFF.getDisplayName().getString());
        scopeLabels.put(MultiplayerScopeOption.LAN, MinecraftServer.MultiplayerScope.LAN.getDisplayName().getString());

        EnumMap<MultiplayerScopeOption, String> scopeTooltips = new EnumMap<>(MultiplayerScopeOption.class);
        scopeTooltips.put(MultiplayerScopeOption.OFF, MinecraftServer.MultiplayerScope.OFF.getTooltip().getString());
        scopeTooltips.put(MultiplayerScopeOption.LAN, MinecraftServer.MultiplayerScope.LAN.getTooltip().getString());

        return new WorldOptionsStrings(
            Component.translatable("options.worldOptions.title").getString(),
            CommonComponents.GUI_BACK.getString(),
            CommonComponents.GUI_CANCEL.getString(),
            Component.translatable("menu.multiplayerOptions.applyChanges").getString(),
            Component.translatable("options.worldOptions.general.title").getString(),
            Component.translatable("rodel_ui.world_options.general.subtitle").getString(),
            Component.translatable("options.worldOptions.multiplayer.title").getString(),
            Component.translatable("rodel_ui.world_options.multiplayer.subtitle").getString(),
            Component.translatable("options.difficulty").getString(),
            Component.translatable("rodel_ui.world_options.difficulty.desc").getString(),
            Component.translatable("rodel_ui.world_options.lock").getString(),
            Component.translatable("rodel_ui.world_options.locked").getString(),
            Component.translatable("rodel_ui.world_options.lock_pending").getString(),
            Component.translatable("difficulty.lock.title").getString(),
            Component.translatable("difficulty.lock.title").getString(),
            Component.translatable("difficulty.lock.question", "%s").getString(),
            CommonComponents.GUI_YES.getString(),
            CommonComponents.GUI_NO.getString(),
            Component.translatable("options.worldOptions.difficulty.disabled.hardcore.tooltip").getString(),
            Component.translatable("options.worldOptions.difficulty.disabled.locked.tooltip").getString(),
            Component.translatable("options.worldOptions.difficulty.disabled.operator.tooltip").getString(),
            Component.translatable("options.worldOptions.game_mode").getString(),
            Component.translatable("options.worldOptions.game_mode.tooltip").getString(),
            Component.translatable("options.worldOptions.personal_game_mode").getString(),
            Component.translatable("options.worldOptions.personal_game_mode.tooltip").getString(),
            Component.translatable("options.worldOptions.game_mode.disabled.operator.tooltip").getString(),
            Component.translatable("options.worldOptions.game_mode.disabled.tooltip").getString(),
            Component.translatable("selectWorld.allowCommands").getString(),
            Component.translatable("options.worldOptions.allow_commands.tooltip").getString(),
            Component.translatable("options.worldOptions.allow_commands.disabled.tooltip").getString(),
            Component.translatable("options.worldOptions.allow_commands.disabled.demo.tooltip").getString(),
            cleanCaption(Component.translatable("editGamerule.inGame.button").getString()),
            Component.translatable("rodel_ui.world_options.gamerules.desc").getString(),
            Component.translatable("rodel_ui.settings.appearance.open").getString(),
            Component.translatable("editGamerule.inGame.disabled.tooltip").getString(),
            Component.translatable("editGamerule.inGame.disabled.hardcore.tooltip").getString(),
            cleanCaption(Component.translatable("restrictions_screen.button").getString()),
            Component.translatable("rodel_ui.world_options.restrictions.desc").getString(),
            Component.translatable("rodel_ui.settings.appearance.open").getString(),
            Component.translatable("menu.multiplayerOptions.lan").getString(),
            Component.translatable("rodel_ui.world_options.scope.desc").getString(),
            Component.translatable("lanServer.port").getString(),
            Component.translatable("rodel_ui.world_options.port.desc").getString(),
            Component.translatable("lanServer.port").getString(),
            Component.translatable(
                "lanServer.port.invalid",
                WorldOptionsState.PORT_MIN,
                WorldOptionsState.PORT_MAX
            ).getString(),
            Component.translatable(
                "lanServer.port.unavailable",
                WorldOptionsState.PORT_MIN,
                WorldOptionsState.PORT_MAX
            ).getString(),
            Component.translatable("options.worldOptions.guest.command_access").getString(),
            Component.translatable("options.worldOptions.guest.command_access.tooltip").getString(),
            Component.translatable("options.worldOptions.guest.command_access.disabled.scope.tooltip").getString(),
            Component.translatable("options.worldOptions.guest.command_access.disabled.commands.tooltip").getString(),
            Component.translatable("options.worldOptions.guest.force_game_mode").getString(),
            Component.translatable("options.worldOptions.guest.force_game_mode.on.tooltip").getString(),
            Component.translatable("options.worldOptions.guest.force_game_mode.off.tooltip").getString(),
            Component.translatable("options.worldOptions.guest.force_game_mode.off.scope.tooltip").getString(),
            Component.translatable("options.worldOptions.guest.force_game_mode.off.hardcore.tooltip").getString(),
            Component.translatable("options.worldOptions.guest.force_game_mode.off.commands.tooltip").getString(),
            CommonComponents.OPTION_ON.getString(),
            CommonComponents.OPTION_OFF.getString(),
            Component.translatable("rodel_ui.theme.light").getString(),
            Component.translatable("rodel_ui.theme.dark").getString(),
            Component.translatable("rodel_ui.world_options.status.unsaved").getString(),
            Component.translatable("rodel_ui.world_options.status.clean").getString(),
            Component.translatable("gameMode.hardcore").getString(),
            diffLabels,
            modeLabels,
            scopeLabels,
            scopeTooltips
        );
    }

    private static String cleanCaption(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.strip();
        if (trimmed.endsWith("...")) {
            return trimmed.substring(0, trimmed.length() - 3).stripTrailing();
        }
        if (trimmed.endsWith("…")) {
            return trimmed.substring(0, trimmed.length() - 1).stripTrailing();
        }
        return trimmed;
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

    private static DifficultyOption toDifficultyOption(Difficulty diff) {
        return switch (diff) {
            case PEACEFUL -> DifficultyOption.PEACEFUL;
            case EASY -> DifficultyOption.EASY;
            case NORMAL -> DifficultyOption.NORMAL;
            case HARD -> DifficultyOption.HARD;
        };
    }

    private static Difficulty fromDifficultyOption(DifficultyOption opt) {
        return switch (opt) {
            case PEACEFUL -> Difficulty.PEACEFUL;
            case EASY -> Difficulty.EASY;
            case NORMAL -> Difficulty.NORMAL;
            case HARD -> Difficulty.HARD;
        };
    }

    private static GameModeOption toGameModeOption(GameType type) {
        return switch (type) {
            case SURVIVAL -> GameModeOption.SURVIVAL;
            case CREATIVE -> GameModeOption.CREATIVE;
            case ADVENTURE -> GameModeOption.ADVENTURE;
            case SPECTATOR -> GameModeOption.SPECTATOR;
        };
    }

    private static GameType fromGameModeOption(GameModeOption opt) {
        return switch (opt) {
            case SURVIVAL -> GameType.SURVIVAL;
            case CREATIVE -> GameType.CREATIVE;
            case ADVENTURE -> GameType.ADVENTURE;
            case SPECTATOR -> GameType.SPECTATOR;
        };
    }

    private static MultiplayerScopeOption toScopeOption(MinecraftServer.MultiplayerScope scope) {
        return scope == MinecraftServer.MultiplayerScope.LAN
            ? MultiplayerScopeOption.LAN
            : MultiplayerScopeOption.OFF;
    }

    private static MinecraftServer.MultiplayerScope fromScopeOption(MultiplayerScopeOption opt) {
        return opt == MultiplayerScopeOption.LAN
            ? MinecraftServer.MultiplayerScope.LAN
            : MinecraftServer.MultiplayerScope.OFF;
    }
}
