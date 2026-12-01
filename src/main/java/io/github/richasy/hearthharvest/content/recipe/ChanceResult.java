package io.github.richasy.hearthharvest.content.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.richasy.hearthharvest.core.ChanceMath;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

/** Output item stack paired with a drop chance used by Cutting Board recipes. */
public record ChanceResult(ItemStackTemplate item, float chance) {
    public static final Codec<ChanceResult> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        ItemStackTemplate.CODEC.fieldOf("item").forGetter(ChanceResult::item),
        Codec.FLOAT.optionalFieldOf("chance", 1.0F).forGetter(ChanceResult::chance)
    ).apply(instance, ChanceResult::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChanceResult> STREAM_CODEC = StreamCodec.composite(
        ItemStackTemplate.STREAM_CODEC, ChanceResult::item,
        ByteBufCodecs.FLOAT, ChanceResult::chance,
        ChanceResult::new
    );

    public static float effectiveChance(float baseChance, int fortuneLevel) {
        return ChanceMath.effectiveChance(baseChance, fortuneLevel);
    }

    public ItemStack rollOutput(RandomSource random, int fortuneLevel) {
        float effective = effectiveChance(chance, fortuneLevel);
        if (effective >= 1.0F || random.nextFloat() < effective) {
            return item.create();
        }
        return ItemStack.EMPTY;
    }
}
