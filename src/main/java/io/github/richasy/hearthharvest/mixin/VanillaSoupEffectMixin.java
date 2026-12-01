package io.github.richasy.hearthharvest.mixin;

import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.culinary.HearthFoods;
import io.github.richasy.hearthharvest.content.effect.HearthEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Grants the Nourishment status effect when consuming vanilla soups and stews. */
@Mixin(Item.class)
public abstract class VanillaSoupEffectMixin {
    @Inject(method = "finishUsingItem", at = @At("HEAD"))
    private void hearthharvest$grantNourishmentOnVanillaSoups(
        ItemStack stack,
        Level level,
        LivingEntity entity,
        CallbackInfoReturnable<ItemStack> cir
    ) {
        if (level.isClientSide()
            || !HearthConfigLoader.current().enableVanillaSoupEffects()
            || HearthEffects.NOURISHMENT == null) {
            return;
        }
        int duration = 0;
        if (stack.is(Items.MUSHROOM_STEW) || stack.is(Items.BEETROOT_SOUP)) {
            duration = HearthFoods.MEDIUM_DURATION;
        } else if (stack.is(Items.RABBIT_STEW)) {
            duration = HearthFoods.LONG_DURATION;
        }
        if (duration > 0) {
            entity.addEffect(new MobEffectInstance(HearthEffects.NOURISHMENT, duration, 0, false, false));
        }
    }
}
