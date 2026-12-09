package io.github.richasy.rodel.ui.mc.adapter;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.TextureRegistry;
import io.github.richasy.rodel.ui.screens.packs.PackEntryModel;
import io.github.richasy.rodel.ui.screens.packs.PackManagerState;
import io.github.richasy.rodel.ui.screens.packs.PackManagerStrings;
import io.github.richasy.rodel.ui.screens.packs.PackManagerView;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackDetector;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.util.Util;
import net.minecraft.world.level.validation.ContentValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Thin Minecraft 26.3 Fabric client adapter powering the Dual-Pane Resource &amp; Data Pack Manager.
 * Wraps real {@link PackSelectionModel}, loads pack {@code pack.png} icons with deterministic
 * GPU texture cleanup, watches {@code packDir} for live filesystem additions, and supports OS
 * drag-and-drop via {@link #onFilesDrop(List)}.
 */
public final class RodelPackSelectionScreen extends RodelBackdropScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");
    private static final Identifier DEFAULT_ICON = Identifier.withDefaultNamespace("textures/misc/unknown_pack.png");
    private static final long RELOAD_COOLDOWN_TICKS = 20L;

    private final PackRepository repository;
    private final Consumer<PackRepository> output;
    private final Path packDir;
    private final Screen parentScreen;
    private final List<String> initialSelectedIds;
    private final Map<String, TrackedPackIcon> packIcons = new LinkedHashMap<>();
    private final Map<String, PackSelectionModel.Entry> availableById = new LinkedHashMap<>();
    private final Map<String, PackSelectionModel.Entry> selectedById = new LinkedHashMap<>();

    private PackSelectionModel model;
    private WatchService directoryWatcher;
    private long ticksToReload;
    private int iconGeneration;
    private PackManagerState state;
    private boolean initialized;
    private boolean committed;
    private boolean shortcutsRegistered;

    public RodelPackSelectionScreen(
        PackRepository repository,
        Consumer<PackRepository> output,
        Path packDir,
        Component title
    ) {
        this(repository, output, packDir, title, null);
    }

    public RodelPackSelectionScreen(
        PackRepository repository,
        Consumer<PackRepository> output,
        Path packDir,
        Component title,
        Screen parent
    ) {
        super(title, parent);
        this.repository = repository;
        this.output = output;
        this.packDir = packDir;
        this.parentScreen = parent;
        this.initialSelectedIds = List.copyOf(repository.getSelectedIds());
    }

    public PackManagerState state() {
        return state;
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
        } else if (parentScreen instanceof RodelSettingsScreen settingsScreen) {
            settingsScreen.setThemeMode(mode);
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
        String preservedSearch = state != null ? state.searchQuery().get() : "";
        String preservedFocus = state != null ? state.focusedPackId().get() : "";
        ThemeMode preservedTheme = state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();

        if (!initialized) {
            initialized = true;
            model = new PackSelectionModel(
                ignored -> syncPacksToState(true),
                this::getOrLoadPackIcon,
                repository,
                output
            );
            openDirectoryWatcher();
            model.findNewPacks();
        }

        state = buildState(preservedTheme);
        state.searchQuery().set(preservedSearch);
        state.focusedPackId().set(preservedFocus);
        syncPacksToState(false);

        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            if (!initialized) {
                initialized = true;
                model = new PackSelectionModel(
                    ignored -> syncPacksToState(true),
                    this::getOrLoadPackIcon,
                    repository,
                    output
                );
                openDirectoryWatcher();
                model.findNewPacks();
            }
            state = buildState(RodelUiConfig.get().preferredThemeMode());
            syncPacksToState(false);
        }
        return PackManagerView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        PackManagerView.playEntrance(
            root,
            uiRoot().motion(),
            isHighContrast(),
            shouldPreserveBackdropCurtain(parentScreen)
        );
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered) {
            shortcutsRegistered = true;
            uiRoot().shortcuts().register(KeyCode.F, KeyCode.MOD_CONTROL, () -> {
                if (uiRoot().findById("packs-search") instanceof TextInput search) {
                    uiRoot().focus(search);
                    search.selectAll();
                }
            });
            uiRoot().shortcuts().register(KeyCode.F5, 0, this::refreshPacks);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (directoryWatcher != null) {
            try {
                if (pollDirectoryChanges()) {
                    ticksToReload = RELOAD_COOLDOWN_TICKS;
                }
            } catch (Exception e) {
                LOGGER.warn("Failed to poll pack directory {}, stopping watcher", packDir, e);
                closeDirectoryWatcher();
            }
        }
        if (ticksToReload > 0L && --ticksToReload == 0L) {
            refreshPacks();
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (host.keyPressed(event)) {
            return true;
        }
        if (event.isEscape()) {
            if (state != null && !state.searchQuery().get().isEmpty()) {
                if (uiRoot().findById("packs-search") instanceof TextInput search) {
                    search.clear();
                }
                state.searchQuery().set("");
                state.syncView();
                return true;
            }
            if (shouldCloseOnEsc()) {
                cancelAndClose();
                return true;
            }
        }
        return false;
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        if (minecraft == null || paths == null || paths.isEmpty() || packDir == null) {
            return;
        }
        List<Path> validPacks = new ArrayList<>();
        boolean rejectedLink = false;
        PackDetector<Path> detector = new PackDetector<>(minecraft.directoryValidator()) {
            @Override
            protected Path createZipPack(Path path) {
                return path;
            }

            @Override
            protected Path createDirectoryPack(Path path) {
                return path;
            }
        };

        for (Path dropped : paths) {
            try {
                Path detected = detector.detectPackResources(dropped);
                if (detected != null) {
                    validPacks.add(detected);
                } else {
                    LOGGER.warn("Dropped path {} does not appear to be a valid pack", dropped);
                }
            } catch (ContentValidationException e) {
                LOGGER.warn("Rejected dropped pack {} due to forbidden link", dropped, e);
                rejectedLink = true;
            } catch (IOException e) {
                LOGGER.warn("Failed to inspect dropped pack {}", dropped, e);
            }
        }

        if (rejectedLink) {
            return;
        }
        if (validPacks.isEmpty()) {
            return;
        }

        boolean copyFailed = copyPacksIntoDirectory(validPacks, packDir);
        if (copyFailed) {
            SystemToast.onPackCopyFailure(minecraft, packDir.toString());
        }
        refreshPacks();
    }

    @Override
    public void onClose() {
        cancelAndClose();
    }

    @Override
    public void removed() {
        closeDirectoryWatcher();
        releaseAllPackIcons();
        availableById.clear();
        selectedById.clear();
        initialized = false;
        super.removed();
    }

    @Override
    protected String inspectorTelemetry() {
        int avail = state != null ? state.availablePacks().get().size() : 0;
        int sel = state != null ? state.selectedPacks().get().size() : 0;
        return "RodelPackSelectionScreen · Available: " + avail
            + " · Selected: " + sel
            + " · Theme: " + themeMode();
    }

    private PackManagerState buildState(ThemeMode themeMode) {
        boolean dataPackMode = isDataPackMode();
        String titleText = getTitle() != null
            ? getTitle().getString()
            : tr(
                dataPackMode ? "dataPack.title" : "resourcePack.title",
                dataPackMode ? "Select Data Packs" : "Select Resource Packs"
            );
        String dirSubtitle = packDir != null && packDir.getFileName() != null ? packDir.getFileName().toString() : "";
        if (dataPackMode && dirSubtitle.toLowerCase(Locale.ROOT).startsWith("mcworld-")) {
            dirSubtitle = "datapacks";
        }
        String eyebrow = dataPackMode
            ? tr("rodel_ui.datapacks.eyebrow", "Data Packs")
            : tr("rodel_ui.packs.eyebrow", "Resources");
        return new PackManagerState(
            titleText,
            dirSubtitle,
            eyebrow,
            List.of(),
            List.of(),
            themeMode,
            this::cancelAndClose,
            this::applyAndClose,
            this::openPackFolder,
            this::refreshPacks,
            this::toggleTheme,
            this::handleSelectPack,
            this::handleUnselectPack,
            this::handleMoveUp,
            this::handleMoveDown,
            buildLocalizedStrings(dataPackMode)
        );
    }

    private boolean isDataPackMode() {
        if (parentScreen instanceof CreateWorldScreen) {
            return true;
        }
        Component title = getTitle();
        if (title != null) {
            Component dataPackTitle = Component.translatable("dataPack.title");
            if (title.equals(dataPackTitle) || title.getString().equals(dataPackTitle.getString())) {
                return true;
            }
        }
        if (packDir != null && packDir.getFileName() != null) {
            String dirName = packDir.getFileName().toString().toLowerCase(Locale.ROOT);
            if (dirName.equals("datapacks") || dirName.startsWith("mcworld-")) {
                return true;
            }
        }
        return false;
    }

    private void applyAndClose() {
        if (committed) {
            return;
        }
        committed = true;
        closeDirectoryWatcher();
        handoffFullscreenBlurReturn(parentScreen, "packs-backdrop");
        if (model != null) {
            model.commit();
        }
        if (minecraft != null && minecraft.gui.screen() == this && parentScreen != null) {
            minecraft.gui.setScreen(parentScreen);
        }
    }

    private void cancelAndClose() {
        closeDirectoryWatcher();
        if (!committed) {
            if (parentScreen != null && minecraft != null) {
                handoffFullscreenBlurReturn(parentScreen, "packs-backdrop");
                repository.setSelected(initialSelectedIds);
                minecraft.gui.setScreen(parentScreen);
                return;
            }
            committed = true;
            handoffFullscreenBlurReturn(parentScreen, "packs-backdrop");
            if (model != null) {
                model.commit();
            }
            return;
        }
        handoffFullscreenBlurReturn(parentScreen, "packs-backdrop");
        super.onClose();
    }

    private void openPackFolder() {
        if (packDir != null) {
            try {
                Files.createDirectories(packDir);
            } catch (IOException e) {
                LOGGER.warn("Failed to ensure pack directory exists: {}", packDir, e);
            }
            Blaze3D.openPath(packDir);
        }
    }

    private void refreshPacks() {
        ticksToReload = 0L;
        releaseAllPackIcons();
        if (model != null) {
            model.findNewPacks();
        }
        syncPacksToState(true);
    }

    private void handleSelectPack(String packId) {
        PackSelectionModel.Entry entry = availableById.get(packId);
        if (entry != null && entry.canSelect()) {
            entry.select();
        }
    }

    private void handleUnselectPack(String packId) {
        PackSelectionModel.Entry entry = selectedById.get(packId);
        if (entry != null && entry.canUnselect()) {
            entry.unselect();
        }
    }

    private void handleMoveUp(String packId) {
        PackSelectionModel.Entry entry = selectedById.get(packId);
        if (entry != null && entry.canMoveUp()) {
            entry.moveUp();
        }
    }

    private void handleMoveDown(String packId) {
        PackSelectionModel.Entry entry = selectedById.get(packId);
        if (entry != null && entry.canMoveDown()) {
            entry.moveDown();
        }
    }

    private void syncPacksToState(boolean triggerViewSync) {
        if (model == null || state == null) {
            return;
        }
        availableById.clear();
        selectedById.clear();

        List<PackEntryModel> availModels = new ArrayList<>();
        model.getUnselected().forEach(entry -> {
            availableById.put(entry.getId(), entry);
            availModels.add(toPackEntryModel(entry, false));
        });

        List<PackEntryModel> selModels = new ArrayList<>();
        model.getSelected().forEach(entry -> {
            selectedById.put(entry.getId(), entry);
            selModels.add(toPackEntryModel(entry, true));
        });

        state.availablePacks().set(availModels);
        state.selectedPacks().set(selModels);
        if (triggerViewSync) {
            state.syncView();
        }
    }

    private PackEntryModel toPackEntryModel(PackSelectionModel.Entry entry, boolean selected) {
        // Trigger PackSelectionModel's icon loader so tracked icon handles are populated cleanly.
        entry.getIconTexture();
        TrackedPackIcon icon = packIcons.get(entry.getId());
        TextureHandle handle = icon != null ? icon.handle : null;

        PackCompatibility compatibility = entry.getCompatibility();
        boolean compatible = compatibility.isCompatible();
        String compatHint = compatible ? "" : stripFormatting(compatibility.getDescription().getString());
        String title = stripFormatting(entry.getTitle().getString());
        String description = stripFormatting(entry.getDescription().getString());
        String sourceLabel = describePackSource(entry.getPackSource());

        return new PackEntryModel(
            entry.getId(),
            title,
            description,
            sourceLabel,
            selected,
            entry.isFixedPosition(),
            entry.isRequired(),
            entry.canSelect(),
            entry.canUnselect(),
            entry.canMoveUp(),
            entry.canMoveDown(),
            compatible,
            compatHint,
            handle,
            entry.getId() + " " + title + " " + description + " " + sourceLabel
        );
    }

    private Identifier getOrLoadPackIcon(Pack pack) {
        TrackedPackIcon cached = packIcons.get(pack.getId());
        if (cached != null) {
            return cached.textureLocation;
        }
        TrackedPackIcon loaded = loadPackIcon(pack);
        packIcons.put(pack.getId(), loaded);
        return loaded.textureLocation;
    }

    private TrackedPackIcon loadPackIcon(Pack pack) {
        if (minecraft == null) {
            return new TrackedPackIcon(null, null, DEFAULT_ICON, null, null);
        }
        try (PackMetadataResources resources = pack.openMetadata()) {
            IoSupplier<InputStream> supplier = resources.getRootResource("pack.png");
            if (supplier == null) {
                return new TrackedPackIcon(null, null, DEFAULT_ICON, null, null);
            }
            try (InputStream stream = supplier.get(); NativeImage image = NativeImage.read(stream)) {
                TextureResources texture = null;
                Identifier location = null;
                String registryKey = null;
                boolean registered = false;
                try {
                    int width = image.getWidth();
                    int height = image.getHeight();
                    String safeName = sanitizePathSegment(pack.getId());
                    String digest = shortSha256(pack.getId());
                    location = Identifier.fromNamespaceAndPath(
                        "rodel_ui",
                        "dynamic/pack_icon/" + safeName + "_" + digest + "_" + iconGeneration
                    );
                    texture = TextureResources.from2dImage(location::toString, image);
                    minecraft.getTextureManager().registerProvider(location, new ExternalTextureProvider(texture));
                    registered = true;
                    registryKey = "rodel_pack_icon:" + location.getPath();
                    TextureRegistry.register(registryKey, location);
                    return new TrackedPackIcon(
                        registryKey,
                        location,
                        location,
                        new TextureHandle(registryKey, width, height),
                        texture
                    );
                } catch (Exception uploadError) {
                    if (registryKey != null) {
                        TextureRegistry.unregister(registryKey);
                    }
                    if (registered && location != null) {
                        minecraft.getTextureManager().release(location);
                    }
                    if (texture != null) {
                        texture.close();
                    }
                    throw uploadError;
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Failed to load pack icon from {}", pack.getId(), e);
            return new TrackedPackIcon(null, null, DEFAULT_ICON, null, null);
        }
    }

    private void releaseAllPackIcons() {
        for (TrackedPackIcon icon : packIcons.values()) {
            if (icon.registryKey != null) {
                TextureRegistry.unregister(icon.registryKey);
            }
            if (icon.dynamicLocation != null && minecraft != null) {
                minecraft.getTextureManager().release(icon.dynamicLocation);
            }
            if (icon.textureResources != null) {
                icon.textureResources.close();
            }
        }
        packIcons.clear();
        iconGeneration++;
    }

    private void openDirectoryWatcher() {
        closeDirectoryWatcher();
        if (packDir == null) {
            return;
        }
        try {
            Files.createDirectories(packDir);
            directoryWatcher = packDir.getFileSystem().newWatchService();
            watchDirectory(packDir);
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(packDir)) {
                for (Path child : stream) {
                    if (Files.isDirectory(child, LinkOption.NOFOLLOW_LINKS)) {
                        watchDirectory(child);
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Failed to watch pack directory {}", packDir, e);
            closeDirectoryWatcher();
        }
    }

    private void watchDirectory(Path dir) throws IOException {
        if (directoryWatcher != null) {
            dir.register(
                directoryWatcher,
                StandardWatchEventKinds.ENTRY_CREATE,
                StandardWatchEventKinds.ENTRY_DELETE,
                StandardWatchEventKinds.ENTRY_MODIFY
            );
        }
    }

    private boolean pollDirectoryChanges() throws IOException {
        if (directoryWatcher == null) {
            return false;
        }
        boolean changed = false;
        WatchKey key;
        while ((key = directoryWatcher.poll()) != null) {
            for (WatchEvent<?> event : key.pollEvents()) {
                changed = true;
                if (key.watchable() == packDir
                    && event.kind() == StandardWatchEventKinds.ENTRY_CREATE
                    && event.context() instanceof Path relative
                ) {
                    Path created = packDir.resolve(relative);
                    if (Files.isDirectory(created, LinkOption.NOFOLLOW_LINKS)) {
                        watchDirectory(created);
                    }
                }
            }
            key.reset();
        }
        return changed;
    }

    private void closeDirectoryWatcher() {
        if (directoryWatcher != null) {
            try {
                directoryWatcher.close();
            } catch (IOException e) {
                LOGGER.debug("Ignoring error closing pack directory watcher", e);
            } finally {
                directoryWatcher = null;
            }
        }
    }

    private static boolean copyPacksIntoDirectory(List<Path> sources, Path targetDir) {
        boolean failed = false;
        try {
            Files.createDirectories(targetDir);
        } catch (IOException e) {
            LOGGER.warn("Failed to create pack directory {}", targetDir, e);
            return true;
        }

        for (Path source : sources) {
            Path parent = source.getParent();
            if (parent == null) {
                failed = true;
                continue;
            }
            try (Stream<Path> walk = Files.walk(source)) {
                List<Path> entries = walk.toList();
                for (Path entry : entries) {
                    try {
                        Util.copyBetweenDirs(parent, targetDir, entry);
                    } catch (IOException e) {
                        LOGGER.warn("Failed to copy pack entry {} to {}", entry, targetDir, e);
                        failed = true;
                    }
                }
            } catch (IOException | java.io.UncheckedIOException e) {
                LOGGER.warn("Failed to walk dropped pack {}", source, e);
                failed = true;
            }
        }
        return failed;
    }

    private static String describePackSource(PackSource source) {
        if (source == PackSource.BUILT_IN) {
            return Component.translatable("pack.source.builtin").getString();
        }
        if (source == PackSource.FEATURE) {
            return Component.translatable("pack.source.feature").getString();
        }
        if (source == PackSource.WORLD) {
            return Component.translatable("pack.source.world").getString();
        }
        if (source == PackSource.SERVER) {
            return Component.translatable("pack.source.server").getString();
        }
        return "";
    }

    private static String shortSha256(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash, 0, 8);
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(value.hashCode());
        }
    }

    private static String sanitizePathSegment(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-') {
                sb.append(c);
            } else if (c >= 'A' && c <= 'Z') {
                sb.append((char) (c + ('a' - 'A')));
            } else {
                sb.append('_');
            }
        }
        return sb.isEmpty() ? "pack" : sb.toString();
    }

    private static String stripFormatting(String raw) {
        if (raw == null) {
            return "";
        }
        String stripped = ChatFormatting.stripFormatting(raw);
        return stripped != null ? stripped : "";
    }

    private static String tr(String key, String fallback) {
        return Component.translatableWithFallback(key, fallback).getString();
    }

    private static PackManagerStrings buildLocalizedStrings(boolean dataPackMode) {
        return new PackManagerStrings(
            CommonComponents.GUI_CANCEL.getString(),
            CommonComponents.GUI_DONE.getString(),
            dataPackMode
                ? tr("rodel_ui.datapacks.search_placeholder", "Search data packs…")
                : tr("rodel_ui.packs.search_placeholder", "Search packs…"),
            Component.translatable("pack.openFolder").getString(),
            Component.translatable("pack.folderInfo").getString(),
            tr("rodel_ui.packs.refresh", "Refresh"),
            dataPackMode
                ? tr("rodel_ui.datapacks.drop_hint.title", "Drag & Drop Data Packs")
                : tr("rodel_ui.packs.drop_hint.title", "Drag & Drop Packs"),
            Component.translatable("pack.dropInfo").getString(),
            Component.translatable("pack.available.title").getString(),
            Component.translatable("pack.selected.title").getString(),
            tr("rodel_ui.packs.priority_hint", "Higher packs take priority"),
            tr("rodel_ui.packs.enable_tooltip", "Enable Pack"),
            tr("rodel_ui.packs.disable_tooltip", "Disable Pack"),
            tr("rodel_ui.packs.move_up_tooltip", "Move Up"),
            tr("rodel_ui.packs.move_down_tooltip", "Move Down"),
            tr("rodel_ui.packs.badge.required", "Required"),
            tr("rodel_ui.packs.badge.incompatible", "Incompatible"),
            dataPackMode
                ? tr("rodel_ui.datapacks.empty_available.title", "No Available Data Packs")
                : tr("rodel_ui.packs.empty_available.title", "No Available Packs"),
            dataPackMode
                ? tr("rodel_ui.datapacks.empty_available.desc", "Drop .zip data packs onto this window or open the pack folder to add more.")
                : tr("rodel_ui.packs.empty_available.desc", "Drop .zip packs onto this window or open the pack folder to add more."),
            dataPackMode
                ? tr("rodel_ui.datapacks.empty_selected.title", "No Active Data Packs")
                : tr("rodel_ui.packs.empty_selected.title", "No Active Packs"),
            dataPackMode
                ? tr("rodel_ui.datapacks.empty_selected.desc", "Enable data packs from the Available pane on the left.")
                : tr("rodel_ui.packs.empty_selected.desc", "Enable packs from the Available pane on the left."),
            dataPackMode
                ? tr("rodel_ui.datapacks.no_results.title", "No Matching Data Packs")
                : tr("rodel_ui.packs.no_results.title", "No Matching Packs"),
            dataPackMode
                ? tr("rodel_ui.datapacks.no_results.desc", "Try a different search keyword or clear your filter.")
                : tr("rodel_ui.packs.no_results.desc", "Try a different search keyword or clear your filter."),
            tr("rodel_ui.settings.clear_search", "Clear Search"),
            tr("rodel_ui.theme.light", "Switch to light theme"),
            tr("rodel_ui.theme.dark", "Switch to dark theme")
        );
    }

    private static void saveConfigQuietly(RodelUiConfig cfg) {
        try {
            cfg.save();
        } catch (IOException e) {
            LOGGER.warn("Failed to persist Rodel UI theme preference", e);
        }
    }

    private record TrackedPackIcon(
        String registryKey,
        Identifier dynamicLocation,
        Identifier textureLocation,
        TextureHandle handle,
        TextureResources textureResources
    ) {}
}
