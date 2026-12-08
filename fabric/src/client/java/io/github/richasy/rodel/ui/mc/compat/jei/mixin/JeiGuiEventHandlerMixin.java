package io.github.richasy.rodel.ui.mc.compat.jei.mixin;

import io.github.richasy.rodel.ui.mc.api.RodelContainerScreenMarker;
import io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiBridge;
import io.github.richasy.rodel.ui.mc.compat.jei.RodelJeiDockOverlay;
import io.github.richasy.rodel.ui.mc.compat.jei.RodelRecipeStudioScreen;
import mezz.jei.api.gui.handlers.IGuiProperties;
import mezz.jei.api.runtime.IScreenHelper;
import mezz.jei.gui.events.GuiEventHandler;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces JEI's legacy overlay rendering with Rodel's native {@link RodelJeiDockOverlay} whenever
 * Rodel JEI overhaul is active, while keeping vanilla JEI fallback working cleanly on Rodel
 * container screens when the overhaul is disabled.
 */
@Mixin(value = GuiEventHandler.class, remap = false)
public abstract class JeiGuiEventHandlerMixin {
    @Shadow
    @Final
    private IScreenHelper screenHelper;

    @Shadow
    protected abstract void updateOverlayProperties(Screen screen, @Nullable IGuiProperties guiProperties);

    @Shadow
    protected abstract void drawOverlayBackgrounds(GuiGraphicsExtractor guiGraphics);

    @Inject(method = "onClientTick", at = @At("HEAD"))
    private void rodelUi$tickNativeDock(CallbackInfo ci) {
        if (RodelJeiBridge.isOverhaulActive()) {
            RodelJeiDockOverlay.get().onClientTick();
        }
    }

    @Inject(method = "onGuiOpen", at = @At("HEAD"))
    private void rodelUi$onGuiOpen(Screen screen, CallbackInfo ci) {
        if (RodelJeiBridge.isOverhaulActive()) {
            RodelJeiDockOverlay.get().onScreenChanged(screen);
        }
    }

    @Inject(method = "drawForScreenBackground", at = @At("HEAD"), cancellable = true)
    private void rodelUi$interceptBackground(
        Screen screen,
        GuiGraphicsExtractor guiGraphics,
        CallbackInfo ci
    ) {
        if (RodelJeiBridge.isOverhaulActive()) {
            ci.cancel();
            return;
        }
        if (screen instanceof RodelContainerScreenMarker) {
            IGuiProperties guiProperties = this.screenHelper.getGuiProperties(screen).orElse(null);
            this.updateOverlayProperties(screen, guiProperties);
            ci.cancel();
        }
    }

    @Inject(method = "drawForScreenForeground", at = @At("HEAD"), cancellable = true)
    private void rodelUi$interceptForeground(
        Screen screen,
        GuiGraphicsExtractor guiGraphics,
        int mouseX,
        int mouseY,
        CallbackInfo ci
    ) {
        if (RodelJeiBridge.isOverhaulActive()) {
            // Rodel container screens render the dock via RodelContainerHost strictly before carried
            // cursor items; RodelRecipeStudioScreen renders the dock directly inside its render pass.
            if (!(screen instanceof RodelContainerScreenMarker) && !(screen instanceof RodelRecipeStudioScreen)) {
                RodelJeiDockOverlay.get().render(screen, guiGraphics, mouseX, mouseY);
            }
            ci.cancel();
            return;
        }
        if (screen instanceof RodelContainerScreenMarker) {
            IGuiProperties guiProperties = this.screenHelper.getGuiProperties(screen).orElse(null);
            this.updateOverlayProperties(screen, guiProperties);
            this.drawOverlayBackgrounds(guiGraphics);
            guiGraphics.nextStratum();
        }
    }
}
