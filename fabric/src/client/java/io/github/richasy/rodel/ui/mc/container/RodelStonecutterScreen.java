package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.mc.api.ImmersiveScreenMarker;
import io.github.richasy.rodel.ui.mc.api.RodelContainerScreenMarker;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveSceneProfile;
import io.github.richasy.rodel.ui.mc.render.RodelItemSlotRenderer;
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
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SelectableRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rodel Spatial Field Studio adapter extending vanilla {@link StonecutterScreen}, presenting a
 * scrollable 4x5 masonry recipe grid with native 3D previews alongside the cutting pedestal.
 */
public final class RodelStonecutterScreen extends StonecutterScreen
    implements RodelContainerScreenMarker, ImmersiveScreenMarker {
    private static final int COLS = 4;
    private static final int VISIBLE_ROWS = 5;
    private static final int VISIBLE_TILES = COLS * VISIBLE_ROWS;
    private static final int BAG_START = 2;
    private static final int HOTBAR_START = 29;

    private final RodelContainerHost containerHost = new RodelContainerHost();
    private StationLayoutGeometry activeGeometry = StationLayoutGeometry.EMPTY;
    private Map<Slot, Rect> activeSlotRectsGui = Map.of();
    private float rodelScrollOffs;
    private int rodelStartIndex;
    private boolean draggingScrollbar;

    public RodelStonecutterScreen(StonecutterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static RodelStonecutterScreen fromVanilla(StonecutterScreen vanilla, Inventory inventory) {
        return new RodelStonecutterScreen(vanilla.getMenu(), inventory, vanilla.getTitle());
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
            containerHost.view().setStationCallbacks(
                null,
                this::handleStationClick,
                null,
                this::isHoveringInteractive
            );
        }
    }

    private int offscreenRows() {
        int total = this.menu.getNumberOfVisibleRecipes();
        int rows = (total + COLS - 1) / COLS;
        return Math.max(0, rows - VISIBLE_ROWS);
    }

    private boolean canScrollRecipes() {
        return this.menu.hasInputItem() && offscreenRows() > 0;
    }

    private void syncScrollState() {
        if (!canScrollRecipes()) {
            rodelScrollOffs = 0f;
            rodelStartIndex = 0;
            return;
        }
        rodelScrollOffs = Mth.clamp(rodelScrollOffs, 0f, 1f);
        rodelStartIndex = Math.round(rodelScrollOffs * offscreenRows()) * COLS;
    }

    private boolean isHoveringInteractive(float logicalX, float logicalY) {
        if (canScrollRecipes() && activeGeometry.scrollbarTrackRect().contains(logicalX, logicalY)) {
            return true;
        }
        int total = this.menu.getNumberOfVisibleRecipes();
        for (int i = 0; i < activeGeometry.interactiveRects().size(); i++) {
            if (rodelStartIndex + i < total && activeGeometry.interactive(i).contains(logicalX, logicalY)) {
                return true;
            }
        }
        return false;
    }

    private boolean handleStationClick(float logicalX, float logicalY, int coreButton) {
        if (coreButton != 0 || this.minecraft == null || this.minecraft.player == null || this.minecraft.gameMode == null) {
            return false;
        }
        if (canScrollRecipes() && activeGeometry.scrollbarTrackRect().contains(logicalX, logicalY)) {
            draggingScrollbar = true;
            updateScrollFromLogicalY(logicalY);
            return true;
        }
        int total = this.menu.getNumberOfVisibleRecipes();
        for (int i = 0; i < activeGeometry.interactiveRects().size(); i++) {
            int recipeIdx = rodelStartIndex + i;
            if (recipeIdx < total && activeGeometry.interactive(i).contains(logicalX, logicalY)) {
                if (this.menu.clickMenuButton(this.minecraft.player, recipeIdx)) {
                    this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.0f));
                    this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, recipeIdx);
                }
                return true;
            }
        }
        return false;
    }

    private void updateScrollFromLogicalY(float logicalY) {
        Rect track = activeGeometry.scrollbarTrackRect();
        if (track.isEmpty() || !canScrollRecipes()) {
            return;
        }
        float frac = (logicalY - track.y()) / Math.max(1f, track.height());
        rodelScrollOffs = Mth.clamp(frac, 0f, 1f);
        syncScrollState();
    }

    private StationLayoutGeometry refreshLayout() {
        syncScrollState();
        StationLayoutGeometry geom = StationLayoutSolver.solveStonecutter(
            this.width / RodelContainerHost.DESIGN_SCALE,
            this.height / RodelContainerHost.DESIGN_SCALE,
            canScrollRecipes(),
            rodelScrollOffs
        ).withFraming(
            RodelContainerHost.activeFramingMode(ImmersiveSceneProfile.WORKSTATION),
            RodelContainerHost.activeRightDockReserveLogical(this.width / RodelContainerHost.DESIGN_SCALE)
        );
        this.activeGeometry = geom;
        RodelContainerScreenSupport.syncScreenBounds(this, geom.base());

        Map<Slot, Rect> map = new LinkedHashMap<>(this.menu.slots.size());
        if (this.menu.slots.size() >= 2) {
            map.put(this.menu.slots.get(StonecutterMenu.INPUT_SLOT), SpatialContainerLayout.toGuiRect(geom.stationSlot(0)));
            map.put(this.menu.slots.get(StonecutterMenu.RESULT_SLOT), SpatialContainerLayout.toGuiRect(geom.stationSlot(1)));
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
            StonecutterMenu.RESULT_SLOT
        );

        List<ContainerSlotModel> slotModels = new ArrayList<>(this.menu.slots.size());
        if (this.menu.slots.size() >= 2) {
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(StonecutterMenu.INPUT_SLOT), geom.stationSlot(0),
                ContainerSlotModel.SlotKind.INGREDIENT, false, false, ""
            ));
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(StonecutterMenu.RESULT_SLOT), geom.stationSlot(1),
                ContainerSlotModel.SlotKind.OUTPUT_LARGE, false, false, ""
            ));
        }
        RodelContainerScreenSupport.appendPlayerInventorySlotModels(
            this, geom.base(), BAG_START, HOTBAR_START, telemetry.selectedHotbarSlot(), slotModels
        );

        float pointerLogicalX = mouseX / RodelContainerHost.DESIGN_SCALE;
        float pointerLogicalY = mouseY / RodelContainerHost.DESIGN_SCALE;
        float layoutPointerX = containerHost.toLayoutLogicalX(mouseX);
        float layoutPointerY = containerHost.toLayoutLogicalY(mouseY);
        int totalRecipes = this.menu.hasInputItem() ? this.menu.getNumberOfVisibleRecipes() : 0;
        int hoveredTile = -1;
        for (int i = 0; i < geom.interactiveRects().size(); i++) {
            if (rodelStartIndex + i < totalRecipes && geom.interactive(i).contains(layoutPointerX, layoutPointerY)) {
                hoveredTile = i;
                break;
            }
        }
        ItemStack resultStack = this.menu.slots.get(StonecutterMenu.RESULT_SLOT).getItem();
        ContainerStationModel.Stonecutter scModel = new ContainerStationModel.Stonecutter(
            totalRecipes,
            this.menu.getSelectedRecipeIndex(),
            rodelStartIndex,
            VISIBLE_TILES,
            hoveredTile,
            canScrollRecipes(),
            rodelScrollOffs,
            !resultStack.isEmpty(),
            resultStack.isEmpty() ? "" : resultStack.getHoverName().getString()
        );
        ContainerStationState stationState = ContainerStationState.withHeaderMeta(
            geom,
            scModel,
            totalRecipes > 0 ? (totalRecipes + " " + stationStrings.stonecutterRecipesLabel()) : ""
        );

        ContainerChromeState chromeState = new ContainerChromeState(
            ContainerKind.STONECUTTER,
            this.title.getString(),
            IconId.TOOLBOX,
            geom.base(),
            false,
            false,
            !resultStack.isEmpty(),
            telemetry,
            slotModels,
            SideCatalogState.HIDDEN,
            List.of(),
            pointerLogicalX,
            pointerLogicalY,
            stationState
        );

        final int hoveredTileIndex = hoveredTile;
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
            () -> renderRecipeTiles(graphics, geom, totalRecipes),
            () -> RodelContainerScreenSupport.renderInjectedModWidgets(this, graphics, mouseX, mouseY, partialTick, List.of()),
            () -> {
                if (this.hoveredSlot != null) {
                    this.extractTooltip(graphics, mouseX, mouseY);
                } else if (hoveredTileIndex >= 0 && this.menu.getCarried().isEmpty() && this.minecraft.level != null) {
                    ItemStack stack = resolveRecipeStack(rodelStartIndex + hoveredTileIndex);
                    if (!stack.isEmpty()) {
                        graphics.setTooltipForNextFrame(this.font, stack, mouseX, mouseY);
                    }
                }
            }
        );
    }

    private void renderRecipeTiles(GuiGraphicsExtractor graphics, StationLayoutGeometry geom, int totalRecipes) {
        if (this.minecraft == null || this.minecraft.level == null || totalRecipes <= 0) {
            return;
        }
        SelectableRecipe.SingleInputSet<StonecutterRecipe> recipes = this.menu.getVisibleRecipes();
        ContextMap ctx = SlotDisplayContext.fromLevel(this.minecraft.level);
        List<SelectableRecipe.SingleInputEntry<StonecutterRecipe>> entries = recipes.entries();
        for (int i = 0; i < geom.interactiveRects().size(); i++) {
            int idx = rodelStartIndex + i;
            if (idx >= entries.size()) {
                break;
            }
            ItemStack stack = entries.get(idx).recipe().optionDisplay().resolveForFirstStack(ctx);
            if (!stack.isEmpty()) {
                Rect tileGui = SpatialContainerLayout.toGuiRect(geom.interactive(i));
                RodelItemSlotRenderer.renderNativeItem(graphics, stack, tileGui, true, idx);
            }
        }
    }

    private ItemStack resolveRecipeStack(int index) {
        if (this.minecraft == null || this.minecraft.level == null) {
            return ItemStack.EMPTY;
        }
        List<SelectableRecipe.SingleInputEntry<StonecutterRecipe>> entries = this.menu.getVisibleRecipes().entries();
        if (index < 0 || index >= entries.size()) {
            return ItemStack.EMPTY;
        }
        return entries.get(index).recipe().optionDisplay().resolveForFirstStack(SlotDisplayContext.fromLevel(this.minecraft.level));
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
        if (draggingScrollbar) {
            updateScrollFromLogicalY(containerHost.toLayoutLogicalY(event.y()));
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingScrollbar) {
            draggingScrollbar = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        float lx = containerHost.toLayoutLogicalX(mouseX);
        float ly = containerHost.toLayoutLogicalY(mouseY);
        if (canScrollRecipes() && activeGeometry.base().leftWingRect().contains(lx, ly)) {
            int off = Math.max(1, offscreenRows());
            rodelScrollOffs = Mth.clamp(rodelScrollOffs - (float) (scrollY / off), 0f, 1f);
            syncScrollState();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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
