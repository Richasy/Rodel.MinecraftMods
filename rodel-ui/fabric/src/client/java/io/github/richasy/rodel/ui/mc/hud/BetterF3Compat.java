package io.github.richasy.rodel.ui.mc.hud;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;

/**
 * Zero-dependency reflective bridge for {@code BetterF3} compatibility.
 *
 * <p>When {@code BetterF3} is installed with animations enabled, pressing {@code F3} to close the
 * debug overlay sets {@code me.cominixo.betterf3.utils.Utils.closingAnimation = true} instead of
 * toggling {@code DebugScreenEntryList.isOverlayVisible} to {@code false}, expecting its own
 * {@code DebugScreenOverlay.extractRenderState} animation hook to complete the close. Because
 * Rodel intercepts {@code extractRenderState} at {@code HEAD}, flushing any pending BetterF3 close
 * here guarantees instant, clean F3 toggling with zero stuck overlays.
 */
final class BetterF3Compat {
    private static boolean initialized;
    private static @Nullable Field closingAnimationField;
    private static @Nullable Field xPosField;

    private BetterF3Compat() {}

    static void flushPendingClose(@Nullable Minecraft mc) {
        if (mc == null || mc.debugEntries == null) {
            return;
        }
        ensureInitialized();
        Field closingField = closingAnimationField;
        if (closingField == null) {
            return;
        }
        try {
            if (closingField.getBoolean(null)) {
                closingField.setBoolean(null, false);
                Field posField = xPosField;
                if (posField != null) {
                    posField.setInt(null, 0);
                }
                mc.debugEntries.isOverlayVisible = false;
                mc.debugEntries.rebuildCurrentList();
            }
        } catch (Throwable ignored) {
            closingAnimationField = null;
            xPosField = null;
        }
    }

    private static void ensureInitialized() {
        if (initialized) {
            return;
        }
        initialized = true;
        if (!FabricLoader.getInstance().isModLoaded("betterf3")) {
            return;
        }
        try {
            Class<?> utilsClass = Class.forName("me.cominixo.betterf3.utils.Utils");
            Field closing = utilsClass.getField("closingAnimation");
            closing.setAccessible(true);
            Field xPos = utilsClass.getField("xPos");
            xPos.setAccessible(true);
            closingAnimationField = closing;
            xPosField = xPos;
        } catch (Throwable ignored) {
            closingAnimationField = null;
            xPosField = null;
        }
    }
}
