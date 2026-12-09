package io.github.richasy.rodel.ui.mc.mixin;

import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;
import java.util.Set;

/**
 * Minimal AccessWidener-free accessor for {@link AbstractContainerScreen} hover and drag-split
 * state consumed by {@code :fabric-runtime}'s shared spatial container infrastructure.
 */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("slotGroups")
    List<SlotGroup> rodelRuntime$slotGroups();

    @Accessor("isQuickCrafting")
    boolean rodelRuntime$isQuickCrafting();

    @Accessor("quickCraftSlots")
    Set<SlotWidget> rodelRuntime$quickCraftSlots();

    @Accessor("quickCraftingType")
    int rodelRuntime$quickCraftingType();

    @Accessor("quickCraftingRemainder")
    int rodelRuntime$quickCraftingRemainder();

    @Invoker("recalculateQuickCraftRemaining")
    void rodelRuntime$recalculateQuickCraftRemaining();

    @Invoker("getHoveredSlot")
    @Nullable SlotWidget rodelRuntime$getHoveredSlot();
}
