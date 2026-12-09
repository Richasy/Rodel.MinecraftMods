package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.mc.api.ImmersiveScreenMarker;
import io.github.richasy.rodel.ui.mc.api.RodelContainerScreenMarker;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveSceneProfile;
import io.github.richasy.rodel.ui.mc.render.RodelItemSlotRenderer;
import io.github.richasy.rodel.ui.screens.container.ContainerChromeState;
import io.github.richasy.rodel.ui.screens.container.ContainerFramingMode;
import io.github.richasy.rodel.ui.screens.container.ContainerKind;
import io.github.richasy.rodel.ui.screens.container.ContainerSlotModel;
import io.github.richasy.rodel.ui.screens.container.ContainerStrings;
import io.github.richasy.rodel.ui.screens.container.SideCatalogState;
import io.github.richasy.rodel.ui.screens.container.SpatialContainerLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rodel Spatial Field Studio Crafting Table screen extending vanilla {@link CraftingScreen}
 * directly to preserve 100% {@code instanceof}, Recipe Book, JEI/EMI/REI click-area, MouseTweaks,
 * and server packet compatibility while rendering a spacious 3x3 Crafting Studio, illuminated
 * 68x68 Output Pedestal with live crafted item readout, 3x9 Backpack with capacity gauge, HUD-twin
 * 1x9 Quickbar dock, and optional Left Wing Recipe Book Atelier.
 */
