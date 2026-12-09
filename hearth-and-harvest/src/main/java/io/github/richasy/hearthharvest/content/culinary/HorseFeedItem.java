package io.github.richasy.hearthharvest.content.culinary;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** High-energy equine feed healing tamed mounts and granting Speed II and Jump Boost. */
public final class HorseFeedItem extends Item {
    private static final int BUFF_DURATION = 6000;

    public HorseFeedItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (target instanceof AbstractHorse horse && horse.isAlive() && horse.isTamed()) {
            if (!player.level().isClientSide()) {
                horse.heal(10.0F);
                horse.addEffect(new MobEffectInstance(MobEffects.SPEED, BUFF_DURATION, 1));
                horse.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, BUFF_DURATION, 0));
                player.level().playSound(null, horse.blockPosition(), SoundEvents.HORSE_EAT, SoundSource.NEUTRAL, 0.9F, 1.0F);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
            } else {
                for (int i = 0; i < 5; i++) {
                    player.level().addParticle(ParticleTypes.HEART, horse.getRandomX(0.6), horse.getRandomY() + 0.5, horse.getRandomZ(0.6), 0.0, 0.05, 0.0);
                }
            }
            return InteractionResult.SUCCESS;
        }
        return super.interactLivingEntity(stack, player, target, hand);
    }
}
