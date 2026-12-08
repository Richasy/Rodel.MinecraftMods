package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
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
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rodel Spatial Field Studio adapter extending vanilla {@link MerchantScreen}, presenting a
 * scrollable Left Wing Trade Ledger with crisp discount callouts, Villager progression rail,
 * and direct trade selection that auto-fills payment slots and sends vanilla trade packets.
 */
public final class RodelMerchantScreen extends MerchantScreen implements RodelContainerScreenMarker {
    private static final int VISIBLE_ROWS = 7;
    private static final int BAG_START = 3;
    private static final int HOTBAR_START = 30;

    private final RodelContainerHost containerHost = new RodelContainerHost();
    private StationLayoutGeometry activeGeometry = StationLayoutGeometry.EMPTY;
    private Map<Slot, Rect> activeSlotRectsGui = Map.of();
    private int rodelScrollOff;
    private boolean draggingScrollbar;

    public RodelMerchantScreen(MerchantMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static RodelMerchantScreen fromVanilla(MerchantScreen vanilla, Inventory inventory) {
        return new RodelMerchantScreen(vanilla.getMenu(), inventory, vanilla.getTitle());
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
    public @Nullable Slot hitTestSpatialSlot(double mouseXGui, double mouseYGui) {
        return RodelContainerScreenSupport.hitTestSlots(activeSlotRectsGui, mouseXGui, mouseYGui);
    }

    @Override
    protected void init() {
        super.init();
        parkVanillaTradeButtons();
        refreshLayout();
        if (this.minecraft != null) {
            containerHost.attach(this.minecraft, this.width, this.height, null, null, null, null, null);
            containerHost.view().setStationCallbacks(
                null,
                this::handleMerchantClick,
                null,
                this::isHoveringInteractive
            );
        }
    }

    private void parkVanillaTradeButtons() {
        for (MerchantScreen.TradeOfferButton btn : this.tradeOfferButtons) {
            if (btn != null) {
                btn.visible = false;
                btn.active = false;
                btn.setPosition(-10_000, -10_000);
            }
        }
    }

    private int maxScrollOffset() {
        return Math.max(0, this.menu.getOffers().size() - VISIBLE_ROWS);
    }

    private boolean canScrollOffers() {
        return maxScrollOffset() > 0;
    }

    private float scrollFraction() {
        int max = maxScrollOffset();
        return max > 0 ? Mth.clamp((float) rodelScrollOff / (float) max, 0f, 1f) : 0f;
    }

    private void clampScrollState() {
        rodelScrollOff = Mth.clamp(rodelScrollOff, 0, maxScrollOffset());
    }

    private boolean isHoveringInteractive(float lx, float ly) {
        if (canScrollOffers() && activeGeometry.scrollbarTrackRect().contains(lx, ly)) {
            return true;
        }
        int total = this.menu.getOffers().size();
        for (int i = 0; i < activeGeometry.interactiveRects().size(); i++) {
            if (rodelScrollOff + i < total && activeGeometry.interactive(i).contains(lx, ly)) {
                return true;
            }
        }
        return false;
    }

    private boolean handleMerchantClick(float lx, float ly, int coreButton) {
        if (coreButton != 0 || this.minecraft == null) {
            return false;
        }
        if (canScrollOffers() && activeGeometry.scrollbarTrackRect().contains(lx, ly)) {
            draggingScrollbar = true;
            updateScrollFromLogicalY(ly);
            return true;
        }
        MerchantOffers offers = this.menu.getOffers();
        for (int i = 0; i < activeGeometry.interactiveRects().size(); i++) {
            int offerIdx = rodelScrollOff + i;
            if (offerIdx < offers.size() && activeGeometry.interactive(i).contains(lx, ly)) {
                this.shopItem = offerIdx;
                this.postButtonClick();
                AbstractWidget.playButtonClickSound(this.minecraft.getSoundManager());
                return true;
            }
        }
        return false;
    }

    private void updateScrollFromLogicalY(float logicalY) {
        Rect track = activeGeometry.scrollbarTrackRect();
        int max = maxScrollOffset();
        if (track.isEmpty() || max <= 0) {
            return;
        }
        float frac = Mth.clamp((logicalY - track.y()) / Math.max(1f, track.height()), 0f, 1f);
        rodelScrollOff = Math.round(frac * max);
    }

    private StationLayoutGeometry refreshLayout() {
        clampScrollState();
        StationLayoutGeometry geom = RodelContainerHost.applyContainerFraming(
            StationLayoutSolver.solveMerchant(
            this.width / RodelContainerHost.DESIGN_SCALE,
            this.height / RodelContainerHost.DESIGN_SCALE,
            canScrollOffers(),
            scrollFraction()
            ),
            ImmersiveSceneProfile.NONE
        );
        this.activeGeometry = geom;
        RodelContainerScreenSupport.syncScreenBounds(this, geom.base());

        Map<Slot, Rect> map = new LinkedHashMap<>(this.menu.slots.size());
        if (this.menu.slots.size() >= 3) {
            map.put(this.menu.slots.get(0), SpatialContainerLayout.toGuiRect(geom.stationSlot(0)));
            map.put(this.menu.slots.get(1), SpatialContainerLayout.toGuiRect(geom.stationSlot(1)));
            map.put(this.menu.slots.get(2), SpatialContainerLayout.toGuiRect(geom.stationSlot(2)));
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
        parkVanillaTradeButtons();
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
            2
        );

        List<ContainerSlotModel> slotModels = new ArrayList<>(this.menu.slots.size());
        if (this.menu.slots.size() >= 3) {
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(0), geom.stationSlot(0),
                ContainerSlotModel.SlotKind.INGREDIENT, false, false, ""
            ));
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(1), geom.stationSlot(1),
                ContainerSlotModel.SlotKind.INGREDIENT, false, false, ""
            ));
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(2), geom.stationSlot(2),
                ContainerSlotModel.SlotKind.OUTPUT_LARGE, false, false, ""
            ));
        }
        RodelContainerScreenSupport.appendPlayerInventorySlotModels(
            this, geom.base(), BAG_START, HOTBAR_START, telemetry.selectedHotbarSlot(), slotModels
        );

        float px = mouseX / RodelContainerHost.DESIGN_SCALE;
        float py = mouseY / RodelContainerHost.DESIGN_SCALE;
        MerchantOffers offers = this.menu.getOffers();
        int clampedSelected = (this.shopItem >= 0 && this.shopItem < offers.size()) ? this.shopItem : -1;
        boolean selectedOutOfStock = clampedSelected >= 0 && offers.get(clampedSelected).isOutOfStock();

        int hoveredRow = -1;
        List<ContainerStationModel.MerchantOfferRow> visibleRows = new ArrayList<>(VISIBLE_ROWS);
        for (int i = 0; i < VISIBLE_ROWS && i < geom.interactiveRects().size(); i++) {
            int idx = rodelScrollOff + i;
            if (idx >= offers.size()) {
                break;
            }
            MerchantOffer offer = offers.get(idx);
            boolean rowHovered = geom.interactive(i).contains(px, py);
            if (rowHovered) {
                hoveredRow = i;
            }
            ItemStack baseA = offer.getBaseCostA();
            ItemStack costA = offer.getCostA();
            boolean discounted = baseA.getCount() != costA.getCount();
            visibleRows.add(new ContainerStationModel.MerchantOfferRow(
                idx,
                idx == clampedSelected,
                rowHovered,
                offer.isOutOfStock(),
                !offer.getCostB().isEmpty(),
                discounted,
                discounted ? Integer.toString(baseA.getCount()) : "",
                discounted ? Integer.toString(costA.getCount()) : ""
            ));
        }

        int traderLevel = this.menu.getTraderLevel();
        boolean showLevel = this.menu.showProgressBar() && traderLevel >= 1 && traderLevel <= 5;
        String levelLabel = showLevel ? Component.translatable("merchant.level." + traderLevel).getString() : "";
        boolean showXpBar = this.menu.showProgressBar() && traderLevel >= 1 && traderLevel < 5 && VillagerData.canLevelUp(traderLevel);
        float xpProgress = 0f;
        float futureXpProgress = 0f;
        if (showXpBar) {
            int minXp = VillagerData.getMinXpPerLevel(traderLevel);
            int maxXp = VillagerData.getMaxXpPerLevel(traderLevel);
            int span = Math.max(1, maxXp - minXp);
            int currentXp = this.menu.getTraderXp();
            if (currentXp >= minXp) {
                xpProgress = Mth.clamp((float) (currentXp - minXp) / (float) span, 0f, 1f);
                int futureXp = this.menu.getFutureTraderXp();
                if (futureXp > 0) {
                    futureXpProgress = Mth.clamp((float) futureXp / (float) span, 0f, 1f - xpProgress);
                }
            }
        }

        ItemStack resultStack = this.menu.slots.size() > 2 ? this.menu.slots.get(2).getItem() : ItemStack.EMPTY;
        ContainerStationModel.Merchant merchantModel = new ContainerStationModel.Merchant(
            traderLevel,
            showXpBar,
            xpProgress,
            futureXpProgress,
            levelLabel,
            offers.size(),
            rodelScrollOff,
            clampedSelected,
            hoveredRow,
            canScrollOffers(),
            scrollFraction(),
            selectedOutOfStock,
            !resultStack.isEmpty(),
            resultStack.isEmpty() ? "" : resultStack.getHoverName().getString(),
            visibleRows
        );
        String titleText = showLevel
            ? Component.translatable("merchant.title", this.title, Component.translatable("merchant.level." + traderLevel)).getString()
            : this.title.getString();
        ContainerStationState stationState = ContainerStationState.withHeaderMeta(
            geom,
            merchantModel,
            offers.size() > 0 ? (offers.size() + " " + stationStrings.merchantTradesLabel()) : ""
        );

        ContainerChromeState chromeState = new ContainerChromeState(
            ContainerKind.MERCHANT,
            titleText,
            IconId.PEOPLE,
            geom.base(),
            false,
            false,
            !resultStack.isEmpty(),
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
            null,
            () -> renderOfferRowItems(graphics, geom, offers),
            () -> RodelContainerScreenSupport.renderInjectedModWidgets(
                this, graphics, mouseX, mouseY, partialTick, Arrays.asList(this.tradeOfferButtons)
            ),
            () -> renderMerchantTooltips(graphics, geom, offers, mouseX, mouseY)
        );
    }

    private void renderOfferRowItems(GuiGraphicsExtractor graphics, StationLayoutGeometry geom, MerchantOffers offers) {
        if (this.minecraft == null || offers.isEmpty()) {
            return;
        }
        UiTheme theme = containerHost.uiRoot().theme();
        if (theme == null) {
            return;
        }
        float s = geom.base().scale();
        List<RowItemDraw> draws = new ArrayList<>(VISIBLE_ROWS * 3);

        for (int i = 0; i < VISIBLE_ROWS && i < geom.interactiveRects().size(); i++) {
            int idx = rodelScrollOff + i;
            if (idx >= offers.size()) {
                break;
            }
            MerchantOffer offer = offers.get(idx);
            Rect row = geom.interactive(i);
            ItemStack costA = offer.getCostA();
            ItemStack costB = offer.getCostB();
            ItemStack result = offer.getResult();

            if (!costA.isEmpty()) {
                Rect rA = SpatialContainerLayout.toGuiRect(StationLayoutSolver.merchantRowCostARect(row, s));
                RodelItemSlotRenderer.renderNativeItem(graphics, costA, rA, true, idx * 7 + 1);
                draws.add(new RowItemDraw(costA, rA));
            }
            if (!costB.isEmpty()) {
                Rect rB = SpatialContainerLayout.toGuiRect(StationLayoutSolver.merchantRowCostBRect(row, s));
                RodelItemSlotRenderer.renderNativeItem(graphics, costB, rB, true, idx * 7 + 2);
                draws.add(new RowItemDraw(costB, rB));
            }
            if (!result.isEmpty()) {
                Rect rRes = SpatialContainerLayout.toGuiRect(StationLayoutSolver.merchantRowResultRect(row, s));
                RodelItemSlotRenderer.renderNativeItem(graphics, result, rRes, true, idx * 7 + 3);
                draws.add(new RowItemDraw(result, rRes));
            }
        }

        if (!draws.isEmpty()) {
            graphics.nextStratum();
            for (RowItemDraw draw : draws) {
                RodelItemSlotRenderer.renderItemDecorations(
                    this.minecraft,
                    graphics,
                    this.minecraft.player,
                    draw.stack,
                    draw.rectGui,
                    null,
                    false,
                    theme
                );
            }
        }
    }

    private void renderMerchantTooltips(
        GuiGraphicsExtractor graphics,
        StationLayoutGeometry geom,
        MerchantOffers offers,
        int mouseX,
        int mouseY
    ) {
        if (this.hoveredSlot != null) {
            this.extractTooltip(graphics, mouseX, mouseY);
            return;
        }
        if (!this.menu.getCarried().isEmpty() || offers.isEmpty()) {
            return;
        }
        float lx = mouseX / RodelContainerHost.DESIGN_SCALE;
        float ly = mouseY / RodelContainerHost.DESIGN_SCALE;
        float s = geom.base().scale();

        // Check out-of-stock tooltip on main trading desk arrow
        if (this.shopItem >= 0 && this.shopItem < offers.size()
            && offers.get(this.shopItem).isOutOfStock()
            && this.menu.canRestock()
            && geom.arrowRect().contains(lx, ly)
        ) {
            graphics.setTooltipForNextFrame(this.font, MerchantScreen.DEPRECATED_TOOLTIP, mouseX, mouseY);
            return;
        }

        for (int i = 0; i < VISIBLE_ROWS && i < geom.interactiveRects().size(); i++) {
            int idx = rodelScrollOff + i;
            if (idx >= offers.size()) {
                break;
            }
            Rect row = geom.interactive(i);
            if (!row.contains(lx, ly)) {
                continue;
            }
            MerchantOffer offer = offers.get(idx);
            if (StationLayoutSolver.merchantRowCostARect(row, s).contains(lx, ly) && !offer.getCostA().isEmpty()) {
                graphics.setTooltipForNextFrame(this.font, offer.getCostA(), mouseX, mouseY);
                return;
            }
            if (!offer.getCostB().isEmpty() && StationLayoutSolver.merchantRowCostBRect(row, s).contains(lx, ly)) {
                graphics.setTooltipForNextFrame(this.font, offer.getCostB(), mouseX, mouseY);
                return;
            }
            if (StationLayoutSolver.merchantRowResultRect(row, s).contains(lx, ly) && !offer.getResult().isEmpty()) {
                graphics.setTooltipForNextFrame(this.font, offer.getResult(), mouseX, mouseY);
                return;
            }
            if (offer.isOutOfStock() && this.menu.canRestock() && StationLayoutSolver.merchantRowArrowRect(row, s).contains(lx, ly)) {
                graphics.setTooltipForNextFrame(this.font, MerchantScreen.DEPRECATED_TOOLTIP, mouseX, mouseY);
                return;
            }
        }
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
        float lx = (float) (mouseX / RodelContainerHost.DESIGN_SCALE);
        float ly = (float) (mouseY / RodelContainerHost.DESIGN_SCALE);
        if (canScrollOffers() && activeGeometry.base().leftWingRect().contains(lx, ly)) {
            rodelScrollOff = Mth.clamp((int) Math.round(rodelScrollOff - scrollY), 0, maxScrollOffset());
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

    private record RowItemDraw(ItemStack stack, Rect rectGui) {}
}
