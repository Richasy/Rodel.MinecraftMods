package io.github.richasy.rodel.ui.mc.realms;

import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelOverhaulConfig;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Architectural 0px framed avatar + FreeType MiSans renderer for {@code ClientActivePlayersTooltip},
 * active whenever {@code RodelOverhaulConfig.realmsScreensEnabled()} is enabled.
 */
public final class RodelActivePlayersTooltipRenderer {
    private static final int SKIN_SIZE_GUI = 10;
    private static final int ROW_HEIGHT_GUI = 14;
    private static final int FRAME_PAD_GUI = 1;
    private static final int TEXT_GAP_GUI = 5;
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;
    private static final float NAME_FONT_SIZE = 14.5f;

    private RodelActivePlayersTooltipRenderer() {}

    public static boolean shouldStyle() {
        if (!RodelOverhaulConfig.get().realmsScreensEnabled()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc != null && mc.gui != null && mc.gui.screen() != null;
    }

    public static int getHeight(List<PlayerSkinRenderCache.RenderInfo> players) {
        if (players == null || players.isEmpty()) {
            return 0;
        }
        return players.size() * ROW_HEIGHT_GUI + 2;
    }

    public static int getWidth(List<PlayerSkinRenderCache.RenderInfo> players, Font font) {
        if (players == null || players.isEmpty()) {
            return 0;
        }
        int maxNameW = 0;
        RodelFontEngine ft = RodelFontEngine.get();
        boolean useFt = ft.isAvailable();
        float deviceScale = useFt ? ft.currentDeviceScale(DESIGN_SCALE) : 1f;
        for (PlayerSkinRenderCache.RenderInfo info : players) {
            String name = playerName(info);
            int w = useFt
                ? (int) Math.ceil(ft.measureWidth(name, FontRole.UI_SEMIBOLD, NAME_FONT_SIZE, deviceScale) * DESIGN_SCALE)
                : font.width(name);
            if (w > maxNameW) {
                maxNameW = w;
            }
        }
        return SKIN_SIZE_GUI + FRAME_PAD_GUI * 2 + TEXT_GAP_GUI + maxNameW + 4;
    }

    public static void render(
        List<PlayerSkinRenderCache.RenderInfo> players,
        Font font,
        int x,
        int y,
        GuiGraphicsExtractor graphics
    ) {
        if (players == null || players.isEmpty()) {
            return;
        }
        UiTheme theme = resolveTheme();
        int frameFill = theme.isHighContrast()
            ? theme.surface()
            : ColorUtil.withAlpha(theme.isLight() ? theme.primaryPressed() : theme.surfaceTopSheen(), 0.90f);
        int frameBorder = theme.isHighContrast()
            ? theme.focus()
            : ColorUtil.withAlpha(theme.isLight() ? theme.bevelHighlight() : theme.edge(), theme.isLight() ? 0.42f : 0.68f);
        // RodelContainerTooltipRenderer uses a dark obsidian smoked-glass card in both Dark and
        // Light modes to preserve Minecraft ChatFormatting WCAG contrast; match its alabaster ink.
        int inkColor = theme.isHighContrast()
            ? theme.ink()
            : 0xFFF5F3EE;

        RodelFontEngine ft = RodelFontEngine.get();
        boolean useFt = ft.isAvailable();
        float deviceScale = useFt ? ft.currentDeviceScale(DESIGN_SCALE) : 1f;
        float lineH = useFt ? ft.lineHeight(FontRole.UI_SEMIBOLD, NAME_FONT_SIZE) : 9f;
        @Nullable ScreenRectangle scissor = graphics.scissorStack.peek();

        for (int i = 0; i < players.size(); i++) {
            PlayerSkinRenderCache.RenderInfo info = players.get(i);
            int rowY = y + i * ROW_HEIGHT_GUI;
            int frameSize = SKIN_SIZE_GUI + FRAME_PAD_GUI * 2;
            Rect frame = new Rect(x, rowY + 1f, frameSize, frameSize);
            DrawCommand.Surface surface = new DrawCommand.Surface(
                frame, 0f, frameFill, frameFill, 1.0f, frameBorder, BevelStyle.FLAT, 0, 0, 0
            );
            SurfaceSdfRenderState renderState = SurfaceSdfRenderState.create(graphics.pose(), surface, scissor);
            if (renderState != null) {
                graphics.guiRenderState.addGuiElement(renderState);
            } else {
                graphics.fill(x, rowY + 1, x + frameSize, rowY + 1 + frameSize, frameFill);
            }
            PlayerFaceExtractor.extractRenderState(
                graphics,
                info.playerSkin(),
                x + FRAME_PAD_GUI,
                rowY + 1 + FRAME_PAD_GUI,
                SKIN_SIZE_GUI
            );

            String name = playerName(info);
            int textX = x + frameSize + TEXT_GAP_GUI;
            if (useFt) {
                float lx = textX / DESIGN_SCALE;
                float centerY = (rowY + 1f + frameSize * 0.5f) / DESIGN_SCALE;
                graphics.pose().pushMatrix();
                graphics.pose().scale(DESIGN_SCALE);
                try {
                    ft.emitText(
                        graphics,
                        name,
                        lx,
                        centerY - lineH * 0.5f,
                        NAME_FONT_SIZE,
                        FontRole.UI_SEMIBOLD,
                        inkColor,
                        deviceScale
                    );
                } finally {
                    graphics.pose().popMatrix();
                }
            } else {
                graphics.text(font, name, textX, rowY + 3, inkColor, false);
            }
        }
    }

    private static String playerName(PlayerSkinRenderCache.RenderInfo info) {
        if (info == null || info.gameProfile() == null || info.gameProfile().name() == null) {
            return "";
        }
        return info.gameProfile().name();
    }

    private static UiTheme resolveTheme() {
        Minecraft mc = Minecraft.getInstance();
        if (RodelScreenHost.isHighContrast(mc)) {
            return RodelThemes.HIGH_CONTRAST;
        }
        return RodelUiConfig.get().preferredThemeMode() == ThemeMode.LIGHT
            ? RodelThemes.LIGHT
            : RodelThemes.DARK;
    }
}
