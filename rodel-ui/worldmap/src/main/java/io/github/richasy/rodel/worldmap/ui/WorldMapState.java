package io.github.richasy.rodel.worldmap.ui;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Pure-Java presentation state for the real-time 3D miniature World Map POC screen.
 */
public final class WorldMapState {
    public enum ViewMode {
        DIORAMA(-40f, 34f, 68f),
        ISOMETRIC(-45f, 52f, 96f),
        TOP_DOWN(0f, 86f, 124f);

        private final float defaultYawDeg;
        private final float defaultPitchDeg;
        private final float defaultZoomBlocks;

        ViewMode(float defaultYawDeg, float defaultPitchDeg, float defaultZoomBlocks) {
            this.defaultYawDeg = defaultYawDeg;
            this.defaultPitchDeg = defaultPitchDeg;
            this.defaultZoomBlocks = defaultZoomBlocks;
        }

        public float defaultYawDeg() {
            return defaultYawDeg;
        }

        public float defaultPitchDeg() {
            return defaultPitchDeg;
        }

        public float defaultZoomBlocks() {
            return defaultZoomBlocks;
        }
    }

    public enum LayerMode {
        SURFACE,
        CUTAWAY
    }

    public enum DimensionKind {
        OVERWORLD,
        NETHER,
        END
    }

    public record WaypointEntry(
        String id,
        String name,
        int x,
        int y,
        int z,
        int colorRgb,
        boolean visible
    ) {
        public WaypointEntry {
            id = id != null ? id : "";
            name = name != null ? name : "";
        }
    }

    public record ProjectedPin(
        String id,
        String name,
        int x,
        int y,
        int z,
        int colorRgb,
        float normX,
        float normY,
        boolean inFront,
        boolean isPlayer
    ) {
        public ProjectedPin {
            id = id != null ? id : "";
            name = name != null ? name : "";
        }
    }

    public record Strings(
        String eyebrow,
        String title,
        String backLabel,
        String modeDiorama,
        String modeIsometric,
        String modeTopDown,
        String layerSurface,
        String layerCutaway,
        String drainWaterLabel,
        String drainWaterTooltip,
        String recenterTooltip,
        String waypointsLabel,
        String hudToggleTooltip,
        String addAtFocusLabel,
        String addAtPlayerLabel,
        String waypointPlaceholder,
        String waypointsEmptyTitle,
        String waypointsEmptyDesc,
        String teleportTooltip,
        String deleteTooltip,
        String toggleVisibilityTooltip,
        String undergroundHint,
        String sliceLabel,
        String followPlayerYLabel,
        String statsChunksFormat,
        String controlHint,
        String northLabel,
        String eastLabel,
        String southLabel,
        String westLabel
    ) {
        public static Strings englishDefaults() {
            return new Strings(
                "3D Miniature Atlas · POC",
                "World Map",
                "Back",
                "Diorama",
                "Isometric",
                "Top-Down",
                "Surface",
                "Cutaway",
                "Seabed",
                "Toggle Drained Seabed View (V)",
                "Recenter on Player (Space)",
                "Waypoints",
                "Toggle Live Miniature HUD (N)",
                "Pin Focus",
                "Pin Here",
                "Waypoint name…",
                "No Waypoints Yet",
                "Pin the current focus or your standing position to place a 3D beacon on the miniature terrain.",
                "Teleport",
                "Delete",
                "Toggle Visibility",
                "Underground",
                "Slice Y",
                "Player Y",
                "%d chunks · %s · %s",
                "Left-drag pan · Right-drag orbit · Scroll zoom · Space recenter · C cutaway · V seabed · M/Esc close",
                "N",
                "E",
                "S",
                "W"
            );
        }
    }

    public interface Actions {
        void onAddWaypoint(String name, int x, int y, int z);

        void onDeleteWaypoint(String id);

        void onToggleWaypointVisibility(String id);

        void onTeleportTo(int x, int y, int z);

        void onToggleMinimapHud();

        void onClose();
    }

