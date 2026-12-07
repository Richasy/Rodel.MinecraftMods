package io.github.richasy.rodel.ui.mc.ingame;

import com.mojang.serialization.DataResult;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.InGamePalette;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelOverhaulConfig;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.container.RodelContainerItemRenderer;
import io.github.richasy.rodel.ui.mc.container.RodelContainerTooltipRenderer;
import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.BundleContents;
import org.apache.commons.lang3.math.Fraction;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Architectural 0px socket &amp; FreeType MiSans renderer for {@code ClientBundleTooltip}, harmonizing
 * bundle previews with Rodel's smoked-glass tooltip frames across Dark, Light, and High-Contrast
 * themes.
 */
public final class RodelBundleTooltipRenderer {
    public static final int WIDTH_GUI = 96;
    private static final int SLOT_SIZE_GUI = 24;
    private static final int BAR_HEIGHT_GUI = 13;
    private static final int BAR_MARGIN_Y = 4;
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;
    private static final float DESC_FONT_SIZE = 13.0f;
    private static final float BAR_FONT_SIZE = 12.5f;
    private static final float SURPLUS_FONT_SIZE = 13.5f;
    private static final int DESC_LINE_HEIGHT_GUI = 10;

    private static final Component BUNDLE_FULL_TEXT = Component.translatable("item.minecraft.bundle.full");
    private static final Component BUNDLE_EMPTY_TEXT = Component.translatable("item.minecraft.bundle.empty");
    private static final Component BUNDLE_EMPTY_DESCRIPTION = Component.translatable("item.minecraft.bundle.empty.description");

    private RodelBundleTooltipRenderer() {}

    public static boolean shouldStyle() {
        return RodelOverhaulConfig.get().edgePolishEnabled()
            && RodelContainerTooltipRenderer.shouldStyleTooltip(null);
    }

    public static int getHeight(BundleContents contents, Font font) {
        if (contents.isEmpty()) {
            int descH = measureEmptyDescriptionHeight(font);
            return descH + BAR_HEIGHT_GUI + BAR_MARGIN_Y * 2;
        }
        int rows = gridSizeY(contents);
        return rows * SLOT_SIZE_GUI + BAR_HEIGHT_GUI + BAR_MARGIN_Y * 2;
    }

