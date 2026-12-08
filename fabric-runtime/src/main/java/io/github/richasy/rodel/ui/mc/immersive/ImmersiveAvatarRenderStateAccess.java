package io.github.richasy.rodel.ui.mc.immersive;

import io.github.richasy.rodel.ui.mc.api.immersive.ImmersivePoseSpec;

/**
 * Mixin duck interface implemented on Minecraft 26.3's {@code AvatarRenderState} carrying pure
 * client-side immersive interaction pose parameters. Reset on every render-state extraction and
 * populated strictly during world-entity extraction so 2D GUI paper dolls remain untouched.
 */
public interface ImmersiveAvatarRenderStateAccess {
    void rodel$setImmersivePose(
        float poseBlend,
        ImmersivePoseSpec poseSpec,
        float elapsedSeconds,
        float interactionPulse,
        boolean reducedMotion
    );

    void rodel$clearImmersivePose();

    float rodel$poseBlend();

    ImmersivePoseSpec rodel$poseSpec();

    float rodel$poseElapsedSeconds();

    float rodel$interactionPulse();

    boolean rodel$poseReducedMotion();

    default float rodel$crouchWeight() {
        return rodel$poseBlend() * rodel$poseSpec().crouchGroundFactor();
    }
}
