package io.github.richasy.rodel.worldmap.mc;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import io.github.richasy.rodel.ui.mc.render.CustomEffectRegistry;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import io.github.richasy.rodel.worldmap.ui.WorldMapViewportNode;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Standalone Fabric client entrypoint for Rodel WorldMap ({@code rodel_worldmap}), powered solely
 * by {@code rodel_ui_runtime} and RenderPearl with zero dependency on the {@code rodel_ui} screen
 * overhaul mod.
 */
public final class RodelWorldMapClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelWorldMap");
    private static volatile boolean effectsRegistered;
    public static KeyMapping KEY_OPEN_WORLD_MAP;
    public static KeyMapping KEY_TOGGLE_MINIMAP_HUD;

    public static void ensureEffectsRegistered() {
        if (effectsRegistered) {
            return;
        }
        effectsRegistered = true;
        CustomEffectRegistry.register(WorldMapViewportNode.EFFECT_ID, (graphics, bounds, opacity, payload) -> {
            if (bounds.isEmpty() || !(payload instanceof WorldMapViewportNode.Payload wp)) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc == null) {
                return;
            }
            double guiScale = mc.getWindow().getGuiScale();
            ScreenRectangle rect = SurfaceSdfRenderState.computeScreenBounds(
                graphics.pose(),
                bounds.x(),
                bounds.y(),
                bounds.right(),
                bounds.bottom()
            );
            int physW = Math.max(64, (int) Math.round((rect.right() - rect.left()) * guiScale));
            int physH = Math.max(64, (int) Math.round((rect.bottom() - rect.top()) * guiScale));
            var player = mc.player;
            double px = player != null ? player.getX() : wp.focusX();
            double py = player != null ? player.getY() : wp.focusY();
            double pz = player != null ? player.getZ() : wp.focusZ();
            float pyaw = player != null ? player.getYRot() : 0f;
            WorldMapService service = WorldMapService.get();
            var view = WorldMapRenderer.get().requestFullscreenFrame(
                physW,
                physH,
                wp.focusX(),
                wp.focusY(),
                wp.focusZ(),
                wp.yawDeg(),
                wp.pitchDeg(),
                wp.zoomBlocks(),
                wp.cutaway(),
                wp.sliceY(),
                wp.drainWater(),
                wp.timeSeconds(),
                wp.lightTheme(),
                wp.highContrast(),
                px,
                py,
                pz,
                pyaw,
                service.dimensionKind(),
                service.waypoints()
            );
            if (view == null) {
                return;
            }
            ScreenRectangle scissor = graphics.scissorStack.peek();
            int tint = opacity >= 0.999f ? 0xFFFFFFFF : ColorUtil.withAlpha(0xFFFFFFFF, opacity);
            WorldMapBlitState state = WorldMapBlitState.create(graphics.pose(), bounds, tint, view, scissor);
            if (state != null) {
                graphics.guiRenderState.addGuiElement(state);
            }
        });
    }

    @Override
    public void onInitializeClient() {
        RodelPipelines.invalidate();
        WorldMapPipelines.invalidate();
        ensureEffectsRegistered();

        KeyMapping.Category mapCategory = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(WorldMapPipelines.MOD_ID, "worldmap")
        );
        KEY_OPEN_WORLD_MAP = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.rodel_worldmap.open_world_map",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_M,
            mapCategory
        ));
        KEY_TOGGLE_MINIMAP_HUD = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.rodel_worldmap.toggle_minimap_hud",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_N,
            mapCategory
        ));

        HudElementRegistry.attachElementBefore(
            VanillaHudElements.MOB_EFFECTS,
            Identifier.fromNamespaceAndPath(WorldMapPipelines.MOD_ID, "live_medallion_hud"),
            LiveWorldMapHudOverlay::extract
        );
        RodelUiExtensions.registerHudReservation(new RodelUiExtensions.HudReservation(
            "rodel-worldmap-minimap",
            RodelUiExtensions.HudZone.TOP_RIGHT_MINIMAP,
            LiveWorldMapHudOverlay::isVisibleNow,
            LiveWorldMapHudOverlay::reservedTopRightGuiHeight
        ));
        RodelUiExtensions.registerPauseAction(new RodelUiExtensions.PauseMenuAction(
            "rodel-worldmap",
            () -> Component.translatable("rodel_worldmap.title"),
            () -> KEY_OPEN_WORLD_MAP != null ? KEY_OPEN_WORLD_MAP.getTranslatedKeyMessage().getString() : "M",
            IconId.COMPASS,
            mc -> mc != null && mc.level != null && mc.player != null,
            mc -> mc != null && mc.level != null && mc.player != null,
            () -> Component.translatable("key.rodel_worldmap.open_world_map"),
            parent -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc != null && mc.gui != null) {
                    mc.gui.setScreen(new RodelWorldMapScreen(parent));
                }
            }
        ));
        HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS, original -> (graphics, deltaTracker) -> {
            int offset = RodelUiExtensions.isRodelHudActive()
                ? 0
                : LiveWorldMapHudOverlay.reservedTopRightGuiHeight(Minecraft.getInstance());
            if (offset > 0) {
                graphics.pose().pushMatrix();
                graphics.pose().translate(0f, (float) offset);
                original.extractRenderState(graphics, deltaTracker);
                graphics.pose().popMatrix();
            } else {
                original.extractRenderState(graphics, deltaTracker);
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level != null && client.player != null) {
                WorldMapService.get().tick(client);
                while (KEY_OPEN_WORLD_MAP.consumeClick()) {
                    if (client.gui.screen() == null) {
                        client.gui.setScreen(new RodelWorldMapScreen(null));
                    }
                }
                while (KEY_TOGGLE_MINIMAP_HUD.consumeClick()) {
                    WorldMapService.get().toggleMinimapHud();
                }
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            LiveWorldMapHudOverlay.onDisconnect();
            WorldMapService.get().onDisconnect();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            LiveWorldMapHudOverlay.close();
            WorldMapService.get().onClientStopping();
        });

        LOGGER.info("Rodel WorldMap initialized (standalone mod powered by rodel_ui_runtime)");
    }
}
