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
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundRenameItemPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rodel Spatial Field Studio adapter extending vanilla {@link AnvilScreen}, routing item renaming
 * through Rodel's chromeless SDL 3.4 / Chinese IME {@code TextInput} and sending authentic
 * {@link ServerboundRenameItemPacket} updates.
 */
public final class RodelAnvilScreen extends AnvilScreen
    implements RodelContainerScreenMarker, ImmersiveScreenMarker {
    private static final int BAG_START = 3;
    private static final int HOTBAR_START = 30;

    private final RodelContainerHost containerHost = new RodelContainerHost();
    private StationLayoutGeometry activeGeometry = StationLayoutGeometry.EMPTY;
    private Map<Slot, Rect> activeSlotRectsGui = Map.of();
    private String currentNameValue = "";

    public RodelAnvilScreen(AnvilMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static RodelAnvilScreen fromVanilla(AnvilScreen vanilla, Inventory inventory) {
        return new RodelAnvilScreen(vanilla.getMenu(), inventory, vanilla.getTitle());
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
    protected void subInit() {
        super.subInit();
        parkVanillaRenameBox();
    }

    @Override
    protected void init() {
        super.init();
        parkVanillaRenameBox();
        refreshLayout();
        if (this.minecraft != null) {
            containerHost.attach(this.minecraft, this.width, this.height, null, null, null, null, null);
            containerHost.view().setStationCallbacks(this::onRodelNameChanged, null, null, null);
            Slot inputSlot = this.menu.getSlot(AnvilMenu.INPUT_SLOT);
            syncNameFromInputSlot(inputSlot.getItem());
        }
    }

    @Override
    protected void setInitialFocus() {
        // Keep focus controlled by Rodel's SDL 3.4 IME stationTextInput rather than hidden vanilla EditBox.
    }

    private void parkVanillaRenameBox() {
        if (this.name != null) {
            this.name.visible = false;
            this.name.active = false;
            this.name.setEditable(false);
            this.name.setPosition(-10_000, -10_000);
        }
        this.setFocused(null);
    }

    private void syncNameFromInputSlot(ItemStack stack) {
        this.currentNameValue = stack.isEmpty() ? "" : stack.getHoverName().getString();
        containerHost.view().stationTextInput().text(this.currentNameValue);
        containerHost.view().stationTextInput().enabled(!stack.isEmpty());
        if (stack.isEmpty() && containerHost.capturesTextInput()) {
            containerHost.clearFocus();
        }
    }

    private void onRodelNameChanged(String newName) {
        String safe = newName != null ? newName : "";
        this.currentNameValue = safe;
        Slot slot = this.menu.getSlot(AnvilMenu.INPUT_SLOT);
        if (!slot.hasItem()) {
            return;
        }
        String sentName = safe;
        if (!slot.getItem().has(DataComponents.CUSTOM_NAME)
            && safe.equals(slot.getItem().getHoverName().getString())
        ) {
            sentName = "";
        }
        if (this.menu.setItemName(sentName) && this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.connection.send(new ServerboundRenameItemPacket(sentName));
        }
    }

    @Override
    public void slotChanged(AbstractContainerMenu container, int slotIndex, ItemStack stack) {
        super.slotChanged(container, slotIndex, stack);
        parkVanillaRenameBox();
        if (slotIndex == AnvilMenu.INPUT_SLOT) {
            syncNameFromInputSlot(stack);
        }
    }

    private StationLayoutGeometry refreshLayout() {
        StationLayoutGeometry geom = StationLayoutSolver.solveAnvil(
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
            map.put(this.menu.slots.get(AnvilMenu.INPUT_SLOT), SpatialContainerLayout.toGuiRect(geom.stationSlot(0)));
            map.put(this.menu.slots.get(AnvilMenu.ADDITIONAL_SLOT), SpatialContainerLayout.toGuiRect(geom.stationSlot(1)));
            map.put(this.menu.slots.get(AnvilMenu.RESULT_SLOT), SpatialContainerLayout.toGuiRect(geom.stationSlot(2)));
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
            AnvilMenu.RESULT_SLOT
        );

        List<ContainerSlotModel> slotModels = new ArrayList<>(this.menu.slots.size());
        if (this.menu.slots.size() >= 3) {
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(AnvilMenu.INPUT_SLOT), geom.stationSlot(0),
                ContainerSlotModel.SlotKind.INGREDIENT, false, false, ""
            ));
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(AnvilMenu.ADDITIONAL_SLOT), geom.stationSlot(1),
                ContainerSlotModel.SlotKind.INGREDIENT, false, false, ""
            ));
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(AnvilMenu.RESULT_SLOT), geom.stationSlot(2),
                ContainerSlotModel.SlotKind.OUTPUT_LARGE, false, false, ""
            ));
        }
        RodelContainerScreenSupport.appendPlayerInventorySlotModels(
            this, geom.base(), BAG_START, HOTBAR_START, telemetry.selectedHotbarSlot(), slotModels
        );

        boolean hasInput = this.menu.getSlot(AnvilMenu.INPUT_SLOT).hasItem();
        boolean hasAdditional = this.menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).hasItem();
        ItemStack resultStack = this.menu.getSlot(AnvilMenu.RESULT_SLOT).getItem();
        boolean hasOutput = !resultStack.isEmpty();
        boolean hasError = (hasInput || hasAdditional) && !hasOutput;

        int cost = this.menu.getCost();
        boolean infinite = this.minecraft.player != null && this.minecraft.player.hasInfiniteMaterials();
        boolean tooExpensive = cost >= 40 && !infinite;
        boolean affordable = this.minecraft.player == null
            || this.menu.getSlot(AnvilMenu.RESULT_SLOT).mayPickup(this.minecraft.player);
        String costText = "";
        if (cost > 0) {
            if (tooExpensive) {
                costText = AnvilScreen.TOO_EXPENSIVE_TEXT.getString();
            } else if (hasOutput) {
                costText = Component.translatable("container.repair.cost", cost).getString();
            }
        }

        ContainerStationModel.Anvil anvilModel = new ContainerStationModel.Anvil(
            hasInput,
            hasOutput,
            hasError,
            cost,
            tooExpensive,
            affordable,
            costText,
            hasOutput ? resultStack.getHoverName().getString() : ""
        );
        ContainerStationState stationState = new ContainerStationState(
            geom,
            anvilModel,
            true,
            hasInput,
            currentNameValue,
            stationStrings.anvilRenamePlaceholder(),
            AnvilMenu.MAX_NAME_LENGTH,
            costText
        );

        ContainerChromeState chromeState = new ContainerChromeState(
            ContainerKind.ANVIL,
            this.title.getString(),
            IconId.WRENCH,
            geom.base(),
            false,
            false,
            hasOutput,
            telemetry,
            slotModels,
            SideCatalogState.HIDDEN,
            List.of(),
            mouseX / RodelContainerHost.DESIGN_SCALE,
            mouseY / RodelContainerHost.DESIGN_SCALE,
            stationState
        );

        List<Object> excluded = this.name != null ? List.of(this.name) : List.of();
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
            () -> RodelContainerScreenSupport.renderInjectedModWidgets(this, graphics, mouseX, mouseY, partialTick, excluded),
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
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (containerHost.mouseDragged(event)) {
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (containerHost.mouseReleased(event)) {
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int leftPos, int topPos) {
        if (containerHost.containsAnyChrome(mouseX, mouseY)) {
            return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, leftPos, topPos);
    }

    @Override
    public boolean isInputCaptured() {
        return containerHost.capturesTextInput() || super.isInputCaptured();
    }

    @Override
    public void clearFocus() {
        containerHost.clearFocus();
        super.clearFocus();
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        return containerHost.preeditUpdated(event) || super.preeditUpdated(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (containerHost.charTyped(event)) {
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (containerHost.keyPressed(event)) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (containerHost.keyReleased(event)) {
            return true;
        }
        return super.keyReleased(event);
    }

    @Override
    public void removed() {
        containerHost.onRemoved(this.minecraft);
        super.removed();
    }
}
