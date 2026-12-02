package io.github.richasy.hearthharvest.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Shared artisan leather, burnished brass, and warm vellum parchment UI primitives
 * ensuring cohesive visual language across every Hearth &amp; Harvest screen.
 */
public final class HearthGuiTheme {
    public static final int TITLE_INK = 0xFF3A200C;
    public static final int LABEL_INK = 0xFF5A391D;
    public static final int SUBTITLE_INK = 0xFF6B421D;
    public static final int MUTED_INK = 0xFF785C3F;
    public static final int IVORY_TEXT = 0xFFFFF6E3;

    public static final int LEATHER_OUTER = 0xFF381F0E;
    public static final int LEATHER_BG = 0xFF6B4121;
    public static final int LEATHER_HOVER = 0xFF84522C;
    public static final int BRASS_RIM = 0xFFC48E3F;
    public static final int BRASS_HOVER = 0xFFF0C66B;

    private HearthGuiTheme() {}

    /** Renders container title and player inventory title in warm walnut ink (no shadow). */
    public static void drawContainerLabels(
        GuiGraphicsExtractor graphics,
        Font font,
        Component title,
        int titleX,
        int titleY,
        Component inventoryTitle,
        int invX,
        int invY
    ) {
        graphics.text(font, title, titleX, titleY, TITLE_INK, false);
        graphics.text(font, inventoryTitle, invX, invY, LABEL_INK, false);
    }

    /** Renders a handcrafted saddle-leather button with burnished brass inner rim. */
    public static void drawLeatherButton(
        GuiGraphicsExtractor graphics,
        Font font,
        int x,
        int y,
        int w,
        int h,
        Component label,
        boolean enabled,
        boolean hovered
    ) {
        int bg = !enabled ? 0xFFCBB899 : (hovered ? LEATHER_HOVER : LEATHER_BG);
        int outer = !enabled ? 0xFF9C8260 : LEATHER_OUTER;
        int inner = !enabled ? 0xFFE2D3B8 : (hovered ? BRASS_HOVER : BRASS_RIM);
        int textColor = enabled ? IVORY_TEXT : 0xFF8C7354;
        graphics.fill(x, y, x + w, y + h, bg);
        graphics.outline(x, y, w, h, outer);
        if (w >= 6 && h >= 6) {
            graphics.outline(x + 1, y + 1, w - 2, h - 2, inner);
        }
        if (enabled && h >= 10) {
            graphics.fill(x + 2, y + h - 3, x + w - 2, y + h - 2, 0x44241207);
        }
        graphics.text(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, textColor, false);
    }

    /** Renders the 16x16 warm leather-and-brass slot lock toggle button shared by kitchen workstations. */
    public static void drawLockToggleButton(
        GuiGraphicsExtractor graphics,
        int bx,
        int by,
        int size,
        boolean lockEditMode,
        boolean hasAnyLocked,
        boolean hovered
    ) {
        int bg = lockEditMode
            ? (hovered ? 0xFFE6AB45 : 0xFFD4922B)
            : (hasAnyLocked
                ? (hovered ? 0xFF84522C : LEATHER_BG)
                : (hovered ? 0xFFB08452 : 0xFF936A42));
        int outer = LEATHER_OUTER;
        int inner = hovered ? 0xFFFFEA9E : (lockEditMode ? 0xFFFFDC7A : (hasAnyLocked ? BRASS_RIM : 0xFFC29E6E));
        graphics.fill(bx, by, bx + size, by + size, bg);
        graphics.outline(bx, by, size, size, outer);
        graphics.outline(bx + 1, by + 1, size - 2, size - 2, inner);

        int iconColor = lockEditMode ? 0xFF2B1608 : IVORY_TEXT;
        graphics.fill(bx + 6, by + 3, bx + 10, by + 4, iconColor);
        graphics.fill(bx + 5, by + 4, bx + 6, by + 7, iconColor);
        graphics.fill(bx + 10, by + 4, bx + 11, by + 7, iconColor);
        graphics.fill(bx + 4, by + 7, bx + 12, by + 13, iconColor);
        graphics.fill(bx + 7, by + 9, bx + 9, by + 11, bg);
    }

    /** Renders a cohesive warm-parchment locked slot overlay with optional ghost filter item. */
    public static void drawLockedSlotOverlay(
        GuiGraphicsExtractor graphics,
        int sx,
        int sy,
        ItemStack filter,
        boolean empty
    ) {
        graphics.fill(sx, sy, sx + 16, sy + 16, filter.isEmpty() ? 0x555A2918 : 0x44D99A36);
        if (empty && !filter.isEmpty()) {
            graphics.fakeItem(filter, sx, sy);
            graphics.fill(sx, sy, sx + 16, sy + 16, 0x554E3620);
        } else if (empty) {
            graphics.fill(sx + 4, sy + 7, sx + 12, sy + 9, 0xD8B84A32);
        }
        graphics.outline(sx - 1, sy - 1, 18, 18, filter.isEmpty() ? 0xD8B84A32 : 0xEECC8F2E);
        graphics.fill(sx + 12, sy + 1, sx + 15, sy + 4, filter.isEmpty() ? 0xFFE06D53 : 0xFFFFD166);
    }

    /** Renders a crisp 3-tone beveled horizontal progress fill inside a recessed walnut-brass trough. */
    public static void drawBeveledBarFill(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int w,
        int h,
        int topColor,
        int midColor,
        int botColor
    ) {
        if (w <= 0 || h <= 0) {
            return;
        }
        if (h <= 2) {
            graphics.fill(x, y, x + w, y + h, midColor);
            return;
        }
        graphics.fill(x, y, x + w, y + 1, topColor);
        graphics.fill(x, y + 1, x + w, y + h - 1, midColor);
        graphics.fill(x, y + h - 1, x + w, y + h, botColor);
    }

    /** Renders a crisp coastal-teal (active) or warm-terracotta (inactive) beveled status pill. */
    public static void drawWaterStatusPill(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int w,
        int h,
        boolean active
    ) {
        int top = active ? 0xFF67D4E6 : 0xFFE38B64;
        int mid = active ? 0xFF2E94B2 : 0xFFB85432;
        int bot = active ? 0xFF1F6B85 : 0xFF87391E;
        drawBeveledBarFill(graphics, x, y, w, h, top, mid, bot);
        int cx = x + w / 2;
        int cy = y + h / 2;
        if (active) {
            graphics.fill(cx - 5, cy - 1, cx - 2, cy, 0xBBDCF8FF);
            graphics.fill(cx - 1, cy, cx + 2, cy + 1, 0xBBDCF8FF);
            graphics.fill(cx + 3, cy - 1, cx + 6, cy, 0xBBDCF8FF);
        } else {
            graphics.fill(cx - 3, cy - 1, cx + 4, cy + 1, 0xBBFFE4D6);
        }
    }
}

