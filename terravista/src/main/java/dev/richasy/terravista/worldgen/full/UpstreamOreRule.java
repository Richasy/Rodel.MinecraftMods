package dev.richasy.terravista.worldgen.full;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;

public record UpstreamOreRule(MaterialRule input, Holder<Preset> preset) implements MaterialRule {
    public static final MapCodec<UpstreamOreRule> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            MaterialRule.CODEC.fieldOf("input").forGetter(UpstreamOreRule::input),
            Preset.CODEC.fieldOf("preset").forGetter(UpstreamOreRule::preset)
    ).apply(instance, UpstreamOreRule::new));

    @Override
    public RuleEvaluator compile(MaterialRuleContext context) {
        return preset.value().caves().largeOreVeins ? input.compile(context) : (x, y, z) -> null;
    }

    @Override
    public MapCodec<? extends MaterialRule> codec() {
        return CODEC;
    }
}
