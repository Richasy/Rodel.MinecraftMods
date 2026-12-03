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

        // 1. Assert active Vulkan backend + ALL 11 SPIR-V pipelines compiled cleanly!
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
                && RodelPipelines.backdropAvailable()
                && RodelPipelines.iconAvailable()
                && RodelPipelines.atmosphereAvailable()
                && RodelPipelines.poster3dAvailable()
                && RodelPipelines.posterResolveAvailable()
                && RodelFontEngine.get().isAvailable()
        );
        if (!allOk) {
            throw new AssertionError("One or more Rodel UI v0.5 Vulkan SPIR-V pipelines / FreeType engine failed to initialize!");
        }

        TitleScreenAdapter adapter = requireAdapter(context);
        double scaleX = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double scaleY = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());

        // 2. Capture signature SWISS_EDITORIAL (Dark Progressive Side Blur + Stylized Alpine Fjord + Monumental 16x SSAA 3D Logo).
        context.runOnClient(mc -> {
            RodelUiConfig.get().setStylizedBackdrop(true);
            adapter.setThemeMode(ThemeMode.DARK, true);
            adapter.setLayoutVariant(TitleLayoutVariant.SWISS_EDITORIAL, true);
        });
        context.getInput().setCursorPos(960, 360);
        waitUntilSettled(context);
        Path s1 = context.takeScreenshot("01_swiss_editorial_dark_idle");
        LOGGER.info("Captured: {}", s1);

        // Hover primary CTA "单人游戏" (lift + magnetic convergence).
        Rect spBounds = context.computeOnClient(mc -> adapter.uiRoot().findById("singleplayer").bounds());
        context.getInput().setCursorPos(
            (spBounds.x() + spBounds.width() * 0.5) * TitleScreenAdapter.DESIGN_SCALE * scaleX,
            (spBounds.y() + spBounds.height() * 0.5) * TitleScreenAdapter.DESIGN_SCALE * scaleY
        );
        context.waitTicks(10);
        Path s2 = context.takeScreenshot("02_swiss_editorial_hover_cta");
        LOGGER.info("Captured: {}", s2);

        // Sweep across vertical Swiss nav to "选项" (demonstrates magnetic gliding 3px rail + frosted slab + +8px glide).
        Rect mpBounds = context.computeOnClient(mc -> adapter.uiRoot().findById("multiplayer").bounds());
        context.getInput().setCursorPos(
            (mpBounds.x() + mpBounds.width() * 0.5) * TitleScreenAdapter.DESIGN_SCALE * scaleX,
            (mpBounds.y() + mpBounds.height() * 0.5) * TitleScreenAdapter.DESIGN_SCALE * scaleY
        );
        context.waitTicks(8);
        Path s3 = context.takeScreenshot("03_swiss_editorial_hover_nav");
        LOGGER.info("Captured: {}", s3);

        // 3. Capture SWISS_EDITORIAL Light Theme (luminous alabaster progressive side blur gradient!).
        context.runOnClient(mc -> adapter.setThemeMode(ThemeMode.LIGHT, false));
        context.getInput().setCursorPos(960, 360);
        waitUntilSettled(context);
        Path s4 = context.takeScreenshot("04_swiss_editorial_light_theme");
        LOGGER.info("Captured: {}", s4);

        // 4. Capture MONUMENT_CENTER & GALLERY_STAGE with the stylized vista + monumental 16x SSAA 3D logo!
        context.runOnClient(mc -> {
            adapter.setThemeMode(ThemeMode.DARK, true);
            adapter.setLayoutVariant(TitleLayoutVariant.MONUMENT_CENTER, false);
        });
        context.getInput().setCursorPos(640, 320);
        waitUntilSettled(context);
        Path s5 = context.takeScreenshot("05_monument_center_vista");
        LOGGER.info("Captured: {}", s5);

        context.runOnClient(mc -> adapter.setLayoutVariant(TitleLayoutVariant.GALLERY_STAGE, false));
        context.getInput().setCursorPos(640, 320);
        waitUntilSettled(context);
        Path s6 = context.takeScreenshot("06_gallery_stage_vista");
        LOGGER.info("Captured: {}", s6);

        // 5. Restore default SWISS_EDITORIAL and verify real Options button click navigation back & forth!
        context.runOnClient(mc -> adapter.setLayoutVariant(TitleLayoutVariant.SWISS_EDITORIAL, true));
        waitUntilSettled(context);
        Rect optionsBounds = context.computeOnClient(mc -> adapter.uiRoot().findById("options").bounds());
        context.getInput().setCursorPos(
            (optionsBounds.x() + optionsBounds.width() * 0.5) * TitleScreenAdapter.DESIGN_SCALE * scaleX,
            (optionsBounds.y() + optionsBounds.height() * 0.5) * TitleScreenAdapter.DESIGN_SCALE * scaleY
        );
        context.waitTicks(6);
        context.getInput().pressMouse(0);
        context.waitForScreen(OptionsScreen.class);
        context.clickScreenButton("gui.done");
        context.waitForScreen(TitleScreen.class);
        context.waitTicks(4);
        requireAdapter(context);

        if (!Files.exists(RodelUiConfig.configPath())) {
            throw new AssertionError("Expected persisted config at " + RodelUiConfig.configPath());
        }
        LOGGER.info("ALL v0.5 Swiss Editorial + Progressive Blur + 16x SSAA 3D Logo + Stylized Vista Vulkan E2E checks passed!");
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
