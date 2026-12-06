package io.github.richasy.rodel.ui.mc.hud;

import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.api.PublishedHudFrame;
import io.github.richasy.rodel.ui.mc.api.RodelHudHost;
import io.github.richasy.rodel.ui.mc.font.RodelFontEngine;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Renders Stratum 3 native 3D {@link ItemStack}s and Stratum 4 crisp over-item decorations
 * (FreeType MiSans stack counts, {@code 0px} architectural durability bars, and smooth vertical
 * cooldown wipes) aligned strictly to atomic {@link PublishedHudFrame} anchor rectangles.
 */
public final class HudHotbarItemOverlay {
    private static final float DESIGN_SCALE = RodelHudHost.DESIGN_SCALE;
    // Matches HudHotbarNodes.ACTIVE_LIFT_Y so the active slot item gently rises inside its elevated 3D block.
    private static final float ACTIVE_ITEM_LIFT_GUI_PX = 2.25f * DESIGN_SCALE;
    // Matches HudHotbarNodes elevated active inner window (42x40.5 logical px) so durability bars,
    // cooldown wipes, and stack counts stay cleanly framed inside the sculpted bezel wall.
    private static final float ACTIVE_DECO_INSET_X_GUI_PX = 1.0f * DESIGN_SCALE;
    private static final float ACTIVE_DECO_TOP_SHIFT_GUI_PX = -0.5f * DESIGN_SCALE;
    private static final float ACTIVE_DECO_HEIGHT_GUI_PX = 40.5f * DESIGN_SCALE;
    private static final float COUNT_FONT_SIZE = 11.5f;
    private static final int COUNT_INK = 0xFFF7F5EE;
    private static final int COUNT_SHADOW = 0xE605080E;
    private static final int COUNT_INK_HC = 0xFFFFFFFF;
    private static final int COUNT_SHADOW_HC = 0xFF000000;
    private static final int DURABILITY_TRACK = 0xD8060A10;
    private static final int COOLDOWN_VEIL_DARK = 0x88E6E0D4;
    private static final int COOLDOWN_VEIL_LIGHT = 0x8822303F;
    private static final int COOLDOWN_VEIL_HC = 0xAAFFFF00;

    private HudHotbarItemOverlay() {}

    public static void render(
        Minecraft mc,
        GuiGraphicsExtractor graphics,
        PublishedHudFrame frame,
        Player player,
        float partialTick,
        ThemeMode themeMode,
        String hotbarAnchorPrefix,
        String offhandAnchorId
    ) {
        if (mc == null || graphics == null || frame == null || player == null) {
            return;
        }
        Inventory inventory = player.getInventory();
        ItemStack offhand = player.getOffhandItem();
        int selectedSlot = inventory.getSelectedSlot();
        boolean liftActive = themeMode != ThemeMode.HIGH_CONTRAST;

        // Stratum 3: Native 3D Minecraft ItemStacks with authentic pickup pop squash/stretch.
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            Rect anchor = frame.anchor(hotbarAnchorPrefix + slot);
            if (anchor == null || anchor.isEmpty()) {
                continue;
            }
            Rect slotRect = (liftActive && slot == selectedSlot) ? shiftY(anchor, -ACTIVE_ITEM_LIFT_GUI_PX) : anchor;
            drawNativeItem(graphics, player, stack, slotRect, partialTick, slot + 1);
        }
        if (!offhand.isEmpty()) {
            Rect offhandAnchor = frame.anchor(offhandAnchorId);
            if (offhandAnchor != null && !offhandAnchor.isEmpty()) {
                drawNativeItem(graphics, player, offhand, offhandAnchor, partialTick, 10);
            }
        }

