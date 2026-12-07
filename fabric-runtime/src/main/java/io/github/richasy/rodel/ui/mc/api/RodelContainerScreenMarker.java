package io.github.richasy.rodel.ui.mc.api;

import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

/**
 * Marker interface implemented by Rodel container screens so HUD suppression, architectural tooltip
 * styling, and arbitrary spatial slot hit-testing work uniformly across both {@code :fabric}
 * vanilla container overhauls and external mods built on {@code :fabric-runtime}.
 */
public interface RodelContainerScreenMarker extends RodelTooltipStyleMarker {
    /**
     * Returns {@code true} when this screen places slots using Rodel's Spatial Field Studio
     * layout instead of vanilla's fixed 176x166 {@code Slot.x}/{@code Slot.y} offsets.
     */
    default boolean usesSpatialSlotLayout() {
        return false;
    }

    /**
     * Returns the live Minecraft {@link Slot} under {@code (mouseXGui, mouseYGui)} in GUI pixels,
     * or {@code null} when the pointer is outside all visible spatial slot wells.
     */
    default @Nullable Slot hitTestSpatialSlot(double mouseXGui, double mouseYGui) {
        return null;
    }
}
