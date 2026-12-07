package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.adapter.ConfirmScreenDelayBridge;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.IntConsumer;

/**
 * Guards {@link ConfirmScreen#setDelay(int)} when a vanilla {@code ConfirmScreen} or
 * {@code DeathScreen.TitleConfirmScreen} has been swapped for a Rodel overhaul screen in
 * {@link GuiMixin}, forwarding the requested lockout delay directly to the replacement screen.
 */
@Mixin(ConfirmScreen.class)
public abstract class ConfirmScreenMixin implements ConfirmScreenDelayBridge {
    @Shadow
    protected @Nullable Button yesButton;

    @Shadow
    protected @Nullable Button noButton;

    @Shadow
    private int delayTicker;

    @Unique
    private @Nullable IntConsumer rodel$delayForwarder;

    @Override
    public void rodel$setDelayForwarder(@Nullable IntConsumer forwarder) {
        this.rodel$delayForwarder = forwarder;
    }

    @Inject(method = "setDelay", at = @At("HEAD"), cancellable = true)
    private void rodel$onSetDelay(int delay, CallbackInfo ci) {
        this.delayTicker = delay;
        IntConsumer forwarder = this.rodel$delayForwarder;
        if (forwarder != null) {
            forwarder.accept(delay);
            ci.cancel();
            return;
        }
        if (this.yesButton == null || this.noButton == null) {
            ci.cancel();
        }
    }
}
