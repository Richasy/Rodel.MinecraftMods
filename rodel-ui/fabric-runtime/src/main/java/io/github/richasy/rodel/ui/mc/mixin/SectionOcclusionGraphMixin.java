package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.immersive.CameraOverrideCoordinator;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Invalidates the visible chunk graph when an external camera projection changes (such as switching
 * Perspective &lt;-&gt; Orthographic or zooming orthographic half-extents) even if camera position
 * and rotation remain stationary.
 */
@Mixin(SectionOcclusionGraph.class)
public abstract class SectionOcclusionGraphMixin {
    @Shadow
    public abstract void invalidate();

    @Unique
    private long rodelRuntime$lastProjectionSignature;

    @Inject(method = "invalidateIfNeeded", at = @At("TAIL"))
    private void rodelRuntime$invalidateOnExternalProjectionChange(
        CameraRenderState cameraRenderState,
        int fov,
        CallbackInfo ci
    ) {
        long signature = CameraOverrideCoordinator.get().projectionSignature();
        if (signature != this.rodelRuntime$lastProjectionSignature) {
            this.rodelRuntime$lastProjectionSignature = signature;
            this.invalidate();
        }
    }
}
