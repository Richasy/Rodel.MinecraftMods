package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.api.immersive.ImmersivePoseSpec;
import io.github.richasy.rodel.ui.mc.immersive.ImmersiveAvatarRenderStateAccess;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Carries pure client-side immersive interaction pose parameters on {@link AvatarRenderState}
 * so {@code PlayerModel}, {@code HumanoidArmorLayer}, {@code PlayerCapeModel}, {@code ElytraModel},
 * and {@code ItemInHandLayer} animate in complete lockstep.
 */
@Mixin(AvatarRenderState.class)
public abstract class AvatarRenderStateMixin implements ImmersiveAvatarRenderStateAccess {
    @Unique
    private float rodel$poseBlend;

    @Unique
    private ImmersivePoseSpec rodel$poseSpec = ImmersivePoseSpec.NONE;

    @Unique
    private float rodel$poseElapsedSeconds;

    @Unique
    private float rodel$interactionPulse;

    @Unique
    private boolean rodel$poseReducedMotion;

    @Override
    public void rodel$setImmersivePose(
        float poseBlend,
        ImmersivePoseSpec poseSpec,
        float elapsedSeconds,
        float interactionPulse,
        boolean reducedMotion
    ) {
        this.rodel$poseBlend = Math.max(0f, Math.min(1f, poseBlend));
        this.rodel$poseSpec = poseSpec != null ? poseSpec : ImmersivePoseSpec.NONE;
        this.rodel$poseElapsedSeconds = elapsedSeconds;
        this.rodel$interactionPulse = Math.max(0f, Math.min(1f, interactionPulse));
        this.rodel$poseReducedMotion = reducedMotion;
    }

    @Override
    public void rodel$clearImmersivePose() {
        this.rodel$poseBlend = 0f;
        this.rodel$poseSpec = ImmersivePoseSpec.NONE;
        this.rodel$poseElapsedSeconds = 0f;
        this.rodel$interactionPulse = 0f;
        this.rodel$poseReducedMotion = false;
    }

    @Override
    public float rodel$poseBlend() {
        return this.rodel$poseBlend;
    }

    @Override
    public ImmersivePoseSpec rodel$poseSpec() {
        return this.rodel$poseSpec;
    }

    @Override
    public float rodel$poseElapsedSeconds() {
        return this.rodel$poseElapsedSeconds;
    }

    @Override
    public float rodel$interactionPulse() {
        return this.rodel$interactionPulse;
    }

    @Override
    public boolean rodel$poseReducedMotion() {
        return this.rodel$poseReducedMotion;
    }
}
