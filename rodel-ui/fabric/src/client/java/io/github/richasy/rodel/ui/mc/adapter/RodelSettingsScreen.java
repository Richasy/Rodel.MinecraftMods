package io.github.richasy.rodel.ui.mc.adapter;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.MacosUtil;
import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.VideoMode;
import com.mojang.blaze3d.platform.Window;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.KeybindRecorder;
import io.github.richasy.rodel.ui.core.widget.NavRail;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.TabStrip;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveCameraStyle;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveFallbackStrategy;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveTransitionSpeed;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.screens.settings.KeybindEntryModel;
import io.github.richasy.rodel.ui.screens.settings.LanguageEntryModel;
import io.github.richasy.rodel.ui.screens.settings.SettingItemModel;
import io.github.richasy.rodel.ui.screens.settings.SettingItemModel.OptionChoice;
import io.github.richasy.rodel.ui.screens.settings.SettingsCategory;
import io.github.richasy.rodel.ui.screens.settings.SettingsStrings;
import io.github.richasy.rodel.ui.screens.settings.SettingsWorkbenchState;
import io.github.richasy.rodel.ui.screens.settings.SettingsWorkbenchView;
import io.github.richasy.rodel.ui.screens.title.TitleLayoutVariant;
import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.telemetry.TelemetryInfoScreen;
import net.minecraft.client.input.InputQuirks;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.flag.FeatureFlags;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Thin Minecraft 26.3 Fabric client adapter powering the Unified Settings Workbench.
 * Projects live {@link Options}, {@code OptionInstance}, {@link KeyMapping}, {@code LanguageManager},
 * {@link SoundSource}, {@link PlayerModelPart}, and fullscreen {@link Monitor}/{@link VideoMode}
 * state into the pure-Java {@link SettingsWorkbenchState} / {@link SettingsWorkbenchView}.
 */
