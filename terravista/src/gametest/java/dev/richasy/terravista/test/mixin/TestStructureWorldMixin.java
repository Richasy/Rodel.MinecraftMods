package dev.richasy.terravista.test.mixin;

import net.minecraft.gametest.framework.GameTestServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(GameTestServer.class)
public abstract class TestStructureWorldMixin {
    @ModifyArg(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/WorldOptions;<init>(JZZ)V"), index = 0)
    private static long terravista$testSeed(long original) { return Long.getLong("terravista.test.seed",original); }
    @ModifyArg(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/WorldOptions;<init>(JZZ)V"), index = 1)
    private static boolean terravista$withStructures(boolean original) {
        return original || Boolean.getBoolean("terravista.test.structures");
    }
}