public final class RodelCraftingScreen extends CraftingScreen
    implements RodelContainerScreenMarker, ImmersiveScreenMarker {
    private static final int CRAFT_SLOT_START = 1;
    private static final int CRAFT_SLOT_END = 10;
    private static final int BAG_SLOT_START = 10;
    private static final int BAG_SLOT_END = 37;
    private static final int HOTBAR_SLOT_START = 37;
    private static final int HOTBAR_SLOT_END = 46;

    private final RodelContainerHost containerHost = new RodelContainerHost();
    private @Nullable ImageButton hiddenVanillaRecipeButton;
    private @Nullable ContainerCatalogProvider catalogProvider;
    private SpatialContainerLayout activeLayout = SpatialContainerLayout.EMPTY;
    private Map<Slot, Rect> activeSlotRectsGui = Map.of();

    public RodelCraftingScreen(CraftingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static RodelCraftingScreen fromVanilla(CraftingScreen vanilla, Inventory inventory) {
        return new RodelCraftingScreen(vanilla.getMenu(), inventory, vanilla.getTitle());
    }

    public RodelContainerHost containerHost() {
        return containerHost;
    }

    public SpatialContainerLayout activeLayout() {
        return activeLayout;
    }

    public @Nullable ContainerCatalogProvider catalogProvider() {
        return catalogProvider;
    }

    public @Nullable Rect spatialSlotRectGui(int slotIndex) {
        if (slotIndex < 0 || slotIndex >= this.menu.slots.size()) {
            return null;
        }
        return activeSlotRectsGui.get(this.menu.slots.get(slotIndex));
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
        if (this.catalogProvider != null && this.catalogProvider.hasOpenOverlay()) {
            return null;
        }
        return RodelContainerScreenSupport.hitTestSlots(containerHost, activeSlotRectsGui, mouseXGui, mouseYGui);
    }

    @Override
    protected void init() {
        super.init();
        hideVanillaRecipeButton();
        RodelRecipeBookBridge.parkVanillaControls(this.recipeBookComponent);
        if (this.catalogProvider == null) {
            this.catalogProvider = ContainerCatalogRegistry.createFor(this);
        }
        if (this.catalogProvider != null) {
            this.catalogProvider.onAttached();
        }
        refreshSpatialLayout();
        if (this.minecraft != null) {
            containerHost.attach(
                this.minecraft,
                this.width,
                this.height,
                this::toggleCatalogFromHeader,
                () -> {
                    if (this.catalogProvider != null) {
                        this.catalogProvider.onToggleFilter();
                    }
                },
                () -> {
                    if (this.catalogProvider != null) {
                        this.catalogProvider.onStepPage(-1);
                    }
                },
                () -> {
                    if (this.catalogProvider != null) {
                        this.catalogProvider.onStepPage(1);
                    }
                },
                query -> {
                    if (this.catalogProvider != null) {
                        this.catalogProvider.onSearchChanged(query);
                    }
                }
            );
        }
    }

    private void hideVanillaRecipeButton() {
        this.hiddenVanillaRecipeButton = null;
        for (GuiEventListener child : this.children()) {
            if (child instanceof ImageButton img
                && img.getWidth() == 20
                && img.getHeight() == 18
            ) {
                img.setVisible(false);
                img.active = false;
                this.hiddenVanillaRecipeButton = img;
                break;
            }
        }
    }

    private void toggleCatalogFromHeader() {
        if (this.catalogProvider == null) {
            return;
        }
        this.catalogProvider.toggleVisible();
        refreshSpatialLayout();
        onRecipeBookButtonClick();
    }

    private SpatialContainerLayout refreshSpatialLayout() {
        boolean catalogOpen = this.catalogProvider != null && this.catalogProvider.isVisible();
        int visibleTabs = this.catalogProvider != null ? this.catalogProvider.visibleTabCount() : 1;
        float logicalW = this.width / RodelContainerHost.DESIGN_SCALE;
        float logicalH = this.height / RodelContainerHost.DESIGN_SCALE;
        ContainerFramingMode framingMode = RodelContainerHost.activeFramingMode(ImmersiveSceneProfile.WORKSTATION);
        SpatialContainerLayout layout = SpatialContainerLayout.solve(
            logicalW,
            logicalH,
            ContainerKind.CRAFTING_TABLE,
            catalogOpen,
            visibleTabs,
            false,
            framingMode,
            RodelContainerHost.activeRightDockReserveLogical(logicalW)
        );
        this.activeLayout = layout;
        this.recipeBookComponent.widthTooNarrow = layout.narrowCollapse();
        Rect studioGui = SpatialContainerLayout.toGuiRect(layout.studioBounds());
        this.leftPos = Math.round(studioGui.x());
        this.topPos = Math.round(studioGui.y());
        this.imageWidth = Math.max(176, Math.round(studioGui.width()));
        this.imageHeight = Math.max(166, Math.round(studioGui.height()));
        this.activeSlotRectsGui = mapSpatialSlotsGui(layout);
        return layout;
    }

    private Map<Slot, Rect> mapSpatialSlotsGui(SpatialContainerLayout layout) {
        Map<Slot, Rect> map = new LinkedHashMap<>(this.menu.slots.size());
        if (!layout.showRightWing()) {
            return map;
        }
        for (Slot slot : this.menu.slots) {
            Rect logical = resolveSlotLogicalRect(slot.index, layout);
            if (!logical.isEmpty()) {
                map.put(slot, SpatialContainerLayout.toGuiRect(logical));
            }
        }
        return map;
    }

    private static Rect resolveSlotLogicalRect(int index, SpatialContainerLayout layout) {
        if (!layout.showRightWing()) {
            return Rect.ZERO;
        }
        if (index == CraftingMenu.RESULT_SLOT) {
            return layout.craftResultRect();
        }
        if (index >= CRAFT_SLOT_START && index < CRAFT_SLOT_END) {
            int idx = index - CRAFT_SLOT_START;
            return idx < layout.craftInputRects().size() ? layout.craftInputRects().get(idx) : Rect.ZERO;
        }
        if (index >= BAG_SLOT_START && index < BAG_SLOT_END) {
            int idx = index - BAG_SLOT_START;
            return idx < layout.backpackSlotRects().size() ? layout.backpackSlotRects().get(idx) : Rect.ZERO;
        }
        if (index >= HOTBAR_SLOT_START && index < HOTBAR_SLOT_END) {
            int idx = index - HOTBAR_SLOT_START;
            return idx < layout.hotbarSlotRects().size() ? layout.hotbarSlotRects().get(idx) : Rect.ZERO;
        }
        return Rect.ZERO;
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

        SpatialContainerLayout layout = refreshSpatialLayout();
        boolean hasCatalog = this.catalogProvider != null;
        boolean catalogOpen = hasCatalog && this.catalogProvider.isVisible();

        Slot hoveredSlot = containerHost.updateHoveredSlot(this, activeSlotRectsGui);

        ContainerStrings strings = RodelContainerHost.buildLocalizedStrings();
        SideCatalogState catalogState = hasCatalog
            ? this.catalogProvider.captureState(
                this.minecraft,
                layout,
                strings,
                mouseX,
                mouseY,
                partialTick
            )
            : SideCatalogState.HIDDEN;

        ContainerChromeState.PlayerTelemetry telemetry = RodelContainerHost.captureTelemetry(
            this.minecraft,
            this.menu,
            BAG_SLOT_START,
            CraftingMenu.RESULT_SLOT
        );
        List<ContainerSlotModel> slots = buildSlotModels(layout, telemetry.selectedHotbarSlot(), hoveredSlot);
        boolean craftResultReady = !this.menu.slots.isEmpty() && this.menu.slots.get(CraftingMenu.RESULT_SLOT).hasItem();

        ContainerChromeState chromeState = new ContainerChromeState(
            ContainerKind.CRAFTING_TABLE,
            this.title.getString(),
            IconId.TOOLBOX,
            layout,
            hasCatalog,
            catalogOpen,
            craftResultReady,
            telemetry,
            slots,
            catalogState,
            List.of(),
            mouseX / RodelContainerHost.DESIGN_SCALE,
            mouseY / RodelContainerHost.DESIGN_SCALE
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
            activeSlotRectsGui,
            this.catalogProvider,
            null,
            () -> renderInjectedModWidgets(graphics, mouseX, mouseY, partialTick),
            () -> {
                RodelContainerScreenSupport.extractHoveredSlotTooltip(this.minecraft, this, graphics, hoveredSlot, mouseX, mouseY);
                if (this.catalogProvider != null) {
                    this.catalogProvider.renderTooltips(
                        graphics,
                        mouseX,
                        mouseY,
                        hoveredSlot
                    );
                }
            }
        );
    }

    private List<ContainerSlotModel> buildSlotModels(
        SpatialContainerLayout layout,
        int selectedHotbarSlot,
        @Nullable Slot hoveredSlot
    ) {
        List<ContainerSlotModel> list = new ArrayList<>(this.menu.slots.size());
        for (Slot slot : this.menu.slots) {
            Rect logicalRect = resolveSlotLogicalRect(slot.index, layout);
            if (logicalRect.isEmpty()) {
                continue;
            }
            ContainerSlotModel.SlotKind kind;
            if (slot.index == CraftingMenu.RESULT_SLOT) {
                kind = ContainerSlotModel.SlotKind.OUTPUT_LARGE;
            } else if (slot.index >= HOTBAR_SLOT_START && slot.index < HOTBAR_SLOT_END) {
                kind = ContainerSlotModel.SlotKind.HOTBAR;
            } else {
                kind = ContainerSlotModel.SlotKind.STANDARD;
            }
            boolean quickCraft = this.isQuickCrafting
                && this.quickCraftSlots.size() > 1
                && RodelItemSlotRenderer.containsQuickCraftSlot(this.quickCraftSlots, slot);
            boolean isHotbar = slot.index >= HOTBAR_SLOT_START && slot.index < HOTBAR_SLOT_END;
            int hotbarIdx = isHotbar ? (slot.index - HOTBAR_SLOT_START) : -1;
            list.add(new ContainerSlotModel(
                slot.index,
                logicalRect,
                kind,
                slot.isActive(),
                slot.isHighlightable(),
                slot.hasItem(),
                slot == hoveredSlot,
                quickCraft,
                false,
                isHotbar && hotbarIdx == selectedHotbarSlot,
                false,
                isHotbar ? Integer.toString(hotbarIdx + 1) : ""
            ));
        }
        return list;
    }

    private void renderInjectedModWidgets(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        for (GuiEventListener child : this.children()) {
            if (child instanceof SlotGroup
                || child == this.hiddenVanillaRecipeButton
                || child == this.recipeBookComponent
            ) {
                continue;
            }
            if (child instanceof Renderable renderable) {
                renderable.extractRenderState(graphics);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (containerHost.mouseClicked(event)) {
            return true;
        }
        if (this.minecraft != null
            && this.catalogProvider != null
            && this.catalogProvider.handleMouseClicked(
                this.minecraft,
                this.activeLayout,
                containerHost.toLayoutEvent(event),
                doubleClick
            )
        ) {
            RodelUiExtensions.pulseImmersiveInteraction();
            return true;
        }
        if (this.activeLayout.narrowCollapse() && this.catalogProvider != null && this.catalogProvider.isVisible()) {
            return true;
        }
        if (hitTestSpatialSlot(event.x(), event.y()) != null) {
            RodelUiExtensions.pulseImmersiveInteraction();
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.minecraft != null
            && this.catalogProvider != null
            && this.catalogProvider.handleMouseScrolled(
                this.minecraft,
                this.activeLayout,
                containerHost.toLayoutGuiX(mouseX),
                containerHost.toLayoutGuiY(mouseY),
                scrollX,
                scrollY
            )
        ) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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
    protected boolean hasClickedOutside(double mouseX, double mouseY) {
        if (containerHost.containsAnyChrome(mouseX, mouseY)) {
            return false;
        }
        return super.hasClickedOutside(mouseX, mouseY);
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
        if (this.minecraft != null
            && this.catalogProvider != null
            && !containerHost.capturesTextInput()
            && this.catalogProvider.handleKeyPressed(this.minecraft, event, containerHost.hoveredSlot())
        ) {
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
        if (this.catalogProvider != null) {
            this.catalogProvider.onDetached();
            this.catalogProvider = null;
        }
        containerHost.onRemoved(this.minecraft);
        super.removed();
    }
}
