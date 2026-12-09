package dev.richasy.terravista.upstream.registries;

import com.mojang.serialization.Lifecycle;
import com.mojang.serialization.MapCodec;
import dev.richasy.terravista.upstream.world.worldgen.noise.domain.Domain;
import dev.richasy.terravista.upstream.world.worldgen.noise.domain.Domains;
import dev.richasy.terravista.upstream.world.worldgen.noise.function.CurveFunction;
import dev.richasy.terravista.upstream.world.worldgen.noise.function.CurveFunctions;
import dev.richasy.terravista.upstream.world.worldgen.noise.module.Noise;
import dev.richasy.terravista.upstream.world.worldgen.noise.module.Noises;
import dev.richasy.terravista.upstream.world.worldgen.feature.chance.ChanceModifier;
import dev.richasy.terravista.upstream.world.worldgen.feature.chance.FTFChanceModifiers;
import dev.richasy.terravista.upstream.world.worldgen.feature.template.placement.TemplatePlacement;
import dev.richasy.terravista.upstream.world.worldgen.feature.template.placement.TemplatePlacements;
import dev.richasy.terravista.upstream.world.worldgen.feature.template.decorator.TemplateDecorator;
import dev.richasy.terravista.upstream.world.worldgen.feature.template.decorator.TemplateDecorators;
import dev.richasy.terravista.upstream.world.worldgen.structure.rule.StructureRule;
import dev.richasy.terravista.upstream.world.worldgen.structure.rule.StructureRules;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;

public final class FTFBuiltInRegistries {
    public static final Registry<MapCodec<? extends Noise>> NOISE_TYPE =
            new MappedRegistry<>(FTFRegistries.key("upstream_noise_type"), Lifecycle.stable());
    public static final Registry<MapCodec<? extends Domain>> DOMAIN_TYPE =
            new MappedRegistry<>(FTFRegistries.key("upstream_domain_type"), Lifecycle.stable());
    public static final Registry<MapCodec<? extends CurveFunction>> CURVE_FUNCTION_TYPE =
            new MappedRegistry<>(FTFRegistries.key("upstream_curve_type"), Lifecycle.stable());
    public static final Registry<MapCodec<? extends ChanceModifier>> CHANCE_MODIFIER_TYPE =
            new MappedRegistry<>(FTFRegistries.key("upstream_chance_type"), Lifecycle.stable());
    public static final Registry<MapCodec<? extends TemplatePlacement<?>>> TEMPLATE_PLACEMENT_TYPE =
            new MappedRegistry<>(FTFRegistries.key("upstream_template_placement_type"), Lifecycle.stable());
    public static final Registry<MapCodec<? extends TemplateDecorator<?>>> TEMPLATE_DECORATOR_TYPE =
            new MappedRegistry<>(FTFRegistries.key("upstream_template_decorator_type"), Lifecycle.stable());
    public static final Registry<MapCodec<? extends StructureRule>> STRUCTURE_RULE_TYPE =
            new MappedRegistry<>(FTFRegistries.key("upstream_structure_rule_type"), Lifecycle.stable());
    private static boolean initialized;
    private static boolean noiseInitialized;

    private FTFBuiltInRegistries() {
    }

    public static synchronized void bootstrap() {
        if (!initialized) {
            bootstrapNoise();
            FTFChanceModifiers.bootstrap();
            TemplatePlacements.bootstrap();
            TemplateDecorators.bootstrap();
            StructureRules.bootstrap();
            CHANCE_MODIFIER_TYPE.freeze();
            TEMPLATE_PLACEMENT_TYPE.freeze();
            TEMPLATE_DECORATOR_TYPE.freeze();
            STRUCTURE_RULE_TYPE.freeze();
            initialized = true;
        }
    }

    public static synchronized void bootstrapNoise() {
        if (!noiseInitialized) {
            Noises.bootstrap();
            Domains.bootstrap();
            CurveFunctions.bootstrap();
            NOISE_TYPE.freeze();
            DOMAIN_TYPE.freeze();
            CURVE_FUNCTION_TYPE.freeze();
            noiseInitialized = true;
        }
    }
}
