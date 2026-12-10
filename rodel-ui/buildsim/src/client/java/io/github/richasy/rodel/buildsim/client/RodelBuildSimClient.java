package io.github.richasy.rodel.buildsim.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;
import io.github.richasy.rodel.buildsim.core.model.BuildClipboard;
import io.github.richasy.rodel.buildsim.core.model.SymmetryMode;
import io.github.richasy.rodel.buildsim.core.tools.BuildTool;
import io.github.richasy.rodel.buildsim.mc.BuildSimNetworking;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Standalone client entrypoint for Rodel BuildSim ({@code rodel_buildsim}), powered by
 * {@code :buildsim-core} and {@code rodel_ui_runtime} with zero dependency on {@code rodel_ui}.
 */
public final class RodelBuildSimClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelBuildSim");
    public static KeyMapping KEY_TOGGLE_VIEWPORT;

    /**
     * Preserves lightweight client studio preferences across Walk &lt;-&gt; Modeling toggles during a
     * world session without leaking across server disconnects.
     */
    public record StudioCache(
        BuildTool activeTool,
        List<BlockStateSpec> hotbarSlots,
        int activeHotbarSlot,
        @Nullable BlockPos3i pos1,
        @Nullable BlockPos3i pos2,
        @Nullable BuildClipboard clipboard,
        SymmetryMode symmetryMode,
        BuildTool.PlaceMode placeMode,
        BuildTool.PlaceFacing placeFacing,
        BuildTool.PlaceHalf placeHalf,
        BuildTool.PlaceOpen placeOpen
    ) {}

    private static volatile @Nullable StudioCache studioCache;

    public static @Nullable StudioCache studioCache() {
        return studioCache;
    }

    public static void updateStudioCache(@Nullable StudioCache cache) {
        studioCache = cache;
    }

    @Override
    public void onInitializeClient() {
        BuildSimNetworking.registerPayloadTypes();
        BuildSimWorldRenderer.install();
        BuildSimBlockThumbEffect.ensureRegistered();

        KeyMapping.Category category = KeyMapping.Category.register(BuildSimNetworking.id("buildsim"));
        KEY_TOGGLE_VIEWPORT = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.rodel_buildsim.toggle_viewport",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_F7,
            category
        ));

        ClientPlayNetworking.registerGlobalReceiver(BuildSimNetworking.SessionSyncPayload.TYPE, (payload, context) ->
            context.client().execute(() -> {
                Minecraft mc = context.client();
                if (mc.gui != null && mc.gui.screen() instanceof RodelBuildSimScreen screen) {
                    screen.onServerSessionSync(payload);
                }
            })
        );

        ClientPlayNetworking.registerGlobalReceiver(BuildSimNetworking.SelectionSnapshotResponsePayload.TYPE, (payload, context) ->
            context.client().execute(() -> {
                Minecraft mc = context.client();
                if (mc.gui != null && mc.gui.screen() instanceof RodelBuildSimScreen screen) {
                    screen.onServerSelectionSnapshot(payload);
                }
            })
        );

        ClientPlayNetworking.registerGlobalReceiver(BuildSimNetworking.ExportAbpResponsePayload.TYPE, (payload, context) ->
            context.client().execute(() -> {
                Minecraft mc = context.client();
                if (mc.gui != null && mc.gui.screen() instanceof RodelBuildSimScreen screen) {
                    screen.onServerExportAbp(payload);
                }
            })
        );

        RodelUiExtensions.registerPauseAction(new RodelUiExtensions.PauseMenuAction(
            "rodel-buildsim",
            () -> Component.translatable("rodel_buildsim.title"),
            () -> KEY_TOGGLE_VIEWPORT != null ? KEY_TOGGLE_VIEWPORT.getTranslatedKeyMessage().getString() : "F7",
            IconId.GRID,
            mc -> mc != null && mc.level != null && mc.player != null,
            mc -> mc != null && mc.level != null && mc.player != null,
            () -> Component.translatable("key.rodel_buildsim.toggle_viewport"),
            parent -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc != null && mc.gui != null) {
                    mc.gui.setScreen(new RodelBuildSimScreen(parent));
                }
            }
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level == null || client.player == null) {
                return;
            }
            while (KEY_TOGGLE_VIEWPORT.consumeClick()) {
                if (client.gui.screen() == null) {
                    client.gui.setScreen(new RodelBuildSimScreen(null));
                } else if (client.gui.screen() instanceof RodelBuildSimScreen) {
                    client.gui.screen().onClose();
                }
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            studioCache = null;
            BuildSimBlockThumbEffect.clearCache();
            ModelingCameraController.get().exit();
            BuildSimWorldRenderer.updateOverlay(BuildSimWorldRenderer.OverlayConfig.disabled());
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            studioCache = null;
            BuildSimBlockThumbEffect.clearCache();
            ModelingCameraController.get().exit();
            BuildSimWorldRenderer.updateOverlay(BuildSimWorldRenderer.OverlayConfig.disabled());
        });

        LOGGER.info("Rodel BuildSim client initialized");
    }
}
