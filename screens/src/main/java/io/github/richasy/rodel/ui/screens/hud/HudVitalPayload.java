package io.github.richasy.rodel.ui.screens.hud;

import io.github.richasy.rodel.ui.core.theme.ThemeMode;

import java.util.Objects;

/**
 * Payload emitted through {@code DrawCommand.Custom} with {@link #EFFECT_ID} so {@code :screens}
 * remains pure Java while {@code :fabric} renders the corresponding cell from the baked 3D
 * micro-relief vitals atlas (or clean flat high-contrast fallback).
 */
public record HudVitalPayload(
    HudVitalSprite sprite,
    ThemeMode themeMode,
    boolean use3dAtlas,
    int fallbackColorArgb
) {
    public static final String EFFECT_ID = "rodel:hud_vital_icon";

    public HudVitalPayload {
        Objects.requireNonNull(sprite, "sprite");
        themeMode = themeMode != null ? themeMode : ThemeMode.DARK;
    }
}
