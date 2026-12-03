package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreen;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Shared Living-Backdrop base screen for Rodel UI overhaul screens in {@code :fabric}.
 *
 * <p>Ensures {@link TitleEffectsRegistrar} is registered even on cold-opened sub-screens,
 * replaces vanilla's muddy opaque menu curtain with the live 4K Alpine Fjord vista (when
 * {@code minecraft.level == null}) or crystal-clear live 3D Minecraft world (when opened from
 * an in-game pause session), and provides a strict one-shot {@link #playEntranceOnce(Box)} hook
 * so entrance choreography never replays on window resize, search, scroll, or selection.
 */
public abstract class RodelBackdropScreen extends RodelScreen {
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

    public static void requestLivingStylizedBackdrop(RodelScreenHost host, boolean lightTheme) {
        boolean reduced = host.uiRoot().motion().isReducedMotion();
        StylizedBackdropRenderer.requestFrame(
            reduced ? 0f : host.elapsedSeconds(),
            reduced ? 0f : host.smoothParallaxX(),
            reduced ? 0f : host.smoothParallaxY(),
            lightTheme
        );
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (isHighContrast()) {
            graphics.fill(0, 0, width, height, RodelThemes.HIGH_CONTRAST.surface());
            return;
        }
        if (minecraft != null && minecraft.level == null) {
            if (RodelUiConfig.get().useStylizedBackdrop() && StylizedBackdropRenderer.isAvailable()) {
                requestLivingStylizedBackdrop(host, themeMode() == ThemeMode.LIGHT);
            } else {
                extractPanorama(graphics, partialTick);
            }
        }
        // When minecraft.level != null (in-game pause flow), leave background as NO-OP so the
        // live 3D Minecraft world breathes vibrantly behind Vulkan Acrylic frosted glass panels.
    }
}
