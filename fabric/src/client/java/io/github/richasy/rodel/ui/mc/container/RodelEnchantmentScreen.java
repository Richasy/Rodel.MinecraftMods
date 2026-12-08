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
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.EnchantmentNames;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Rodel Spatial Field Studio adapter extending vanilla {@link EnchantmentScreen}, combining a live
 * animated 3D Enchanting Book lectern with 3 interactive tier offer cards and authentic Minecraft
 * clue + lapis + level requirement tooltips.
 */
public final class RodelEnchantmentScreen extends EnchantmentScreen
    implements RodelContainerScreenMarker, ImmersiveScreenMarker {
    private static final int BAG_START = 2;
    private static final int HOTBAR_START = 29;

    private final RodelContainerHost containerHost = new RodelContainerHost();
    private StationLayoutGeometry activeGeometry = StationLayoutGeometry.EMPTY;
    private Map<Slot, Rect> activeSlotRectsGui = Map.of();

    public RodelEnchantmentScreen(EnchantmentMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static RodelEnchantmentScreen fromVanilla(EnchantmentScreen vanilla, Inventory inventory) {
        return new RodelEnchantmentScreen(vanilla.getMenu(), inventory, vanilla.getTitle());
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
                this::handleOfferClick,
                null,
                this::isHoveringAvailableOffer
            );
        }
    }

    private boolean isHoveringAvailableOffer(float logicalX, float logicalY) {
        if (this.minecraft == null || this.minecraft.player == null) {
            return false;
        }
        int lapis = this.menu.getGoldCount();
        boolean infinite = this.minecraft.player.hasInfiniteMaterials();
        int level = this.minecraft.player.experienceLevel;
        for (int i = 0; i < 3 && i < activeGeometry.interactiveRects().size(); i++) {
            int cost = this.menu.costs[i];
            boolean avail = cost > 0 && (infinite || (lapis >= i + 1 && level >= cost));
            if (avail && activeGeometry.interactive(i).contains(logicalX, logicalY)) {
                return true;
            }
        }
        return false;
    }

    private boolean handleOfferClick(float logicalX, float logicalY, int coreButton) {
        if (coreButton != 0 || this.minecraft == null || this.minecraft.player == null || this.minecraft.gameMode == null) {
            return false;
        }
        for (int i = 0; i < 3 && i < activeGeometry.interactiveRects().size(); i++) {
            if (activeGeometry.interactive(i).contains(logicalX, logicalY)) {
                if (this.menu.clickMenuButton(this.minecraft.player, i)) {
                    this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, i);
                }
                return true;
            }
        }
        return false;
    }

    private StationLayoutGeometry refreshLayout() {
        StationLayoutGeometry geom = StationLayoutSolver.solveEnchanting(
            this.width / RodelContainerHost.DESIGN_SCALE,
            this.height / RodelContainerHost.DESIGN_SCALE
        ).withFraming(
            RodelContainerHost.activeFramingMode(ImmersiveSceneProfile.WORKSTATION),
            RodelContainerHost.activeRightDockReserveLogical(this.width / RodelContainerHost.DESIGN_SCALE)
        );
        this.activeGeometry = geom;
        RodelContainerScreenSupport.syncScreenBounds(this, geom.base());

        Map<Slot, Rect> map = new LinkedHashMap<>(this.menu.slots.size());
        if (this.menu.slots.size() >= 2) {
            map.put(this.menu.slots.get(0), SpatialContainerLayout.toGuiRect(geom.stationSlot(0)));
            map.put(this.menu.slots.get(1), SpatialContainerLayout.toGuiRect(geom.stationSlot(1)));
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
            -1
        );

        List<ContainerSlotModel> slotModels = new ArrayList<>(this.menu.slots.size());
        if (this.menu.slots.size() >= 2) {
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(0), geom.stationSlot(0),
                ContainerSlotModel.SlotKind.INGREDIENT, false, false, ""
            ));
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(1), geom.stationSlot(1),
                ContainerSlotModel.SlotKind.FUEL, false, false, ""
            ));
        }
        RodelContainerScreenSupport.appendPlayerInventorySlotModels(
            this, geom.base(), BAG_START, HOTBAR_START, telemetry.selectedHotbarSlot(), slotModels
        );

        float pointerLogicalX = mouseX / RodelContainerHost.DESIGN_SCALE;
        float pointerLogicalY = mouseY / RodelContainerHost.DESIGN_SCALE;
        float layoutPointerX = containerHost.toLayoutLogicalX(mouseX);
        float layoutPointerY = containerHost.toLayoutLogicalY(mouseY);
        int lapis = this.menu.getGoldCount();
        boolean infinite = this.minecraft.player != null && this.minecraft.player.hasInfiniteMaterials();
        int playerLevel = this.minecraft.player != null ? this.minecraft.player.experienceLevel : 0;

        EnchantmentNames.getInstance().initSeed(this.menu.getEnchantmentSeed());
        List<ContainerStationModel.EnchantOffer> offers = new ArrayList<>(3);
        int hoveredTier = -1;
        for (int i = 0; i < 3; i++) {
            int cost = this.menu.costs[i];
            boolean present = cost > 0;
            boolean avail = present && (infinite || (lapis >= i + 1 && playerLevel >= cost));
            boolean hov = i < geom.interactiveRects().size()
                && geom.interactive(i).contains(layoutPointerX, layoutPointerY);
            if (hov && present) {
                hoveredTier = i;
            }
            String clueName = "";
            String runeText = "";
            if (present) {
                runeText = EnchantmentNames.getInstance().getRandomName(this.font, 86).getString();
                Optional<Holder.Reference<Enchantment>> clue = resolveClueHolder(i);
                if (clue.isPresent()) {
                    clueName = Enchantment.getFullname(clue.get(), this.menu.levelClue[i]).getString() + " ...?";
                }
            }
            offers.add(new ContainerStationModel.EnchantOffer(
                i,
                cost,
                i + 1,
                clueName,
                runeText,
                present,
                avail,
                hov
            ));
        }

        ContainerStationModel.Enchanting enchModel = new ContainerStationModel.Enchanting(
            lapis,
            playerLevel,
            infinite,
            offers
        );
        ContainerStationState stationState = ContainerStationState.withHeaderMeta(
            geom,
            enchModel,
            "Lv." + playerLevel + "  ·  " + stationStrings.lapisUnitLabel() + " " + lapis
        );

        ContainerChromeState chromeState = new ContainerChromeState(
            ContainerKind.ENCHANTING,
            this.title.getString(),
            IconId.SPARKLE,
            geom.base(),
            false,
            false,
            false,
            telemetry,
            slotModels,
            SideCatalogState.HIDDEN,
            List.of(),
            pointerLogicalX,
            pointerLogicalY,
            stationState
        );

        final int hoveredOfferIndex = hoveredTier;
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
            () -> render3dBookLectern(graphics, geom),
            null,
            () -> RodelContainerScreenSupport.renderInjectedModWidgets(this, graphics, mouseX, mouseY, partialTick, List.of()),
            () -> {
                if (this.hoveredSlot != null) {
                    this.extractTooltip(graphics, mouseX, mouseY);
                } else if (hoveredOfferIndex >= 0 && this.menu.getCarried().isEmpty()) {
                    renderOfferTooltip(graphics, hoveredOfferIndex, lapis, infinite, playerLevel, mouseX, mouseY);
                }
            }
        );
    }

    private void render3dBookLectern(GuiGraphicsExtractor graphics, StationLayoutGeometry geom) {
        if (this.minecraft == null || this.bookModel == null || geom.previewStageRect().isEmpty()) {
            return;
        }
        float delta = this.minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float openAmt = Mth.lerp(delta, this.oOpen, this.open);
        float flipAmt = Mth.lerp(delta, this.oFlip, this.flip);
        Rect stageGui = containerHost.toScreenSlotRectGui(SpatialContainerLayout.toGuiRect(geom.previewStageRect()));
        Rect pedGui = containerHost.toScreenSlotRectGui(SpatialContainerLayout.toGuiRect(geom.previewPedestalRect()));
        float availTop = stageGui.y() + 4f;
        float availBottom = pedGui.isEmpty() ? (stageGui.bottom() - 4f) : (pedGui.y() - 4f);
        float availW = Math.max(38f, stageGui.width() - 8f);
        float availH = Math.max(31f, availBottom - availTop);
        // Vanilla GuiBookModelRenderer pins vertical origin at y0 + 17 GUI px regardless of height;
        // keep scale <= 42f so open/flipping pages never clip top headroom, and center the PiP viewport
        // above the lectern pedestal.
        float bookScale = Math.min(42f, Math.min(availW, availH) * 0.90f);
        int boxW = Math.min(Math.round(availW), 56);
        int boxH = Math.min(Math.round(availH), 42);
        int cx = Math.round(stageGui.x() + stageGui.width() * 0.5f);
        int cy = Math.round(availTop + availH * 0.54f);
        int x0 = cx - boxW / 2;
        int y0 = Math.max(Math.round(availTop), cy - 17);
        int x1 = x0 + boxW;
        int y1 = Math.min(Math.round(availBottom), y0 + boxH);
        graphics.book(
            this.bookModel,
            EnchantmentScreen.ENCHANTING_BOOK_LOCATION,
            bookScale,
            openAmt,
            flipAmt,
            x0,
            y0,
            x1,
            y1
        );
    }

    private Optional<Holder.Reference<Enchantment>> resolveClueHolder(int tier) {
        if (this.minecraft == null || this.minecraft.level == null) {
            return Optional.empty();
        }
        return this.minecraft.level.registryAccess()
            .lookupOrThrow(Registries.ENCHANTMENT)
            .get(this.menu.enchantClue[tier]);
    }

    private void renderOfferTooltip(
        GuiGraphicsExtractor graphics,
        int tier,
        int lapis,
        boolean infinite,
        int playerLevel,
        int mouseX,
        int mouseY
    ) {
        int cost = this.menu.costs[tier];
        if (cost <= 0) {
            return;
        }
        List<Component> lines = new ArrayList<>(4);
        Optional<Holder.Reference<Enchantment>> clue = resolveClueHolder(tier);
        if (clue.isPresent()) {
            lines.add(Component.translatable(
                "container.enchant.clue",
                Enchantment.getFullname(clue.get(), this.menu.levelClue[tier])
            ).withStyle(ChatFormatting.WHITE));
        }
        if (!infinite) {
            lines.add(CommonComponents.EMPTY);
            if (playerLevel < cost) {
                lines.add(Component.translatable("container.enchant.level.requirement", cost).withStyle(ChatFormatting.RED));
            } else {
                int req = tier + 1;
                MutableComponent lapisLine = req == 1
                    ? Component.translatable("container.enchant.lapis.one")
                    : Component.translatable("container.enchant.lapis.many", req);
                lines.add(lapisLine.withStyle(lapis >= req ? ChatFormatting.GRAY : ChatFormatting.RED));
                MutableComponent lvlLine = req == 1
                    ? Component.translatable("container.enchant.level.one")
                    : Component.translatable("container.enchant.level.many", req);
                lines.add(lvlLine.withStyle(ChatFormatting.GRAY));
            }
        }
        graphics.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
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
