package io.github.richasy.rodel.ui.mc.container;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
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
import net.minecraft.client.gui.components.inventory.CrafterSlotWidget;
import net.minecraft.client.gui.screens.inventory.CrafterScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.CrafterSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Rodel Spatial Field Studio adapter extending vanilla {@link CrafterScreen}, preserving native
 * slot-lock toggle packets, sound feedback, {@code DISABLED_SLOT_TOOLTIP}, and live redstone
 * power telemetry.
 */
public final class RodelCrafterScreen extends CrafterScreen
    implements RodelContainerScreenMarker, ImmersiveScreenMarker {
    private static final int GRID_SLOTS = 9;
    private static final int BAG_START = 9;
    private static final int HOTBAR_START = 36;
    private static final int RESULT_SLOT_INDEX = 45;

    private final RodelContainerHost containerHost = new RodelContainerHost();
    private StationLayoutGeometry activeGeometry = StationLayoutGeometry.EMPTY;
    private Map<Slot, Rect> activeSlotRectsGui = Map.of();

    public RodelCrafterScreen(CrafterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static RodelCrafterScreen fromVanilla(CrafterScreen vanilla, Inventory inventory) {
        return new RodelCrafterScreen(vanilla.getMenu(), inventory, vanilla.getTitle());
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
        StationLayoutGeometry geom = StationLayoutSolver.solveCrafter(
            this.width / RodelContainerHost.DESIGN_SCALE,
            this.height / RodelContainerHost.DESIGN_SCALE
        ).withFraming(
            RodelContainerHost.activeFramingMode(ImmersiveSceneProfile.WORKSTATION),
            RodelContainerHost.activeRightDockReserveLogical(this.width / RodelContainerHost.DESIGN_SCALE)
        );
        this.activeGeometry = geom;
        RodelContainerScreenSupport.syncScreenBounds(this, geom.base());

        Map<Slot, Rect> map = new LinkedHashMap<>(this.menu.slots.size());
        for (int i = 0; i < GRID_SLOTS && i < this.menu.slots.size(); i++) {
            Rect logical = geom.stationSlot(i);
            if (!logical.isEmpty()) {
                map.put(this.menu.slots.get(i), SpatialContainerLayout.toGuiRect(logical));
            }
        }
        RodelContainerScreenSupport.addPlayerInventorySlots(this.menu, geom.base(), BAG_START, HOTBAR_START, map);
        if (RESULT_SLOT_INDEX < this.menu.slots.size()) {
            Rect outLogical = geom.stationSlot(GRID_SLOTS);
            if (!outLogical.isEmpty()) {
                map.put(this.menu.slots.get(RESULT_SLOT_INDEX), SpatialContainerLayout.toGuiRect(outLogical));
            }
        }
        this.activeSlotRectsGui = map;
        return geom;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        // Rendered inside extractRenderState via RodelContainerHost.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        float partialTick = graphics.partialTicks();
        if (this.minecraft == null) {
            return;
        }
        StationLayoutGeometry geom = refreshLayout();

        Slot hoveredSlot = containerHost.updateHoveredSlot(this, activeSlotRectsGui);

        if (hoveredSlot instanceof CrafterSlot
            && !hoveredSlot.hasItem()
            && this.menu.getCarried().isEmpty()
            && this.minecraft.player != null
            && !this.minecraft.player.isSpectator()
        ) {
            graphics.requestCursor(CursorTypes.POINTING_HAND);
        }

        ContainerStrings strings = RodelContainerHost.buildLocalizedStrings();
        ContainerStationStrings stationStrings = RodelContainerHost.buildLocalizedStationStrings();
        ContainerChromeState.PlayerTelemetry telemetry = RodelContainerHost.captureTelemetry(
            this.minecraft,
            this.menu,
            BAG_START,
            RESULT_SLOT_INDEX
        );

        int lockedCount = 0;
        List<ContainerSlotModel> slotModels = new ArrayList<>(this.menu.slots.size());
        for (int i = 0; i < GRID_SLOTS && i < this.menu.slots.size(); i++) {
            boolean disabled = this.menu.isSlotDisabled(i);
            if (disabled) {
                lockedCount++;
            }
            Rect logical = geom.stationSlot(i);
            if (!logical.isEmpty()) {
                slotModels.add(RodelContainerScreenSupport.createSlotModel(
                    this,
                    this.menu.slots.get(i),
                    logical,
                    disabled ? ContainerSlotModel.SlotKind.LOCKED_CRAFTER : ContainerSlotModel.SlotKind.STANDARD,
                    disabled,
                    false,
                    ""
                ));
            }
        }
        RodelContainerScreenSupport.appendPlayerInventorySlotModels(
            this,
            geom.base(),
            BAG_START,
            HOTBAR_START,
            telemetry.selectedHotbarSlot(),
            slotModels
        );
        if (RESULT_SLOT_INDEX < this.menu.slots.size()) {
            Rect outLogical = geom.stationSlot(GRID_SLOTS);
            if (!outLogical.isEmpty()) {
                slotModels.add(RodelContainerScreenSupport.createSlotModel(
                    this,
                    this.menu.slots.get(RESULT_SLOT_INDEX),
                    outLogical,
                    ContainerSlotModel.SlotKind.OUTPUT_LARGE,
                    false,
                    false,
                    ""
                ));
            }
        }

        ItemStack resultStack = RESULT_SLOT_INDEX < this.menu.slots.size()
            ? this.menu.slots.get(RESULT_SLOT_INDEX).getItem()
            : ItemStack.EMPTY;
        boolean powered = this.menu.isPowered();
        String powerLbl = powered ? stationStrings.redstonePoweredLabel() : stationStrings.redstoneIdleLabel();
        String lockSummary = String.format(Locale.ROOT, stationStrings.lockedSlotsFormat(), lockedCount);

        ContainerStationModel.Crafter crafterModel = new ContainerStationModel.Crafter(
            powered,
            !resultStack.isEmpty(),
            resultStack.isEmpty() ? "" : resultStack.getHoverName().getString(),
            resultStack.getCount(),
            lockedCount,
            powerLbl,
            lockSummary
        );
        ContainerStationState stationState = ContainerStationState.withHeaderMeta(
            geom,
            crafterModel,
            lockedCount > 0 ? (powerLbl + "  ·  " + lockSummary) : powerLbl
        );

        ContainerChromeState chromeState = new ContainerChromeState(
            ContainerKind.CRAFTER,
            this.title.getString(),
            IconId.WRENCH,
            geom.base(),
            false,
            false,
            !resultStack.isEmpty(),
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
                if (hoveredSlot instanceof CrafterSlot
                    && !this.menu.isSlotDisabled(hoveredSlot.index)
                    && this.menu.getCarried().isEmpty()
                    && !hoveredSlot.hasItem()
                    && this.minecraft.player != null
                    && !this.minecraft.player.isSpectator()
                ) {
                    graphics.setTooltipForNextFrame(
                        this.font,
                        CrafterSlotWidget.TOGGLABLE_SLOT_TOOLTIP.toCharSequence(this.minecraft),
                        mouseX,
                        mouseY
                    );
                } else RodelContainerScreenSupport.extractHoveredSlotTooltip(this.minecraft, this, graphics, hoveredSlot, mouseX, mouseY);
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
    protected boolean hasClickedOutside(double mouseX, double mouseY) {
        if (containerHost.containsAnyChrome(mouseX, mouseY)) {
            return false;
        }
        return super.hasClickedOutside(mouseX, mouseY);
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
