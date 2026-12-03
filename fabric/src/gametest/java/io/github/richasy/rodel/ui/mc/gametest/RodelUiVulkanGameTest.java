package io.github.richasy.rodel.ui.mc.gametest;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.adapter.TitleScreenAdapter;
import io.github.richasy.rodel.ui.mc.adapter.TitleScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Real Minecraft 26.3 Vulkan E2E verification exercising SPIR-V SDF shader compilation,
 * RMCL-aligned Title Screen layout across themes and viewports, motion settling,
 * interactive callbacks, keyboard focus discipline, and screenshot capture for visual inspection.
 */
public final class RodelUiVulkanGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-VulkanTest");

    @Override
    public void runTest(ClientGameTestContext context) {
        // 1. Wait for TitleScreen and force deterministic window/GUI scale (1280x720, guiScale=2).
        context.waitForScreen(TitleScreen.class);
        context.waitFor(mc -> mc.gui.overlay() == null);
        context.runOnClient(mc -> {
            mc.options.guiScale().set(2);
            mc.options.highContrast().set(false);
            mc.resizeGui();
        });
        context.getInput().resizeWindow(1280, 720);
        context.waitTicks(12);

        // 2. Assert active Vulkan backend + SPIR-V SDF pipeline compilation + TitleScreen attachment.
        String backend = context.computeOnClient(mc -> RodelPipelines.backendName());
        LOGGER.info("Active RenderPearl backend: {}", backend);
        if (backend == null || !backend.toLowerCase().contains("vulkan")) {
            throw new AssertionError("Expected Vulkan backend, got: " + backend);
        }

        boolean sdfOk = context.computeOnClient(mc -> RodelPipelines.available());
        if (!sdfOk) {
            throw new AssertionError("Rodel UI SPIR-V SDF pipelines failed to compile on Vulkan");
        }

        TitleScreenAdapter adapter = requireAdapter(context);
        context.runOnClient(mc -> adapter.setThemeMode(ThemeMode.DARK, true));
        context.getInput().setCursorPos(8, 8);
        waitUntilSettled(context);

        // 3. Capture Wide Dark Theme (1280x720).
        Path pDarkWide = context.takeScreenshot("01_title_dark_wide");
        LOGGER.info("Captured screenshot: {}", pDarkWide);

        // 4. Click the Theme toggle button via real pointer input -> verifies animated Light cross-fade + JSON persistence.
        Rect themeBounds = context.computeOnClient(mc -> adapter.uiRoot().findById("theme").bounds());
        double scaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double scaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        double themeScreenX = (themeBounds.x() + themeBounds.width() * 0.5) * TitleScreenAdapter.DESIGN_SCALE * scaleX;
        double themeScreenY = (themeBounds.y() + themeBounds.height() * 0.5) * TitleScreenAdapter.DESIGN_SCALE * scaleY;

        context.getInput().setCursorPos(themeScreenX, themeScreenY);
        context.waitTicks(4);
        context.getInput().pressMouse(0);
        context.waitTicks(2);

        ThemeMode afterToggle = context.computeOnClient(mc -> adapter.preferredMode());
        if (afterToggle != ThemeMode.LIGHT) {
            throw new AssertionError("Clicking theme toggle should switch to LIGHT, got: " + afterToggle);
        }
        if (!Files.exists(RodelUiConfig.configPath())) {
            throw new AssertionError("Theme toggle should persist config file: " + RodelUiConfig.configPath());
        }

        // Move cursor away and wait for theme cross-fade transition to settle before capturing Light wide screenshot.
        context.getInput().setCursorPos(8, 8);
        waitUntilSettled(context);
        Path pLightWide = context.takeScreenshot("02_title_light_wide");
        LOGGER.info("Captured screenshot: {}", pLightWide);

        // 5. Switch back to Dark, press Tab for keyboard focus ring + hover icon button for animated tooltip.
        context.runOnClient(mc -> adapter.setThemeMode(ThemeMode.DARK, false));
        waitUntilSettled(context);
        context.getInput().setCursorPos(themeScreenX, themeScreenY);
        context.waitTicks(4);
        context.getInput().pressKey(KeyCode.TAB);
        context.waitTicks(2);
        context.getInput().pressKey(KeyCode.TAB);
        waitUntilSettled(context);
        Path pHoverFocus = context.takeScreenshot("03_title_dark_hover_focus");
        LOGGER.info("Captured screenshot: {}", pHoverFocus);

        // 6. Test compact responsive layout (800x560, aspect < 1.5 -> top 2-column action panel strictly inside bounds).
        context.getInput().resizeWindow(800, 560);
        context.getInput().setCursorPos(8, 8);
        context.waitTicks(6);
        TitleScreenAdapter compactAdapter = requireAdapter(context);
        waitUntilSettled(context);
        // Verify in-game compact geometry has zero overflow.
        context.runOnClient(mc -> {
            Rect panel = compactAdapter.uiRoot().findById("title-action-panel").bounds();
            for (String id : new String[] {"realms", "options", "quit"}) {
                var node = compactAdapter.uiRoot().findById(id);
                if (node != null && (node.bounds().x() < panel.x() || node.bounds().right() > panel.right())) {
                    throw new AssertionError("Compact button " + id + " overflowed panel: " + node.bounds() + " vs " + panel);
                }
            }
        });
        Path pCompact = context.takeScreenshot("04_title_dark_compact");
        LOGGER.info("Captured screenshot: {}", pCompact);

        // 7. Test High-Contrast accessibility mode at 1280x720 (wait for ResourcePack reload overlay to complete!).
        context.getInput().resizeWindow(1280, 720);
        context.runOnClient(mc -> {
            mc.options.highContrast().set(true);
            mc.resizeGui();
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null);
        context.waitForScreen(TitleScreen.class);
        context.waitTicks(6);
        Path pHc = context.takeScreenshot("05_title_high_contrast");
        LOGGER.info("Captured screenshot: {}", pHc);

        // 8. Restore Dark theme, wait for resource reload overlay to finish, then click real Options button!
        context.runOnClient(mc -> {
            mc.options.highContrast().set(false);
            mc.resizeGui();
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null);
        context.waitForScreen(TitleScreen.class);
        TitleScreenAdapter refreshed = requireAdapter(context);
        context.runOnClient(mc -> refreshed.setThemeMode(ThemeMode.DARK, true));
        waitUntilSettled(context);

        Rect optionsBounds = context.computeOnClient(mc -> refreshed.uiRoot().findById("options").bounds());
        double optX = (optionsBounds.x() + optionsBounds.width() * 0.5) * TitleScreenAdapter.DESIGN_SCALE * scaleX;
        double optY = (optionsBounds.y() + optionsBounds.height() * 0.5) * TitleScreenAdapter.DESIGN_SCALE * scaleY;
        context.getInput().setCursorPos(optX, optY);
        context.waitTicks(4);
        context.getInput().pressMouse(0);
        context.waitForScreen(OptionsScreen.class);
        LOGGER.info("Verified real Options button navigation -> OptionsScreen opened cleanly!");

        // Press Done button on OptionsScreen to return cleanly back to TitleScreen.
        context.clickScreenButton("gui.done");
        context.waitForScreen(TitleScreen.class);
        context.waitTicks(4);
        requireAdapter(context);

        // 9. Switch language to zh_cn and capture Simplified Chinese Microsoft YaHei Vulkan screenshot!
        context.runOnClient(mc -> {
            mc.getLanguageManager().setSelected("zh_cn");
            mc.options.languageCode = "zh_cn";
            mc.reloadResourcePacks();
        });
        context.waitTicks(6);
        context.waitFor(mc -> mc.gui.overlay() == null);
        context.waitForScreen(TitleScreen.class);
        waitUntilSettled(context);
        Path pZhCn = context.takeScreenshot("06_title_dark_zh_cn");
        LOGGER.info("Captured Chinese screenshot: {}", pZhCn);

        LOGGER.info("Rodel UI Vulkan E2E GameTest completed cleanly with all assertions and screenshots passed.");
    }

    private static void waitUntilSettled(ClientGameTestContext context) {
        context.waitFor(mc -> {
            if (mc.gui.screen() instanceof TitleScreenHost host) {
                TitleScreenAdapter adapter = host.rodelUi$adapter();
                return adapter != null && !adapter.uiRoot().isAnimating();
            }
            return false;
        });
        context.waitTicks(3);
    }

    private static TitleScreenAdapter requireAdapter(ClientGameTestContext context) {
        TitleScreenAdapter adapter = context.computeOnClient(mc -> {
            if (mc.gui.screen() instanceof TitleScreenHost host) {
                return host.rodelUi$adapter();
            }
            return null;
        });
        if (adapter == null) {
            throw new AssertionError("Expected Rodel UI TitleScreenAdapter to be attached to TitleScreen");
        }
        return adapter;
    }
}
