package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.adapter.RodelSettingsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelTitleScreen;
import io.github.richasy.rodel.ui.mc.config.RodelOverhaulConfig;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.settings.SettingsCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Cleanly replaces vanilla {@link TitleScreen} with {@link RodelTitleScreen} and vanilla
 * options screens ({@link OptionsScreen}, {@link LanguageSelectScreen}, {@link AccessibilityOptionsScreen})
 * with the Unified Settings Workbench ({@link RodelSettingsScreen}) at the entry of {@link Gui#setScreen(Screen)}.
 */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private boolean clientLevelTeardownInProgress;

    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen rodelUi$replaceManagedScreens(Screen screen) {
        if (RodelUiConfig.get().titleScreenEnabled()) {
            if (screen != null && screen.getClass() == TitleScreen.class) {
                return new RodelTitleScreen();
            }
            if (screen == null && !clientLevelTeardownInProgress && minecraft != null && minecraft.level == null) {
                return new RodelTitleScreen();
            }
        }

        if (screen != null && RodelOverhaulConfig.get().settingsWorkbenchEnabled()) {
            Class<?> cls = screen.getClass();
            if (cls == OptionsScreen.class) {
                if (RodelSettingsScreen.isAllowedVanillaOptions(screen)) {
                    return screen;
                }
                return new RodelSettingsScreen(((OptionsScreen) screen).getLastScreen(), SettingsCategory.VIDEO);
            }
            if (cls == LanguageSelectScreen.class) {
                return new RodelSettingsScreen(((OptionsSubScreen) screen).lastScreen, SettingsCategory.LANGUAGE);
            }
            if (cls == AccessibilityOptionsScreen.class) {
                return new RodelSettingsScreen(((OptionsSubScreen) screen).lastScreen, SettingsCategory.ACCESSIBILITY);
            }
        }
        return screen;
    }
}
