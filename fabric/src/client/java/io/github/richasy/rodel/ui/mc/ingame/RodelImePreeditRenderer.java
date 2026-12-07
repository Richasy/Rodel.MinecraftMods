package io.github.richasy.rodel.ui.mc.ingame;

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
import io.github.richasy.rodel.ui.mc.render.ShadowSdfRenderState;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.TextCursorUtils;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Architectural 0px smoked-glass and FreeType 2 MiSans renderer for Minecraft's cross-mod
 * {@code IMEPreeditOverlay} (used exclusively by vanilla and third-party mod {@code EditBox} /
 * {@code MultiLineEditBox} widgets; never affects Rodel's own inline {@code TextInput} /
 * {@code TextArea} preedit rendering).
 */
public final class RodelImePreeditRenderer {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;
    private static final float FONT_SIZE_LOGICAL = 15.0f;
    private static final int SEPARATION_FROM_INPUT = 4;
    private static final int PAD_X_GUI = 6;
    private static final int PAD_Y_GUI = 4;
    private static final int TEXT_BOX_HEIGHT_GUI = 11;

    private RodelImePreeditRenderer() {}

    public static boolean shouldStyle() {
        return RodelOverhaulConfig.get().edgePolishEnabled();
    }

    public static void render(
        GuiGraphicsExtractor graphics,
        Font fallbackFont,
        @Nullable PreeditEvent event,
        Component fallbackText,
        int inputLeft,
        int inputTop,
        int inputHeight,
        long initTimeMs,
        int fallbackCaretPx
    ) {
        Minecraft mc = Minecraft.getInstance();
        UiTheme theme = resolveActiveTheme(mc);
        RodelFontEngine ft = RodelFontEngine.get();
        boolean useFreeType = ft.isAvailable();

        String fullText = event != null && event.fullText() != null
            ? event.fullText()
            : fallbackText.getString();
        if (fullText.isEmpty()) {
            return;
        }

        float deviceScale = useFreeType ? ft.currentDeviceScale(DESIGN_SCALE) : 1f;
        int textWidthGui = useFreeType
            ? (int) Math.ceil(ft.measureWidth(fullText, FontRole.UI_REGULAR, FONT_SIZE_LOGICAL, deviceScale) * DESIGN_SCALE)
            : fallbackFont.width(fallbackText);
        textWidthGui = Math.max(8, textWidthGui);

        int boxW = textWidthGui + PAD_X_GUI * 2;
        int boxH = TEXT_BOX_HEIGHT_GUI + PAD_Y_GUI * 2;

        int left = inputLeft;
        int right = left + boxW;
        if (right > graphics.guiWidth() - 4) {
            left = Math.max(4, graphics.guiWidth() - 4 - boxW);
            right = left + boxW;
        }
        int top = inputTop + inputHeight + SEPARATION_FROM_INPUT;
        int bottom = top + boxH;
        if (bottom > graphics.guiHeight() - 4) {
            top = Math.max(4, inputTop - SEPARATION_FROM_INPUT - boxH);
            bottom = top + boxH;
        }

        int textLeft = left + PAD_X_GUI;
        int textTop = top + PAD_Y_GUI;

        if (mc != null && mc.textInputManager() != null) {
            mc.textInputManager().setTextInputArea(left, top, right, bottom);
        }

        Rect frame = new Rect(left, top, boxW, boxH);
        ScreenRectangle scissor = graphics.scissorStack.peek();

        if (theme.isHighContrast()) {
            emitSurface(graphics, frame, theme.surface(), theme.surface(), 1.5f, theme.focus(), scissor);
        } else {
            int fillTop = theme.isLight()
                ? ColorUtil.withAlpha(theme.surfaceTopSheen(), 0.96f)
                : theme.semantics().tooltipTop();
            int fillBot = theme.isLight()
                ? ColorUtil.withAlpha(theme.surfaceBottomSheen(), 0.98f)
                : theme.semantics().tooltipBottom();
            int border = theme.isLight()
                ? ColorUtil.withAlpha(theme.primary(), 0.52f)
                : ColorUtil.withAlpha(theme.editorialCta().fillTop(), 0.44f);
            int catchlight = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.55f : 0.24f);
            int shadowColor = ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.30f : 0.65f);

