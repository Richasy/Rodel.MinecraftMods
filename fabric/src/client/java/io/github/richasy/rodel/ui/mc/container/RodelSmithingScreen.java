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
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SmithingTemplateItem;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Rodel Spatial Field Studio adapter extending vanilla {@link SmithingScreen}, featuring a live
 * 3D Armor Stand preview showcase wing beside the template/base/material forging station.
 */
public final class RodelSmithingScreen extends SmithingScreen
    implements RodelContainerScreenMarker, ImmersiveScreenMarker {
    private static final int BAG_START = 4;
    private static final int HOTBAR_START = 31;

    private final RodelContainerHost containerHost = new RodelContainerHost();
    private StationLayoutGeometry activeGeometry = StationLayoutGeometry.EMPTY;
    private Map<Slot, Rect> activeSlotRectsGui = Map.of();

    public RodelSmithingScreen(SmithingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static RodelSmithingScreen fromVanilla(SmithingScreen vanilla, Inventory inventory) {
        return new RodelSmithingScreen(vanilla.getMenu(), inventory, vanilla.getTitle());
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
        StationLayoutGeometry geom = StationLayoutSolver.solveSmithing(
            this.width / RodelContainerHost.DESIGN_SCALE,
            this.height / RodelContainerHost.DESIGN_SCALE
        ).withFraming(
            RodelContainerHost.activeFramingMode(ImmersiveSceneProfile.WORKSTATION),
            RodelContainerHost.activeRightDockReserveLogical(this.width / RodelContainerHost.DESIGN_SCALE)
        );
        this.activeGeometry = geom;
        RodelContainerScreenSupport.syncScreenBounds(this, geom.base());

        Map<Slot, Rect> map = new LinkedHashMap<>(this.menu.slots.size());
        if (this.menu.slots.size() >= 4) {
            map.put(this.menu.slots.get(SmithingMenu.TEMPLATE_SLOT), SpatialContainerLayout.toGuiRect(geom.stationSlot(0)));
            map.put(this.menu.slots.get(SmithingMenu.BASE_SLOT), SpatialContainerLayout.toGuiRect(geom.stationSlot(1)));
            map.put(this.menu.slots.get(SmithingMenu.ADDITIONAL_SLOT), SpatialContainerLayout.toGuiRect(geom.stationSlot(2)));
            map.put(this.menu.slots.get(SmithingMenu.RESULT_SLOT), SpatialContainerLayout.toGuiRect(geom.stationSlot(3)));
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
            SmithingMenu.RESULT_SLOT
        );

        List<ContainerSlotModel> slotModels = new ArrayList<>(this.menu.slots.size());
        if (this.menu.slots.size() >= 4) {
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(SmithingMenu.TEMPLATE_SLOT), geom.stationSlot(0),
                ContainerSlotModel.SlotKind.INGREDIENT, false, false, ""
            ));
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(SmithingMenu.BASE_SLOT), geom.stationSlot(1),
                ContainerSlotModel.SlotKind.INGREDIENT, false, false, ""
            ));
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(SmithingMenu.ADDITIONAL_SLOT), geom.stationSlot(2),
                ContainerSlotModel.SlotKind.INGREDIENT, false, false, ""
            ));
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(SmithingMenu.RESULT_SLOT), geom.stationSlot(3),
                ContainerSlotModel.SlotKind.OUTPUT_LARGE, false, false, ""
            ));
        }
        RodelContainerScreenSupport.appendPlayerInventorySlotModels(
            this, geom.base(), BAG_START, HOTBAR_START, telemetry.selectedHotbarSlot(), slotModels
        );

        boolean hasError = this.hasRecipeError();
        ItemStack resultStack = this.menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
        boolean hasOutput = !resultStack.isEmpty();
        Optional<Component> onboardingTip = resolveOnboardingTooltip(hasError);
        String guidanceText = hasError
            ? SmithingScreen.ERROR_TOOLTIP.getString()
            : onboardingTip.map(Component::getString).orElse(stationStrings.smithingIdleHint());

        ContainerStationModel.Smithing smithingModel = new ContainerStationModel.Smithing(
            hasError,
            hasOutput,
            hasOutput ? resultStack.getHoverName().getString() : "",
            guidanceText
        );
        ContainerStationState stationState = ContainerStationState.of(geom, smithingModel);

        ContainerChromeState chromeState = new ContainerChromeState(
            ContainerKind.SMITHING,
            this.title.getString(),
            IconId.SHIELD,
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
            () -> renderArmorStandShowcase(graphics, geom),
            null,
            () -> RodelContainerScreenSupport.renderInjectedModWidgets(this, graphics, mouseX, mouseY, partialTick, List.of()),
            () -> {
                if (this.hoveredSlot != null && this.hoveredSlot.hasItem()) {
                    this.extractTooltip(graphics, mouseX, mouseY);
                } else {
                    Optional<Component> tip = resolveOnboardingTooltip(hasError);
                    tip.ifPresent(c -> graphics.setTooltipForNextFrame(this.font, this.font.split(c, 160), mouseX, mouseY));
                }
            }
        );
    }

    private void renderArmorStandShowcase(GuiGraphicsExtractor graphics, StationLayoutGeometry geom) {
        if (geom.previewStageRect().isEmpty()) {
            return;
        }
        Rect stageGui = containerHost.toScreenSlotRectGui(SpatialContainerLayout.toGuiRect(geom.previewStageRect()));
        Rect pedGui = containerHost.toScreenSlotRectGui(SpatialContainerLayout.toGuiRect(geom.previewPedestalRect()));
        int x0 = Math.round(stageGui.x());
        int y0 = Math.round(stageGui.y() + 4f);
        int x1 = Math.round(stageGui.right());
        int y1 = Math.round(pedGui.isEmpty() ? stageGui.bottom() : (pedGui.y() - 2f));
        float entityScale = Math.max(25f, (y1 - y0) * 0.36f);
        graphics.entity(
            this.armorStandPreview,
            entityScale,
            SmithingScreen.ARMOR_STAND_TRANSLATION,
            SmithingScreen.ARMOR_STAND_ANGLE,
            null,
            x0,
            y0,
            x1,
            y1
        );
    }

    private Optional<Component> resolveOnboardingTooltip(boolean hasError) {
        if (hasError && this.hoveredSlot == null) {
            return Optional.empty();
        }
        if (this.hoveredSlot == null || this.hoveredSlot.hasItem()) {
            return Optional.empty();
        }
        int idx = this.hoveredSlot.index;
        if (idx == SmithingMenu.TEMPLATE_SLOT) {
            return Optional.of(SmithingScreen.MISSING_TEMPLATE_TOOLTIP);
        }
        Optional<SmithingTemplateItem> tpl = this.getTemplateItem();
        if (tpl.isPresent()) {
            if (idx == SmithingMenu.BASE_SLOT) {
                return Optional.of(tpl.get().getBaseSlotDescription());
            }
            if (idx == SmithingMenu.ADDITIONAL_SLOT) {
                return Optional.of(tpl.get().getAdditionSlotDescription());
            }
        }
        return Optional.empty();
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
