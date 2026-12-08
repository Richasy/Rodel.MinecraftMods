package io.github.richasy.rodel.ui.mc.api;

import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveSceneProfile;

/**
 * Optional marker interface implemented by Minecraft screens opting into Rodel's 3A immersive
 * camera transition and client-side character pose engine.
 */
public interface ImmersiveScreenMarker {
    /**
     * Returns the desired {@link ImmersiveSceneProfile} for this screen, or
     * {@link ImmersiveSceneProfile#NONE} to keep vanilla camera framing.
     */
    default ImmersiveSceneProfile immersiveSceneProfile() {
        return ImmersiveSceneProfile.NONE;
    }
}
