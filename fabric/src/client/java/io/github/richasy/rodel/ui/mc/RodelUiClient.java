package io.github.richasy.rodel.ui.mc;

import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import io.github.richasy.rodel.ui.mc.render.TitlePipelines;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client entrypoint for Rodel Minecraft UI vanilla overhaul.
 */
public final class RodelUiClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");

    @Override
    public void onInitializeClient() {
        RodelUiConfig cfg = RodelUiConfig.get();
        RodelPipelines.invalidate();
        TitlePipelines.invalidate();
        LOGGER.info("Rodel UI initialized (preferredTheme={}, titleScreenEnabled={})",
            cfg.preferredThemeMode(), cfg.titleScreenEnabled());
    }
}