            DrawCommand.Shadow shadow = new DrawCommand.Shadow(frame, 0f, 8f, 0f, 0f, 2f, shadowColor, false, true);
            ShadowSdfRenderState shadowState = ShadowSdfRenderState.create(graphics.pose(), shadow, scissor);
            if (shadowState != null) {
                graphics.guiRenderState.addGuiElement(shadowState);
            }
            emitSurface(graphics, frame, fillTop, fillBot, 1.0f, border, scissor);
            emitSurface(
                graphics,
                new Rect(frame.x() + 1f, frame.y() + 1f, Math.max(0f, frame.width() - 2f), 0.75f),
                catchlight,
                catchlight,
                0f,
                0,
                scissor
            );
        }

        graphics.nextStratum();

        int ink = theme.ink();
        int accent = theme.isHighContrast() ? theme.focus() : theme.primary();
        int mutedUnderline = theme.isHighContrast()
            ? theme.edge()
            : ColorUtil.withAlpha(theme.muted(), 0.65f);

        if (useFreeType) {
            float lineH = ft.lineHeight(FontRole.UI_REGULAR, FONT_SIZE_LOGICAL);
            float baseXLogical = textLeft / DESIGN_SCALE;
            float baseYLogical = textTop / DESIGN_SCALE + (TEXT_BOX_HEIGHT_GUI / DESIGN_SCALE - lineH) * 0.5f;

            graphics.pose().pushMatrix();
            graphics.pose().scale(DESIGN_SCALE);
            try {
                List<String> blocks = event != null ? event.blocks() : null;
                int focusedIdx = event != null ? event.focusedBlock() : -1;
                if (blocks != null && !blocks.isEmpty()) {
                    float cursorX = baseXLogical;
                    for (int i = 0; i < blocks.size(); i++) {
                        String seg = blocks.get(i);
                        if (seg == null || seg.isEmpty()) {
                            continue;
                        }
                        boolean focused = i == focusedIdx;
                        FontRole role = focused ? FontRole.UI_SEMIBOLD : FontRole.UI_REGULAR;
                        float segW = ft.measureWidth(seg, role, FONT_SIZE_LOGICAL, deviceScale);
                        ft.emitText(graphics, seg, cursorX, baseYLogical, FONT_SIZE_LOGICAL, role, ink, deviceScale);
                        float ulY = baseYLogical + lineH - 1.5f;
                        emitSurface(
                            graphics,
                            new Rect(cursorX, ulY, Math.max(1f, segW), focused ? 2.0f : 1.0f),
                            focused ? accent : mutedUnderline,
                            focused ? accent : mutedUnderline,
                            0f,
                            0,
                            scissor
                        );
                        cursorX += segW;
                    }
                } else {
                    ft.emitText(graphics, fullText, baseXLogical, baseYLogical, FONT_SIZE_LOGICAL, FontRole.UI_REGULAR, ink, deviceScale);
                    float segW = ft.measureWidth(fullText, FontRole.UI_REGULAR, FONT_SIZE_LOGICAL, deviceScale);
                    emitSurface(
                        graphics,
                        new Rect(baseXLogical, baseYLogical + lineH - 1.5f, Math.max(1f, segW), 1.5f),
                        accent,
                        accent,
                        0f,
                        0,
                        scissor
                    );
                }

                if (TextCursorUtils.isCursorVisible(Util.getMillis() - initTimeMs)) {
                    int caretIndex = event != null
                        ? Math.max(0, Math.min(event.caretPosition(), fullText.length()))
                        : fullText.length();
                    float caretOffsetLogical = ft.measureWidth(
                        fullText.substring(0, caretIndex),
                        FontRole.UI_REGULAR,
                        FONT_SIZE_LOGICAL,
                        deviceScale
                    );
                    emitSurface(
                        graphics,
                        new Rect(baseXLogical + caretOffsetLogical, baseYLogical, 1.5f, lineH),
                        accent,
                        accent,
                        0f,
                        0,
                        scissor
                    );
                }
            } finally {
                graphics.pose().popMatrix();
            }
        } else {
            graphics.text(fallbackFont, fallbackText, textLeft, textTop + 1, ink, false);
            if (TextCursorUtils.isCursorVisible(Util.getMillis() - initTimeMs)) {
                TextCursorUtils.extractInsertCursor(graphics, textLeft + fallbackCaretPx, textTop + 1, accent, 10);
            }
        }
    }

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
