package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.mc.api.ImmersiveScreenMarker;
import io.github.richasy.rodel.ui.mc.api.RodelContainerScreenMarker;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveSceneProfile;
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
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rodel Spatial Field Studio Survival Inventory screen extending vanilla {@link InventoryScreen}
 * directly to preserve 100% {@code instanceof}, network packet, Recipe Book, JEI/EMI/REI,
 * MouseTweaks, and modded-slot compatibility while breaking free from Minecraft's 176x166 box
 * into floating architectural modules (heroic 3D character rig with flanking armor/offhand
 * sockets, 2x2 Quick Workbench + Status Effects bay, 3x9 Backpack with live occupancy bar,
 * HUD-twin 1x9 Quickbar dock, and zero-jump Recipe Book Atelier wing swap).
 */
public final class RodelInventoryScreen extends InventoryScreen
    implements RodelContainerScreenMarker, ImmersiveScreenMarker {
    private final RodelContainerHost containerHost = new RodelContainerHost();
    private @Nullable ImageButton hiddenVanillaRecipeButton;
    private @Nullable ContainerCatalogProvider catalogProvider;
    private SpatialContainerLayout activeLayout = SpatialContainerLayout.EMPTY;
    private Map<Slot, Rect> activeSlotRectsGui = Map.of();

    public RodelInventoryScreen(Player player) {
        super(player);
    }

    public static RodelInventoryScreen fromVanilla(InventoryScreen vanilla, Player player) {
        return new RodelInventoryScreen(player);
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
        return ImmersiveSceneProfile.INVENTORY;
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
        if (this.minecraft == null
            || this.minecraft.player == null
            || this.minecraft.player.hasInfiniteMaterials()
            || this.minecraft.gui.screen() != this) {
            return;
        }
        hideVanillaRecipeButton();
        RodelRecipeBookBridge.parkVanillaControls(this.recipeBookComponent);
        if (this.catalogProvider == null) {
            this.catalogProvider = ContainerCatalogRegistry.createFor(this);
        }
        if (this.catalogProvider != null) {
            this.catalogProvider.onAttached();
        }
        refreshSpatialLayout(hasActiveStatusEffects());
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
                img.visible = false;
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
        refreshSpatialLayout(hasActiveStatusEffects());
        onRecipeBookButtonClick();
    }

    private boolean hasActiveStatusEffects() {
        return this.minecraft != null
            && !RodelContainerHost.captureStatusEffects(this.minecraft.player).isEmpty();
    }

    private SpatialContainerLayout refreshSpatialLayout(boolean hasStatusEffects) {
        boolean catalogOpen = this.catalogProvider != null && this.catalogProvider.isVisible();
        int visibleTabs = this.catalogProvider != null ? this.catalogProvider.visibleTabCount() : 1;
        float logicalW = this.width / RodelContainerHost.DESIGN_SCALE;
        float logicalH = this.height / RodelContainerHost.DESIGN_SCALE;
        ContainerFramingMode framingMode = RodelContainerHost.activeFramingMode(ImmersiveSceneProfile.INVENTORY);
        SpatialContainerLayout layout = SpatialContainerLayout.solve(
            logicalW,
            logicalH,
            ContainerKind.SURVIVAL_INVENTORY,
            catalogOpen,
            visibleTabs,
            hasStatusEffects,
            framingMode,
            RodelContainerHost.activeRightDockReserveLogical(logicalW)
        );
        this.activeLayout = layout;
        this.widthTooNarrow = layout.narrowCollapse();
        Rect studioGui = SpatialContainerLayout.toGuiRect(layout.studioBounds());
        this.leftPos = Math.round(studioGui.x());
        this.topPos = Math.round(studioGui.y());
        this.imageWidth = Math.max(176, Math.round(studioGui.width()));
        this.imageHeight = Math.max(166, Math.round(studioGui.height()));
        this.activeSlotRectsGui = mapSpatialSlotsGui(layout, catalogOpen);
        return layout;
    }

    private Map<Slot, Rect> mapSpatialSlotsGui(SpatialContainerLayout layout, boolean recipeOpen) {
        Map<Slot, Rect> map = new LinkedHashMap<>(this.menu.slots.size());
        for (Slot slot : this.menu.slots) {
            Rect logical = resolveSlotLogicalRect(slot.index, layout, recipeOpen);
            if (!logical.isEmpty()) {
                map.put(slot, SpatialContainerLayout.toGuiRect(logical));
            }
        }
        return map;
    }

    private static Rect resolveSlotLogicalRect(
        int index,
        SpatialContainerLayout layout,
        boolean recipeOpen
    ) {
        if (index == InventoryMenu.RESULT_SLOT) {
            return layout.showRightWing() ? layout.craftResultRect() : Rect.ZERO;
        }
        if (index >= InventoryMenu.CRAFT_SLOT_START && index < InventoryMenu.CRAFT_SLOT_END) {
            int idx = index - InventoryMenu.CRAFT_SLOT_START;
            return (layout.showRightWing() && idx < layout.craftInputRects().size())
                ? layout.craftInputRects().get(idx)
                : Rect.ZERO;
        }
        if (index >= InventoryMenu.ARMOR_SLOT_START && index < InventoryMenu.ARMOR_SLOT_END) {
            if (!layout.showLeftWing() || recipeOpen) {
                return Rect.ZERO;
            }
            int idx = index - InventoryMenu.ARMOR_SLOT_START;
            return idx < layout.armorSlotRects().size() ? layout.armorSlotRects().get(idx) : Rect.ZERO;
        }
        if (index >= InventoryMenu.INV_SLOT_START && index < InventoryMenu.INV_SLOT_END) {
            int idx = index - InventoryMenu.INV_SLOT_START;
            return (layout.showRightWing() && idx < layout.backpackSlotRects().size())
                ? layout.backpackSlotRects().get(idx)
                : Rect.ZERO;
        }
        if (index >= InventoryMenu.USE_ROW_SLOT_START && index < InventoryMenu.USE_ROW_SLOT_END) {
            int idx = index - InventoryMenu.USE_ROW_SLOT_START;
            return (layout.showRightWing() && idx < layout.hotbarSlotRects().size())
                ? layout.hotbarSlotRects().get(idx)
                : Rect.ZERO;
        }
        if (index == InventoryMenu.SHIELD_SLOT) {
            return (layout.showLeftWing() && !recipeOpen) ? layout.offhandSlotRect() : Rect.ZERO;
        }
        return Rect.ZERO;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Rendered seamlessly inside extractRenderState via RodelContainerHost so localBlur and
        // all 6 RenderPearl strata stay synchronized without double-drawing vanilla textures.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.xMouse = mouseX;
        this.yMouse = mouseY;
        if (this.minecraft == null) {
            return;
        }

        List<ContainerChromeState.StatusEffectItem> rawEffects =
            RodelContainerHost.captureStatusEffects(this.minecraft.player);
        SpatialContainerLayout layout = refreshSpatialLayout(!rawEffects.isEmpty());
        boolean hasCatalog = this.catalogProvider != null;
        boolean catalogOpen = hasCatalog && this.catalogProvider.isVisible();

        // Update hoveredSlot through AbstractContainerScreenMixin -> hitTestSpatialSlot so clicks,
        // drag-split, Bundle scrolling, and tooltips track Rodel's spatial wells accurately.
        Slot previousHovered = this.hoveredSlot;
        this.hoveredSlot = this.getHoveredSlot(mouseX, mouseY);
        if (previousHovered != null && previousHovered != this.hoveredSlot) {
            this.onStopHovering(previousHovered);
        }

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

        List<ContainerChromeState.StatusEffectItem> statusEffects = layout.showRightWing() ? rawEffects : List.of();
        ContainerChromeState.PlayerTelemetry telemetry = RodelContainerHost.captureTelemetry(
            this.minecraft,
            this.menu,
            InventoryMenu.INV_SLOT_START,
            InventoryMenu.RESULT_SLOT
        );
        List<ContainerSlotModel> slots = buildSlotModels(layout, catalogOpen, telemetry.selectedHotbarSlot());
        boolean craftResultReady = !this.menu.slots.isEmpty() && this.menu.slots.get(InventoryMenu.RESULT_SLOT).hasItem();

        ContainerChromeState chromeState = new ContainerChromeState(
            ContainerKind.SURVIVAL_INVENTORY,
            this.playerInventoryTitle.getString(),
            IconId.BACKPACK,
            layout,
            hasCatalog,
            catalogOpen,
            craftResultReady,
            telemetry,
            slots,
            catalogState,
            statusEffects,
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
            () -> {
                if (this.minecraft.player != null && !layout.characterStageRect().isEmpty()) {
                    Rect stageGui = containerHost.toScreenSlotRectGui(SpatialContainerLayout.toGuiRect(layout.characterStageRect()));
                    Rect pedGui = containerHost.toScreenSlotRectGui(SpatialContainerLayout.toGuiRect(layout.characterPedestalRect()));
                    int x0 = Math.round(stageGui.x());
                    int y0 = Math.round(stageGui.y() + 2f);
                    int x1 = Math.round(stageGui.right());
                    int y1 = Math.round(pedGui.isEmpty() ? stageGui.bottom() : (pedGui.y() - 1f));
                    int entityScale = Math.max(30, Math.round((y1 - y0) * 0.40f));
                    // Dampen cursor look-at offsets so the hero portrait tracks smoothly without
                    // pitching straight down at the floor when hovering the lower quickbar.
                    float stageCenterX = (x0 + x1) * 0.5f;
                    float stageCenterY = (y0 + y1) * 0.5f;
                    float dx = Math.max(-90f, Math.min(90f, this.xMouse - stageCenterX));
                    float dy = Math.max(-50f, Math.min(50f, this.yMouse - stageCenterY));
                    float lookX = stageCenterX + dx * 0.42f;
                    float lookY = stageCenterY + dy * 0.30f;
                    extractEntityInInventoryFollowsMouse(
                        graphics,
                        x0,
                        y0,
                        x1,
                        y1,
                        entityScale,
                        0.0625f,
                        lookX,
                        lookY,
                        this.minecraft.player
                    );
                }
            },
            () -> renderInjectedModWidgets(graphics, mouseX, mouseY, partialTick),
            () -> {
                if (this.hoveredSlot != null) {
                    this.extractTooltip(graphics, mouseX, mouseY);
                }
                if (this.catalogProvider != null) {
                    this.catalogProvider.renderTooltips(
                        graphics,
                        mouseX,
                        mouseY,
                        this.hoveredSlot
                    );
                }
            }
        );
    }

    private List<ContainerSlotModel> buildSlotModels(
        SpatialContainerLayout layout,
        boolean recipeOpen,
        int selectedHotbarSlot
    ) {
        List<ContainerSlotModel> list = new ArrayList<>(this.menu.slots.size());
        for (Slot slot : this.menu.slots) {
            Rect logicalRect = resolveSlotLogicalRect(slot.index, layout, recipeOpen);
            if (logicalRect.isEmpty()) {
                continue;
            }
            ContainerSlotModel.SlotKind kind = classifySlot(slot.index);
            boolean quickCraft = this.isQuickCrafting
                && this.quickCraftSlots.size() > 1
                && this.quickCraftSlots.contains(slot);
            boolean isHotbar = slot.index >= InventoryMenu.USE_ROW_SLOT_START
                && slot.index < InventoryMenu.USE_ROW_SLOT_END;
            int hotbarIdx = isHotbar ? (slot.index - InventoryMenu.USE_ROW_SLOT_START) : -1;
            boolean isArmor = slot.index >= InventoryMenu.ARMOR_SLOT_START
                && slot.index < InventoryMenu.ARMOR_SLOT_END;
            list.add(new ContainerSlotModel(
                slot.index,
                logicalRect,
                kind,
                slot.isActive(),
                slot.isHighlightable(),
                slot.hasItem(),
                slot == this.hoveredSlot,
                quickCraft,
                false,
                isHotbar && hotbarIdx == selectedHotbarSlot,
                isArmor,
                isHotbar ? Integer.toString(hotbarIdx + 1) : ""
            ));
        }
        return list;
    }

    private static ContainerSlotModel.SlotKind classifySlot(int index) {
        if (index == InventoryMenu.RESULT_SLOT) {
            return ContainerSlotModel.SlotKind.OUTPUT_STANDARD;
        }
        if (index == 5) {
            return ContainerSlotModel.SlotKind.ARMOR_HELMET;
        }
        if (index == 6) {
            return ContainerSlotModel.SlotKind.ARMOR_CHESTPLATE;
        }
        if (index == 7) {
            return ContainerSlotModel.SlotKind.ARMOR_LEGGINGS;
        }
        if (index == 8) {
            return ContainerSlotModel.SlotKind.ARMOR_BOOTS;
        }
        if (index == InventoryMenu.SHIELD_SLOT) {
            return ContainerSlotModel.SlotKind.OFFHAND_SHIELD;
        }
        if (index >= InventoryMenu.USE_ROW_SLOT_START && index < InventoryMenu.USE_ROW_SLOT_END) {
            return ContainerSlotModel.SlotKind.HOTBAR;
        }
        return ContainerSlotModel.SlotKind.STANDARD;
    }

    private void renderInjectedModWidgets(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        for (GuiEventListener child : this.children()) {
            if (child == this.hiddenVanillaRecipeButton || child == this.recipeBookComponent) {
                continue;
            }
            if (child instanceof Renderable renderable) {
                renderable.extractRenderState(graphics, mouseX, mouseY, partialTick);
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
        if (this.minecraft != null
            && this.catalogProvider != null
            && !containerHost.capturesTextInput()
            && this.catalogProvider.handleKeyPressed(this.minecraft, event, this.hoveredSlot)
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
