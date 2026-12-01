package dev.richasy.terravista.upstream.server;

import dev.richasy.terravista.upstream.world.worldgen.feature.template.template.FeatureTemplateManager;
import dev.richasy.terravista.upstream.world.worldgen.feature.ore.DynamicOrePlan;

public interface FTFMinecraftServer {
    FeatureTemplateManager getFeatureTemplateManager();
    DynamicOrePlan getDynamicOrePlan();
    void publishDynamicOrePlan(DynamicOrePlan plan);
}
