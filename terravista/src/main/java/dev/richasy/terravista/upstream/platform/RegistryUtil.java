package dev.richasy.terravista.upstream.platform;

import dev.richasy.terravista.TerraVista;
import net.minecraft.core.Registry;

public final class RegistryUtil {
    private RegistryUtil() {
    }

    public static <T> T register(Registry<T> registry, String name, T value) {
        return Registry.register(registry, TerraVista.id(name), value);
    }
}
