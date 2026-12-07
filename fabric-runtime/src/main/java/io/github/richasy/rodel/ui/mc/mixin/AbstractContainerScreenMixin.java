package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.api.RodelContainerScreenMarker;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Routes {@link AbstractContainerScreen}'s slot hit-testing through Rodel's spatial layout rects
 * for screens opting in via {@link RodelContainerScreenMarker}, keeping 100% native vanilla
 * drag-split, Shift-click, hotkeys, and netcode.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
    @Inject(method = "getHoveredSlot", at = @At("HEAD"), cancellable = true)
    private void rodelUi$hitTestSpatialSlot(
        double mouseX,
        double mouseY,
        CallbackInfoReturnable<@Nullable Slot> cir
    ) {
        if ((Object) this instanceof RodelContainerScreenMarker marker && marker.usesSpatialSlotLayout()) {
            cir.setReturnValue(marker.hitTestSpatialSlot(mouseX, mouseY));
        }
    }
}
