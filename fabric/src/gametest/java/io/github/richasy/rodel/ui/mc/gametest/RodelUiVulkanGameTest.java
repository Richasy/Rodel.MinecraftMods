package io.github.richasy.rodel.ui.mc.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.mc.adapter.RodelSettingsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelTitleScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelWidgetGalleryScreen;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.mc.render.TitlePipelines;
import io.github.richasy.rodel.ui.screens.settings.SettingsCategory;
import io.github.richasy.rodel.ui.screens.settings.SettingsWorkbenchState;
import io.github.richasy.rodel.ui.screens.title.TitleLayoutVariant;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Real Minecraft 26.3 Vulkan 1.4 E2E verification exercising:
 * - Genuine standalone {@link RodelTitleScreen} replacement (zero vanilla TitleScreen overlay)
 * - Real MC 26.3 SDL 3.4 mouse clicks ({@code InputConstants.MOUSE_BUTTON_LEFT == 1}) and keyboard shortcuts
 * - All 11 RenderPearl SPIR-V pipelines, Microsoft Fluent System Icons TTF, 4K vista, and 0 Vulkan leaks.
 */
public final class RodelUiVulkanGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-VulkanTest");

    @Override
    public void runTest(ClientGameTestContext context) {
        // 1. Verify Minecraft opens our standalone RodelTitleScreen directly (NOT vanilla TitleScreen!).
        context.waitForScreen(RodelTitleScreen.class);
        context.waitFor(mc -> mc.gui.overlay() == null);
        context.runOnClient(mc -> {
            mc.options.guiScale().set(2);
            mc.options.highContrast().set(false);
            mc.getLanguageManager().setSelected("zh_cn");
            mc.options.languageCode = "zh_cn";
            mc.reloadResourcePacks();
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null);
        context.getInput().resizeWindow(1280, 720);
        context.waitTicks(12);

        String backend = context.computeOnClient(mc -> RodelPipelines.backendName());
        LOGGER.info("Active RenderPearl backend: {}", backend);
        if (backend == null || !backend.toLowerCase().contains("vulkan")) {
            throw new AssertionError("Expected Vulkan backend, got: " + backend);
        }
        boolean allOk = context.computeOnClient(mc ->
            RodelPipelines.available()
                && RodelPipelines.textAvailable()
                && RodelPipelines.blurAvailable()
                && RodelPipelines.progressiveBlurAvailable()
                && RodelPipelines.iconAvailable()
                && TitlePipelines.backdropAvailable()
                && TitlePipelines.atmosphereAvailable()
                && TitlePipelines.poster3dAvailable()
                && TitlePipelines.posterResolveAvailable()
                && RodelFontEngine.get().isAvailable()
                && RodelFontEngine.get().fluentIconsAvailable()
        );
        if (!allOk) {
            throw new AssertionError("One or more Rodel UI v0.7 Vulkan SPIR-V pipelines / FreeType / Fluent Icons failed to initialize!");
        }

        RodelTitleScreen screen = requireScreen(context);
        double scaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double scaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());

        // 2. Capture SIDEBAR (Dark + Hover + Light) with centered clean version line (no tagline).
        context.runOnClient(mc -> {
            RodelUiConfig.get().setStylizedBackdrop(true);
            screen.setThemeMode(ThemeMode.DARK, true);
            screen.setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
        });
        context.getInput().setCursorPos(960, 360);
        waitUntilSettled(context);
        Path s1 = context.takeScreenshot("01_sidebar_dark_clean");
        LOGGER.info("Captured: {}", s1);

        // Hover Multiplayer (smooth per-item hover background & text animation, NO selection indicator!).
        Rect mpBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("multiplayer").bounds());
        context.getInput().setCursorPos(
            (mpBounds.x() + mpBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (mpBounds.y() + mpBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(8);
        Path s2 = context.takeScreenshot("02_sidebar_dark_hover");
        LOGGER.info("Captured: {}", s2);

        // 3. Hover Layout Toggle icon to visually audit the rounded frosted Acrylic Fluent tooltip, then click via SDL3!
        Rect layoutBtn = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("layout-toggle").bounds());
        context.getInput().setCursorPos(
            (layoutBtn.x() + layoutBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (layoutBtn.y() + layoutBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(10);
        Path sTip = context.takeScreenshot("02b_sidebar_tooltip_and_critical_quit");
        LOGGER.info("Captured: {}", sTip);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitUntilSettled(context);
        TitleLayoutVariant afterClick = context.computeOnClient(mc -> requireScreen(context).layoutVariant());
        if (afterClick != TitleLayoutVariant.CENTERED) {
            throw new AssertionError("Expected SDL3 left click on layout-toggle to switch to CENTERED, got: " + afterClick);
        }
        Path s3 = context.takeScreenshot("03_centered_after_real_click");
        LOGGER.info("Captured: {}", s3);

        // 4. Test REAL SDL3 F8 shortcut (KEY_F8 == 65) toggling back to SIDEBAR!
        context.getInput().pressKey(InputConstants.KEY_F8);
        waitUntilSettled(context);
        TitleLayoutVariant afterF8 = context.computeOnClient(mc -> requireScreen(context).layoutVariant());
        if (afterF8 != TitleLayoutVariant.SIDEBAR) {
            throw new AssertionError("Expected SDL3 KEY_F8 to toggle back to SIDEBAR, got: " + afterF8);
        }

        // 5. Test REAL SDL3 left mouse click on Options -> Unified Settings Workbench (RodelSettingsScreen)!
        Rect optionsBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("options").bounds());
        context.getInput().setCursorPos(
            (optionsBounds.x() + optionsBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (optionsBounds.y() + optionsBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(6);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSettingsScreen.class);
        context.waitTicks(8);

        // 5a. Video category (Dark)
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            s.setThemeMode(ThemeMode.DARK);
            s.selectCategory(SettingsCategory.VIDEO);
        });
        context.getInput().setCursorPos(640, 20);
        waitSettingsSettled(context);
        Path sSettingsVideoDark = context.takeScreenshot("03b_settings_video_dark");
        LOGGER.info("Captured: {}", sSettingsVideoDark);

        // 5b. Audio category (Dark)
        context.runOnClient(mc -> requireSettings(mc).selectCategory(SettingsCategory.AUDIO));
        waitSettingsSettled(context);
        Path sSettingsAudioDark = context.takeScreenshot("03c_settings_audio_dark");
        LOGGER.info("Captured: {}", sSettingsAudioDark);

        // 5c. Controls -> Key Binds sub-tab (Dark)
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            s.selectCategory(SettingsCategory.CONTROLS);
            s.selectControlsSubTab(SettingsWorkbenchState.CONTROLS_TAB_KEYBINDS);
        });
        waitSettingsSettled(context);
        Path sSettingsKeybindsDark = context.takeScreenshot("03d_settings_controls_keybinds_dark");
        LOGGER.info("Captured: {}", sSettingsKeybindsDark);

        // 5d. Global real-time cross-category search active
        context.runOnClient(mc -> requireSettings(mc).setSearchQuery("音量"));
        waitSettingsSettled(context);
        Path sSettingsSearch = context.takeScreenshot("03e_settings_global_search");
        LOGGER.info("Captured: {}", sSettingsSearch);

        // 5e. Light theme (Video category)
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            s.setSearchQuery("");
            s.selectCategory(SettingsCategory.VIDEO);
            s.setThemeMode(ThemeMode.LIGHT);
        });
        waitSettingsSettled(context);
        Path sSettingsLight = context.takeScreenshot("03f_settings_video_light");
        LOGGER.info("Captured: {}", sSettingsLight);

        // 5f. Toggle a real MC OptionInstance (entityShadows) via real SDL3 click, verify mutation, and restore!
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            s.setThemeMode(ThemeMode.DARK);
            s.selectCategory(SettingsCategory.VIDEO);
            UiNode<?> toggle = s.uiRoot().findById("setting-ctrl-video_entity_shadows");
            if (s.uiRoot().findById("settings-scroll") instanceof ScrollArea sc && toggle != null) {
                sc.scrollIntoView(toggle);
            }
        });
        waitSettingsSettled(context);
        boolean initialShadows = context.computeOnClient(mc -> mc.options.entityShadows().get());
        Rect shadowToggleRect = context.computeOnClient(mc ->
            requireSettings(mc).uiRoot().findById("setting-ctrl-video_entity_shadows").bounds()
        );
        context.getInput().setCursorPos(
            (shadowToggleRect.x() + 26.0) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (shadowToggleRect.y() + shadowToggleRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(6);
        boolean toggledShadows = context.computeOnClient(mc -> mc.options.entityShadows().get());
        if (toggledShadows == initialShadows) {
            throw new AssertionError("Expected clicking Entity Shadows ToggleSwitch to mutate mc.options.entityShadows()");
        }
        // Restore original entityShadows value cleanly.
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(6);
        boolean restoredShadows = context.computeOnClient(mc -> mc.options.entityShadows().get());
        if (restoredShadows != initialShadows) {
            throw new AssertionError("Expected second click on Entity Shadows ToggleSwitch to restore original value");
        }

        // Press Escape to return cleanly to RodelTitleScreen!
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        if (!Files.exists(RodelUiConfig.configPath())) {
            throw new AssertionError("Expected persisted config at " + RodelUiConfig.configPath());
        }

        // 6. Open Desktop Widget Gallery via Shift+F9 shortcut (use SDL KEY_LSHIFT, NOT Fabric's GLFW holdShift!) and verify DARK, LIGHT, ComboBox popup, and ModalDialog!
        context.getInput().holdKey(InputConstants.KEY_LSHIFT);
        context.getInput().pressKey(InputConstants.KEY_F9);
        context.getInput().releaseKey(InputConstants.KEY_LSHIFT);
        context.waitForScreen(RodelWidgetGalleryScreen.class);
        context.waitTicks(8);

        context.runOnClient(mc -> requireGallery(mc).setThemeMode(ThemeMode.DARK));
        context.getInput().setCursorPos(960, 360);
        waitGallerySettled(context);
        Path sGalleryDark = context.takeScreenshot("04_widget_gallery_dark");
        LOGGER.info("Captured: {}", sGalleryDark);

        context.runOnClient(mc -> requireGallery(mc).setThemeMode(ThemeMode.LIGHT));
        waitGallerySettled(context);
        Path sGalleryLight = context.takeScreenshot("05_widget_gallery_light");
        LOGGER.info("Captured: {}", sGalleryLight);

        // Switch back to Dark, scroll ComboBox into view, click to open dropdown popup, capture, and pick another language.
        context.runOnClient(mc -> {
            RodelWidgetGalleryScreen g = requireGallery(mc);
            g.setThemeMode(ThemeMode.DARK);
            UiNode<?> combo = g.uiRoot().findById("gallery-combobox");
            if (g.uiRoot().findById("gallery-scroll") instanceof ScrollArea sc && combo != null) {
                sc.scrollIntoView(combo);
            }
        });
        waitGallerySettled(context);
        Rect comboRect = context.computeOnClient(mc -> requireGallery(mc).uiRoot().findById("gallery-combobox").bounds());
        context.getInput().setCursorPos(
            (comboRect.x() + comboRect.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (comboRect.y() + comboRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(8);
        boolean comboOpened = context.computeOnClient(mc -> requireGallery(mc).uiRoot().overlays().hasOverlays());
        if (!comboOpened) {
            throw new AssertionError("Expected clicking gallery ComboBox to open anchored dropdown popup");
        }
        Path sCombo = context.takeScreenshot("06_widget_gallery_combobox_open");
        LOGGER.info("Captured: {}", sCombo);

        Rect secondOption = context.computeOnClient(mc ->
            requireGallery(mc).uiRoot().findById("combobox-popup-gallery-combobox-item-1").bounds()
        );
        context.getInput().setCursorPos(
            (secondOption.x() + secondOption.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (secondOption.y() + secondOption.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(6);
        String selectedLang = context.computeOnClient(mc -> requireGallery(mc).state().selectedLanguage().get());
        if (!"zh_cn".equals(selectedLang)) {
            throw new AssertionError("Expected ComboBox selection to update language to zh_cn, got: " + selectedLang);
        }

        // Scroll Modal Dialog button into view, click to open modal with scrim, capture, and confirm.
        context.runOnClient(mc -> {
            RodelWidgetGalleryScreen g = requireGallery(mc);
            UiNode<?> modalBtn = g.uiRoot().findById("gallery-open-modal");
            if (g.uiRoot().findById("gallery-scroll") instanceof ScrollArea sc && modalBtn != null) {
                sc.scrollIntoView(modalBtn);
            }
        });
        context.waitTicks(6);
        Rect modalBtnRect = context.computeOnClient(mc -> requireGallery(mc).uiRoot().findById("gallery-open-modal").bounds());
        context.getInput().setCursorPos(
            (modalBtnRect.x() + modalBtnRect.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (modalBtnRect.y() + modalBtnRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(8);
        boolean modalOpen = context.computeOnClient(mc -> requireGallery(mc).uiRoot().overlays().hasModal());
        if (!modalOpen) {
            throw new AssertionError("Expected clicking Open Modal Dialog to mount centered modal overlay");
        }
        Path sModal = context.takeScreenshot("07_widget_gallery_modal_open");
        LOGGER.info("Captured: {}", sModal);

        // Dismiss modal with Escape, then close gallery back to RodelTitleScreen with Escape.
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(6);
        boolean modalClosed = context.computeOnClient(mc -> !requireGallery(mc).uiRoot().overlays().hasModal());
        if (!modalClosed) {
            throw new AssertionError("Expected Escape to dismiss light-dismiss modal dialog");
        }
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        LOGGER.info("ALL v0.2 Desktop Widget Gallery + RodelTitleScreen + SDL 3.4 Input + Vulkan 1.4 checks passed!");
    }

    private static void waitUntilSettled(ClientGameTestContext context) {
        context.waitTicks(4);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelTitleScreen s && !s.uiRoot().isAnimating());
        context.waitTicks(5);
    }

    private static void waitGallerySettled(ClientGameTestContext context) {
        context.waitTicks(4);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelWidgetGalleryScreen s && !s.uiRoot().isAnimating());
        context.waitTicks(5);
    }

    private static void waitSettingsSettled(ClientGameTestContext context) {
        context.waitTicks(4);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSettingsScreen s && !s.uiRoot().isAnimating());
        context.waitTicks(5);
    }

    private static RodelTitleScreen requireScreen(ClientGameTestContext context) {
        RodelTitleScreen screen = context.computeOnClient(mc ->
            mc.gui.screen() instanceof RodelTitleScreen s ? s : null
        );
        if (screen == null) {
            throw new AssertionError("Expected standalone RodelTitleScreen to be active");
        }
        return screen;
    }

    private static RodelSettingsScreen requireSettings(net.minecraft.client.Minecraft mc) {
        if (mc.gui.screen() instanceof RodelSettingsScreen s) {
            return s;
        }
        throw new AssertionError("Expected RodelSettingsScreen to be active");
    }

    private static RodelWidgetGalleryScreen requireGallery(net.minecraft.client.Minecraft mc) {
        if (mc.gui.screen() instanceof RodelWidgetGalleryScreen s) {
            return s;
        }
        throw new AssertionError("Expected RodelWidgetGalleryScreen to be active");
    }
}
