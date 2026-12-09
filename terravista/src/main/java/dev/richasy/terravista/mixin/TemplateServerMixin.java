package dev.richasy.terravista.mixin;

import dev.richasy.terravista.upstream.server.FTFMinecraftServer;
import dev.richasy.terravista.upstream.world.worldgen.feature.template.template.FeatureTemplateManager;
import dev.richasy.terravista.upstream.world.worldgen.feature.ore.DynamicOrePlan;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(MinecraftServer.class)
public abstract class TemplateServerMixin implements FTFMinecraftServer {
    @Shadow public abstract ResourceManager getResourceManager();
    @Unique private FeatureTemplateManager terravista$templates;
    @Unique private ResourceManager terravista$resources;
    @Unique private volatile DynamicOrePlan terravista$orePlan = DynamicOrePlan.empty();

    @Override
    public DynamicOrePlan getDynamicOrePlan() {
        return terravista$orePlan;
    }

    @Override
    public void publishDynamicOrePlan(DynamicOrePlan plan) {
        terravista$orePlan = plan;
    }

    @Override
    public synchronized FeatureTemplateManager getFeatureTemplateManager() {
        ResourceManager current = getResourceManager();
        if (terravista$templates == null) {
            terravista$templates = new FeatureTemplateManager(current);
        } else if (current != terravista$resources) {
            terravista$templates.onReload(current);
        }
        terravista$resources = current;
        return terravista$templates;
    }
}
