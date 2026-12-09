package io.github.richasy.rodel.ui.screens.settings;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.AbstractButtonNode;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.KeybindRecorder;
import io.github.richasy.rodel.ui.core.widget.NavRail;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.Slider;
import io.github.richasy.rodel.ui.core.widget.TabStrip;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LanguageBadgeCatalog;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.title.ProgressiveAtmosphereNode;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

final class SettingsWorkbenchTest {

    private static final class Fixture {
        final AtomicBoolean vsync = new AtomicBoolean(true);
        final AtomicBoolean shadows = new AtomicBoolean(true);
        final AtomicReference<String> graphicsPreset = new AtomicReference<>("fancy");
        final AtomicReference<String> soundDevice = new AtomicReference<>("default");
        final AtomicReference<Double> renderDistance = new AtomicReference<>(16.0);
        final AtomicReference<Double> masterVolume = new AtomicReference<>(0.8);
        final AtomicBoolean autoJump = new AtomicBoolean(false);
        final AtomicBoolean forceUnicode = new AtomicBoolean(false);
        final AtomicBoolean highContrast = new AtomicBoolean(false);
        final AtomicBoolean chatColors = new AtomicBoolean(true);
        final AtomicBoolean capeVisible = new AtomicBoolean(true);
        final AtomicInteger resourcePackClicks = new AtomicInteger();
        final AtomicInteger backClicks = new AtomicInteger();
        final AtomicReference<String> selectedLanguage = new AtomicReference<>("en_us");
        final AtomicReference<String> forwardKey = new AtomicReference<>("W");
        final AtomicReference<String> jumpKey = new AtomicReference<>("W");
        final AtomicBoolean anisotropyEnabled = new AtomicBoolean(false);
        final AtomicBoolean restartNeeded = new AtomicBoolean(false);

