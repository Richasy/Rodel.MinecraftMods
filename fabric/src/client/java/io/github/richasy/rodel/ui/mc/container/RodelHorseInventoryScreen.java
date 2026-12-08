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
import net.minecraft.client.gui.screens.inventory.HorseInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.HorseInventoryMenu;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Rodel Spatial Field Studio adapter extending vanilla {@link HorseInventoryScreen} (covering
 * Horses, Donkeys, Mules, Llamas, Camels, and Skeleton/Zombie Horses) with live 3D mount stage,
 * conditional Saddle/Armor sockets, live speed/jump telemetry, and 3xN Saddlebag cargo grid.
 */
public final class RodelHorseInventoryScreen extends HorseInventoryScreen implements RodelContainerScreenMarker {
    private final RodelContainerHost containerHost = new RodelContainerHost();
    private StationLayoutGeometry activeGeometry = StationLayoutGeometry.EMPTY;
    private Map<Slot, Rect> activeSlotRectsGui = Map.of();

    public RodelHorseInventoryScreen(
        HorseInventoryMenu menu,
        Inventory inventory,
        AbstractHorse horse,
        int inventoryColumns
    ) {
        super(menu, inventory, horse, inventoryColumns);
    }

    public static RodelHorseInventoryScreen fromVanilla(HorseInventoryScreen vanilla, Inventory inventory) {
        return new RodelHorseInventoryScreen(
            vanilla.getMenu(),
            inventory,
            (AbstractHorse) vanilla.mount,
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

    private int chestSlotCount() {
        return Math.max(0, this.inventoryColumns) * 3;
    }

    private int bagStart() {
        return 2 + chestSlotCount();
    }

    private int hotbarStart() {
        return bagStart() + 27;
    }

    private StationLayoutGeometry refreshLayout() {
        boolean showSaddle = this.shouldRenderSaddleSlot();
        boolean showArmor = this.shouldRenderArmorSlot();
        int cols = Math.max(0, this.inventoryColumns);
        StationLayoutGeometry geom = RodelContainerHost.applyContainerFraming(
            StationLayoutSolver.solveMount(
            this.width / RodelContainerHost.DESIGN_SCALE,
            this.height / RodelContainerHost.DESIGN_SCALE,
            ContainerKind.HORSE,
            showSaddle,
            showArmor,
            cols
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
        int chestCount = chestSlotCount();
        for (int i = 0; i < chestCount && (2 + i) < this.menu.slots.size(); i++) {
            Rect r = geom.stationSlot(2 + i);
            if (!r.isEmpty()) {
                map.put(this.menu.slots.get(2 + i), SpatialContainerLayout.toGuiRect(r));
            }
        }
        RodelContainerScreenSupport.addPlayerInventorySlots(this.menu, geom.base(), bagStart(), hotbarStart(), map);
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
        int chestCount = chestSlotCount();
        ContainerStrings strings = RodelContainerHost.buildLocalizedStrings();
        ContainerStationStrings stationStrings = RodelContainerHost.buildLocalizedStationStrings();
        ContainerChromeState.PlayerTelemetry telemetry = RodelContainerHost.captureTelemetry(
            this.minecraft,
            this.menu,
            bagStart(),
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
        for (int i = 0; i < chestCount && (2 + i) < this.menu.slots.size(); i++) {
            Rect r = geom.stationSlot(2 + i);
            if (!r.isEmpty()) {
                slotModels.add(RodelContainerScreenSupport.createSlotModel(
                    this, this.menu.slots.get(2 + i), r,
                    ContainerSlotModel.SlotKind.STANDARD, false, false, ""
                ));
            }
        }
        RodelContainerScreenSupport.appendPlayerInventorySlotModels(
            this, geom.base(), bagStart(), hotbarStart(), telemetry.selectedHotbarSlot(), slotModels
        );

        int usedChest = RodelContainerScreenSupport.countOccupiedSlots(this.menu, 2, chestCount);
        int hp = Mth.ceil(this.mount.getHealth());
        int maxHp = Math.max(1, Mth.ceil(this.mount.getMaxHealth()));
        int armor = Math.max(0, this.mount.getArmorValue());
        double speedBlocks = this.mount.getAttributeValue(Attributes.MOVEMENT_SPEED) * 42.16;
        String speedText = String.format(Locale.ROOT, "%.1f m/s", speedBlocks);
        String jumpLabel = "";
        String jumpText = "";
        if (this.mount.getAttributes().hasAttribute(Attributes.JUMP_STRENGTH)) {
            double j = this.mount.getAttributeValue(Attributes.JUMP_STRENGTH);
            if (j > 0.05) {
                double jumpBlocks = -0.1817584952 * j * j * j + 3.689713992 * j * j + 2.128599134 * j - 0.343930367;
                jumpLabel = stationStrings.mountJumpLabel();
                jumpText = String.format(Locale.ROOT, "%.1f m", Math.max(0.0, jumpBlocks));
            }
        }
        boolean tamed = (this.mount instanceof AbstractHorse horse) && horse.isTamed();
        boolean saddleEquipped = !this.menu.slots.isEmpty() && this.menu.slots.get(0).hasItem();
        boolean armorEquipped = this.menu.slots.size() > 1 && this.menu.slots.get(1).hasItem();

        ContainerStationModel.Mount mountModel = new ContainerStationModel.Mount(
            false,
            showSaddle,
            showArmor,
            saddleEquipped,
            armorEquipped,
            tamed,
            Math.max(0, this.inventoryColumns),
            usedChest,
            chestCount,
            hp,
            maxHp,
            armor,
            stationStrings.mountSpeedLabel(),
            speedText,
            jumpLabel,
            jumpText
        );
        String meta = chestCount > 0
            ? (usedChest + " / " + chestCount + " " + stationStrings.mountSaddlebagsLabel())
            : (hp + "/" + maxHp + " HP");
        ContainerStationState stationState = ContainerStationState.withHeaderMeta(geom, mountModel, meta);

        ContainerChromeState chromeState = new ContainerChromeState(
            ContainerKind.HORSE,
            this.title.getString(),
            IconId.SHIELD,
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
        int entityScale = Math.max(22, Math.min(40, Math.round(Math.min(x1 - x0, y1 - y0) * 0.28f)));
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
