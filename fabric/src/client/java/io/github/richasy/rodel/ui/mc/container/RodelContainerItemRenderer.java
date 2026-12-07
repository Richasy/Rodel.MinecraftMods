package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Shared container item renderer inheriting the exact confirmed HUD Hotbar craft: native 3D
 * {@link ItemStack} rendering, crisp 0px durability bars, smooth vertical cooldown wipes, and
 * FreeType MiSans Bold stack counts framed by a closed 8-direction solid ink outline, centered
 * cleanly inside arbitrary spacious Spatial Field Studio slot wells.
 */
public final class RodelContainerItemRenderer {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;
    private static final float COUNT_FONT_SIZE = 13.5f;
    private static final int[][] COUNT_OUTLINE_DIRS = {
        {-1, -1}, {1, -1}, {-1, 1}, {1, 1},
        {-1, 0}, {1, 0}, {0, -1}, {0, 1}
    };

    private RodelContainerItemRenderer() {}

    public static int centeredItemX(Rect slotRectGui) {
        return Math.round(slotRectGui.x() + (slotRectGui.width() - 16f) * 0.5f);
    }

    public static int centeredItemY(Rect slotRectGui) {
        return Math.round(slotRectGui.y() + (slotRectGui.height() - 16f) * 0.5f);
    }

    /**
     * Renders a slot's empty placeholder icon (vanilla armor/shield icons and any third-party mod
     * custom {@code Slot.getNoItemIcon()}) centered inside {@code slotRectGui} and tinted cleanly
     * to harmonize with the active theme.
     */
    public static void renderEmptySlotIcon(
        GuiGraphicsExtractor graphics,
        Identifier sprite,
        Rect slotRectGui,
        UiTheme theme
    ) {
        if (slotRectGui.isEmpty()) {
            return;
        }
        int tint = theme.isHighContrast()
            ? theme.ink()
            : ColorUtil.withAlpha(theme.muted(), theme.isLight() ? 0.62f : 0.56f);
        graphics.blitSprite(
            RenderPipelines.GUI_TEXTURED,
            sprite,
            centeredItemX(slotRectGui),
            centeredItemY(slotRectGui),
            16,
            16,
            tint
        );
    }

    /**
     * Renders the native 3D Minecraft {@link ItemStack} centered at 1.0x crispness inside
     * {@code slotRectGui}.
     */
    public static void renderNativeItem(
        GuiGraphicsExtractor graphics,
        ItemStack stack,
        Rect slotRectGui,
        boolean fakeItem,
        int seed
    ) {
        if (stack.isEmpty() || slotRectGui.isEmpty()) {
            return;
        }
        renderNativeItemAt(graphics, stack, centeredItemX(slotRectGui), centeredItemY(slotRectGui), fakeItem, seed);
    }

    /**
     * Renders the native 3D Minecraft {@link ItemStack} at exact GUI pixel coordinates.
     */
    public static void renderNativeItemAt(
        GuiGraphicsExtractor graphics,
        ItemStack stack,
        int xGui,
        int yGui,
        boolean fakeItem,
        int seed
    ) {
        if (stack.isEmpty()) {
            return;
        }
        if (fakeItem) {
            graphics.fakeItem(stack, xGui, yGui, seed);
        } else {
            graphics.item(stack, xGui, yGui, seed);
        }
    }

    /**
     * Emits a sharp 0px tinted well wash behind a ghost recipe ingredient or output preview.
     */
    public static void renderSpatialGhostTint(
        GuiGraphicsExtractor graphics,
        Rect slotRectGui,
        boolean isResultSlot,
        UiTheme theme
    ) {
        if (slotRectGui.isEmpty()) {
            return;
        }
        ScreenRectangle scissor = graphics.scissorStack.peek();
        Rect inner = new Rect(
            slotRectGui.x() + 1f,
            slotRectGui.y() + 1f,
            Math.max(0f, slotRectGui.width() - 2f),
            Math.max(0f, slotRectGui.height() - 2f)
        );
        int base = theme.isHighContrast()
            ? theme.focus()
            : (isResultSlot ? theme.primary() : theme.semantics().warning());
        int fill = ColorUtil.withAlpha(base, theme.isHighContrast() ? 0.28f : 0.24f);
        emitFlatRect(graphics, inner, fill, scissor);
    }

