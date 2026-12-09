package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared composition engine powering {@link RodelFurnaceScreen}, {@link RodelBlastFurnaceScreen},
 * and {@link RodelSmokerScreen} with unified Spatial Field Studio smelting layout and pluggable
 * {@link ContainerCatalogRegistry} recipe-book support.
 */
final class RodelSmeltingSupport<T extends AbstractFurnaceMenu> {
    private static final int BAG_START = 3;
    private static final int HOTBAR_START = 30;

    private final AbstractFurnaceScreen<T> screen;
    private final ContainerKind kind;
    private final Runnable recipeToggleHook;
    private final RodelContainerHost containerHost = new RodelContainerHost();
    private @Nullable ImageButton hiddenVanillaRecipeButton;
    private @Nullable ContainerCatalogProvider catalogProvider;
    private StationLayoutGeometry activeGeometry = StationLayoutGeometry.EMPTY;
    private Map<Slot, Rect> activeSlotRectsGui = Map.of();

    RodelSmeltingSupport(
        AbstractFurnaceScreen<T> screen,
        ContainerKind kind,
        Runnable recipeToggleHook
    ) {
        this.screen = screen;
        this.kind = kind;
        this.recipeToggleHook = recipeToggleHook;
    }

    RodelContainerHost containerHost() {
        return containerHost;
    }

    StationLayoutGeometry activeGeometry() {
        return activeGeometry;
    }

    @Nullable ContainerCatalogProvider catalogProvider() {
        return catalogProvider;
    }

    @Nullable Rect spatialSlotRectGui(int slotIndex) {
        return RodelContainerScreenSupport.spatialSlotRectGui(screen.getMenu(), activeSlotRectsGui, slotIndex);
    }

    @Nullable Slot hitTestSpatialSlot(double mouseXGui, double mouseYGui) {
        if (catalogProvider != null && catalogProvider.hasOpenOverlay()) {
            return null;
        }
        return RodelContainerScreenSupport.hitTestSlots(containerHost, activeSlotRectsGui, mouseXGui, mouseYGui);
    }

    void onInit(@Nullable Minecraft mc) {
        this.hiddenVanillaRecipeButton = null;
        for (GuiEventListener child : screen.children()) {
            if (child instanceof ImageButton img && img.getWidth() == 20 && img.getHeight() == 18) {
                img.setVisible(false);
                img.active = false;
                this.hiddenVanillaRecipeButton = img;
                break;
            }
        }
        RodelRecipeBookBridge.parkVanillaControls(screen.recipeBookComponent);
        if (this.catalogProvider == null) {
            this.catalogProvider = ContainerCatalogRegistry.createFor(screen);
        }
        if (this.catalogProvider != null) {
            this.catalogProvider.onAttached();
        }
        refreshLayout();
        if (mc != null) {
            containerHost.attach(
                mc,
                screen.width,
                screen.height,
                this::toggleCatalog,
                () -> {
                    if (catalogProvider != null) {
                        catalogProvider.onToggleFilter();
                    }
                },
                () -> {
                    if (catalogProvider != null) {
                        catalogProvider.onStepPage(-1);
                    }
                },
                () -> {
                    if (catalogProvider != null) {
                        catalogProvider.onStepPage(1);
                    }
                },
                query -> {
                    if (catalogProvider != null) {
                        catalogProvider.onSearchChanged(query);
                    }
                }
            );
        }
    }

    private void toggleCatalog() {
        if (catalogProvider == null) {
            return;
        }
        catalogProvider.toggleVisible();
        refreshLayout();
        recipeToggleHook.run();
    }

