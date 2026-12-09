package io.github.richasy.hearthharvest.mixin;

import io.github.richasy.hearthharvest.api.fishing.FluidMedium;
import io.github.richasy.hearthharvest.api.fishing.RodTackleSpec;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import io.github.richasy.hearthharvest.content.fishing.FishingSessionManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Extends {@link FishingHook} so custom {@link FishingRodItem}s stay alive, Lava/Void hooks can bob
 * safely in Nether lava and End void, and biting retrieves delegate cleanly to {@link FishingSessionManager}.
 */
@Mixin(FishingHook.class)
public abstract class FishingHookMixin {
    @Shadow
    private int nibble;

    @Shadow
    private Entity hookedIn;

    @Shadow
    public abstract Player getPlayerOwner();

    @Unique
    private int hearthharvest$specialBiteTimer = -1;

    @Unique
    private int hearthharvest$specialNibble = 0;

    @Unique
    private FluidMedium hearthharvest$specialFluid = FluidMedium.WATER;

    @Inject(method = "shouldStopFishing", at = @At("HEAD"), cancellable = true)
    private void hearthharvest$allowCustomFishingRods(Player player, CallbackInfoReturnable<Boolean> cir) {
        FishingHook self = (FishingHook) (Object) this;
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        boolean holdingAnyRod = main.getItem() instanceof FishingRodItem || off.getItem() instanceof FishingRodItem;
        if (player.canInteractWithLevel() && !player.isRemoved() && player.isAlive() && holdingAnyRod && self.distanceToSqr(player) <= 1024.0) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void hearthharvest$tickSpecialFluidBobber(CallbackInfo ci) {
        FishingHook self = (FishingHook) (Object) this;
        if (self.level().isClientSide() || !(self.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Player owner = this.getPlayerOwner();
        if (owner == null) {
            return;
        }
        ItemStack rod = hearthharvest$findHeldRod(owner);
        RodTackleSpec tackle = FishingItemHelper.getRodTackle(rod);

        boolean inLava = serverLevel.getFluidState(self.blockPosition()).is(FluidTags.LAVA);
        boolean inVoid = serverLevel.dimension() == Level.END && self.getY() < 48.0 && serverLevel.getBlockState(self.blockPosition()).isAir();

        if (inLava && tackle.canFishLava()) {
            self.clearFire();
            self.setDeltaMovement(self.getDeltaMovement().x * 0.7, 0.02, self.getDeltaMovement().z * 0.7);
            hearthharvest$tickSpecialBite(serverLevel, self, FluidMedium.LAVA);
        } else if (inVoid && tackle.canFishVoid()) {
            self.setDeltaMovement(self.getDeltaMovement().x * 0.75, 0.0, self.getDeltaMovement().z * 0.75);
            hearthharvest$tickSpecialBite(serverLevel, self, FluidMedium.VOID);
        } else {
            hearthharvest$specialFluid = FluidMedium.WATER;
            if (hearthharvest$specialNibble > 0) {
                hearthharvest$specialNibble--;
            }
        }
    }

    @Inject(method = "retrieve", at = @At("HEAD"), cancellable = true)
    private void hearthharvest$delegateInteractiveRetrieve(ItemStack rod, CallbackInfoReturnable<Integer> cir) {
        FishingHook self = (FishingHook) (Object) this;
        if (self.level().isClientSide() || this.hookedIn != null) {
            return;
        }
        Player owner = this.getPlayerOwner();
        if (!(owner instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (FishingSessionManager.hasActiveSession(serverPlayer)) {
            FishingSessionManager.onRodUse(serverPlayer);
            cir.setReturnValue(0);
            return;
        }
        if (this.nibble > 0 || hearthharvest$specialNibble > 0) {
            FluidMedium medium = hearthharvest$specialNibble > 0 ? hearthharvest$specialFluid : FluidMedium.WATER;
            hearthharvest$specialNibble = 0;
            hearthharvest$specialBiteTimer = -1;
            FishingSessionManager.startOrResolveCatch(serverPlayer, self, rod, medium);
            cir.setReturnValue(1);
        }
    }

    @Unique
    private void hearthharvest$tickSpecialBite(ServerLevel level, FishingHook self, FluidMedium medium) {
        hearthharvest$specialFluid = medium;
        if (hearthharvest$specialNibble > 0) {
            hearthharvest$specialNibble--;
            return;
        }
        if (hearthharvest$specialBiteTimer < 0) {
            hearthharvest$specialBiteTimer = 60 + level.getRandom().nextInt(80);
        } else {
            hearthharvest$specialBiteTimer--;
            if (level.getGameTime() % 10L == 0L) {
                var p = medium == FluidMedium.LAVA ? ParticleTypes.FLAME : ParticleTypes.PORTAL;
                level.sendParticles(p, self.getX(), self.getY() + 0.2, self.getZ(), 3, 0.2, 0.1, 0.2, 0.01);
            }
            if (hearthharvest$specialBiteTimer == 0) {
                hearthharvest$specialNibble = 40;
                hearthharvest$specialBiteTimer = -1;
                level.playSound(null, self.blockPosition(), SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 0.85F, 1.2F);
                var burst = medium == FluidMedium.LAVA ? ParticleTypes.LAVA : ParticleTypes.REVERSE_PORTAL;
                level.sendParticles(burst, self.getX(), self.getY() + 0.3, self.getZ(), 10, 0.3, 0.2, 0.3, 0.04);
            }
        }
    }

    @Unique
    private static ItemStack hearthharvest$findHeldRod(Player player) {
        if (player.getMainHandItem().getItem() instanceof FishingRodItem) {
            return player.getMainHandItem();
        }
        if (player.getOffhandItem().getItem() instanceof FishingRodItem) {
            return player.getOffhandItem();
        }
        return ItemStack.EMPTY;
    }
}
