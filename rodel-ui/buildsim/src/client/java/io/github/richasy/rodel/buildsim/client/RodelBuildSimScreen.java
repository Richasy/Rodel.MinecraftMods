package io.github.richasy.rodel.buildsim.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.buildsim.core.format.AbpProjectCodec;
import io.github.richasy.rodel.buildsim.core.grammar.CellProposal;
import io.github.richasy.rodel.buildsim.core.grammar.ColumnGridParams;
import io.github.richasy.rodel.buildsim.core.grammar.GrammarPreview;
import io.github.richasy.rodel.buildsim.core.grammar.RoofGenerator;
import io.github.richasy.rodel.buildsim.core.grammar.RoofParams;
import io.github.richasy.rodel.buildsim.core.math.ViewportProjectionMath;
import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.BlockStateSpec;
import io.github.richasy.rodel.buildsim.core.model.BuildClipboard;
import io.github.richasy.rodel.buildsim.core.model.BuildProjectDocument;
import io.github.richasy.rodel.buildsim.core.model.FloorSpec;
import io.github.richasy.rodel.buildsim.core.model.MaterialRole;
import io.github.richasy.rodel.buildsim.core.model.MaterialRoleBinding;
import io.github.richasy.rodel.buildsim.core.model.PlacedCell;
import io.github.richasy.rodel.buildsim.core.model.SceneComponent;
import io.github.richasy.rodel.buildsim.core.model.SceneDomain;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;
import io.github.richasy.rodel.buildsim.core.model.SymmetryEngine;
import io.github.richasy.rodel.buildsim.core.model.TerrainContract;
import io.github.richasy.rodel.buildsim.core.tools.BuildTool;
import io.github.richasy.rodel.buildsim.core.tools.PlacementDragGuard;
import io.github.richasy.rodel.buildsim.core.tools.SelectionOperations;
import io.github.richasy.rodel.buildsim.core.tools.ShapeOperations;
import io.github.richasy.rodel.buildsim.core.ui.BuildSimState;
import io.github.richasy.rodel.buildsim.core.ui.BuildSimView;
import io.github.richasy.rodel.buildsim.mc.BlockStateCodec;
import io.github.richasy.rodel.buildsim.mc.BuildSimNetworking;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.InputMapper;
import io.github.richasy.rodel.ui.mc.api.RodelScreen;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Transparent non-pausing Living Game UI studio screen for the complete Rodel BuildSim modeling
 * viewport: full 9-tool building toolkit, WorldEdit selection operations, Axiom/Effortless-style
 * interactive 3D voxel raycasting, symmetry mirroring, searchable Block Picker, hotbar palette,
 * and keyboard shortcut routing.
 */