        SettingsWorkbenchState build(SettingsCategory initialCategory, ThemeMode themeMode) {
            List<SettingItemModel> items = List.of(
                new SettingItemModel.ToggleItem(
                    "vsync", SettingsCategory.VIDEO, "Display", "VSync",
                    "Synchronize frame presentation with monitor refresh rate", null,
                    null, true, vsync::get, vsync::set, true, "vsync vertical sync display"
                ),
                new SettingItemModel.SegmentedItem(
                    "graphics_preset", SettingsCategory.VIDEO, "Quality", "Graphics Preset",
                    "Choose overall visual fidelity preset", null,
                    null, true,
                    List.of(
                        SettingItemModel.OptionChoice.of("fast", "Fast"),
                        SettingItemModel.OptionChoice.of("fancy", "Fancy"),
                        SettingItemModel.OptionChoice.of("fabulous", "Fabulous"),
                        SettingItemModel.OptionChoice.of("custom", "Custom")
                    ),
                    graphicsPreset::get,
                    val -> {
                        graphicsPreset.set(val);
                        if ("fast".equals(val)) {
                            renderDistance.set(8.0);
                            shadows.set(false);
                        } else if ("fabulous".equals(val)) {
                            renderDistance.set(24.0);
                            shadows.set(true);
                        }
                    },
                    "graphics quality fast fancy fabulous preset"
                ),
                new SettingItemModel.SliderItem(
                    "render_distance", SettingsCategory.VIDEO, "Quality", "Render Distance",
                    "Maximum terrain chunk visibility radius", null,
                    null, true, 2.0, 32.0, 1.0, true, 16.0,
                    renderDistance::get,
                    v -> {
                        renderDistance.set(v);
                        graphicsPreset.set("custom");
                    },
                    v -> Math.round(v) + " chunks",
                    "render distance chunks view"
                ),
                new SettingItemModel.ToggleItem(
                    "entity_shadows", SettingsCategory.VIDEO, "Quality", "Entity Shadows",
                    "Render soft ground shadows underneath entities", null,
                    null, true, shadows::get, shadows::set, true, "entity shadows"
                ),
                new SettingItemModel.SliderItem(
                    "anisotropy", SettingsCategory.VIDEO, "Quality", "Anisotropic Filtering",
                    "Improves texture sharpness at grazing angles", null,
                    null, false, 0.0, 4.0, 1.0, true, 0.0,
                    () -> 0.0, v -> {}, v -> v <= 0.5 ? "Off" : (1 << (int) Math.round(v)) + "x",
                    "anisotropic filtering"
                ),
                new SettingItemModel.SliderItem(
                    "master_volume", SettingsCategory.AUDIO, "Volume Mixer", "Master Volume",
                    "Global game audio output level", null,
                    null, true, 0.0, 1.0, 0.05, false, 1.0,
                    masterVolume::get, masterVolume::set,
                    v -> Math.round(v * 100.0) + "%",
                    "master volume audio sound"
                ),
                new SettingItemModel.ComboItem(
                    "sound_device", SettingsCategory.AUDIO, "Audio Output", "Sound Device",
                    "Select active audio playback device", null,
                    null, true, true,
                    List.of(
                        SettingItemModel.OptionChoice.of("default", "System Default"),
                        SettingItemModel.OptionChoice.of("headphones", "Studio Headphones"),
                        SettingItemModel.OptionChoice.of("hdmi", "DisplayPort Audio"),
                        SettingItemModel.OptionChoice.of("dac", "USB DAC"),
                        SettingItemModel.OptionChoice.of("speakers", "Desktop Speakers")
                    ),
                    soundDevice::get, soundDevice::set, "sound device output speaker"
                ),
                new SettingItemModel.ToggleItem(
                    "auto_jump", SettingsCategory.CONTROLS, "Gameplay Controls", "Auto-Jump",
                    "Automatically jump over single-block ledges", null,
                    null, true, autoJump::get, autoJump::set, false, "auto jump movement"
                ),
                new SettingItemModel.ToggleItem(
                    "force_unicode", SettingsCategory.LANGUAGE, "Font Settings", "Force Unicode Font",
                    "Always render using the high-coverage Unicode glyph sheet", null,
                    null, true, forceUnicode::get, forceUnicode::set, false, "unicode font glyph"
                ),
                new SettingItemModel.ToggleItem(
                    "high_contrast", SettingsCategory.ACCESSIBILITY, "Visual Comfort", "High Contrast",
                    "Enhance UI borders and contrast for legibility", null,
                    null, true, highContrast::get, highContrast::set, false, "high contrast accessibility"
                ),
                new SettingItemModel.ToggleItem(
                    "chat_colors", SettingsCategory.CHAT, "Chat Formatting", "Chat Colors",
                    "Display colored formatting codes in chat messages", null,
                    null, true, chatColors::get, chatColors::set, true, "chat colors formatting"
                ),
                new SettingItemModel.ToggleItem(
                    "skin_cape", SettingsCategory.ONLINE_SKIN, "Skin Layers", "Cape",
                    "Show equipped character cape", null,
                    null, true, capeVisible::get, capeVisible::set, true, "skin cape layer"
                ),
                new SettingItemModel.ActionItem(
                    "resource_packs", SettingsCategory.APPEARANCE, "Resource Packs & Info", "Resource Packs",
                    "Manage active texture and audio resource packs", null,
                    IconId.PACK, "Open Packs", true, true, resourcePackClicks::incrementAndGet,
                    "resource packs textures"
                )
            );

            List<KeybindEntryModel> keybinds = List.of(
                new KeybindEntryModel(
                    "key.forward", "movement", "Movement", "Walk Forwards",
                    forwardKey::get, "W",
                    () -> "W".equals(forwardKey.get()),
                    () -> forwardKey.get().equals(jumpKey.get()) && !"Not Bound".equals(forwardKey.get()),
                    () -> forwardKey.get().equals(jumpKey.get()) ? "Conflicts with: Jump" : null,
                    (code, mods) -> forwardKey.set(KeybindRecorder.formatKey(code, mods)),
                    btn -> forwardKey.set(KeybindRecorder.formatMouseButton(btn)),
                    () -> forwardKey.set("Not Bound"),
                    () -> forwardKey.set("W"),
                    "walk forward movement w"
                ),
                new KeybindEntryModel(
                    "key.jump", "movement", "Movement", "Jump",
                    jumpKey::get, "Space",
                    () -> "Space".equals(jumpKey.get()),
                    () -> forwardKey.get().equals(jumpKey.get()) && !"Not Bound".equals(jumpKey.get()),
                    () -> forwardKey.get().equals(jumpKey.get()) ? "Conflicts with: Walk Forwards" : null,
                    (code, mods) -> jumpKey.set(KeybindRecorder.formatKey(code, mods)),
                    btn -> jumpKey.set(KeybindRecorder.formatMouseButton(btn)),
                    () -> jumpKey.set("Not Bound"),
                    () -> jumpKey.set("Space"),
                    "jump movement space"
                )
            );

            List<LanguageEntryModel> languages = List.of(
                new LanguageEntryModel("en_us", "English", "United States", false, "english us default"),
                new LanguageEntryModel("zh_cn", "简体中文", "中国大陆", false, "chinese simplified zh_cn"),
                new LanguageEntryModel("ja_jp", "日本語", "日本", false, "japanese ja_jp")
            );

            SettingsWorkbenchState[] stateRef = new SettingsWorkbenchState[1];
            SettingsWorkbenchState state = new SettingsWorkbenchState(
                initialCategory,
                themeMode,
                "Vulkan",
                restartNeeded.get(),
                "Restart Minecraft to switch graphics backend.",
                selectedLanguage.get(),
                items,
                keybinds,
                languages,
                backClicks::incrementAndGet,
                null,
                selectedLanguage::set,
                () -> {
                    forwardKey.set("W");
                    jumpKey.set("Space");
                },
                () -> {
                    if (stateRef[0] != null) {
                        stateRef[0].restartRequired().set(restartNeeded.get());
                    }
                },
                id -> !"anisotropy".equals(id) || anisotropyEnabled.get(),
                SettingsStrings.englishDefaults()
            );
            stateRef[0] = state;
            return state;
        }
    }

