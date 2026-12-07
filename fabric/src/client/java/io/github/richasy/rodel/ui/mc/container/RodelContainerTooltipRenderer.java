package io.github.richasy.rodel.ui.mc.container;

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
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsScreenMarker;
import io.github.richasy.rodel.ui.mc.render.ShadowSdfRenderState;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Emits crisp 0px Rodel architectural smoked-glass tooltip frames and FreeType 2 MiSans rich-text
 * lines when rendering item, recipe, bundle, and mod tooltips on top of Rodel container screens,
 * preserving custom datapack {@code DataComponents.TOOLTIP_STYLE} frames and full WCAG legibility
 * for Minecraft's {@code ChatFormatting} item rarity colors across Dark, Light, and High-Contrast
 * themes.
 */
public final class RodelContainerTooltipRenderer {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;
    private static final float PAD_X = 6.5f;
    private static final float PAD_TOP = 4.5f;
    private static final float PAD_BOTTOM = 4.5f;
    private static final float TOOLTIP_FONT_SIZE_LOGICAL = 15.0f;
    private static final int TOOLTIP_LINE_HEIGHT_GUI = 11;
    private static final int DEFAULT_TEXT_COLOR = 0xFFFFFFFF;

    private RodelContainerTooltipRenderer() {}

    public static boolean shouldStyleTooltip(@Nullable Identifier customStyle) {
        if (customStyle != null) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui == null) {
            return false;
        }
        Object screen = mc.gui.screen();
        return screen instanceof RodelContainerScreenMarker
            || (screen instanceof RodelRealmsScreenMarker && RodelOverhaulConfig.get().realmsScreensEnabled());
    }

    public static boolean shouldStyleTooltipText() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui == null || !RodelFontEngine.get().isAvailable()) {
            return false;
        }
        Object screen = mc.gui.screen();
        return screen instanceof RodelContainerScreenMarker
            || (screen instanceof RodelRealmsScreenMarker && RodelOverhaulConfig.get().realmsScreensEnabled());
    }

    /**
     * Measures one {@link FormattedCharSequence} tooltip line in GUI pixels using Rodel's FreeType
     * MiSans font engine, or returns {@code -1} to fall back cleanly to vanilla {@code Font}.
     */
    public static int measureStyledTooltipWidth(FormattedCharSequence sequence) {
        if (!shouldStyleTooltipText() || sequence == null) {
            return -1;
        }
        List<StyledRun> runs = splitRuns(sequence);
        if (runs == null) {
            return -1;
        }
        if (runs.isEmpty()) {
            return 0;
        }
        RodelFontEngine ft = RodelFontEngine.get();
        float deviceScale = ft.currentDeviceScale(DESIGN_SCALE);
        float totalLogical = 0f;
        for (StyledRun run : runs) {
            totalLogical += ft.measureWidth(run.text, run.role, TOOLTIP_FONT_SIZE_LOGICAL, deviceScale);
        }
        return (int) Math.ceil(totalLogical * DESIGN_SCALE) + 1;
    }

    /**
     * Returns the calibrated GUI line height for FreeType MiSans tooltip text, or {@code -1} when
     * falling back to vanilla {@code Font}.
     */
    public static int measureStyledTooltipHeight(FormattedCharSequence sequence) {
        if (!shouldStyleTooltipText() || sequence == null) {
            return -1;
        }
        List<StyledRun> runs = splitRuns(sequence);
        if (runs == null) {
            return -1;
        }
        return TOOLTIP_LINE_HEIGHT_GUI;
    }

    /**
     * Renders a rich-styled {@link FormattedCharSequence} tooltip line using Rodel's FreeType 2
     * MiSans font engine, preserving all Minecraft {@code TextColor} rarities, bold runs, custom
     * shadow colors, underlines, and strikethrough decorations.
     */
    public static boolean renderStyledTooltipText(
        GuiGraphicsExtractor graphics,
        FormattedCharSequence sequence,
        int xGui,
        int yGui
    ) {
        if (!shouldStyleTooltipText() || sequence == null) {
            return false;
        }
        List<StyledRun> runs = splitRuns(sequence);
        if (runs == null) {
            return false;
        }
        if (runs.isEmpty()) {
            return true;
        }

        Minecraft mc = Minecraft.getInstance();
        UiTheme theme = resolveActiveTheme(mc);
        RodelFontEngine ft = RodelFontEngine.get();
        float deviceScale = ft.currentDeviceScale(DESIGN_SCALE);
        float lineH = ft.lineHeight(FontRole.UI_REGULAR, TOOLTIP_FONT_SIZE_LOGICAL);
        // Center the 18 logical-px line box cleanly inside the 9 GUI-px (18 logical-px) row slot.
        float baseX = xGui / DESIGN_SCALE;
        float baseY = yGui / DESIGN_SCALE + ((TOOLTIP_LINE_HEIGHT_GUI - 2f) / DESIGN_SCALE - lineH) * 0.5f;
        ScreenRectangle scissor = graphics.scissorStack.peek();

        graphics.pose().pushMatrix();
        graphics.pose().scale(DESIGN_SCALE);
        try {
            float cursorX = baseX;
            for (StyledRun run : runs) {
                float runW = ft.measureWidth(run.text, run.role, TOOLTIP_FONT_SIZE_LOGICAL, deviceScale);
                if (!theme.isHighContrast()) {
                    int shadow = resolveShadowColor(run.color, run.shadowColor);
                    if (((shadow >>> 24) & 0xFF) > 0) {
                        ft.emitText(
                            graphics,
                            run.text,
                            cursorX + 1.0f,
                            baseY + 1.0f,
                            TOOLTIP_FONT_SIZE_LOGICAL,
                            run.role,
                            shadow,
                            deviceScale
                        );
                    }
                }
                ft.emitText(
                    graphics,
                    run.text,
                    cursorX,
                    baseY,
                    TOOLTIP_FONT_SIZE_LOGICAL,
                    run.role,
                    run.color,
                    deviceScale
                );
                if (run.underlined && runW > 0.5f) {
                    emitSurface(graphics, new Rect(cursorX, baseY + lineH - 2.0f, runW, 1.0f), run.color, run.color, 0f, 0, scissor);
                }
                if (run.strikethrough && runW > 0.5f) {
                    emitSurface(graphics, new Rect(cursorX, baseY + lineH * 0.52f, runW, 1.0f), run.color, run.color, 0f, 0, scissor);
                }
                cursorX += runW;
            }
        } finally {
            graphics.pose().popMatrix();
        }
        return true;
    }

    public static void renderArchitecturalTooltipBackground(
        GuiGraphicsExtractor graphics,
        int contentX,
        int contentY,
        int contentWidth,
        int contentHeight
    ) {
        Minecraft mc = Minecraft.getInstance();
        UiTheme theme = resolveActiveTheme(mc);
        Rect box = new Rect(
            contentX - PAD_X,
            contentY - PAD_TOP,
            contentWidth + PAD_X * 2f,
            contentHeight + PAD_TOP + PAD_BOTTOM
        );
        ScreenRectangle scissor = graphics.scissorStack.peek();

        if (theme.isHighContrast()) {
            emitSurface(graphics, box, theme.surface(), theme.surface(), 1.5f, theme.focus(), scissor);
            graphics.nextStratum();
            return;
        }

        // Minecraft item tooltips render bright ChatFormatting text (white, aqua, yellow, gold,
        // light purple), so Light mode uses the Light theme's own deep architectural obsidian
        // primary slate token as a dark smoked-glass card for 100% WCAG contrast.
        int fillTop;
        int fillBot;
        int border;
        int catchlight;
        int shadowColor;
        if (theme.isLight()) {
            fillTop = ColorUtil.withAlpha(theme.primary(), 0.94f);
            fillBot = ColorUtil.withAlpha(theme.primaryPressed(), 0.96f);
            border = ColorUtil.withAlpha(theme.edge(), 0.72f);
            catchlight = ColorUtil.withAlpha(theme.bevelHighlight(), 0.22f);
            shadowColor = ColorUtil.withAlpha(theme.shadow(), 0.42f);
        } else {
            fillTop = theme.semantics().tooltipTop();
            fillBot = theme.semantics().tooltipBottom();
            border = ColorUtil.withAlpha(theme.editorialCta().fillTop(), 0.36f);
            catchlight = ColorUtil.withAlpha(theme.bevelHighlight(), 0.24f);
            shadowColor = ColorUtil.withAlpha(theme.shadow(), 0.68f);
        }

        // 1. Soft grounded drop shadow.
        DrawCommand.Shadow shadow = new DrawCommand.Shadow(box, 0f, 8f, 0f, 0f, 2f, shadowColor, false, true);
        ShadowSdfRenderState shadowState = ShadowSdfRenderState.create(graphics.pose(), shadow, scissor);
        if (shadowState != null) {
            graphics.guiRenderState.addGuiElement(shadowState);
        }

        // 2. Sharp 0px smoked-glass body + crisp hairline border.
        emitSurface(graphics, box, fillTop, fillBot, 1.0f, border, scissor);

        // 3. Subtle 1px top architectural catchlight inside the top border.
        emitSurface(
            graphics,
            new Rect(box.x() + 1f, box.y() + 1f, Math.max(0f, box.width() - 2f), 0.75f),
            catchlight,
            catchlight,
            0f,
            0,
            scissor
        );

        // Advance stratum so FreeType MiSans TextGlyphRenderState runs render strictly above the
        // smoked-glass tooltip backdrop without pipeline-batch z-ordering conflicts.
        graphics.nextStratum();
    }

    private static @Nullable List<StyledRun> splitRuns(FormattedCharSequence sequence) {
        List<StyledRun> runs = new ArrayList<>(4);
        StringBuilder buf = new StringBuilder();
        final boolean[] unsupported = {false};
        final int[] curColor = {DEFAULT_TEXT_COLOR};
        final Integer[] curShadow = {null};
        final FontRole[] curRole = {FontRole.UI_REGULAR};
        final boolean[] curUnderline = {false};
        final boolean[] curStrike = {false};
        final boolean[] hasRun = {false};

        sequence.accept((index, style, codePoint) -> {
            if (style.isObfuscated()) {
                unsupported[0] = true;
                return false;
            }
            FontDescription fontDesc = style.getFont();
            if (fontDesc != null && !FontDescription.DEFAULT.equals(fontDesc)) {
                unsupported[0] = true;
                return false;
            }
            TextColor tc = style.getColor();
            int color = tc != null ? (0xFF000000 | (tc.getValue() & 0x00FFFFFF)) : DEFAULT_TEXT_COLOR;
            Integer shadow = style.getShadowColor();
            FontRole role = style.isBold() ? FontRole.UI_BOLD : FontRole.UI_REGULAR;
            boolean underline = style.isUnderlined();
            boolean strike = style.isStrikethrough();

            if (hasRun[0]
                && (color != curColor[0]
                    || !Objects.equals(shadow, curShadow[0])
                    || role != curRole[0]
                    || underline != curUnderline[0]
                    || strike != curStrike[0])
            ) {
                if (!buf.isEmpty()) {
                    runs.add(new StyledRun(buf.toString(), curRole[0], curColor[0], curShadow[0], curUnderline[0], curStrike[0]));
                    buf.setLength(0);
                }
            }
            hasRun[0] = true;
            curColor[0] = color;
            curShadow[0] = shadow;
            curRole[0] = role;
            curUnderline[0] = underline;
            curStrike[0] = strike;
            buf.appendCodePoint(codePoint);
            return true;
        });

        if (unsupported[0]) {
            return null;
        }
        if (!buf.isEmpty()) {
            runs.add(new StyledRun(buf.toString(), curRole[0], curColor[0], curShadow[0], curUnderline[0], curStrike[0]));
        }
        return runs;
    }

    private static int resolveShadowColor(int argb, @Nullable Integer explicitShadow) {
        if (explicitShadow != null) {
            return explicitShadow;
        }
        int r = ((argb >>> 16) & 0xFF) >> 2;
        int g = ((argb >>> 8) & 0xFF) >> 2;
        int b = (argb & 0xFF) >> 2;
        return (0xCC << 24) | (r << 16) | (g << 8) | b;
    }

    private record StyledRun(
        String text,
        FontRole role,
        int color,
        @Nullable Integer shadowColor,
        boolean underlined,
        boolean strikethrough
    ) {}

    private static UiTheme resolveActiveTheme(@Nullable Minecraft mc) {
        if (mc != null && RodelScreenHost.isHighContrast(mc)) {
            return RodelThemes.HIGH_CONTRAST;
        }
        ThemeMode mode = RodelUiConfig.get().preferredThemeMode();
        return RodelThemes.of(mode != null ? mode : ThemeMode.DARK);
    }

    private static void emitSurface(
        GuiGraphicsExtractor graphics,
        Rect rect,
        int top,
        int bot,
        float borderW,
        int borderColor,
        @Nullable ScreenRectangle scissor
    ) {
        if (rect.isEmpty()) {
            return;
        }
        DrawCommand.Surface surface = new DrawCommand.Surface(
            rect,
            0f,
            top,
            bot,
            borderW,
            borderColor,
            BevelStyle.FLAT,
            0,
            0,
            0
        );
        SurfaceSdfRenderState state = SurfaceSdfRenderState.create(graphics.pose(), surface, scissor);
        if (state != null) {
            graphics.guiRenderState.addGuiElement(state);
        } else {
            graphics.fill(
                Math.round(rect.x()),
                Math.round(rect.y()),
                Math.round(rect.right()),
                Math.round(rect.bottom()),
                top
            );
        }
    }
}