public final class RodelBuildSimScreen extends RodelScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelBuildSim");
    private static final List<String> CHROME_PANEL_IDS = List.of(
        "buildsim-header-card",
        "buildsim-toolbar",
        "buildsim-toolbox",
        "buildsim-inspector",
        "buildsim-bottom-dock"
    );

    private enum ViewportDrag {
        NONE,
        FREE_LOOK,
        ORBIT,
        PAN,
        RIGHT_PENDING,
        RIGHT_PAN_PENDING,
        MIDDLE_PENDING,
        LEFT_ORBIT_PENDING,
        PLACE_DRAG_ARMED,
        ERASE_DRAG_ARMED,
        PLACE_DRAG,
        ERASE_DRAG
    }

    private enum PendingSnapshotKind {
        COPY,
        STACK
    }

    private @Nullable BuildSimState state;
    private ViewportDrag viewportDrag = ViewportDrag.NONE;
    private double pressStartX;
    private double pressStartY;
    private double lastMouseX;
    private double lastMouseY;
    private boolean hasPointerPos;
    private VoxelRaycaster.@Nullable Hit lastHit;
    private VoxelRaycaster.@Nullable Hit rightPressHit;
    private boolean rightPressShift;
    private boolean rightPressAlt;
    private int strokeSequence;
    private int activeStrokeId;
    private int placeDragLockedY;
    private double placeDragPlaneY;
    private Direction dragClickedFace = Direction.UP;
    private BlockStateSpec dragResolvedMaterial = BlockStateSpec.AIR;
    private long dragArmStartNanos;
    private @Nullable BlockPos3i dragLastCell;
    private final Set<BlockPos3i> dragVisitedCells = new HashSet<>();
    private boolean crosshairMouseGrabbed;
    private @Nullable Path lastSavedAbpPath;
    private int snapshotSeq;
    private final Map<Integer, PendingSnapshotKind> pendingSnapshots = new HashMap<>();
    private final Set<Integer> heldNavKeys = new HashSet<>();
    private boolean awaitingInitialSiteSync;
    private boolean pendingRefocusOnSync;
    private boolean pendingRecenterToolsOnSync;

    public RodelBuildSimScreen(@Nullable Screen parent) {
        super(Component.translatable("rodel_buildsim.title"), parent);
    }

    public @Nullable BuildSimState state() {
        return state;
    }

    public @Nullable Path lastSavedAbpPath() {
        return lastSavedAbpPath;
    }

    public boolean isCrosshairAimActive() {
        return state != null
            && state.aimMode().get() == BuildSimState.AimMode.CROSSHAIR
            && !state.blockPickerOpen().get()
            && !host.capturesTextInput();
    }

    /**
     * Invoked by {@link io.github.richasy.rodel.buildsim.client.mixin.MouseHandlerMixin} to route
     * grabbed relative mouse motion directly into the modeling camera in Crosshair Precision Aim
     * mode using Minecraft's own mouse sensitivity and invert-Y settings.
     */
    public static boolean consumeCrosshairLook(@Nullable Minecraft mc, double rawDx, double rawDy) {
        if (mc == null || mc.gui == null || !(mc.gui.screen() instanceof RodelBuildSimScreen screen)) {
            return false;
        }
        if (!screen.isCrosshairAimActive()) {
            return false;
        }
        if (Math.abs(rawDx) > 1e-6 || Math.abs(rawDy) > 1e-6) {
            double sens = mc.options.sensitivity().get() * 0.6 + 0.2;
            double factor = sens * sens * sens * 8.0 * 0.15;
            double invert = mc.options.invertMouseY().get() ? -1.0 : 1.0;
            ModelingCameraController.get().freeLookCrosshair(rawDx * factor, rawDy * factor * invert);
            if (screen.width > 0 && screen.height > 0) {
                screen.updateHoverAndInteractivePreview(screen.width * 0.5, screen.height * 0.5);
            }
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        if (state == null) {
            SiteBox initialBox = resolveInitialSiteBox();
            BlockPos3i origin = new BlockPos3i(
                (int) Math.floor(initialBox.centerX()) - 4,
                initialBox.min().y() + 1,
                (int) Math.floor(initialBox.centerZ()) - 4
            );
            state = new BuildSimState(buildStrings(), new ScreenActions(), initialBox, origin);
            state.setBlockCatalog(ClientBlockCatalog.loadForActiveLanguage(minecraft));
            if (RodelBuildSimClient.studioCache() != null) {
                restoreStudioCache(state);
            } else {
                syncInitialHotbarFromPlayer(state);
            }
            state.setCameraModeSilent(ModelingCameraController.get().cameraMode());
            ModelingCameraController.get().enter(initialBox);
            ModelingCameraController.get().setProjectionMode(state.projectionMode().get());
            ModelingCameraController.get().setCameraMode(state.cameraMode().get());
            awaitingInitialSiteSync = true;
            sendOpenSite(initialBox, BuildSimNetworking.SiteRequestMode.OPEN_OR_RESUME);
            syncWorldOverlay();
        } else if (!ModelingCameraController.get().isActive()) {
            ModelingCameraController.get().enter(state.siteBox().get());
            syncWorldOverlay();
        }
        super.init();
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        if (state == null) {
            SiteBox box = resolveInitialSiteBox();
            BlockPos3i origin = new BlockPos3i(box.min().x() + 12, box.min().y() + 1, box.min().z() + 12);
            state = new BuildSimState(buildStrings(), new ScreenActions(), box, origin);
        }
        return BuildSimView.compose(state, logicalWidth, logicalHeight);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        if (minecraft != null && minecraft.level != null) {
            return;
        }
        super.extractBackground(graphics);
    }

    @Override
    public void tick() {
        super.tick();
        if (state == null) {
            return;
        }
        if (state.blockPickerOpen().get()
            || host.capturesTextInput()
            || (minecraft != null && !minecraft.isWindowActive())) {
            if (state.aimMode().get() == BuildSimState.AimMode.CROSSHAIR
                && (state.blockPickerOpen().get() || host.capturesTextInput() || crosshairMouseGrabbed)) {
                exitCrosshairMode();
            }
            if (!heldNavKeys.isEmpty()) {
                heldNavKeys.clear();
                ModelingCameraController.get().clearFlyInput();
            }
            if (isPlaceOrEraseDragState(viewportDrag)) {
                endPlaceDrag();
            }
        } else {
            if (state.aimMode().get() == BuildSimState.AimMode.CROSSHAIR
                && crosshairMouseGrabbed
                && minecraft != null
                && !minecraft.mouseHandler.isMouseGrabbed()) {
                exitCrosshairMode();
            }
            pushCameraFlyInput();
        }
        if (isCrosshairAimActive()) {
            if (this.width > 0 && this.height > 0) {
                updateHoverAndInteractivePreview(this.width * 0.5, this.height * 0.5);
            }
        } else if (hasPointerPos && !state.blockPickerOpen().get()) {
            if ((viewportDrag == ViewportDrag.PLACE_DRAG || viewportDrag == ViewportDrag.ERASE_DRAG)
                && !heldNavKeys.isEmpty()) {
                continuePlaceDrag(lastMouseX, lastMouseY);
            } else if (!isPlaceOrEraseDragState(viewportDrag)) {
                updateHoverAndInteractivePreview(lastMouseX, lastMouseY);
            }
        }
        syncWorldOverlay();
        state.updateRuntimeMetrics(
            BuildSimWorldRenderer.lastConflictCount(),
            state.committedCellCount().get(),
            state.undoCount().get(),
            state.redoCount().get(),
            resolveBackendLabel(),
            state.domainCounts().get()
        );
    }

    public void onServerSessionSync(BuildSimNetworking.SessionSyncPayload sync) {
        if (state == null) {
            return;
        }
        SiteBox previousBox = state.siteBox().get();
        SiteBox syncedBox = sync.toSiteBox();
        state.updateSiteBox(syncedBox, syncedBox.min().y() + 1);
        boolean boxChanged = !syncedBox.equals(previousBox);
        if (awaitingInitialSiteSync) {
            awaitingInitialSiteSync = false;
            if (boxChanged) {
                ModelingCameraController.get().focusOn(syncedBox, true);
                state.recenterToolsIfOutside(syncedBox);
            }
        } else if (pendingRefocusOnSync) {
            pendingRefocusOnSync = false;
            ModelingCameraController.get().focusOn(syncedBox, false);
            if (pendingRecenterToolsOnSync) {
                pendingRecenterToolsOnSync = false;
                state.recenterToolsOnSite(syncedBox);
            } else if (boxChanged) {
                state.recenterToolsIfOutside(syncedBox);
            }
        } else if (boxChanged) {
            state.recenterToolsIfOutside(syncedBox);
        }
        Map<SceneDomain, Integer> counts = new EnumMap<>(SceneDomain.class);
        SceneDomain[] domains = SceneDomain.values();
        int[] raw = sync.domainCounts();
        for (int i = 0; i < domains.length; i++) {
            counts.put(domains[i], i < raw.length ? raw[i] : 0);
        }
        state.updateRuntimeMetrics(
            BuildSimWorldRenderer.lastConflictCount(),
            sync.committedCellCount(),
            sync.undoCount(),
            sync.redoCount(),
            resolveBackendLabel(),
            counts
        );
        if (sync.statusMessage() != null && !sync.statusMessage().isBlank()) {
            state.setStatusMessage(sync.statusMessage());
        }
        syncWorldOverlay();
    }

    public void onServerSelectionSnapshot(BuildSimNetworking.SelectionSnapshotResponsePayload payload) {
        PendingSnapshotKind kind = pendingSnapshots.remove(payload.requestId());
        if (state == null || kind == null) {
            return;
        }
        if (!payload.ok()) {
            state.setStatusMessage(payload.message());
            return;
        }
        SiteBox box = payload.toSelectionBox();
        Map<BlockPos3i, BlockStateSpec> cells = new HashMap<>(payload.cells().size());
        for (BuildSimNetworking.CellEdit edit : payload.cells()) {
            cells.put(edit.pos(), edit.state());
        }
        if (kind == PendingSnapshotKind.COPY) {
            BuildClipboard clip = BuildClipboard.capture(box, cells, false);
            state.setClipboard(clip);
            state.setStatusMessage(
                Component.translatable("rodel_buildsim.status.copied", clip.localCells().size()).getString()
            );
        } else if (kind == PendingSnapshotKind.STACK) {
            List<CellProposal> stacked = SelectionOperations.stack(
                box,
                cells,
                state.stackDirection().get(),
                state.stackRepeatCount().get(),
                state.stackSkipAir().get(),
                BuildSimNetworking.MAX_BATCH_EDITS
            );
            submitBatch("Stack " + state.stackDirection().get().label(), stacked);
        }
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        super.mouseMoved(mouseX, mouseY);
        if (isCrosshairAimActive()) {
            if (this.width > 0 && this.height > 0) {
                updateHoverAndInteractivePreview(this.width * 0.5, this.height * 0.5);
            }
            return;
        }
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        hasPointerPos = true;
        if (state != null && !state.blockPickerOpen().get()) {
            updateHoverAndInteractivePreview(mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (isCrosshairAimActive()) {
            return handleCrosshairMouseClicked(event);
        }
        lastMouseX = event.x();
        lastMouseY = event.y();
        hasPointerPos = true;

        float lx = (float) (event.x() / RodelScreenHost.DESIGN_SCALE);
        float ly = (float) (event.y() / RodelScreenHost.DESIGN_SCALE);

        if (state != null && state.blockPickerOpen().get()) {
            if (host.mouseClicked(event)) {
                return true;
            }
            if (!isInsideNode("buildsim-block-picker", lx, ly) && !isInsideNode("buildsim-bottom-dock", lx, ly)) {
                state.closeBlockPicker();
            }
            return true;
        }

        if (host.mouseClicked(event)) {
            viewportDrag = ViewportDrag.NONE;
            return true;
        }
        if (isOverUiChrome(lx, ly)) {
            viewportDrag = ViewportDrag.NONE;
            return true;
        }

        int coreBtn = InputMapper.toCoreMouseButton(event.button());
        pressStartX = event.x();
        pressStartY = event.y();
        boolean shift = event.hasShiftDown() || (minecraft != null && minecraft.hasShiftDown());
        boolean alt = event.hasAltDown() || (minecraft != null && minecraft.hasAltDown());

        if (coreBtn == 1) {
            updateHoverAndInteractivePreview(event.x(), event.y());
            rightPressHit = lastHit;
            rightPressShift = shift;
            rightPressAlt = alt;
            if (shift) {
                viewportDrag = ViewportDrag.RIGHT_PAN_PENDING;
                pushCameraFlyInput();
            } else {
                viewportDrag = ViewportDrag.RIGHT_PENDING;
            }
            return true;
        }
        if (coreBtn == 2) {
            viewportDrag = ViewportDrag.MIDDLE_PENDING;
            return true;
        }
        if (coreBtn == 0) {
            if (alt) {
                if (lastHit != null) {
                    BlockPos3i pivot = lastHit.groundPlaneFallback() ? lastHit.adjacentPos() : lastHit.hitPos();
                    ModelingCameraController.get().alignOrbitDepthTo(pivot.x() + 0.5, pivot.y() + 0.5, pivot.z() + 0.5);
                }
                viewportDrag = ViewportDrag.ORBIT;
                return true;
            }
            if (state != null) {
                updateHoverAndInteractivePreview(event.x(), event.y());
                BuildTool tool = state.activeTool().get();
                if ((tool == BuildTool.COLUMN_GRID || tool == BuildTool.ROOF) && !shift) {
                    viewportDrag = ViewportDrag.LEFT_ORBIT_PENDING;
                    return true;
                }
                if (tool == BuildTool.PLACE) {
                    beginPlaceOrEraseDrag(shift);
                } else {
                    handleLeftViewportClick(shift);
                }
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean handleCrosshairMouseClicked(MouseButtonEvent event) {
        if (state == null || this.width <= 0 || this.height <= 0) {
            return true;
        }
        double cx = this.width * 0.5;
        double cy = this.height * 0.5;
        updateHoverAndInteractivePreview(cx, cy);
        int coreBtn = InputMapper.toCoreMouseButton(event.button());
        boolean shift = event.hasShiftDown() || (minecraft != null && minecraft.hasShiftDown());
        boolean alt = event.hasAltDown() || (minecraft != null && minecraft.hasAltDown());

        if (coreBtn == 2) {
            performEyedropperAtHover();
            return true;
        }
        if (coreBtn == 0) {
            handleLeftViewportClick(shift);
            updateHoverAndInteractivePreview(cx, cy);
            return true;
        }
        if (coreBtn == 1) {
            handleRightViewportClick(lastHit, shift, alt);
            updateHoverAndInteractivePreview(cx, cy);
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (isCrosshairAimActive()) {
            return true;
        }
        lastMouseX = event.x();
        lastMouseY = event.y();
        hasPointerPos = true;

        if (viewportDrag == ViewportDrag.PLACE_DRAG_ARMED || viewportDrag == ViewportDrag.ERASE_DRAG_ARMED) {
            tryPromoteArmedPlaceDrag(event.x(), event.y());
            return true;
        }
        if (viewportDrag == ViewportDrag.PLACE_DRAG || viewportDrag == ViewportDrag.ERASE_DRAG) {
            continuePlaceDrag(event.x(), event.y());
            return true;
        }
        if (viewportDrag == ViewportDrag.RIGHT_PAN_PENDING) {
            if (PlacementDragGuard.exceedsRightClickThreshold(event.x() - pressStartX, event.y() - pressStartY)) {
                rightPressHit = null;
                viewportDrag = ViewportDrag.PAN;
            } else {
                return true;
            }
        }
        if (viewportDrag == ViewportDrag.RIGHT_PENDING) {
            if (PlacementDragGuard.exceedsRightClickThreshold(event.x() - pressStartX, event.y() - pressStartY)) {
                rightPressHit = null;
                boolean freeMode = state != null && state.cameraMode().get() == BuildSimState.CameraMode.FREE;
                viewportDrag = freeMode ? ViewportDrag.FREE_LOOK : ViewportDrag.ORBIT;
            } else {
                return true;
            }
        }
        if (viewportDrag == ViewportDrag.MIDDLE_PENDING) {
            double distSq = (event.x() - pressStartX) * (event.x() - pressStartX)
                + (event.y() - pressStartY) * (event.y() - pressStartY);
            if (distSq > 16.0) {
                viewportDrag = ViewportDrag.PAN;
            } else {
                return true;
            }
        }
        if (viewportDrag == ViewportDrag.LEFT_ORBIT_PENDING) {
            double distSq = (event.x() - pressStartX) * (event.x() - pressStartX)
                + (event.y() - pressStartY) * (event.y() - pressStartY);
            if (distSq > 16.0) {
                boolean freeMode = state != null && state.cameraMode().get() == BuildSimState.CameraMode.FREE;
                viewportDrag = freeMode ? ViewportDrag.FREE_LOOK : ViewportDrag.ORBIT;
            } else {
                return true;
            }
        }
        if (viewportDrag == ViewportDrag.FREE_LOOK) {
            ModelingCameraController.get().freeLook(dx, dy);
            return true;
        }
        if (viewportDrag == ViewportDrag.ORBIT) {
            ModelingCameraController.get().orbit(dx, dy);
            return true;
        }
        if (viewportDrag == ViewportDrag.PAN) {
            ModelingCameraController.get().pan(dx, dy);
            return true;
        }
        return host.mouseDragged(event) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (isCrosshairAimActive()) {
            viewportDrag = ViewportDrag.NONE;
            return true;
        }
        int coreBtn = InputMapper.toCoreMouseButton(event.button());
        if (isPlaceOrEraseDragState(viewportDrag)) {
            if (coreBtn == 0) {
                endPlaceDrag();
                updateHoverAndInteractivePreview(event.x(), event.y());
            }
            return true;
        }
        if (viewportDrag == ViewportDrag.RIGHT_PAN_PENDING) {
            if (coreBtn == 1) {
                VoxelRaycaster.Hit captured = rightPressHit;
                boolean capturedAlt = rightPressAlt;
                rightPressHit = null;
                rightPressShift = false;
                rightPressAlt = false;
                viewportDrag = ViewportDrag.NONE;
                handleRightViewportClick(captured, true, capturedAlt);
                updateHoverAndInteractivePreview(event.x(), event.y());
            }
            return true;
        }
        if (viewportDrag == ViewportDrag.RIGHT_PENDING) {
            if (coreBtn == 1) {
                VoxelRaycaster.Hit captured = rightPressHit;
                boolean capturedShift = rightPressShift;
                boolean capturedAlt = rightPressAlt;
                rightPressHit = null;
                rightPressShift = false;
                rightPressAlt = false;
                viewportDrag = ViewportDrag.NONE;
                handleRightViewportClick(captured, capturedShift, capturedAlt);
                updateHoverAndInteractivePreview(event.x(), event.y());
            }
            return true;
        }
        if (viewportDrag == ViewportDrag.MIDDLE_PENDING) {
            if (coreBtn == 2) {
                viewportDrag = ViewportDrag.NONE;
                updateHoverAndInteractivePreview(event.x(), event.y());
                performEyedropperAtHover();
            }
            return true;
        }
        if (viewportDrag != ViewportDrag.NONE) {
            viewportDrag = ViewportDrag.NONE;
            return true;
        }
        return host.mouseReleased(event) || super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (isCrosshairAimActive()) {
            if (state != null && state.activeTool().get() == BuildTool.BRUSH && minecraft != null && minecraft.hasAltDown()) {
                int delta = scrollY > 0 ? 1 : -1;
                state.setBrushRadius(state.brushRadius().get() + delta);
            } else {
                ModelingCameraController.get().zoom(scrollY, minecraft != null && minecraft.hasControlDown());
            }
            if (this.width > 0 && this.height > 0) {
                updateHoverAndInteractivePreview(this.width * 0.5, this.height * 0.5);
            }
            return true;
        }
        if (host.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            return true;
        }
        float lx = (float) (mouseX / RodelScreenHost.DESIGN_SCALE);
        float ly = (float) (mouseY / RodelScreenHost.DESIGN_SCALE);
        if ((state != null && state.blockPickerOpen().get()) || isOverUiChrome(lx, ly)) {
            return true;
        }
        if (state != null && state.activeTool().get() == BuildTool.BRUSH && minecraft != null && minecraft.hasAltDown()) {
            int delta = scrollY > 0 ? 1 : -1;
            state.setBrushRadius(state.brushRadius().get() + delta);
            updateHoverAndInteractivePreview(mouseX, mouseY);
            return true;
        }
        ModelingCameraController.get().zoom(scrollY, minecraft != null && minecraft.hasControlDown());
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int coreKey = InputMapper.toCoreKeyCode(event.key());
        int mods = InputMapper.toCoreModifiers(event.modifiers());
        boolean ctrl = (mods & (KeyCode.MOD_CONTROL | KeyCode.MOD_SUPER)) != 0;
        boolean shift = (mods & KeyCode.MOD_SHIFT) != 0;

        if (state != null && state.blockPickerOpen().get()) {
            if (coreKey == KeyCode.ESCAPE) {
                state.closeBlockPicker();
                uiRoot().focus(null);
                return true;
            }
            if (super.keyPressed(event)) {
                return true;
            }
            if (!host.capturesTextInput()) {
                if (coreKey == KeyCode.G) {
                    state.closeBlockPicker();
                    return true;
                }
                int digitIndex = digitSlotIndex(coreKey);
                if (digitIndex >= 0) {
                    state.selectHotbarSlot(digitIndex);
                    return true;
                }
            }
            return false;
        }

        if (state != null && !state.blockPickerOpen().get()) {
            UiNode<?> focused = uiRoot().focusedNode();
            if (focused != null && "buildsim-picker-search".equals(focused.id())) {
                uiRoot().focus(null);
            }
            if (!host.capturesTextInput() && coreKey == KeyCode.ESCAPE && state.aimMode().get() == BuildSimState.AimMode.CROSSHAIR) {
                exitCrosshairMode();
                return true;
            }
            if (!host.capturesTextInput() && coreKey == KeyCode.TAB) {
                if (focused != null) {
                    uiRoot().focus(null);
                }
                state.toggleAimMode();
                return true;
            }
            if (!host.capturesTextInput() && isFlyModifierKey(event.key())) {
                pushCameraFlyInput();
                return true;
            }
            if (!host.capturesTextInput() && isCameraNavKey(coreKey)) {
                if (focused != null) {
                    uiRoot().focus(null);
                }
                heldNavKeys.add(coreKey);
                pushCameraFlyInput();
                return true;
            }
        }

        if (super.keyPressed(event)) {
            return true;
        }
        if (state == null || host.capturesTextInput()) {
            return false;
        }

        if (RodelBuildSimClient.KEY_TOGGLE_VIEWPORT != null
            && RodelBuildSimClient.KEY_TOGGLE_VIEWPORT.matches(event)) {
            onClose();
            return true;
        }

        if (ctrl) {
            if (coreKey == KeyCode.Z) {
                if (shift) {
                    state.invokeRedo();
                } else {
                    state.invokeUndo();
                }
                return true;
            }
            if (coreKey == KeyCode.Y) {
                state.invokeRedo();
                return true;
            }
            if (coreKey == KeyCode.C) {
                state.invokeSelectionCopy();
                return true;
            }
            if (coreKey == KeyCode.V) {
                if (state.clipboard().get().isPresent()) {
                    state.selectTool(BuildTool.PASTE);
                }
                return true;
            }
        }

        // Number keys 1..9: Bottom 9-slot Block Hotbar (matching Minecraft muscle memory).
        int digitIndex = digitSlotIndex(coreKey);
        if (digitIndex >= 0) {
            state.selectHotbarSlot(digitIndex);
            return true;
        }

        return switch (coreKey) {
            case KeyCode.V -> {
                state.selectTool(BuildTool.SELECT);
                yield true;
            }
            case KeyCode.B -> {
                state.selectTool(BuildTool.PLACE);
                yield true;
            }
            case KeyCode.L -> {
                state.selectTool(BuildTool.LINE_WALL);
                yield true;
            }
            case KeyCode.C -> {
                state.selectTool(BuildTool.BOX);
                yield true;
            }
            case KeyCode.U -> {
                state.selectTool(BuildTool.BRUSH);
                yield true;
            }
            case KeyCode.I -> {
                state.selectTool(BuildTool.EYEDROPPER);
                yield true;
            }
            case KeyCode.T -> {
                state.selectTool(BuildTool.COLUMN_GRID);
                yield true;
            }
            case KeyCode.O -> {
                state.selectTool(BuildTool.ROOF);
                yield true;
            }
            case KeyCode.Y -> {
                state.selectTool(BuildTool.PASTE);
                yield true;
            }
            case KeyCode.G -> {
                openPickerAndFocusSearch(BuildSimState.PickerTarget.ACTIVE_SLOT);
                yield true;
            }
            case KeyCode.M -> {
                state.cycleSymmetryMode();
                yield true;
            }
            case KeyCode.P -> {
                BuildSimState.ProjectionMode next = state.projectionMode().get() == BuildSimState.ProjectionMode.PERSPECTIVE
                    ? BuildSimState.ProjectionMode.ORTHOGRAPHIC
                    : BuildSimState.ProjectionMode.PERSPECTIVE;
                state.setProjectionMode(next);
                yield true;
            }
            case KeyCode.R -> {
                if (state.activeTool().get() == BuildTool.PASTE) {
                    state.rotatePasteClockwise();
                } else if (state.activeTool().get() == BuildTool.ROOF) {
                    RoofParams r = state.roofParams().get();
                    state.updateRoofParams(r.withQuarterTurns(r.quarterTurns() + 1));
                } else {
                    state.rotatePlaceFacingClockwise(toPlaceFacing(horizontalDirectionFromYaw(ModelingCameraController.get().yawDeg())));
                    refreshCurrentHoverPreview();
                }
                yield true;
            }
            case KeyCode.Q -> {
                state.cyclePlaceHalf();
                refreshCurrentHoverPreview();
                yield true;
            }
            case KeyCode.E -> {
                state.cyclePlaceVerticalAxis();
                refreshCurrentHoverPreview();
                yield true;
            }
            case KeyCode.X -> {
                if (state.activeTool().get() == BuildTool.PASTE) {
                    state.togglePasteFlipX();
                } else {
                    state.togglePlaceOpen();
                    refreshCurrentHoverPreview();
                }
                yield true;
            }
            case KeyCode.Z -> {
                if (state.activeTool().get() == BuildTool.PASTE) {
                    state.togglePasteFlipZ();
                    yield true;
                }
                yield false;
            }
            case KeyCode.F -> {
                if (state.selectionBox() != null) {
                    state.invokeSelectionFill();
                    yield true;
                }
                yield false;
            }
            case KeyCode.H -> {
                if (state.selectionBox() != null) {
                    state.invokeSelectionReplace();
                    yield true;
                }
                yield false;
            }
            case KeyCode.K -> {
                if (state.selectionBox() != null) {
                    state.invokeSelectionFlatten();
                    yield true;
                }
                yield false;
            }
            case KeyCode.DELETE, KeyCode.BACKSPACE -> {
                if (state.selectionBox() != null) {
                    state.invokeSelectionClear();
                    yield true;
                }
                yield false;
            }
            case KeyCode.ENTER, KeyCode.KP_ENTER -> {
                state.invokeCommitPreview();
                yield true;
            }
            default -> false;
        };
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        int coreKey = InputMapper.toCoreKeyCode(event.key());
        if (heldNavKeys.remove(coreKey) || isFlyModifierKey(event.key())) {
            pushCameraFlyInput();
        }
        return super.keyReleased(event);
    }

    private static boolean isCameraNavKey(int coreKey) {
        return coreKey == KeyCode.W
            || coreKey == KeyCode.S
            || coreKey == KeyCode.A
            || coreKey == KeyCode.D
            || coreKey == KeyCode.SPACE
            || coreKey == KeyCode.UP
            || coreKey == KeyCode.DOWN
            || coreKey == KeyCode.LEFT
            || coreKey == KeyCode.RIGHT;
    }

    private static boolean isFlyModifierKey(int glfwKey) {
        return glfwKey == InputConstants.KEY_LSHIFT
            || glfwKey == InputConstants.KEY_RSHIFT
            || glfwKey == InputConstants.KEY_LCONTROL
            || glfwKey == InputConstants.KEY_RCONTROL
            || glfwKey == InputConstants.KEY_LALT
            || glfwKey == InputConstants.KEY_RALT;
    }

    private void pushCameraFlyInput() {
        double forward = 0.0;
        if (heldNavKeys.contains(KeyCode.W) || heldNavKeys.contains(KeyCode.UP)) {
            forward += 1.0;
        }
        if (heldNavKeys.contains(KeyCode.S) || heldNavKeys.contains(KeyCode.DOWN)) {
            forward -= 1.0;
        }
        double strafe = 0.0;
        if (heldNavKeys.contains(KeyCode.D) || heldNavKeys.contains(KeyCode.RIGHT)) {
            strafe += 1.0;
        }
        if (heldNavKeys.contains(KeyCode.A) || heldNavKeys.contains(KeyCode.LEFT)) {
            strafe -= 1.0;
        }
        double vertical = 0.0;
        if (heldNavKeys.contains(KeyCode.SPACE)) {
            vertical += 1.0;
        }
        if (minecraft != null
            && minecraft.hasShiftDown()
            && viewportDrag != ViewportDrag.PAN
            && viewportDrag != ViewportDrag.RIGHT_PAN_PENDING) {
            vertical -= 1.0;
        }
        boolean boost = minecraft != null && minecraft.hasControlDown();
        boolean slow = minecraft != null && minecraft.hasAltDown() && viewportDrag != ViewportDrag.ORBIT;
        ModelingCameraController.get().setFlyInput(forward, strafe, vertical, boost, slow);
    }

    private void syncInitialHotbarFromPlayer(BuildSimState target) {
        if (minecraft == null || minecraft.player == null) {
            return;
        }
        List<BlockStateSpec> playerSlots = ClientBlockCatalog.readPlayerHotbar(minecraft);
        boolean hasAnyBlock = false;
        for (BlockStateSpec spec : playerSlots) {
            if (!spec.isAir()) {
                hasAnyBlock = true;
                break;
            }
        }
        if (!hasAnyBlock) {
            return;
        }
        target.setAllHotbarSlots(playerSlots);
        int heldSlot = minecraft.player.getInventory().getSelectedSlot();
        if (heldSlot >= 0 && heldSlot < playerSlots.size() && !playerSlots.get(heldSlot).isAir()) {
            target.selectHotbarSlot(heldSlot);
        }
    }

    public void openPickerAndFocusSearch(BuildSimState.PickerTarget target) {
        if (state == null) {
            return;
        }
        if (state.aimMode().get() == BuildSimState.AimMode.CROSSHAIR) {
            exitCrosshairMode();
        }
        heldNavKeys.clear();
        ModelingCameraController.get().clearFlyInput();
        state.openBlockPicker(target);
        UiNode<?> searchNode = uiRoot().findById("buildsim-picker-search");
        if (searchNode != null) {
            uiRoot().focus(searchNode);
        }
    }

    @Override
    public void removed() {
        exitCrosshairMode();
        endPlaceDrag();
        rightPressHit = null;
        heldNavKeys.clear();
        if (state != null) {
            state.closeViewBindings();
            RodelBuildSimClient.updateStudioCache(new RodelBuildSimClient.StudioCache(
                state.activeTool().get(),
                state.hotbarSlots().get(),
                state.activeHotbarSlot().get(),
                state.selectionPos1().get().orElse(null),
                state.selectionPos2().get().orElse(null),
                state.clipboard().get().orElse(null),
                state.symmetryMode().get(),
                state.placeMode().get(),
                state.placeFacing().get(),
                state.placeHalf().get(),
                state.placeOpen().get()
            ));
        }
        ModelingCameraController.get().exit();
        BuildSimWorldRenderer.updateOverlay(BuildSimWorldRenderer.OverlayConfig.disabled());
        super.removed();
    }

    @Override
    protected String inspectorTelemetry() {
        int ghosts = BuildSimWorldRenderer.lastRenderedGhostCells();
        int conflicts = BuildSimWorldRenderer.lastConflictCount();
        String tool = state != null ? state.activeTool().get().id() : "none";
        return "RodelBuildSimScreen · tool=" + tool + " · ghosts=" + ghosts + " · conflicts=" + conflicts
            + " · proj=" + ModelingCameraController.get().projectionMode();
    }

    // ---- Interactive Voxel Tools ----

    public void executeWallBetween(BlockPos3i start, BlockPos3i end) {
        if (state == null) {
            return;
        }
        BlockStateSpec mat = orientedActiveBlock(Direction.UP);
        List<CellProposal> raw = state.lineWallMode().get() == BuildSimState.LineWallMode.WALL
            ? ShapeOperations.wall(start, end, state.wallHeight().get(), mat)
            : ShapeOperations.line3d(start, end, mat);
        submitBatch(
            state.lineWallMode().get() == BuildSimState.LineWallMode.WALL ? "Wall" : "3D Line",
            applySymmetry(raw)
        );
    }

    public void executeBoxBetween(BlockPos3i cornerA, BlockPos3i cornerB) {
        if (state == null) {
            return;
        }
        List<CellProposal> raw = ShapeOperations.box(cornerA, cornerB, state.boxFillStyle().get(), orientedActiveBlock(Direction.UP));
        submitBatch("Box " + state.boxFillStyle().get().name(), applySymmetry(raw));
    }

    public void executeBrushAt(BlockPos3i center) {
        if (state == null) {
            return;
        }
        executeBrushWithActionAt(center, state.brushAction().get());
    }

    private void executeBrushWithActionAt(BlockPos3i center, BuildTool.BrushAction action) {
        if (state == null || minecraft == null || minecraft.level == null || action == null) {
            return;
        }
        List<CellProposal> raw = ShapeOperations.brush(
            center,
            state.brushShape().get(),
            state.brushRadius().get(),
            action,
            state.brushMask().get(),
            state.brushTargetBlockId().get(),
            orientedActiveBlock(Direction.UP),
            this::sampleClientWorld
        );
        submitBatch("Brush " + state.brushShape().get().name(), applySymmetry(raw));
    }

    public void executePasteAt(BlockPos3i anchor) {
        if (state == null) {
            return;
        }
        BuildClipboard clip = state.clipboard().get().orElse(null);
        if (clip == null || clip.isEmpty()) {
            state.setStatusMessage(state.strings().get("rodel_buildsim.clipboard.empty"));
            return;
        }
        List<CellProposal> raw = clip.materialize(
            anchor,
            state.pasteQuarterTurns().get(),
            state.pasteFlipX().get(),
            state.pasteFlipZ().get(),
            state.pasteSkipAir().get()
        );
        submitBatch("Paste", applySymmetry(raw));
    }

    private void handleLeftViewportClick(boolean shift) {
        if (state == null || lastHit == null) {
            return;
        }
        VoxelRaycaster.Hit hit = lastHit;
        BuildTool tool = state.activeTool().get();
        switch (tool) {
            case SELECT -> {
                BlockPos3i pos = hit.groundPlaneFallback() ? hit.adjacentPos() : hit.hitPos();
                if (shift) {
                    state.setSelectionPos2(pos);
                } else {
                    state.setSelectionPos1(pos);
                }
            }
            case PLACE -> {
                boolean lmbBreaks = state.placeMode().get() == BuildTool.PlaceMode.MC_STANDARD;
                if (lmbBreaks && !hit.groundPlaneFallback()) {
                    List<CellProposal> breakEdit = List.of(new CellProposal(hit.hitPos(), BlockStateSpec.AIR, "break"));
                    submitBatch("Break", applySymmetry(breakEdit));
                } else if (!lmbBreaks) {
                    BlockStateCodec.PlacementResult resolved = resolveActiveBlockPlacement(hit);
                    String tag = resolved.replacingClicked() ? "replace" : "place";
                    List<CellProposal> placeEdit = List.of(new CellProposal(resolved.targetPos(), resolved.state(), tag));
                    submitBatch("Place", applySymmetry(placeEdit));
                }
            }
            case LINE_WALL -> {
                BlockPos3i target = hit.adjacentPos();
                BlockPos3i anchor = state.shapeAnchor().get().orElse(null);
                if (anchor == null) {
                    state.setShapeAnchor(target);
                } else {
                    executeWallBetween(anchor, target);
                    state.setShapeAnchor(null);
                }
            }
            case BOX -> {
                BlockPos3i target = hit.adjacentPos();
                BlockPos3i anchor = state.shapeAnchor().get().orElse(null);
                if (anchor == null) {
                    state.setShapeAnchor(target);
                } else {
                    executeBoxBetween(anchor, target);
                    state.setShapeAnchor(null);
                }
            }
            case BRUSH -> {
                BlockPos3i center = state.brushAction().get() == BuildTool.BrushAction.ADD && !hit.groundPlaneFallback()
                    ? hit.adjacentPos()
                    : (hit.groundPlaneFallback() ? hit.adjacentPos() : hit.hitPos());
                executeBrushAt(center);
            }
            case EYEDROPPER -> performEyedropperAtHover();
            case PASTE -> executePasteAt(hit.adjacentPos());
            case COLUMN_GRID -> {
                if (shift) {
                    BlockPos3i origin = hit.adjacentPos();
                    state.updateColumnGridParams(state.columnGridParams().get().withOrigin(origin));
                }
            }
            case ROOF -> {
                if (shift) {
                    BlockPos3i origin = hit.adjacentPos();
                    state.updateRoofParams(state.roofParams().get().withOrigin(origin));
                }
            }
        }
    }

    private void beginPlaceOrEraseDrag(boolean shift) {
        if (state == null || lastHit == null) {
            return;
        }
        VoxelRaycaster.Hit hit = lastHit;
        SiteBox site = state.siteBox().get();
        boolean erase = state.placeMode().get() == BuildTool.PlaceMode.MC_STANDARD;
        if (erase) {
            if (hit.groundPlaneFallback()) {
                return;
            }
            BlockPos3i startPos = hit.hitPos();
            List<CellProposal> breakEdit = List.of(new CellProposal(startPos, BlockStateSpec.AIR, "break"));
            if (!site.contains(startPos)) {
                submitBatch("Break", applySymmetry(breakEdit));
                return;
            }
            placeDragLockedY = startPos.y();
            placeDragPlaneY = PlacementDragGuard.anchorDragPlaneY(hit.clickLocation().y, startPos.y());
            viewportDrag = ViewportDrag.ERASE_DRAG_ARMED;
            dragArmStartNanos = System.nanoTime();
            activeStrokeId = ++strokeSequence;
            dragVisitedCells.clear();
            dragVisitedCells.add(startPos);
            dragLastCell = startPos;
            dragResolvedMaterial = BlockStateSpec.AIR;
            submitBatch("Break", applySymmetry(breakEdit), activeStrokeId);
            state.setInteractivePreview(GrammarPreview.empty(BuildTool.PLACE.id(), site));
            return;
        }

        BlockStateCodec.PlacementResult resolved = resolveActiveBlockPlacement(hit);
        BlockPos3i startPos = resolved.targetPos();
        dragClickedFace = hit.face();
        dragResolvedMaterial = resolved.state();
        String tag = resolved.replacingClicked() ? "replace" : "place";
        List<CellProposal> placeEdit = List.of(new CellProposal(startPos, dragResolvedMaterial, tag));
        if (!site.contains(startPos)) {
            submitBatch("Place", applySymmetry(placeEdit));
            return;
        }
        placeDragLockedY = startPos.y();
        placeDragPlaneY = PlacementDragGuard.anchorDragPlaneY(hit.clickLocation().y, startPos.y());
        viewportDrag = ViewportDrag.PLACE_DRAG_ARMED;
        dragArmStartNanos = System.nanoTime();
        activeStrokeId = ++strokeSequence;
        dragVisitedCells.clear();
        dragVisitedCells.add(startPos);
        dragLastCell = startPos;
        submitBatch("Place", applySymmetry(placeEdit), activeStrokeId);
        state.setInteractivePreview(GrammarPreview.empty(BuildTool.PLACE.id(), site));
    }

    private void tryPromoteArmedPlaceDrag(double screenX, double screenY) {
        if (state == null || this.width <= 0 || this.height <= 0) {
            return;
        }
        if (state.activeTool().get() != BuildTool.PLACE) {
            endPlaceDrag();
            return;
        }
        long elapsedMs = Math.max(0L, (System.nanoTime() - dragArmStartNanos) / 1_000_000L);
        ViewportProjectionMath.Ray3d ray = ModelingCameraController.get().cursorRay(screenX, screenY, this.width, this.height);
        if (!PlacementDragGuard.shouldActivateContinuousDrag(
            screenX - pressStartX,
            screenY - pressStartY,
            elapsedMs,
            ray.direction().y()
        )) {
            return;
        }
        viewportDrag = viewportDrag == ViewportDrag.ERASE_DRAG_ARMED
            ? ViewportDrag.ERASE_DRAG
            : ViewportDrag.PLACE_DRAG;
        continuePlaceDrag(screenX, screenY);
    }

    private void continuePlaceDrag(double screenX, double screenY) {
        if (state == null || minecraft == null || minecraft.level == null || this.width <= 0 || this.height <= 0) {
            return;
        }
        if (viewportDrag != ViewportDrag.PLACE_DRAG && viewportDrag != ViewportDrag.ERASE_DRAG) {
            return;
        }
        if (state.activeTool().get() != BuildTool.PLACE) {
            endPlaceDrag();
            return;
        }
        float lx = (float) (screenX / RodelScreenHost.DESIGN_SCALE);
        float ly = (float) (screenY / RodelScreenHost.DESIGN_SCALE);
        if (isOverUiChrome(lx, ly)) {
            return;
        }
        ViewportProjectionMath.Ray3d ray = ModelingCameraController.get().cursorRay(screenX, screenY, this.width, this.height);
        if (!PlacementDragGuard.isSafePlaneRay(ray.direction().y())) {
            return;
        }
        Optional<ViewportProjectionMath.Vec3d> hitOpt = ViewportProjectionMath.intersectPlaneY(ray, placeDragPlaneY);
        if (hitOpt.isEmpty()) {
            return;
        }
        ViewportProjectionMath.Vec3d hitPt = hitOpt.get();
        double dist = hitPt.subtract(ray.origin()).length();
        if (!Double.isFinite(dist) || dist > 256.0) {
            return;
        }
        int tx = (int) Math.floor(hitPt.x());
        int tz = (int) Math.floor(hitPt.z());
        BlockPos3i target = new BlockPos3i(tx, placeDragLockedY, tz);
        SiteBox site = state.siteBox().get();
        if (!site.contains(target) || target.equals(dragLastCell)) {
            return;
        }
        BlockPos3i from = dragLastCell != null ? dragLastCell : target;
        if (!PlacementDragGuard.isWithinStepLimit(from.x(), from.z(), target.x(), target.z())) {
            return;
        }

        boolean isErase = viewportDrag == ViewportDrag.ERASE_DRAG;
        BlockStateSpec mat = isErase
            ? BlockStateSpec.AIR
            : (dragResolvedMaterial.isAir() ? orientedActiveBlock(dragClickedFace) : dragResolvedMaterial);
        List<CellProposal> line = ShapeOperations.line3d(from, target, mat);
        List<CellProposal> newEdits = new ArrayList<>();
        BlockPos.MutableBlockPos mcPos = new BlockPos.MutableBlockPos();
        for (CellProposal step : line) {
            // Strictly keep every placed/erased cell on the locked horizontal Y layer (never stack along Y).
            BlockPos3i cell = new BlockPos3i(step.pos().x(), placeDragLockedY, step.pos().z());
            if (!site.contains(cell) || !dragVisitedCells.add(cell)) {
                continue;
            }
            if (!minecraft.level.hasChunk(cell.chunkX(), cell.chunkZ())) {
                continue;
            }
            BlockState existing = minecraft.level.getBlockState(mcPos.set(cell.x(), cell.y(), cell.z()));
            if (isErase) {
                if (!existing.isAir()) {
                    newEdits.add(new CellProposal(cell, BlockStateSpec.AIR, "break"));
                }
            } else {
                if (existing.isAir() || existing.canBeReplaced()) {
                    newEdits.add(new CellProposal(cell, mat, "place"));
                }
            }
        }
        dragLastCell = target;
        state.updateHoverTarget(target, target, isErase ? "" : state.displayNameForBlock(mat.blockId()));
        if (!newEdits.isEmpty()) {
            submitBatch(isErase ? "Break" : "Place", applySymmetry(newEdits), activeStrokeId);
        }
    }

    private void endPlaceDrag() {
        viewportDrag = ViewportDrag.NONE;
        activeStrokeId = 0;
        dragArmStartNanos = 0L;
        dragLastCell = null;
        dragResolvedMaterial = BlockStateSpec.AIR;
        dragVisitedCells.clear();
    }

    private static boolean isPlaceOrEraseDragState(ViewportDrag drag) {
        return drag == ViewportDrag.PLACE_DRAG
            || drag == ViewportDrag.ERASE_DRAG
            || drag == ViewportDrag.PLACE_DRAG_ARMED
            || drag == ViewportDrag.ERASE_DRAG_ARMED;
    }

    private void handleRightViewportClick(VoxelRaycaster.@Nullable Hit capturedHit, boolean shift, boolean alt) {
        if (state == null) {
            return;
        }
        VoxelRaycaster.Hit hit = capturedHit != null ? capturedHit : lastHit;
        BuildTool tool = state.activeTool().get();
        switch (tool) {
            case PLACE -> {
                if (hit == null) {
                    return;
                }
                // Short Alt+RMB (zero camera drift) or Shift+RMB toggles open/closed state of an
                // existing trapdoor/door/fence gate in place.
                if ((alt || shift) && !hit.groundPlaneFallback()) {
                    Optional<BlockStateSpec> toggled = BlockStateCodec.toggleOpenState(hit.hitState());
                    if (toggled.isPresent()) {
                        List<CellProposal> edit = List.of(new CellProposal(hit.hitPos(), toggled.get(), "replace"));
                        submitBatch("Toggle Open", applySymmetry(edit));
                        return;
                    }
                }
                boolean placeOnRight = state.placeMode().get() == BuildTool.PlaceMode.MC_STANDARD;
                if (placeOnRight) {
                    BlockStateCodec.PlacementResult resolved = resolveActiveBlockPlacement(hit);
                    String tag = resolved.replacingClicked() ? "replace" : "place";
                    List<CellProposal> placeEdit = List.of(new CellProposal(resolved.targetPos(), resolved.state(), tag));
                    submitBatch("Place", applySymmetry(placeEdit));
                } else if (!hit.groundPlaneFallback()) {
                    List<CellProposal> breakEdit = List.of(new CellProposal(hit.hitPos(), BlockStateSpec.AIR, "break"));
                    submitBatch("Break", applySymmetry(breakEdit));
                }
            }
            case SELECT -> {
                if (hit == null) {
                    return;
                }
                BlockPos3i pos = hit.groundPlaneFallback() ? hit.adjacentPos() : hit.hitPos();
                state.setSelectionPos2(pos);
            }
            case LINE_WALL, BOX -> {
                if (state.shapeAnchor().get().isPresent()) {
                    state.setShapeAnchor(null);
                }
            }
            case BRUSH -> {
                if (hit == null) {
                    return;
                }
                BuildTool.BrushAction cur = state.brushAction().get();
                BuildTool.BrushAction altAction = cur == BuildTool.BrushAction.CARVE
                    ? BuildTool.BrushAction.ADD
                    : BuildTool.BrushAction.CARVE;
                BlockPos3i center = altAction == BuildTool.BrushAction.ADD && !hit.groundPlaneFallback()
                    ? hit.adjacentPos()
                    : (hit.groundPlaneFallback() ? hit.adjacentPos() : hit.hitPos());
                executeBrushWithActionAt(center, altAction);
            }
            default -> {
                // Camera look is handled on right-button drag beyond threshold.
            }
        }
    }

    private void performEyedropperAtHover() {
        if (state == null || lastHit == null || lastHit.groundPlaneFallback()) {
            return;
        }
        BlockState hitState = lastHit.hitState();
        if (hitState.isAir()) {
            return;
        }
        BlockStateSpec spec = BlockStateCodec.toSpec(hitState);
        state.setHotbarSlot(state.activeHotbarSlot().get(), BlockStateSpec.of(spec.blockId()));
        state.setStatusMessage(
            Component.translatable("rodel_buildsim.status.picked", state.displayNameForBlock(spec.blockId())).getString()
        );
    }

    private void updateHoverAndInteractivePreview(double screenX, double screenY) {
        if (state == null || minecraft == null || minecraft.level == null || this.width <= 0 || this.height <= 0) {
            return;
        }
        if (!isCrosshairAimActive()) {
            float lx = (float) (screenX / RodelScreenHost.DESIGN_SCALE);
            float ly = (float) (screenY / RodelScreenHost.DESIGN_SCALE);
            if (isOverUiChrome(lx, ly)) {
                lastHit = null;
                state.updateHoverTarget(null, null, "");
                return;
            }
        }
        ViewportProjectionMath.Ray3d ray = ModelingCameraController.get().cursorRay(screenX, screenY, this.width, this.height);
        SiteBox site = state.siteBox().get();
        Optional<VoxelRaycaster.Hit> hitOpt = VoxelRaycaster.pick(minecraft.level, ray, site, site.min().y() + 1);
        if (hitOpt.isEmpty()) {
            lastHit = null;
            state.updateHoverTarget(null, null, "");
            BuildTool active = state.activeTool().get();
            if (active != BuildTool.COLUMN_GRID && active != BuildTool.ROOF) {
                state.setInteractivePreview(GrammarPreview.empty(active.id(), site));
            }
            return;
        }
        VoxelRaycaster.Hit hit = hitOpt.get();
        lastHit = hit;
        String label = hit.groundPlaneFallback() ? "" : hit.hitState().getBlock().getName().getString();
        state.updateHoverTarget(hit.groundPlaneFallback() ? hit.adjacentPos() : hit.hitPos(), hit.adjacentPos(), label);

        BuildTool tool = state.activeTool().get();
        if (tool == BuildTool.COLUMN_GRID || tool == BuildTool.ROOF) {
            return;
        }
        List<CellProposal> previewCells = List.of();
        switch (tool) {
            case PLACE -> {
                BlockStateCodec.PlacementResult resolved = resolveActiveBlockPlacement(hit);
                String tag = resolved.replacingClicked() ? "replace" : "place";
                previewCells = applySymmetry(List.of(new CellProposal(resolved.targetPos(), resolved.state(), tag)));
            }
            case LINE_WALL -> {
                BlockPos3i anchor = state.shapeAnchor().get().orElse(null);
                if (anchor != null) {
                    BlockStateSpec mat = orientedActiveBlock(Direction.UP);
                    List<CellProposal> raw = state.lineWallMode().get() == BuildSimState.LineWallMode.WALL
                        ? ShapeOperations.wall(anchor, hit.adjacentPos(), state.wallHeight().get(), mat)
                        : ShapeOperations.line3d(anchor, hit.adjacentPos(), mat);
                    previewCells = applySymmetry(raw);
                }
            }
            case BOX -> {
                BlockPos3i anchor = state.shapeAnchor().get().orElse(null);
                if (anchor != null) {
                    previewCells = applySymmetry(ShapeOperations.box(anchor, hit.adjacentPos(), state.boxFillStyle().get(), orientedActiveBlock(Direction.UP)));
                }
            }
            case BRUSH -> {
                BlockPos3i center = state.brushAction().get() == BuildTool.BrushAction.ADD && !hit.groundPlaneFallback()
                    ? hit.adjacentPos()
                    : (hit.groundPlaneFallback() ? hit.adjacentPos() : hit.hitPos());
                previewCells = applySymmetry(ShapeOperations.brush(
                    center,
                    state.brushShape().get(),
                    state.brushRadius().get(),
                    state.brushAction().get(),
                    state.brushMask().get(),
                    state.brushTargetBlockId().get(),
                    orientedActiveBlock(Direction.UP),
                    this::sampleClientWorld
                ));
            }
            case PASTE -> {
                BuildClipboard clip = state.clipboard().get().orElse(null);
                if (clip != null && !clip.isEmpty()) {
                    previewCells = applySymmetry(clip.materialize(
                        hit.adjacentPos(),
                        state.pasteQuarterTurns().get(),
                        state.pasteFlipX().get(),
                        state.pasteFlipZ().get(),
                        state.pasteSkipAir().get()
                    ));
                }
            }
            default -> previewCells = List.of();
        }
        state.setInteractivePreview(GrammarPreview.fromProposals(tool.id(), previewCells, site));
    }

    private List<CellProposal> applySymmetry(List<CellProposal> raw) {
        if (state == null || raw.isEmpty()) {
            return raw;
        }
        return SymmetryEngine.expand(
            raw,
            state.symmetryMode().get(),
            state.symmetryAxisDoubledX().get(),
            state.symmetryAxisDoubledZ().get()
        );
    }

    private BlockStateSpec orientedActiveBlock(@Nullable Direction clickedFace) {
        if (state == null) {
            return BlockStateSpec.AIR;
        }
        float yaw = ModelingCameraController.get().yawDeg();
        float pitch = ModelingCameraController.get().pitchDeg();
        Direction nearest = BlockStateCodec.orderedDirectionsForYawPitch(yaw, pitch)[0];
        return BlockStateCodec.applyPlacementOrientation(
            state.activeBlockState(),
            clickedFace != null ? clickedFace : Direction.UP,
            horizontalDirectionFromYaw(yaw),
            nearest,
            0.25,
            state.placeFacing().get(),
            state.placeHalf().get(),
            state.placeOpen().get()
        );
    }

    private BlockStateCodec.PlacementResult resolveActiveBlockPlacement(VoxelRaycaster.Hit hit) {
        if (state == null) {
            return new BlockStateCodec.PlacementResult(hit.adjacentPos(), BlockStateSpec.AIR, false);
        }
        ModelingCameraController cam = ModelingCameraController.get();
        return BlockStateCodec.resolvePlacement(
            minecraft != null ? minecraft.level : null,
            state.activeBlockState(),
            hit.hitPos(),
            hit.adjacentPos(),
            hit.face(),
            hit.clickLocation(),
            hit.inside(),
            hit.groundPlaneFallback(),
            cam.yawDeg(),
            cam.pitchDeg(),
            state.placeFacing().get(),
            state.placeHalf().get(),
            state.placeOpen().get()
        );
    }

    private void refreshCurrentHoverPreview() {
        if (isCrosshairAimActive()) {
            if (this.width > 0 && this.height > 0) {
                updateHoverAndInteractivePreview(this.width * 0.5, this.height * 0.5);
            }
        } else if (hasPointerPos) {
            updateHoverAndInteractivePreview(lastMouseX, lastMouseY);
        }
    }

    private void enterCrosshairMode() {
        endPlaceDrag();
        rightPressHit = null;
        if (state != null && state.blockPickerOpen().get()) {
            state.closeBlockPicker();
        }
        if (minecraft != null && minecraft.mouseHandler instanceof BuildSimMouseLock mouseLock) {
            crosshairMouseGrabbed = mouseLock.rodelBuildSim$grabMouseKeepingScreen();
        } else {
            crosshairMouseGrabbed = false;
        }
        if (this.width > 0 && this.height > 0) {
            updateHoverAndInteractivePreview(this.width * 0.5, this.height * 0.5);
        }
    }

    private void exitCrosshairMode() {
        boolean hadGrab = crosshairMouseGrabbed;
        crosshairMouseGrabbed = false;
        if (minecraft != null && minecraft.mouseHandler != null && (hadGrab || minecraft.mouseHandler.isMouseGrabbed())) {
            minecraft.mouseHandler.releaseMouse();
        }
        if (state != null && state.aimMode().get() != BuildSimState.AimMode.CURSOR) {
            state.setAimModeSilent(BuildSimState.AimMode.CURSOR);
        }
    }

    private static Direction horizontalDirectionFromYaw(float yawDeg) {
        ViewportProjectionMath.Vec3d fwd = ViewportProjectionMath.forwardFromYawPitch(yawDeg, 0.0);
        if (Math.abs(fwd.x()) >= Math.abs(fwd.z())) {
            return fwd.x() >= 0.0 ? Direction.EAST : Direction.WEST;
        }
        return fwd.z() >= 0.0 ? Direction.SOUTH : Direction.NORTH;
    }

    private static BuildTool.PlaceFacing toPlaceFacing(Direction dir) {
        return switch (dir) {
            case NORTH -> BuildTool.PlaceFacing.NORTH;
            case EAST -> BuildTool.PlaceFacing.EAST;
            case SOUTH -> BuildTool.PlaceFacing.SOUTH;
            case WEST -> BuildTool.PlaceFacing.WEST;
            case UP -> BuildTool.PlaceFacing.UP;
            case DOWN -> BuildTool.PlaceFacing.DOWN;
        };
    }

    private BlockStateSpec sampleClientWorld(BlockPos3i pos) {
        if (minecraft == null || minecraft.level == null) {
            return BlockStateSpec.AIR;
        }
        BlockPos mcPos = new BlockPos(pos.x(), pos.y(), pos.z());
        if (!minecraft.level.hasChunk(pos.chunkX(), pos.chunkZ())) {
            return BlockStateSpec.AIR;
        }
        return BlockStateCodec.toSpec(minecraft.level.getBlockState(mcPos));
    }

    private void submitBatch(String summary, List<CellProposal> proposals) {
        submitBatch(summary, proposals, 0);
    }

    private void submitBatch(String summary, List<CellProposal> proposals, int strokeId) {
        if (state == null || proposals.isEmpty()) {
            return;
        }
        int limit = Math.min(BuildSimNetworking.MAX_BATCH_EDITS, proposals.size());
        List<BuildSimNetworking.CellEdit> edits = new ArrayList<>(limit);
        for (int i = 0; i < limit; i++) {
            edits.add(BuildSimNetworking.CellEdit.fromProposal(proposals.get(i)));
        }
        ClientPlayNetworking.send(new BuildSimNetworking.CommitBatchPayload(
            summary,
            state.selectedDomain().get().id(),
            edits,
            strokeId
        ));
    }

    private void requestServerSnapshot(SiteBox sel, PendingSnapshotKind kind) {
        snapshotSeq++;
        pendingSnapshots.put(snapshotSeq, kind);
        ClientPlayNetworking.send(new BuildSimNetworking.RequestSelectionSnapshotPayload(
            snapshotSeq,
            sel.min().x(), sel.min().y(), sel.min().z(),
            sel.max().x(), sel.max().y(), sel.max().z()
        ));
    }

    private boolean isOverUiChrome(float logicalX, float logicalY) {
        for (String id : CHROME_PANEL_IDS) {
            if (isInsideNode(id, logicalX, logicalY)) {
                return true;
            }
        }
        return false;
    }

    private boolean isInsideNode(String id, float logicalX, float logicalY) {
        UiNode<?> node = uiRoot().findById(id);
        if (node != null && node.isVisible()) {
            Rect b = node.bounds();
            return !b.isEmpty() && b.contains(logicalX, logicalY);
        }
        return false;
    }

    private SiteBox resolveInitialSiteBox() {
        Minecraft mc = Minecraft.getInstance();
        int cx = 0;
        int playerY = 64;
        int cz = 0;
        int worldMinY = -64;
        int worldMaxY = 319;
        Integer groundSolidY = null;
        if (mc != null && mc.player != null) {
            cx = mc.player.getBlockX();
            playerY = mc.player.getBlockY();
            cz = mc.player.getBlockZ();
            if (mc.level != null) {
                worldMinY = mc.level.getMinY();
                worldMaxY = mc.level.getMaxY();
                groundSolidY = findSolidGroundBelow(mc.level, cx, playerY - 1, cz, SiteBox.GROUND_SNAP_MAX_DROP);
            }
        }
        return SiteBox.resolveInitialWorkspace(cx, playerY, cz, groundSolidY, worldMinY, worldMaxY);
    }

    private static @Nullable Integer findSolidGroundBelow(Level level, int x, int startY, int z, int maxDrop) {
        if (level == null || !level.hasChunk(x >> 4, z >> 4)) {
            return null;
        }
        int top = Math.min(level.getMaxY(), startY);
        int bottom = Math.max(level.getMinY(), top - Math.max(0, maxDrop));
        if (top < bottom) {
            return null;
        }
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = top; y >= bottom; y--) {
            BlockState blockState = level.getBlockState(cursor.set(x, y, z));
            if (!blockState.isAir() && blockState.getFluidState().isEmpty()) {
                return y;
            }
        }
        return null;
    }

    private static @Nullable Integer findGroundSurfaceForSnap(Level level, int x, int refMinY, int z) {
        if (level == null || !level.hasChunk(x >> 4, z >> 4)) {
            return null;
        }
        int y = Math.max(level.getMinY(), Math.min(level.getMaxY(), refMinY));
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockState atRef = level.getBlockState(cursor.set(x, y, z));
        if (!atRef.isAir() && atRef.getFluidState().isEmpty()) {
            while (y < level.getMaxY()) {
                BlockState above = level.getBlockState(cursor.set(x, y + 1, z));
                if (above.isAir() || !above.getFluidState().isEmpty()) {
                    break;
                }
                y++;
            }
            return y;
        }
        return findSolidGroundBelow(level, x, y - 1, z, y - level.getMinY());
    }

    private void restoreStudioCache(BuildSimState target) {
        RodelBuildSimClient.StudioCache cache = RodelBuildSimClient.studioCache();
        if (cache == null) {
            return;
        }
        target.setAllHotbarSlots(cache.hotbarSlots());
        target.selectHotbarSlot(cache.activeHotbarSlot());
        target.selectTool(cache.activeTool());
        if (cache.pos1() != null) {
            target.setSelectionPos1(cache.pos1());
        }
        if (cache.pos2() != null) {
            target.setSelectionPos2(cache.pos2());
        }
        if (cache.clipboard() != null) {
            target.setClipboard(cache.clipboard());
        }
        target.setSymmetryMode(cache.symmetryMode());
        if (cache.placeMode() != null) {
            target.setPlaceMode(cache.placeMode());
        }
        if (cache.placeFacing() != null) {
            target.setPlaceFacing(cache.placeFacing());
        }
        if (cache.placeHalf() != null) {
            target.setPlaceHalf(cache.placeHalf());
        }
        if (cache.placeOpen() != null) {
            target.setPlaceOpen(cache.placeOpen());
        }
    }

    private void sendOpenSite(SiteBox box, BuildSimNetworking.SiteRequestMode mode) {
        if (ClientPlayNetworking.canSend(BuildSimNetworking.OpenSitePayload.TYPE)) {
            ClientPlayNetworking.send(new BuildSimNetworking.OpenSitePayload(
                box.min().x(), box.min().y(), box.min().z(),
                box.max().x(), box.max().y(), box.max().z(),
                mode
            ));
        }
    }

    private void syncWorldOverlay() {
        if (state == null) {
            return;
        }
        SiteBox sb = state.siteBox().get();
        BuildTool tool = state.activeTool().get();
        BlockPos3i origin = switch (tool) {
            case COLUMN_GRID -> state.columnGridParams().get().origin();
            case ROOF -> state.roofParams().get().origin();
            default -> new BlockPos3i(sb.min().x(), Math.min(sb.max().y(), sb.min().y() + 1), sb.min().z());
        };
        BuildSimWorldRenderer.updateOverlay(new BuildSimWorldRenderer.OverlayConfig(
            true,
            sb,
            state.activePreview().get(),
            origin,
            state.selectionBox(),
            state.selectionPos1().get().orElse(null),
            state.selectionPos2().get().orElse(null),
            state.hoveredBlockPos().get().orElse(null),
            state.hoveredAdjacentPos().get().orElse(null),
            state.shapeAnchor().get().orElse(null),
            state.symmetryMode().get(),
            state.symmetryAxisDoubledX().get(),
            state.symmetryAxisDoubledZ().get()
        ));
    }

    private void saveAbpArchive() {
        if (state == null || minecraft == null) {
            return;
        }
        if (ClientPlayNetworking.canSend(BuildSimNetworking.RequestExportAbpPayload.TYPE)) {
            ClientPlayNetworking.send(new BuildSimNetworking.RequestExportAbpPayload("Architectural Pavilion"));
            return;
        }
        saveDraftAbpLocally();
    }

    public void onServerExportAbp(BuildSimNetworking.ExportAbpResponsePayload payload) {
        if (state == null || minecraft == null) {
            return;
        }
        if (!payload.ok() || payload.abpBytes().length == 0) {
            state.setStatusMessage(
                Component.translatable("rodel_buildsim.status.save_failed", payload.message()).getString()
            );
            return;
        }
        writeVerifiedAbpAtomically(payload.projectId(), payload.abpBytes());
    }

    private void saveDraftAbpLocally() {
        if (state == null || minecraft == null) {
            return;
        }
        try {
            BuildProjectDocument doc = buildLocalDraftDocument();
            byte[] bytes = AbpProjectCodec.write(doc);
            writeVerifiedAbpAtomically(doc.projectId(), bytes);
        } catch (IOException ex) {
            LOGGER.warn("Failed to serialize local BuildSim draft ABP", ex);
            state.setStatusMessage(
                Component.translatable("rodel_buildsim.status.save_failed", ex.getMessage()).getString()
            );
        }
    }

    private void writeVerifiedAbpAtomically(String projectId, byte[] bytes) {
        if (state == null || minecraft == null) {
            return;
        }
        try {
            AbpProjectCodec.ReadResult verified = AbpProjectCodec.read(bytes);
            if (!verified.revisionVerified()) {
                throw new IOException("Written ABP failed JCS revision verification");
            }
            Path dir = minecraft.gameDirectory.toPath().resolve("buildsim").resolve("projects");
            Files.createDirectories(dir);
            String safeId = (projectId == null ? "" : projectId).replaceAll("[^a-zA-Z0-9_-]", "");
            if (safeId.isEmpty()) {
                safeId = "project";
            }
            Path target = dir.resolve("buildsim_" + safeId + ".abp");
            Path tmp = dir.resolve("buildsim_" + safeId + ".abp.tmp");
            Files.write(tmp, bytes);
            try {
                Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException atomicEx) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            lastSavedAbpPath = target;
            state.setStatusMessage(
                Component.translatable("rodel_buildsim.status.saved", target.getFileName().toString()).getString()
            );
        } catch (IOException ex) {
            LOGGER.warn("Failed to write verified BuildSim ABP archive", ex);
            state.setStatusMessage(
                Component.translatable("rodel_buildsim.status.save_failed", ex.getMessage()).getString()
            );
        }
    }

    private BuildProjectDocument buildLocalDraftDocument() {
        BuildSimState st = state;
        SiteBox sb = st != null ? st.siteBox().get() : resolveInitialSiteBox();
        ColumnGridParams params = st != null ? st.columnGridParams().get() : ColumnGridParams.defaultsAt(sb.min());
        List<PlacedCell> placed = new ArrayList<>();
        if (st != null) {
            int idx = 0;
            for (CellProposal p : st.activePreview().get().proposals()) {
                idx++;
                placed.add(new PlacedCell("draft-" + idx, p.pos(), "domain-structures", p.state()));
            }
        }
        int groundY = params.origin().y();
        SceneComponent mainComp = new SceneComponent("domain-structures", "structures", SceneDomain.STRUCTURES, "1F", sb.min(), true, null);
        List<MaterialRoleBinding> roles = List.of(
            new MaterialRoleBinding(
                MaterialRole.FOUNDATION,
                io.github.richasy.rodel.buildsim.core.model.BlockStateSpec.of(params.plinthBlockId()),
                List.of()
            ),
            new MaterialRoleBinding(
                MaterialRole.PRIMARY_FRAME,
                io.github.richasy.rodel.buildsim.core.model.BlockStateSpec.of(params.pillarBlockId()),
                List.of()
            )
        );
        return new BuildProjectDocument(
            UUID.randomUUID().toString(),
            "Architectural Draft",
            "Draft authored in Rodel BuildSim (MC 26.3)",
            "26.3",
            5023,
            sb,
            List.of(mainComp),
            placed,
            FloorSpec.defaultFloors(groundY, sb.min().y(), sb.max().y()),
            roles,
            TerrainContract.defaultFor(sb, groundY),
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            Map.of()
        );
    }

    private static int digitSlotIndex(int coreKey) {
        return switch (coreKey) {
            case KeyCode.DIGIT_1 -> 0;
            case KeyCode.DIGIT_2 -> 1;
            case KeyCode.DIGIT_3 -> 2;
            case KeyCode.DIGIT_4 -> 3;
            case KeyCode.DIGIT_5 -> 4;
            case KeyCode.DIGIT_6 -> 5;
            case KeyCode.DIGIT_7 -> 6;
            case KeyCode.DIGIT_8 -> 7;
            case KeyCode.DIGIT_9 -> 8;
            default -> -1;
        };
    }

    private static String resolveBackendLabel() {
        String name = RodelPipelines.backendName();
        return (name == null || name.isBlank()) ? "RENDERPEARL" : name.toUpperCase(Locale.ROOT);
    }

    private static BuildSimState.Strings buildStrings() {
        return BuildSimState.Strings.withResolver(key -> {
            Language lang = Language.getInstance();
            return lang.has(key) ? lang.getOrDefault(key) : null;
        });
    }

    private final class ScreenActions implements BuildSimState.Actions {
        @Override
        public void onProjectionChanged(BuildSimState.ProjectionMode mode) {
            ModelingCameraController.get().setProjectionMode(mode);
        }

        @Override
        public void onCameraModeChanged(BuildSimState.CameraMode mode) {
            ModelingCameraController.get().setCameraMode(mode);
        }

        @Override
        public void onAimModeChanged(BuildSimState.AimMode mode) {
            if (mode == BuildSimState.AimMode.CROSSHAIR) {
                enterCrosshairMode();
            } else {
                exitCrosshairMode();
            }
        }

        @Override
        public void onCameraPreset(BuildSimState.CameraPreset preset) {
            ModelingCameraController.get().applyPreset(preset, false);
        }

        @Override
        public void onFocusSite() {
            if (state != null) {
                ModelingCameraController.get().focusOn(state.siteBox().get(), false);
            }
        }

        @Override
        public void onCommitActiveTool() {
            if (state == null) {
                return;
            }
            BuildTool tool = state.activeTool().get();
            switch (tool) {
                case COLUMN_GRID -> ClientPlayNetworking.send(
                    BuildSimNetworking.CommitColumnGridPayload.from(state.columnGridParams().get())
                );
                case ROOF -> {
                    RoofParams r = state.roofParams().get();
                    GrammarPreview roofPreview = RoofGenerator.generate(r);
                    submitBatch("Roof (" + r.style().id() + ")", roofPreview.proposals());
                }
                case SELECT -> onSelectionFill();
                case PASTE -> {
                    BlockPos3i anchor = state.hoveredAdjacentPos().get()
                        .orElseGet(() -> {
                            SiteBox sel = state.selectionBox();
                            if (sel != null) {
                                return sel.min();
                            }
                            SiteBox sb = state.siteBox().get();
                            return new BlockPos3i((int) Math.floor(sb.centerX()), sb.min().y() + 1, (int) Math.floor(sb.centerZ()));
                        });
                    executePasteAt(anchor);
                }
                default -> {
                    List<CellProposal> props = state.activePreview().get().proposals();
                    if (!props.isEmpty()) {
                        submitBatch(tool.id(), props);
                    }
                }
            }
        }

        @Override
        public void onUndo() {
            ClientPlayNetworking.send(new BuildSimNetworking.HistoryActionPayload(BuildSimNetworking.HistoryAction.UNDO));
        }

        @Override
        public void onRedo() {
            ClientPlayNetworking.send(new BuildSimNetworking.HistoryActionPayload(BuildSimNetworking.HistoryAction.REDO));
        }

        @Override
        public void onSaveAbp() {
            saveAbpArchive();
        }

        @Override
        public void onRestoreSite() {
            ClientPlayNetworking.send(new BuildSimNetworking.HistoryActionPayload(BuildSimNetworking.HistoryAction.RESTORE_ORIGINAL));
        }

        @Override
        public void onReturnToFirstPerson() {
            onClose();
        }

        @Override
        public void onSelectionFill() {
            if (state == null) {
                return;
            }
            SiteBox sel = state.selectionBox();
            if (sel == null) {
                state.setStatusMessage(state.strings().get("rodel_buildsim.selection.none"));
                return;
            }
            List<CellProposal> cells = SelectionOperations.fill(
                sel,
                state.activeBlockState(),
                state.selectionFillStyle().get(),
                BuildSimNetworking.MAX_BATCH_EDITS
            );
            submitBatch("Fill " + state.selectionFillStyle().get().name(), cells);
        }

        @Override
        public void onSelectionReplace() {
            if (state == null || minecraft == null || minecraft.level == null) {
                return;
            }
            SiteBox sel = state.selectionBox();
            if (sel == null) {
                state.setStatusMessage(state.strings().get("rodel_buildsim.selection.none"));
                return;
            }
            if (sel.volume() > BuildSimNetworking.MAX_BATCH_EDITS) {
                state.setStatusMessage("Selection too large for replace");
                return;
            }
            Map<BlockPos3i, BlockStateSpec> worldCells = new HashMap<>((int) sel.volume());
            int sx = sel.sizeX();
            int sy = sel.sizeY();
            int sz = sel.sizeZ();
            int minX = sel.min().x();
            int minY = sel.min().y();
            int minZ = sel.min().z();
            for (int dy = 0; dy < sy; dy++) {
                for (int dz = 0; dz < sz; dz++) {
                    for (int dx = 0; dx < sx; dx++) {
                        BlockPos3i p = new BlockPos3i(minX + dx, minY + dy, minZ + dz);
                        worldCells.put(p, sampleClientWorld(p));
                    }
                }
            }
            String filter = state.replaceFilterBlockId().get();
            List<CellProposal> replaced = SelectionOperations.replace(
                sel,
                worldCells,
                filter.isBlank() ? null : filter,
                true,
                state.activeBlockState(),
                state.replacePreserveProperties().get(),
                BuildSimNetworking.MAX_BATCH_EDITS
            );
            submitBatch("Replace", replaced);
        }

        @Override
        public void onSelectionClear() {
            if (state == null) {
                return;
            }
            SiteBox sel = state.selectionBox();
            if (sel == null) {
                state.setStatusMessage(state.strings().get("rodel_buildsim.selection.none"));
                return;
            }
            List<CellProposal> cleared = SelectionOperations.clear(sel, BuildSimNetworking.MAX_BATCH_EDITS);
            submitBatch("Clear", cleared);
        }

        @Override
        public void onSelectionFlatten() {
            if (state == null) {
                return;
            }
            SiteBox sel = state.selectionBox();
            if (sel == null) {
                state.setStatusMessage(state.strings().get("rodel_buildsim.selection.none"));
                return;
            }
            SiteBox site = state.siteBox().get();
            int targetY = state.selectionPos1().get().map(BlockPos3i::y).orElse(sel.min().y());
            int clearTopY = Math.max(sel.max().y(), site.max().y());
            int fillBottomY = Math.min(sel.min().y(), Math.max(site.min().y(), targetY - 6));
            List<CellProposal> flattened = SelectionOperations.flatten(
                sel,
                targetY,
                clearTopY,
                fillBottomY,
                state.activeBlockState(),
                RodelBuildSimScreen.this::sampleClientWorld,
                BuildSimNetworking.MAX_BATCH_EDITS
            );
            if (flattened.isEmpty()) {
                state.setStatusMessage(state.strings().get("rodel_buildsim.status.already_flat"));
                return;
            }
            submitBatch("Flatten Selection", flattened);
        }

        @Override
        public void onFlattenSite() {
            if (state == null) {
                return;
            }
            SiteBox site = state.siteBox().get();
            int targetY = site.min().y();
            List<CellProposal> flattened = SelectionOperations.flatten(
                site,
                targetY,
                site.max().y(),
                site.min().y(),
                state.activeBlockState(),
                RodelBuildSimScreen.this::sampleClientWorld,
                BuildSimNetworking.MAX_BATCH_EDITS
            );
            if (flattened.isEmpty()) {
                state.setStatusMessage(state.strings().get("rodel_buildsim.status.already_flat"));
                return;
            }
            submitBatch("Flatten Site", flattened);
        }

        @Override
        public void onSelectionCopy() {
            if (state == null) {
                return;
            }
            SiteBox sel = state.selectionBox();
            if (sel == null) {
                state.setStatusMessage(state.strings().get("rodel_buildsim.selection.none"));
                return;
            }
            requestServerSnapshot(sel, PendingSnapshotKind.COPY);
        }

        @Override
        public void onSelectionStack() {
            if (state == null) {
                return;
            }
            SiteBox sel = state.selectionBox();
            if (sel == null) {
                state.setStatusMessage(state.strings().get("rodel_buildsim.selection.none"));
                return;
            }
            requestServerSnapshot(sel, PendingSnapshotKind.STACK);
        }

        @Override
        public void onSyncHotbarFromPlayer() {
            if (state == null || minecraft == null) {
                return;
            }
            List<BlockStateSpec> playerSlots = ClientBlockCatalog.readPlayerHotbar(minecraft);
            long nonAir = playerSlots.stream().filter(s -> !s.isAir()).count();
            if (nonAir > 0) {
                state.setAllHotbarSlots(playerSlots);
                state.setStatusMessage(
                    Component.translatable("rodel_buildsim.status.synced_hotbar", nonAir).getString()
                );
            } else {
                state.setStatusMessage(
                    Component.translatable("rodel_buildsim.status.hotbar_empty").getString()
                );
            }
        }

        @Override
        public void onRequestResizeSite(SiteBox requestedBox, boolean refocusCamera) {
            if (state == null || requestedBox == null) {
                return;
            }
            SiteBox clamped = requestedBox;
            if (minecraft != null && minecraft.level != null) {
                clamped = requestedBox.clampToWorldHeight(minecraft.level.getMinY(), minecraft.level.getMaxY());
            }
            if (clamped.equals(state.siteBox().get())) {
                state.setStatusMessage(state.strings().get("rodel_buildsim.status.site_limit_reached"));
                return;
            }
            pendingRefocusOnSync = refocusCamera;
            pendingRecenterToolsOnSync = false;
            sendOpenSite(clamped, BuildSimNetworking.SiteRequestMode.RESIZE_EXISTING);
        }

        @Override
        public void onRelocateSiteToPlayer() {
            if (state == null) {
                return;
            }
            SiteBox relocated = resolveInitialSiteBox();
            pendingRefocusOnSync = true;
            pendingRecenterToolsOnSync = true;
            sendOpenSite(relocated, BuildSimNetworking.SiteRequestMode.RESET_NEW);
        }

        @Override
        public void onSnapSiteToGround() {
            if (state == null || minecraft == null || minecraft.level == null) {
                return;
            }
            SiteBox cur = state.siteBox().get();
            int cx = (int) Math.floor(cur.centerX());
            int cz = (int) Math.floor(cur.centerZ());
            Integer solidY = findGroundSurfaceForSnap(minecraft.level, cx, cur.min().y(), cz);
            if (solidY == null) {
                state.setStatusMessage(state.strings().get("rodel_buildsim.status.no_ground_below"));
                return;
            }
            SiteBox snapped = cur.translatedY(solidY)
                .clampToWorldHeight(minecraft.level.getMinY(), minecraft.level.getMaxY());
            if (snapped.equals(cur)) {
                state.setStatusMessage(state.strings().get("rodel_buildsim.status.already_grounded"));
                return;
            }
            pendingRefocusOnSync = true;
            pendingRecenterToolsOnSync = false;
            sendOpenSite(snapped, BuildSimNetworking.SiteRequestMode.RESIZE_EXISTING);
        }
    }
}
