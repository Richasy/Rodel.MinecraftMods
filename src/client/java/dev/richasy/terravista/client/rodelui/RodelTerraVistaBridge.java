package dev.richasy.terravista.client.rodelui;

import dev.richasy.terravista.worldgen.full.FullBiomeSource;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;

public final class RodelTerraVistaBridge {
    private static final String EXTENSION_ID = "terravista";

    private RodelTerraVistaBridge() {
    }

    public static void register() {
        RodelUiExtensions.registerPresetCustomizerPredicate(
            EXTENSION_ID,
            holder -> holder.value()
                .overworld()
                .map(stem -> stem.generator().getBiomeSource() instanceof FullBiomeSource)
                .orElse(false)
        );
    }

    public static Screen createEditorScreen(CreateWorldScreen parent, WorldCreationContext creation) {
        return new RodelFullPresetEditorScreen(parent, creation);
    }
}
