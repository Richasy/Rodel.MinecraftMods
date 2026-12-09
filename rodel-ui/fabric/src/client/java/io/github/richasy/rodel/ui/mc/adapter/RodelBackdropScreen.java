package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreen;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Shared Living-Backdrop base screen for Rodel UI overhaul screens in {@code :fabric}.
 *
 * <p>Ensures {@link TitleEffectsRegistrar} is registered even on cold-opened sub-screens,
 * replaces vanilla's muddy opaque menu curtain with the live 4K Alpine Fjord vista (when
 * {@code minecraft.level == null}) or crystal-clear live 3D Minecraft world (when opened from
 * an in-game pause session), and provides a strict one-shot {@link #playEntranceOnce(Box)} hook
 * so entrance choreography never replays on window resize, search, scroll, or selection.
 */
public abstract class RodelBackdropScreen extends RodelScreen implements FullscreenFrostedScreen {
    private static long sharedBackdropLastNanos;
    private static float sharedBackdropElapsed;
    private static float sharedBackdropParallaxX;
    private static float sharedBackdropParallaxY;

    private boolean playedEntrance;

    protected RodelBackdropScreen(Component title) {
        super(title);
    }

    protected RodelBackdropScreen(Component title, Screen parent) {
        super(title, parent);
    }

    protected final boolean isHighContrast() {
        return RodelScreenHost.isHighContrast(minecraft);
    }

    protected final boolean usesStylizedBackdrop() {
        return !isHighContrast()
            && (minecraft == null || minecraft.level == null)
            && RodelUiConfig.get().useStylizedBackdrop()
            && StylizedBackdropRenderer.isAvailable();
    }

    /**
     * Returns {@code true} when {@code parent} is already displaying a full-screen frosted
     * {@link LivingBackdropNode} (every full-page Rodel screen except the left-rail Title and
     * Pause drawers), so a child screen can preserve continuous full-screen blur without
     * re-sweeping the curtain from {@code 0}.
     */
    public static boolean shouldPreserveBackdropCurtain(@Nullable Screen parent) {
        return parent instanceof FullscreenFrostedScreen || parent instanceof RodelCreateWorldScreen;
    }

    /**
     * Hands off this screen's current full-screen blur curtain progress to a left-rail parent
     * ({@link RodelTitleScreen} or {@link RodelPauseScreen}) so closing smoothly retracts the
     * full-viewport frost back into the left rail.
     */
    protected final void handoffFullscreenBlurReturn(@Nullable Screen target, String backdropId) {
        handoffFullscreenBlurReturn(uiRoot(), target, backdropId);
    }

    /**
     * Static helper allowing vanilla-subclass adapters (such as {@code RodelDeathScreen},
     * {@code RodelConnectScreen}, or {@code RodelInWorldGameRulesScreen}) to hand off their
     * live blur curtain progress back to a left-rail parent without inheriting from
     * {@link RodelBackdropScreen}.
     */
    public static void handoffFullscreenBlurReturn(
        io.github.richasy.rodel.ui.core.layout.UiRoot root,
        @Nullable Screen target,
        String backdropId
    ) {
        if (!(target instanceof RodelTitleScreen) && !(target instanceof RodelPauseScreen)) {
            return;
        }
        float curtain = root.findById(backdropId) instanceof LivingBackdropNode backdrop
            ? backdrop.curtainProgress()
            : 1f;
        if (target instanceof RodelTitleScreen titleScreen) {
            titleScreen.prepareReturnFromFullscreenBlur(curtain);
        } else if (target instanceof RodelPauseScreen pauseScreen) {
            pauseScreen.prepareReturnFromFullscreenBlur(curtain);
        }
    }

    /**
     * Invoked strictly once after the screen's initial declarative tree is attached.
     * Subclasses may drive 3-layer hierarchical entrance choreography here without risking
     * replay on resize, search, scroll, or selection updates.
     */
    protected void playEntranceOnce(Box root) {}

    @Override
    protected void init() {
        TitleEffectsRegistrar.ensureRegistered();
        super.init();
        if (!playedEntrance && uiRoot().rootNode() instanceof Box root) {
            playedEntrance = true;
            playEntranceOnce(root);
        }
    }

    /**
     * Requests a 4K stylized backdrop frame using a continuous shared monotonic clock and smooth
     * pointer parallax across all screens so navigating Title ↔ Settings ↔ Worlds never snaps the vista.
     */
    public static void requestLivingStylizedBackdrop(
        RodelScreenHost host,
        int mouseX,
        int mouseY,
        int guiWidth,
        int guiHeight,
        boolean lightTheme
    ) {
        boolean reduced = host.uiRoot().motion().isReducedMotion();
        if (reduced) {
            StylizedBackdropRenderer.requestFrame(0f, 0f, 0f, lightTheme);
            return;
        }
        long now = System.nanoTime();
        if (sharedBackdropLastNanos == 0L) {
            sharedBackdropLastNanos = now;
        } else {
            long elapsedNs = now - sharedBackdropLastNanos;
            if (elapsedNs >= 1_000_000L) {
                float dt = Math.min(0.05f, elapsedNs / 1_000_000_000f);
                sharedBackdropLastNanos = now;
                sharedBackdropElapsed += dt;
                float targetPx = guiWidth > 0 ? Math.max(-1f, Math.min(1f, (mouseX / (float) guiWidth) * 2f - 1f)) : 0f;
                float targetPy = guiHeight > 0 ? Math.max(-1f, Math.min(1f, (mouseY / (float) guiHeight) * 2f - 1f)) : 0f;
                float alpha = Math.min(1f, dt * 4.5f);
                sharedBackdropParallaxX += (targetPx - sharedBackdropParallaxX) * alpha;
                sharedBackdropParallaxY += (targetPy - sharedBackdropParallaxY) * alpha;
            }
        }
        StylizedBackdropRenderer.requestFrame(
            sharedBackdropElapsed,
            sharedBackdropParallaxX,
            sharedBackdropParallaxY,
            lightTheme
        );
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        if (isHighContrast()) {
            graphics.fill(0, 0, width, height, RodelThemes.HIGH_CONTRAST.surface());
            return;
        }
        if (minecraft != null && minecraft.level == null) {
            if (RodelUiConfig.get().useStylizedBackdrop() && StylizedBackdropRenderer.isAvailable()) {
                requestLivingStylizedBackdrop(host, mouseX, mouseY, width, height, themeMode() == ThemeMode.LIGHT);
            } else {
                extractPanorama(graphics);
            }
        }
        // When minecraft.level != null (in-game pause flow), leave background as NO-OP so the
        // live 3D Minecraft world breathes vibrantly behind Vulkan Acrylic frosted glass panels.
    }

    /**
     * Strips trailing sub-screen ellipses from promoted vanilla Minecraft button captions across
     * all locales, including ASCII {@code "..."}, horizontal ellipsis {@code U+2026 (…)}, and
     * Classical Chinese ({@code lzh}) midline horizontal ellipsis {@code U+22EF (⋯)}.
     */
    public static String cleanCaption(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.strip();
        while (true) {
            if (trimmed.endsWith("...")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3).stripTrailing();
            } else if (trimmed.endsWith("\u2026") || trimmed.endsWith("\u22EF")) {
                trimmed = trimmed.substring(0, trimmed.length() - 1).stripTrailing();
            } else {
                break;
            }
        }
        return trimmed;
    }
}
