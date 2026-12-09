package dev.richasy.terravista.mixin;

import dev.richasy.terravista.worldgen.full.RiverFlowData;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractBoat.class)
public abstract class FullBoatFlowMixin {
    @Shadow private AbstractBoat.Status status;
    @Shadow private boolean inputUp;
    @Shadow private boolean inputDown;
    @Unique private int terravista$releaseTicks = 25;

    @Inject(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private void terravista$riverCurrent(CallbackInfo callback) {
        if (status == AbstractBoat.Status.IN_AIR || status == AbstractBoat.Status.ON_LAND) return;
        AbstractBoat boat = (AbstractBoat)(Object) this;
        var position = boat.blockPosition();
        RiverFlowData flow = RiverFlowData.get(boat.level().getChunk(position));
        if (flow == null || !flow.boats()) return;
        int x = position.getX() & 15, z = position.getZ() & 15;
        float strength = flow.strength(x, z);
        if (strength <= 0) return;
        double angle = flow.radians(x, z);
        double targetX = Math.cos(angle), targetZ = Math.sin(angle);
        var look = boat.getLookAngle();
        double length = Math.hypot(look.x, look.z);
        if (length > 1.0e-5) {
            double lookX = look.x / length, lookZ = look.z / length;
            if (targetX * lookX + targetZ * lookZ >= 0) {
                double averageX = targetX + lookX, averageZ = targetZ + lookZ;
                double averageLength = Math.hypot(averageX, averageZ);
                if (averageLength > 1.0e-5) {
                    targetX = averageX / averageLength;
                    targetZ = averageZ / averageLength;
                }
            }
        }
        var motion = boat.getDeltaMovement();
        double mx = motion.x + targetX * 0.006 * strength;
        double my = motion.y;
        double mz = motion.z + targetZ * 0.006 * strength;
        if (flow.waterfalls() && (status == AbstractBoat.Status.UNDER_WATER
                || status == AbstractBoat.Status.UNDER_FLOWING_WATER)) {
            my = boat.getControllingPassenger() != null ? 0.3 : 0.2;
        }
        int paddle = (inputUp ? 1 : 0) - (inputDown ? 1 : 0);
        if (paddle * (look.x * targetX + look.z * targetZ) < -1.0e-5) terravista$releaseTicks = 0;
        else if (terravista$releaseTicks < 25) terravista$releaseTicks++;
        double missing = 0.04 * strength - (mx * targetX + mz * targetZ);
        if (missing > 0 && terravista$releaseTicks > 0) {
            double push = missing * terravista$releaseTicks / 25.0;
            mx += targetX * push;
            mz += targetZ * push;
        }
        boat.setDeltaMovement(mx, my, mz);
    }
}
