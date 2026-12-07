package dev.richasy.terravista.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class TerraVistaClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        if (FabricLoader.getInstance().isModLoaded("rodel_ui_runtime")) {
            dev.richasy.terravista.client.rodelui.RodelTerraVistaBridge.register();
        }
    }
}
