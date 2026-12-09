package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.api.culinary.FoodSpecialEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Specialized culinary consumable supporting restorative drinks and treats
 * whose {@link FoodSpecialEffect} executes identically whether consumed by hand or off a plated table.
 */
public final class ConsumableFoodItem extends Item {
    private final FoodSpecialEffect specialEffect;

    public ConsumableFoodItem(Properties properties, FoodSpecialEffect specialEffect) {
        super(properties);
        this.specialEffect = specialEffect == null ? FoodSpecialEffect.NONE : specialEffect;
    }

    public FoodSpecialEffect specialEffect() {
        return specialEffect;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide()) {
            CulinaryConsumptionService.applySpecialEffect(entity, specialEffect, stack);
        }
        return super.finishUsingItem(stack, level, entity);
    }
}