    private StationLayoutGeometry refreshLayout() {
        boolean catalogOpen = catalogProvider != null && catalogProvider.isVisible();
        int visibleTabs = catalogProvider != null ? catalogProvider.visibleTabCount() : 1;
        StationLayoutGeometry geom = RodelContainerHost.applyContainerFraming(
            StationLayoutSolver.solveSmelting(
            screen.width / RodelContainerHost.DESIGN_SCALE,
            screen.height / RodelContainerHost.DESIGN_SCALE,
            kind,
            catalogOpen,
            visibleTabs
            ),
            ImmersiveSceneProfile.WORKSTATION
        );
        this.activeGeometry = geom;
        if (screen.recipeBookComponent != null) {
            screen.recipeBookComponent.widthTooNarrow = geom.base().narrowCollapse();
        }
        RodelContainerScreenSupport.syncScreenBounds(screen, geom.base());

        Map<Slot, Rect> map = new LinkedHashMap<>(screen.getMenu().slots.size());
        if (geom.base().showRightWing()) {
            T menu = screen.getMenu();
            if (menu.slots.size() >= 3) {
                putSlot(map, menu.slots.get(AbstractFurnaceMenu.INGREDIENT_SLOT), geom.stationSlot(0));
                putSlot(map, menu.slots.get(AbstractFurnaceMenu.FUEL_SLOT), geom.stationSlot(1));
                putSlot(map, menu.slots.get(AbstractFurnaceMenu.RESULT_SLOT), geom.stationSlot(2));
            }
            RodelContainerScreenSupport.addPlayerInventorySlots(menu, geom.base(), BAG_START, HOTBAR_START, map);
        }
        this.activeSlotRectsGui = map;
        return geom;
    }

    private static void putSlot(Map<Slot, Rect> map, Slot slot, Rect logical) {
        if (!logical.isEmpty()) {
            map.put(slot, SpatialContainerLayout.toGuiRect(logical));
        }
    }

