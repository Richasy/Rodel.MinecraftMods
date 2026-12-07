package io.github.richasy.rodel.ui.mc.realms;

import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

/**
 * Shared host, backdrop, sound, and localization utilities for Realms screen adapters that
 * extend vanilla Realms classes directly.
 */
public final class RodelRealmsHostHelper {
    private RodelRealmsHostHelper() {}

    public static ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    public static boolean isHighContrast(@Nullable Minecraft minecraft) {
        return RodelScreenHost.isHighContrast(minecraft);
    }

    public static void extractLivingBackdrop(
        @Nullable Minecraft minecraft,
        RodelScreenHost host,
        GuiGraphicsExtractor graphics,
        int width,
        int height,
        int mouseX,
        int mouseY,
        Runnable panoramaFallback
    ) {
        if (isHighContrast(minecraft)) {
            graphics.fill(0, 0, width, height, RodelThemes.HIGH_CONTRAST.surface());
            return;
        }
        if (minecraft != null && minecraft.level == null) {
            if (RodelUiConfig.get().useStylizedBackdrop() && StylizedBackdropRenderer.isAvailable()) {
                RodelBackdropScreen.requestLivingStylizedBackdrop(
                    host,
                    mouseX,
                    mouseY,
                    width,
                    height,
                    preferredThemeMode() == ThemeMode.LIGHT
                );
            } else {
                panoramaFallback.run();
            }
        }
    }

    public static void playClickSound(@Nullable Minecraft minecraft) {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    public static String tr(String key) {
        return Component.translatable(key).getString();
    }

    public static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }
}
