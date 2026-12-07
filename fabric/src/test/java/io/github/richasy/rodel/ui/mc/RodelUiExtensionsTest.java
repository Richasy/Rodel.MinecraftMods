package io.github.richasy.rodel.ui.mc;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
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
        RodelUiExtensions.unregisterHudReservation("test-minimap");
        RodelUiExtensions.unregisterHudReservation("test-banner-a");
        RodelUiExtensions.unregisterHudReservation("test-banner-b");
        RodelUiExtensions.unregisterPresetCustomizerPredicate("test-preset-rule");
        RodelUiExtensions.unregisterTooltipStylePredicate("test-tooltip-rule");
        RodelUiExtensions.publishRodelHudState(false, 0);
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

    @Test
    void hudReservationsStackCleanlyAndPublishBossBarState() {
        assertFalse(RodelUiExtensions.hasActiveHudReservation(RodelUiExtensions.HudZone.TOP_RIGHT_MINIMAP, null));
        assertEquals(0, RodelUiExtensions.reservedHudHeightGuiPx(RodelUiExtensions.HudZone.TOP_CENTER_BANNER, null));

        RodelUiExtensions.registerHudReservation(RodelUiExtensions.HudReservation.of(
            "test-minimap",
            RodelUiExtensions.HudZone.TOP_RIGHT_MINIMAP,
            mc -> true,
            104
        ));
        RodelUiExtensions.registerHudReservation(RodelUiExtensions.HudReservation.of(
            "test-banner-a",
            RodelUiExtensions.HudZone.TOP_CENTER_BANNER,
            mc -> true,
            34
        ));
        RodelUiExtensions.registerHudReservation(RodelUiExtensions.HudReservation.of(
            "test-banner-b",
            RodelUiExtensions.HudZone.TOP_CENTER_BANNER,
            mc -> true,
            20
        ));

        assertTrue(RodelUiExtensions.hasActiveHudReservation(RodelUiExtensions.HudZone.TOP_RIGHT_MINIMAP, null));
        assertEquals(104, RodelUiExtensions.reservedHudHeightGuiPx(RodelUiExtensions.HudZone.TOP_RIGHT_MINIMAP, null));
        assertEquals(54, RodelUiExtensions.reservedHudHeightGuiPx(RodelUiExtensions.HudZone.TOP_CENTER_BANNER, null));

        RodelUiExtensions.publishRodelHudState(true, 27);
        assertTrue(RodelUiExtensions.isRodelHudActive());
        assertEquals(27, RodelUiExtensions.activeBossBarHeightGuiPx());

        RodelUiExtensions.publishRodelHudState(false, 99);
        assertFalse(RodelUiExtensions.isRodelHudActive());
        assertEquals(0, RodelUiExtensions.activeBossBarHeightGuiPx());
    }

    @Test
    void presetCustomizerAndTooltipPredicatesRegisterAndUnregister() {
        Holder<WorldPreset> dummy = Holder.direct(null);
        assertFalse(RodelUiExtensions.hasCustomPresetEditor(dummy));

        RodelUiExtensions.registerPresetCustomizerPredicate("test-preset-rule", h -> h == dummy);
        assertTrue(RodelUiExtensions.hasCustomPresetEditor(dummy));
        RodelUiExtensions.unregisterPresetCustomizerPredicate("test-preset-rule");
        assertFalse(RodelUiExtensions.hasCustomPresetEditor(dummy));

        assertFalse(RodelUiExtensions.shouldStyleTooltipsFor(null));
        RodelUiExtensions.registerTooltipStylePredicate("test-tooltip-rule", screen -> true);
        RodelUiExtensions.unregisterTooltipStylePredicate("test-tooltip-rule");
    }
}
