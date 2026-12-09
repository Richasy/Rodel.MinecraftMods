package io.github.richasy.rodel.ui.mc.container;

import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.mc.render.RodelItemSlotRenderer;
import io.github.richasy.rodel.ui.screens.container.ContainerSlotModel;
import io.github.richasy.rodel.ui.screens.container.SpatialContainerLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.ScrollableLayout;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Shared composition helpers for Rodel Batch 2–6 {@link AbstractContainerScreen} adapters so each
 * adapter stays thin while preserving vanilla superclass identity, network packets, and third-party
 * mod widget compatibility.
 */
final class RodelContainerScreenSupport {
    private RodelContainerScreenSupport() {}

    static void syncScreenBounds(AbstractContainerScreen<?> screen, SpatialContainerLayout layout) {
        Rect studioGui = SpatialContainerLayout.toGuiRect(layout.studioBounds());
        screen.leftPos = Math.round(studioGui.x());
        screen.topPos = Math.round(studioGui.y());
        screen.imageWidth = Math.max(176, Math.round(studioGui.width()));
        screen.imageHeight = Math.max(166, Math.round(studioGui.height()));
    }

    static @Nullable Slot hitTestSlots(
        Map<Slot, Rect> slotRectsGui,
        double mouseXGui,
        double mouseYGui
    ) {
        for (Map.Entry<Slot, Rect> entry : slotRectsGui.entrySet()) {
            Slot slot = entry.getKey();
            if (slot.isActive() && entry.getValue().contains((float) mouseXGui, (float) mouseYGui)) {
                return slot;
            }
        }
        return null;
    }

    static @Nullable Slot hitTestSlots(
        RodelContainerHost host,
        Map<Slot, Rect> slotRectsGui,
        double mouseXGui,
        double mouseYGui
    ) {
        return hitTestSlots(slotRectsGui, host.toLayoutGuiX(mouseXGui), host.toLayoutGuiY(mouseYGui));
    }

    static @Nullable Rect spatialSlotRectGui(
        AbstractContainerMenu menu,
        Map<Slot, Rect> slotRectsGui,
        int slotIndex
    ) {
        if (slotIndex < 0 || slotIndex >= menu.slots.size()) {
            return null;
        }
        return slotRectsGui.get(menu.slots.get(slotIndex));
    }

    static int countOccupiedSlots(AbstractContainerMenu menu, int startInclusive, int endExclusive) {
        int used = 0;
        int end = Math.min(menu.slots.size(), endExclusive);
        for (int i = Math.max(0, startInclusive); i < end; i++) {
            if (menu.slots.get(i).hasItem()) {
                used++;
            }
        }
        return used;
    }

    static void addPlayerInventorySlots(
        AbstractContainerMenu menu,
        SpatialContainerLayout layout,
        int bagStart,
        int hotbarStart,
        Map<Slot, Rect> targetGuiMap
    ) {
        if (!layout.showRightWing()) {
            return;
        }
        List<Rect> bagRects = layout.backpackSlotRects();
        for (int i = 0; i < 27 && i < bagRects.size(); i++) {
            int slotIdx = bagStart + i;
            if (slotIdx >= 0 && slotIdx < menu.slots.size()) {
                Rect logical = bagRects.get(i);
                if (!logical.isEmpty()) {
                    targetGuiMap.put(menu.slots.get(slotIdx), SpatialContainerLayout.toGuiRect(logical));
                }
            }
        }
        List<Rect> hotbarRects = layout.hotbarSlotRects();
        for (int i = 0; i < 9 && i < hotbarRects.size(); i++) {
            int slotIdx = hotbarStart + i;
            if (slotIdx >= 0 && slotIdx < menu.slots.size()) {
                Rect logical = hotbarRects.get(i);
                if (!logical.isEmpty()) {
                    targetGuiMap.put(menu.slots.get(slotIdx), SpatialContainerLayout.toGuiRect(logical));
                }
            }
        }
    }

    static void appendPlayerInventorySlotModels(
        AbstractContainerScreen<?> screen,
        SpatialContainerLayout layout,
        int bagStart,
        int hotbarStart,
        int selectedHotbarSlot,
        List<ContainerSlotModel> out
    ) {
        if (!layout.showRightWing()) {
            return;
        }
        AbstractContainerMenu menu = screen.getMenu();
        List<Rect> bagRects = layout.backpackSlotRects();
        for (int i = 0; i < 27 && i < bagRects.size(); i++) {
            int slotIdx = bagStart + i;
            if (slotIdx < 0 || slotIdx >= menu.slots.size()) {
                continue;
            }
            Slot slot = menu.slots.get(slotIdx);
            Rect logical = bagRects.get(i);
            if (logical.isEmpty()) {
                continue;
            }
            out.add(createSlotModel(screen, slot, logical, ContainerSlotModel.SlotKind.STANDARD, false, false, ""));
        }
        List<Rect> hotbarRects = layout.hotbarSlotRects();
        for (int i = 0; i < 9 && i < hotbarRects.size(); i++) {
            int slotIdx = hotbarStart + i;
            if (slotIdx < 0 || slotIdx >= menu.slots.size()) {
                continue;
            }
            Slot slot = menu.slots.get(slotIdx);
            Rect logical = hotbarRects.get(i);
            if (logical.isEmpty()) {
                continue;
            }
            out.add(createSlotModel(
                screen,
                slot,
                logical,
                ContainerSlotModel.SlotKind.HOTBAR,
                false,
                i == selectedHotbarSlot,
                Integer.toString(i + 1)
            ));
        }
    }

    static ContainerSlotModel createSlotModel(
        AbstractContainerScreen<?> screen,
        Slot slot,
        Rect logicalRect,
        ContainerSlotModel.SlotKind kind,
        boolean disabledOrLocked,
        boolean selectedHotbar,
        String microBadge
    ) {
        boolean quickCraft = screen.isQuickCrafting
            && screen.quickCraftSlots.size() > 1
            && RodelItemSlotRenderer.containsQuickCraftSlot(screen.quickCraftSlots, slot);
        SlotWidget hoveredWidget = screen.getHoveredSlot();
        return new ContainerSlotModel(
            slot.index,
            logicalRect,
            kind,
            slot.isActive(),
            slot.isHighlightable(),
            slot.hasItem(),
            hoveredWidget != null && hoveredWidget.slot() == slot,
            quickCraft,
            disabledOrLocked,
            selectedHotbar,
            false,
            microBadge
        );
    }

    static void extractHoveredSlotTooltip(
        @Nullable Minecraft mc,
        AbstractContainerScreen<?> screen,
        GuiGraphicsExtractor graphics,
        @Nullable Slot hoveredSlot,
        int mouseX,
        int mouseY
    ) {
        if (mc != null && hoveredSlot != null) {
            RodelItemSlotRenderer.extractSlotTooltip(mc, screen, graphics, hoveredSlot, mouseX, mouseY);
        }
    }

    static void parkScrollableLayout(@Nullable ScrollableLayout layout) {
        if (layout == null) {
            return;
        }
        layout.visitWidgets(w -> {
            w.setVisible(false);
            w.active = false;
            w.setPosition(-10_000, -10_000);
        });
    }

    static void renderInjectedModWidgets(
        AbstractContainerScreen<?> screen,
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        float partialTick,
        Collection<?> excluded
    ) {
        for (GuiEventListener child : screen.children()) {
            if (child instanceof SlotGroup) {
                continue;
            }
            if (excluded != null && excluded.contains(child)) {
                continue;
            }
            if (child instanceof Renderable renderable) {
                renderable.extractRenderState(graphics);
            }
        }
    }
}
