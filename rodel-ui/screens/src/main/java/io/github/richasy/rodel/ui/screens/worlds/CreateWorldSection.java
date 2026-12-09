package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.scene.IconId;

/**
 * Architectural navigation sections of the Living Game UI Create World Workbench.
 */
public enum CreateWorldSection {
    GENERAL(IconId.GAMEPAD, "GENERAL"),
    WORLD(IconId.GLOBE, "WORLD"),
    RULES(IconId.SLIDERS, "RULES"),
    MORE(IconId.PACK, "MORE");

    private final IconId icon;
    private final String metaHint;

    CreateWorldSection(IconId icon, String metaHint) {
        this.icon = icon;
        this.metaHint = metaHint;
    }

    public IconId icon() {
        return icon;
    }

    public String metaHint() {
        return metaHint;
    }
}
