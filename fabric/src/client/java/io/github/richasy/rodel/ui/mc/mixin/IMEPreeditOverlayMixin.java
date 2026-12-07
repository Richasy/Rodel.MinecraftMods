package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.ingame.RodelImePreeditRenderer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.IMEPreeditOverlay;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Restyles Minecraft's cross-mod {@link IMEPreeditOverlay} (used by unreplaced third-party mod
 * {@code EditBox} / {@code MultiLineEditBox} widgets) with Rodel's 0px architectural surface and
 * FreeType 2 MiSans typography without altering Rodel's own inline {@code TextInput}/{@code TextArea}
 * preedit rendering.
 */
@Mixin(IMEPreeditOverlay.class)
public abstract class IMEPreeditOverlayMixin {
    @Shadow
    @Final
    private Font font;

    @Shadow
    private int inputLeft;

    @Shadow
    private int inputTop;

    @Shadow
    @Final
    private int inputHeight;

    @Shadow
    @Final
    private long initTimeMs;

    @Shadow
    @Final
    private Component preEditText;

    @Shadow
    @Final
    private int caretPos;

    @Unique
    private @Nullable PreeditEvent rodelUi$sourceEvent;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void rodelUi$capturePreeditEvent(PreeditEvent event, Font font, int inputHeight, CallbackInfo ci) {
        this.rodelUi$sourceEvent = event;
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void rodelUi$renderArchitecturalPreedit(
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        float partialTick,
        CallbackInfo ci
    ) {
        if (RodelImePreeditRenderer.shouldStyle()) {
            RodelImePreeditRenderer.render(
                graphics,
                this.font,
                this.rodelUi$sourceEvent,
                this.preEditText,
                this.inputLeft,
                this.inputTop,
                this.inputHeight,
                this.initTimeMs,
                this.caretPos
            );
            ci.cancel();
        }
    }
}
