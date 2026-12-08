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
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rodel Spatial Field Studio adapter extending vanilla {@link ShulkerBoxScreen}.
 */
public final class RodelShulkerBoxScreen extends ShulkerBoxScreen
    implements RodelContainerScreenMarker, ImmersiveScreenMarker {
    private static final int SHULKER_SLOTS = 27;

    private final RodelContainerHost containerHost = new RodelContainerHost();
    private StationLayoutGeometry activeGeometry = StationLayoutGeometry.EMPTY;
    private Map<Slot, Rect> activeSlotRectsGui = Map.of();

    public RodelShulkerBoxScreen(ShulkerBoxMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static RodelShulkerBoxScreen fromVanilla(ShulkerBoxScreen vanilla, Inventory inventory) {
        return new RodelShulkerBoxScreen(vanilla.getMenu(), inventory, vanilla.getTitle());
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
        return ImmersiveSceneProfile.CONTAINER;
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
        StationLayoutGeometry geom = StationLayoutSolver.solveStorageGrid(
            this.width / RodelContainerHost.DESIGN_SCALE,
            this.height / RodelContainerHost.DESIGN_SCALE,
            ContainerKind.SHULKER_BOX,
            3
        ).withFraming(
            RodelContainerHost.activeFramingMode(ImmersiveSceneProfile.CONTAINER),
            RodelContainerHost.activeRightDockReserveLogical(this.width / RodelContainerHost.DESIGN_SCALE)
        );
        this.activeGeometry = geom;
        RodelContainerScreenSupport.syncScreenBounds(this, geom.base());
        Map<Slot, Rect> map = new LinkedHashMap<>(this.menu.slots.size());
        int count = Math.min(SHULKER_SLOTS, Math.min(this.menu.slots.size(), geom.stationSlotRects().size()));
        for (int i = 0; i < count; i++) {
            Rect logical = geom.stationSlot(i);
            if (!logical.isEmpty()) {
                map.put(this.menu.slots.get(i), SpatialContainerLayout.toGuiRect(logical));
            }
        }
        RodelContainerScreenSupport.addPlayerInventorySlots(this.menu, geom.base(), SHULKER_SLOTS, SHULKER_SLOTS + 27, map);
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
            SHULKER_SLOTS,
            -1
        );

        int used = RodelContainerScreenSupport.countOccupiedSlots(this.menu, 0, SHULKER_SLOTS);
        List<ContainerSlotModel> slotModels = new ArrayList<>(this.menu.slots.size());
        int count = Math.min(SHULKER_SLOTS, Math.min(this.menu.slots.size(), geom.stationSlotRects().size()));
        for (int i = 0; i < count; i++) {
            Rect logical = geom.stationSlot(i);
            if (!logical.isEmpty()) {
                slotModels.add(RodelContainerScreenSupport.createSlotModel(
                    this,
                    this.menu.slots.get(i),
                    logical,
                    ContainerSlotModel.SlotKind.STANDARD,
                    false,
                    false,
                    ""
                ));
            }
        }
        RodelContainerScreenSupport.appendPlayerInventorySlotModels(
            this,
            geom.base(),
            SHULKER_SLOTS,
            SHULKER_SLOTS + 27,
            telemetry.selectedHotbarSlot(),
            slotModels
        );

        ContainerStationModel.Storage storageModel = new ContainerStationModel.Storage(
            3,
            9,
            used,
            SHULKER_SLOTS,
            stationStrings.shulkerLabel(),
            IconId.PACK,
            used + " / " + SHULKER_SLOTS
        );
        ContainerStationState stationState = ContainerStationState.withHeaderMeta(
            geom,
            storageModel,
            "3×9  ·  " + used + " / " + SHULKER_SLOTS
        );

        ContainerChromeState chromeState = new ContainerChromeState(
            ContainerKind.SHULKER_BOX,
            this.title.getString(),
            IconId.PACK,
            geom.base(),
            false,
            false,
            false,
            telemetry,
            slotModels,
            SideCatalogState.HIDDEN,
            List.of(),
            mouseX / RodelContainerHost.DESIGN_SCALE,
            mouseY / RodelContainerHost.DESIGN_SCALE,
            stationState
        );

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
            null,
            () -> RodelContainerScreenSupport.renderInjectedModWidgets(this, graphics, mouseX, mouseY, partialTick, List.of()),
            () -> {
                if (this.hoveredSlot != null) {
                    this.extractTooltip(graphics, mouseX, mouseY);
                }
            }
        );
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
