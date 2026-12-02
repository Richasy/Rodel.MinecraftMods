package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.content.effect.HearthEffects;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;

/**
 * Central nutrition, saturation, and status-effect definitions for all Hearth & Harvest foods and beverages.
 */
public final class HearthFoods {
    public static final int BRIEF_DURATION = 600;
    public static final int SHORT_DURATION = 1200;
    public static final int MEDIUM_DURATION = 3600;
    public static final int LONG_DURATION = 6000;

    private HearthFoods() {}

    public static FoodProperties food(int nutrition, float saturation) {
        return new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build();
    }

    public static FoodProperties alwaysEdible(int nutrition, float saturation) {
        return new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).alwaysEdible().build();
    }

    public static Consumable simpleEat() {
        return Consumables.DEFAULT_FOOD;
    }

    public static Consumable fastEat() {
        return Consumables.defaultFood().consumeSeconds(0.8F).build();
    }

    public static Consumable eatWithEffect(Holder<MobEffect> effect, int durationTicks, int amplifier, float chance) {
        return Consumables.defaultFood()
            .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(effect, durationTicks, amplifier), chance))
            .build();
    }

    public static Consumable fastEatWithEffect(Holder<MobEffect> effect, int durationTicks, int amplifier, float chance) {
        return Consumables.defaultFood()
            .consumeSeconds(0.8F)
            .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(effect, durationTicks, amplifier), chance))
            .build();
    }

    public static Consumable nourished(int durationTicks) {
        return eatWithEffect(HearthEffects.NOURISHMENT, durationTicks, 0, 1.0F);
    }

    public static Consumable comforted(int durationTicks) {
        return eatWithEffect(HearthEffects.COMFORT, durationTicks, 0, 1.0F);
    }

    public static Consumable drink() {
        return Consumables.DEFAULT_DRINK;
    }

    public static Consumable drinkWithEffect(Holder<MobEffect> effect, int durationTicks, int amplifier) {
        return Consumables.defaultDrink()
            .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(effect, durationTicks, amplifier), 1.0F))
            .build();
    }

    public static Consumable drinkWithEffects(MobEffectInstance... effects) {
        Consumable.Builder builder = Consumables.defaultDrink();
        for (MobEffectInstance inst : effects) {
            builder.onConsume(new ApplyStatusEffectsConsumeEffect(inst, 1.0F));
        }
        return builder.build();
    }

    public static Consumable eatWithEffects(MobEffectInstance... effects) {
        Consumable.Builder builder = Consumables.defaultFood();
        for (MobEffectInstance inst : effects) {
            builder.onConsume(new ApplyStatusEffectsConsumeEffect(inst, 1.0F));
        }
        return builder.build();
    }

    public static Item.Properties bowlFood(Item.Properties props, int nutrition, float saturation, Consumable consumable) {
        return props.stacksTo(16).food(food(nutrition, saturation), consumable).usingConvertsTo(Items.BOWL);
    }

    public static Item.Properties bottleDrink(Item.Properties props, int nutrition, float saturation, Consumable consumable) {
        return props.stacksTo(16).food(alwaysEdible(nutrition, saturation), consumable).usingConvertsTo(Items.GLASS_BOTTLE);
    }

    public static Item.Properties vesselDrink(Item.Properties props, Item emptyVessel, int nutrition, float saturation, Consumable consumable) {
        return props.stacksTo(16).food(alwaysEdible(nutrition, saturation), consumable).usingConvertsTo(emptyVessel);
    }

    public static Consumable pieSliceConsumable() {
        return fastEatWithEffect(MobEffects.SPEED, BRIEF_DURATION, 0, 1.0F);
    }

    public static Consumable rawPoultryConsumable() {
        return eatWithEffect(MobEffects.HUNGER, BRIEF_DURATION, 0, 0.3F);
    }
}
