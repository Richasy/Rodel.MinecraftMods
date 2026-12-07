package io.github.richasy.rodel.worldmap.mc;

import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreen;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.worldmap.ui.WorldMapState;
import io.github.richasy.rodel.worldmap.ui.WorldMapView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * Fullscreen interactive real-time 3D miniature World Map screen (POC).
 *
 * <p>Keeps {@link #isPauseScreen()} {@code false} so explored terrain, block edits, and the live
 * miniature player figurine update in real time while browsing the 3D atlas.
 */
public final class RodelWorldMapScreen extends RodelScreen {
    private @Nullable WorldMapState state;

    public RodelWorldMapScreen(@Nullable Screen parent) {
        super(Component.translatable("rodel_worldmap.title"), parent);
    }

    public @Nullable WorldMapState state() {
        return state;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        RodelWorldMapClient.ensureEffectsRegistered();
        if (minecraft != null) {
            WorldMapService.get().warmAroundPlayer(minecraft, 5);
        }
        if (state == null) {
            state = new WorldMapState(buildStrings(), new ScreenActions());
            syncLiveTelemetry();
            state.recenterOnPlayer();
            if (WorldMapService.get().isUndergroundDetected()) {
                state.setLayerMode(WorldMapState.LayerMode.CUTAWAY);
            }
            state.setWaypoints(WorldMapService.get().waypoints());
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            state = new WorldMapState(buildStrings(), new ScreenActions());
        }
        return WorldMapView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    public void tick() {
        super.tick();
        if (minecraft == null || state == null) {
            return;
        }
        if (state.layerMode().get() == WorldMapState.LayerMode.CUTAWAY) {
            int focusCx = ((int) Math.floor(state.focusX().get())) >> 4;
            int focusCz = ((int) Math.floor(state.focusZ().get())) >> 4;
            WorldMapService.get().updateCutawayWindow(minecraft, focusCx, focusCz, state.sliceY().get(), 5, 6);
        }
        syncLiveTelemetry();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (state != null) {
            state.setProjectedPins(WorldMapRenderer.get().lastProjectedPins());
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (super.keyPressed(event)) {
            return true;
        }
        if (!host.capturesTextInput()) {
            if (RodelWorldMapClient.KEY_OPEN_WORLD_MAP != null
                && RodelWorldMapClient.KEY_OPEN_WORLD_MAP.matches(event)) {
                onClose();
                return true;
            }
            if (uiRoot().findById("worldmap-viewport") instanceof io.github.richasy.rodel.worldmap.ui.WorldMapViewportNode vp
                && vp.onKeyDown(event.key(), event.modifiers())) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected String inspectorTelemetry() {
        return "RodelWorldMapScreen (POC) · chunks=" + WorldMapService.get().exploredChunkCount()
            + " · " + WorldMapRenderer.get().activeLodSummary();
    }

    private void syncLiveTelemetry() {
        if (state == null || minecraft == null) {
            return;
        }
        WorldMapService service = WorldMapService.get();
        LocalPlayer player = minecraft.player;
        double px = player != null ? player.getX() : 0.0;
        double py = player != null ? player.getY() : 64.0;
        double pz = player != null ? player.getZ() : 0.0;
        float pyaw = player != null ? player.getYRot() : 0f;
        boolean canTp = minecraft.hasSingleplayerServer() || (player != null && player.isCreative());

        state.updateLiveTelemetry(
            px, py, pz, pyaw,
            service.dimensionName(),
            service.stateDimensionKind(),
            service.biomeName(),
            service.exploredChunkCount(),
            WorldMapRenderer.get().activeLodSummary(),
            resolveBackendLabel(),
            canTp,
            service.isUndergroundDetected(),
            service.isMinimapHudEnabled()
        );
    }

    private static String resolveBackendLabel() {
        String name = RodelPipelines.backendName();
        String base = (name != null && !name.isBlank())
            ? name.toUpperCase(Locale.ROOT)
            : "RENDERPEARL";
        return WorldMapService.get().isSeeMoreActive() ? (base + " + SEEMORE") : base;
    }

    private final class ScreenActions implements WorldMapState.Actions {
        @Override
        public void onAddWaypoint(String name, int x, int y, int z) {
            WorldMapService service = WorldMapService.get();
            int groundY = service.estimateTerrainHeight(x, z, y);
            service.addWaypoint(name, x, groundY, z);
            if (state != null) {
                state.setWaypoints(service.waypoints());
            }
        }

        @Override
        public void onDeleteWaypoint(String id) {
            WorldMapService service = WorldMapService.get();
            service.deleteWaypoint(id);
            if (state != null) {
                state.setWaypoints(service.waypoints());
            }
        }

        @Override
        public void onToggleWaypointVisibility(String id) {
            WorldMapService service = WorldMapService.get();
            service.toggleWaypointVisibility(id);
            if (state != null) {
                state.setWaypoints(service.waypoints());
            }
        }

        @Override
        public void onTeleportTo(int x, int y, int z) {
            if (minecraft == null || minecraft.player == null || minecraft.player.connection == null) {
                return;
            }
            minecraft.player.connection.sendCommand("tp @s " + x + " " + (y + 1) + " " + z);
            onClose();
        }

        @Override
        public void onToggleMinimapHud() {
            WorldMapService service = WorldMapService.get();
            service.toggleMinimapHud();
            syncLiveTelemetry();
        }

        @Override
        public void onClose() {
            RodelWorldMapScreen.this.onClose();
        }
    }

    private static WorldMapState.Strings buildStrings() {
        return new WorldMapState.Strings(
            tr("rodel_worldmap.eyebrow"),
            tr("rodel_worldmap.title"),
            CommonComponents.GUI_BACK.getString(),
            tr("rodel_worldmap.mode.diorama"),
            tr("rodel_worldmap.mode.isometric"),
            tr("rodel_worldmap.mode.top_down"),
            tr("rodel_worldmap.layer.surface"),
            tr("rodel_worldmap.layer.cutaway"),
            tr("rodel_worldmap.action.drain_water"),
            tr("rodel_worldmap.action.drain_water_tooltip"),
            tr("rodel_worldmap.action.recenter"),
            tr("rodel_worldmap.action.waypoints"),
            tr("rodel_worldmap.action.hud_toggle"),
            tr("rodel_worldmap.wp.add_focus"),
            tr("rodel_worldmap.wp.add_player"),
            tr("rodel_worldmap.wp.placeholder"),
            tr("rodel_worldmap.wp.empty_title"),
            tr("rodel_worldmap.wp.empty_desc"),
            tr("rodel_worldmap.wp.teleport"),
            tr("rodel_worldmap.wp.delete"),
            tr("rodel_worldmap.wp.visibility"),
            tr("rodel_worldmap.badge.underground"),
            tr("rodel_worldmap.slice.label"),
            tr("rodel_worldmap.slice.follow_player"),
            tr("rodel_worldmap.stats"),
            tr("rodel_worldmap.hint"),
            tr("rodel_worldmap.compass.n"),
            tr("rodel_worldmap.compass.e"),
            tr("rodel_worldmap.compass.s"),
            tr("rodel_worldmap.compass.w")
        );
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }
}
