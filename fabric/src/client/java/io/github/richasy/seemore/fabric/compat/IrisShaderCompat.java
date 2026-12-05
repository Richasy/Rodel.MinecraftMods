package io.github.richasy.seemore.fabric.compat;

import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;

/**
 * Soft runtime bridge to Iris / Iris-Vulkan without introducing any compile-time dependency.
 *
 * <p>Supports two tiers:
 * <ol>
 *   <li>Native G-Buffer {@code dh_terrain}/{@code dh_water} integration when running alongside
 *       Iris-Vulkan with {@code IrisExternalLodApi} and a DH-compatible shader pack (Photon,
 *       Complementary, Bliss, Solas, etc.).</li>
 *   <li>Automatic fallback to SeeMore's post-{@code FinalPassRenderer} ACES Vulkan compositing
 *       pass for shader packs without {@code dh_terrain} or older Iris builds.</li>
 * </ol>
 */
public final class IrisShaderCompat {
    private static final Logger LOGGER = LoggerFactory.getLogger("SeeMore-IrisCompat");
    private static final boolean IRIS_LOADED = FabricLoader.getInstance().isModLoaded("iris");
    private static final @Nullable MethodHandle IS_PACK_IN_USE = resolvePackCheck();
    private static final @Nullable MethodHandle REGISTER_EXTERNAL_LOD = resolveRegisterExternalLod();
    private static final @Nullable MethodHandle IS_NATIVE_LOD_ACTIVE = resolveIsNativeLodActive();
    private static final @Nullable MethodHandle NOTIFY_EXTERNAL_STATE_CHANGED = resolveNotifyStateChanged();
    private static boolean nativeBridgeRegistered;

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

    /**
     * Registers SeeMore as a GPU-driven pure-Vulkan LOD provider with Iris-Vulkan's
     * {@code IrisExternalLodApi} if present at runtime.
     */
    public static boolean registerNativeLodBridge(
            BooleanSupplier isEnabled,
            IntSupplier renderDistanceBlocks,
            DoubleSupplier nearPlane,
            DoubleSupplier farPlane,
            LongSupplier descriptorSetLayout,
            BiConsumer<Boolean, long[]> prepareAndQueryPass,
            Runnable afterOpaquePass) {
        if (!IRIS_LOADED || REGISTER_EXTERNAL_LOD == null || nativeBridgeRegistered) {
            return nativeBridgeRegistered;
        }
        try {
            REGISTER_EXTERNAL_LOD.invokeExact(
                    isEnabled,
                    renderDistanceBlocks,
                    nearPlane,
                    farPlane,
                    descriptorSetLayout,
                    prepareAndQueryPass,
                    afterOpaquePass);
            nativeBridgeRegistered = true;
            LOGGER.info("Registered SeeMore with Iris-Vulkan native G-Buffer dh_terrain/dh_water bridge");
            return true;
        } catch (Throwable t) {
            LOGGER.warn("Failed to register SeeMore with IrisExternalLodApi; using post-final fallback: {}", t.getMessage());
            return false;
        }
    }

    /**
     * Returns {@code true} when Iris-Vulkan is actively executing SeeMore's indirect draws inside
     * the shaderpack's native {@code dh_terrain} / {@code dh_water} G-Buffer passes this frame.
     */
    public static boolean isNativeGbufferLodActive() {
        if (!nativeBridgeRegistered || IS_NATIVE_LOD_ACTIVE == null) {
            return false;
        }
        try {
            return (boolean) IS_NATIVE_LOD_ACTIVE.invokeExact();
        } catch (Throwable t) {
            return false;
        }
    }

    public static void notifyExternalLodStateChanged() {
        if (!nativeBridgeRegistered || NOTIFY_EXTERNAL_STATE_CHANGED == null) {
            return;
        }
        try {
            NOTIFY_EXTERNAL_STATE_CHANGED.invokeExact();
        } catch (Throwable ignored) {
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

    private static @Nullable MethodHandle resolveRegisterExternalLod() {
        if (!IRIS_LOADED) {
            return null;
        }
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.compat.dh.IrisExternalLodApi");
            return MethodHandles.publicLookup()
                    .findStatic(
                            api,
                            "registerSeeMoreProvider",
                            MethodType.methodType(
                                    void.class,
                                    BooleanSupplier.class,
                                    IntSupplier.class,
                                    DoubleSupplier.class,
                                    DoubleSupplier.class,
                                    LongSupplier.class,
                                    BiConsumer.class,
                                    Runnable.class));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static @Nullable MethodHandle resolveIsNativeLodActive() {
        if (!IRIS_LOADED) {
            return null;
        }
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.compat.dh.IrisExternalLodApi");
            return MethodHandles.publicLookup()
                    .findStatic(api, "isNativeLodActive", MethodType.methodType(boolean.class));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static @Nullable MethodHandle resolveNotifyStateChanged() {
        if (!IRIS_LOADED) {
            return null;
        }
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.compat.dh.IrisExternalLodApi");
            return MethodHandles.publicLookup()
                    .findStatic(api, "notifyStateChanged", MethodType.methodType(void.class));
        } catch (Throwable ignored) {
            return null;
        }
    }
}
