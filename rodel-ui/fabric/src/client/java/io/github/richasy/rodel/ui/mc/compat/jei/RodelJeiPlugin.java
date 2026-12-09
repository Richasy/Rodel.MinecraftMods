package io.github.richasy.rodel.ui.mc.compat.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;

/**
 * Official JEI {@link IModPlugin} registered via {@code fabric.mod.json}'s {@code jei_mod_plugin}
 * entrypoint to track JEI runtime lifecycle cleanly without hard-requiring JEI at runtime.
 */
public final class RodelJeiPlugin implements IModPlugin {
    private static final Identifier UID = Identifier.fromNamespaceAndPath("rodel_ui", "jei_plugin");

    @Override
    public Identifier getPluginUid() {
        return UID;
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        JeiRuntimeHooks.setRuntime(jeiRuntime);
    }

    @Override
    public void onRuntimeUnavailable() {
        JeiRuntimeHooks.setRuntime(null);
    }
}
