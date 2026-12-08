package io.github.richasy.rodel.ui.mc.api.immersive;

/**
 * Pure client-side parametric humanoid pose specification blended smoothly at {@code HumanoidModel}
 * render time. External mods may instantiate custom specs (for example reading a field journal or
 * stirring a cooking station) without writing any mixins.
 */
public record ImmersivePoseSpec(
    ImmersivePoseKind kind,
    float crouchGroundFactor,
    float bodyPitchRad,
    float bodyDropY,
    float headPitchRad,
    float headYawDriftRad,
    float headDropY,
    float rightArmPitchRad,
    float rightArmYawRad,
    float rightArmRollRad,
    float leftArmPitchRad,
    float leftArmYawRad,
    float leftArmRollRad,
    float armDropY,
    float rightLegOffsetZ,
    float leftLegOffsetZ,
    float rightLegPitchRad,
    float leftLegPitchRad,
    float rummageAmplitudeRad,
    float rummageSpeedHz
) {
    public static final ImmersivePoseSpec NONE = new ImmersivePoseSpec(
        ImmersivePoseKind.NONE,
        0f, 0f, 0f, 0f, 0f, 0f,
        0f, 0f, 0f, 0f, 0f, 0f, 0f,
        0f, 0f, 0f, 0f, 0f, 0f
    );

    /** Half-crouch, slight forward torso lean, downward gaze, and gentle two-handed pack rummaging. */
    public static final ImmersivePoseSpec INVENTORY_RUMMAGE = new ImmersivePoseSpec(
        ImmersivePoseKind.INVENTORY_RUMMAGE,
        0.50f,
        0.20f,
        1.55f,
        0.15f,
        0.050f,
        1.95f,
        -0.58f,
        -0.18f,
        -0.06f,
        -0.28f,
        0.06f,
        0.16f,
        1.55f,
        1.85f,
        1.30f,
        0.07f,
        -0.05f,
        0.050f,
        1.30f
    );

    /** Attentive forward craftsman stance with forearms poised over a workbench. */
    public static final ImmersivePoseSpec WORKSTATION_CRAFT = new ImmersivePoseSpec(
        ImmersivePoseKind.WORKSTATION_CRAFT,
        0.24f,
        0.19f,
        0.85f,
        0.24f,
        0.035f,
        1.15f,
        -0.88f,
        -0.22f,
        -0.05f,
        -0.58f,
        0.22f,
        0.05f,
        0.85f,
        1.10f,
        0.70f,
        0.03f,
        -0.02f,
        0.045f,
        1.10f
    );

    /** Slight forward lean reaching calmly into an open chest or storage container. */
    public static final ImmersivePoseSpec CONTAINER_INSPECT = new ImmersivePoseSpec(
        ImmersivePoseKind.CONTAINER_INSPECT,
        0.34f,
        0.26f,
        1.20f,
        0.28f,
        0.040f,
        1.55f,
        -0.74f,
        -0.18f,
        -0.04f,
        -0.38f,
        0.16f,
        0.04f,
        1.20f,
        1.45f,
        1.00f,
        0.04f,
        -0.03f,
        0.035f,
        0.95f
    );

    public boolean isActive() {
        return kind != ImmersivePoseKind.NONE;
    }

    /**
     * Returns an airborne-safe copy of this pose that preserves natural downward gaze and hand
     * gestures while removing ground-contact crouch drops (used during Creative flight).
     */
    public ImmersivePoseSpec withoutGroundCrouch() {
        if (kind == ImmersivePoseKind.NONE
            && crouchGroundFactor <= 0f
            && bodyDropY <= 0f
            && headDropY <= 0f
            && armDropY <= 0f) {
            return this;
        }
        return new ImmersivePoseSpec(
            kind,
            0f,
            bodyPitchRad * 0.45f,
            0f,
            headPitchRad,
            headYawDriftRad,
            0f,
            rightArmPitchRad,
            rightArmYawRad,
            rightArmRollRad,
            leftArmPitchRad,
            leftArmYawRad,
            leftArmRollRad,
            0f,
            0f,
            0f,
            0f,
            0f,
            rummageAmplitudeRad,
            rummageSpeedHz
        );
    }
}
