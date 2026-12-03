package io.github.richasy.rodel.ui.screens.title;

import io.github.richasy.rodel.ui.core.scene.IconId;

/**
 * Pure presentation action descriptor decoupled from Minecraft widget classes.
 */
public record TitleAction(
    String id,
    String label,
    IconId icon,
    boolean primary,
    boolean enabled,
    String tooltip,
    Runnable onInvoke
) {}
