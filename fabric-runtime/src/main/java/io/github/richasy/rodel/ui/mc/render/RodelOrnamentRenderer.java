package io.github.richasy.rodel.ui.mc.render;

import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Public helper registering {@link SurfaceOrnamentPayload#EFFECT_ID} for declarative
 * {@link io.github.richasy.rodel.ui.core.widget.SurfacePanel} nodes and exposing direct emission
 * for custom RenderPearl surfaces such as container tooltips and HUD cards.
 */
public final class RodelOrnamentRenderer {
    private static final AtomicBoolean REGISTERED = new AtomicBoolean();

    private RodelOrnamentRenderer() {}

    /** Idempotently registers the {@code rodel:surface_ornament} handler in {@link CustomEffectRegistry}. */
    public static void ensureRegistered() {
        if (REGISTERED.compareAndSet(false, true)) {
            CustomEffectRegistry.register(SurfaceOrnamentPayload.EFFECT_ID, RodelOrnamentRenderer::renderCustom);
        }
    }

    /**
     * Emits a GPU SDF surface ornament &amp; ambient aura quad directly into {@code graphics} using
     * the current pose matrix.
     */
    public static void emit(
        GuiGraphicsExtractor graphics,
        Rect bounds,
        SurfaceOrnamentPayload payload,
        float opacity,
        @Nullable ScreenRectangle scissor
    ) {
        if (graphics == null || bounds == null || bounds.isEmpty() || payload == null) {
            return;
        }
        SurfaceOrnamentRenderState state = SurfaceOrnamentRenderState.create(
            graphics.pose(),
            bounds,
            payload,
            opacity,
            scissor
        );
        if (state != null) {
            graphics.guiRenderState.addGuiElement(state);
        }
    }

    private static void renderCustom(GuiGraphicsExtractor graphics, Rect bounds, float opacity, Object payload) {
        if (payload instanceof SurfaceOrnamentPayload ornament) {
            emit(graphics, bounds, ornament, opacity, graphics.scissorStack.peek());
        }
    }
}