    public static void render(
        BundleContents contents,
        Font font,
        int x,
        int y,
        int width,
        int height,
        GuiGraphicsExtractor graphics
    ) {
        DataResult<Fraction> weightResult = contents.weight();
        if (weightResult.isError()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        UiTheme theme = resolveActiveTheme(mc);
        int contentX = x + Math.max(0, (width - WIDTH_GUI) / 2);

        if (contents.isEmpty()) {
            int descH = renderEmptyDescription(graphics, font, contentX, y, theme);
            renderProgressBar(graphics, font, contentX, y + descH + BAR_MARGIN_Y, Fraction.ZERO, theme);
            return;
        }

        Fraction weight = weightResult.getOrThrow();
        boolean hasMore = contents.size() > 12;
        int showLimit = Math.min(contents.size(), contents.getNumberOfItemsToShow());
        List<ItemStackTemplate> shown = contents.items().subList(0, showLimit);
        int rows = gridSizeY(contents);
        int rightX = contentX + WIDTH_GUI;
        int bottomY = y + rows * SLOT_SIZE_GUI;
        ScreenRectangle scissor = graphics.scissorStack.peek();

        int slotOrdinal = 1;
        for (int row = 1; row <= rows; row++) {
            for (int col = 1; col <= 4; col++) {
                int slotX = rightX - col * SLOT_SIZE_GUI;
                int slotY = bottomY - row * SLOT_SIZE_GUI;
                if (hasMore && col * row == 1) {
                    int hiddenCount = computeHiddenCount(contents, shown.size());
                    renderSurplusSlot(graphics, font, slotX, slotY, hiddenCount, theme, scissor);
                } else if (shown.size() >= slotOrdinal) {
                    int itemIndex = shown.size() - slotOrdinal;
                    boolean selected = itemIndex == contents.getSelectedItemIndex();
                    ItemStack stack = shown.get(itemIndex).create();
                    renderItemSlot(mc, graphics, slotX, slotY, stack, selected, slotOrdinal, theme, scissor);
                    slotOrdinal++;
                }
            }
        }

        renderSelectedItemTooltip(contents, font, graphics, x, y, width);
        renderProgressBar(graphics, font, contentX, y + rows * SLOT_SIZE_GUI + BAR_MARGIN_Y, weight, theme);
    }

    private static void renderItemSlot(
        @Nullable Minecraft mc,
        GuiGraphicsExtractor graphics,
        int slotX,
        int slotY,
        ItemStack stack,
        boolean selected,
        int seed,
        UiTheme theme,
        @Nullable ScreenRectangle scissor
    ) {
        InGamePalette ig = theme.inGame();
        Rect well = new Rect(slotX + 1f, slotY + 1f, SLOT_SIZE_GUI - 2f, SLOT_SIZE_GUI - 2f);
        int fill = selected ? ig.bundleSelectedFill() : ig.bundleSlotFill();
        int border = selected ? ig.bundleSelectedBorder() : ig.bundleSlotBorder();
        float borderW = selected ? (theme.isHighContrast() ? 2.0f : 1.5f) : 1.0f;
        emitSurface(graphics, well, fill, fill, borderW, border, scissor);

        if (selected) {
            Rect crown = new Rect(well.x(), well.y(), well.width(), 2.0f);
            emitSurface(graphics, crown, border, border, 0f, 0, scissor);
        }

        RodelContainerItemRenderer.renderNativeItemAt(graphics, stack, slotX + 4, slotY + 4, false, seed);
        if (mc != null) {
            RodelContainerItemRenderer.renderItemDecorations(
                mc,
                graphics,
                mc.player,
                stack,
                well,
                null,
                false,
                theme
            );
        }
    }

    private static void renderSurplusSlot(
        GuiGraphicsExtractor graphics,
        Font font,
        int slotX,
        int slotY,
        int hiddenCount,
        UiTheme theme,
        @Nullable ScreenRectangle scissor
    ) {
        InGamePalette ig = theme.inGame();
        Rect well = new Rect(slotX + 1f, slotY + 1f, SLOT_SIZE_GUI - 2f, SLOT_SIZE_GUI - 2f);
        emitSurface(graphics, well, ig.bundleSlotFill(), ig.bundleSlotFill(), 1.0f, ig.bundleSlotBorder(), scissor);

        String label = "+" + hiddenCount;
        int ink = theme.isHighContrast() ? theme.ink() : 0xFFF5F3EE;
        RodelFontEngine ft = RodelFontEngine.get();
        if (ft.isAvailable()) {
            float deviceScale = ft.currentDeviceScale(DESIGN_SCALE);
            float tw = ft.measureWidth(label, FontRole.UI_BOLD, SURPLUS_FONT_SIZE, deviceScale);
            float lh = ft.lineHeight(FontRole.UI_BOLD, SURPLUS_FONT_SIZE);
            float cx = (slotX + SLOT_SIZE_GUI * 0.5f) / DESIGN_SCALE;
            float cy = (slotY + SLOT_SIZE_GUI * 0.5f) / DESIGN_SCALE;
            graphics.pose().pushMatrix();
            graphics.pose().scale(DESIGN_SCALE);
            try {
                ft.emitText(graphics, label, cx - tw * 0.5f, cy - lh * 0.5f, SURPLUS_FONT_SIZE, FontRole.UI_BOLD, ink, deviceScale);
            } finally {
                graphics.pose().popMatrix();
            }
        } else {
            graphics.centeredText(font, label, slotX + 12, slotY + 8, ink);
        }
    }

    private static void renderSelectedItemTooltip(
        BundleContents contents,
        Font font,
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int width
    ) {
        ItemStackTemplate selected = contents.getSelectedItem();
        if (selected == null) {
            return;
        }
        ItemStack stack = selected.create();
        Component name = stack.getStyledHoverName();
        FormattedCharSequence visual = name.getVisualOrderText();
        int styledW = RodelContainerTooltipRenderer.measureStyledTooltipWidth(visual);
        int textW = styledW >= 0 ? styledW : font.width(visual);
        int centerX = x + width / 2 - 12;
        ClientTooltipComponent comp = ClientTooltipComponent.create(visual);
        Identifier customStyle = stack.get(DataComponents.TOOLTIP_STYLE);
        graphics.tooltip(
            font,
            List.of(comp),
            centerX - textW / 2,
            y - 15,
            DefaultTooltipPositioner.INSTANCE,
            customStyle,
            false
        );
    }

    private static void renderProgressBar(
        GuiGraphicsExtractor graphics,
        Font font,
        int barX,
        int barY,
        Fraction weight,
        UiTheme theme
    ) {
        InGamePalette ig = theme.inGame();
        ScreenRectangle scissor = graphics.scissorStack.peek();
        boolean full = weight.compareTo(Fraction.ONE) >= 0;
        boolean empty = weight.compareTo(Fraction.ZERO) == 0;

        Rect trackRect = new Rect(barX, barY, WIDTH_GUI, BAR_HEIGHT_GUI);
        emitSurface(
            graphics,
            trackRect,
            ig.bundleBarTrack(),
            ig.bundleBarTrack(),
            1.0f,
            theme.isHighContrast() ? theme.edge() : ig.bundleSlotBorder(),
            scissor
        );

        int fillW = Mth.clamp(Mth.mulAndTruncate(weight, WIDTH_GUI - 2), 0, WIDTH_GUI - 2);
        if (fillW > 0) {
            int fillCol = full ? ig.bundleBarFull() : ig.bundleBarFill();
            Rect fillRect = new Rect(barX + 1f, barY + 1f, fillW, BAR_HEIGHT_GUI - 2f);
            emitSurface(graphics, fillRect, fillCol, fillCol, 0f, 0, scissor);
        }

        Component labelComp = empty ? BUNDLE_EMPTY_TEXT : (full ? BUNDLE_FULL_TEXT : null);
        if (labelComp != null) {
            String label = labelComp.getString();
            int ink = full
                ? (theme.isHighContrast() ? 0xFF000000 : 0xFF111820)
                : (theme.isHighContrast() ? theme.ink() : 0xFFF0F1E6);
            RodelFontEngine ft = RodelFontEngine.get();
            if (ft.isAvailable()) {
                float deviceScale = ft.currentDeviceScale(DESIGN_SCALE);
                float tw = ft.measureWidth(label, FontRole.UI_SEMIBOLD, BAR_FONT_SIZE, deviceScale);
                float lh = ft.lineHeight(FontRole.UI_SEMIBOLD, BAR_FONT_SIZE);
                float cx = (barX + WIDTH_GUI * 0.5f) / DESIGN_SCALE;
                float cy = (barY + BAR_HEIGHT_GUI * 0.5f) / DESIGN_SCALE;
                graphics.pose().pushMatrix();
                graphics.pose().scale(DESIGN_SCALE);
                try {
                    ft.emitText(graphics, label, cx - tw * 0.5f, cy - lh * 0.5f, BAR_FONT_SIZE, FontRole.UI_SEMIBOLD, ink, deviceScale);
                } finally {
                    graphics.pose().popMatrix();
                }
            } else {
                graphics.centeredText(font, labelComp, barX + WIDTH_GUI / 2, barY + 3, ink);
            }
        }
    }

    private static int measureEmptyDescriptionHeight(Font font) {
        RodelFontEngine ft = RodelFontEngine.get();
        if (ft.isAvailable()) {
            List<String> lines = wrapEmptyDescription(ft);
            return Math.max(1, lines.size()) * DESC_LINE_HEIGHT_GUI;
        }
        return font.split(BUNDLE_EMPTY_DESCRIPTION, WIDTH_GUI).size() * 9;
    }

    private static int renderEmptyDescription(
        GuiGraphicsExtractor graphics,
        Font font,
        int x,
        int y,
        UiTheme theme
    ) {
        int ink = theme.isHighContrast() ? theme.muted() : 0xFFC8D3DC;
        RodelFontEngine ft = RodelFontEngine.get();
        if (ft.isAvailable()) {
            List<String> lines = wrapEmptyDescription(ft);
            float deviceScale = ft.currentDeviceScale(DESIGN_SCALE);
            float lineStepLogical = DESC_LINE_HEIGHT_GUI / DESIGN_SCALE;
            float baseX = x / DESIGN_SCALE;
            float baseY = y / DESIGN_SCALE;
            graphics.pose().pushMatrix();
            graphics.pose().scale(DESIGN_SCALE);
            try {
                for (int i = 0; i < lines.size(); i++) {
                    ft.emitText(
                        graphics,
                        lines.get(i),
                        baseX,
                        baseY + i * lineStepLogical,
                        DESC_FONT_SIZE,
                        FontRole.UI_REGULAR,
                        ink,
                        deviceScale
                    );
                }
            } finally {
                graphics.pose().popMatrix();
            }
            return Math.max(1, lines.size()) * DESC_LINE_HEIGHT_GUI;
        }
        graphics.textWithWordWrap(font, BUNDLE_EMPTY_DESCRIPTION, x, y, WIDTH_GUI, ink);
        return font.split(BUNDLE_EMPTY_DESCRIPTION, WIDTH_GUI).size() * 9;
    }

    private static List<String> wrapEmptyDescription(RodelFontEngine ft) {
        String raw = BUNDLE_EMPTY_DESCRIPTION.getString();
        float deviceScale = ft.currentDeviceScale(DESIGN_SCALE);
        float maxLogicalW = (WIDTH_GUI - 2f) / DESIGN_SCALE;
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        int i = 0;
        while (i < raw.length()) {
            char c = raw.charAt(i);
            if (c == '\n') {
                lines.add(current.toString());
                current.setLength(0);
                i++;
                continue;
            }
            if (Character.isWhitespace(c)) {
                if (!current.isEmpty()) {
                    String candidate = current + " ";
                    if (ft.measureWidth(candidate, FontRole.UI_REGULAR, DESC_FONT_SIZE, deviceScale) <= maxLogicalW) {
                        current.append(' ');
                    } else {
                        lines.add(current.toString().stripTrailing());
                        current.setLength(0);
                    }
                }
                i++;
                continue;
            }
            // Group ASCII word tokens so Latin words wrap cleanly on word boundaries, while CJK wraps per glyph.
            int end = i + 1;
            if (c < 0x2E80) {
                while (end < raw.length() && !Character.isWhitespace(raw.charAt(end)) && raw.charAt(end) < 0x2E80) {
                    end++;
                }
            }
            String token = raw.substring(i, end);
            String candidate = current + token;
            if (!current.isEmpty() && ft.measureWidth(candidate, FontRole.UI_REGULAR, DESC_FONT_SIZE, deviceScale) > maxLogicalW) {
                lines.add(current.toString().stripTrailing());
                current.setLength(0);
            }
            current.append(token);
            i = end;
        }
        if (!current.isEmpty() || lines.isEmpty()) {
            lines.add(current.toString().stripTrailing());
        }
        return lines;
    }

    private static int gridSizeY(BundleContents contents) {
        int slots = Math.min(12, contents.size());
        return Mth.positiveCeilDiv(slots, 4);
    }

    private static int computeHiddenCount(BundleContents contents, int shownCount) {
        int sum = 0;
        List<ItemStackTemplate> all = contents.items();
        for (int i = shownCount; i < all.size(); i++) {
            sum += all.get(i).count();
        }
        return sum;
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
