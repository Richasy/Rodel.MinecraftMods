package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.adapter.RodelTitleScreen;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Cleanly replaces vanilla {@link TitleScreen} with our standalone {@link RodelTitleScreen}
 * at the entry of {@link Gui#setScreen(Screen)}, covering both explicit {@code setScreen(new TitleScreen())}
 * and implicit {@code setScreen(null)} returns when outside a world.
 */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private boolean clientLevelTeardownInProgress;

    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen rodelUi$replaceTitleScreen(Screen screen) {
        if (!RodelUiConfig.get().titleScreenEnabled()) {
            return screen;
        }
        if (screen != null && screen.getClass() == TitleScreen.class) {
            return new RodelTitleScreen();
        }
        if (screen == null && !clientLevelTeardownInProgress && minecraft != null && minecraft.level == null) {
            return new RodelTitleScreen();
        }
        return screen;
    }
}
