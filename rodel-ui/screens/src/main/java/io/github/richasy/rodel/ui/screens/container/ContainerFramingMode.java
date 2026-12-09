package io.github.richasy.rodel.ui.screens.container;

/**
 * Spatial framing strategy for Rodel container screens.
 */
public enum ContainerFramingMode {
    /** Classic viewport-centered Spatial Field Studio (used when immersive camera is off or degraded). */
    CENTERED,
    /** Right-anchored studio reserving the left viewport third for the live 3D third-person character. */
    IMMERSIVE_RIGHT
}
