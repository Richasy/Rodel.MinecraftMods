package io.github.richasy.rodel.ui.mc.ingame;

import io.github.richasy.rodel.ui.core.theme.InGamePalette;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Architectural renderer for Minecraft's {@link LoadingOverlay} (cold-start &amp; F3+T reload
 * splash). Uses only Mojang's always-ready {@code GuiGraphicsExtractor.fill} and translucent
 * {@link RenderPipelines#GUI_TEXTURED} so it allocates zero GPU textures/buffers and never triggers
 * premature {@code RodelPipelines} or {@code RodelFontEngine} initialization before the resource
 * pack reload finishes.
 */
public final class RodelLoadingOverlayRenderer {
    private RodelLoadingOverlayRenderer() {}

    public static void render(
        Minecraft mc,
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        float partialTick,
        boolean fadeIn,
        float fadeInProgress,
        float fadeOutProgress,
        float currentProgress
    ) {
        int guiW = graphics.guiWidth();
        int guiH = graphics.guiHeight();
        UiTheme theme = resolveActiveTheme(mc);
        InGamePalette ig = theme.inGame();
        int canvasColor = ig.splashCanvas();

        float contentAlpha;
        if (fadeOutProgress >= 1.0F) {
            if (mc.gui.screen() != null) {
                mc.gui.screen().extractRenderStateWithTooltipAndSubtitles(graphics, 0, 0, partialTick);
            } else {
                mc.gui.hud.extractDeferredSubtitles();
            }
            float bgAlpha = 1.0F - Mth.clamp(fadeOutProgress - 1.0F, 0.0F, 1.0F);
            graphics.nextStratum();
            graphics.fill(0, 0, guiW, guiH, replaceAlpha(canvasColor, Mth.ceil(bgAlpha * 255.0F)));
            contentAlpha = bgAlpha;
        } else if (fadeIn) {
            if (mc.gui.screen() != null && fadeInProgress < 1.0F) {
                mc.gui.screen().extractRenderStateWithTooltipAndSubtitles(graphics, mouseX, mouseY, partialTick);
            } else {
                mc.gui.hud.extractDeferredSubtitles();
            }
            int bgAlphaByte = Mth.ceil(Mth.clamp((double) fadeInProgress, 0.15, 1.0) * 255.0);
            graphics.nextStratum();
            graphics.fill(0, 0, guiW, guiH, replaceAlpha(canvasColor, bgAlphaByte));
            contentAlpha = Mth.clamp(fadeInProgress, 0.0F, 1.0F);
        } else {
            ARGB.setVector4fFromARGB32(
                mc.gameRenderer.gameRenderState().guiRenderState.clearColorOverride,
                canvasColor
            );
            graphics.fill(0, 0, guiW, guiH, canvasColor);
            contentAlpha = 1.0F;
        }

        if (contentAlpha <= 0.01F) {
            return;
        }

        // Subtle 0px architectural perimeter frame and corner L-brackets.
        int frameInset = Math.max(10, Math.min(guiW, guiH) / 28);
        int borderAlpha = Mth.clamp(Math.round(contentAlpha * (theme.isHighContrast() ? 255f : 115f)), 0, 255);
        int borderColor = replaceAlpha(ig.splashBorder(), borderAlpha);
        if (guiW > frameInset * 2 + 8 && guiH > frameInset * 2 + 8) {
            int fx0 = frameInset;
            int fy0 = frameInset;
            int fx1 = guiW - frameInset;
            int fy1 = guiH - frameInset;
            emitRect(graphics, fx0, fy0, fx1 - fx0, 1, borderColor);
            emitRect(graphics, fx0, fy1 - 1, fx1 - fx0, 1, borderColor);
            emitRect(graphics, fx0, fy0, 1, fy1 - fy0, borderColor);
            emitRect(graphics, fx1 - 1, fy0, 1, fy1 - fy0, borderColor);

            int tick = Math.min(14, Math.max(6, frameInset / 2));
            int tickColor = replaceAlpha(
                ig.splashLogoTint(),
                Mth.clamp(Math.round(contentAlpha * (theme.isHighContrast() ? 255f : 165f)), 0, 255)
            );
            emitRect(graphics, fx0, fy0, tick, 1, tickColor);
            emitRect(graphics, fx0, fy0, 1, tick, tickColor);
            emitRect(graphics, fx1 - tick, fy0, tick, 1, tickColor);
            emitRect(graphics, fx1 - 1, fy0, 1, tick, tickColor);
            emitRect(graphics, fx0, fy1 - 1, tick, 1, tickColor);
            emitRect(graphics, fx0, fy1 - tick, 1, tick, tickColor);
            emitRect(graphics, fx1 - tick, fy1 - 1, tick, 1, tickColor);
            emitRect(graphics, fx1 - 1, fy1 - tick, 1, tick, tickColor);
        }

        // Mojang Studios wordmark via translucent GUI_TEXTURED so tinting works cleanly on Light, Dark & HC.
        int centerX = (int) (guiW * 0.5);
        int centerY = (int) (guiH * 0.5);
        double logoHeight = Math.min(guiW * 0.75, guiH) * 0.25;
        int halfHeight = (int) (logoHeight * 0.5);
        double logoWidth = logoHeight * 4.0;
        int halfWidth = (int) (logoWidth * 0.5);

        int logoAlphaByte = Mth.clamp(Math.round(contentAlpha * 255.0F), 0, 255);
        int logoColor = replaceAlpha(ig.splashLogoTint(), logoAlphaByte);

        graphics.blit(
            RenderPipelines.GUI_TEXTURED,
            LoadingOverlay.MOJANG_STUDIOS_LOGO_LOCATION,
            centerX - halfWidth,
            centerY - halfHeight,
            -0.0625F,
            0.0F,
            halfWidth,
            (int) logoHeight,
            120,
            60,
            120,
            120,
            logoColor
        );
        graphics.blit(
            RenderPipelines.GUI_TEXTURED,
            LoadingOverlay.MOJANG_STUDIOS_LOGO_LOCATION,
            centerX,
            centerY - halfHeight,
            0.0625F,
            60.0F,
            halfWidth,
            (int) logoHeight,
            120,
            60,
            120,
            120,
            logoColor
        );

        // Razor-sharp 0px architectural progress rail with quarter calibration notches.
        if (fadeOutProgress < 1.0F) {
            float barAlpha = contentAlpha * (1.0F - Mth.clamp(fadeOutProgress, 0.0F, 1.0F));
            if (barAlpha > 0.01F) {
                int barY = (int) (guiH * 0.8325);
                int barLeft = guiW / 2 - halfWidth;
                int barRight = guiW / 2 + halfWidth;
                int barW = Math.max(16, barRight - barLeft);
                int barH = 8;
                int barTop = barY - barH / 2;

                int trackColor = scaleAlpha(ig.splashTrack(), barAlpha);
                int fillColor = scaleAlpha(ig.splashFill(), barAlpha);
                int railBorder = scaleAlpha(ig.splashBorder(), barAlpha);

                emitRect(graphics, barLeft, barTop, barW, barH, trackColor);
                emitRect(graphics, barLeft, barTop, barW, 1, railBorder);
                emitRect(graphics, barLeft, barTop + barH - 1, barW, 1, railBorder);
                emitRect(graphics, barLeft, barTop, 1, barH, railBorder);
                emitRect(graphics, barLeft + barW - 1, barTop, 1, barH, railBorder);

                int innerW = Math.max(0, barW - 4);
                int fillW = Mth.clamp(Mth.ceil(innerW * Mth.clamp(currentProgress, 0.0F, 1.0F)), 0, innerW);
                if (fillW > 0) {
                    emitRect(graphics, barLeft + 2, barTop + 2, fillW, Math.max(1, barH - 4), fillColor);
                }

                int tickColor = scaleAlpha(ig.splashBorder(), barAlpha * 0.85F);
                for (int q = 1; q <= 3; q++) {
                    int tx = barLeft + (barW * q) / 4;
                    emitRect(graphics, tx, barTop + barH + 2, 1, 3, tickColor);
                }
            }
        }
    }

    private static void emitRect(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int width,
        int height,
        int argb
    ) {
        if (width <= 0 || height <= 0 || ((argb >>> 24) & 0xFF) == 0) {
            return;
        }
        graphics.fill(x, y, x + width, y + height, argb);
    }

    private static UiTheme resolveActiveTheme(@Nullable Minecraft mc) {
        boolean highContrast = mc != null && mc.options != null && Boolean.TRUE.equals(mc.options.highContrast().get());
        if (highContrast) {
            return RodelThemes.HIGH_CONTRAST;
        }
        ThemeMode mode = RodelUiConfig.get().preferredThemeMode();
        if (mode == ThemeMode.HIGH_CONTRAST) {
            return RodelThemes.HIGH_CONTRAST;
        }
        return mode == ThemeMode.LIGHT ? RodelThemes.LIGHT : RodelThemes.DARK;
    }

    private static int replaceAlpha(int argb, int alphaByte) {
        return (argb & 0x00FFFFFF) | (Mth.clamp(alphaByte, 0, 255) << 24);
    }

    private static int scaleAlpha(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        return replaceAlpha(argb, Math.round(a * Mth.clamp(factor, 0.0F, 1.0F)));
    }
}
