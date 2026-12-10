package io.github.richasy.rodel.ui.mc.mixin;

import net.minecraft.client.renderer.culling.Frustum;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Guards {@link Frustum#offsetToFullyIncludeCameraCube(int)} against an unbounded loop under
 * orthographic projections where stepping backward along the view ray never expands lateral frustum
 * bounds. Works identically on both main and async section-occlusion threads without thread-local
 * state by inspecting the projection matrix's orthographic invariant ({@code |m33| > 0.5}).
 */
@Mixin(Frustum.class)
public abstract class FrustumMixin {
    @Shadow
    @Final
    private Matrix4f matrix;

    @Inject(method = "offsetToFullyIncludeCameraCube", at = @At("HEAD"), cancellable = true)
    private void rodelRuntime$guardOrthographicOffsetLoop(int cubeSize, CallbackInfoReturnable<Frustum> cir) {
        if (Math.abs(this.matrix.m33()) > 0.5f) {
            cir.setReturnValue((Frustum) (Object) this);
        }
    }
}