    @Test
    void allEightCategoriesRenderCleanlyAcrossDarkLightAndHighContrastThemes() {
        for (UiTheme theme : new UiTheme[] {RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST}) {
            for (float[] viewport : new float[][] {{1280f, 720f}, {860f, 600f}}) {
                Fixture fixture = new Fixture();
                for (SettingsCategory category : SettingsCategory.values()) {
                    SettingsWorkbenchState state = fixture.build(category, theme.mode());
                    Box root = SettingsWorkbenchView.compose(state, viewport[0], viewport[1]);
                    UiRoot ui = new UiRoot(root);
                    ui.setTheme(theme);
                    SettingsWorkbenchView.playEntrance(root, ui.motion(), true);

                    RecordingCanvas canvas = new RecordingCanvas();
                    ui.render(canvas, viewport[0], viewport[1], 0.016f, TextMeasurer.MONOSPACE_TEST);

                    assertFalse(canvas.commands().isEmpty(), "Expected draw commands for " + category);
                    assertNotNull(ui.findById("settings-nav"));
                    assertNotNull(ui.findById("settings-search"));
                    assertNotNull(ui.findById("settings-back"));
                    assertNotNull(ui.findById("settings-backend-badge"));

                    if (theme.isHighContrast()) {
                        assertTrue(
                            canvas.commands().stream().noneMatch(DrawCommand.Shadow.class::isInstance),
                            "High Contrast must emit zero shadows for " + category
                        );
                        assertTrue(
                            canvas.commands().stream().noneMatch(DrawCommand.Acrylic.class::isInstance),
                            "High Contrast must emit zero acrylic blur for " + category
                        );
                    }
                }
            }
        }
    }