    public static final float MIN_ZOOM_BLOCKS = 16f;
    public static final float MAX_ZOOM_BLOCKS = 240f;
    public static final float MIN_PITCH_DEG = 18f;
    public static final float MAX_PITCH_DEG = 88f;
    public static final int MIN_SLICE_Y = -64;
    public static final int MAX_SLICE_Y = 256;

    private final Strings strings;
    private final @Nullable Actions actions;

    private final Signal<Double> focusX = new Signal<>(0.0);
    private final Signal<Double> focusY = new Signal<>(64.0);
    private final Signal<Double> focusZ = new Signal<>(0.0);
    private final Signal<Float> yawDeg = new Signal<>(ViewMode.DIORAMA.defaultYawDeg());
    private final Signal<Float> pitchDeg = new Signal<>(ViewMode.DIORAMA.defaultPitchDeg());
    private final Signal<Float> zoomBlocks = new Signal<>(ViewMode.DIORAMA.defaultZoomBlocks());
    private final Signal<ViewMode> viewMode = new Signal<>(ViewMode.DIORAMA);
    private final Signal<LayerMode> layerMode = new Signal<>(LayerMode.SURFACE);
    private final Signal<Integer> sliceY = new Signal<>(68);
    private final Signal<Boolean> drainWater = new Signal<>(false);
    private final Signal<Boolean> followPlayer = new Signal<>(true);
    private final Signal<Boolean> waypointsDrawerOpen = new Signal<>(false);
    private final Signal<Boolean> minimapHudEnabled = new Signal<>(true);
    private final Signal<String> selectedWaypointId = new Signal<>("");
    private final Signal<String> draftWaypointName = new Signal<>("");

    private List<WaypointEntry> waypoints = List.of();
    private List<ProjectedPin> projectedPins = List.of();

    private double playerX;
    private double playerY = 64.0;
    private double playerZ;
    private float playerYawDeg;
    private String dimensionName = "Overworld";
    private DimensionKind dimensionKind = DimensionKind.OVERWORLD;
    private String biomeName = "Plains";
    private int exploredChunks;
    private String activeLodLabel = "LOD0";
    private String backendLabel = "VULKAN";
    private boolean canTeleport;
    private boolean undergroundDetected;

    private @Nullable Runnable uiSyncHook;
    private @Nullable Runnable drawerRebuildHook;
    private @Nullable Consumer<ViewMode> cameraPresetHook;
    private @Nullable Runnable recenterHook;
    private @Nullable Runnable cameraSyncHook;

    public WorldMapState(Strings strings, @Nullable Actions actions) {
        this.strings = Objects.requireNonNull(strings, "strings");
        this.actions = actions;
    }

    public Strings strings() {
        return strings;
    }

    public Signal<Double> focusX() {
        return focusX;
    }

    public Signal<Double> focusY() {
        return focusY;
    }

    public Signal<Double> focusZ() {
        return focusZ;
    }

    public Signal<Float> yawDeg() {
        return yawDeg;
    }

    public Signal<Float> pitchDeg() {
        return pitchDeg;
    }

    public Signal<Float> zoomBlocks() {
        return zoomBlocks;
    }

    public Signal<ViewMode> viewMode() {
        return viewMode;
    }

    public Signal<LayerMode> layerMode() {
        return layerMode;
    }

    public Signal<Integer> sliceY() {
        return sliceY;
    }

    public Signal<Boolean> drainWater() {
        return drainWater;
    }

    public Signal<Boolean> followPlayer() {
        return followPlayer;
    }

    public Signal<Boolean> waypointsDrawerOpen() {
        return waypointsDrawerOpen;
    }

    public Signal<Boolean> minimapHudEnabled() {
        return minimapHudEnabled;
    }

    public Signal<String> selectedWaypointId() {
        return selectedWaypointId;
    }

    public Signal<String> draftWaypointName() {
        return draftWaypointName;
    }

    public List<WaypointEntry> waypoints() {
        return waypoints;
    }

    public List<ProjectedPin> projectedPins() {
        return projectedPins;
    }

    public double playerX() {
        return playerX;
    }

    public double playerY() {
        return playerY;
    }

    public double playerZ() {
        return playerZ;
    }

