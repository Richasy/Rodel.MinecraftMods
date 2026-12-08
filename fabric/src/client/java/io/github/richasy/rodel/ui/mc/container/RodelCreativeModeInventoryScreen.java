package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.mc.api.RodelContainerScreenMarker;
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
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Rodel Spatial Field Studio adapter extending vanilla {@link CreativeModeInventoryScreen},
 * uniting every Creative category into a single-screen vertical navigation rail with real 3D
 * icons, a 5x9 scrollable item studio, chromeless SDL 3.4 / CJK IME search + {@code #tag}
 * filtering, Survival Inventory 3D player rig + destroy trash well, and a 0.0px column-aligned
 * 1x9 Floating Quickbar dock.
 */
public final class RodelCreativeModeInventoryScreen extends CreativeModeInventoryScreen implements RodelContainerScreenMarker {
    private final RodelContainerHost containerHost = new RodelContainerHost();
    private StationLayoutGeometry activeGeometry = StationLayoutGeometry.EMPTY;
    private Map<Slot, Rect> activeSlotRectsGui = Map.of();
    private List<CreativeModeTab> orderedTabs = List.of();
    private int categorySeparatorIndex;
    private String currentSearchQuery = "";
    private boolean draggingScrollbar;
    private boolean ignoreNextCharTyped;
    private float pointerGuiX;
    private float pointerGuiY;

    public RodelCreativeModeInventoryScreen(
        LocalPlayer player,
        FeatureFlagSet enabledFeatures,
        boolean displayOperatorCreativeTab
    ) {
        super(player, enabledFeatures, displayOperatorCreativeTab);
    }

    public static RodelCreativeModeInventoryScreen fromVanilla(
        CreativeModeInventoryScreen vanilla,
        LocalPlayer player
    ) {
        return new RodelCreativeModeInventoryScreen(
            player,
            player.connection.enabledFeatures(),
            vanilla.displayOperatorCreativeTab
        );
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

    public List<CreativeModeTab> orderedTabs() {
        return orderedTabs;
    }

    @Override
    public boolean usesSpatialSlotLayout() {
        return true;
    }

    @Override
    public @Nullable Slot hitTestSpatialSlot(double mouseXGui, double mouseYGui) {
        return RodelContainerScreenSupport.hitTestSlots(activeSlotRectsGui, mouseXGui, mouseYGui);
    }

    @Override
    protected boolean checkTabClicked(CreativeModeTab tab, double mouseX, double mouseY) {
        // Handled cleanly by Rodel's spatial category rail rather than vanilla's top/bottom tabs.
        return false;
    }

    @Override
    protected boolean insideScrollbar(double mouseX, double mouseY) {
        // Handled cleanly by Rodel's spatial scrollbar rather than vanilla's hardcoded coords.
        return false;
    }

    @Override
    protected void init() {
        super.init();
        if (this.minecraft == null || this.minecraft.player == null || !this.minecraft.player.hasInfiniteMaterials()) {
            return;
        }
        parkVanillaSearchBox();
        rebuildOrderedTabs();
        refreshLayout();
        containerHost.attach(this.minecraft, this.width, this.height, null, null, null, null, null);
        containerHost.view().setStationCallbacks(
            this::onRodelSearchChanged,
            this::handleCreativeClick,
            null,
            this::isHoveringInteractive
        );
        if (selectedTab != null && selectedTab.getType() == CreativeModeTab.Type.SEARCH) {
            currentSearchQuery = this.searchBox != null ? this.searchBox.getValue() : "";
            containerHost.view().stationTextInput().text(currentSearchQuery);
            containerHost.view().stationTextInput().enabled(true);
        }
    }

    @Override
    public void resize(int width, int height) {
        String prev = this.currentSearchQuery;
        super.resize(width, height);
        parkVanillaSearchBox();
        if (selectedTab != null && selectedTab.getType() == CreativeModeTab.Type.SEARCH) {
            this.currentSearchQuery = prev;
            if (this.searchBox != null) {
                this.searchBox.setValue(prev);
            }
            this.refreshSearchResults();
            containerHost.view().stationTextInput().text(prev);
        }
    }

    @Override
    public void containerTick() {
        super.containerTick();
        parkVanillaSearchBox();
    }

    private void parkVanillaSearchBox() {
        if (this.searchBox != null) {
            this.searchBox.setVisible(false);
            this.searchBox.setFocused(false);
            this.searchBox.setCanLoseFocus(true);
            this.searchBox.setPosition(-10_000, -10_000);
        }
    }

    private void rebuildOrderedTabs() {
        List<CreativeModeTab> raw = CreativeModeTabs.tabs();
        List<CreativeModeTab> utility = new ArrayList<>(3);
        List<CreativeModeTab> categories = new ArrayList<>(raw.size());
        CreativeModeTab searchTab = null;
        CreativeModeTab invTab = null;
        CreativeModeTab hotbarTab = null;
        for (CreativeModeTab tab : raw) {
            switch (tab.getType()) {
                case SEARCH -> searchTab = tab;
                case INVENTORY -> invTab = tab;
                case HOTBAR -> hotbarTab = tab;
                default -> categories.add(tab);
            }
        }
        if (searchTab != null) {
            utility.add(searchTab);
        }
        if (invTab != null) {
            utility.add(invTab);
        }
        if (hotbarTab != null) {
            utility.add(hotbarTab);
        }
        List<CreativeModeTab> combined = new ArrayList<>(utility.size() + categories.size());
        combined.addAll(utility);
        combined.addAll(categories);
        this.orderedTabs = combined;
        this.categorySeparatorIndex = utility.size();
    }

    public void selectRodelTab(CreativeModeTab tab) {
        if (tab == null) {
            return;
        }
        this.selectTab(tab);
        parkVanillaSearchBox();
        if (tab.getType() == CreativeModeTab.Type.SEARCH) {
            this.currentSearchQuery = "";
            if (this.searchBox != null) {
                this.searchBox.setValue("");
            }
            containerHost.view().stationTextInput().text("");
            containerHost.view().stationTextInput().enabled(true);
            containerHost.view().stationTextInput().visible(true);
            containerHost.uiRoot().focus(containerHost.view().stationTextInput());
        } else {
            containerHost.clearFocus();
        }
        if (this.minecraft != null) {
            AbstractWidget.playButtonClickSound(this.minecraft.getSoundManager());
        }
    }

    private void onRodelSearchChanged(String query) {
        if (selectedTab == null || selectedTab.getType() != CreativeModeTab.Type.SEARCH) {
            return;
        }
        String safe = query != null ? query : "";
        this.currentSearchQuery = safe;
        if (this.searchBox != null) {
            this.searchBox.setValue(safe);
        }
        this.refreshSearchResults();
        parkVanillaSearchBox();
    }

    private boolean isHoveringInteractive(float lx, float ly) {
        if (this.canScroll() && activeGeometry.scrollbarTrackRect().contains(lx, ly)) {
            return true;
        }
        for (int i = 0; i < orderedTabs.size() && i < activeGeometry.interactiveRects().size(); i++) {
            if (activeGeometry.interactive(i).contains(lx, ly)) {
                return true;
            }
        }
        return false;
    }

    private boolean handleCreativeClick(float lx, float ly, int coreButton) {
        if (coreButton != 0) {
            return false;
        }
        if (this.canScroll() && activeGeometry.scrollbarTrackRect().contains(lx, ly)) {
            draggingScrollbar = true;
            updateScrollFromLogicalY(ly);
            return true;
        }
        for (int i = 0; i < orderedTabs.size() && i < activeGeometry.interactiveRects().size(); i++) {
            if (activeGeometry.interactive(i).contains(lx, ly)) {
                selectRodelTab(orderedTabs.get(i));
                return true;
            }
        }
        return false;
    }

    private void updateScrollFromLogicalY(float logicalY) {
        Rect track = activeGeometry.scrollbarTrackRect();
        if (track.isEmpty() || !this.canScroll()) {
            return;
        }
        this.scrollOffs = Mth.clamp((logicalY - track.y()) / Math.max(1f, track.height()), 0f, 1f);
        this.menu.scrollTo(this.scrollOffs);
    }

    private StationLayoutGeometry refreshLayout() {
        rebuildOrderedTabs();
        CreativeModeTab active = selectedTab != null ? selectedTab : CreativeModeTabs.getDefaultTab();
        boolean invMode = active.getType() == CreativeModeTab.Type.INVENTORY;
        boolean searchMode = active.getType() == CreativeModeTab.Type.SEARCH;
        StationLayoutGeometry geom = RodelContainerHost.applyContainerFraming(
            StationLayoutSolver.solveCreative(
            this.width / RodelContainerHost.DESIGN_SCALE,
            this.height / RodelContainerHost.DESIGN_SCALE,
            Math.max(1, orderedTabs.size()),
            categorySeparatorIndex,
            invMode,
            searchMode,
            !invMode && this.canScroll(),
            Mth.clamp(this.scrollOffs, 0f, 1f)
            ),
            ImmersiveSceneProfile.NONE
        );
        this.activeGeometry = geom;
        RodelContainerScreenSupport.syncScreenBounds(this, geom.base());

        Map<Slot, Rect> map = new LinkedHashMap<>(this.menu.slots.size());
        if (invMode) {
            for (int i = 0; i < this.menu.slots.size(); i++) {
                Slot slot = this.menu.slots.get(i);
                if (slot == this.destroyItemSlot) {
                    if (!geom.destroySlotRect().isEmpty()) {
                        map.put(slot, SpatialContainerLayout.toGuiRect(geom.destroySlotRect()));
                    }
                    continue;
                }
                if (i >= InventoryMenu.ARMOR_SLOT_START && i < InventoryMenu.ARMOR_SLOT_END) {
                    map.put(slot, SpatialContainerLayout.toGuiRect(geom.stationSlot(i - InventoryMenu.ARMOR_SLOT_START)));
                } else if (i == InventoryMenu.SHIELD_SLOT) {
                    map.put(slot, SpatialContainerLayout.toGuiRect(geom.stationSlot(4)));
                } else if (i >= InventoryMenu.INV_SLOT_START && i < InventoryMenu.INV_SLOT_END) {
                    map.put(slot, SpatialContainerLayout.toGuiRect(geom.stationSlot(5 + (i - InventoryMenu.INV_SLOT_START))));
                } else if (i >= InventoryMenu.USE_ROW_SLOT_START && i < InventoryMenu.USE_ROW_SLOT_END) {
                    int h = i - InventoryMenu.USE_ROW_SLOT_START;
                    if (h < geom.base().hotbarSlotRects().size()) {
                        map.put(slot, SpatialContainerLayout.toGuiRect(geom.base().hotbarSlotRects().get(h)));
                    }
                }
            }
        } else {
            for (int i = 0; i < 45 && i < this.menu.slots.size() && i < geom.stationSlotRects().size(); i++) {
                map.put(this.menu.slots.get(i), SpatialContainerLayout.toGuiRect(geom.stationSlot(i)));
            }
            for (int c = 0; c < 9 && (45 + c) < this.menu.slots.size() && c < geom.base().hotbarSlotRects().size(); c++) {
                map.put(this.menu.slots.get(45 + c), SpatialContainerLayout.toGuiRect(geom.base().hotbarSlotRects().get(c)));
            }
        }
        this.activeSlotRectsGui = map;
        return geom;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Rendered inside extractRenderState via RodelContainerHost.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.pointerGuiX = mouseX;
        this.pointerGuiY = mouseY;
        if (this.minecraft == null || this.minecraft.player == null) {
            return;
        }
        parkVanillaSearchBox();
        StationLayoutGeometry geom = refreshLayout();

        Slot previousHovered = this.hoveredSlot;
        this.hoveredSlot = this.getHoveredSlot(mouseX, mouseY);
        if (previousHovered != null && previousHovered != this.hoveredSlot) {
            this.onStopHovering(previousHovered);
        }

        CreativeModeTab active = selectedTab != null ? selectedTab : CreativeModeTabs.getDefaultTab();
        boolean invMode = active.getType() == CreativeModeTab.Type.INVENTORY;
        boolean searchMode = active.getType() == CreativeModeTab.Type.SEARCH;
        ContainerStrings strings = RodelContainerHost.buildLocalizedStrings();
        ContainerStationStrings stationStrings = RodelContainerHost.buildLocalizedStationStrings();

        int bagStart = invMode ? InventoryMenu.INV_SLOT_START : 999;
        ContainerChromeState.PlayerTelemetry telemetry = RodelContainerHost.captureTelemetry(
            this.minecraft,
            this.menu,
            bagStart,
            -1
        );

        List<ContainerSlotModel> slotModels = new ArrayList<>(this.menu.slots.size());
        int selectedHotbar = telemetry.selectedHotbarSlot();
        if (invMode) {
            for (int i = 0; i < this.menu.slots.size(); i++) {
                Slot slot = this.menu.slots.get(i);
                if (slot == this.destroyItemSlot) {
                    continue;
                }
                if (i == 5) {
                    slotModels.add(RodelContainerScreenSupport.createSlotModel(
                        this, slot, geom.stationSlot(0), ContainerSlotModel.SlotKind.ARMOR_HELMET, false, false, ""
                    ));
                } else if (i == 6) {
                    slotModels.add(RodelContainerScreenSupport.createSlotModel(
                        this, slot, geom.stationSlot(1), ContainerSlotModel.SlotKind.ARMOR_CHESTPLATE, false, false, ""
                    ));
                } else if (i == 7) {
                    slotModels.add(RodelContainerScreenSupport.createSlotModel(
                        this, slot, geom.stationSlot(2), ContainerSlotModel.SlotKind.ARMOR_LEGGINGS, false, false, ""
                    ));
                } else if (i == 8) {
                    slotModels.add(RodelContainerScreenSupport.createSlotModel(
                        this, slot, geom.stationSlot(3), ContainerSlotModel.SlotKind.ARMOR_BOOTS, false, false, ""
                    ));
                } else if (i == InventoryMenu.SHIELD_SLOT) {
                    slotModels.add(RodelContainerScreenSupport.createSlotModel(
                        this, slot, geom.stationSlot(4), ContainerSlotModel.SlotKind.OFFHAND_SHIELD, false, false, ""
                    ));
                } else if (i >= InventoryMenu.INV_SLOT_START && i < InventoryMenu.INV_SLOT_END) {
                    slotModels.add(RodelContainerScreenSupport.createSlotModel(
                        this, slot, geom.stationSlot(5 + (i - InventoryMenu.INV_SLOT_START)),
                        ContainerSlotModel.SlotKind.STANDARD, false, false, ""
                    ));
                } else if (i >= InventoryMenu.USE_ROW_SLOT_START && i < InventoryMenu.USE_ROW_SLOT_END) {
                    int h = i - InventoryMenu.USE_ROW_SLOT_START;
                    if (h < geom.base().hotbarSlotRects().size()) {
                        slotModels.add(RodelContainerScreenSupport.createSlotModel(
                            this, slot, geom.base().hotbarSlotRects().get(h),
                            ContainerSlotModel.SlotKind.HOTBAR, false, h == selectedHotbar, Integer.toString(h + 1)
                        ));
                    }
                }
            }
        } else {
            for (int i = 0; i < 45 && i < this.menu.slots.size() && i < geom.stationSlotRects().size(); i++) {
                slotModels.add(RodelContainerScreenSupport.createSlotModel(
                    this, this.menu.slots.get(i), geom.stationSlot(i),
                    ContainerSlotModel.SlotKind.STANDARD, false, false, ""
                ));
            }
            for (int c = 0; c < 9 && (45 + c) < this.menu.slots.size() && c < geom.base().hotbarSlotRects().size(); c++) {
                slotModels.add(RodelContainerScreenSupport.createSlotModel(
                    this, this.menu.slots.get(45 + c), geom.base().hotbarSlotRects().get(c),
                    ContainerSlotModel.SlotKind.HOTBAR, false, c == selectedHotbar, Integer.toString(c + 1)
                ));
            }
        }

        float px = mouseX / RodelContainerHost.DESIGN_SCALE;
        float py = mouseY / RodelContainerHost.DESIGN_SCALE;
        int selectedTabIdx = -1;
        int hoveredTabIdx = -1;
        List<ContainerStationModel.CreativeTabEntry> tabEntries = new ArrayList<>(orderedTabs.size());
        for (int i = 0; i < orderedTabs.size(); i++) {
            CreativeModeTab tab = orderedTabs.get(i);
            boolean isSel = tab == active;
            boolean isHov = i < geom.interactiveRects().size() && geom.interactive(i).contains(px, py);
            if (isSel) {
                selectedTabIdx = i;
            }
            if (isHov) {
                hoveredTabIdx = i;
            }
            tabEntries.add(new ContainerStationModel.CreativeTabEntry(
                i,
                tab.getDisplayName().getString(),
                mapTabMode(tab.getType()),
                isSel,
                isHov
            ));
        }

        int totalItems = invMode ? 36 : this.menu.items.size();
        String countText = invMode
            ? (telemetry.backpackUsed() + " / 27")
            : String.format(Locale.ROOT, stationStrings.creativeItemsCountFormat(), totalItems);
        boolean destroyHovered = invMode && !geom.destroySlotRect().isEmpty() && geom.destroySlotRect().contains(px, py);

        ContainerStationModel.Creative creativeModel = new ContainerStationModel.Creative(
            mapTabMode(active.getType()),
            active.getDisplayName().getString(),
            selectedTabIdx,
            hoveredTabIdx,
            totalItems,
            categorySeparatorIndex,
            !invMode && this.canScroll(),
            Mth.clamp(this.scrollOffs, 0f, 1f),
            destroyHovered,
            countText,
            tabEntries
        );
        ContainerStationState stationState = new ContainerStationState(
            geom,
            creativeModel,
            searchMode,
            searchMode,
            currentSearchQuery,
            stationStrings.creativeSearchPlaceholder(),
            50,
            countText
        );

        IconId headerIcon = switch (active.getType()) {
            case SEARCH -> IconId.SEARCH;
            case INVENTORY -> IconId.BACKPACK;
            case HOTBAR -> IconId.SAVE;
            default -> IconId.SPARKLE;
        };
        ContainerChromeState chromeState = new ContainerChromeState(
            ContainerKind.CREATIVE,
            active.getDisplayName().getString(),
            headerIcon,
            geom.base(),
            false,
            false,
            false,
            telemetry,
            slotModels,
            SideCatalogState.HIDDEN,
            List.of(),
            px,
            py,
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
            invMode ? () -> renderPlayerShowcase(graphics, geom) : null,
            () -> renderCategoryTabIcons(graphics, geom),
            () -> RodelContainerScreenSupport.renderInjectedModWidgets(this, graphics, mouseX, mouseY, partialTick, List.of()),
            () -> {
                if (this.hoveredSlot != null && this.hoveredSlot == this.destroyItemSlot) {
                    graphics.setTooltipForNextFrame(this.font, TRASH_SLOT_TOOLTIP, mouseX, mouseY);
                } else if (this.hoveredSlot != null) {
                    this.extractTooltip(graphics, mouseX, mouseY);
                }
            }
        );
    }

    private void renderPlayerShowcase(GuiGraphicsExtractor graphics, StationLayoutGeometry geom) {
        if (this.minecraft == null || this.minecraft.player == null || geom.previewStageRect().isEmpty()) {
            return;
        }
        Rect stageGui = SpatialContainerLayout.toGuiRect(geom.previewStageRect());
        Rect pedGui = SpatialContainerLayout.toGuiRect(geom.previewPedestalRect());
        int x0 = Math.round(stageGui.x());
        int y0 = Math.round(stageGui.y() + 2f);
        int x1 = Math.round(stageGui.right());
        int y1 = Math.round(pedGui.isEmpty() ? stageGui.bottom() : (pedGui.y() - 1f));
        int entityScale = Math.max(24, Math.round((y1 - y0) * 0.42f));
        float cx = (x0 + x1) * 0.5f;
        float cy = (y0 + y1) * 0.5f;
        float dx = Math.max(-90f, Math.min(90f, this.pointerGuiX - cx));
        float dy = Math.max(-50f, Math.min(50f, this.pointerGuiY - cy));
        InventoryScreen.extractEntityInInventoryFollowsMouse(
            graphics,
            x0,
            y0,
            x1,
            y1,
            entityScale,
            0.0625f,
            cx + dx * 0.42f,
            cy + dy * 0.30f,
            this.minecraft.player
        );
    }

    private void renderCategoryTabIcons(GuiGraphicsExtractor graphics, StationLayoutGeometry geom) {
        for (int i = 0; i < orderedTabs.size() && i < geom.interactiveRects().size(); i++) {
            ItemStack icon = orderedTabs.get(i).getIconItem();
            if (icon.isEmpty()) {
                continue;
            }
            Rect rowGui = SpatialContainerLayout.toGuiRect(geom.interactive(i));
            int drawX = Math.round(rowGui.x() + 4f);
            int drawY = Math.round(rowGui.y() + (rowGui.height() - 16f) * 0.5f);
            RodelItemSlotRenderer.renderNativeItemAt(graphics, icon, drawX, drawY, true, i + 1);
        }
    }

    private static ContainerStationModel.Creative.CreativeTabMode mapTabMode(CreativeModeTab.Type type) {
        return switch (type) {
            case SEARCH -> ContainerStationModel.Creative.CreativeTabMode.SEARCH;
            case HOTBAR -> ContainerStationModel.Creative.CreativeTabMode.HOTBAR;
            case INVENTORY -> ContainerStationModel.Creative.CreativeTabMode.INVENTORY;
            default -> ContainerStationModel.Creative.CreativeTabMode.CATEGORY;
        };
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (containerHost.mouseClicked(event)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingScrollbar) {
            updateScrollFromLogicalY((float) (event.y() / RodelContainerHost.DESIGN_SCALE));
            return true;
        }
        if (containerHost.mouseDragged(event)) {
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
        if (containerHost.mouseReleased(event)) {
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!this.canScroll()) {
            return false;
        }
        float lx = (float) (mouseX / RodelContainerHost.DESIGN_SCALE);
        float ly = (float) (mouseY / RodelContainerHost.DESIGN_SCALE);
        if (activeGeometry.base().workstationCardRect().contains(lx, ly)) {
            this.scrollOffs = this.menu.subtractInputFromScroll(this.scrollOffs, scrollY);
            this.menu.scrollTo(this.scrollOffs);
            return true;
        }
        return false;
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
        return containerHost.capturesTextInput();
    }

    @Override
    public void clearFocus() {
        containerHost.clearFocus();
        super.clearFocus();
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        return containerHost.preeditUpdated(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (ignoreNextCharTyped) {
            ignoreNextCharTyped = false;
            return true;
        }
        return containerHost.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        ignoreNextCharTyped = false;
        if (containerHost.keyPressed(event)) {
            return true;
        }
        if (selectedTab != null
            && selectedTab.getType() != CreativeModeTab.Type.SEARCH
            && this.minecraft != null
            && this.minecraft.options.keyChat.matches(event)
        ) {
            ignoreNextCharTyped = true;
            selectRodelTab(CreativeModeTabs.searchTab());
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
