package io.github.richasy.rodel.ui.mc.font;

import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

/**
 * Bridges Minecraft's live {@link Font} metrics into the pure-Java Taffy layout engine.
 */
public final class MinecraftTextMeasurer implements TextMeasurer {
    private final Font font;
    private final float designScale;

    public MinecraftTextMeasurer(Font font, float designScale) {
        this.font = font;
        this.designScale = designScale;
    }

    @Override
    public float measureWidth(String text, FontRole role, float size) {
        if (text == null || text.isEmpty()) {
            return 0f;
        }
        RodelFontEngine ft = RodelFontEngine.get();
        if (role != FontRole.PIXEL && ft.isAvailable()) {
            return ft.measureWidth(text, role, size, ft.currentDeviceScale(designScale));
        }
        Component styled = RodelFonts.styled(text, role);
        float scale = size / Math.max(1f, font.lineHeight);
        return font.width(styled) * scale;
    }

    @Override
    public float lineHeight(FontRole role, float size) {
        RodelFontEngine ft = RodelFontEngine.get();
        if (role != FontRole.PIXEL && ft.isAvailable()) {
            return ft.lineHeight(role, size);
        }
        return size;
    }

    public String ellipsize(String text, FontRole role, float size, float maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 0f) {
            return "";
        }
        if (measureWidth(text, role, size) <= maxWidth + 0.5f) {
            return text;
        }
        String suffix = "…";
        float suffixW = measureWidth(suffix, role, size);
        float budget = maxWidth - suffixW;
        if (budget <= 0f) {
            return suffix;
        }
        int lo = 0;
        int hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (measureWidth(text.substring(0, mid), role, size) <= budget) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return text.substring(0, lo) + suffix;
    }
}
