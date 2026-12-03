package io.github.richasy.rodel.ui.core.scene;

import java.util.Objects;

/**
 * Pure-Java handle identifying a backend-registered 2D texture resource.
 */
public record TextureHandle(String id, int width, int height) {
    public TextureHandle {
        Objects.requireNonNull(id, "id");
        width = Math.max(0, width);
        height = Math.max(0, height);
    }
}
