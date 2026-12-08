package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.mc.api.ImmersiveScreenMarker;
import io.github.richasy.rodel.ui.mc.api.RodelContainerScreenMarker;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveSceneProfile;
import io.github.richasy.rodel.ui.screens.container.ContainerChromeState;
import io.github.richasy.rodel.ui.screens.container.ContainerKind;
import io.github.richasy.rodel.ui.screens.container.ContainerSlotModel;
import io.github.richasy.rodel.ui.screens.container.ContainerStationModel;
import io.github.richasy.rodel.ui.screens.container.ContainerStationState;
import io.github.richasy.rodel.ui.screens.container.ContainerStationStrings;
import io.github.richasy.rodel.ui.screens.container.ContainerStrings;
import io.github.richasy.rodel.ui.screens.container.SideCatalogState;
import io.github.richasy.rodel.ui.screens.container.SpatialContainerLayout;
import io.github.richasy.rodel.ui.screens.container.StationLayoutGeometry;
import io.github.richasy.rodel.ui.screens.container.StationLayoutSolver;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.CartographyTableScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rodel Spatial Field Studio adapter extending vanilla {@link CartographyTableScreen}, rendering
 * live Minecraft maps via {@code MapRenderer} &amp; {@code graphics.map(...)} in a dedicated
 * architectural Cartography Drafting Table wing.
 */
