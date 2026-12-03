package io.github.richasy.rodel.ui.mc.api;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.TokenOverrides;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.InputMapper;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.config.TokenHotReloader;
import io.github.richasy.rodel.ui.mc.render.RenderPearlCanvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

import java.util.function.BiFunction;
import java.util.function.Supplier;

/**
 * Reusable screen host encapsulating {@link UiRoot}, 0.5x design-scale normalization,
 * live theme &amp; hot-reload token synchronization, SDL 3.4 input translation, and
 * {@link RenderPearlCanvas} rendering.
 *
 * <p>Consumed directly by {@link RodelScreen} for external mods and via composition by
 * specialized vanilla-screen replacements such as {@code RodelTitleScreen}.
 */
public final class RodelScreenHost {
    public static final float DESIGN_SCALE = 0.5f;
    private static final float DEFAULT_THEME_TRANSITION_SECONDS = 0.22f;

    private final UiRoot uiRoot = new UiRoot(null);
    private float logicalWidth;
    private float logicalHeight;
    private long lastFrameNanos = System.nanoTime();
    private float elapsedSeconds;
    private float smoothParallaxX;
    private float smoothParallaxY;

    public UiRoot uiRoot() {
        return uiRoot;
    }

    public float logicalWidth() {
        return logicalWidth;
    }

    public float logicalHeight() {
        return logicalHeight;
    }

    public float elapsedSeconds() {
        return elapsedSeconds;
    }

    public float smoothParallaxX() {
        return smoothParallaxX;
    }

    public float smoothParallaxY() {
        return smoothParallaxY;
    }

    public static boolean isHighContrast(Minecraft minecraft) {
        return minecraft != null && minecraft.options.highContrast().get();
    }

    public UiTheme resolveTheme(Minecraft minecraft, ThemeMode preferredMode) {
        if (isHighContrast(minecraft)) {
            return RodelThemes.HIGH_CONTRAST;
        }
        UiTheme base = RodelThemes.of(preferredMode != null ? preferredMode : RodelUiConfig.get().preferredThemeMode());
        TokenOverrides overrides = TokenHotReloader.poll();
        if (overrides.reducedMotion() != null) {
            uiRoot.motion().setReducedMotion(overrides.reducedMotion());
        }
        return overrides.applyTo(base);
    }

    public void attachTree(Box root, UiTheme initialTheme) {
        if (initialTheme != null) {
            uiRoot.setTheme(initialTheme);
        }
        uiRoot.setRoot(root);
    }

    public void setTree(Box root) {
        uiRoot.setRoot(root);
    }

    public void transitionTheme(UiTheme target) {
        if (target != null && !target.equals(uiRoot.targetTheme())) {
            uiRoot.transitionTheme(target, DEFAULT_THEME_TRANSITION_SECONDS);
        }
    }

    /**
     * Advances frame timing, smooth parallax, theme cross-fade, and renders the full declarative tree.
     */
    public float render(
        Minecraft minecraft,
        Font font,
        GuiGraphicsExtractor graphics,
        int guiWidth,
        int guiHeight,
        int mouseX,
        int mouseY,
        ThemeMode preferredMode,
        Supplier<String> inspectorTelemetrySupplier,
        BiFunction<Float, Float, Box> rebuildOnResizeIfNeeded
    ) {
        float nextW = Math.max(1f, guiWidth / DESIGN_SCALE);
        float nextH = Math.max(1f, guiHeight / DESIGN_SCALE);
        boolean resized = Math.abs(nextW - logicalWidth) > 1f || Math.abs(nextH - logicalHeight) > 1f;
        logicalWidth = nextW;
        logicalHeight = nextH;
        if (resized && rebuildOnResizeIfNeeded != null) {
            Box rebuilt = rebuildOnResizeIfNeeded.apply(logicalWidth, logicalHeight);
            if (rebuilt != null) {
                uiRoot.setRoot(rebuilt);
            }
        }

        transitionTheme(resolveTheme(minecraft, preferredMode));

        if (uiRoot.inspector().isEnabled() && inspectorTelemetrySupplier != null) {
            uiRoot.inspector().setExtraTelemetry(inspectorTelemetrySupplier.get());
        }

        uiRoot.pointerMoved(mouseX / DESIGN_SCALE, mouseY / DESIGN_SCALE);

        long now = System.nanoTime();
        float dt = Math.max(0.001f, Math.min(0.1f, (now - lastFrameNanos) / 1_000_000_000f));
        lastFrameNanos = now;
        elapsedSeconds += dt;

        float targetPx = guiWidth > 0 ? Math.max(-1f, Math.min(1f, (mouseX / (float) guiWidth) * 2f - 1f)) : 0f;
        float targetPy = guiHeight > 0 ? Math.max(-1f, Math.min(1f, (mouseY / (float) guiHeight) * 2f - 1f)) : 0f;
        float lerpAlpha = Math.min(1f, dt * 4.5f);
        smoothParallaxX += (targetPx - smoothParallaxX) * lerpAlpha;
        smoothParallaxY += (targetPy - smoothParallaxY) * lerpAlpha;

        RenderPearlCanvas canvas = new RenderPearlCanvas(graphics, font, DESIGN_SCALE);
        canvas.begin();
        uiRoot.render(canvas, logicalWidth, logicalHeight, dt, canvas.measurer());
        canvas.end();
        return dt;
    }

    public boolean mouseClicked(MouseButtonEvent event) {
        int coreBtn = InputMapper.toCoreMouseButton(event.button());
        if (coreBtn < 0) {
            return false;
        }
        return uiRoot.pointerDown((float) (event.x() / DESIGN_SCALE), (float) (event.y() / DESIGN_SCALE), coreBtn);
    }

    public boolean mouseReleased(MouseButtonEvent event) {
        int coreBtn = InputMapper.toCoreMouseButton(event.button());
        if (coreBtn < 0) {
            return false;
        }
        return uiRoot.pointerUp((float) (event.x() / DESIGN_SCALE), (float) (event.y() / DESIGN_SCALE), coreBtn);
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return uiRoot.mouseScrolled((float) (mouseX / DESIGN_SCALE), (float) (mouseY / DESIGN_SCALE), scrollX, scrollY);
    }

    public boolean keyPressed(KeyEvent event) {
        int coreKey = InputMapper.toCoreKeyCode(event.key());
        int coreMod = InputMapper.toCoreModifiers(event.modifiers());
        return coreKey >= 0 && uiRoot.keyDown(coreKey, coreMod);
    }
}
