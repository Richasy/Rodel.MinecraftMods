package io.github.richasy.hearthharvest.mixin;

import io.github.richasy.hearthharvest.content.culinary.CulinaryConsumptionService;
import io.github.richasy.hearthharvest.content.culinary.TasteJournalService;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Unified Minecraft 26.3 {@link Consumable} lifecycle hook powering full-hunger tasting of
 * untasted dishes and the declarative {@link CulinaryConsumptionService} pipeline (including
 * vanilla soup Nourishment, Taste Journal progression, and {@code CulinaryEvents.FOOD_CONSUMED}).
 */
@Mixin(Consumable.class)
public abstract class ConsumableHooksMixin {
    @Inject(method = "canConsume", at = @At("RETURN"), cancellable = true)
    private void hearthharvest$allowUntastedWhileFull(
        LivingEntity entity,
        ItemStack stack,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (!cir.getReturnValue() && entity instanceof Player player && TasteJournalService.canTasteUntastedWhileFull(player, stack)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "onConsume", at = @At("HEAD"))
    private void hearthharvest$onFoodConsumed(
        Level level,
        LivingEntity entity,
        ItemStack stack,
        CallbackInfoReturnable<ItemStack> cir
    ) {
        CulinaryConsumptionService.handleFoodConsumed(level, entity, stack, false);
    }
}