    /**
     * Emits a subtle translucent blueprint veil over a Stratum 3 ghost recipe item so ghost items
     * remain unmistakably distinct from real placed stacks.
     */
    public static void renderSpatialGhostVeil(
        GuiGraphicsExtractor graphics,
        Rect slotRectGui,
        UiTheme theme
    ) {
        if (slotRectGui.isEmpty()) {
            return;
        }
        ScreenRectangle scissor = graphics.scissorStack.peek();
        Rect itemBox = new Rect(centeredItemX(slotRectGui), centeredItemY(slotRectGui), 16f, 16f);
        int veil = ColorUtil.withAlpha(theme.surface(), theme.isHighContrast() ? 0.30f : (theme.isLight() ? 0.34f : 0.38f));
        emitFlatRect(graphics, itemBox, veil, scissor);
    }

    /**
     * Renders crisp Stratum 4 over-item decorations (cooldown wipe, 0px architectural durability
     * bar, and FreeType MiSans Bold 8-direction outlined stack count) cleanly anchored inside
     * {@code slotRectGui}.
     */
    public static void renderItemDecorations(
        Minecraft mc,
        GuiGraphicsExtractor graphics,
        @Nullable Player player,
        ItemStack stack,
        Rect slotRectGui,
        @Nullable String countOverride,
        boolean warningCount,
        UiTheme theme
    ) {
        if (slotRectGui.isEmpty() || (stack.isEmpty() && (countOverride == null || countOverride.isEmpty()))) {
            return;
        }
        ScreenRectangle scissor = graphics.scissorStack.peek();
        boolean spaciousWell = slotRectGui.width() > 17.5f && slotRectGui.height() > 17.5f;

        // 1. Smooth vertical item cooldown wipe.
        if (player != null && !stack.isEmpty()) {
            float cooldown = player.getCooldowns().getCooldownPercent(stack, 0f);
            if (cooldown > 0.002f) {
                float pad = spaciousWell ? 1f : 0f;
                float innerW = Math.max(0f, slotRectGui.width() - pad * 2f);
                float innerH = Math.max(0f, slotRectGui.height() - pad * 2f);
                float wipeH = innerH * Math.min(1f, cooldown);
                Rect wipeRect = new Rect(
                    slotRectGui.x() + pad,
                    slotRectGui.bottom() - pad - wipeH,
                    innerW,
                    wipeH
                );
                int veil = theme.isHighContrast()
                    ? ColorUtil.withAlpha(theme.focus(), 0.62f)
                    : ColorUtil.withAlpha(theme.primary(), 0.52f);
                emitFlatRect(graphics, wipeRect, veil, scissor);
            }
        }

        // 2. Sharp 0px architectural durability bar with solid ink contour.
        boolean showBar = !stack.isEmpty() && stack.isBarVisible();
        if (showBar) {
            float barW = spaciousWell
                ? Math.min(18.0f, Math.max(11.0f, slotRectGui.width() - 4.0f))
                : 13.0f;
            float barH = 1.5f;
            float barX = slotRectGui.x() + (slotRectGui.width() - barW) * 0.5f;
            float barY = spaciousWell
                ? (slotRectGui.bottom() - 3.25f)
                : (slotRectGui.y() + 13.5f);
            int trackColor = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(theme.isLight() ? theme.ink() : theme.hud().textShadow(), 0.88f);
            emitFlatRect(graphics, new Rect(barX - 0.5f, barY - 0.5f, barW + 1.0f, barH + 1.0f), trackColor, scissor);
            float frac = Math.max(0f, Math.min(1f, stack.getBarWidth() / 13f));
            if (frac > 0f) {
                int barColor = 0xFF000000 | (stack.getBarColor() & 0x00FFFFFF);
                emitFlatRect(graphics, new Rect(barX, barY, Math.max(1f, barW * frac), barH), barColor, scissor);
            }
        }

        // 3. Crisp FreeType MiSans Bold stack count with closed 8-direction solid ink halo.
        String rawCount = countOverride != null
            ? stripLegacyColorCodes(countOverride)
            : (stack.getCount() > 1 ? Integer.toString(stack.getCount()) : null);
        if (rawCount == null || rawCount.isEmpty()) {
            return;
        }

        int ink = warningCount
            ? theme.semantics().warning()
            : (theme.isHighContrast() ? theme.ink() : 0xFFFFFFFF);
        int outline = theme.isHighContrast()
            ? theme.surface()
            : (theme.isLight() ? theme.ink() : (0xFF000000 | (theme.hud().textShadow() & 0x00FFFFFF)));

        RodelFontEngine ft = RodelFontEngine.get();
        if (ft.isAvailable()) {
            float deviceScale = ft.currentDeviceScale(DESIGN_SCALE);
            float textW = ft.measureWidth(rawCount, FontRole.UI_BOLD, COUNT_FONT_SIZE, deviceScale);
            float lineH = ft.lineHeight(FontRole.UI_BOLD, COUNT_FONT_SIZE);
            float logicalRight = slotRectGui.right() / DESIGN_SCALE;
            float logicalBottom = slotRectGui.bottom() / DESIGN_SCALE;
            float padRight = spaciousWell ? 3.5f : 1.5f;
            float padBottom = spaciousWell
                ? (showBar ? 7.5f : 2.5f)
                : (showBar ? 4.0f : 0.5f);
            float drawX = Math.round(logicalRight - textW - padRight);
            float drawY = Math.round(logicalBottom - lineH - padBottom);

            graphics.pose().pushMatrix();
            graphics.pose().scale(DESIGN_SCALE);
            float safeScale = Math.max(0.5f, deviceScale);
            int outlinePhysPx = Math.max(1, (int) Math.floor(safeScale + 0.25f));
            float d = outlinePhysPx / safeScale;
            for (int[] dir : COUNT_OUTLINE_DIRS) {
                ft.emitText(
                    graphics,
                    rawCount,
                    drawX + dir[0] * d,
                    drawY + dir[1] * d,
                    COUNT_FONT_SIZE,
                    FontRole.UI_BOLD,
                    outline,
                    deviceScale
                );
            }
            ft.emitText(graphics, rawCount, drawX, drawY, COUNT_FONT_SIZE, FontRole.UI_BOLD, ink, deviceScale);
            graphics.pose().popMatrix();
        } else {
            int textX = Math.round(slotRectGui.right() - mc.font.width(rawCount) - (spaciousWell ? 2f : 0f));
            int textY = Math.round(slotRectGui.bottom() - mc.font.lineHeight - (showBar ? 4f : (spaciousWell ? 1f : 0f)));
            graphics.text(mc.font, rawCount, textX, textY, ink, true);
        }
    }

    public static String stripLegacyColorCodes(String input) {
        if (input.indexOf('§') < 0) {
            return input;
        }
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == '§' && i + 1 < input.length()) {
                i++;
                continue;
            }
            sb.append(c);
        }
        return sb.toString();
    }

    private static void emitFlatRect(
        GuiGraphicsExtractor graphics,
        Rect rect,
        int argb,
        @Nullable ScreenRectangle scissor
    ) {
        if (rect.isEmpty() || ((argb >>> 24) & 0xFF) == 0) {
            return;
        }
        DrawCommand.Surface surface = new DrawCommand.Surface(
            rect,
            0f,
            argb,
            argb,
            0f,
            0,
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
                argb
            );
        }
    }
}
