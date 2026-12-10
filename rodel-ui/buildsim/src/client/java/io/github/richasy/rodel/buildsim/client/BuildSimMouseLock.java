package io.github.richasy.rodel.buildsim.client;

/**
 * Implemented by {@link io.github.richasy.rodel.buildsim.client.mixin.MouseHandlerMixin} so
 * BuildSim's Crosshair Precision Aim mode can lock the OS cursor for relative mouse-look without
 * invoking {@code MouseHandler.grabMouse()}'s {@code minecraft.gui.setScreen(null)} close side
 * effect.
 */
public interface BuildSimMouseLock {
    boolean rodelBuildSim$grabMouseKeepingScreen();
}