public final class RodelSettingsScreen extends RodelBackdropScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");
    private static final String KEYBIND_NODE_PREFIX = "keybind-";
    private static volatile java.lang.ref.WeakReference<OptionsScreen> allowedVanillaOptions =
        new java.lang.ref.WeakReference<>(null);

    public static void allowVanillaOptionsInstance(OptionsScreen screen) {
        allowedVanillaOptions = new java.lang.ref.WeakReference<>(screen);
    }

    public static boolean isAllowedVanillaOptions(Screen screen) {
        return screen != null && screen == allowedVanillaOptions.get();
    }

    private final Screen parentScreen;
    private final SettingsCategory initialCategory;
    private final String initialControlsSubTab;
    private final Map<String, KeyMapping> keyMappingsById = new LinkedHashMap<>();

    private SettingsWorkbenchState state;
    private Monitor fullscreenMonitor;
    private int oldMipmaps;
    private int oldAnisotropyBit;
    private TextureFilteringMethod oldTextureFiltering;
    private boolean videoSnapshotCaptured;
    private boolean shortcutsRegistered;

    public RodelSettingsScreen(Screen parent) {
        this(parent, SettingsCategory.VIDEO);
    }

    public RodelSettingsScreen(Screen parent, SettingsCategory initialCategory) {
        this(parent, initialCategory, SettingsWorkbenchState.CONTROLS_TAB_GENERAL);
    }

    public RodelSettingsScreen(Screen parent, SettingsCategory initialCategory, String initialControlsSubTab) {
        super(Component.translatable("options.title"), parent);
        this.parentScreen = parent;
        this.initialCategory = initialCategory != null ? initialCategory : SettingsCategory.VIDEO;
        this.initialControlsSubTab = initialControlsSubTab != null && !initialControlsSubTab.isBlank()
            ? initialControlsSubTab
            : SettingsWorkbenchState.CONTROLS_TAB_GENERAL;
    }

    public SettingsWorkbenchState state() {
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

    public void selectCategory(SettingsCategory category) {
        if (state == null || category == null) {
            return;
        }
        state.activeCategory().set(category);
        if (!state.searchQuery().get().isEmpty()) {
            if (uiRoot().findById("settings-search") instanceof TextInput search) {
                search.clear();
            }
            state.searchQuery().set("");
        }
        if (uiRoot().findById("settings-nav") instanceof NavRail<?> rawNav) {
            @SuppressWarnings("unchecked")
            NavRail<SettingsCategory> nav = (NavRail<SettingsCategory>) rawNav;
            nav.select(category);
        }
        if (uiRoot().findById("settings-scroll") instanceof ScrollArea scroll) {
            scroll.setScrollY(0f);
        }
        state.syncView();
    }

    public void selectControlsSubTab(String tabId) {
        if (state == null || tabId == null) {
            return;
        }
        state.controlsSubTab().set(tabId);
        if (uiRoot().findById("settings-controls-tabs") instanceof TabStrip<?> rawTabs) {
            @SuppressWarnings("unchecked")
            TabStrip<String> tabs = (TabStrip<String>) rawTabs;
            tabs.select(tabId);
        }
        if (uiRoot().findById("settings-scroll") instanceof ScrollArea scroll) {
            scroll.setScrollY(0f);
        }
        state.syncView();
    }

    public void setSearchQuery(String query) {
        if (state == null) {
            return;
        }
        String text = query != null ? query : "";
        if (uiRoot().findById("settings-search") instanceof TextInput search) {
            search.text(text);
        }
        state.searchQuery().set(text);
        state.syncView();
    }

    @Override
    protected ThemeMode themeMode() {
        return state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();
    }

    @Override
    protected void init() {
        captureVideoSnapshot();
        SettingsCategory preservedCategory = state != null ? state.activeCategory().get() : initialCategory;
        String preservedSubTab = state != null ? state.controlsSubTab().get() : initialControlsSubTab;
        String preservedSearch = state != null ? state.searchQuery().get() : "";
        ThemeMode preservedTheme = state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();

        state = buildState(preservedCategory, preservedTheme);
        state.controlsSubTab().set(preservedSubTab);
        state.searchQuery().set(preservedSearch);

        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            captureVideoSnapshot();
            state = buildState(initialCategory, RodelUiConfig.get().preferredThemeMode());
        }
        return SettingsWorkbenchView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    protected void playEntranceOnce(Box root) {
        SettingsWorkbenchView.playEntrance(root, uiRoot().motion(), isHighContrast());
    }

    @Override
    protected void onTreeBuilt(Box root, boolean firstInit) {
        if (!shortcutsRegistered) {
            shortcutsRegistered = true;
            uiRoot().shortcuts().register(KeyCode.F, KeyCode.MOD_CONTROL, () -> {
                if (uiRoot().findById("settings-search") instanceof TextInput search) {
                    uiRoot().focus(search);
                    search.selectAll();
                }
            });
        }
    }

    @Override
    public void tick() {
        OptionInstanceAdapter.flushExpiredDeferred(System.nanoTime());
        super.tick();
    }

    @Override
    public void onClose() {
        OptionInstanceAdapter.flushAllDeferred();
        if (minecraft != null) {
            minecraft.getWindow().changeFullscreenVideoMode();
            minecraft.options.save();
        }
        handoffFullscreenBlurReturn(parentScreen, "settings-backdrop");
        super.onClose();
    }

    @Override
    public void removed() {
        OptionInstanceAdapter.flushAllDeferred();
        if (minecraft != null) {
            Options opts = minecraft.options;
            if (videoSnapshotCaptured && (
                opts.mipmapLevels().get() != oldMipmaps
                    || opts.maxAnisotropyBit().get() != oldAnisotropyBit
                    || opts.textureFiltering().get() != oldTextureFiltering
            )) {
                minecraft.updateMaxMipLevel(opts.mipmapLevels().get());
                minecraft.delayTextureReload();
            }
            opts.save();
        }
        videoSnapshotCaptured = false;
        super.removed();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        KeybindRecorder activeRecorder = findRecordingKeybind();
        if (activeRecorder != null) {
            KeyMapping mapping = resolveKeyMapping(activeRecorder);
            if (mapping != null) {
                if (event.isEscape()) {
                    mapping.setKey(InputConstants.UNKNOWN);
                } else {
                    mapping.setKey(InputConstants.getKey(event));
                }
                KeyMapping.resetMapping();
                if (minecraft != null) {
                    minecraft.options.save();
                }
            }
            activeRecorder.cancelRecording();
            if (state != null) {
                state.syncView();
            }
            return true;
        }

        if (host.keyPressed(event)) {
            return true;
        }
        if (event.isEscape()) {
            if (state != null && !state.searchQuery().get().isEmpty()) {
                setSearchQuery("");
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
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        KeybindRecorder activeRecorder = findRecordingKeybind();
        if (activeRecorder != null) {
            KeyMapping mapping = resolveKeyMapping(activeRecorder);
            if (mapping != null) {
                mapping.setKey(InputConstants.Type.MOUSE.getOrCreate(event.button()));
                KeyMapping.resetMapping();
                if (minecraft != null) {
                    minecraft.options.save();
                }
            }
            activeRecorder.cancelRecording();
            if (state != null) {
                state.syncView();
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    protected String inspectorTelemetry() {
        return "RodelSettingsScreen · Category: "
            + (state != null ? state.activeCategory().get() : initialCategory)
            + " · Backend: " + detectBackendLabel()
            + " · Theme: " + themeMode();
    }

    private void captureVideoSnapshot() {
        if (minecraft == null || videoSnapshotCaptured) {
            return;
        }
        Options opts = minecraft.options;
        oldMipmaps = opts.mipmapLevels().get();
        oldAnisotropyBit = opts.maxAnisotropyBit().get();
        oldTextureFiltering = opts.textureFiltering().get();
        videoSnapshotCaptured = true;
    }

    private KeybindRecorder findRecordingKeybind() {
        if (uiRoot().focusedNode() instanceof KeybindRecorder rec && rec.isRecording()) {
            return rec;
        }
        return null;
    }

    private KeyMapping resolveKeyMapping(KeybindRecorder recorder) {
        String id = recorder.id();
        if (id.startsWith(KEYBIND_NODE_PREFIX)) {
            return keyMappingsById.get(id.substring(KEYBIND_NODE_PREFIX.length()));
        }
        return null;
    }

    private void reloadLocalizedWorkbench() {
        if (minecraft == null || state == null) {
            return;
        }
        SettingsCategory activeCat = state.activeCategory().get();
        String subTab = state.controlsSubTab().get();
        String search = state.searchQuery().get();
        ThemeMode theme = state.themeMode().get();

        state = buildState(activeCat, theme);
        state.controlsSubTab().set(subTab);
        state.searchQuery().set(search);
        rebuildTree();
    }

    private SettingsWorkbenchState buildState(SettingsCategory activeCategory, ThemeMode themeMode) {
        Options opts = minecraft.options;
        Runnable notifyChange = () -> {
            if (state != null) {
                state.restartRequired().set(opts.isRestartRequiredToApplyVideoSettings());
            }
        };

        List<SettingItemModel> items = new ArrayList<>();
        buildVideoItems(items, opts, notifyChange);
        buildAudioItems(items, opts, notifyChange);
        buildControlItems(items, opts, notifyChange);
        buildLanguageItems(items, opts, notifyChange);
        buildAccessibilityItems(items, opts, notifyChange);
        buildChatItems(items, opts, notifyChange);
        buildOnlineAndSkinItems(items, opts, notifyChange);
        buildAppearanceItems(items, opts);

        List<KeybindEntryModel> keybinds = buildKeybindEntries(opts);
        List<LanguageEntryModel> languages = buildLanguageEntries();

        SettingsStrings strings = buildLocalizedStrings();
        String currentLang = minecraft.getLanguageManager().getSelected();
        String restartDesc = tr("rodel_ui.settings.restart_required.desc");

        String backendLabel = detectBackendLabel();
        String versionLine = SharedConstants.getCurrentVersion().name() + "  ·  Fabric  ·  " + backendLabel;

        return new SettingsWorkbenchState(
            activeCategory,
            themeMode,
            backendLabel,
            versionLine,
            opts.isRestartRequiredToApplyVideoSettings(),
            restartDesc,
            currentLang,
            items,
            keybinds,
            languages,
            this::onClose,
            this::toggleTheme,
            this::applyLanguageSelection,
            () -> resetAllKeybinds(opts),
            () -> {
                if (state != null) {
                    state.restartRequired().set(opts.isRestartRequiredToApplyVideoSettings());
                }
            },
            itemId -> isOptionDynamicallyEnabled(itemId, opts),
            strings
        );
    }

    private boolean isOptionDynamicallyEnabled(String itemId, Options opts) {
        return switch (itemId) {
            case "video_max_anisotropy" ->
                opts.textureFiltering().get() == TextureFilteringMethod.ANISOTROPIC;
            case "accessibility_high_contrast" ->
                minecraft.getResourcePackRepository().getAvailableIds().contains("high_contrast");
            case "accessibility_rotate_minecart" ->
                minecraft.level != null
                    && minecraft.level.enabledFeatures().contains(FeatureFlags.MINECART_IMPROVEMENTS);
            case "appearance_telemetry" -> minecraft.allowsTelemetry();
            default -> true;
        };
    }

    private void buildVideoItems(List<SettingItemModel> items, Options opts, Runnable notifyChange) {
        String displayGroup = cleanHeader(tr("options.video.display.header"));
        String qualityGroup = cleanHeader(tr("options.video.quality.header"));
        String prefGroup = cleanHeader(tr("options.video.preferences.header"));

        // Fullscreen Resolution selector from Monitor video modes
        items.add(buildFullscreenResolutionItem(displayGroup, notifyChange));

        items.add(OptionInstanceAdapter.adapt("video_fullscreen", SettingsCategory.VIDEO, displayGroup, null,
            opts.fullscreen(), true, null, null, "fullscreen window display", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_exclusive_fullscreen", SettingsCategory.VIDEO, displayGroup, null,
            opts.exclusiveFullscreen(), true, null, null, "exclusive borderless fullscreen", notifyChange));
        if (MacosUtil.IS_MACOS) {
            items.add(OptionInstanceAdapter.adapt("video_mac_fullscreen_menu", SettingsCategory.VIDEO, displayGroup, null,
                opts.macFullscreenMenuVisibility(), true, null, null, "macos menu bar fullscreen", notifyChange));
        }
        items.add(OptionInstanceAdapter.adapt("video_graphics_backend", SettingsCategory.VIDEO, displayGroup, null,
            opts.preferredGraphicsBackend(), true, null, null, "vulkan opengl renderpearl backend api gpu", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_framerate", SettingsCategory.VIDEO, displayGroup, null,
            opts.framerateLimit(), true, null, null, "fps framerate limit max unlimited", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_vsync", SettingsCategory.VIDEO, displayGroup, null,
            opts.enableVsync(), true, null, null, "vsync vertical sync tear", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_inactivity_fps", SettingsCategory.VIDEO, displayGroup, null,
            opts.inactivityFpsLimit(), true, null, null, "inactivity afk minimized fps limit", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_gui_scale", SettingsCategory.VIDEO, displayGroup, null,
            opts.guiScale(), true, null, null, "gui scale interface size dpi", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_gamma", SettingsCategory.VIDEO, displayGroup, null,
            opts.gamma(), true, null, null, "brightness gamma moody bright", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_fov", SettingsCategory.VIDEO, displayGroup, null,
            opts.fov(), true, null, null, "fov field of view quake pro", notifyChange));

        // Quality group
        items.add(OptionInstanceAdapter.adapt("video_graphics_preset", SettingsCategory.VIDEO, qualityGroup, null,
            opts.graphicsPreset(), true, null, null, "graphics preset fast fancy fabulous custom quality", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_render_distance", SettingsCategory.VIDEO, qualityGroup, null,
            opts.renderDistance(), true, null, null, "render distance chunks fog view", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_simulation_distance", SettingsCategory.VIDEO, qualityGroup, null,
            opts.simulationDistance(), true, null, null, "simulation distance tick chunks", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_chunk_updates", SettingsCategory.VIDEO, qualityGroup, null,
            opts.prioritizeChunkUpdates(), true, null, null, "chunk builder threaded updates", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_ambient_occlusion", SettingsCategory.VIDEO, qualityGroup, null,
            opts.ambientOcclusion(), true, null, null, "smooth lighting ambient occlusion", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_clouds", SettingsCategory.VIDEO, qualityGroup, null,
            opts.cloudStatus(), true, null, null, "clouds fast fancy off", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_cloud_range", SettingsCategory.VIDEO, qualityGroup, null,
            opts.cloudRange(), true, null, null, "cloud distance range", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_particles", SettingsCategory.VIDEO, qualityGroup, null,
            opts.particles(), true, null, null, "particles all decreased minimal", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_biome_blend", SettingsCategory.VIDEO, qualityGroup, null,
            opts.biomeBlendRadius(), true, null, null, "biome blend smooth grass", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_entity_shadows", SettingsCategory.VIDEO, qualityGroup, null,
            opts.entityShadows(), true, null, null, "entity shadows ground", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_entity_distance", SettingsCategory.VIDEO, qualityGroup, null,
            opts.entityDistanceScaling(), true, null, null, "entity distance scaling mob view", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_cutout_leaves", SettingsCategory.VIDEO, qualityGroup, null,
            opts.cutoutLeaves(), true, null, null, "leaves cutout transparent foliage", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_improved_transparency", SettingsCategory.VIDEO, qualityGroup, null,
            opts.improvedTransparency(), true, null, null, "improved transparency fabulous translucent", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_weather_radius", SettingsCategory.VIDEO, qualityGroup, null,
            opts.weatherRadius(), true, null, null, "weather rain snow radius", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_mipmaps", SettingsCategory.VIDEO, qualityGroup, null,
            opts.mipmapLevels(), true, null, null, "mipmap levels texture anti aliasing", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_texture_filtering", SettingsCategory.VIDEO, qualityGroup, null,
            opts.textureFiltering(), true, null, null, "texture filtering rgss anisotropic", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_max_anisotropy", SettingsCategory.VIDEO, qualityGroup, null,
            opts.maxAnisotropyBit(), true,
            null, null, "anisotropic filtering af level", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_menu_blur", SettingsCategory.VIDEO, qualityGroup, null,
            opts.menuBackgroundBlurriness(), true, null, null, "menu background blurriness", notifyChange));

        // Preferences group
        items.add(OptionInstanceAdapter.adapt("video_autosave_indicator", SettingsCategory.VIDEO, prefGroup, null,
            opts.showAutosaveIndicator(), true, null, null, "autosave indicator icon", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_vignette", SettingsCategory.VIDEO, prefGroup, null,
            opts.vignette(), true, null, null, "vignette dark corners", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_attack_indicator", SettingsCategory.VIDEO, prefGroup, null,
            opts.attackIndicator(), true, null, null, "attack indicator crosshair hotbar", notifyChange));
        items.add(OptionInstanceAdapter.adapt("video_chunk_fade", SettingsCategory.VIDEO, prefGroup, null,
            opts.chunkSectionFadeInTime(), true, null, null, "chunk fade in animation", notifyChange));
    }

    private SettingItemModel buildFullscreenResolutionItem(String displayGroup, Runnable notifyChange) {
        Window window = minecraft.getWindow();
        fullscreenMonitor = window.findBestMonitor();
        String title = tr("options.fullscreen.exclusive.mode");
        String tooltip = tr("options.fullscreen.exclusive.mode.tooltip");

        List<OptionChoice> choices = new ArrayList<>();
        if (fullscreenMonitor == null) {
            choices.add(OptionChoice.of("-1", tr("options.fullscreen.unavailable")));
        } else {
            choices.add(OptionChoice.of("-1", tr("options.fullscreen.current")));
            int count = fullscreenMonitor.modeCount();
            for (int i = 0; i < count; i++) {
                VideoMode mode = fullscreenMonitor.mode(i);
                int bits = mode.getRedBits() + mode.getGreenBits() + mode.getBlueBits();
                String label = Component.translatable(
                    "options.fullscreen.entry",
                    mode.getWidth(),
                    mode.getHeight(),
                    mode.refreshRateLabel(),
                    bits
                ).getString();
                choices.add(OptionChoice.of(String.valueOf(i), label));
            }
        }

        return new SettingItemModel.ComboItem(
            "video_fullscreen_resolution",
            SettingsCategory.VIDEO,
            displayGroup,
            title,
            tooltip,
            null,
            null,
            fullscreenMonitor != null,
            choices.size() > 6,
            choices,
            () -> {
                if (fullscreenMonitor == null) {
                    return "-1";
                }
                int idx = window.getPreferredFullscreenVideoMode()
                    .map(fullscreenMonitor::indexOfMode)
                    .orElse(-1);
                return String.valueOf(idx);
            },
            selected -> {
                if (fullscreenMonitor == null) {
                    return;
                }
                try {
                    int idx = Integer.parseInt(selected);
                    if (idx < 0 || idx >= fullscreenMonitor.modeCount()) {
                        window.setPreferredFullscreenVideoMode(Optional.empty());
                    } else {
                        window.setPreferredFullscreenVideoMode(Optional.of(fullscreenMonitor.mode(idx)));
                    }
                    notifyChange.run();
                } catch (NumberFormatException ignored) {
                    // Ignore malformed index.
                }
            },
            "fullscreen resolution monitor refresh rate hz display mode"
        );
    }

    private void buildAudioItems(List<SettingItemModel> items, Options opts, Runnable notifyChange) {
        String mixerGroup = tr("rodel_ui.settings.group.volume_mixer");
        String outputGroup = tr("rodel_ui.settings.group.audio_output");

        for (SoundSource source : SoundSource.values()) {
            items.add(OptionInstanceAdapter.adapt(
                "audio_vol_" + source.getName(),
                SettingsCategory.AUDIO,
                mixerGroup,
                null,
                opts.getSoundSourceOptionInstance(source),
                true,
                null,
                null,
                "volume sound audio mixer " + source.getName(),
                notifyChange
            ));
        }

        items.add(OptionInstanceAdapter.adaptAsCombo("audio_device", SettingsCategory.AUDIO, outputGroup, null,
            opts.soundDevice(), true, null, null, "sound device audio output speaker headphones", notifyChange));
        items.add(OptionInstanceAdapter.adapt("audio_subtitles", SettingsCategory.AUDIO, outputGroup, null,
            opts.showSubtitles(), true, null, null, "subtitles closed captions audio", notifyChange));
        items.add(OptionInstanceAdapter.adapt("audio_directional", SettingsCategory.AUDIO, outputGroup, null,
            opts.directionalAudio(), true, null, null, "directional audio hrtf 3d spatial", notifyChange));
        items.add(OptionInstanceAdapter.adapt("audio_music_frequency", SettingsCategory.AUDIO, outputGroup, null,
            opts.musicFrequency(), true, null, null, "music frequency delay interval", notifyChange));
        items.add(OptionInstanceAdapter.adapt("audio_music_toast", SettingsCategory.AUDIO, outputGroup, null,
            opts.musicToast(), true, null, null, "music toast now playing notification", notifyChange));
    }

    private void buildControlItems(List<SettingItemModel> items, Options opts, Runnable notifyChange) {
        String mouseGroup = cleanCaption(tr("options.mouse_settings"));
        String gameplayGroup = cleanCaption(tr("controls.title"));

        items.add(OptionInstanceAdapter.adapt("controls_sensitivity", SettingsCategory.CONTROLS, mouseGroup, null,
            opts.sensitivity(), true, null, null, "mouse sensitivity aim dpi", notifyChange));
        items.add(OptionInstanceAdapter.adapt("controls_scroll_sensitivity", SettingsCategory.CONTROLS, mouseGroup, null,
            opts.mouseWheelSensitivity(), true, null, null, "mouse wheel scroll sensitivity", notifyChange));
        items.add(OptionInstanceAdapter.adapt("controls_discrete_scroll", SettingsCategory.CONTROLS, mouseGroup, null,
            opts.discreteMouseScroll(), true, null, null, "discrete mouse scroll wheel", notifyChange));
        items.add(OptionInstanceAdapter.adapt("controls_invert_x", SettingsCategory.CONTROLS, mouseGroup, null,
            opts.invertMouseX(), true, null, null, "invert mouse horizontal x", notifyChange));
        items.add(OptionInstanceAdapter.adapt("controls_invert_y", SettingsCategory.CONTROLS, mouseGroup, null,
            opts.invertMouseY(), true, null, null, "invert mouse vertical y", notifyChange));
        items.add(OptionInstanceAdapter.adapt("controls_cursor_changes", SettingsCategory.CONTROLS, mouseGroup, null,
            opts.allowCursorChanges(), true, null, null, "allow cursor changes pointer", notifyChange));

        items.add(OptionInstanceAdapter.adapt("controls_toggle_crouch", SettingsCategory.CONTROLS, gameplayGroup, null,
            opts.toggleCrouch(), true, null, null, "sneak crouch hold toggle", notifyChange));
        items.add(OptionInstanceAdapter.adapt("controls_toggle_sprint", SettingsCategory.CONTROLS, gameplayGroup, null,
            opts.toggleSprint(), true, null, null, "sprint run hold toggle", notifyChange));
        items.add(OptionInstanceAdapter.adapt("controls_toggle_attack", SettingsCategory.CONTROLS, gameplayGroup, null,
            opts.toggleAttack(), true, null, null, "attack destroy hold toggle", notifyChange));
        items.add(OptionInstanceAdapter.adapt("controls_toggle_use", SettingsCategory.CONTROLS, gameplayGroup, null,
            opts.toggleUse(), true, null, null, "use place item hold toggle", notifyChange));
        items.add(OptionInstanceAdapter.adapt("controls_auto_jump", SettingsCategory.CONTROLS, gameplayGroup, null,
            opts.autoJump(), true, null, null, "auto jump movement", notifyChange));
        items.add(OptionInstanceAdapter.adapt("controls_sprint_window", SettingsCategory.CONTROLS, gameplayGroup, null,
            opts.sprintWindow(), true, null, null, "double tap sprint window", notifyChange));
        items.add(OptionInstanceAdapter.adapt("controls_quit_shortcuts", SettingsCategory.CONTROLS, gameplayGroup, null,
            opts.quitShortcuts(), true, null, null, "quit shortcuts alt f4 cmd q", notifyChange));
        if (InputQuirks.EMULATE_RIGHT_CLICK_WITH_CTRL_KEY) {
            items.add(OptionInstanceAdapter.adapt("controls_ctrl_right_click", SettingsCategory.CONTROLS, gameplayGroup, null,
                opts.ctrlClickEmulatesRightClick(), true, null, null, "ctrl click right click macos", notifyChange));
        }
        items.add(OptionInstanceAdapter.adapt("controls_operator_tab", SettingsCategory.CONTROLS, gameplayGroup, null,
            opts.operatorItemsTab(), true, null, null, "operator items creative tab", notifyChange));
    }

    private void buildLanguageItems(List<SettingItemModel> items, Options opts, Runnable notifyChange) {
        String fontGroup = cleanCaption(tr("options.font.title"));
        items.add(OptionInstanceAdapter.adapt("lang_force_unicode", SettingsCategory.LANGUAGE, fontGroup, null,
            opts.forceUnicodeFont(), true, null, null, "force unicode font text", notifyChange));
        items.add(OptionInstanceAdapter.adapt("lang_japanese_glyphs", SettingsCategory.LANGUAGE, fontGroup, null,
            opts.japaneseGlyphVariants(), true, null, null, "japanese glyph variants cjk font", notifyChange));
    }

    private void buildAccessibilityItems(List<SettingItemModel> items, Options opts, Runnable notifyChange) {
        String contrastGroup = tr("rodel_ui.settings.group.accessibility_contrast");
        String comfortGroup = tr("rodel_ui.settings.group.accessibility_comfort");

        boolean hcAvailable = minecraft.getResourcePackRepository().getAvailableIds().contains("high_contrast");
        boolean minecartAvailable = minecraft.level != null
            && minecraft.level.enabledFeatures().contains(FeatureFlags.MINECART_IMPROVEMENTS);

        items.add(OptionInstanceAdapter.adapt("accessibility_narrator", SettingsCategory.ACCESSIBILITY, contrastGroup, null,
            opts.narrator(), true, null, null, "narrator text to speech tts", notifyChange));
        items.add(OptionInstanceAdapter.adapt("accessibility_narrator_hotkey", SettingsCategory.ACCESSIBILITY, contrastGroup, null,
            opts.narratorHotkey(), true, null, null, "narrator hotkey ctrl b", notifyChange));
        items.add(OptionInstanceAdapter.adapt("accessibility_high_contrast", SettingsCategory.ACCESSIBILITY, contrastGroup, null,
            opts.highContrast(), hcAvailable, null,
            hcAvailable ? null : tr("options.accessibility.high_contrast.error.tooltip"),
            "high contrast accessibility theme", notifyChange));
        items.add(OptionInstanceAdapter.adapt("accessibility_hc_block_outline", SettingsCategory.ACCESSIBILITY, contrastGroup, null,
            opts.highContrastBlockOutline(), true, null, null, "high contrast block outline selection", notifyChange));
        items.add(OptionInstanceAdapter.adapt("accessibility_dark_mojang", SettingsCategory.ACCESSIBILITY, contrastGroup, null,
            opts.darkMojangStudiosBackground(), true, null, null, "monochrome dark mojang logo loading", notifyChange));
        items.add(OptionInstanceAdapter.adapt("accessibility_hide_splash", SettingsCategory.ACCESSIBILITY, contrastGroup, null,
            opts.hideSplashTexts(), true, null, null, "hide splash texts title screen", notifyChange));

        items.add(OptionInstanceAdapter.adapt("accessibility_bob_view", SettingsCategory.ACCESSIBILITY, comfortGroup, null,
            opts.bobView(), true, null, null, "view bobbing camera shake walk", notifyChange));
        items.add(OptionInstanceAdapter.adapt("accessibility_screen_effects", SettingsCategory.ACCESSIBILITY, comfortGroup, null,
            opts.screenEffectScale(), true, null, null, "distortion effects nausea portal", notifyChange));
        items.add(OptionInstanceAdapter.adapt("accessibility_fov_effects", SettingsCategory.ACCESSIBILITY, comfortGroup, null,
            opts.fovEffectScale(), true, null, null, "fov effects speed sprint bow", notifyChange));
        items.add(OptionInstanceAdapter.adapt("accessibility_darkness_effects", SettingsCategory.ACCESSIBILITY, comfortGroup, null,
            opts.darknessEffectScale(), true, null, null, "darkness pulsing warden effect", notifyChange));
        items.add(OptionInstanceAdapter.adapt("accessibility_damage_tilt", SettingsCategory.ACCESSIBILITY, comfortGroup, null,
            opts.damageTiltStrength(), true, null, null, "damage tilt camera shake", notifyChange));
        items.add(OptionInstanceAdapter.adapt("accessibility_glint_speed", SettingsCategory.ACCESSIBILITY, comfortGroup, null,
            opts.glintSpeed(), true, null, null, "enchantment glint speed", notifyChange));
        items.add(OptionInstanceAdapter.adapt("accessibility_glint_strength", SettingsCategory.ACCESSIBILITY, comfortGroup, null,
            opts.glintStrength(), true, null, null, "enchantment glint strength", notifyChange));
        items.add(OptionInstanceAdapter.adapt("accessibility_hide_lightning", SettingsCategory.ACCESSIBILITY, comfortGroup, null,
            opts.hideLightningFlash(), true, null, null, "hide lightning flashes storm", notifyChange));
        items.add(OptionInstanceAdapter.adapt("accessibility_panorama_speed", SettingsCategory.ACCESSIBILITY, comfortGroup, null,
            opts.panoramaSpeed(), true, null, null, "panorama scroll speed", notifyChange));
        items.add(OptionInstanceAdapter.adapt("accessibility_notification_time", SettingsCategory.ACCESSIBILITY, comfortGroup, null,
            opts.notificationDisplayTime(), true, null, null, "notification toast display time", notifyChange));
        items.add(OptionInstanceAdapter.adapt("accessibility_rotate_minecart", SettingsCategory.ACCESSIBILITY, comfortGroup, null,
            opts.rotateWithMinecart(), minecartAvailable, null, null, "rotate camera minecart", notifyChange));
    }

    private void buildChatItems(List<SettingItemModel> items, Options opts, Runnable notifyChange) {
        String visGroup = tr("rodel_ui.settings.group.chat_visibility");
        String layoutGroup = tr("rodel_ui.settings.group.chat_layout");

        items.add(OptionInstanceAdapter.adapt("chat_visibility", SettingsCategory.CHAT, visGroup, null,
            opts.chatVisibility(), true, null, null, "chat shown commands only hidden", notifyChange));
        items.add(OptionInstanceAdapter.adapt("chat_colors", SettingsCategory.CHAT, visGroup, null,
            opts.chatColors(), true, null, null, "chat colors formatting", notifyChange));
        items.add(OptionInstanceAdapter.adapt("chat_links", SettingsCategory.CHAT, visGroup, null,
            opts.chatLinks(), true, null, null, "web links urls clickable", notifyChange));
        items.add(OptionInstanceAdapter.adapt("chat_links_prompt", SettingsCategory.CHAT, visGroup, null,
            opts.chatLinksPrompt(), true, null, null, "prompt on links confirm", notifyChange));
        items.add(OptionInstanceAdapter.adapt("chat_auto_suggestions", SettingsCategory.CHAT, visGroup, null,
            opts.autoSuggestions(), true, null, null, "command suggestions autocomplete", notifyChange));
        items.add(OptionInstanceAdapter.adapt("chat_hide_matched_names", SettingsCategory.CHAT, visGroup, null,
            opts.hideMatchedNames(), true, null, null, "hide matched names social", notifyChange));
        items.add(OptionInstanceAdapter.adapt("chat_only_secure", SettingsCategory.CHAT, visGroup, null,
            opts.onlyShowSecureChat(), true, null, null, "only show secure chat signed", notifyChange));
        items.add(OptionInstanceAdapter.adapt("chat_save_drafts", SettingsCategory.CHAT, visGroup, null,
            opts.saveChatDrafts(), true, null, null, "save chat drafts", notifyChange));
        items.add(OptionInstanceAdapter.adapt("chat_reduced_debug", SettingsCategory.CHAT, visGroup, null,
            opts.reducedDebugInfo(), true, null, null, "reduced debug info f3", notifyChange));

        items.add(OptionInstanceAdapter.adapt("chat_opacity", SettingsCategory.CHAT, layoutGroup, null,
            opts.chatOpacity(), true, null, null, "chat text opacity transparency", notifyChange));
        items.add(OptionInstanceAdapter.adapt("chat_text_bg_opacity", SettingsCategory.CHAT, layoutGroup, null,
            opts.textBackgroundOpacity(), true, null, null, "text background opacity", notifyChange));
        items.add(OptionInstanceAdapter.adapt("chat_bg_chat_only", SettingsCategory.CHAT, layoutGroup, null,
            opts.backgroundForChatOnly(), true, null, null, "text background chat everywhere", notifyChange));
        items.add(OptionInstanceAdapter.adapt("chat_scale", SettingsCategory.CHAT, layoutGroup, null,
            opts.chatScale(), true, null, null, "chat scale size", notifyChange));
        items.add(OptionInstanceAdapter.adapt("chat_line_spacing", SettingsCategory.CHAT, layoutGroup, null,
            opts.chatLineSpacing(), true, null, null, "chat line spacing", notifyChange));
        items.add(OptionInstanceAdapter.adapt("chat_delay", SettingsCategory.CHAT, layoutGroup, null,
            opts.chatDelay(), true, null, null, "chat delay seconds", notifyChange));
        items.add(OptionInstanceAdapter.adapt("chat_width", SettingsCategory.CHAT, layoutGroup, null,
            opts.chatWidth(), true, null, null, "chat width pixels", notifyChange));
        items.add(OptionInstanceAdapter.adapt("chat_height_focused", SettingsCategory.CHAT, layoutGroup, null,
            opts.chatHeightFocused(), true, null, null, "chat focused height", notifyChange));
        items.add(OptionInstanceAdapter.adapt("chat_height_unfocused", SettingsCategory.CHAT, layoutGroup, null,
            opts.chatHeightUnfocused(), true, null, null, "chat unfocused height", notifyChange));
    }

    private void buildOnlineAndSkinItems(List<SettingItemModel> items, Options opts, Runnable notifyChange) {
        String skinGroup = cleanCaption(tr("options.skinCustomisation.title"));
        String onlineGroup = cleanCaption(tr("options.online.title"));

        items.add(OptionInstanceAdapter.adapt("skin_main_hand", SettingsCategory.ONLINE_SKIN, skinGroup, null,
            opts.mainHand(), true, null, null, "main hand left right arm", notifyChange));

        for (PlayerModelPart part : PlayerModelPart.values()) {
            String partName = part.getName().getString();
            items.add(new SettingItemModel.ToggleItem(
                "skin_part_" + part.getId(),
                SettingsCategory.ONLINE_SKIN,
                skinGroup,
                partName,
                null,
                null,
                null,
                true,
                () -> opts.isModelPartEnabled(part),
                enabled -> {
                    opts.setModelPart(part, enabled);
                    notifyChange.run();
                },
                Boolean.TRUE,
                "skin model layer " + part.getId() + " " + partName
            ));
        }

        items.add(OptionInstanceAdapter.adapt("online_server_listing", SettingsCategory.ONLINE_SKIN, onlineGroup, null,
            opts.allowServerListing(), true, null, null, "allow server listing online privacy", notifyChange));
        items.add(OptionInstanceAdapter.adapt("online_realms_notifications", SettingsCategory.ONLINE_SKIN, onlineGroup, null,
            opts.realmsNotifications(), true, null, null, "realms notifications news invites", notifyChange));
        items.add(OptionInstanceAdapter.adapt("online_ingame_notifications", SettingsCategory.ONLINE_SKIN, onlineGroup, null,
            opts.inGameNotification(), true, null, null, "friends in-game notifications", notifyChange));
        items.add(OptionInstanceAdapter.adapt("online_share_presence", SettingsCategory.ONLINE_SKIN, onlineGroup, null,
            opts.sharePresence(), true, null, null, "presence sharing friends status", notifyChange));

        items.add(new SettingItemModel.ActionItem(
            "online_friends_screen",
            SettingsCategory.ONLINE_SKIN,
            onlineGroup,
            tr("rodel_ui.settings.online.friends_screen"),
            tr("rodel_ui.settings.online.friends_screen.desc"),
            null,
            IconId.PEOPLE,
            tr("rodel_ui.settings.appearance.open"),
            false,
            true,
            () -> minecraft.gui.setScreen(new OnlineOptionsScreen(this, opts)),
            "online friends xbox privacy microsoft account"
        ));
    }

    private void buildAppearanceItems(List<SettingItemModel> items, Options opts) {
        String rodelGroup = tr("rodel_ui.settings.group.rodel_appearance");
        String immersiveGroup = tr("rodel_ui.settings.group.immersive_camera");
        String resourcesGroup = tr("rodel_ui.settings.group.resources_info");
        RodelUiConfig cfg = RodelUiConfig.get();

        // Live Rodel UI Theme Mode (Dark / Light)
        items.add(new SettingItemModel.SegmentedItem(
            "appearance_theme_mode",
            SettingsCategory.APPEARANCE,
            rodelGroup,
            tr("rodel_ui.settings.appearance.theme"),
            tr("rodel_ui.settings.appearance.theme.desc"),
            null,
            null,
            true,
            List.of(
                OptionChoice.of("dark", tr("rodel_ui.settings.appearance.theme.dark"), null, IconId.THEME_DARK),
                OptionChoice.of("light", tr("rodel_ui.settings.appearance.theme.light"), null, IconId.THEME_LIGHT)
            ),
            () -> (state != null ? state.themeMode().get() : cfg.preferredThemeMode()) == ThemeMode.LIGHT ? "light" : "dark",
            choice -> setThemeMode("light".equals(choice) ? ThemeMode.LIGHT : ThemeMode.DARK),
            "rodel ui theme dark light appearance frosted acrylic"
        ));

        // Title Screen Layout Style (Sidebar / Centered)
        items.add(new SettingItemModel.SegmentedItem(
            "appearance_title_layout",
            SettingsCategory.APPEARANCE,
            rodelGroup,
            tr("rodel_ui.settings.appearance.title_layout"),
            tr("rodel_ui.settings.appearance.title_layout.desc"),
            null,
            null,
            true,
            List.of(
                OptionChoice.of(TitleLayoutVariant.SIDEBAR.name(), tr("rodel_ui.settings.appearance.title_layout.sidebar")),
                OptionChoice.of(TitleLayoutVariant.CENTERED.name(), tr("rodel_ui.settings.appearance.title_layout.centered"))
            ),
            () -> TitleLayoutVariant.parseOrDefault(cfg.layoutVariant(), TitleLayoutVariant.SIDEBAR).name(),
            val -> {
                TitleLayoutVariant variant = TitleLayoutVariant.parseOrDefault(val, TitleLayoutVariant.SIDEBAR);
                cfg.setLayoutVariant(variant.name());
                saveConfigQuietly(cfg);
                if (parentScreen instanceof RodelTitleScreen titleScreen) {
                    titleScreen.setLayoutVariant(variant, false);
                }
            },
            "title screen layout sidebar centered home style"
        ));

        // 4K Stylized Vista Toggle
        items.add(new SettingItemModel.ToggleItem(
            "appearance_stylized_vista",
            SettingsCategory.APPEARANCE,
            rodelGroup,
            tr("rodel_ui.settings.appearance.vista"),
            tr("rodel_ui.settings.appearance.vista.desc"),
            null,
            null,
            true,
            cfg::useStylizedBackdrop,
            val -> {
                cfg.setStylizedBackdrop(val);
                saveConfigQuietly(cfg);
            },
            Boolean.TRUE,
            "4k stylized vista backdrop panorama title background"
        ));

        // In-Game HUD Overhaul Toggle
        items.add(new SettingItemModel.ToggleItem(
            "appearance_ingame_hud",
            SettingsCategory.APPEARANCE,
            rodelGroup,
            tr("rodel_ui.settings.appearance.ingame_hud"),
            tr("rodel_ui.settings.appearance.ingame_hud.desc"),
            null,
            null,
            true,
            cfg::ingameHudEnabled,
            val -> {
                cfg.setIngameHudEnabled(val);
                saveConfigQuietly(cfg);
            },
            Boolean.TRUE,
            "rodel ingame hud hotbar vitals blur overhaul"
        ));

        // HUD Telemetry (Coordinates, Biome, Clock & Weather) Toggle
        items.add(new SettingItemModel.ToggleItem(
            "appearance_hud_telemetry",
            SettingsCategory.APPEARANCE,
            rodelGroup,
            tr("rodel_ui.settings.appearance.hud_telemetry"),
            tr("rodel_ui.settings.appearance.hud_telemetry.desc"),
            null,
            null,
            true,
            cfg::hudTelemetryEnabled,
            val -> {
                cfg.setHudTelemetryEnabled(val);
                saveConfigQuietly(cfg);
            },
            Boolean.TRUE,
            "hud telemetry coordinates biome clock weather day"
        ));

        // 3D Micro-Relief Voxel Vitals Toggle
        items.add(new SettingItemModel.ToggleItem(
            "appearance_hud_vitals_3d",
            SettingsCategory.APPEARANCE,
            rodelGroup,
            tr("rodel_ui.settings.appearance.hud_vitals_3d"),
            tr("rodel_ui.settings.appearance.hud_vitals_3d.desc"),
            null,
            null,
            true,
            cfg::hudVitals3dEnabled,
            val -> {
                cfg.setHudVitals3dEnabled(val);
                saveConfigQuietly(cfg);
            },
            Boolean.TRUE,
            "hud 3d voxel miniature hearts armor hunger air vitals"
        ));

        // Saturation & Held-Food Preview Toggle
        items.add(new SettingItemModel.ToggleItem(
            "appearance_hud_saturation",
            SettingsCategory.APPEARANCE,
            rodelGroup,
            tr("rodel_ui.settings.appearance.hud_saturation"),
            tr("rodel_ui.settings.appearance.hud_saturation.desc"),
            null,
            null,
            true,
            cfg::hudSaturationEnabled,
            val -> {
                cfg.setHudSaturationEnabled(val);
                saveConfigQuietly(cfg);
            },
            Boolean.TRUE,
            "hud saturation food hunger preview appleskin nutrition"
        ));

        // Immersive 3A Camera Transitions & Character Pose
        items.add(new SettingItemModel.ToggleItem(
            "appearance_immersive_camera",
            SettingsCategory.APPEARANCE,
            immersiveGroup,
            tr("rodel_ui.settings.appearance.immersive_camera"),
            tr("rodel_ui.settings.appearance.immersive_camera.desc"),
            null,
            null,
            true,
            cfg::immersiveCameraEnabled,
            val -> {
                cfg.setImmersiveCameraEnabled(val);
                saveConfigQuietly(cfg);
            },
            Boolean.TRUE,
            "immersive camera transition third person orbit inventory workstation container"
        ));

        items.add(new SettingItemModel.ToggleItem(
            "appearance_immersive_pose",
            SettingsCategory.APPEARANCE,
            immersiveGroup,
            tr("rodel_ui.settings.appearance.immersive_pose"),
            tr("rodel_ui.settings.appearance.immersive_pose.desc"),
            null,
            null,
            true,
            cfg::immersivePlayerPoseEnabled,
            val -> {
                cfg.setImmersivePlayerPoseEnabled(val);
                saveConfigQuietly(cfg);
            },
            Boolean.TRUE,
            "immersive player character pose crouch rummage craft animation"
        ));

        items.add(new SettingItemModel.SegmentedItem(
            "appearance_immersive_style",
            SettingsCategory.APPEARANCE,
            immersiveGroup,
            tr("rodel_ui.settings.appearance.immersive_style"),
            tr("rodel_ui.settings.appearance.immersive_style.desc"),
            null,
            null,
            true,
            List.of(
                OptionChoice.of(
                    ImmersiveCameraStyle.HERO_SIDE.name(),
                    tr("rodel_ui.settings.appearance.immersive_style.hero_side")
                ),
                OptionChoice.of(
                    ImmersiveCameraStyle.OVER_SHOULDER.name(),
                    tr("rodel_ui.settings.appearance.immersive_style.over_shoulder")
                ),
                OptionChoice.of(
                    ImmersiveCameraStyle.SUBTLE_ZOOM.name(),
                    tr("rodel_ui.settings.appearance.immersive_style.subtle_zoom")
                )
            ),
            () -> cfg.immersiveCameraStyle().name(),
            val -> {
                cfg.setImmersiveCameraStyle(
                    ImmersiveCameraStyle.parseOrDefault(val, ImmersiveCameraStyle.HERO_SIDE)
                );
                saveConfigQuietly(cfg);
            },
            "immersive camera style hero side over shoulder subtle zoom framing"
        ));

        items.add(new SettingItemModel.SegmentedItem(
            "appearance_immersive_speed",
            SettingsCategory.APPEARANCE,
            immersiveGroup,
            tr("rodel_ui.settings.appearance.immersive_speed"),
            tr("rodel_ui.settings.appearance.immersive_speed.desc"),
            null,
            null,
            true,
            List.of(
                OptionChoice.of(
                    ImmersiveTransitionSpeed.RELAXED.name(),
                    tr("rodel_ui.settings.appearance.immersive_speed.relaxed")
                ),
                OptionChoice.of(
                    ImmersiveTransitionSpeed.STANDARD.name(),
                    tr("rodel_ui.settings.appearance.immersive_speed.standard")
                ),
                OptionChoice.of(
                    ImmersiveTransitionSpeed.SNAPPY.name(),
                    tr("rodel_ui.settings.appearance.immersive_speed.snappy")
                )
            ),
            () -> cfg.immersiveTransitionSpeed().name(),
            val -> {
                cfg.setImmersiveTransitionSpeed(
                    ImmersiveTransitionSpeed.parseOrDefault(val, ImmersiveTransitionSpeed.STANDARD)
                );
                saveConfigQuietly(cfg);
            },
            "immersive camera speed cadence relaxed standard snappy transition"
        ));

        items.add(new SettingItemModel.SegmentedItem(
            "appearance_immersive_fallback",
            SettingsCategory.APPEARANCE,
            immersiveGroup,
            tr("rodel_ui.settings.appearance.immersive_fallback"),
            tr("rodel_ui.settings.appearance.immersive_fallback.desc"),
            null,
            null,
            true,
            List.of(
                OptionChoice.of(
                    ImmersiveFallbackStrategy.LIGHT_PUSH_IN.name(),
                    tr("rodel_ui.settings.appearance.immersive_fallback.light_push_in")
                ),
                OptionChoice.of(
                    ImmersiveFallbackStrategy.KEEP_VIEW.name(),
                    tr("rodel_ui.settings.appearance.immersive_fallback.keep_view")
                )
            ),
            () -> cfg.immersiveFallbackStrategy().name(),
            val -> {
                cfg.setImmersiveFallbackStrategy(
                    ImmersiveFallbackStrategy.parseOrDefault(val, ImmersiveFallbackStrategy.LIGHT_PUSH_IN)
                );
                saveConfigQuietly(cfg);
            },
            "immersive camera wall clipping fallback degraded push in keep view"
        ));

        items.add(new SettingItemModel.ToggleItem(
            "appearance_immersive_inventory",
            SettingsCategory.APPEARANCE,
            immersiveGroup,
            tr("rodel_ui.settings.appearance.immersive_inventory"),
            tr("rodel_ui.settings.appearance.immersive_inventory.desc"),
            null,
            null,
            true,
            cfg::immersiveInventoryEnabled,
            val -> {
                cfg.setImmersiveInventoryEnabled(val);
                saveConfigQuietly(cfg);
            },
            Boolean.TRUE,
            "immersive survival inventory backpack equipment rail camera"
        ));

        items.add(new SettingItemModel.ToggleItem(
            "appearance_immersive_workstations",
            SettingsCategory.APPEARANCE,
            immersiveGroup,
            tr("rodel_ui.settings.appearance.immersive_workstations"),
            tr("rodel_ui.settings.appearance.immersive_workstations.desc"),
            null,
            null,
            true,
            cfg::immersiveWorkstationsEnabled,
            val -> {
                cfg.setImmersiveWorkstationsEnabled(val);
                saveConfigQuietly(cfg);
            },
            Boolean.TRUE,
            "immersive crafting furnace anvil smithing enchanting workstation camera"
        ));

        items.add(new SettingItemModel.ToggleItem(
            "appearance_immersive_containers",
            SettingsCategory.APPEARANCE,
            immersiveGroup,
            tr("rodel_ui.settings.appearance.immersive_containers"),
            tr("rodel_ui.settings.appearance.immersive_containers.desc"),
            null,
            null,
            true,
            cfg::immersiveContainersEnabled,
            val -> {
                cfg.setImmersiveContainersEnabled(val);
                saveConfigQuietly(cfg);
            },
            Boolean.TRUE,
            "immersive chest barrel shulker hopper dispenser storage container camera"
        ));

        items.add(new SettingItemModel.ToggleItem(
            "appearance_immersive_modded",
            SettingsCategory.APPEARANCE,
            immersiveGroup,
            tr("rodel_ui.settings.appearance.immersive_modded"),
            tr("rodel_ui.settings.appearance.immersive_modded.desc"),
            null,
            null,
            true,
            cfg::immersiveModdedScreensEnabled,
            val -> {
                cfg.setImmersiveModdedScreensEnabled(val);
                saveConfigQuietly(cfg);
            },
            Boolean.TRUE,
            "immersive modded third party extension screens camera"
        ));

        // Resource Packs quick launch
        items.add(new SettingItemModel.ActionItem(
            "appearance_resource_packs",
            SettingsCategory.APPEARANCE,
            resourcesGroup,
            cleanCaption(tr("options.resourcepack")),
            tr("rodel_ui.settings.appearance.resource_packs.desc"),
            null,
            IconId.PACK,
            tr("rodel_ui.settings.appearance.open"),
            true,
            true,
            () -> minecraft.gui.setScreen(new PackSelectionScreen(
                minecraft.getResourcePackRepository(),
                repo -> {
                    opts.updateResourcePacks(repo);
                    minecraft.gui.setScreen(this);
                },
                minecraft.getResourcePackDirectory(),
                Component.translatable("resourcePack.title")
            )),
            "resource packs texture pack sound pack shader"
        ));

        // Credits & Attribution
        items.add(new SettingItemModel.ActionItem(
            "appearance_credits",
            SettingsCategory.APPEARANCE,
            resourcesGroup,
            cleanCaption(tr("options.credits_and_attribution")),
            tr("rodel_ui.settings.appearance.credits.desc"),
            null,
            IconId.INFO,
            tr("rodel_ui.settings.appearance.open"),
            false,
            true,
            () -> minecraft.gui.setScreen(new CreditsAndAttributionScreen(this)),
            "credits attribution licenses mojang"
        ));

        // Telemetry Data
        items.add(new SettingItemModel.ActionItem(
            "appearance_telemetry",
            SettingsCategory.APPEARANCE,
            resourcesGroup,
            cleanCaption(tr("options.telemetry")),
            tr("rodel_ui.settings.appearance.telemetry.desc"),
            null,
            IconId.STATS,
            tr("rodel_ui.settings.appearance.open"),
            false,
            minecraft.allowsTelemetry(),
            () -> minecraft.gui.setScreen(new TelemetryInfoScreen(this, opts)),
            "telemetry privacy analytics data"
        ));

        // Classic Vanilla Options fallback (for third-party mods injecting buttons into OptionsScreen)
        items.add(new SettingItemModel.ActionItem(
            "appearance_vanilla_options",
            SettingsCategory.APPEARANCE,
            resourcesGroup,
            tr("rodel_ui.settings.appearance.vanilla_options"),
            tr("rodel_ui.settings.appearance.vanilla_options.desc"),
            null,
            IconId.SETTINGS,
            tr("rodel_ui.settings.appearance.open"),
            false,
            true,
            () -> {
                OptionsScreen vanilla = new OptionsScreen(this, opts);
                allowVanillaOptionsInstance(vanilla);
                minecraft.gui.setScreen(vanilla);
            },
            "vanilla classic options screen mod compatibility"
        ));
    }

    private List<KeybindEntryModel> buildKeybindEntries(Options opts) {
        keyMappingsById.clear();
        KeyMapping[] sorted = Arrays.copyOf(opts.keyMappings, opts.keyMappings.length);
        Arrays.sort(sorted);

        List<KeybindEntryModel> entries = new ArrayList<>(sorted.length);
        for (KeyMapping mapping : sorted) {
            String id = mapping.getName();
            keyMappingsById.put(id, mapping);

            KeyMapping.Category cat = mapping.getCategory();
            String catId = cat.id().toString();
            String catLabel = cat.label().getString();
            String actionLabel = tr(mapping.getName());
            String defaultLabel = mapping.getDefaultKey().getDisplayName().getString();

            entries.add(new KeybindEntryModel(
                id,
                catId,
                catLabel,
                actionLabel,
                () -> mapping.getTranslatedKeyMessage().getString(),
                defaultLabel,
                mapping::isDefault,
                () -> hasKeybindConflict(mapping, opts.keyMappings),
                () -> describeKeybindConflicts(mapping, opts.keyMappings),
                (coreKey, coreMods) -> {
                    // Fallback path if triggered programmatically outside MC KeyEvent interception.
                    mapping.setKey(InputConstants.UNKNOWN);
                    KeyMapping.resetMapping();
                    opts.save();
                },
                coreBtn -> {
                    int mcBtn = switch (coreBtn) {
                        case 0 -> InputConstants.MOUSE_BUTTON_LEFT;
                        case 1 -> InputConstants.MOUSE_BUTTON_RIGHT;
                        case 2 -> InputConstants.MOUSE_BUTTON_MIDDLE;
                        default -> coreBtn + 1;
                    };
                    mapping.setKey(InputConstants.Type.MOUSE.getOrCreate(mcBtn));
                    KeyMapping.resetMapping();
                    opts.save();
                },
                () -> {
                    mapping.setKey(InputConstants.UNKNOWN);
                    KeyMapping.resetMapping();
                    opts.save();
                },
                () -> {
                    mapping.setKey(mapping.getDefaultKey());
                    KeyMapping.resetMapping();
                    opts.save();
                },
                id + " " + catLabel + " " + actionLabel
            ));
        }
        return entries;
    }

    private static boolean hasKeybindConflict(KeyMapping target, KeyMapping[] all) {
        if (target.isUnbound()) {
            return false;
        }
        for (KeyMapping other : all) {
            // Matches MC 26.3 KeyBindsList$KeyEntry: two default-only bindings (e.g. WASD vs F3+A/D DEBUG) do not conflict.
            if (other != target && target.same(other) && (!target.isDefault() || !other.isDefault())) {
                return true;
            }
        }
        return false;
    }

    private static String describeKeybindConflicts(KeyMapping target, KeyMapping[] all) {
        if (target.isUnbound()) {
            return null;
        }
        List<String> names = new ArrayList<>();
        for (KeyMapping other : all) {
            if (other != target && target.same(other) && (!target.isDefault() || !other.isDefault())) {
                names.add(Component.translatable(other.getName()).getString());
            }
        }
        if (names.isEmpty()) {
            return null;
        }
        return Component.translatable(
            "rodel_ui.settings.keybinds.conflict_tooltip",
            String.join(", ", names)
        ).getString();
    }

    private void resetAllKeybinds(Options opts) {
        for (KeyMapping mapping : opts.keyMappings) {
            mapping.setKey(mapping.getDefaultKey());
        }
        KeyMapping.resetMapping();
        opts.save();
    }

    private List<LanguageEntryModel> buildLanguageEntries() {
        List<LanguageEntryModel> entries = new ArrayList<>();
        Map<String, LanguageInfo> languages = minecraft.getLanguageManager().getLanguages();
        for (Map.Entry<String, LanguageInfo> entry : languages.entrySet()) {
            String code = entry.getKey();
            LanguageInfo info = entry.getValue();
            entries.add(new LanguageEntryModel(
                code,
                info.name(),
                info.region(),
                info.bidirectional(),
                code + " " + info.name() + " " + info.region()
            ));
        }
        return entries;
    }

    private void applyLanguageSelection(String code) {
        if (minecraft == null || code == null || code.isBlank()) {
            return;
        }
        if (code.equals(minecraft.getLanguageManager().getSelected())) {
            return;
        }
        minecraft.getLanguageManager().setSelected(code);
        minecraft.options.languageCode = code;
        minecraft.options.save();
        minecraft.reloadResourcePacks().thenRun(() -> minecraft.execute(() -> {
            if (minecraft.gui.screen() == this) {
                reloadLocalizedWorkbench();
            }
        }));
    }

    private SettingsStrings buildLocalizedStrings() {
        EnumMap<SettingsCategory, String> labels = new EnumMap<>(SettingsCategory.class);
        labels.put(SettingsCategory.VIDEO, tr("rodel_ui.settings.category.video"));
        labels.put(SettingsCategory.AUDIO, tr("rodel_ui.settings.category.audio"));
        labels.put(SettingsCategory.CONTROLS, tr("rodel_ui.settings.category.controls"));
        labels.put(SettingsCategory.LANGUAGE, tr("rodel_ui.settings.category.language"));
        labels.put(SettingsCategory.ACCESSIBILITY, tr("rodel_ui.settings.category.accessibility"));
        labels.put(SettingsCategory.CHAT, tr("rodel_ui.settings.category.chat"));
        labels.put(SettingsCategory.ONLINE_SKIN, tr("rodel_ui.settings.category.online_skin"));
        labels.put(SettingsCategory.APPEARANCE, tr("rodel_ui.settings.category.appearance"));

        EnumMap<SettingsCategory, String> subtitles = new EnumMap<>(SettingsCategory.class);
        subtitles.put(SettingsCategory.VIDEO, tr("rodel_ui.settings.category.video.subtitle"));
        subtitles.put(SettingsCategory.AUDIO, tr("rodel_ui.settings.category.audio.subtitle"));
        subtitles.put(SettingsCategory.CONTROLS, tr("rodel_ui.settings.category.controls.subtitle"));
        subtitles.put(SettingsCategory.LANGUAGE, tr("rodel_ui.settings.category.language.subtitle"));
        subtitles.put(SettingsCategory.ACCESSIBILITY, tr("rodel_ui.settings.category.accessibility.subtitle"));
        subtitles.put(SettingsCategory.CHAT, tr("rodel_ui.settings.category.chat.subtitle"));
        subtitles.put(SettingsCategory.ONLINE_SKIN, tr("rodel_ui.settings.category.online_skin.subtitle"));
        subtitles.put(SettingsCategory.APPEARANCE, tr("rodel_ui.settings.category.appearance.subtitle"));

        return new SettingsStrings(
            cleanCaption(tr("options.title")),
            CommonComponents.GUI_BACK.getString(),
            tr("rodel_ui.settings.search_placeholder"),
            tr("rodel_ui.settings.clear_search"),
            tr("rodel_ui.settings.no_results.title"),
            tr("rodel_ui.settings.no_results.desc"),
            tr("rodel_ui.settings.search_results"),
            tr("rodel_ui.settings.search_results_count"),
            tr("rodel_ui.settings.restart_required.title"),
            CommonComponents.OPTION_ON.getString(),
            CommonComponents.OPTION_OFF.getString(),
            tr("rodel_ui.theme.light"),
            tr("rodel_ui.theme.dark"),
            tr("rodel_ui.settings.controls.tab.general"),
            tr("rodel_ui.settings.controls.tab.keybinds"),
            tr("rodel_ui.settings.keybinds.all"),
            tr("rodel_ui.settings.keybinds.filter_placeholder"),
            tr("rodel_ui.settings.keybinds.conflicts.title"),
            tr("rodel_ui.settings.keybinds.conflicts.desc"),
            tr("controls.resetAll"),
            tr("key.keyboard.unknown"),
            tr("rodel_ui.settings.keybinds.listening"),
            cleanCaption(tr("options.language")),
            tr("rodel_ui.settings.language.subtitle"),
            tr("rodel_ui.settings.language.filter_placeholder"),
            tr("rodel_ui.settings.language.locate_current"),
            tr("rodel_ui.settings.language.active"),
            tr("rodel_ui.settings.combo.filter_placeholder"),
            labels,
            subtitles
        );
    }

    private void saveConfigQuietly(RodelUiConfig cfg) {
        try {
            cfg.save();
        } catch (IOException e) {
            LOGGER.warn("Failed to persist Rodel UI config", e);
        }
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static String cleanHeader(String raw) {
        return raw != null ? raw.strip() : "";
    }

    private static String detectBackendLabel() {
        String name = RodelPipelines.backendName();
        if (name.toLowerCase().contains("vulkan")) {
            return "Vulkan";
        }
        if (name.toLowerCase().contains("opengl")) {
            return "OpenGL";
        }
        return name;
    }
}