    @Test
    void crossCategorySearchFiltersHighlightsWithoutLeftPillAndShowsEmptyState() {
        Fixture fixture = new Fixture();
        SettingsWorkbenchState state = fixture.build(SettingsCategory.VIDEO, ThemeMode.DARK);
        Box root = SettingsWorkbenchView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        TextInput search = assertInstanceOf(TextInput.class, ui.findById("settings-search"));
        ui.focus(search);

        // Search across categories: "master" matches Audio's Master Volume even while Video is active.
        for (char c : "master".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        RecordingCanvas searchCanvas = new RecordingCanvas();
        ui.render(searchCanvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        SettingRow masterRow = assertInstanceOf(SettingRow.class, ui.findById("setting-row-master_volume"));
        SettingRow vsyncRow = assertInstanceOf(SettingRow.class, ui.findById("setting-row-vsync"));
        assertTrue(masterRow.isVisible());
        assertTrue(masterRow.isHighlighted());
        assertFalse(vsyncRow.isVisible());
        assertFalse(ui.findById("settings-search-empty").isVisible());

        // Strict Fluent Selection Indicator discipline: matched SettingRow uses tint ONLY, NEVER a 3px left bar!
        Rect rowBounds = masterRow.bounds();
        boolean hasLeftPillInRow = searchCanvas.commands().stream()
            .filter(DrawCommand.Surface.class::isInstance)
            .map(DrawCommand.Surface.class::cast)
            .map(DrawCommand.Surface::bounds)
            .anyMatch(r -> r.width() <= 4f
                && r.height() >= 10f
                && r.x() >= rowBounds.x() - 1f
                && r.x() <= rowBounds.x() + 6f
                && r.y() >= rowBounds.y()
                && r.bottom() <= rowBounds.bottom());
        assertFalse(hasLeftPillInRow, "Search-highlighted SettingRow must NEVER draw a 3px left selection pill");

        // Search matches languages too ("简体中文").
        search.clear();
        for (char c : "zh_cn".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.findById("settings-language-card").isVisible());
        assertTrue(ui.findById("language-row-zh_cn").isVisible());
        assertFalse(ui.findById("language-row-ja_jp").isVisible());

        // Search matches keybinds too ("jump").
        search.clear();
        for (char c : "jump".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.findById("keybind-row-key.jump").isVisible());
        assertTrue(ui.findById("setting-row-auto_jump").isVisible());

        // Zero matches shows EmptyState.
        search.clear();
        for (char c : "nonexistent_xyz_option".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.findById("settings-search-empty").isVisible());

        // Escape clears search and restores active category view.
        assertTrue(ui.keyDown(KeyCode.ESCAPE, 0));
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertFalse(ui.findById("settings-search-empty").isVisible());
        assertTrue(vsyncRow.isVisible());
        assertFalse(vsyncRow.isHighlighted());
    }

    @Test
    void interactiveControlsMutateStateAndSyncDependentWidgetsLive() {
        Fixture fixture = new Fixture();
        SettingsWorkbenchState state = fixture.build(SettingsCategory.VIDEO, ThemeMode.DARK);
        Box root = SettingsWorkbenchView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // ToggleSwitch mutates backing boolean.
        ToggleSwitch vsync = assertInstanceOf(ToggleSwitch.class, ui.findById("setting-ctrl-vsync"));
        assertTrue(fixture.vsync.get());
        vsync.toggle();
        assertFalse(fixture.vsync.get());

        // SegmentedControl for Graphics Preset cascades live to Render Distance & Entity Shadows!
        @SuppressWarnings("unchecked")
        SegmentedControl<String> preset = assertInstanceOf(SegmentedControl.class, ui.findById("setting-ctrl-graphics_preset"));
        Slider distance = assertInstanceOf(Slider.class, ui.findById("setting-ctrl-render_distance"));
        ToggleSwitch shadows = assertInstanceOf(ToggleSwitch.class, ui.findById("setting-ctrl-entity_shadows"));
        assertEquals(16.0, distance.value(), 0.01);
        assertTrue(shadows.isChecked());

        // Click "Fast" segment via keyboard Left arrow from Fancy.
        ui.focus(preset);
        assertTrue(ui.keyDown(KeyCode.LEFT, 0));
        assertEquals("fast", fixture.graphicsPreset.get());
        assertEquals(8.0, distance.value(), 0.01, "Dependent Slider must update live when GraphicsPreset changes");
        assertFalse(shadows.isChecked(), "Dependent ToggleSwitch must update live when GraphicsPreset changes");

        // Slider keyboard step updates value and switches GraphicsPreset to custom live.
        ui.focus(distance);
        assertTrue(ui.keyDown(KeyCode.RIGHT, 0));
        assertEquals(9.0, fixture.renderDistance.get(), 0.01);
        assertEquals("custom", preset.value(), "GraphicsPreset must sync live to custom after tweaking quality slider");

        // Switch to Audio via NavRail and test ComboBox selection.
        @SuppressWarnings("unchecked")
        NavRail<SettingsCategory> nav = assertInstanceOf(NavRail.class, ui.findById("settings-nav"));
        ui.focus(nav);
        assertTrue(ui.keyDown(KeyCode.DOWN, 0));
        assertEquals(SettingsCategory.AUDIO, state.activeCategory().get());
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        @SuppressWarnings("unchecked")
        ComboBox<String> deviceCombo = assertInstanceOf(ComboBox.class, ui.findById("setting-ctrl-sound_device"));
        deviceCombo.openPopup();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.overlays().hasOverlays());
        UiNode<?> secondDevice = ui.findById("combobox-popup-setting-ctrl-sound_device-item-1");
        assertNotNull(secondDevice);
        Rect optRect = secondDevice.bounds();
        ui.pointerDown(optRect.x() + 10f, optRect.y() + 10f, 0);
        ui.pointerUp(optRect.x() + 10f, optRect.y() + 10f, 0);
        assertEquals("headphones", fixture.soundDevice.get());

        // Switch to Controls -> Key Binds tab, verify conflict banner + Reset All resolves conflict.
        state.activeCategory().set(SettingsCategory.CONTROLS);
        state.syncView();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        @SuppressWarnings("unchecked")
        TabStrip<String> tabs = assertInstanceOf(TabStrip.class, ui.findById("settings-controls-tabs"));
        ui.focus(tabs);
        assertTrue(ui.keyDown(KeyCode.RIGHT, 0));
        assertEquals(SettingsWorkbenchState.CONTROLS_TAB_KEYBINDS, state.controlsSubTab().get());
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.findById("settings-keybind-conflicts").isVisible());
        assertEquals(2, state.conflictCount());

        BevelButton resetAll = assertInstanceOf(BevelButton.class, ui.findById("settings-keybind-reset-all"));
        resetAll.triggerClick();
        assertEquals(0, state.conflictCount());
        assertFalse(ui.findById("settings-keybind-conflicts").isVisible());

        // Switch to Language and select zh_cn via keyboard Enter on language row.
        state.activeCategory().set(SettingsCategory.LANGUAGE);
        state.syncView();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        UiNode<?> zhRow = ui.findById("language-row-zh_cn");
        assertNotNull(zhRow);
        ui.focus(zhRow);
        assertTrue(ui.keyDown(KeyCode.ENTER, 0));
        assertEquals("zh_cn", fixture.selectedLanguage.get());
        assertEquals("zh_cn", state.selectedLanguageCode().get());

        // Restart banner dynamically appears when restartRequired flips true.
        fixture.restartNeeded.set(true);
        state.syncView();
        assertTrue(ui.findById("settings-restart-banner").isVisible());

        // Back button fires callback cleanly.
        AbstractButtonNode<?> backBtn = assertInstanceOf(AbstractButtonNode.class, ui.findById("settings-back"));
        backBtn.triggerClick();
        assertEquals(1, fixture.backClicks.get());
    }

