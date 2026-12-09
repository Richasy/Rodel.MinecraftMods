package io.github.richasy.rodel.ui.mc.font;

import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;

/**
 * Resolves {@link FontRole} tokens to Rodel UI's linear-sampled system fonts or Minecraft's pixel typeface.
 */
public final class RodelFonts {
    public static final FontDescription UI_REGULAR = new FontDescription.Resource(RodelPipelines.id("ui_regular"));
    public static final FontDescription UI_BOLD = new FontDescription.Resource(RodelPipelines.id("ui_bold"));

    private RodelFonts() {}

    public static Component styled(String text, FontRole role) {
        if (text == null || text.isEmpty()) {
            return Component.empty();
        }
        Style style = switch (role) {
            case PIXEL -> Style.EMPTY.withBold(false);
            case UI_REGULAR, SERIF_REGULAR -> Style.EMPTY.withFont(UI_REGULAR).withBold(false);
            case SERIF_ITALIC -> Style.EMPTY.withFont(UI_REGULAR).withItalic(true);
            case UI_SEMIBOLD, UI_BOLD -> Style.EMPTY.withFont(UI_BOLD).withBold(false);
        };
        return Component.literal(text).setStyle(style);
    }
}
