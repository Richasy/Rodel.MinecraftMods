package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.adapter.RodelCreateWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelDisconnectedScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelMultiplayerScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelPackSelectionScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelPauseScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelSelectWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelSettingsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelTitleScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelWorldOptionsScreen;
import io.github.richasy.rodel.ui.mc.config.RodelOverhaulConfig;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.settings.SettingsCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Cleanly replaces vanilla Minecraft built-in screens with their Rodel UI desktop workbenches
 * at the entry of {@link Gui#setScreen(Screen)}, gated individually by {@link RodelUiConfig}
 * and {@link RodelOverhaulConfig} so every screen can be toggled independently.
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

        if (screen == null) {
            return null;
        }

        Class<?> cls = screen.getClass();
        RodelOverhaulConfig overhaul = RodelOverhaulConfig.get();

        if (overhaul.settingsWorkbenchEnabled()) {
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

        if (cls == PauseScreen.class && overhaul.pauseMenuEnabled()) {
            PauseScreen pause = (PauseScreen) screen;
            if (pause.showsPauseMenu()) {
                return new RodelPauseScreen(true);
            }
        }

        if (cls == WorldOptionsScreen.class && overhaul.worldOptionsEnabled()) {
            WorldOptionsScreen wo = (WorldOptionsScreen) screen;
            return new RodelWorldOptionsScreen(wo.lastScreen, wo.level);
        }

        if (cls == DisconnectedScreen.class) {
            DisconnectedScreen ds = (DisconnectedScreen) screen;
            return new RodelDisconnectedScreen(ds.parent, ds.getTitle(), ds.details, ds.buttonText);
        }

        if (overhaul.worldHubEnabled()) {
            if (cls == SelectWorldScreen.class) {
                return new RodelSelectWorldScreen(((SelectWorldScreen) screen).lastScreen);
            }
            if (cls == CreateWorldScreen.class && minecraft != null) {
                return RodelCreateWorldScreen.fromVanilla(minecraft, (CreateWorldScreen) screen);
            }
        }

        if (cls == JoinMultiplayerScreen.class && overhaul.multiplayerHubEnabled()) {
            return new RodelMultiplayerScreen(((JoinMultiplayerScreen) screen).lastScreen);
        }

        if (cls == PackSelectionScreen.class && overhaul.packManagerEnabled()) {
            PackSelectionScreen vanilla = (PackSelectionScreen) screen;
            vanilla.closeWatcher();
            PackSelectionModel model = vanilla.model;
            Screen previous = minecraft != null ? minecraft.gui.screen() : null;
            return new RodelPackSelectionScreen(
                model.repository,
                model.output,
                vanilla.packDir,
                vanilla.getTitle(),
                previous
            );
        }

        return screen;
    }
}
