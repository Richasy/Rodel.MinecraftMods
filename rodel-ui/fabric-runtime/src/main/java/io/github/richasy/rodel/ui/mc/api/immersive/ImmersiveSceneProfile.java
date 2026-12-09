package io.github.richasy.rodel.ui.mc.api.immersive;

import java.util.Objects;

/**
 * Reusable camera framing and character pose profile describing how Rodel stages a screen in 3D
 * world space. Built-in profiles cover Survival Inventory, Workstations, and Storage Containers,
 * while external mods can instantiate tailored profiles via {@link #custom}.
 */
public record ImmersiveSceneProfile(
    String id,
    ImmersiveCategory category,
    boolean useThirdPersonOrbit,
    float primaryAzimuthOffsetDeg,
    float distanceBlocks,
    float targetPitchDeg,
    float lookHeightRatio,
    float lateralNdcShift,
    float lateralTruckBlocks,
    float fovDeltaDeg,
    float minOrbitClearanceBlocks,
    boolean frameLookedAtBlock,
    ImmersivePoseSpec poseSpec
) {
    public static final ImmersiveSceneProfile NONE = new ImmersiveSceneProfile(
        "none",
        ImmersiveCategory.NONE,
        false,
        0f,
        0f,
        0f,
        1.0f,
        0f,
        0f,
        0f,
        0f,
        false,
        ImmersivePoseSpec.NONE
    );

    /**
     * Front-right three-quarter hero portrait framing the player from their main-hand side so
     * offhand shields sit cleanly on the outer silhouette and the face/armor stay unobstructed.
     */
    public static final ImmersiveSceneProfile INVENTORY = new ImmersiveSceneProfile(
        "inventory",
        ImmersiveCategory.INVENTORY,
        true,
        -144f,
        2.85f,
        8.5f,
        0.58f,
        0.52f,
        0.30f,
        -6.5f,
        1.25f,
        false,
        ImmersivePoseSpec.INVENTORY_RUMMAGE
    );

    /** Rear-right over-the-shoulder shot framing both the leaning craftsman and the workstation block. */
    public static final ImmersiveSceneProfile WORKSTATION = new ImmersiveSceneProfile(
        "workstation",
        ImmersiveCategory.WORKSTATION,
        true,
        -34f,
        2.60f,
        11.5f,
        0.72f,
        0.46f,
        0.24f,
        -5.0f,
        1.20f,
        true,
        ImmersivePoseSpec.WORKSTATION_CRAFT
    );

    /** Gentle rear-right three-quarter angle framing the player inspecting a chest or barrel. */
    public static final ImmersiveSceneProfile CONTAINER = new ImmersiveSceneProfile(
        "container",
        ImmersiveCategory.CONTAINER,
        true,
        -30f,
        2.45f,
        12.5f,
        0.68f,
        0.46f,
        0.24f,
        -4.5f,
        1.15f,
        true,
        ImmersivePoseSpec.CONTAINER_INSPECT
    );

    public ImmersiveSceneProfile {
        id = (id == null || id.isBlank()) ? "custom" : id;
        category = Objects.requireNonNullElse(category, ImmersiveCategory.NONE);
        poseSpec = Objects.requireNonNullElse(poseSpec, ImmersivePoseSpec.NONE);
    }

    public boolean isEnabledProfile() {
        return category != ImmersiveCategory.NONE && (useThirdPersonOrbit || Math.abs(fovDeltaDeg) > 0.1f);
    }

    public ImmersiveSceneProfile withPose(ImmersivePoseSpec customPose) {
        return new ImmersiveSceneProfile(
            id,
            category,
            useThirdPersonOrbit,
            primaryAzimuthOffsetDeg,
            distanceBlocks,
            targetPitchDeg,
            lookHeightRatio,
            lateralNdcShift,
            lateralTruckBlocks,
            fovDeltaDeg,
            minOrbitClearanceBlocks,
            frameLookedAtBlock,
            customPose
        );
    }

    public static ImmersiveSceneProfile custom(
        String id,
        float primaryAzimuthOffsetDeg,
        float distanceBlocks,
        float targetPitchDeg,
        float lateralNdcShift,
        float fovDeltaDeg,
        boolean frameLookedAtBlock,
        ImmersivePoseSpec poseSpec
    ) {
        return new ImmersiveSceneProfile(
            id,
            ImmersiveCategory.MODDED,
            distanceBlocks > 0.4f,
            primaryAzimuthOffsetDeg,
            Math.max(0f, distanceBlocks),
            targetPitchDeg,
            0.72f,
            lateralNdcShift,
            0.22f,
            fovDeltaDeg,
            1.20f,
            frameLookedAtBlock,
            poseSpec
        );
    }
}
