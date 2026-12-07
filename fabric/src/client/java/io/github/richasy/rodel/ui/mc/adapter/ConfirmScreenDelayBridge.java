package io.github.richasy.rodel.ui.mc.adapter;

import org.jspecify.annotations.Nullable;

import java.util.function.IntConsumer;

/**
 * Duck interface injected onto vanilla {@code ConfirmScreen} by {@code ConfirmScreenMixin} so
 * callers that invoke {@code confirmScreen.setDelay(ticks)} immediately after
 * {@code minecraft.gui.setScreen(confirmScreen)} (matching vanilla {@code DeathScreen}'s exact
 * invocation order) forward the lockout tick count live to the Rodel replacement screen without
 * throwing a {@link NullPointerException} on uninitialized vanilla buttons.
 */
public interface ConfirmScreenDelayBridge {
    void rodel$setDelayForwarder(@Nullable IntConsumer forwarder);
}
