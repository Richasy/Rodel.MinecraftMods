package io.github.richasy.rodel.buildsim.core.ui;

import java.util.Objects;

/**
 * Pure-Java custom-effect payload requesting native Minecraft 3D block/item thumbnail rendering
 * through {@code CustomEffectRegistry} with an ARGB fallback swatch for headless tests.
 */
public record BlockThumbPayload(String blockId, int fallbackSwatchArgb) {
    public static final String EFFECT_ID = "buildsim:block_thumb";
    public static final String NEXT_STRATUM_EFFECT_ID = "buildsim:next_stratum";

    public BlockThumbPayload {
        Objects.requireNonNull(blockId, "blockId");
    }
}