    @Test
    void settingsUsesBorderlessFullscreenExpandStageZeroDuplicateIconsAndRestrainedPageTransitions() {
        Fixture fixture = new Fixture();
        SettingsWorkbenchState state = fixture.build(SettingsCategory.VIDEO, ThemeMode.DARK);
        Box root = SettingsWorkbenchView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);

        // Backdrop expands seamlessly from left progressive blur to full-screen frosted background.
        LivingBackdropNode backdrop = assertInstanceOf(LivingBackdropNode.class, ui.findById("settings-backdrop"));
        assertEquals(LivingBackdropNode.Style.FULLSCREEN_EXPAND, backdrop.style());

        // Verify Title-to-Settings entrance choreography (-6px left rail, +16px Y floating borderless details).
        SettingsWorkbenchView.playEntrance(root, ui.motion(), false);
        UiNode<?> leftRail = ui.findById("settings-left-rail");
        UiNode<?> stagePane = ui.findById("settings-stage-pane");
        UiNode<?> stageHeader = ui.findById("settings-stage-header");
        UiNode<?> contentColumn = ui.findById("settings-content-column");
        assertNotNull(leftRail);
        assertNotNull(stagePane);
        assertNotNull(stageHeader);
        assertNotNull(contentColumn);
        assertEquals(-6f, leftRail.visual().offsetX(), 1e-4f);
        assertEquals(0f, stagePane.visual().offsetX(), 1e-4f);
        assertEquals(16f, stagePane.visual().offsetY(), 1e-4f);
        assertEquals(0f, backdrop.curtainProgress(), 1e-4f);

        // Snap and render full layout.
        SettingsWorkbenchView.playEntrance(root, ui.motion(), true);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Back icon button sits directly to the left of the Settings title on the same horizontal row.
        UiNode<?> titleRow = ui.findById("settings-title-row");
        UiNode<?> backIcon = ui.findById("settings-back");
        UiNode<?> titleLbl = ui.findById("settings-title");
        assertNotNull(titleRow);
        assertNotNull(backIcon);
        assertNotNull(titleLbl);
        assertTrue(backIcon.bounds().right() <= titleLbl.bounds().x() + 0.5f,
            "Back icon button must sit left of Options headline on the same row");
        assertEquals(
            backIcon.bounds().y() + backIcon.bounds().height() * 0.5f,
            titleLbl.bounds().y() + titleLbl.bounds().height() * 0.5f,
            4f,
            "Back icon button and Options headline must share one vertically aligned row"
        );

