package io.github.richasy.rodel.ui.mc.render;

import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe registry mapping pure-Java {@code TextureHandle} string IDs to Minecraft
 * {@link Identifier} texture locations for {@link RenderPearlCanvas}.
 */
public final class TextureRegistry {
    private static final Map<String, Identifier> REGISTRY = new ConcurrentHashMap<>();

    private TextureRegistry() {}

    public static void register(String id, Identifier textureLocation) {
        if (id != null && !id.isEmpty() && textureLocation != null) {
            REGISTRY.put(id, textureLocation);
        }
    }

    public static void unregister(String id) {
        if (id != null) {
            REGISTRY.remove(id);
        }
    }

    public static @Nullable Identifier resolve(String id) {
        return id != null ? REGISTRY.get(id) : null;
    }
}
