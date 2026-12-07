package io.github.richasy.rodel.ui.mc.container;

import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

/**
 * Marker interface implemented by all Rodel in-game container screen adapters so HUD suppression
 * and Rodel architectural tooltip styling can identify active Rodel container screens directly
 * without reflection, and so spatial container screens can supply arbitrary screen-space slot
 * hit-testing to {@code AbstractContainerScreen#getHoveredSlot}.
 */
public interface RodelContainerScreenMarker {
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
