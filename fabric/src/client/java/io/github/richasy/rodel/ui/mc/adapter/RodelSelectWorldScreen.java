package io.github.richasy.rodel.ui.mc.adapter;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.datafixers.util.Pair;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.mc.render.TextureRegistry;
import io.github.richasy.rodel.ui.mc.render.diorama.WorldDioramaRenderer;
import io.github.richasy.rodel.ui.screens.worlds.WorldEntryModel;
import io.github.richasy.rodel.ui.screens.worlds.WorldFilterMode;
import io.github.richasy.rodel.ui.screens.worlds.WorldHubState;
import io.github.richasy.rodel.ui.screens.worlds.WorldHubStrings;
import io.github.richasy.rodel.ui.screens.worlds.WorldHubView;
import io.github.richasy.rodel.ui.screens.worlds.WorldSortMode;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.nbt.NbtException;
import net.minecraft.nbt.ReportedNbtException;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageException;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import net.minecraft.world.level.validation.ContentValidationException;
import net.minecraft.world.level.validation.ForbiddenSymlinkInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Thin Minecraft 26.3 Fabric client adapter powering the Singleplayer World Hub.
 * Asynchronously reads world summaries and validated {@code icon.png} assets, registers
 * {@link FaviconTexture} icons in {@link TextureRegistry} with deterministic release on
 * reload and {@link #removed()} to guarantee zero Vulkan leaks, and bridges all world
 * lifecycle operations directly to Minecraft's native storage and open flows.
 */
public final class RodelSelectWorldScreen extends RodelBackdropScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");

    private record LoadedIcon(String registryId, FaviconTexture texture) {}

    private record LoadBatch(List<LevelSummary> summaries, Map<String, byte[]> iconBytes) {}

    private final Screen parentScreen;
    private final Map<String, LevelSummary> summariesById = new LinkedHashMap<>();
    private final Map<String, LoadedIcon> loadedIcons = new LinkedHashMap<>();

    private WorldHubState state;
    private long loadGeneration;
    private boolean disposed;
    private boolean hasLoadedOnce;
    private boolean pendingReturnFromFullscreenBlur;
    private boolean shortcutsRegistered;

    public RodelSelectWorldScreen(Screen parent) {
        super(Component.translatable("selectWorld.title"), parent);
        this.parentScreen = parent;
    }

    public WorldHubState state() {
        return state;
    }

    /**
     * Marks the next reopen of this screen as returning from another full-screen blurred workbench
     * (such as {@link RodelCreateWorldScreen}) so the backdrop curtain remains continuously expanded
     * while the foreground layers glide smoothly into place.
     */
    public void prepareReturnFromFullscreenBlur() {
        this.pendingReturnFromFullscreenBlur = true;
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
        }
        if (parentScreen instanceof RodelTitleScreen titleScreen) {
            titleScreen.setThemeMode(mode, false);
        }
        host.transitionTheme(host.resolveTheme(minecraft, mode));
        if (state != null) {
            state.syncView();
        }
    }

    public void toggleTheme() {
        ThemeMode cur = state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();
        setThemeMode(cur == ThemeMode.DARK ? ThemeMode.LIGHT : ThemeMode.DARK);
    }

    @Override
    protected ThemeMode themeMode() {
        return state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();
    }

    @Override
    protected void init() {
        boolean reuseLoaded = !disposed && hasLoadedOnce && state != null && !state.loading().get();
        List<WorldEntryModel> preservedWorlds = reuseLoaded ? state.worlds().get() : List.of();
        String preservedError = reuseLoaded ? state.loadError().get() : "";
        disposed = false;
        String preservedSelection = state != null ? state.selectedLevelId().get() : "";
        String preservedSearch = state != null ? state.searchQuery().get() : "";
        WorldSortMode preservedSort = state != null ? state.sortMode().get() : WorldSortMode.RECENT;
        WorldFilterMode preservedFilter = state != null ? state.filterMode().get() : WorldFilterMode.ALL;
        ThemeMode preservedTheme = state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();

        state = buildState(preservedWorlds, preservedSelection, !reuseLoaded, preservedTheme);
        state.setLoadError(preservedError);
        state.searchQuery().set(preservedSearch);
        state.sortMode().set(preservedSort);
        state.filterMode().set(preservedFilter);

        super.init();
        if (pendingReturnFromFullscreenBlur && uiRoot().rootNode() instanceof Box root) {
            pendingReturnFromFullscreenBlur = false;
            WorldHubView.playEntrance(root, uiRoot().motion(), isHighContrast(), true);
        }
        if (!reuseLoaded) {
            reloadWorlds();
        }
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = buildState(List.of(), "", true, RodelUiConfig.get().preferredThemeMode());
        }
        return WorldHubView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        boolean preserveCurtain = pendingReturnFromFullscreenBlur;
        pendingReturnFromFullscreenBlur = false;
        WorldHubView.playEntrance(root, uiRoot().motion(), isHighContrast(), preserveCurtain);
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered) {
            shortcutsRegistered = true;
            uiRoot().shortcuts().register(KeyCode.F, KeyCode.MOD_CONTROL, () -> {
                if (uiRoot().findById("world-hub-search") instanceof TextInput search) {
                    uiRoot().focus(search);
                    search.selectAll();
                }
            });
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (host.keyPressed(event)) {
            return true;
        }
        if (event.isEscape()) {
            if (state != null && !state.searchQuery().get().isEmpty()) {
                state.searchQuery().set("");
                if (uiRoot().findById("world-hub-search") instanceof TextInput search) {
                    search.clear();
                }
                state.syncView();
                return true;
            }
            if (shouldCloseOnEsc()) {
                onClose();
                return true;
            }
        }
        return false;
    }

    @Override
    public void onClose() {
        handoffFullscreenBlurReturn(parentScreen, "world-hub-backdrop");
        super.onClose();
    }

    @Override
    public void removed() {
        disposed = true;
        hasLoadedOnce = false;
        loadGeneration++;
        disposeWorldIcons();
        WorldDioramaRenderer.get().releaseSessionResources();
        super.removed();
    }

    @Override
    protected String inspectorTelemetry() {
        int count = state != null ? state.worlds().get().size() : 0;
        return "RodelSelectWorldScreen · Worlds: " + count + " · Theme: " + themeMode();
    }

    public void reloadWorlds() {
        if (minecraft == null || state == null) {
            return;
        }
        final long gen = ++loadGeneration;
        state.loading().set(true);
        state.setLoadError("");
        state.syncView();

        LevelStorageSource levelSource = minecraft.getLevelSource();
        LevelStorageSource.LevelCandidates candidates;
        try {
            candidates = levelSource.findLevelCandidates();
        } catch (LevelStorageException e) {
            LOGGER.error("Couldn't load level list", e);
            disposeWorldIcons();
            summariesById.clear();
            state.loading().set(false);
            state.setLoadError(e.getMessageComponent().getString());
            state.worlds().set(List.of());
            state.syncView();
            return;
        }

        CompletableFuture<List<LevelSummary>> summariesFuture = levelSource.loadLevelSummaries(candidates);
        summariesFuture
            .thenApplyAsync(
                summaries -> new LoadBatch(summaries, readValidatedIcons(summaries)),
                Util.backgroundExecutor()
            )
            .whenCompleteAsync((batch, error) -> {
                if (disposed || gen != loadGeneration || state == null) {
                    return;
                }
                if (error != null) {
                    Throwable cause = error.getCause() != null ? error.getCause() : error;
                    LOGGER.error("Failed to load world summaries", cause);
                    disposeWorldIcons();
                    summariesById.clear();
                    state.loading().set(false);
                    String msg = cause instanceof LevelStorageException lse
                        ? lse.getMessageComponent().getString()
                        : (cause.getMessage() != null ? cause.getMessage() : tr("selectWorld.load_folder_access"));
                    state.setLoadError(msg);
                    state.worlds().set(List.of());
                    state.syncView();
                    return;
                }
                applyLoadedWorlds(gen, batch);
            }, minecraft);
    }

    private void applyLoadedWorlds(long generation, LoadBatch batch) {
        disposeWorldIcons();
        summariesById.clear();

        WorldHubStrings strings = state.strings();
        List<WorldEntryModel> entries = new ArrayList<>(batch.summaries().size());
        java.util.UUID clientUuid = (minecraft != null && minecraft.getUser() != null)
            ? minecraft.getUser().getProfileId()
            : null;
        WorldDioramaRenderer dioramaRenderer = WorldDioramaRenderer.get();
        for (LevelSummary summary : batch.summaries()) {
            String levelId = summary.getLevelId();
            summariesById.put(levelId, summary);

            TextureHandle iconHandle = null;
            byte[] iconData = batch.iconBytes().get(levelId);
            if (iconData != null && minecraft != null) {
                iconHandle = uploadWorldIcon(levelId, generation, iconData);
            }
            WorldEntryModel entry = toEntryModel(summary, iconHandle, strings);
            entries.add(entry);
            if (minecraft != null) {
                Path worldDir = minecraft.getLevelSource().getLevelPath(levelId);
                dioramaRenderer.registerWorld(
                    levelId,
                    worldDir,
                    entry.lastPlayedEpochMs(),
                    entry.gameModeId(),
                    entry.hardcore(),
                    clientUuid
                );
            }
        }

        state.loading().set(false);
        state.setLoadError("");
        state.worlds().set(entries);
        hasLoadedOnce = true;
        state.syncView();
    }

    private TextureHandle uploadWorldIcon(String levelId, long generation, byte[] pngBytes) {
        FaviconTexture favicon = FaviconTexture.forWorld(minecraft.getTextureManager(), levelId);
        NativeImage image = null;
        try (ByteArrayInputStream in = new ByteArrayInputStream(pngBytes)) {
            image = NativeImage.read(in);
            if (image.getWidth() != 64 || image.getHeight() != 64) {
                LOGGER.warn(
                    "Skipping non-64x64 icon ({}x{}) for world {}",
                    image.getWidth(),
                    image.getHeight(),
                    levelId
                );
                image.close();
                image = null;
                if (!favicon.isClosed()) {
                    favicon.close();
                }
                return null;
            }
            NativeImage toUpload = image;
            image = null;
            favicon.upload(toUpload);
            String registryId = "rodel_ui:world_icon/" + levelId + "/" + generation;
            TextureRegistry.register(registryId, favicon.textureLocation());
            loadedIcons.put(levelId, new LoadedIcon(registryId, favicon));
            return new TextureHandle(registryId, 64, 64);
        } catch (Throwable t) {
            LOGGER.warn("Invalid icon for world {}", levelId, t);
            if (image != null) {
                image.close();
            }
            if (!favicon.isClosed()) {
                favicon.close();
            }
            return null;
        }
    }

    private void disposeWorldIcons() {
        for (LoadedIcon loaded : loadedIcons.values()) {
            TextureRegistry.unregister(loaded.registryId());
            if (!loaded.texture().isClosed()) {
                loaded.texture().close();
            }
        }
        loadedIcons.clear();
    }

    private Map<String, byte[]> readValidatedIcons(List<LevelSummary> summaries) {
        Map<String, byte[]> result = new LinkedHashMap<>();
        if (minecraft == null || summaries == null) {
            return result;
        }
        for (LevelSummary summary : summaries) {
            Path iconPath = validateIconFile(summary.getIcon());
            if (iconPath != null && Files.isRegularFile(iconPath)) {
                try {
                    result.put(summary.getLevelId(), Files.readAllBytes(iconPath));
                } catch (IOException e) {
                    LOGGER.warn("Failed to read icon bytes for world {}", summary.getLevelId(), e);
                }
            }
        }
        return result;
    }

    private Path validateIconFile(Path iconFile) {
        if (iconFile == null || minecraft == null) {
            return null;
        }
        try {
            BasicFileAttributes attrs = Files.readAttributes(
                iconFile,
                BasicFileAttributes.class,
                LinkOption.NOFOLLOW_LINKS
            );
            if (attrs.isSymbolicLink()) {
                List<ForbiddenSymlinkInfo> issues = minecraft.directoryValidator().validateSymlink(iconFile);
                if (!issues.isEmpty()) {
                    LOGGER.warn("{}", ContentValidationException.getMessage(iconFile, issues));
                    return null;
                }
                attrs = Files.readAttributes(iconFile, BasicFileAttributes.class);
            }
            return attrs.isRegularFile() ? iconFile : null;
        } catch (NoSuchFileException ignored) {
            return null;
        } catch (IOException e) {
            LOGGER.error("Could not validate world icon symlink {}", iconFile, e);
            return null;
        }
    }

    private WorldEntryModel toEntryModel(LevelSummary summary, TextureHandle iconHandle, WorldHubStrings strings) {
        String levelId = summary.getLevelId();
        String levelName = summary.getLevelName();
        long lastPlayed = summary.getLastPlayed();
        String formattedLastPlayed = lastPlayed != -1L
            ? WorldSelectionList.DATE_FORMAT.format(
                ZonedDateTime.ofInstant(Instant.ofEpochMilli(lastPlayed), ZoneId.systemDefault())
            )
            : strings.neverPlayedLabel();

        boolean hasSettings = summary.getSettings() != null;
        boolean hasVersion = summary.levelVersion() != null;

        boolean hardcore = hasSettings && summary.isHardcore();
        String gameModeId;
        String gameModeLabel;
        if (!hasSettings) {
            gameModeId = "unknown";
            gameModeLabel = summary.getInfo().getString();
        } else if (hardcore) {
            gameModeId = "hardcore";
            gameModeLabel = tr("gameMode.hardcore");
        } else {
            GameType type = summary.getGameMode();
            gameModeId = type.getName();
            gameModeLabel = type.getShortDisplayName().getString();
        }

        boolean commandsAllowed = hasSettings && summary.hasCommands();
        String versionName = hasVersion
            ? summary.getWorldVersionName().getString()
            : tr("selectWorld.versionUnknown");
        boolean compatible = !hasVersion || summary.isCompatible();
        boolean downgrade = hasVersion && summary.isDowngrade();
        boolean requiresUpgrade = hasVersion && (
            summary.requiresFileFixing()
                || summary.backupStatus() == LevelSummary.BackupStatus.UPGRADE_TO_SNAPSHOT
                || summary.backupStatus() == LevelSummary.BackupStatus.FILE_FIXING_REQUIRED
        );

        String keywords = levelName + " " + levelId + " " + versionName + " " + gameModeId + " " + gameModeLabel
            + (commandsAllowed ? " commands cheats" : "")
            + (summary.isExperimental() ? " experimental" : "");

        return new WorldEntryModel(
            levelId,
            levelName,
            lastPlayed,
            formattedLastPlayed,
            versionName,
            gameModeId,
            gameModeLabel,
            hardcore,
            commandsAllowed,
            summary.isExperimental(),
            summary.isLocked(),
            summary.isDisabled(),
            compatible,
            requiresUpgrade,
            downgrade,
            summary.primaryActionMessage().getString(),
            summary.primaryActionActive(),
            summary.canEdit(),
            summary.canRecreate(),
            summary.canDelete(),
            iconHandle,
            keywords
        );
    }

    private void playWorld(String levelId) {
        if (minecraft == null) {
            return;
        }
        LevelSummary summary = summariesById.get(levelId);
        if (summary == null || !summary.primaryActionActive()) {
            return;
        }
        if (summary instanceof LevelSummary.SymlinkLevelSummary) {
            showSymlinkWarningModal();
            return;
        }
        minecraft.createWorldOpenFlows().openWorld(levelId, () -> minecraft.gui.setScreen(this));
    }

    private void renameWorld(String levelId, String newName) {
        if (minecraft == null || newName == null || newName.isBlank()) {
            return;
        }
        String trimmed = newName.trim();
        boolean renamed = false;
        try (LevelStorageSource.LevelStorageAccess access = minecraft.getLevelSource().validateAndCreateAccess(levelId)) {
            access.renameLevel(trimmed);
            renamed = true;
        } catch (ContentValidationException e) {
            LOGGER.warn("{}", e.getMessage());
            showSymlinkWarningModal();
            return;
        } catch (IOException | NbtException | ReportedNbtException e) {
            LOGGER.error("Failed to rename world {}", levelId, e);
            SystemToast.onWorldAccessFailure(minecraft, levelId);
        }
        // Reload AFTER LevelStorageAccess closes so session.lock is fully released before scanning.
        if (renamed || !disposed) {
            reloadWorlds();
        }
    }

    private void backupWorld(String levelId) {
        if (minecraft == null) {
            return;
        }
        LevelStorageSource.LevelStorageAccess access;
        try {
            access = minecraft.getLevelSource().validateAndCreateAccess(levelId);
        } catch (ContentValidationException e) {
            LOGGER.warn("{}", e.getMessage());
            showSymlinkWarningModal();
            return;
        } catch (IOException e) {
            LOGGER.error("Failed to access world {} for backup", levelId, e);
            SystemToast.onWorldAccessFailure(minecraft, levelId);
            return;
        }

        LevelSummary summary = summariesById.get(levelId);
        String displayName = summary != null ? summary.getLevelName() : levelId;
        WorldBackupRunner.run(minecraft, uiRoot(), access, displayName, true, null);
    }

    private void openWorldFolder(String levelId) {
        if (minecraft == null) {
            return;
        }
        Path path = minecraft.getLevelSource().getLevelPath(levelId);
        Blaze3D.openPath(path);
    }

    private void openAdvancedEdit(String levelId) {
        if (minecraft == null) {
            return;
        }
        LevelStorageSource.LevelStorageAccess access;
        try {
            access = minecraft.getLevelSource().validateAndCreateAccess(levelId);
        } catch (ContentValidationException e) {
            LOGGER.warn("{}", e.getMessage());
            showSymlinkWarningModal();
            return;
        } catch (IOException e) {
            LOGGER.error("Failed to access level {}", levelId, e);
            SystemToast.onWorldAccessFailure(minecraft, levelId);
            return;
        }

        LevelSummary summary = summariesById.get(levelId);
        String subtitle = "";
        if (summary != null) {
            String ver = summary.levelVersion() != null ? summary.getWorldVersionName().getString() : "";
            String mode = summary.getSettings() != null
                ? (summary.isHardcore() ? tr("gameMode.hardcore") : summary.getGameMode().getShortDisplayName().getString())
                : "";
            subtitle = (!ver.isEmpty() && !mode.isEmpty()) ? (ver + " · " + mode) : (ver.isEmpty() ? mode : ver);
        }

        try {
            RodelEditWorldScreen editScreen = RodelEditWorldScreen.open(
                access,
                subtitle,
                edited -> {
                    access.safeClose();
                    prepareReturnFromFullscreenBlur();
                    minecraft.gui.setScreen(this);
                },
                true
            );
            minecraft.gui.setScreen(editScreen);
        } catch (IOException | NbtException | ReportedNbtException e) {
            access.safeClose();
            LOGGER.error("Failed to load world data {}", levelId, e);
            SystemToast.onWorldAccessFailure(minecraft, levelId);
        }
    }

    private void recreateWorld(String levelId) {
        if (minecraft == null) {
            return;
        }
        try (LevelStorageSource.LevelStorageAccess access = minecraft.getLevelSource().validateAndCreateAccess(levelId)) {
            Pair<LevelSettings, WorldCreationContext> pair = minecraft.createWorldOpenFlows().recreateWorldData(access);
            LevelSettings settings = pair.getFirst();
            WorldCreationContext context = pair.getSecond();
            context.validate();
            Path tempPacks = CreateWorldScreen.createTempDataPackDirFromExistingWorld(
                access.getLevelPath(LevelResource.DATAPACK_DIR),
                minecraft
            );
            if (context.options().isOldCustomizedWorld()) {
                minecraft.gui.setScreen(new RodelConfirmScreen(
                    proceed -> {
                        if (proceed) {
                            RodelCreateWorldScreen.preserveFullscreenBlurOnNextOpen();
                            minecraft.gui.setScreen(CreateWorldScreen.createFromExisting(
                                minecraft,
                                () -> {
                                    prepareReturnFromFullscreenBlur();
                                    minecraft.gui.setScreen(this);
                                },
                                settings,
                                context,
                                tempPacks
                            ));
                        } else {
                            deleteTempDirectoryQuietly(tempPacks);
                            prepareReturnFromFullscreenBlur();
                            minecraft.gui.setScreen(this);
                        }
                    },
                    Component.translatable("selectWorld.recreate.customized.title"),
                    Component.translatable("selectWorld.recreate.customized.text"),
                    CommonComponents.GUI_PROCEED,
                    CommonComponents.GUI_CANCEL,
                    false,
                    true,
                    true,
                    null,
                    null,
                    IconId.WARNING
                ));
            } else {
                RodelCreateWorldScreen.preserveFullscreenBlurOnNextOpen();
                minecraft.gui.setScreen(CreateWorldScreen.createFromExisting(
                    minecraft,
                    () -> {
                        prepareReturnFromFullscreenBlur();
                        minecraft.gui.setScreen(this);
                    },
                    settings,
                    context,
                    tempPacks
                ));
            }
        } catch (ContentValidationException e) {
            LOGGER.warn("{}", e.getMessage());
            showSymlinkWarningModal();
        } catch (Exception e) {
            LOGGER.error("Unable to recreate world {}", levelId, e);
            WorldBackupRunner.showAlertModal(
                uiRoot(),
                "world-recreate-error-modal",
                IconId.WARNING,
                tr("selectWorld.recreate.error.title"),
                tr("selectWorld.recreate.error.text"),
                CommonComponents.GUI_OK.getString()
            );
        }
    }

    private void showSymlinkWarningModal() {
        WorldBackupRunner.showAlertModal(
            uiRoot(),
            "world-symlink-warning-modal",
            IconId.WARNING,
            tr("symlink_warning.title"),
            tr("symlink_warning.message.world"),
            CommonComponents.GUI_BACK.getString()
        );
    }

    private void deleteWorld(String levelId) {
        if (minecraft == null) {
            return;
        }
        try (LevelStorageSource.LevelStorageAccess access = minecraft.getLevelSource().createAccess(levelId)) {
            access.deleteLevel();
        } catch (IOException e) {
            LOGGER.error("Failed to delete world {}", levelId, e);
            SystemToast.onWorldDeleteFailure(minecraft, levelId);
        }
        reloadWorlds();
    }

    private void createNewWorld() {
        if (minecraft == null) {
            return;
        }
        RodelCreateWorldScreen.preserveFullscreenBlurOnNextOpen();
        RodelCreateWorldScreen.openFresh(minecraft, () -> {
            prepareReturnFromFullscreenBlur();
            minecraft.gui.setScreen(this);
        });
    }

    private WorldHubState buildState(
        List<WorldEntryModel> initialWorlds,
        String selectedLevelId,
        boolean initialLoading,
        ThemeMode themeMode
    ) {
        String versionLine = SharedConstants.getCurrentVersion().name() + " · " + detectBackendLabel();
        return new WorldHubState(
            initialWorlds,
            selectedLevelId,
            initialLoading,
            themeMode,
            versionLine,
            this::onClose,
            this::reloadWorlds,
            this::createNewWorld,
            this::playWorld,
            this::renameWorld,
            this::backupWorld,
            this::openWorldFolder,
            this::openAdvancedEdit,
            this::recreateWorld,
            this::deleteWorld,
            buildLocalizedStrings()
        );
    }

    private static String detectBackendLabel() {
        String name = RodelPipelines.backendName();
        if (name.toLowerCase(Locale.ROOT).contains("vulkan")) {
            return "Vulkan";
        }
        if (name.toLowerCase(Locale.ROOT).contains("opengl")) {
            return "OpenGL";
        }
        return name;
    }

    private WorldHubStrings buildLocalizedStrings() {
        EnumMap<WorldSortMode, String> sorts = new EnumMap<>(WorldSortMode.class);
        sorts.put(WorldSortMode.RECENT, tr("rodel_ui.worlds.sort.recent"));
        sorts.put(WorldSortMode.NAME, tr("rodel_ui.worlds.sort.name"));
        sorts.put(WorldSortMode.VERSION, tr("rodel_ui.worlds.sort.version"));
        sorts.put(WorldSortMode.GAMEMODE, tr("rodel_ui.worlds.sort.gamemode"));

        EnumMap<WorldFilterMode, String> filters = new EnumMap<>(WorldFilterMode.class);
        filters.put(WorldFilterMode.ALL, tr("rodel_ui.worlds.filter.all"));
        filters.put(WorldFilterMode.SURVIVAL, tr("selectWorld.gameMode.survival"));
        filters.put(WorldFilterMode.CREATIVE, tr("selectWorld.gameMode.creative"));
        filters.put(WorldFilterMode.HARDCORE, tr("selectWorld.gameMode.hardcore"));

        return new WorldHubStrings(
            tr("selectWorld.title"),
            tr("gui.back"),
            tr("rodel_ui.worlds.search_placeholder"),
            tr("rodel_ui.settings.clear_search"),
            tr("selectWorld.create"),
            tr("rodel_ui.worlds.quick_play"),
            tr("rodel_ui.worlds.manage"),
            tr("rodel_ui.worlds.count"),
            tr("rodel_ui.worlds.filtered_count"),
            tr("rodel_ui.worlds.other_worlds"),
            sorts,
            filters,
            tr("selectWorld.loading_list"),
            tr("rodel_ui.worlds.load_error.title"),
            tr("rodel_ui.worlds.retry"),
            tr("rodel_ui.worlds.empty.title"),
            tr("rodel_ui.worlds.empty.desc"),
            tr("rodel_ui.worlds.no_matches.title"),
            tr("rodel_ui.worlds.no_matches.desc"),
            tr("rodel_ui.worlds.folder_path"),
            tr("rodel_ui.worlds.details.last_played"),
            tr("rodel_ui.worlds.details.never_played"),
            tr("rodel_ui.worlds.badge.commands"),
            tr("rodel_ui.worlds.badge.experimental"),
            tr("rodel_ui.worlds.badge.locked"),
            tr("rodel_ui.worlds.badge.upgrade"),
            tr("rodel_ui.worlds.badge.downgrade"),
            tr("rodel_ui.worlds.badge.incompatible"),
            tr("rodel_ui.worlds.warning.locked.title"),
            tr("rodel_ui.worlds.warning.locked.desc"),
            tr("rodel_ui.worlds.warning.downgrade.title"),
            tr("rodel_ui.worlds.warning.downgrade.desc"),
            tr("rodel_ui.worlds.warning.upgrade.title"),
            tr("rodel_ui.worlds.warning.upgrade.desc"),
            tr("rodel_ui.worlds.warning.incompatible.title"),
            tr("rodel_ui.worlds.warning.incompatible.desc"),
            tr("rodel_ui.worlds.action.rename"),
            tr("selectWorld.edit.backup"),
            tr("selectWorld.edit.openFolder"),
            tr("selectWorld.recreate"),
            RodelBackdropScreen.cleanCaption(tr("rodel_ui.worlds.action.more_edit")),
            tr("selectWorld.delete"),
            tr("rodel_ui.worlds.rename.title"),
            tr("rodel_ui.worlds.rename.subtitle"),
            tr("selectWorld.enterName"),
            tr("rodel_ui.worlds.rename.placeholder"),
            tr("rodel_ui.worlds.rename.empty_error"),
            tr("rodel_ui.worlds.rename.confirm"),
            tr("selectWorld.deleteQuestion"),
            tr("rodel_ui.worlds.delete.warning_title"),
            tr("rodel_ui.worlds.delete.warning_desc"),
            tr("selectWorld.deleteButton"),
            tr("gui.cancel")
        );
    }

    private static void deleteTempDirectoryQuietly(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (var stream = Files.walk(dir)) {
            stream.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // Best-effort cleanup for cancelled recreate temp packs.
                }
            });
        } catch (IOException | java.io.UncheckedIOException ignored) {
            // Best-effort cleanup.
        }
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static void saveConfigQuietly(RodelUiConfig cfg) {
        try {
            cfg.save();
        } catch (IOException e) {
            LOGGER.warn("Failed to persist Rodel UI config", e);
        }
    }
}
