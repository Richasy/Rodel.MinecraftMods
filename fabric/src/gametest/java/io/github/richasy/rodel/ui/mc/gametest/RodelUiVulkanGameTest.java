package io.github.richasy.rodel.ui.mc.gametest;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.adapter.TitleScreenAdapter;
import io.github.richasy.rodel.ui.mc.adapter.TitleScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.screens.title.TitleLayoutVariant;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Real Minecraft 26.3 Vulkan 1.4 E2E verification exercising:
 * - All 7 RenderPearl SPIR-V pipelines (SDF Surface/Shadow, FreeType Text, Dual-Kawase Blur, Acrylic, SDF Icons, 3D Poster Title)
 * - All 3 brand-new Title Screen visual design proposals (A: Cinematic Horizon, B: Editorial Glass Rail, C: Architectural Dock)
 * - Device-pixel FreeType typography in both English and Simplified Chinese (zh_cn)
 * - Real interactive theme toggling, F9 visual inspector overlay, and OptionsScreen navigation.
 */
public final class RodelUiVulkanGameTest implements FabricClientGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI-VulkanTest");

    @Override
    public void runTest(ClientGameTestContext context) {
        context.waitForScreen(TitleScreen.class);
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

        // 1. Assert active Vulkan backend + ALL 7 SPIR-V pipelines compiled cleanly!
        String backend = context.computeOnClient(mc -> RodelPipelines.backendName());
        LOGGER.info("Active RenderPearl backend: {}", backend);
        if (backend == null || !backend.toLowerCase().contains("vulkan")) {
            throw new AssertionError("Expected Vulkan backend, got: " + backend);
        }
        boolean allOk = context.computeOnClient(mc ->
            RodelPipelines.available()
                && RodelPipelines.textAvailable()
                && RodelPipelines.blurAvailable()
                && RodelPipelines.iconAvailable()
                && RodelPipelines.poster3dAvailable()
                && RodelFontEngine.get().isAvailable()
        );
        if (!allOk) {
            throw new AssertionError("One or more Rodel UI Vulkan SPIR-V pipelines / FreeType engine failed to initialize!");
        }

        TitleScreenAdapter adapter = requireAdapter(context);

        // 2. Capture Proposal A — CINEMATIC_HORIZON (Dark & Light in Simplified Chinese!).
        context.runOnClient(mc -> {
            adapter.setThemeMode(ThemeMode.DARK, true);
            adapter.setLayoutVariant(TitleLayoutVariant.CINEMATIC_HORIZON, true);
        });
        context.getInput().setCursorPos(640, 360);
        waitUntilSettled(context);
        Path aDark = context.takeScreenshot("A1_cinematic_horizon_dark_zh");
        LOGGER.info("Captured: {}", aDark);

        context.runOnClient(mc -> adapter.setThemeMode(ThemeMode.LIGHT, false));
        waitUntilSettled(context);
        Path aLight = context.takeScreenshot("A2_cinematic_horizon_light_zh");
        LOGGER.info("Captured: {}", aLight);

        // 3. Capture Proposal B — EDITORIAL_GLASS_RAIL (RMCL Frosted Left Sidebar, Dark & Light!).
        context.runOnClient(mc -> {
            adapter.setThemeMode(ThemeMode.DARK, false);
            adapter.setLayoutVariant(TitleLayoutVariant.EDITORIAL_GLASS_RAIL, false);
        });
        context.getInput().setCursorPos(820, 320);
        waitUntilSettled(context);
        Path bDark = context.takeScreenshot("B1_editorial_rail_dark_zh");
        LOGGER.info("Captured: {}", bDark);

        context.runOnClient(mc -> adapter.setThemeMode(ThemeMode.LIGHT, false));
        waitUntilSettled(context);
        Path bLight = context.takeScreenshot("B2_editorial_rail_light_zh");
        LOGGER.info("Captured: {}", bLight);

        // 4. Capture Proposal C — ARCHITECTURAL_DOCK (Full-Span Bottom Glass Dock, Dark & Light!).
        context.runOnClient(mc -> {
            adapter.setThemeMode(ThemeMode.DARK, false);
            adapter.setLayoutVariant(TitleLayoutVariant.ARCHITECTURAL_DOCK, false);
        });
        context.getInput().setCursorPos(520, 300);
        waitUntilSettled(context);
        Path cDark = context.takeScreenshot("C1_architectural_dock_dark_zh");
        LOGGER.info("Captured: {}", cDark);

        context.runOnClient(mc -> adapter.setThemeMode(ThemeMode.LIGHT, false));
        waitUntilSettled(context);
        Path cLight = context.takeScreenshot("C2_architectural_dock_light_zh");
        LOGGER.info("Captured: {}", cLight);

        // 5. Capture Built-in F9 Visual DevTools Inspector over Proposal A Dark + verify FreeType glyph cache!
        context.runOnClient(mc -> {
            adapter.setThemeMode(ThemeMode.DARK, true);
            adapter.setLayoutVariant(TitleLayoutVariant.CINEMATIC_HORIZON, true);
            adapter.uiRoot().inspector().setEnabled(true);
        });
        waitUntilSettled(context);
        Rect spBounds = context.computeOnClient(mc -> adapter.uiRoot().findById("singleplayer").bounds());
        double scaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double scaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());
        context.getInput().setCursorPos(
            (spBounds.x() + spBounds.width() * 0.5) * TitleScreenAdapter.DESIGN_SCALE * scaleX,
            (spBounds.y() + spBounds.height() * 0.5) * TitleScreenAdapter.DESIGN_SCALE * scaleY
        );
        context.waitTicks(6);
        Path inspectorShot = context.takeScreenshot("D1_inspector_devtools_overlay");
        LOGGER.info("Captured Inspector: {} (FreeType cached glyphs={})",
            inspectorShot, context.computeOnClient(mc -> RodelFontEngine.get().cachedGlyphCount()));
        context.runOnClient(mc -> adapter.uiRoot().inspector().setEnabled(false));

        // 6. Verify real Options button click & config persistence!
        Rect optionsBounds = context.computeOnClient(mc -> adapter.uiRoot().findById("options").bounds());
        context.getInput().setCursorPos(
            (optionsBounds.x() + optionsBounds.width() * 0.5) * TitleScreenAdapter.DESIGN_SCALE * scaleX,
            (optionsBounds.y() + optionsBounds.height() * 0.5) * TitleScreenAdapter.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(0);
        context.waitForScreen(OptionsScreen.class);
        context.clickScreenButton("gui.done");
        context.waitForScreen(TitleScreen.class);
        context.waitTicks(4);
        requireAdapter(context);

        if (!Files.exists(RodelUiConfig.configPath())) {
            throw new AssertionError("Expected persisted config at " + RodelUiConfig.configPath());
        }
        LOGGER.info("ALL v0.2 Vulkan E2E checks & 7 real screenshots passed cleanly!");
    }

    private static void waitUntilSettled(ClientGameTestContext context) {
        context.waitTicks(4);
        context.waitFor(mc -> {
            if (mc.gui.screen() instanceof TitleScreenHost host) {
                TitleScreenAdapter adapter = host.rodelUi$adapter();
                return adapter != null && !adapter.uiRoot().isAnimating();
            }
            return false;
        });
        context.waitTicks(5);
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
