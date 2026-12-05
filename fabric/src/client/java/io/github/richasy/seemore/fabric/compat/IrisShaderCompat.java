package io.github.richasy.seemore.fabric.compat;

import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Soft runtime bridge to Iris / Iris-Vulkan without introducing any compile-time dependency.
 * Detects whether an Iris shader pack is actively rendering the world so SeeMore defers its
 * Vulkan LOD pass until after Iris's {@code FinalPassRenderer} writes to {@code MainTarget}.
 */
public final class IrisShaderCompat {
    private static final Logger LOGGER = LoggerFactory.getLogger("SeeMore-IrisCompat");
    private static final boolean IRIS_LOADED = FabricLoader.getInstance().isModLoaded("iris");
    private static final @Nullable MethodHandle IS_PACK_IN_USE = resolvePackCheck();

    private IrisShaderCompat() {
    }

    public static boolean isIrisLoaded() {
        return IRIS_LOADED;
    }

    public static boolean isShaderPackActive() {
        if (!IRIS_LOADED || IS_PACK_IN_USE == null) {
            return false;
        }
        try {
            return (boolean) IS_PACK_IN_USE.invokeExact();
        } catch (Throwable t) {
            return false;
        }
    }

    private static @Nullable MethodHandle resolvePackCheck() {
        if (!IRIS_LOADED) {
            return null;
        }
        try {
            Class<?> irisClass = Class.forName("net.irisshaders.iris.Iris");
            MethodHandle mh = MethodHandles.publicLookup()
                    .findStatic(irisClass, "isPackInUseQuick", MethodType.methodType(boolean.class));
            LOGGER.info("Detected Iris shader mod; enabled pure-Vulkan Iris post-final LOD compositing bridge");
            return mh;
        } catch (Throwable t) {
            LOGGER.warn("Iris mod detected but Iris.isPackInUseQuick() could not be bound: {}", t.getMessage());
            return null;
        }
    }
}
