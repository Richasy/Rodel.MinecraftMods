package io.github.richasy.rodel.ui.mc;

import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiBridge;
import io.github.richasy.rodel.ui.mc.config.RodelOverhaulConfig;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.container.ContainerOrnamentCustomEffect;
import io.github.richasy.rodel.ui.mc.container.ContainerOrnamentPipelines;
import io.github.richasy.rodel.ui.mc.hud.RodelHudController;
import io.github.richasy.rodel.ui.mc.hud.RodelHudRegistrar;
import io.github.richasy.rodel.ui.mc.hud.vitals.HudVitalsCustomEffect;
import io.github.richasy.rodel.ui.mc.hud.vitals.HudVitalsPipelines;
import io.github.richasy.rodel.ui.mc.immersive.ImmersiveCameraController;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsScreenMarker;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.mc.render.TextureRegistry;
import io.github.richasy.rodel.ui.mc.render.TitlePipelines;
import io.github.richasy.rodel.ui.mc.render.diorama.DioramaPipelines;
import io.github.richasy.rodel.ui.mc.render.diorama.WorldDioramaLiveCapture;
import io.github.richasy.rodel.ui.screens.common.BiomeIconCatalog;
import io.github.richasy.rodel.ui.screens.common.LanguageBadgeCatalog;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client entrypoint for Rodel Minecraft UI vanilla overhaul.
 */
public final class RodelUiClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");
    private static final Identifier LANGUAGE_EMBLEMS_ATLAS =
        Identifier.fromNamespaceAndPath("rodel_ui", "textures/ui/language_emblems.png");
    private static final Identifier BIOME_ICONS_ATLAS =
        Identifier.fromNamespaceAndPath("rodel_ui", "textures/ui/biome_icons.png");
    private static volatile boolean initialized;

    public static boolean isInitialized() {
        return initialized;
    }

    @Override
    public void onInitializeClient() {
        RodelUiConfig cfg = RodelUiConfig.get();
        RodelPipelines.invalidate();
        TitlePipelines.invalidate();
        DioramaPipelines.invalidate();
        HudVitalsPipelines.invalidate();
        ContainerOrnamentPipelines.invalidate();
        HudVitalsCustomEffect.register();
        ContainerOrnamentCustomEffect.register();
        RodelHudRegistrar.register();
        RodelUiExtensions.registerTooltipStylePredicate(
            "rodel_realms",
            screen -> screen instanceof RodelRealmsScreenMarker && RodelOverhaulConfig.get().realmsScreensEnabled()
        );
        RodelJeiBridge.registerTooltips();
        TextureRegistry.register(LanguageBadgeCatalog.ATLAS_TEXTURE_ID, LANGUAGE_EMBLEMS_ATLAS);
        TextureRegistry.register(BiomeIconCatalog.ATLAS_TEXTURE_ID, BIOME_ICONS_ATLAS);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            WorldDioramaLiveCapture.captureCurrentWorld(client);
            ImmersiveCameraController.get().onDisconnect();
            RodelHudController.get().onDisconnect();
            io.github.richasy.rodel.ui.mc.hud.RodelHudBatch1Controller.get().onDisconnect();
            io.github.richasy.rodel.ui.mc.hud.RodelHudBatch2Controller.get().onDisconnect();
            io.github.richasy.rodel.ui.mc.hud.RodelChatHudController.get().onDisconnect();
            io.github.richasy.rodel.ui.mc.hud.RodelDebugHudController.get().onDisconnect();
        });
        initialized = true;
        LOGGER.info("Rodel UI initialized (preferredTheme={}, titleScreenEnabled={})",
            cfg.preferredThemeMode(), cfg.titleScreenEnabled());
    }
}
