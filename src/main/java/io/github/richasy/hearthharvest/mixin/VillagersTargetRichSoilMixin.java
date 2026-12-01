package io.github.richasy.hearthharvest.mixin;

import com.google.common.collect.ImmutableSet;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.richasy.hearthharvest.content.agriculture.RichSoilFarmlandBlock;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.sensing.SecondaryPoiSensor;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Allows Farmer villagers to recognize Rich Soil Farmland as a valid secondary farming job site. */
@Mixin(SecondaryPoiSensor.class)
public abstract class VillagersTargetRichSoilMixin {
    @WrapOperation(
        method = "doTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/npc/villager/Villager;)V",
        at = @At(value = "INVOKE", target = "Lcom/google/common/collect/ImmutableSet;contains(Ljava/lang/Object;)Z")
    )
    private boolean hearthharvest$includeRichSoilFarmland(
        ImmutableSet<?> instance,
        Object candidate,
        Operation<Boolean> original,
        ServerLevel level,
        Villager villager
    ) {
        if (candidate instanceof RichSoilFarmlandBlock && villager.getVillagerData().profession().is(VillagerProfession.FARMER)) {
            return true;
        }
        return original.call(instance, candidate);
    }
}
