package io.github.richasy.rodel.ui.mc.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Set;

/**
 * Minimal AccessWidener-free accessor for {@link AbstractContainerScreen} hover and drag-split
 * state consumed by {@code :fabric-runtime}'s shared spatial container infrastructure.
 */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("hoveredSlot")
    @Nullable Slot rodelRuntime$hoveredSlot();

    @Accessor("hoveredSlot")
    void rodelRuntime$setHoveredSlot(@Nullable Slot slot);

    @Accessor("isQuickCrafting")
    boolean rodelRuntime$isQuickCrafting();

    @Accessor("quickCraftSlots")
    Set<Slot> rodelRuntime$quickCraftSlots();

    @Accessor("quickCraftingType")
    int rodelRuntime$quickCraftingType();

    @Accessor("quickCraftingRemainder")
    int rodelRuntime$quickCraftingRemainder();

    @Invoker("recalculateQuickCraftRemaining")
    void rodelRuntime$recalculateQuickCraftRemaining();

    @Invoker("getHoveredSlot")
    @Nullable Slot rodelRuntime$getHoveredSlot(double mouseX, double mouseY);

    @Invoker("onStopHovering")
    void rodelRuntime$onStopHovering(Slot slot);
}
