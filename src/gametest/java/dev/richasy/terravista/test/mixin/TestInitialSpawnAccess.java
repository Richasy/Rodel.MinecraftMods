package dev.richasy.terravista.test.mixin;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.LevelLoadListener;
import net.minecraft.world.level.storage.ServerLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MinecraftServer.class)
public interface TestInitialSpawnAccess {
    @Invoker("setInitialSpawn")
    static void select(ServerLevel level, ServerLevelData data, boolean bonusChest, boolean debug, LevelLoadListener listener) {
        throw new AssertionError();
    }
}
