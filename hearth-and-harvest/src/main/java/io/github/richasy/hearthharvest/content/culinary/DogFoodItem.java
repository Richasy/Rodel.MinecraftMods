package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.core.ItemDelivery;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Nutritious bowl meal strengthening tamed wolves with Speed, Strength, and Resistance. */
public final class DogFoodItem extends Item {
    private static final int BUFF_DURATION = 6000;

    public DogFoodItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (target instanceof Wolf wolf && wolf.isAlive() && wolf.isTame()) {
            if (!player.level().isClientSide()) {
                wolf.setHealth(wolf.getMaxHealth());
                wolf.addEffect(new MobEffectInstance(MobEffects.SPEED, BUFF_DURATION, 0));
                wolf.addEffect(new MobEffectInstance(MobEffects.STRENGTH, BUFF_DURATION, 0));
                wolf.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, BUFF_DURATION, 0));
                player.level().playSound(null, wolf.blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 0.8F, 1.0F);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                    ItemDelivery.giveOrDrop(player, new ItemStack(Items.BOWL));
                }
            } else {
                for (int i = 0; i < 5; i++) {
                    player.level().addParticle(ParticleTypes.HEART, wolf.getRandomX(0.6), wolf.getRandomY() + 0.4, wolf.getRandomZ(0.6), 0.0, 0.05, 0.0);
                }
            }
            return InteractionResult.SUCCESS;
        }
        return super.interactLivingEntity(stack, player, target, hand);
    }
}