        // Backdrop emits styleMode 3.0 (FULLSCREEN_EXPAND) and settled curtainProgress 1.0.
        ProgressiveAtmosphereNode.Payload atmos = canvas.commands().stream()
            .filter(DrawCommand.Custom.class::isInstance)
            .map(c -> (ProgressiveAtmosphereNode.Payload) ((DrawCommand.Custom) c).payload())
            .findFirst()
            .orElseThrow();
        assertEquals(3f, atmos.styleMode(), 1e-4f);
        assertEquals(1f, atmos.curtainProgress(), 1e-4f);

        // Unified canonical page header geometry (sideInset=44, backButtonTop=31, stageTop=28, bottom=28, colW=304)
        // + generous 52px open breathing gutter + top-aligned borderless settings column.
        float expectedSide = EditorialHeader.pageSideInset(1280f, 720f);
        float expectedBackTop = EditorialHeader.backButtonTop(1280f, 720f);
        float expectedStageTop = EditorialHeader.pageTopInset(1280f, 720f);
        float expectedBottom = EditorialHeader.pageBottomInset(1280f, 720f);
        assertEquals(expectedSide, leftRail.bounds().x(), 0.5f);
        assertEquals(expectedBackTop, leftRail.bounds().y(), 0.5f);
        assertEquals(304f, leftRail.bounds().width(), 0.5f);
        assertEquals(720f - expectedBottom, leftRail.bounds().bottom(), 0.5f);
        assertEquals(expectedSide + 304f + 52f, stagePane.bounds().x(), 0.5f);
        assertEquals(expectedStageTop, stagePane.bounds().y(), 0.5f);
        assertEquals(720f - expectedBottom, stagePane.bounds().bottom(), 0.5f);

        // ScrollArea sits strictly flush against the right edge of the window while cards retain right breathing margin.
        UiNode<?> contentScroll = ui.findById("settings-scroll");
        SettingRow vsyncRow = assertInstanceOf(SettingRow.class, ui.findById("setting-row-vsync"));
        assertNotNull(contentScroll);
        assertEquals(1280f, contentScroll.bounds().right(), 0.5f, "Settings ScrollArea must be flush with window right edge");
        assertEquals(1280f - 44f, vsyncRow.bounds().right(), 0.5f, "Cards must retain right breathing margin from edge scrollbar");

