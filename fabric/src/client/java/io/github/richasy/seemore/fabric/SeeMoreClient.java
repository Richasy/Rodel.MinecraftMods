package io.github.richasy.seemore.fabric;

import io.github.richasy.seemore.fabric.vulkan.SeeMoreVulkanBridge;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fabric client entrypoint for SeeMore (Minecraft 26.3+ pure-Vulkan LOD engine).
 */
public final class SeeMoreClient implements ClientModInitializer {
    public static final String MOD_ID = "seemore";
    private static final Logger LOGGER = LoggerFactory.getLogger("SeeMore");

    @Override
    public void onInitializeClient() {
        LOGGER.info("Registering SeeMore client lifecycle hooks (pure Vulkan target)");
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> SeeMoreVulkanBridge.ensureInitialized());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> SeeMoreVulkanBridge.shutdown());
    }
}
