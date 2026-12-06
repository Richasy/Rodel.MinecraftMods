package io.github.richasy.rodel.ui.mc.hud.vitals;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.render.CustomEffectRegistry;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import io.github.richasy.rodel.ui.screens.hud.HudVitalPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Registers the {@link HudVitalPayload#EFFECT_ID} custom effect handler that draws cells from the
 * baked 3D micro-relief vitals atlas with a clean flat SDF fallback when 3D vitals are disabled
 * or unavailable.
 */
public final class HudVitalsCustomEffect {
    private static volatile boolean registered;

    private HudVitalsCustomEffect() {}

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        CustomEffectRegistry.register(HudVitalPayload.EFFECT_ID, HudVitalsCustomEffect::render);
    }

    private static void render(
        GuiGraphicsExtractor graphics,
        Rect bounds,
        float opacity,
        Object payloadObj
    ) {
        if (graphics == null || bounds == null || bounds.isEmpty() || opacity <= 0.002f) {
            return;
        }
        if (!(payloadObj instanceof HudVitalPayload payload)) {
            return;
        }
        if (payload.use3dAtlas()) {
            GpuTextureView atlasView = HudVitalsAtlasRenderer.get().prepareAtlas(payload.themeMode());
            if (atlasView != null) {
                HudVitalsAtlasBlitState blit = HudVitalsAtlasBlitState.create(
                    graphics.pose(),
                    bounds,
                    payload.sprite(),
                    atlasView,
                    opacity,
                    graphics.scissorStack.peek()
                );
                if (blit != null) {
                    graphics.guiRenderState.addGuiElement(blit);
                    return;
                }
            }
        }
        emitFallbackFlatVital(graphics, bounds, opacity, payload);
    }

    private static void emitFallbackFlatVital(
        GuiGraphicsExtractor graphics,
        Rect bounds,
        float opacity,
        HudVitalPayload payload
    ) {
        boolean hc = payload.themeMode() == ThemeMode.HIGH_CONTRAST;
        int fill = ColorUtil.withAlpha(payload.fallbackColorArgb(), opacity);
        int border = ColorUtil.withAlpha(hc ? 0xFFFFFFFF : 0xCC0A1118, opacity);
        float inset = Math.max(1f, bounds.width() * 0.14f);
        Rect inner = new Rect(
            bounds.x() + inset,
            bounds.y() + inset,
            Math.max(2f, bounds.width() - inset * 2f),
            Math.max(2f, bounds.height() - inset * 2f)
        );
        DrawCommand.Surface surface = new DrawCommand.Surface(
            inner,
            0f,
            fill,
            fill,
            1f,
            border,
            BevelStyle.FLAT,
            0,
            0,
            0
        );
        SurfaceSdfRenderState state = SurfaceSdfRenderState.create(
            graphics.pose(),
            surface,
            graphics.scissorStack.peek()
        );
        if (state != null) {
            graphics.guiRenderState.addGuiElement(state);
        }
    }
}
