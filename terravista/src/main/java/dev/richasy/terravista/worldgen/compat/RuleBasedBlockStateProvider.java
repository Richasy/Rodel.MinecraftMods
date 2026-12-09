package dev.richasy.terravista.worldgen.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

public record RuleBasedBlockStateProvider(BlockStateProvider fallback, List<Rule> rules) implements BlockStateProvider {
    public static final MapCodec<RuleBasedBlockStateProvider> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BlockStateProvider.DIRECT_CODEC.fieldOf("fallback").forGetter(RuleBasedBlockStateProvider::fallback),
            Rule.CODEC.listOf().fieldOf("rules").forGetter(RuleBasedBlockStateProvider::rules)
    ).apply(instance, RuleBasedBlockStateProvider::new));

    public static RuleBasedBlockStateProvider simple(Block block) {
        return new RuleBasedBlockStateProvider(BlockStateProvider.of(block), List.of());
    }

    @Override
    public BlockState getState(LevelAccessor level, RandomSource random, BlockPos pos) {
        for (Rule rule : rules) {
            if (rule.predicate.test(level, pos)) return rule.provider.getState(level, random, pos);
        }
        return fallback.getState(level, random, pos);
    }

    @Override
    public MapCodec<? extends BlockStateProvider> codec() {
        return CODEC;
    }

    public record Rule(BlockPredicate predicate, BlockStateProvider provider) {
        public static final Codec<Rule> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPredicate.CODEC.fieldOf("if_true").forGetter(Rule::predicate),
                BlockStateProvider.DIRECT_CODEC.fieldOf("then").forGetter(Rule::provider)
        ).apply(instance, Rule::new));
    }
}
