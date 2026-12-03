package io.github.richasy.rodel.ui.mc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.RodelPipelines;
import net.minecraft.client.gui.font.providers.TrueTypeGlyphProviderDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

@Mixin(TrueTypeGlyphProviderDefinition.class)
public abstract class SystemFontMixin {
    @Shadow
    @Final
    private Identifier location;

    @ModifyExpressionValue(
        method = "load",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/client/gui/font/providers/TrueTypeGlyphProviderDefinition;oversample:F"
        )
    )
    private float rodelUi$oversample(float configured) {
        return RodelPipelines.NAMESPACE.equals(location.getNamespace()) && !RodelUiConfig.get().fontSmoothing()
            ? Math.min(4f, configured)
            : configured;
    }

    @Redirect(
        method = "load",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/packs/resources/ResourceManager;open(Lnet/minecraft/resources/Identifier;)Ljava/io/InputStream;"
        )
    )
    private InputStream rodelUi$resolveSystemFont(ResourceManager resources, Identifier resourceLocation) throws IOException {
        if (!RodelPipelines.NAMESPACE.equals(resourceLocation.getNamespace())) {
            return resources.open(resourceLocation);
        }
        String fileName = switch (resourceLocation.getPath()) {
            case "font/system_chinese_bold.ttc" -> "msyhbd.ttc";
            case "font/system_ui_bold.ttf" -> "segoeuib.ttf";
            case "font/system_chinese_regular.ttc" -> "msyh.ttc";
            case "font/system_ui_regular.ttf" -> "segoeui.ttf";
            default -> null;
        };
        if (fileName == null) {
            return resources.open(resourceLocation);
        }
        String windir = System.getenv("WINDIR");
        if (windir == null || windir.isBlank()) {
            throw new IOException("Windows system fonts unavailable; falling back to default font");
        }
        Path fontPath = Path.of(windir, "Fonts", fileName);
        if (!Files.isRegularFile(fontPath)) {
            throw new IOException("System font not found: " + fontPath);
        }
        LoggerFactory.getLogger("RodelUI").debug("Loaded system font {} for Rodel UI", fileName);
        return Files.newInputStream(fontPath);
    }
}