    public float playerYawDeg() {
        return playerYawDeg;
    }

    public String dimensionName() {
        return dimensionName;
    }

    public DimensionKind dimensionKind() {
        return dimensionKind;
    }

    public String biomeName() {
        return biomeName;
    }

    public int exploredChunks() {
        return exploredChunks;
    }

    public String activeLodLabel() {
        return activeLodLabel;
    }

    public String backendLabel() {
        return backendLabel;
    }

    public boolean canTeleport() {
        return canTeleport;
    }

    public boolean undergroundDetected() {
        return undergroundDetected;
    }

    public void setUiSyncHook(@Nullable Runnable hook) {
        this.uiSyncHook = hook;
    }

    public void setDrawerRebuildHook(@Nullable Runnable hook) {
        this.drawerRebuildHook = hook;
    }

    public void setCameraPresetHook(@Nullable Consumer<ViewMode> hook) {
        this.cameraPresetHook = hook;
    }

    public void setRecenterHook(@Nullable Runnable hook) {
        this.recenterHook = hook;
    }

    public void setCameraSyncHook(@Nullable Runnable hook) {
        this.cameraSyncHook = hook;
    }

    public void updateLiveTelemetry(
        double playerX,
        double playerY,
        double playerZ,
        float playerYawDeg,
        String dimensionName,
        DimensionKind dimensionKind,
        String biomeName,
        int exploredChunks,
        String activeLodLabel,
        String backendLabel,
        boolean canTeleport,
        boolean undergroundDetected,
        boolean minimapHudEnabled
    ) {
        this.playerX = playerX;
        this.playerY = playerY;
        this.playerZ = playerZ;
        this.playerYawDeg = playerYawDeg;
        this.dimensionName = dimensionName != null ? dimensionName : "";
        this.dimensionKind = dimensionKind != null ? dimensionKind : DimensionKind.OVERWORLD;
        this.biomeName = biomeName != null ? biomeName : "";
        this.exploredChunks = Math.max(0, exploredChunks);
        this.activeLodLabel = activeLodLabel != null ? activeLodLabel : "LOD0";
        this.backendLabel = backendLabel != null ? backendLabel : "VULKAN";
        this.canTeleport = canTeleport;
        this.undergroundDetected = undergroundDetected;
        this.minimapHudEnabled.set(minimapHudEnabled);
        if (followPlayer.get()) {
            focusX.set(playerX);
            focusY.set(playerY);
            focusZ.set(playerZ);
        }
        notifyUiSync();
    }

    public void setWaypoints(List<WaypointEntry> next) {
        this.waypoints = next != null ? List.copyOf(next) : List.of();
        if (drawerRebuildHook != null) {
            drawerRebuildHook.run();
        }
        notifyUiSync();
    }

    public void setProjectedPins(List<ProjectedPin> next) {
        this.projectedPins = next != null ? List.copyOf(next) : List.of();
    }

    public void applyViewMode(ViewMode mode) {
        Objects.requireNonNull(mode, "mode");
        viewMode.set(mode);
        yawDeg.set(mode.defaultYawDeg());
        pitchDeg.set(mode.defaultPitchDeg());
        zoomBlocks.set(mode.defaultZoomBlocks());
        if (cameraPresetHook != null) {
            cameraPresetHook.accept(mode);
        }
        notifyUiSync();
    }

    public void setLayerMode(LayerMode mode) {
        Objects.requireNonNull(mode, "mode");
        if (layerMode.get() == mode) {
            return;
        }
        layerMode.set(mode);
        if (mode == LayerMode.CUTAWAY) {
            int autoY = clampSliceY((int) Math.floor(playerY) + 5);
            sliceY.set(autoY);
        }
        notifyUiSync();
    }

    public void toggleLayerMode() {
        setLayerMode(layerMode.get() == LayerMode.SURFACE ? LayerMode.CUTAWAY : LayerMode.SURFACE);
    }

    public void setSliceY(int y) {
        sliceY.set(clampSliceY(y));
        notifyUiSync();
    }

    public void snapSliceToPlayer() {
        setSliceY((int) Math.floor(playerY) + 5);
    }

