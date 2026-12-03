package io.github.richasy.rodel.ui.mc.render;

import io.github.richasy.rodel.ui.core.scene.Rect;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Extensible registry mapping {@code DrawCommand.Custom} effect IDs to RenderPearl handlers,
 * keeping reusable {@link RenderPearlCanvas} completely decoupled from screen-specific GPU effects.
 */
public final class CustomEffectRegistry {
    @FunctionalInterface
    public interface Handler {
        void render(GuiGraphicsExtractor graphics, Rect bounds, float opacity, Object payload);
    }

    private static final Map<String, Handler> HANDLERS = new ConcurrentHashMap<>();

    private CustomEffectRegistry() {}

    public static void register(String effectId, Handler handler) {
        if (effectId != null && !effectId.isBlank() && handler != null) {
            HANDLERS.put(effectId, handler);
        }
    }

    public static boolean dispatch(
        String effectId,
        GuiGraphicsExtractor graphics,
        Rect bounds,
        float opacity,
        Object payload
    ) {
        Handler handler = effectId != null ? HANDLERS.get(effectId) : null;
        if (handler == null) {
            return false;
        }
        handler.render(graphics, bounds, opacity, payload);
        return true;
    }
}
