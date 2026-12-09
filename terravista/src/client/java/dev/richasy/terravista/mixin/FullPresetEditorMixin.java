package dev.richasy.terravista.mixin;

import dev.richasy.terravista.client.FullPresetEditorScreen;
import dev.richasy.terravista.worldgen.full.FullBiomeSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.worldselection.PresetEditor;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.world.level.dimension.LevelStem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldCreationUiState.class)
public abstract class FullPresetEditorMixin {
    @Shadow public abstract WorldCreationContext getSettings();

    @Inject(method = "getPresetEditor", at = @At("RETURN"), cancellable = true)
    private void terravista$editor(CallbackInfoReturnable<PresetEditor> callback) {
        var overworld = getSettings().selectedDimensions().dimensions().get(LevelStem.OVERWORLD);
        if (overworld.generator().getBiomeSource() instanceof FullBiomeSource) {
            if (FabricLoader.getInstance().isModLoaded("rodel_ui_runtime")) {
                callback.setReturnValue(dev.richasy.terravista.client.rodelui.RodelTerraVistaBridge::createEditorScreen);
            } else {
                callback.setReturnValue(FullPresetEditorScreen::new);
            }
        }
    }
}
