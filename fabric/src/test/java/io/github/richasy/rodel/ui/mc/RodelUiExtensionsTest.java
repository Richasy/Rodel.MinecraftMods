package io.github.richasy.rodel.ui.mc;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class RodelUiExtensionsTest {
    @AfterEach
    void cleanup() {
        RodelUiExtensions.unregisterPauseAction("test-ext-a");
        RodelUiExtensions.unregisterPauseAction("test-ext-b");
        RodelUiExtensions.unregisterChatKeepOpenPredicate("test-chat-rule");
    }

    @Test
    void pauseActionsReplaceIdempotentlyAndUnregisterCleanly() {
        RodelUiExtensions.registerPauseAction(RodelUiExtensions.PauseMenuAction.of(
            "test-ext-a",
            () -> Component.literal("First"),
            IconId.REFRESH,
            mc -> true,
            null,
            screen -> {}
        ));
        RodelUiExtensions.registerPauseAction(RodelUiExtensions.PauseMenuAction.of(
            "test-ext-a",
            () -> Component.literal("Replaced"),
            IconId.SPARKLE,
            mc -> true,
            null,
            screen -> {}
        ));
        long count = RodelUiExtensions.pauseActions().stream()
            .filter(a -> a.id().equals("test-ext-a"))
            .count();
        assertEquals(1L, count);
        assertEquals(IconId.SPARKLE, RodelUiExtensions.pauseActions().stream()
            .filter(a -> a.id().equals("test-ext-a"))
            .findFirst()
            .orElseThrow()
            .icon());

        RodelUiExtensions.unregisterPauseAction("test-ext-a");
        assertTrue(RodelUiExtensions.pauseActions().stream().noneMatch(a -> a.id().equals("test-ext-a")));
    }

    @Test
    void chatKeepOpenPredicatesMatchAndUnregister() {
        assertFalse(RodelUiExtensions.shouldKeepChatOpen("/rai hello"));
        RodelUiExtensions.registerChatKeepOpenPredicate("test-chat-rule", msg -> {
            String trimmed = msg.strip();
            return trimmed.equals("/rai") || trimmed.startsWith("/rai ");
        });
        assertTrue(RodelUiExtensions.shouldKeepChatOpen("  /rai hello "));
        assertFalse(RodelUiExtensions.shouldKeepChatOpen("/help"));
        RodelUiExtensions.unregisterChatKeepOpenPredicate("test-chat-rule");
        assertFalse(RodelUiExtensions.shouldKeepChatOpen("/rai hello"));
    }
}
