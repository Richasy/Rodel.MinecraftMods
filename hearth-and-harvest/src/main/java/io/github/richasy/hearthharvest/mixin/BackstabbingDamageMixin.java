package io.github.richasy.hearthharvest.mixin;

import io.github.richasy.hearthharvest.content.tool.BackstabbingEnchantment;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Hooks {@link LivingEntity#hurtServer} to apply the {@code hearthharvest:backstabbing} damage
 * multiplier when an enchanted knife strikes a living entity from behind.
 */
@Mixin(LivingEntity.class)
public abstract class BackstabbingDamageMixin {
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float hearthharvest$applyBackstabbingDamage(
        float amount,
        ServerLevel level,
        DamageSource source
    ) {
        return BackstabbingEnchantment.applyBackstabDamage((LivingEntity) (Object) this, level, source, amount);
    }
}
