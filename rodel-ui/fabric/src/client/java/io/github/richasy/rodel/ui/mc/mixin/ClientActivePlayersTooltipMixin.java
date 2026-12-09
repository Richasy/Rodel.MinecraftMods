package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.realms.RodelActivePlayersTooltipRenderer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientActivePlayersTooltip;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Replaces vanilla's {@link ClientActivePlayersTooltip} rendering with Rodel's 0px framed avatar
 * rows and FreeType MiSans typography when Realms screens are enabled.
 */
@Mixin(ClientActivePlayersTooltip.class)
public abstract class ClientActivePlayersTooltipMixin {
    @Shadow
    @Final
    private List<PlayerSkinRenderCache.RenderInfo> activePlayers;

    @Inject(method = "getHeight", at = @At("HEAD"), cancellable = true)
    private void rodelUi$getArchitecturalHeight(Font font, CallbackInfoReturnable<Integer> cir) {
        if (RodelActivePlayersTooltipRenderer.shouldStyle()) {
            cir.setReturnValue(RodelActivePlayersTooltipRenderer.getHeight(this.activePlayers));
        }
    }

    @Inject(method = "getWidth", at = @At("HEAD"), cancellable = true)
    private void rodelUi$getArchitecturalWidth(Font font, CallbackInfoReturnable<Integer> cir) {
        if (RodelActivePlayersTooltipRenderer.shouldStyle()) {
            cir.setReturnValue(RodelActivePlayersTooltipRenderer.getWidth(this.activePlayers, font));
        }
    }

    @Inject(method = "extractImage", at = @At("HEAD"), cancellable = true)
    private void rodelUi$extractArchitecturalPlayers(
        Font font,
        int x,
        int y,
        int width,
        int height,
        GuiGraphicsExtractor graphics,
        CallbackInfo ci
    ) {
        if (RodelActivePlayersTooltipRenderer.shouldStyle()) {
            RodelActivePlayersTooltipRenderer.render(this.activePlayers, font, x, y, graphics);
            ci.cancel();
        }
    }
}
