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
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.BeaconScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetBeaconPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Rodel Spatial Field Studio adapter extending vanilla {@link BeaconScreen}, featuring direct
 * borderless-icon Primary &amp; Secondary effect matrices, live 4-step Pyramid Tier indicator,
 * payment tribute slot, and Confirm/Cancel actions sending {@link ServerboundSetBeaconPacket}.
 */
public final class RodelBeaconScreen extends BeaconScreen
    implements RodelContainerScreenMarker, ImmersiveScreenMarker {
    private static final int BAG_START = 1;
    private static final int HOTBAR_START = 28;

    private final RodelContainerHost containerHost = new RodelContainerHost();
    private StationLayoutGeometry activeGeometry = StationLayoutGeometry.EMPTY;
    private Map<Slot, Rect> activeSlotRectsGui = Map.of();

    public RodelBeaconScreen(BeaconMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static RodelBeaconScreen fromVanilla(BeaconScreen vanilla, Inventory inventory) {
        return new RodelBeaconScreen(vanilla.getMenu(), inventory, vanilla.getTitle());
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
        parkVanillaBeaconButtons();
        refreshLayout();
        if (this.minecraft != null) {
            containerHost.attach(this.minecraft, this.width, this.height, null, null, null, null, null);
            containerHost.view().setStationCallbacks(
                null,
                this::handleBeaconClick,
                this::hoverBeaconTooltip,
                this::isHoveringBeaconControl
            );
        }
    }

    @Override
    public void containerTick() {
        super.containerTick();
        parkVanillaBeaconButtons();
    }

    private void parkVanillaBeaconButtons() {
        for (Object btn : this.beaconButtons) {
            if (btn instanceof AbstractWidget widget) {
                widget.visible = false;
                widget.active = false;
                widget.setPosition(-10_000, -10_000);
            }
        }
    }

    private List<PrimaryEffectSpec> primaryEffects() {
        List<PrimaryEffectSpec> list = new ArrayList<>(5);
        List<List<Holder<MobEffect>>> tiers = BeaconBlockEntity.BEACON_EFFECTS;
        for (int tier = 0; tier < Math.min(3, tiers.size()); tier++) {
            for (Holder<MobEffect> eff : tiers.get(tier)) {
                list.add(new PrimaryEffectSpec(eff, tier + 1));
            }
        }
        return list;
    }

    private boolean isHoveringBeaconControl(float lx, float ly) {
        int levels = this.menu.getLevels();
        List<PrimaryEffectSpec> primaries = primaryEffects();
        for (int i = 0; i < primaries.size() && i < activeGeometry.interactiveRects().size(); i++) {
            if (levels >= primaries.get(i).requiredTier && activeGeometry.interactive(i).contains(lx, ly)) {
                return true;
            }
        }
        if (levels >= 4 && this.primary != null) {
            for (int i = 0; i < activeGeometry.secondaryInteractiveRects().size(); i++) {
                if (activeGeometry.secondaryInteractive(i).contains(lx, ly)) {
                    return true;
                }
            }
        }
        boolean canConfirm = this.menu.hasPayment() && this.primary != null;
        if (canConfirm && activeGeometry.confirmButtonRect().contains(lx, ly)) {
            return true;
        }
        return activeGeometry.cancelButtonRect().contains(lx, ly);
    }

    private @Nullable String hoverBeaconTooltip(float lx, float ly) {
        List<PrimaryEffectSpec> primaries = primaryEffects();
        for (int i = 0; i < primaries.size() && i < activeGeometry.interactiveRects().size(); i++) {
            if (activeGeometry.interactive(i).contains(lx, ly)) {
                return Component.translatable(primaries.get(i).effect.value().getDescriptionId()).getString();
            }
        }
        if (activeGeometry.secondaryInteractiveRects().size() >= 2) {
            if (activeGeometry.secondaryInteractive(0).contains(lx, ly)) {
                return Component.translatable(MobEffects.REGENERATION.value().getDescriptionId()).getString();
            }
            if (activeGeometry.secondaryInteractive(1).contains(lx, ly) && this.primary != null) {
                return Component.translatable(this.primary.value().getDescriptionId()).getString() + " II";
            }
        }
        return null;
    }

    private boolean handleBeaconClick(float lx, float ly, int coreButton) {
        if (coreButton != 0 || this.minecraft == null) {
            return false;
        }
        int levels = this.menu.getLevels();
        List<PrimaryEffectSpec> primaries = primaryEffects();
        for (int i = 0; i < primaries.size() && i < activeGeometry.interactiveRects().size(); i++) {
            PrimaryEffectSpec spec = primaries.get(i);
            if (activeGeometry.interactive(i).contains(lx, ly)) {
                if (levels >= spec.requiredTier) {
                    this.primary = spec.effect;
                    if (levels < 4) {
                        this.secondary = null;
                    } else if (this.secondary != null && !this.secondary.equals(MobEffects.REGENERATION)) {
                        this.secondary = this.primary;
                    }
                    AbstractWidget.playButtonClickSound(this.minecraft.getSoundManager());
                }
                return true;
            }
        }

        if (activeGeometry.secondaryInteractiveRects().size() >= 2) {
            if (activeGeometry.secondaryInteractive(0).contains(lx, ly)) {
                if (levels >= 4 && this.primary != null) {
                    this.secondary = MobEffects.REGENERATION;
                    AbstractWidget.playButtonClickSound(this.minecraft.getSoundManager());
                }
                return true;
            }
            if (activeGeometry.secondaryInteractive(1).contains(lx, ly)) {
                if (levels >= 4 && this.primary != null) {
                    this.secondary = this.primary;
                    AbstractWidget.playButtonClickSound(this.minecraft.getSoundManager());
                }
                return true;
            }
        }

        if (activeGeometry.confirmButtonRect().contains(lx, ly)) {
            if (this.menu.hasPayment() && this.primary != null && this.minecraft.getConnection() != null) {
                this.minecraft.getConnection().send(new ServerboundSetBeaconPacket(
                    Optional.ofNullable(this.primary),
                    Optional.ofNullable(this.secondary)
                ));
                if (this.minecraft.player != null) {
                    this.minecraft.player.closeContainer();
                }
                AbstractWidget.playButtonClickSound(this.minecraft.getSoundManager());
            }
            return true;
        }

        if (activeGeometry.cancelButtonRect().contains(lx, ly)) {
            if (this.minecraft.player != null) {
                this.minecraft.player.closeContainer();
            }
            AbstractWidget.playButtonClickSound(this.minecraft.getSoundManager());
            return true;
        }
        return false;
    }

    private StationLayoutGeometry refreshLayout() {
        StationLayoutGeometry geom = StationLayoutSolver.solveBeacon(
            this.width / RodelContainerHost.DESIGN_SCALE,
            this.height / RodelContainerHost.DESIGN_SCALE
        ).withFraming(
            RodelContainerHost.activeFramingMode(ImmersiveSceneProfile.WORKSTATION),
            RodelContainerHost.activeRightDockReserveLogical(this.width / RodelContainerHost.DESIGN_SCALE)
        );
        this.activeGeometry = geom;
        RodelContainerScreenSupport.syncScreenBounds(this, geom.base());

        Map<Slot, Rect> map = new LinkedHashMap<>(this.menu.slots.size());
        if (!this.menu.slots.isEmpty()) {
            map.put(this.menu.slots.get(0), SpatialContainerLayout.toGuiRect(geom.stationSlot(0)));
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
        if (!this.menu.slots.isEmpty()) {
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(0), geom.stationSlot(0),
                ContainerSlotModel.SlotKind.INGREDIENT, false, false, ""
            ));
        }
        RodelContainerScreenSupport.appendPlayerInventorySlotModels(
            this, geom.base(), BAG_START, HOTBAR_START, telemetry.selectedHotbarSlot(), slotModels
        );

        float px = mouseX / RodelContainerHost.DESIGN_SCALE;
        float py = mouseY / RodelContainerHost.DESIGN_SCALE;
        float layoutPx = containerHost.toLayoutLogicalX(mouseX);
        float layoutPy = containerHost.toLayoutLogicalY(mouseY);
        int levels = this.menu.getLevels();
        List<PrimaryEffectSpec> primaries = primaryEffects();
        List<ContainerStationModel.BeaconEffectButton> priBtns = new ArrayList<>(primaries.size());
        for (int i = 0; i < primaries.size(); i++) {
            PrimaryEffectSpec spec = primaries.get(i);
            boolean unlocked = levels >= spec.requiredTier;
            boolean selected = spec.effect.equals(this.primary);
            boolean hovered = i < geom.interactiveRects().size() && geom.interactive(i).contains(layoutPx, layoutPy);
            priBtns.add(new ContainerStationModel.BeaconEffectButton(
                i,
                spec.requiredTier,
                Component.translatable(spec.effect.value().getDescriptionId()).getString(),
                unlocked,
                selected,
                hovered
            ));
        }

        boolean secUnlocked = levels >= 4 && this.primary != null;
        List<ContainerStationModel.BeaconEffectButton> secBtns = List.of(
            new ContainerStationModel.BeaconEffectButton(
                0,
                4,
                Component.translatable(MobEffects.REGENERATION.value().getDescriptionId()).getString(),
                secUnlocked,
                MobEffects.REGENERATION.equals(this.secondary),
                !geom.secondaryInteractiveRects().isEmpty() && geom.secondaryInteractive(0).contains(layoutPx, layoutPy)
            ),
            new ContainerStationModel.BeaconEffectButton(
                1,
                4,
                this.primary != null
                    ? Component.translatable(this.primary.value().getDescriptionId()).getString() + " II"
                    : "",
                secUnlocked,
                this.primary != null && this.primary.equals(this.secondary),
                geom.secondaryInteractiveRects().size() > 1 && geom.secondaryInteractive(1).contains(layoutPx, layoutPy)
            )
        );

        boolean canConfirm = this.menu.hasPayment() && this.primary != null;
        ContainerStationModel.Beacon beaconModel = new ContainerStationModel.Beacon(
            levels,
            this.menu.hasPayment(),
            canConfirm,
            geom.confirmButtonRect().contains(layoutPx, layoutPy),
            geom.cancelButtonRect().contains(layoutPx, layoutPy),
            priBtns,
            secBtns
        );
        ContainerStationState stationState = ContainerStationState.withHeaderMeta(
            geom,
            beaconModel,
            String.format(Locale.ROOT, stationStrings.beaconTierFormat(), levels)
        );

        ContainerChromeState chromeState = new ContainerChromeState(
            ContainerKind.BEACON,
            this.title.getString(),
            IconId.SPARKLE,
            geom.base(),
            false,
            false,
            canConfirm,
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
            () -> renderBeaconEffectSprites(graphics, geom, primaries, levels),
            () -> RodelContainerScreenSupport.renderInjectedModWidgets(this, graphics, mouseX, mouseY, partialTick, this.beaconButtons),
            () -> {
                if (this.hoveredSlot != null) {
                    this.extractTooltip(graphics, mouseX, mouseY);
                }
            }
        );
    }

    private void renderBeaconEffectSprites(
        GuiGraphicsExtractor graphics,
        StationLayoutGeometry geom,
        List<PrimaryEffectSpec> primaries,
        int levels
    ) {
        for (int i = 0; i < primaries.size() && i < geom.interactiveRects().size(); i++) {
            PrimaryEffectSpec spec = primaries.get(i);
            boolean unlocked = levels >= spec.requiredTier;
            blitEffectIcon(graphics, geom.interactive(i), spec.effect, unlocked ? 0xFFFFFFFF : 0x66FFFFFF);
        }
        boolean secUnlocked = levels >= 4 && this.primary != null;
        int secTint = secUnlocked ? 0xFFFFFFFF : 0x55FFFFFF;
        if (!geom.secondaryInteractiveRects().isEmpty()) {
            blitEffectIcon(graphics, geom.secondaryInteractive(0), MobEffects.REGENERATION, secTint);
        }
        if (geom.secondaryInteractiveRects().size() > 1) {
            Holder<MobEffect> secEffect = this.primary != null ? this.primary : MobEffects.SPEED;
            blitEffectIcon(graphics, geom.secondaryInteractive(1), secEffect, this.primary != null ? secTint : 0x33FFFFFF);
        }
    }

    private static void blitEffectIcon(
        GuiGraphicsExtractor graphics,
        Rect tileLogical,
        Holder<MobEffect> effect,
        int tintArgb
    ) {
        Rect tileGui = SpatialContainerLayout.toGuiRect(tileLogical);
        if (tileGui.isEmpty()) {
            return;
        }
        Identifier sprite = Hud.getMobEffectSprite(effect);
        int iconSz = Math.max(14, Math.min(18, Math.round(tileGui.width() - 4f)));
        int x = Math.round(tileGui.x() + (tileGui.width() - iconSz) * 0.5f);
        int y = Math.round(tileGui.y() + (tileGui.height() - iconSz) * 0.5f);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, iconSz, iconSz, tintArgb);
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

    private record PrimaryEffectSpec(Holder<MobEffect> effect, int requiredTier) {}
}