    public void setDrainWater(boolean drained) {
        if (drainWater.get() != drained) {
            drainWater.set(drained);
            notifyUiSync();
        }
    }

    public void toggleDrainWater() {
        setDrainWater(!drainWater.get());
    }

    public void updateCamera(double x, double y, double z, float yaw, float pitch, float zoom, boolean following) {
        focusX.set(x);
        focusY.set(y);
        focusZ.set(z);
        yawDeg.set(normalizeAngle(yaw));
        pitchDeg.set(clamp(pitch, MIN_PITCH_DEG, MAX_PITCH_DEG));
        zoomBlocks.set(clamp(zoom, MIN_ZOOM_BLOCKS, MAX_ZOOM_BLOCKS));
        followPlayer.set(following);
        if (cameraSyncHook != null) {
            cameraSyncHook.run();
        }
        notifyUiSync();
    }

    public void recenterOnPlayer() {
        followPlayer.set(true);
        focusX.set(playerX);
        focusY.set(playerY);
        focusZ.set(playerZ);
        if (recenterHook != null) {
            recenterHook.run();
        }
        notifyUiSync();
    }

    public void focusOnWaypoint(WaypointEntry wp) {
        if (wp == null) {
            return;
        }
        selectedWaypointId.set(wp.id());
        followPlayer.set(false);
        focusX.set((double) wp.x() + 0.5);
        focusY.set((double) wp.y());
        focusZ.set((double) wp.z() + 0.5);
        if (recenterHook != null) {
            recenterHook.run();
        }
        notifyUiSync();
    }

    public void toggleWaypointsDrawer() {
        waypointsDrawerOpen.set(!waypointsDrawerOpen.get());
        notifyUiSync();
    }

    public void setWaypointsDrawerOpen(boolean open) {
        if (waypointsDrawerOpen.get() != open) {
            waypointsDrawerOpen.set(open);
            notifyUiSync();
        }
    }

    public void setDraftWaypointName(String name) {
        draftWaypointName.set(name != null ? name : "");
    }

    public void invokeAddWaypointAtFocus() {
        if (actions == null) {
            return;
        }
        String name = draftWaypointName.get().trim();
        int x = (int) Math.floor(focusX.get());
        int y = (int) Math.floor(focusY.get());
        int z = (int) Math.floor(focusZ.get());
        actions.onAddWaypoint(name, x, y, z);
        draftWaypointName.set("");
        notifyUiSync();
    }

    public void invokeAddWaypointAtPlayer() {
        if (actions == null) {
            return;
        }
        String name = draftWaypointName.get().trim();
        int x = (int) Math.floor(playerX);
        int y = (int) Math.floor(playerY);
        int z = (int) Math.floor(playerZ);
        actions.onAddWaypoint(name, x, y, z);
        draftWaypointName.set("");
        notifyUiSync();
    }

    public void invokeDeleteWaypoint(String id) {
        if (actions != null) {
            actions.onDeleteWaypoint(id);
        }
    }

    public void invokeToggleWaypointVisibility(String id) {
        if (actions != null) {
            actions.onToggleWaypointVisibility(id);
        }
    }

    public void invokeTeleportTo(int x, int y, int z) {
        if (actions != null && canTeleport) {
            actions.onTeleportTo(x, y, z);
        }
    }

    public void invokeToggleMinimapHud() {
        if (actions != null) {
            actions.onToggleMinimapHud();
        } else {
            minimapHudEnabled.set(!minimapHudEnabled.get());
            notifyUiSync();
        }
    }

    public void invokeClose() {
        if (actions != null) {
            actions.onClose();
        }
    }

    private void notifyUiSync() {
        if (uiSyncHook != null) {
            uiSyncHook.run();
        }
    }

    private static int clampSliceY(int y) {
        return Math.max(MIN_SLICE_Y, Math.min(MAX_SLICE_Y, y));
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    private static float normalizeAngle(float deg) {
        float n = deg % 360f;
        if (n > 180f) {
            n -= 360f;
        } else if (n < -180f) {
            n += 360f;
        }
        return n;
    }
}