        // Stratum 4: Crisp over-item decorations (cooldown wipe, 0px durability bar, MiSans stack count).
        graphics.nextStratum();
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            Rect anchor = frame.anchor(hotbarAnchorPrefix + slot);
            if (anchor == null || anchor.isEmpty()) {
                continue;
            }
            boolean active = liftActive && slot == selectedSlot;
            Rect decoRect = active ? activeDecorationRect(anchor) : anchor;
            drawItemDecorations(mc, graphics, player, stack, decoRect, partialTick, themeMode);
        }
        if (!offhand.isEmpty()) {
            Rect offhandAnchor = frame.anchor(offhandAnchorId);
            if (offhandAnchor != null && !offhandAnchor.isEmpty()) {
                drawItemDecorations(mc, graphics, player, offhand, offhandAnchor, partialTick, themeMode);
            }
        }
    }

    private static void drawNativeItem(
        GuiGraphicsExtractor graphics,
        Player player,
        ItemStack stack,
        Rect anchor,
        float partialTick,
        int seed
    ) {
        int itemX = Math.round(anchor.x() + (anchor.width() - 16f) * 0.5f);
        int itemY = Math.round(anchor.y() + (anchor.height() - 16f) * 0.5f);
        float pop = stack.getPopTime() - partialTick;
        if (pop > 0f) {
            float scale = 1f + pop / 5f;
            float cx = itemX + 8f;
            float cy = itemY + 12f;
            graphics.pose().pushMatrix();
            graphics.pose().translate(cx, cy);
            graphics.pose().scale(1f / scale, (scale + 1f) * 0.5f);
            graphics.pose().translate(-cx, -cy);
            graphics.item(player, stack, itemX, itemY, seed);
            graphics.pose().popMatrix();
        } else {
            graphics.item(player, stack, itemX, itemY, seed);
        }
    }

    private static void drawItemDecorations(
        Minecraft mc,
        GuiGraphicsExtractor graphics,
        Player player,
        ItemStack stack,
        Rect anchor,
        float partialTick,
        ThemeMode themeMode
    ) {
        ScreenRectangle scissor = graphics.scissorStack.peek();

        // 1. Smooth vertical item cooldown wipe.
        float cooldown = player.getCooldowns().getCooldownPercent(stack, partialTick);
        if (cooldown > 0.002f) {
            float inset = 1f;
            float innerH = Math.max(0f, anchor.height() - inset * 2f);
            float wipeH = innerH * Math.min(1f, cooldown);
            Rect wipeRect = new Rect(
                anchor.x() + inset,
                anchor.bottom() - inset - wipeH,
                Math.max(0f, anchor.width() - inset * 2f),
                wipeH
            );
            int veil = switch (themeMode) {
                case HIGH_CONTRAST -> COOLDOWN_VEIL_HC;
                case LIGHT -> COOLDOWN_VEIL_LIGHT;
                default -> COOLDOWN_VEIL_DARK;
            };
            emitFlatRect(graphics, wipeRect, veil, scissor);
        }

        // 2. Sharp 0px architectural durability bar with bold ink outline.
        if (stack.isBarVisible()) {
            float barPadX = 2.5f;
            float barW = Math.max(2f, anchor.width() - barPadX * 2f);
            float barH = 2.0f;
            float barX = anchor.x() + barPadX;
            float barY = anchor.bottom() - 3.5f;
            emitFlatRect(graphics, new Rect(barX - 0.75f, barY - 0.75f, barW + 1.5f, barH + 1.5f), DURABILITY_TRACK, scissor);
            float frac = Math.max(0f, Math.min(1f, stack.getBarWidth() / 13f));
            if (frac > 0f) {
                int barColor = 0xFF000000 | (stack.getBarColor() & 0x00FFFFFF);
                emitFlatRect(graphics, new Rect(barX, barY, Math.max(1f, barW * frac), barH), barColor, scissor);
            }
        }

        // 3. Crisp device-pixel FreeType MiSans stack count with bold ink contour halo.
        if (stack.getCount() > 1) {
            String countText = Integer.toString(stack.getCount());
            boolean hc = themeMode == ThemeMode.HIGH_CONTRAST;
            int ink = hc ? COUNT_INK_HC : COUNT_INK;
            int shadow = hc ? COUNT_SHADOW_HC : COUNT_SHADOW;

            RodelFontEngine ft = RodelFontEngine.get();
            if (ft.isAvailable()) {
                float deviceScale = ft.currentDeviceScale(DESIGN_SCALE);
                float textW = ft.measureWidth(countText, FontRole.UI_SEMIBOLD, COUNT_FONT_SIZE, deviceScale);
                float lineH = ft.lineHeight(FontRole.UI_SEMIBOLD, COUNT_FONT_SIZE);
                float logicalRight = anchor.right() / DESIGN_SCALE;
                float logicalBottom = anchor.bottom() / DESIGN_SCALE;
                float drawX = logicalRight - textW - 4.5f;
                float drawY = logicalBottom - lineH - (stack.isBarVisible() ? 6.0f : 3.5f);

                graphics.pose().pushMatrix();
                graphics.pose().scale(DESIGN_SCALE);
                float d = 1.15f;
                ft.emitText(graphics, countText, drawX - d, drawY, COUNT_FONT_SIZE, FontRole.UI_SEMIBOLD, shadow, deviceScale);
                ft.emitText(graphics, countText, drawX + d, drawY, COUNT_FONT_SIZE, FontRole.UI_SEMIBOLD, shadow, deviceScale);
                ft.emitText(graphics, countText, drawX, drawY - d, COUNT_FONT_SIZE, FontRole.UI_SEMIBOLD, shadow, deviceScale);
                ft.emitText(graphics, countText, drawX, drawY + d, COUNT_FONT_SIZE, FontRole.UI_SEMIBOLD, shadow, deviceScale);
                ft.emitText(graphics, countText, drawX + d, drawY + d, COUNT_FONT_SIZE, FontRole.UI_SEMIBOLD, shadow, deviceScale);
                ft.emitText(graphics, countText, drawX, drawY, COUNT_FONT_SIZE, FontRole.UI_SEMIBOLD, ink, deviceScale);
                graphics.pose().popMatrix();
            } else {
                int textX = Math.round(anchor.right() - mc.font.width(countText) - 1.5f);
                int textY = Math.round(anchor.bottom() - mc.font.lineHeight - (stack.isBarVisible() ? 2.5f : 0.5f));
                graphics.text(mc.font, countText, textX, textY, ink, true);
            }
        }
    }

    private static Rect shiftY(Rect rect, float dy) {
        return new Rect(rect.x(), rect.y() + dy, rect.width(), rect.height());
    }

    private static Rect activeDecorationRect(Rect anchor) {
        return new Rect(
            anchor.x() + ACTIVE_DECO_INSET_X_GUI_PX,
            anchor.y() + ACTIVE_DECO_TOP_SHIFT_GUI_PX,
            Math.max(0f, anchor.width() - ACTIVE_DECO_INSET_X_GUI_PX * 2f),
            ACTIVE_DECO_HEIGHT_GUI_PX
        );
    }

    private static void emitFlatRect(
        GuiGraphicsExtractor graphics,
        Rect rect,
        int argb,
        ScreenRectangle scissor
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
        }
    }
}
