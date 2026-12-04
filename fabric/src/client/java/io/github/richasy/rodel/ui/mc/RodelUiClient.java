package io.github.richasy.rodel.ui.mc;

import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.mc.render.TextureRegistry;
import io.github.richasy.rodel.ui.mc.render.TitlePipelines;
import io.github.richasy.rodel.ui.screens.common.LanguageBadgeCatalog;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client entrypoint for Rodel Minecraft UI vanilla overhaul.
 */
public final class RodelUiClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");
    private static final Identifier LANGUAGE_EMBLEMS_ATLAS =
        Identifier.fromNamespaceAndPath("rodel_ui", "textures/ui/language_emblems.png");

    @Override
    public void onInitializeClient() {
        RodelUiConfig cfg = RodelUiConfig.get();
        RodelPipelines.invalidate();
        TitlePipelines.invalidate();
        TextureRegistry.register(LanguageBadgeCatalog.ATLAS_TEXTURE_ID, LANGUAGE_EMBLEMS_ATLAS);
        LOGGER.info("Rodel UI initialized (preferredTheme={}, titleScreenEnabled={})",
            cfg.preferredThemeMode(), cfg.titleScreenEnabled());
    }
}