    void render(
        @Nullable Minecraft mc,
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        float partialTick,
        Runnable tooltipHook
    ) {
        if (mc == null) {
            return;
        }
        StationLayoutGeometry geom = refreshLayout();
        Slot hoveredSlot = containerHost.updateHoveredSlot(screen, activeSlotRectsGui);
        boolean hasCatalog = catalogProvider != null;
        boolean catalogOpen = hasCatalog && catalogProvider.isVisible();

        ContainerStrings strings = RodelContainerHost.buildLocalizedStrings();
        ContainerStationStrings stationStrings = RodelContainerHost.buildLocalizedStationStrings();
        SideCatalogState catalogState = hasCatalog
            ? catalogProvider.captureState(mc, geom.base(), strings, mouseX, mouseY, partialTick)
            : SideCatalogState.HIDDEN;

        T menu = screen.getMenu();
        ContainerChromeState.PlayerTelemetry telemetry = RodelContainerHost.captureTelemetry(
            mc,
            menu,
            BAG_START,
            AbstractFurnaceMenu.RESULT_SLOT
        );

        List<ContainerSlotModel> slotModels = new ArrayList<>(menu.slots.size());
        if (geom.base().showRightWing() && menu.slots.size() >= 3) {
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                screen,
                menu.slots.get(AbstractFurnaceMenu.INGREDIENT_SLOT),
                geom.stationSlot(0),
                ContainerSlotModel.SlotKind.INGREDIENT,
                false,
                false,
                ""
            ));
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                screen,
                menu.slots.get(AbstractFurnaceMenu.FUEL_SLOT),
                geom.stationSlot(1),
                ContainerSlotModel.SlotKind.FUEL,
                false,
                false,
                ""
            ));
            slotModels.add(RodelContainerScreenSupport.createSlotModel(
                screen,
                menu.slots.get(AbstractFurnaceMenu.RESULT_SLOT),
                geom.stationSlot(2),
                ContainerSlotModel.SlotKind.OUTPUT_LARGE,
                false,
                false,
                ""
            ));
            RodelContainerScreenSupport.appendPlayerInventorySlotModels(
                screen,
                geom.base(),
                BAG_START,
                HOTBAR_START,
                telemetry.selectedHotbarSlot(),
                slotModels
            );
        }

        boolean lit = menu.isLit();
        float litProg = menu.getLitProgress();
        float burnProg = menu.getBurnProgress();
        ItemStack resultStack = menu.slots.size() > AbstractFurnaceMenu.RESULT_SLOT
            ? menu.slots.get(AbstractFurnaceMenu.RESULT_SLOT).getItem()
            : ItemStack.EMPTY;
        String meta = lit
            ? (stationStrings.smeltingActiveLabel() + "  ·  " + Math.round(burnProg * 100f) + "%")
            : stationStrings.smeltingIdleLabel();
        ContainerStationModel.Smelting smeltingModel = new ContainerStationModel.Smelting(
            lit,
            litProg,
            burnProg,
            !resultStack.isEmpty(),
            resultStack.isEmpty() ? "" : resultStack.getHoverName().getString(),
            resultStack.getCount(),
            meta
        );
        ContainerStationState stationState = ContainerStationState.withHeaderMeta(geom, smeltingModel, meta);

        ContainerChromeState chromeState = new ContainerChromeState(
            kind,
            screen.getTitle().getString(),
            IconId.FLAME,
            geom.base(),
            hasCatalog,
            catalogOpen,
            !resultStack.isEmpty(),
            telemetry,
            slotModels,
            catalogState,
            List.of(),
            mouseX / RodelContainerHost.DESIGN_SCALE,
            mouseY / RodelContainerHost.DESIGN_SCALE,
            stationState
        );

        List<Object> excluded = new ArrayList<>(2);
        if (hiddenVanillaRecipeButton != null) {
            excluded.add(hiddenVanillaRecipeButton);
        }
        if (screen.recipeBookComponent != null) {
            excluded.add(screen.recipeBookComponent);
        }

        containerHost.renderContainer(
            mc,
            screen,
            graphics,
            screen.width,
            screen.height,
            mouseX,
            mouseY,
            chromeState,
            strings,
            stationStrings,
            activeSlotRectsGui,
            catalogProvider,
            null,
            null,
            () -> RodelContainerScreenSupport.renderInjectedModWidgets(screen, graphics, mouseX, mouseY, partialTick, excluded),
            () -> {
                tooltipHook.run();
                if (catalogProvider != null) {
                    catalogProvider.renderTooltips(graphics, mouseX, mouseY, hoveredSlot);
                }
            }
        );
    }

    boolean mouseClicked(@Nullable Minecraft mc, MouseButtonEvent event, boolean doubleClick) {
        if (containerHost.mouseClicked(event)) {
            return true;
        }
        if (mc != null
            && catalogProvider != null
            && catalogProvider.handleMouseClicked(mc, activeGeometry.base(), containerHost.toLayoutEvent(event), doubleClick)
        ) {
            RodelUiExtensions.pulseImmersiveInteraction();
            return true;
        }
        if (hitTestSpatialSlot(event.x(), event.y()) != null) {
            RodelUiExtensions.pulseImmersiveInteraction();
        }
        return activeGeometry.base().narrowCollapse() && catalogProvider != null && catalogProvider.isVisible();
    }

    boolean mouseScrolled(@Nullable Minecraft mc, double mouseX, double mouseY, double scrollX, double scrollY) {
        return mc != null
            && catalogProvider != null
            && catalogProvider.handleMouseScrolled(
                mc,
                activeGeometry.base(),
                containerHost.toLayoutGuiX(mouseX),
                containerHost.toLayoutGuiY(mouseY),
                scrollX,
                scrollY
            );
    }

    boolean mouseDragged(MouseButtonEvent event) {
        return containerHost.mouseDragged(event);
    }

    boolean mouseReleased(MouseButtonEvent event) {
        return containerHost.mouseReleased(event);
    }

    boolean containsAnyChrome(double mouseX, double mouseY) {
        return containerHost.containsAnyChrome(mouseX, mouseY);
    }

    boolean capturesTextInput() {
        return containerHost.capturesTextInput();
    }

    void clearFocus() {
        containerHost.clearFocus();
    }

    boolean preeditUpdated(PreeditEvent event) {
        return containerHost.preeditUpdated(event);
    }

    boolean charTyped(CharacterEvent event) {
        return containerHost.charTyped(event);
    }

    boolean keyPressed(@Nullable Minecraft mc, KeyEvent event) {
        if (containerHost.keyPressed(event)) {
            return true;
        }
        return mc != null
            && catalogProvider != null
            && !containerHost.capturesTextInput()
            && catalogProvider.handleKeyPressed(mc, event, containerHost.hoveredSlot());
    }

    boolean keyReleased(KeyEvent event) {
        return containerHost.keyReleased(event);
    }

    void onRemoved(@Nullable Minecraft mc) {
        if (catalogProvider != null) {
            catalogProvider.onDetached();
            catalogProvider = null;
        }
        containerHost.onRemoved(mc);
    }
}
