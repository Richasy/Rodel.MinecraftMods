package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.mc.api.RodelContainerScreenMarker;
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
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.NautilusInventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.NautilusInventoryMenu;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Rodel Spatial Field Studio adapter extending vanilla {@link NautilusInventoryScreen} with
 * live 3D Nautilus preview, Saddle &amp; Nautilus Armor sockets, aquatic telemetry, and aligned
 * Backpack + Quickbar modules.
 */
public final class RodelNautilusInventoryScreen extends NautilusInventoryScreen implements RodelContainerScreenMarker {
    private static final int BAG_START = 2;
    private static final int HOTBAR_START = 29;

    private final RodelContainerHost containerHost = new RodelContainerHost();
    private StationLayoutGeometry activeGeometry = StationLayoutGeometry.EMPTY;
    private Map<Slot, Rect> activeSlotRectsGui = Map.of();

    public RodelNautilusInventoryScreen(
        NautilusInventoryMenu menu,
        Inventory inventory,
        AbstractNautilus nautilus,
        int inventoryColumns
    ) {
        super(menu, inventory, nautilus, inventoryColumns);
    }

    public static RodelNautilusInventoryScreen fromVanilla(NautilusInventoryScreen vanilla, Inventory inventory) {
        return new RodelNautilusInventoryScreen(
            vanilla.getMenu(),
            inventory,
            (AbstractNautilus) vanilla.mount,
            vanilla.inventoryColumns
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
        refreshLayout();
        if (this.minecraft != null) {
            containerHost.attach(this.minecraft, this.width, this.height, null, null, null, null, null);
        }
    }

    private StationLayoutGeometry refreshLayout() {
        boolean showSaddle = this.shouldRenderSaddleSlot();
        boolean showArmor = this.shouldRenderArmorSlot();
        StationLayoutGeometry geom = RodelContainerHost.applyContainerFraming(
            StationLayoutSolver.solveMount(
            this.width / RodelContainerHost.DESIGN_SCALE,
            this.height / RodelContainerHost.DESIGN_SCALE,
            ContainerKind.NAUTILUS,
            showSaddle,
            showArmor,
            0
            ),
            ImmersiveSceneProfile.NONE
        );
        this.activeGeometry = geom;
        RodelContainerScreenSupport.syncScreenBounds(this, geom.base());

        Map<Slot, Rect> map = new LinkedHashMap<>(this.menu.slots.size());
        if (showSaddle && !this.menu.slots.isEmpty() && !geom.stationSlot(0).isEmpty()) {
            map.put(this.menu.slots.get(0), SpatialContainerLayout.toGuiRect(geom.stationSlot(0)));
        }
        if (showArmor && this.menu.slots.size() > 1 && !geom.stationSlot(1).isEmpty()) {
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
        this.xMouse = mouseX;
        this.yMouse = mouseY;
        if (this.minecraft == null) {
            return;
        }
        StationLayoutGeometry geom = refreshLayout();

        Slot previousHovered = this.hoveredSlot;
        this.hoveredSlot = this.getHoveredSlot(mouseX, mouseY);
        if (previousHovered != null && previousHovered != this.hoveredSlot) {
            this.onStopHovering(previousHovered);
        }

        boolean showSaddle = this.shouldRenderSaddleSlot();
        boolean showArmor = this.shouldRenderArmorSlot();
        ContainerStrings strings = RodelContainerHost.buildLocalizedStrings();
        ContainerStationStrings stationStrings = RodelContainerHost.buildLocalizedStationStrings();
        ContainerChromeState.PlayerTelemetry telemetry = RodelContainerHost.captureTelemetry(
            this.minecraft,
            this.menu,
            BAG_START,
            -1
        );

        List<ContainerSlotModel> slotModels = new ArrayList<>(this.menu.slots.size());
        if (showSaddle && !this.menu.slots.isEmpty() && !geom.stationSlot(0).isEmpty()) {
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(0), geom.stationSlot(0),
                ContainerSlotModel.SlotKind.ARMOR_CHESTPLATE, false, false, ""
            ));
        }
        if (showArmor && this.menu.slots.size() > 1 && !geom.stationSlot(1).isEmpty()) {
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                this, this.menu.slots.get(1), geom.stationSlot(1),
                ContainerSlotModel.SlotKind.OFFHAND_SHIELD, false, false, ""
            ));
        }
        RodelContainerScreenSupport.appendPlayerInventorySlotModels(
            this, geom.base(), BAG_START, HOTBAR_START, telemetry.selectedHotbarSlot(), slotModels
        );

        int hp = Mth.ceil(this.mount.getHealth());
        int maxHp = Math.max(1, Mth.ceil(this.mount.getMaxHealth()));
        int armor = Math.max(0, this.mount.getArmorValue());
        // AbstractNautilus ridden swim acceleration is 0.0325 * MOVEMENT_SPEED with 0.9 water drag:
        // steady-state terminal speed = (0.0325 / (1.0 - 0.9)) * 20 ticks/s = 6.5 * MOVEMENT_SPEED m/s.
        double speedBlocks = this.mount.getAttributeValue(Attributes.MOVEMENT_SPEED) * 6.5;
        String speedText = String.format(Locale.ROOT, "%.1f m/s", speedBlocks);
        boolean tamed = (this.mount instanceof AbstractNautilus n) && n.isTame();
        boolean saddleEquipped = !this.menu.slots.isEmpty() && this.menu.slots.get(0).hasItem();
        boolean armorEquipped = this.menu.slots.size() > 1 && this.menu.slots.get(1).hasItem();

        ContainerStationModel.Mount mountModel = new ContainerStationModel.Mount(
            true,
            showSaddle,
            showArmor,
            saddleEquipped,
            armorEquipped,
            tamed,
            0,
            0,
            0,
            hp,
            maxHp,
            armor,
            stationStrings.mountSpeedLabel(),
            speedText,
            stationStrings.mountArmorLabel(),
            Integer.toString(armor)
        );
        ContainerStationState stationState = ContainerStationState.withHeaderMeta(
            geom,
            mountModel,
            stationStrings.mountAquaticReadyLabel()
        );

        ContainerChromeState chromeState = new ContainerChromeState(
            ContainerKind.NAUTILUS,
            this.title.getString(),
            IconId.WATER_DROP,
            geom.base(),
            false,
            false,
            false,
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
            () -> renderMountPreview(graphics, geom),
            null,
            () -> RodelContainerScreenSupport.renderInjectedModWidgets(this, graphics, mouseX, mouseY, partialTick, List.of()),
            () -> {
                if (this.hoveredSlot != null) {
                    this.extractTooltip(graphics, mouseX, mouseY);
                }
            }
        );
    }

    private void renderMountPreview(GuiGraphicsExtractor graphics, StationLayoutGeometry geom) {
        if (geom.previewStageRect().isEmpty()) {
            return;
        }
        Rect stageGui = SpatialContainerLayout.toGuiRect(geom.previewStageRect());
        Rect pedGui = SpatialContainerLayout.toGuiRect(geom.previewPedestalRect());
        int x0 = Math.round(stageGui.x());
        int y0 = Math.round(stageGui.y() + 2f);
        int x1 = Math.round(stageGui.right());
        int y1 = Math.round(pedGui.isEmpty() ? stageGui.bottom() : (pedGui.y() - 1f));
        int entityScale = Math.max(24, Math.min(44, Math.round(Math.min(x1 - x0, y1 - y0) * 0.34f)));
        float cx = (x0 + x1) * 0.5f;
        float cy = (y0 + y1) * 0.5f;
        float dx = Math.max(-90f, Math.min(90f, this.xMouse - cx));
        float dy = Math.max(-50f, Math.min(50f, this.yMouse - cy));
        InventoryScreen.extractEntityInInventoryFollowsMouse(
            graphics,
            x0,
            y0,
            x1,
            y1,
            entityScale,
            0.25f,
            cx + dx * 0.42f,
            cy + dy * 0.30f,
            this.mount
        );
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (containerHost.mouseClicked(event)) {
            return true;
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