        // Wide viewport: ScrollArea stays flush at 1920px while cards remain cleanly capped at 860px wide.
        SettingsWorkbenchState wideState = fixture.build(SettingsCategory.VIDEO, ThemeMode.DARK);
        Box wideRoot = SettingsWorkbenchView.compose(wideState, 1920f, 1080f);
        UiRoot wideUi = new UiRoot(wideRoot);
        wideUi.setTheme(RodelThemes.DARK);
        wideUi.render(new RecordingCanvas(), 1920f, 1080f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        UiNode<?> wideScroll = wideUi.findById("settings-scroll");
        SettingRow wideVsyncRow = assertInstanceOf(SettingRow.class, wideUi.findById("setting-row-vsync"));
        assertNotNull(wideScroll);
        assertEquals(1920f, wideScroll.bounds().right(), 0.5f, "Wide viewport ScrollArea must sit flush at right edge");
        assertEquals(860f, wideVsyncRow.bounds().width(), 0.5f, "Wide viewport cards must cap cleanly at 860px");

        // Search box fills left column width cleanly; theme toggle lives strictly on the Title Screen (not sub-screens).
        UiNode<?> search = ui.findById("settings-search");
        assertNotNull(search);
        assertNull(ui.findById("settings-theme-toggle"), "Corner theme toggle must appear only on the main Title Screen");
        assertEquals(304f, search.bounds().width(), 0.5f);
        assertEquals(36f, search.bounds().height(), 0.5f);

        // Borderless Settings stage emits ZERO enclosing Acrylic sheet and ZERO nested cards!
        long stageAcrylics = canvas.commands().stream()
            .filter(DrawCommand.Acrylic.class::isInstance)
            .map(DrawCommand.Acrylic.class::cast)
            .filter(ac -> !ac.bounds().equals(search.bounds()))
            .count();
        assertEquals(0L, stageAcrylics, "Borderless Settings stage must emit ZERO rectangular Acrylic box passes");

        // Unified sharp 90-degree geometry: zero rounded corners anywhere across the Settings screen.
        for (DrawCommand cmd : canvas.commands()) {
            if (cmd instanceof DrawCommand.Surface s) {
                assertEquals(0f, s.cornerRadius(), 1e-4f, "Settings surfaces must strictly use 90-degree corners");
            } else if (cmd instanceof DrawCommand.Reveal rev) {
                assertEquals(0f, rev.cornerRadius(), 1e-4f, "Settings Reveal glow must strictly use 90-degree corners");
            } else if (cmd instanceof DrawCommand.Acrylic ac) {
                assertEquals(0f, ac.cornerRadius(), 1e-4f, "Settings Acrylic must strictly use 90-degree corners");
            }
        }

        // Regular Video rows emit ZERO repeated decorative leading icons inside stagePane.
        long iconsInVideoStage = canvas.commands().stream()
            .filter(DrawCommand.Icon.class::isInstance)
            .map(DrawCommand.Icon.class::cast)
            .filter(ic -> stagePane.bounds().contains(ic.x(), ic.y()))
            .count();
        assertEquals(0L, iconsInVideoStage, "Icon-less Video settings rows must emit zero decorative leading icons");

        // Switching category triggers restrained page transition (+4px header, +10px content) without layout recompute!
        @SuppressWarnings("unchecked")
        NavRail<SettingsCategory> nav = assertInstanceOf(NavRail.class, ui.findById("settings-nav"));
        ui.focus(nav);
        assertTrue(ui.keyDown(KeyCode.DOWN, 0));
        assertEquals(SettingsCategory.AUDIO, state.activeCategory().get());
        assertTrue(ui.motion().isAnimating(), "Switching category must trigger restrained page transition");
        assertEquals(4f, stageHeader.visual().offsetY(), 1e-4f);
        assertEquals(10f, contentColumn.visual().offsetY(), 1e-4f);
        for (int i = 0; i < 20; i++) {
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        assertFalse(ui.motion().isAnimating());
        assertTrue(stageHeader.visual().isIdentity());
        assertTrue(contentColumn.visual().isIdentity());

        // Switching Controls sub-tab (General -> Key Binds) triggers restrained transition & zero repeated keyboard icons.
        state.activeCategory().set(SettingsCategory.CONTROLS);
        state.syncView();
        for (int i = 0; i < 20; i++) {
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        @SuppressWarnings("unchecked")
        TabStrip<String> tabs = assertInstanceOf(TabStrip.class, ui.findById("settings-controls-tabs"));
        UiNode<?> headerTitle = ui.findById("settings-section-title");
        assertNotNull(headerTitle);
        assertEquals(stagePane.bounds().x(), headerTitle.bounds().x(), 0.5f,
            "Section header title must align flush left with stagePane");
        assertEquals(stagePane.bounds().x(), tabs.children().getFirst().bounds().x(), 0.5f,
            "First Controls tab must align flush left with section header and cards");
        ui.focus(tabs);
        assertTrue(ui.keyDown(KeyCode.RIGHT, 0));
        assertEquals(SettingsWorkbenchState.CONTROLS_TAB_KEYBINDS, state.controlsSubTab().get());
        assertTrue(ui.motion().isAnimating(), "Switching Controls sub-tab must trigger restrained transition");
        assertEquals(4f, stageHeader.visual().offsetY(), 1e-4f);
        assertEquals(10f, contentColumn.visual().offsetY(), 1e-4f);
        for (int i = 0; i < 20; i++) {
            canvas.clear();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }

        // Key Binds toolbar stays strictly single-row with searchable category ComboBox + local filter + Reset button.
        UiNode<?> kbToolbar = ui.findById("settings-keybind-toolbar");
        UiNode<?> kbCombo = ui.findById("settings-keybind-category-combo");
        UiNode<?> kbFilter = ui.findById("settings-keybind-filter");
        UiNode<?> kbReset = ui.findById("settings-keybind-reset-all");
        assertNotNull(kbToolbar);
        assertNotNull(kbCombo);
        assertNotNull(kbFilter);
        assertNotNull(kbReset);
        assertEquals(34f, kbToolbar.bounds().height(), 1f, "Key Binds toolbar must stay a compact single 34px row");
        assertEquals(stagePane.bounds().x(), kbToolbar.bounds().x(), 0.5f, "Key Binds toolbar must align flush left");

        long keybindRowKeyboardIcons = canvas.commands().stream()
            .filter(DrawCommand.Icon.class::isInstance)
            .map(DrawCommand.Icon.class::cast)
            .filter(ic -> ic.icon() == IconId.KEYBOARD
                && stagePane.bounds().contains(ic.x(), ic.y())
                && ic.y() > stageHeader.bounds().bottom())
            .count();
        assertEquals(0L, keybindRowKeyboardIcons, "Keybind rows must NOT repeat identical keyboard icons on every row");

        // Typing in SearchBox must NEVER trigger page-switch bounce!
        TextInput searchInput = assertInstanceOf(TextInput.class, search);
        ui.focus(searchInput);
        assertTrue(ui.charTyped('v'));
        assertFalse(ui.motion().isAnimating(), "Typing in search box must never trigger page-switch transition");

        // NavRail still displays Title-Screen-style uppercase whisper metaRight hints ("DISPLAY", "AUDIO")
        // while Controls replaces "INPUT" with its critical conflict badge when conflicts > 0.
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "DISPLAY".equals(t.text())
        ));
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "AUDIO".equals(t.text())
        ));
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "2".equals(t.text())
        ));
    }

    @Test
    void settingsLanguagePageRendersFlagsAndLocateCurrentButtonScrollsToActiveRow() {
        List<LanguageEntryModel> manyLanguages = new ArrayList<>();
        manyLanguages.add(new LanguageEntryModel("en_us", "English", "US", false, "en_us english us"));
        manyLanguages.add(new LanguageEntryModel("en_pt", "Pirate Speak", "The Seven Seas", false, "en_pt pirate"));
        for (int i = 0; i < 24; i++) {
            String code = "loc_" + i;
            manyLanguages.add(new LanguageEntryModel(code, "Locale " + i, "Region " + i, false, code + " locale " + i));
        }
        manyLanguages.add(new LanguageEntryModel("zh_cn", "简体中文", "中国大陆", false, "zh_cn chinese"));

        SettingsWorkbenchState state = new SettingsWorkbenchState(
            SettingsCategory.LANGUAGE,
            ThemeMode.DARK,
            "Vulkan",
            false,
            "",
            "zh_cn",
            List.of(),
            List.of(),
            manyLanguages,
            () -> {},
            () -> {},
            ignored -> {},
            () -> {},
            () -> {},
            id -> true,
            SettingsStrings.englishDefaults()
        );

        Box root = SettingsWorkbenchView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        SettingsWorkbenchView.playEntrance(root, ui.motion(), true);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Shared emblem atlas texture (for en_pt) and architectural code plates (for en_us) both render cleanly.
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Texture tex
                && LanguageBadgeCatalog.ATLAS_HANDLE.equals(tex.handle())
        ), "Settings Language page must render curated special language emblems");
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "US".equals(t.text())
        ), "Settings Language page must render apolitical architectural code plates for standard locales");

        // Filter out zh_cn, then click Locate Current Language button -> clears filter & smoothly centers zh_cn!
        TextInput langFilter = assertInstanceOf(TextInput.class, ui.findById("settings-language-filter"));
        ui.focus(langFilter);
        for (char c : "pirate".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        UiNode<?> zhRow = ui.findById("language-row-zh_cn");
        assertNotNull(zhRow);
        assertFalse(zhRow.isVisible());

        UiNode<?> locateBtn = ui.findById("settings-language-locate");
        assertNotNull(locateBtn);
        assertTrue(ui.pointerDown(locateBtn.bounds().x() + 10f, locateBtn.bounds().y() + 10f, 0));
        assertTrue(ui.pointerUp(locateBtn.bounds().x() + 10f, locateBtn.bounds().y() + 10f, 0));
        for (int i = 0; i < 45; i++) {
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }

        ScrollArea scroll = assertInstanceOf(ScrollArea.class, ui.findById("settings-scroll"));
        assertEquals("", langFilter.text());
        assertTrue(zhRow.isVisible());
        assertTrue(scroll.scrollY() > 400f, "Locate button must scroll down to active language zh_cn");
        assertTrue(zhRow.bounds().y() >= scroll.bounds().y() - 1f && zhRow.bounds().bottom() <= scroll.bounds().bottom() + 1f,
            "Active language row must be centered inside Settings ScrollArea");
    }
}
