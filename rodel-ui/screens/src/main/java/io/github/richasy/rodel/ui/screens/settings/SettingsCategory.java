package io.github.richasy.rodel.ui.screens.settings;

import io.github.richasy.rodel.ui.core.scene.IconId;

/**
 * Top-level navigation categories for the Unified Settings Workbench.
 */
public enum SettingsCategory {
    VIDEO(IconId.DISPLAY),
    AUDIO(IconId.VOLUME),
    CONTROLS(IconId.KEYBOARD),
    LANGUAGE(IconId.LANGUAGE),
    ACCESSIBILITY(IconId.ACCESSIBILITY),
    CHAT(IconId.CHAT),
    ONLINE_SKIN(IconId.PERSON),
    APPEARANCE(IconId.PACK);

    private final IconId icon;

    SettingsCategory(IconId icon) {
        this.icon = icon;
    }

    public IconId icon() {
        return icon;
    }
}
