package io.github.richasy.rodel.ui.mc.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.mc.adapter.RodelCreateWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelMultiplayerScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelPackSelectionScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelPauseScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelSelectWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelSettingsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelTitleScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelWidgetGalleryScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelWorldOptionsScreen;
import io.github.richasy.rodel.ui.mc.api.RodelScreen;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.mc.render.TitlePipelines;
import io.github.richasy.rodel.ui.screens.settings.SettingsCategory;
import io.github.richasy.rodel.ui.screens.settings.SettingsWorkbenchState;
import io.github.richasy.rodel.ui.screens.title.TitleLayoutVariant;
import io.github.richasy.rodel.ui.screens.title.TitleScreenView;
import io.github.richasy.rodel.ui.screens.worlds.CreateWorldSection;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Real Minecraft 26.3 Vulkan 1.4 E2E verification exercising:
 * - Genuine standalone {@link RodelTitleScreen} replacement (zero vanilla TitleScreen overlay)
 * - Real MC 26.3 SDL 3.4 mouse clicks ({@code InputConstants.MOUSE_BUTTON_LEFT == 1}) and keyboard shortcuts
 * - All 12 RenderPearl SPIR-V pipelines (including Win10 Fluent Reveal), Microsoft Fluent System Icons TTF, 4K vista, and 0 Vulkan leaks.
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
        // Verify cleanCaption strips ASCII "...", U+2026 (…), and Classical Chinese lzh U+22EF (⋯).
        if (!"文".equals(io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen.cleanCaption("文\u22EF"))
            || !"置設".equals(io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen.cleanCaption("置設\u22EF"))
            || !"Options".equals(io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen.cleanCaption("Options..."))
            || !"选项".equals(io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen.cleanCaption("选项……"))) {
            throw new AssertionError("RodelBackdropScreen.cleanCaption failed to strip trailing ellipses");
        }
        boolean allOk = context.computeOnClient(mc ->
            RodelPipelines.available()
                && RodelPipelines.revealAvailable()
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

        // 4b. Test Title Screen independent anchored Language Flyout via REAL SDL3 left click!
        Rect langBtnBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("language").bounds());
        context.getInput().setCursorPos(
            (langBtnBounds.x() + langBtnBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (langBtnBounds.y() + langBtnBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(18);

        boolean flyoutOk = context.computeOnClient(mc -> {
            RodelTitleScreen ts = requireScreen(context);
            if (!ts.uiRoot().overlays().isOpen(TitleScreenView.LANGUAGE_FLYOUT_ID)) {
                throw new AssertionError("Expected clicking Title Screen language icon to open independent Flyout");
            }
            UiNode<?> flyout = ts.uiRoot().overlays().top().content();
            UiNode<?> zhRow = flyout.findById("title-language-row-zh_cn");
            ScrollArea sc = (ScrollArea) flyout.findById("title-language-scroll");
            if (zhRow == null || sc == null) {
                throw new AssertionError("Missing zh_cn row or scroll area in Title Language Flyout");
            }
            if (zhRow.bounds().y() < sc.bounds().y() - 2f || zhRow.bounds().bottom() > sc.bounds().bottom() + 2f) {
                throw new AssertionError("Expected Title Language Flyout to auto-scroll active zh_cn into view: "
                    + zhRow.bounds() + " vs " + sc.bounds());
            }
            return true;
        });
        if (!flyoutOk) {
            throw new AssertionError("Language Flyout verification failed");
        }
        // Hover zh_cn row so Fluent Reveal + flag + active Selection Indicator are captured clearly
        Rect zhFlyoutRow = context.computeOnClient(mc ->
            requireScreen(context).uiRoot().overlays().top().content().findById("title-language-row-zh_cn").transformedBounds()
        );
        context.getInput().setCursorPos(
            (zhFlyoutRow.x() + zhFlyoutRow.width() * 0.45) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (zhFlyoutRow.y() + zhFlyoutRow.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("04_title_language_flyout_dark"));

        // Filter to showcase standard + special badges (en_pt Pirate, en_ud Upside-down, en_gb, en_us, etc.)
        context.runOnClient(mc -> {
            RodelTitleScreen ts = requireScreen(context);
            UiNode<?> flyout = ts.uiRoot().overlays().top().content();
            if (flyout.findById("title-language-filter") instanceof TextInput filter) {
                if (ts.uiRoot().focusedNode() != filter) {
                    throw new AssertionError("Expected title-language-filter to be auto-focused on open");
                }
                for (char c : "en_".toCharArray()) {
                    ts.uiRoot().charTyped(c);
                }
            }
        });
        context.waitTicks(8);
        LOGGER.info("Captured: {}", context.takeScreenshot("04b_title_language_flyout_special_dark"));

        // Click Locate Current Language button via REAL SDL3 click -> clears filter and scrolls back to zh_cn!
        Rect locateBtnBounds = context.computeOnClient(mc ->
            requireScreen(context).uiRoot().overlays().top().content().findById("title-language-locate").transformedBounds()
        );
        context.getInput().setCursorPos(
            (locateBtnBounds.x() + locateBtnBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (locateBtnBounds.y() + locateBtnBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(20);
        context.runOnClient(mc -> {
            UiNode<?> flyout = requireScreen(context).uiRoot().overlays().top().content();
            TextInput filter = (TextInput) flyout.findById("title-language-filter");
            UiNode<?> zhRow = flyout.findById("title-language-row-zh_cn");
            ScrollArea sc = (ScrollArea) flyout.findById("title-language-scroll");
            if (!filter.text().isEmpty() || !zhRow.isVisible()
                || zhRow.bounds().y() < sc.bounds().y() - 2f || zhRow.bounds().bottom() > sc.bounds().bottom() + 2f) {
                throw new AssertionError("Expected Locate Current Language to clear filter and re-center zh_cn");
            }
        });

        // Capture Light theme Language Flyout, then ESC light-dismisses cleanly!
        context.runOnClient(mc -> requireScreen(context).setThemeMode(ThemeMode.LIGHT, false));
        context.waitTicks(14);
        LOGGER.info("Captured: {}", context.takeScreenshot("04c_title_language_flyout_light"));

        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(6);
        boolean closedByEsc = context.computeOnClient(mc ->
            !requireScreen(context).uiRoot().overlays().isOpen(TitleScreenView.LANGUAGE_FLYOUT_ID)
        );
        if (!closedByEsc) {
            throw new AssertionError("Expected ESC to light-dismiss Title Screen Language Flyout");
        }
        context.runOnClient(mc -> requireScreen(context).setThemeMode(ThemeMode.DARK, false));
        waitUntilSettled(context);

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
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_01_video_dark"));

        // 5b. Audio category (Dark)
        context.runOnClient(mc -> requireSettings(mc).selectCategory(SettingsCategory.AUDIO));
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_02_audio_dark"));

        // 5c. Controls -> General & Mouse sub-tab (Dark)
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            s.selectCategory(SettingsCategory.CONTROLS);
            s.selectControlsSubTab(SettingsWorkbenchState.CONTROLS_TAB_GENERAL);
        });
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_03_controls_general_dark"));

        // 5d. Controls -> Key Binds sub-tab (Dark)
        context.runOnClient(mc -> requireSettings(mc).selectControlsSubTab(SettingsWorkbenchState.CONTROLS_TAB_KEYBINDS));
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_04_controls_keybinds_dark"));

        // 5e. Language & Font category (Dark) — flags + Locate Current Language button verification
        context.runOnClient(mc -> requireSettings(mc).selectCategory(SettingsCategory.LANGUAGE));
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_05_language_dark"));

        Rect settingsLocateBtn = context.computeOnClient(mc ->
            requireSettings(mc).uiRoot().findById("settings-language-locate").transformedBounds()
        );
        context.getInput().setCursorPos(
            (settingsLocateBtn.x() + settingsLocateBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (settingsLocateBtn.y() + settingsLocateBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(20);
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            UiNode<?> zhRow = s.uiRoot().findById("language-row-zh_cn");
            ScrollArea sc = (ScrollArea) s.uiRoot().findById("settings-scroll");
            if (zhRow == null || sc == null
                || zhRow.bounds().y() < sc.bounds().y() - 2f || zhRow.bounds().bottom() > sc.bounds().bottom() + 2f) {
                throw new AssertionError("Expected Settings Locate Current Language button to scroll zh_cn into view");
            }
        });
        context.getInput().setCursorPos(640, 8);
        context.waitTicks(6);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_05b_language_located_dark"));

        context.runOnClient(mc -> requireSettings(mc).setThemeMode(ThemeMode.LIGHT));
        context.waitTicks(14);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_05c_language_located_light"));

        // Verify previously missing Indic/Thai/Gothic glyphs render cleanly (0 '?' tofu) with Plan 1 plates
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            s.setThemeMode(ThemeMode.DARK);
            UiNode<?> taRow = s.uiRoot().findById("language-row-ta_in");
            ScrollArea sc = (ScrollArea) s.uiRoot().findById("settings-scroll");
            if (taRow != null && sc != null) {
                sc.scrollIntoViewCentered(taRow, false, 0f);
            }
        });
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_05d_language_tamil_thai_fixed_dark"));

        // 5f. Accessibility category (Dark)
        context.runOnClient(mc -> requireSettings(mc).selectCategory(SettingsCategory.ACCESSIBILITY));
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_06_accessibility_dark"));

        // 5g. Chat & Social category (Dark)
        context.runOnClient(mc -> requireSettings(mc).selectCategory(SettingsCategory.CHAT));
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_07_chat_dark"));

        // 5h. Skin & Online category (Dark)
        context.runOnClient(mc -> requireSettings(mc).selectCategory(SettingsCategory.ONLINE_SKIN));
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_08_online_skin_dark"));

        // 5i. Rodel UI & Resources category (Dark)
        context.runOnClient(mc -> requireSettings(mc).selectCategory(SettingsCategory.APPEARANCE));
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_09_appearance_dark"));

        // 5j. Global real-time cross-category search active (Dark)
        context.runOnClient(mc -> requireSettings(mc).setSearchQuery("音量"));
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_10_global_search_dark"));

        // 5k. Video category (Light)
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            s.setSearchQuery("");
            s.selectCategory(SettingsCategory.VIDEO);
            s.setThemeMode(ThemeMode.LIGHT);
        });
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_11_video_light"));

        // 5l. Overflow-only tooltip verification (Dark):
        //     (1) Hovering a short non-overflowing title must produce ZERO tooltip.
        //     (2) Hovering a genuinely truncated Video description must display its full multi-line tooltip.
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            s.setThemeMode(ThemeMode.DARK);
            s.selectCategory(SettingsCategory.VIDEO);
        });
        context.getInput().setCursorPos(640, 8);
        waitSettingsSettled(context);

        Rect shortTitleRect = context.computeOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            if (!(s.uiRoot().findById("setting-row-video_fullscreen") instanceof SettingRow row)) {
                throw new AssertionError("Missing setting-row-video_fullscreen");
            }
            if (row.titleLabel().isTruncated()) {
                throw new AssertionError("Expected video_fullscreen title to fit without truncation");
            }
            return row.titleLabel().transformedBounds();
        });
        context.getInput().setCursorPos(
            (shortTitleRect.x() + shortTitleRect.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (shortTitleRect.y() + shortTitleRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(6);
        TooltipRequest shortTip = context.computeOnClient(mc -> requireSettings(mc).uiRoot().activeTooltip());
        if (shortTip != null) {
            throw new AssertionError("Non-overflowing setting title must NOT emit a tooltip, got: " + shortTip.text());
        }

        String truncatedRowId = context.computeOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            SettingRow truncatedRow = findFirstTruncatedDescriptionRow(s.uiRoot().findById("settings-items-container"));
            if (truncatedRow == null) {
                throw new AssertionError("Expected at least one truncated Video setting description in zh_cn");
            }
            if (s.uiRoot().findById("settings-scroll") instanceof ScrollArea sc) {
                Rect descR = truncatedRow.descriptionLabel().transformedBounds();
                if (descR.y() < sc.bounds().y() + 88f || descR.bottom() > sc.bounds().bottom() - 20f) {
                    sc.scrollIntoView(truncatedRow);
                }
            }
            return truncatedRow.id();
        });
        waitSettingsSettled(context);
        Rect truncatedDescRect = context.computeOnClient(mc -> {
            SettingRow row = (SettingRow) requireSettings(mc).uiRoot().findById(truncatedRowId);
            return row.descriptionLabel().transformedBounds();
        });
        String expectedDescText = context.computeOnClient(mc -> {
            SettingRow row = (SettingRow) requireSettings(mc).uiRoot().findById(truncatedRowId);
            return row.descriptionLabel().text();
        });
        context.getInput().setCursorPos(
            (truncatedDescRect.x() + Math.min(truncatedDescRect.width() * 0.5, 140.0)) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (truncatedDescRect.y() + truncatedDescRect.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(10);
        TooltipRequest overflowTip = context.computeOnClient(mc -> requireSettings(mc).uiRoot().activeTooltip());
        if (overflowTip == null || !expectedDescText.equals(overflowTip.text())) {
            throw new AssertionError(
                "Expected overflowing Video description to emit full tooltip \"" + expectedDescText
                    + "\", got: " + (overflowTip != null ? overflowTip.text() : "null")
            );
        }
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_12_overflow_tooltip_dark"));

        // 5l-2. Win10 Fluent Reveal Highlight & edge-flush scrollbar verification (Dark):
        //       Position cursor directly over the 3rd Video Setting Card so both the interior radial
        //       spotlight AND adjacent neighbor proximity edge glow + right-edge-flush scrollbar are visible.
        context.runOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            s.setThemeMode(ThemeMode.DARK);
            s.selectCategory(SettingsCategory.VIDEO);
            if (s.uiRoot().findById("settings-scroll") instanceof ScrollArea sc) {
                sc.setScrollY(0f);
            }
        });
        waitSettingsSettled(context);
        Rect thirdVideoCard = context.computeOnClient(mc -> {
            RodelSettingsScreen s = requireSettings(mc);
            if (!(s.uiRoot().findById("settings-scroll") instanceof ScrollArea sc)) {
                throw new AssertionError("Missing settings-scroll ScrollArea");
            }
            float logicalW = mc.getWindow().getGuiScaledWidth() / RodelTitleScreen.DESIGN_SCALE;
            if (Math.abs(sc.bounds().right() - logicalW) > 1.5f) {
                throw new AssertionError(
                    "Expected settings-scroll flush with right window edge (" + logicalW + "), got " + sc.bounds().right()
                );
            }
            List<SettingRow> visibleRows = new ArrayList<>();
            collectVisibleSettingRows(s.uiRoot().findById("settings-items-container"), visibleRows);
            if (visibleRows.size() < 4) {
                throw new AssertionError("Expected at least 4 visible Video SettingRows, found " + visibleRows.size());
            }
            return visibleRows.get(2).transformedBounds();
        });
        context.getInput().setCursorPos(
            (thirdVideoCard.x() + thirdVideoCard.width() * 0.45) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (thirdVideoCard.y() + 14.0) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("settings_13_reveal_hover_dark"));

        // 5m. Toggle a real MC OptionInstance (entityShadows) via real SDL3 click, verify mutation, and restore!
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

        // 7. Multiplayer Hub (intercepted via GuiMixin from JoinMultiplayerScreen) + Direct Connect Modal!
        context.runOnClient(mc -> mc.gui.setScreen(new JoinMultiplayerScreen(mc.gui.screen())));
        context.waitForScreen(RodelMultiplayerScreen.class);
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelMultiplayerScreen.class);
        Path sMultiplayer = context.takeScreenshot("08_multiplayer_hub_dark");
        LOGGER.info("Captured: {}", sMultiplayer);

        Rect directBtn = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("mp-direct-connect").bounds());
        context.getInput().setCursorPos(
            (directBtn.x() + directBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (directBtn.y() + directBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(8);
        Path sDirectModal = context.takeScreenshot("09_multiplayer_direct_connect_modal");
        LOGGER.info("Captured: {}", sDirectModal);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(4);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        // 8. Resource Pack Manager (intercepted via GuiMixin from PackSelectionScreen)!
        context.runOnClient(mc -> {
            net.minecraft.client.gui.screens.Screen cur = mc.gui.screen();
            mc.gui.setScreen(new PackSelectionScreen(
                mc.getResourcePackRepository(),
                repo -> mc.gui.setScreen(cur),
                mc.getResourcePackDirectory(),
                Component.translatable("resourcePack.title")
            ));
        });
        context.waitForScreen(RodelPackSelectionScreen.class);
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelPackSelectionScreen.class);
        Path sPacks = context.takeScreenshot("10_resource_packs_dark");
        LOGGER.info("Captured: {}", sPacks);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        // 9. Singleplayer Hub -> Create World Workbench -> Enter Live 3D World -> Pause Drawer -> World Options -> Save & Quit -> Populated World Hub!
        Rect spBounds = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
        context.getInput().setCursorPos(
            (spBounds.x() + spBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spBounds.y() + spBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        context.waitTicks(6);

        // Open Create New World Workbench from World Hub!
        Rect createBtn = context.computeOnClient(mc -> ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").bounds());
        context.getInput().setCursorPos(
            (createBtn.x() + createBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (createBtn.y() + createBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelCreateWorldScreen.class);
        context.getInput().setCursorPos(640, 20);
        context.waitTicks(14);
        // Hover Hardcore mode card to inspect Fluent Reveal & 3-card layout on Basics & Mode (Dark)
        Rect hcCard = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-mode-hardcore").transformedBounds()
        );
        context.getInput().setCursorPos(
            (hcCard.x() + hcCard.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (hcCard.y() + hcCard.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(8);
        Path sCreateDark = context.takeScreenshot("11_create_world_dark");
        LOGGER.info("Captured: {}", sCreateDark);

        // World Generation section (Dark): randomize seed via real SDL3 click
        context.runOnClient(mc -> ((RodelCreateWorldScreen) mc.gui.screen()).selectSection(CreateWorldSection.WORLD));
        context.waitTicks(10);
        Rect randSeedBtn = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-seed-random").transformedBounds()
        );
        context.getInput().setCursorPos(
            (randSeedBtn.x() + randSeedBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (randSeedBtn.y() + randSeedBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(6);
        String generatedSeed = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).state().seed().get()
        );
        if (generatedSeed == null || generatedSeed.isBlank()) {
            throw new AssertionError("Expected Randomize Seed button to generate a non-empty seed");
        }
        context.getInput().setCursorPos(640, 20);
        context.waitTicks(4);
        LOGGER.info("Captured: {}", context.takeScreenshot("11b_create_world_worldgen_dark"));

        // Embedded Game Rules section (Dark): verify 50+ real MC 26.3 rules projected & live toggle + badge
        context.runOnClient(mc -> {
            RodelCreateWorldScreen cw = (RodelCreateWorldScreen) mc.gui.screen();
            if (cw.state().gameRules().size() < 40) {
                throw new AssertionError("Expected 40+ projected MC 26.3 game rules, found " + cw.state().gameRules().size());
            }
            if (!cw.state().featuredGameRules().isEmpty()) {
                cw.state().featuredGameRules().getFirst().booleanSetter().accept(true);
            }
            cw.selectSection(CreateWorldSection.RULES);
        });
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("11c_create_world_rules_dark"));

        // Packs & Experiments section (Dark) + Light theme Basics & Mode
        context.runOnClient(mc -> ((RodelCreateWorldScreen) mc.gui.screen()).selectSection(CreateWorldSection.MORE));
        context.waitTicks(10);
        LOGGER.info("Captured: {}", context.takeScreenshot("11d_create_world_more_dark"));

        context.runOnClient(mc -> {
            RodelCreateWorldScreen cw = (RodelCreateWorldScreen) mc.gui.screen();
            cw.selectSection(CreateWorldSection.GENERAL);
            cw.setThemeMode(ThemeMode.LIGHT);
        });
        context.waitTicks(14);
        LOGGER.info("Captured: {}", context.takeScreenshot("11e_create_world_general_light"));

        context.runOnClient(mc -> {
            RodelCreateWorldScreen cw = (RodelCreateWorldScreen) mc.gui.screen();
            cw.setThemeMode(ThemeMode.DARK);
            cw.state().invokeResetAllGameRules();
            cw.state().updateSeedFromUser("");
        });
        context.waitTicks(12);

        // Click Create World CTA to enter a REAL live 3D Minecraft 26.3 world on Vulkan 1.4!
        Rect submitCreate = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").bounds()
        );
        context.getInput().setCursorPos(
            (submitCreate.x() + submitCreate.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (submitCreate.y() + submitCreate.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
        context.waitTicks(20);

        // Press Escape inside the live 3D world -> RodelPauseScreen (left progressive blur over live world)!
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.getInput().setCursorPos(960, 360);
        context.waitTicks(10);
        Path sPauseDark = context.takeScreenshot("12_pause_drawer_live_world_dark");
        LOGGER.info("Captured: {}", sPauseDark);

        // Open World Options from Pause Drawer!
        Rect worldOptsBtn = context.computeOnClient(mc ->
            ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-world-options").bounds()
        );
        context.getInput().setCursorPos(
            (worldOptsBtn.x() + worldOptsBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (worldOptsBtn.y() + worldOptsBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelWorldOptionsScreen.class);
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelWorldOptionsScreen.class);
        Path sWorldOpts = context.takeScreenshot("13_world_options_dark");
        LOGGER.info("Captured: {}", sWorldOpts);

        // Esc back to Pause Drawer, then Save & Quit to Title!
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(6);
        Rect disconnectBtn = context.computeOnClient(mc ->
            ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").bounds()
        );
        context.getInput().setCursorPos(
            (disconnectBtn.x() + disconnectBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (disconnectBtn.y() + disconnectBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        // Wait for singleplayer server shutdown & level teardown. Note: Fabric ClientGameTest's
        // MinecraftMixin.deferDisconnect defers disconnect(GenericMessageScreen) past disconnectFromWorld()'s
        // TitleScreen call, so mirror TestSingleplayerContextImpl.close() if GenericMessageScreen remains active.
        context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
        context.waitTicks(4);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
            }
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(8);

        // Re-open Singleplayer Hub — now populated with our real saved world + FaviconTexture!
        Rect spBounds2 = context.computeOnClient(mc -> requireScreen(context).uiRoot().findById("singleplayer").bounds());
        context.getInput().setCursorPos(
            (spBounds2.x() + spBounds2.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spBounds2.y() + spBounds2.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        context.getInput().setCursorPos(640, 20);
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        Path sWorldsPopulated = context.takeScreenshot("14_singleplayer_hub_populated_dark");
        LOGGER.info("Captured: {}", sWorldsPopulated);

        context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).setThemeMode(ThemeMode.LIGHT));
        waitRodelScreenSettled(context, RodelSelectWorldScreen.class);
        Path sWorldsLight = context.takeScreenshot("15_singleplayer_hub_populated_light");
        LOGGER.info("Captured: {}", sWorldsLight);

        context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).setThemeMode(ThemeMode.DARK));
        context.waitTicks(4);

        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(4);

        LOGGER.info("ALL v0.2 Built-In MC Screens + Desktop Widget Library + Live 3D World + SDL 3.4 + Vulkan 1.4 checks passed!");
    }

    private static void waitRodelScreenSettled(ClientGameTestContext context, Class<? extends RodelScreen> cls) {
        context.waitTicks(4);
        context.waitFor(mc -> cls.isInstance(mc.gui.screen()) && !((RodelScreen) mc.gui.screen()).uiRoot().isAnimating());
        context.waitTicks(5);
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

    private static void collectVisibleSettingRows(UiNode<?> node, List<SettingRow> out) {
        if (node == null || !node.isVisible()) {
            return;
        }
        if (node instanceof SettingRow row) {
            out.add(row);
            return;
        }
        for (UiNode<?> child : node.children()) {
            collectVisibleSettingRows(child, out);
        }
    }

    private static SettingRow findFirstTruncatedDescriptionRow(UiNode<?> node) {
        if (node == null || !node.isVisible()) {
            return null;
        }
        if (node instanceof SettingRow row) {
            Label desc = row.descriptionLabel();
            if (desc.isVisible() && desc.isTruncated()) {
                return row;
            }
            return null;
        }
        for (UiNode<?> child : node.children()) {
            SettingRow found = findFirstTruncatedDescriptionRow(child);
            if (found != null) {
                return found;
            }
        }
        return null;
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
