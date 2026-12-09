package dev.richasy.terravista.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.richasy.terravista.worldgen.structure.UndergroundArchitecture;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.item.EnderEyeItem;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnderEyeItem.class)
public abstract class FullEyeBearingMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/projectile/EyeOfEnder;signalTo(Lnet/minecraft/world/phys/Vec3;)V"))
    private void terravista$lastMile(EyeOfEnder eye, Vec3 nativeTarget, Operation<Void> original) {
        original.call(eye, eye.level() instanceof ServerLevel level
                ? UndergroundArchitecture.eyeBearing(level, eye.blockPosition(), nativeTarget) : nativeTarget);
    }
}
