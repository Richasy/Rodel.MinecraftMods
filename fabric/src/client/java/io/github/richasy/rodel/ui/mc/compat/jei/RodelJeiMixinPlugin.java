package io.github.richasy.rodel.ui.mc.compat.jei;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Mixin configuration plugin that gates all JEI integration mixins on JEI's runtime presence and
 * target class existence so {@code rodel_ui} launches cleanly with or without JEI installed.
 */
public final class RodelJeiMixinPlugin implements IMixinConfigPlugin {
    private boolean jeiLoaded;

    @Override
    public void onLoad(String mixinPackage) {
        this.jeiLoaded = FabricLoader.getInstance().isModLoaded("jei");
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!jeiLoaded) {
            return false;
        }
        String resource = targetClassName.replace('.', '/') + ".class";
        return RodelJeiMixinPlugin.class.getClassLoader().getResource(resource) != null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
