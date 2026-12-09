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
import net.minecraft.client.gui.screens.inventory.LoomScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rodel Spatial Field Studio adapter extending vanilla {@link LoomScreen}, featuring a live 3D
 * heraldic banner preview and scrollable 4x3 pattern grid using native {@code bannerPattern}
 * rendering.
 */
public final class RodelLoomScreen extends LoomScreen
    implements RodelContainerScreenMarker, ImmersiveScreenMarker {
    private static final int COLS = 4;
    private static final int VISIBLE_ROWS = 3;
    private static final int BAG_START = 4;
    private static final int HOTBAR_START = 31;

    private final RodelContainerHost containerHost = new RodelContainerHost();
    private StationLayoutGeometry activeGeometry = StationLayoutGeometry.EMPTY;
    private Map<Slot, Rect> activeSlotRectsGui = Map.of();
    private float rodelScrollOffs;
    private int rodelStartRow;
    private boolean draggingScrollbar;

    public RodelLoomScreen(LoomMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static RodelLoomScreen fromVanilla(LoomScreen vanilla, Inventory inventory) {
        return new RodelLoomScreen(vanilla.getMenu(), inventory, vanilla.getTitle());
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
        RodelContainerScreenSupport.parkScrollableLayout(this.recipeArea);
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
        int total = this.menu.getSelectablePatterns().size();
        int rows = Mth.positiveCeilDiv(total, COLS);
        return Math.max(0, rows - VISIBLE_ROWS);
    }

    private boolean canScrollPatterns() {
        return this.showingPatterns && offscreenRows() > 0;
    }

    private void syncScrollState() {
        if (!canScrollPatterns()) {
            rodelScrollOffs = 0f;
            rodelStartRow = 0;
            return;
        }
        rodelScrollOffs = Math.clamp(rodelScrollOffs, 0f, 1f);
        rodelStartRow = Math.round(rodelScrollOffs * offscreenRows());
    }

    private boolean isHoveringInteractive(float logicalX, float logicalY) {
        if (canScrollPatterns() && activeGeometry.scrollbarTrackRect().contains(logicalX, logicalY)) {
            return true;
        }
        if (!this.showingPatterns) {
            return false;
        }
        int total = this.menu.getSelectablePatterns().size();
        int baseIdx = rodelStartRow * COLS;
        for (int i = 0; i < activeGeometry.interactiveRects().size(); i++) {
            if (baseIdx + i < total && activeGeometry.interactive(i).contains(logicalX, logicalY)) {
                return true;
            }
        }
        return false;
    }

    private boolean handleStationClick(float logicalX, float logicalY, int coreButton) {
        if (coreButton != 0 || this.minecraft == null || this.minecraft.player == null || this.minecraft.gameMode == null) {
            return false;
        }
        if (canScrollPatterns() && activeGeometry.scrollbarTrackRect().contains(logicalX, logicalY)) {
            draggingScrollbar = true;
            updateScrollFromLogicalY(logicalY);
            return true;
        }
        if (!this.showingPatterns) {
            return false;
        }
        int total = this.menu.getSelectablePatterns().size();
        int baseIdx = rodelStartRow * COLS;
        for (int i = 0; i < activeGeometry.interactiveRects().size(); i++) {
            int patIdx = baseIdx + i;
            if (patIdx < total && activeGeometry.interactive(i).contains(logicalX, logicalY)) {
                if (this.menu.clickMenuButton(this.minecraft.player, patIdx)) {
                    this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_LOOM_SELECT_PATTERN));
                    this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, patIdx);
                }
                return true;
            }
        }
        return false;
    }

    private void updateScrollFromLogicalY(float logicalY) {
        Rect track = activeGeometry.scrollbarTrackRect();
        if (track.isEmpty() || !canScrollPatterns()) {
            return;
        }
        rodelScrollOffs = Math.clamp((logicalY - track.y()) / Math.max(1f, track.height()), 0f, 1f);
        syncScrollState();
    }

    private StationLayoutGeometry refreshLayout() {
        syncScrollState();
        StationLayoutGeometry geom = StationLayoutSolver.solveLoom(
            this.width / RodelContainerHost.DESIGN_SCALE,
            this.height / RodelContainerHost.DESIGN_SCALE,
            canScrollPatterns(),
            rodelScrollOffs
        ).withFraming(
            RodelContainerHost.activeFramingMode(ImmersiveSceneProfile.WORKSTATION),
            RodelContainerHost.activeRightDockReserveLogical(this.width / RodelContainerHost.DESIGN_SCALE)
        );
        this.activeGeometry = geom;
        RodelContainerScreenSupport.syncScreenBounds(this, geom.base());

        Map<Slot, Rect> map = new LinkedHashMap<>(this.menu.slots.size());
        map.put(this.menu.getBannerSlot(), SpatialContainerLayout.toGuiRect(geom.stationSlot(0)));
        map.put(this.menu.getDyeSlot(), SpatialContainerLayout.toGuiRect(geom.stationSlot(1)));
        map.put(this.menu.getPatternSlot(), SpatialContainerLayout.toGuiRect(geom.stationSlot(2)));
        map.put(this.menu.getResultSlot(), SpatialContainerLayout.toGuiRect(geom.stationSlot(3)));
        RodelContainerScreenSupport.addPlayerInventorySlots(this.menu, geom.base(), BAG_START, HOTBAR_START, map);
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
        RodelContainerScreenSupport.parkScrollableLayout(this.recipeArea);
        StationLayoutGeometry geom = refreshLayout();

        Slot hoveredSlot = containerHost.updateHoveredSlot(this, activeSlotRectsGui);

        ContainerStrings strings = RodelContainerHost.buildLocalizedStrings();
        ContainerStationStrings stationStrings = RodelContainerHost.buildLocalizedStationStrings();
        ContainerChromeState.PlayerTelemetry telemetry = RodelContainerHost.captureTelemetry(
            this.minecraft,
            this.menu,
            BAG_START,
            this.menu.getResultSlot().index
        );

        List<ContainerSlotModel> slotModels = new ArrayList<>(this.menu.slots.size());
        slotModels.add(RodelContainerScreenSupport.createSlotModel(
            this, this.menu.getBannerSlot(), geom.stationSlot(0), ContainerSlotModel.SlotKind.INGREDIENT, false, false, ""
        ));
        slotModels.add(RodelContainerScreenSupport.createSlotModel(
            this, this.menu.getDyeSlot(), geom.stationSlot(1), ContainerSlotModel.SlotKind.INGREDIENT, false, false, ""
        ));
        slotModels.add(RodelContainerScreenSupport.createSlotModel(
            this, this.menu.getPatternSlot(), geom.stationSlot(2), ContainerSlotModel.SlotKind.INGREDIENT, false, false, ""
        ));
        slotModels.add(RodelContainerScreenSupport.createSlotModel(
            this, this.menu.getResultSlot(), geom.stationSlot(3), ContainerSlotModel.SlotKind.OUTPUT_LARGE, false, false, ""
        ));
        RodelContainerScreenSupport.appendPlayerInventorySlotModels(
            this, geom.base(), BAG_START, HOTBAR_START, telemetry.selectedHotbarSlot(), slotModels
        );

        float pointerLogicalX = mouseX / RodelContainerHost.DESIGN_SCALE;
        float pointerLogicalY = mouseY / RodelContainerHost.DESIGN_SCALE;
        float layoutPointerX = containerHost.toLayoutLogicalX(mouseX);
        float layoutPointerY = containerHost.toLayoutLogicalY(mouseY);
        List<Holder<BannerPattern>> patterns = this.menu.getSelectablePatterns();
        int baseIdx = rodelStartRow * COLS;
        int hoveredTile = -1;
        if (this.showingPatterns) {
            for (int i = 0; i < geom.interactiveRects().size(); i++) {
                if (baseIdx + i < patterns.size() && geom.interactive(i).contains(layoutPointerX, layoutPointerY)) {
                    hoveredTile = i;
                    break;
                }
            }
        }

        ItemStack resultStack = this.menu.getResultSlot().getItem();
        boolean hasPreview = this.resultBannerPatterns != null && !this.hasMaxPatterns;
        String statusHint = !resultStack.isEmpty()
            ? resultStack.getHoverName().getString()
            : (this.hasMaxPatterns ? stationStrings.loomMaxPatternsWarning() : stationStrings.loomEmptyHint());

        ContainerStationModel.Loom loomModel = new ContainerStationModel.Loom(
            patterns.size(),
            this.menu.getSelectedBannerPatternIndex(),
            rodelStartRow,
            COLS * VISIBLE_ROWS,
            hoveredTile,
            this.showingPatterns,
            this.hasMaxPatterns,
            hasPreview,
            !resultStack.isEmpty(),
            canScrollPatterns(),
            rodelScrollOffs,
            statusHint
        );
        ContainerStationState stationState = ContainerStationState.of(geom, loomModel);

        ContainerChromeState chromeState = new ContainerChromeState(
            ContainerKind.LOOM,
            this.title.getString(),
            IconId.LAYOUT,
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
            () -> render3dBannerPreview(graphics, geom),
            () -> renderPatternGridPreviews(graphics, geom, patterns),
            () -> RodelContainerScreenSupport.renderInjectedModWidgets(this, graphics, mouseX, mouseY, partialTick, List.of()),
            () -> {
                if (hoveredSlot != null) {
                    RodelContainerScreenSupport.extractHoveredSlotTooltip(this.minecraft, this, graphics, hoveredSlot, mouseX, mouseY);
                } else if (hoveredTileIndex >= 0 && this.menu.getCarried().isEmpty()) {
                    int patIdx = baseIdx + hoveredTileIndex;
                    if (patIdx < patterns.size()) {
                        DyeColor dye = activeDyeColor();
                        String key = patterns.get(patIdx).value().translationKey() + "." + dye.getName();
                        graphics.setTooltipForNextFrame(this.font, Component.translatable(key), mouseX, mouseY);
                    }
                }
            }
        );
    }

    private DyeColor activeDyeColor() {
        ItemStack dyeStack = this.menu.getDyeSlot().getItem();
        DyeColor color = dyeStack.get(DataComponents.DYE);
        return color != null ? color : DyeColor.WHITE;
    }

    private void render3dBannerPreview(GuiGraphicsExtractor graphics, StationLayoutGeometry geom) {
        if (this.flag == null || this.resultBannerPatterns == null || this.hasMaxPatterns || geom.previewStageRect().isEmpty()) {
            return;
        }
        ItemStack bannerStack = this.menu.getBannerSlot().getItem();
        if (!(bannerStack.getItem() instanceof BannerItem bannerItem)) {
            return;
        }
        Rect stageGui = containerHost.toScreenSlotRectGui(SpatialContainerLayout.toGuiRect(geom.previewStageRect()));
        Rect pedGui = containerHost.toScreenSlotRectGui(SpatialContainerLayout.toGuiRect(geom.previewPedestalRect()));
        // Vanilla GuiBannerResultRenderState uses fixed scale 16f (40 GUI px tall) anchored near y1.
        int y1 = Math.round((pedGui.isEmpty() ? stageGui.bottom() : pedGui.y()) - 4f);
        int flagH = Math.min(44, Math.max(36, y1 - Math.round(stageGui.y() + 2f)));
        int flagW = 24;
        int x0 = Math.round(stageGui.x() + (stageGui.width() - flagW) * 0.5f);
        int y0 = y1 - flagH;
        graphics.bannerPattern(
            this.flag,
            bannerItem.getColor(),
            this.resultBannerPatterns,
            x0,
            y0,
            x0 + flagW,
            y1
        );
    }

    private void renderPatternGridPreviews(
        GuiGraphicsExtractor graphics,
        StationLayoutGeometry geom,
        List<Holder<BannerPattern>> patterns
    ) {
        if (this.flag == null || !this.showingPatterns || patterns.isEmpty()) {
            return;
        }
        DyeColor previewDye = activeDyeColor();
        DyeColor previewBase = previewDye == DyeColor.GRAY ? DyeColor.LIGHT_GRAY : DyeColor.GRAY;
        int baseIdx = rodelStartRow * COLS;
        for (int i = 0; i < geom.interactiveRects().size(); i++) {
            int patIdx = baseIdx + i;
            if (patIdx >= patterns.size()) {
                break;
            }
            Rect tileGui = containerHost.toScreenSlotRectGui(SpatialContainerLayout.toGuiRect(geom.interactive(i)));
            int pad = 3;
            int innerH = Math.max(12, Math.round(tileGui.height()) - pad * 2);
            int innerW = Math.max(6, Math.round(innerH * 0.50f));
            int x0 = Math.round(tileGui.x() + (tileGui.width() - innerW) * 0.5f);
            int y0 = Math.round(tileGui.y() + pad);
            BannerPatternLayers previewLayers = new BannerPatternLayers.Builder()
                .add(patterns.get(patIdx), previewDye)
                .build();
            graphics.bannerPattern(
                this.flag,
                previewBase,
                previewLayers,
                x0,
                y0,
                x0 + innerW,
                y0 + innerH
            );
        }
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
        if (canScrollPatterns() && activeGeometry.base().leftWingRect().contains(lx, ly)) {
            int off = Math.max(1, offscreenRows());
            rodelScrollOffs = Math.clamp(rodelScrollOffs - (float) (scrollY / off), 0f, 1f);
            syncScrollState();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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
