package io.github.richasy.rodel.ui.mc.api.immersive;

/**
 * Pure client-side character interaction pose archetypes blended on {@code AvatarRenderState}
 * and {@code HumanoidModel} without modifying entity physics or sending server packets.
 */
public enum ImmersivePoseKind {
    NONE,
    INVENTORY_RUMMAGE,
    WORKSTATION_CRAFT,
    CONTAINER_INSPECT,
    CUSTOM
}
