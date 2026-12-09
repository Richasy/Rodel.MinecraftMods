package io.github.richasy.rodel.ui.mc.hud;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.LerpingBossEvent;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;

/**
 * Zero-dependency reflective bridge reporting Rodel's active top-center HUD clearance (Boss Bars or
 * F3 top hotkey strip) to {@code Jade}'s public {@code ClientProxy.drawBossBarPost} hook so Jade's
 * top-center WAILA tooltip shifts smoothly below Rodel chrome instead of colliding with it.
 */
final class JadeHudCompat {
    private static final int JADE_RECT_BOTTOM_OFFSET = 12;
    private static boolean initialized;
    private static @Nullable Method drawBossBarPostMethod;

    private JadeHudCompat() {}

    static void reportTopCenterReservation(int bottomYGuiPx) {
        if (bottomYGuiPx <= 0) {
            return;
        }
        ensureInitialized();
        Method method = drawBossBarPostMethod;
        if (method == null) {
            return;
        }
        try {
            // Jade's ClientProxy.getBossBarRect() subtracts 12 GUI px from the reported y value.
            method.invoke(null, (LerpingBossEvent) null, bottomYGuiPx + JADE_RECT_BOTTOM_OFFSET);
        } catch (Throwable ignored) {
            drawBossBarPostMethod = null;
        }
    }

    private static void ensureInitialized() {
        if (initialized) {
            return;
        }
        initialized = true;
        if (!FabricLoader.getInstance().isModLoaded("jade")) {
            return;
        }
        try {
            Class<?> proxyClass = Class.forName("snownee.jade.util.ClientProxy");
            Method m = proxyClass.getMethod("drawBossBarPost", LerpingBossEvent.class, int.class);
            drawBossBarPostMethod = m;
        } catch (Throwable ignored) {
            drawBossBarPostMethod = null;
        }
    }
}
