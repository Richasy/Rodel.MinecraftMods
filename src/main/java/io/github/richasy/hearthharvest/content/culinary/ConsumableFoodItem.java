package io.github.richasy.hearthharvest.content.culinary;

import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Specialized culinary consumable supporting restorative drinks and treats
 * (instant heal, extinguishing fire, cleansing harmful or random effects).
 */
public final class ConsumableFoodItem extends Item {
    public enum SpecialAction {
        NONE,
        HEAL_LIGHT,
        EXTINGUISH_FIRE,
        CLEAR_ONE_EFFECT,
        CLEAR_ONE_HARMFUL_EFFECT
    }

    private final SpecialAction action;

    public ConsumableFoodItem(Properties properties, SpecialAction action) {
        super(properties);
        this.action = action;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide()) {
            switch (action) {
                case HEAL_LIGHT -> entity.heal(2.0F);
                case EXTINGUISH_FIRE -> entity.clearFire();
                case CLEAR_ONE_EFFECT -> clearMatchingEffect(entity, false);
                case CLEAR_ONE_HARMFUL_EFFECT -> clearMatchingEffect(entity, true);
                case NONE -> {}
            }
        }
        return super.finishUsingItem(stack, level, entity);
    }

    private static void clearMatchingEffect(LivingEntity entity, boolean harmfulOnly) {
        List<MobEffectInstance> candidates = entity.getActiveEffects().stream()
            .filter(inst -> !harmfulOnly || inst.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
            .toList();
        if (!candidates.isEmpty()) {
            MobEffectInstance chosen = candidates.get(entity.getRandom().nextInt(candidates.size()));
            entity.removeEffect(chosen.getEffect());
        }
    }
}