public final class RodelCartographyTableScreen extends CartographyTableScreen
    implements RodelContainerScreenMarker, ImmersiveScreenMarker {
    private static final int BAG_START = 3;
    private static final int HOTBAR_START = 30;

    private final RodelContainerHost containerHost = new RodelContainerHost();
    private StationLayoutGeometry activeGeometry = StationLayoutGeometry.EMPTY;
    private Map<Slot, Rect> activeSlotRectsGui = Map.of();

    public RodelCartographyTableScreen(CartographyTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static RodelCartographyTableScreen fromVanilla(CartographyTableScreen vanilla, Inventory inventory) {
        return new RodelCartographyTableScreen(vanilla.getMenu(), inventory, vanilla.getTitle());
    }

    public RodelContainerHost containerHost() {
        return containerHost;
    }

    public StationLayoutGeometry activeGeometry() {
        return activeGeometry;
    }

    public @Nullable Rect spatialSlotRectGui(int slotIndex) {
        return RodelContainerScreenSupport.spatialSlotRectGui(this.menu, activeSlotRectsGui, slotIndex);
    }

    @Override
    public boolean usesSpatialSlotLayout() {
        return true;
    }

    @Override
    public ImmersiveSceneProfile immersiveSceneProfile() {
        return ImmersiveSceneProfile.WORKSTATION;
    }

    @Override
    public @Nullable Slot hitTestSpatialSlot(double mouseXGui, double mouseYGui) {
        return RodelContainerScreenSupport.hitTestSlots(containerHost, activeSlotRectsGui, mouseXGui, mouseYGui);
    }

    @Override
    protected void init() {
        super.init();
        refreshLayout();
        if (this.minecraft != null) {
            containerHost.attach(this.minecraft, this.width, this.height, null, null, null, null, null);
        }
    }

    private StationLayoutGeometry refreshLayout() {
        StationLayoutGeometry geom = StationLayoutSolver.solveCartography(
            this.width / RodelContainerHost.DESIGN_SCALE,
            this.height / RodelContainerHost.DESIGN_SCALE
        ).withFraming(
            RodelContainerHost.activeFramingMode(ImmersiveSceneProfile.WORKSTATION),
            RodelContainerHost.activeRightDockReserveLogical(this.width / RodelContainerHost.DESIGN_SCALE)
        );
        this.activeGeometry = geom;
        RodelContainerScreenSupport.syncScreenBounds(this, geom.base());

        Map<Slot, Rect> map = new LinkedHashMap<>(this.menu.slots.size());
        if (this.menu.slots.size() >= 3) {
            map.put(this.menu.slots.get(CartographyTableMenu.MAP_SLOT), SpatialContainerLayout.toGuiRect(geom.stationSlot(0)));
            map.put(this.menu.slots.get(CartographyTableMenu.ADDITIONAL_SLOT), SpatialContainerLayout.toGuiRect(geom.stationSlot(1)));
            map.put(this.menu.slots.get(CartographyTableMenu.RESULT_SLOT), SpatialContainerLayout.toGuiRect(geom.stationSlot(2)));
        }
        RodelContainerScreenSupport.addPlayerInventorySlots(this.menu, geom.base(), BAG_START, HOTBAR_START, map);
        this.activeSlotRectsGui = map;
        return geom;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Rendered inside extractRenderState via RodelContainerHost.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.minecraft == null) {
            return;
        }
        StationLayoutGeometry geom = refreshLayout();

        Slot previousHovered = this.hoveredSlot;
        this.hoveredSlot = this.getHoveredSlot(mouseX, mouseY);
        if (previousHovered != null && previousHovered != this.hoveredSlot) {
            this.onStopHovering(previousHovered);
        }

        ContainerStrings strings = RodelContainerHost.buildLocalizedStrings();
        ContainerStationStrings stationStrings = RodelContainerHost.buildLocalizedStationStrings();
        ContainerChromeState.PlayerTelemetry telemetry = RodelContainerHost.captureTelemetry(
            this.minecraft,
            this.menu,
            BAG_START,
            CartographyTableMenu.RESULT_SLOT
        );

        List<ContainerSlotModel> slotModels = new ArrayList<>(this.menu.slots.size());
        if (this.menu.slots.size() >= 3) {
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(CartographyTableMenu.MAP_SLOT), geom.stationSlot(0),
                ContainerSlotModel.SlotKind.INGREDIENT, false, false, ""
            ));
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(CartographyTableMenu.ADDITIONAL_SLOT), geom.stationSlot(1),
                ContainerSlotModel.SlotKind.INGREDIENT, false, false, ""
            ));
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(CartographyTableMenu.RESULT_SLOT), geom.stationSlot(2),
                ContainerSlotModel.SlotKind.OUTPUT_LARGE, false, false, ""
            ));
        }
        RodelContainerScreenSupport.appendPlayerInventorySlotModels(
            this, geom.base(), BAG_START, HOTBAR_START, telemetry.selectedHotbarSlot(), slotModels
        );

        ItemStack mapStack = this.menu.getSlot(CartographyTableMenu.MAP_SLOT).getItem();
        ItemStack extraStack = this.menu.getSlot(CartographyTableMenu.ADDITIONAL_SLOT).getItem();
        ItemStack resultStack = this.menu.getSlot(CartographyTableMenu.RESULT_SLOT).getItem();

        MapId mapId = mapStack.get(DataComponents.MAP_ID);
        MapItemSavedData mapData = (mapId != null && this.minecraft.level != null)
            ? MapItem.getSavedData(mapId, this.minecraft.level)
            : null;
        boolean hasMap = mapId != null && mapData != null;

        boolean isClone = extraStack.is(Items.MAP);
        boolean isZoom = extraStack.is(Items.PAPER);
        boolean isLock = extraStack.is(Items.GLASS_PANE);
        boolean lockedError = false;
        ContainerStationModel.Cartography.MapMode mode = ContainerStationModel.Cartography.MapMode.EMPTY;
        String scaleBadge = "";
        String actionLabel = stationStrings.cartographyEmptyHint();

        if (hasMap) {
            int curScale = 1 << mapData.scale;
            scaleBadge = "1:" + curScale;
            if ((isZoom || isLock) && (mapData.locked || (isZoom && mapData.scale >= 4))) {
                lockedError = true;
                mode = ContainerStationModel.Cartography.MapMode.LOCKED_ERROR;
                actionLabel = stationStrings.cartographyLockedError();
            } else if (isZoom) {
                mode = ContainerStationModel.Cartography.MapMode.ZOOM;
                scaleBadge = "1:" + curScale + " → 1:" + (1 << Math.min(4, mapData.scale + 1));
                actionLabel = stationStrings.cartographyModeZoom();
            } else if (isClone) {
                mode = ContainerStationModel.Cartography.MapMode.COPY;
                actionLabel = stationStrings.cartographyModeCopy();
            } else if (isLock) {
                mode = ContainerStationModel.Cartography.MapMode.LOCK;
                actionLabel = stationStrings.cartographyModeLock();
            } else {
                mode = ContainerStationModel.Cartography.MapMode.VIEW;
                actionLabel = stationStrings.cartographyModeView();
            }
        }

        ContainerStationModel.Cartography cartoModel = new ContainerStationModel.Cartography(
            mode,
            hasMap,
            !resultStack.isEmpty(),
            scaleBadge,
            actionLabel,
            resultStack.isEmpty() ? "" : resultStack.getHoverName().getString()
        );
        ContainerStationState stationState = ContainerStationState.withHeaderMeta(geom, cartoModel, scaleBadge);

        ContainerChromeState chromeState = new ContainerChromeState(
            ContainerKind.CARTOGRAPHY,
            this.title.getString(),
            IconId.COMPASS,
            geom.base(),
            false,
            false,
            !resultStack.isEmpty() && !lockedError,
            telemetry,
            slotModels,
            SideCatalogState.HIDDEN,
            List.of(),
            mouseX / RodelContainerHost.DESIGN_SCALE,
            mouseY / RodelContainerHost.DESIGN_SCALE,
            stationState
        );

        final MapId finalMapId = mapId;
        final MapItemSavedData finalMapData = mapData;
        final ContainerStationModel.Cartography.MapMode finalMode = mode;
        containerHost.renderContainer(
            this.minecraft,
            this,
            graphics,
            this.width,
            this.height,
            mouseX,
            mouseY,
            chromeState,
            strings,
            stationStrings,
            activeSlotRectsGui,
            null,
            null,
            () -> renderLiveMapPreview(graphics, geom, finalMapId, finalMapData, finalMode),
            () -> RodelContainerScreenSupport.renderInjectedModWidgets(this, graphics, mouseX, mouseY, partialTick, List.of()),
            () -> {
                if (this.hoveredSlot != null) {
                    this.extractTooltip(graphics, mouseX, mouseY);
                }
            }
        );
    }

    private void renderLiveMapPreview(
        GuiGraphicsExtractor graphics,
        StationLayoutGeometry geom,
        @Nullable MapId mapId,
        @Nullable MapItemSavedData mapData,
        ContainerStationModel.Cartography.MapMode mode
    ) {
        if (this.minecraft == null || mapId == null || mapData == null || geom.previewStageRect().isEmpty()) {
            return;
        }
        Rect stageGui = SpatialContainerLayout.toGuiRect(geom.previewStageRect());
        float pad = 6f;
        float innerW = Math.max(24f, stageGui.width() - pad * 2f);
        float innerH = Math.max(24f, stageGui.height() - pad * 2f);
        float size = Math.min(innerW, innerH);

        this.minecraft.getMapRenderer().extractRenderState(mapId, mapData, this.mapRenderState);

        if (mode == ContainerStationModel.Cartography.MapMode.COPY) {
            float copySz = size * 0.78f;
            float scale = copySz / 128f;
            drawScaledMap(graphics, stageGui.x() + pad + size * 0.20f, stageGui.y() + pad, scale);
            graphics.nextStratum();
            drawScaledMap(graphics, stageGui.x() + pad, stageGui.y() + pad + size * 0.20f, scale);
        } else if (mode == ContainerStationModel.Cartography.MapMode.ZOOM) {
            float zoomSz = size * 0.62f;
            float scale = zoomSz / 128f;
            drawScaledMap(
                graphics,
                stageGui.x() + (stageGui.width() - zoomSz) * 0.5f,
                stageGui.y() + (stageGui.height() - zoomSz) * 0.5f,
                scale
            );
        } else {
            float scale = size / 128f;
            drawScaledMap(
                graphics,
                stageGui.x() + (stageGui.width() - size) * 0.5f,
                stageGui.y() + (stageGui.height() - size) * 0.5f,
                scale
            );
        }
    }

    private void drawScaledMap(GuiGraphicsExtractor graphics, float xGui, float yGui, float scale) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(xGui, yGui);
        graphics.pose().scale(scale, scale);
        graphics.map(this.mapRenderState);
        graphics.pose().popMatrix();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (containerHost.mouseClicked(event)) {
            return true;
        }
        if (hitTestSpatialSlot(event.x(), event.y()) != null) {
            RodelUiExtensions.pulseImmersiveInteraction();
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int leftPos, int topPos) {
        if (containerHost.containsAnyChrome(mouseX, mouseY)) {
            return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, leftPos, topPos);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (containerHost.keyPressed(event)) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        containerHost.onRemoved(this.minecraft);
        super.removed();
    }
}
