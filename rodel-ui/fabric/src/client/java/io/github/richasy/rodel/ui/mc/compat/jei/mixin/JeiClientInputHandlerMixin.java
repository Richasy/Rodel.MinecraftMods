package io.github.richasy.rodel.ui.mc.compat.jei.mixin;

import io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiBridge;
import io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiDockOverlay;
import io.github.richasy.rodel.ui.mc.compat.jei.RodelRecipeStudioScreen;
import mezz.jei.common.input.UserInput;
import mezz.jei.gui.input.ClientInputHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Routes JEI screen input events into Rodel's native {@link RodelJeiDockOverlay} while silencing
 * JEI's legacy overlay input controller whenever Rodel JEI overhaul is active.
 */
@Mixin(value = ClientInputHandler.class, remap = false)
public abstract class JeiClientInputHandlerMixin {
    @Inject(method = "onGuiChanged", at = @At("HEAD"), cancellable = true)
    private void rodelUi$onGuiChanged(CallbackInfo ci) {
        if (!RodelJeiBridge.isOverhaulActive()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        RodelJeiDockOverlay.get().onScreenChanged(mc != null && mc.gui != null ? mc.gui.screen() : null);
        ci.cancel();
    }

    @Inject(method = "onGuiMouseClicked", at = @At("HEAD"), cancellable = true)
    private void rodelUi$onMouseClicked(Screen screen, UserInput input, CallbackInfoReturnable<Boolean> cir) {
        if (!RodelJeiBridge.isOverhaulActive()) {
            return;
        }
        if (screen instanceof RodelRecipeStudioScreen) {
            cir.setReturnValue(false);
            return;
        }
        boolean handled = input.ifMouseEvent((ev, doubleClick) -> RodelJeiDockOverlay.get().mouseClicked(screen, ev));
        cir.setReturnValue(handled);
    }

    @Inject(method = "onGuiMouseReleased", at = @At("HEAD"), cancellable = true)
    private void rodelUi$onMouseReleased(Screen screen, UserInput input, CallbackInfoReturnable<Boolean> cir) {
        if (!RodelJeiBridge.isOverhaulActive()) {
            return;
        }
        if (screen instanceof RodelRecipeStudioScreen) {
            cir.setReturnValue(false);
            return;
        }
        boolean handled = input.ifMouseEvent((ev, doubleClick) -> RodelJeiDockOverlay.get().mouseReleased(ev));
        cir.setReturnValue(handled);
    }

    @Inject(method = "onGuiMouseDragged", at = @At("HEAD"), cancellable = true)
    private void rodelUi$onMouseDragged(
        Screen screen,
        MouseButtonEvent mouseButtonEvent,
        double dragX,
        double dragY,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (!RodelJeiBridge.isOverhaulActive()) {
            return;
        }
        if (screen instanceof RodelRecipeStudioScreen) {
            cir.setReturnValue(false);
            return;
        }
        cir.setReturnValue(RodelJeiDockOverlay.get().mouseDragged(mouseButtonEvent));
    }

    @Inject(method = "onGuiMouseScroll", at = @At("HEAD"), cancellable = true)
    private void rodelUi$onMouseScroll(
        double mouseX,
        double mouseY,
        double scrollDeltaX,
        double scrollDeltaY,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (!RodelJeiBridge.isOverhaulActive()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.gui != null && mc.gui.screen() instanceof RodelRecipeStudioScreen) {
            cir.setReturnValue(false);
            return;
        }
        cir.setReturnValue(RodelJeiDockOverlay.get().mouseScrolled(mouseX, mouseY, scrollDeltaY));
    }

    @Inject(method = "onKeyboardKeyPressedPre", at = @At("HEAD"), cancellable = true)
    private void rodelUi$onKeyPressedPre(Screen screen, UserInput input, CallbackInfoReturnable<Boolean> cir) {
        if (!RodelJeiBridge.isOverhaulActive()) {
            return;
        }
        if (screen instanceof RodelRecipeStudioScreen) {
            cir.setReturnValue(false);
            return;
        }
        // Respect active screen-owned text inputs (e.g. Anvil rename, Creative search, Recipe Book search)
        // when our dock search box is not focused.
        if (!RodelJeiDockOverlay.get().capturesTextInput() && screen.isInputCaptured()) {
            cir.setReturnValue(false);
            return;
        }
        boolean handled = input.ifKeyboardEvent(
            ke -> RodelJeiDockOverlay.get().keyPressed(screen, ke, input.getMouseX(), input.getMouseY())
        );
        cir.setReturnValue(handled);
    }

    @Inject(method = "onKeyboardKeyPressedPost", at = @At("HEAD"), cancellable = true)
    private void rodelUi$onKeyPressedPost(Screen screen, UserInput input, CallbackInfoReturnable<Boolean> cir) {
        if (RodelJeiBridge.isOverhaulActive()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "onKeyboardCharTypedPre", at = @At("HEAD"), cancellable = true)
    private void rodelUi$onCharTypedPre(Screen screen, CharacterEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (!RodelJeiBridge.isOverhaulActive()) {
            return;
        }
        if (screen instanceof RodelRecipeStudioScreen) {
            cir.setReturnValue(false);
            return;
        }
        cir.setReturnValue(RodelJeiDockOverlay.get().charTyped(event));
    }

    @Inject(method = "onKeyboardCharTypedPost", at = @At("HEAD"), cancellable = true)
    private void rodelUi$onCharTypedPost(Screen screen, CharacterEvent event, CallbackInfo ci) {
        if (RodelJeiBridge.isOverhaulActive()) {
            ci.cancel();
        }
    }
}
