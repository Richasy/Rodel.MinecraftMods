package io.github.richasy.hearthharvest.content.fishing;

import io.github.richasy.hearthharvest.api.fishing.FluidMedium;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages transient live Fishing Shoals and Sunken Dredge Swirls per dimension (capped at 24 per level).
 */
public final class FishingShoalManager {
    public static final int MAX_SHOALS_PER_DIMENSION = 24;
    private static final long CHUM_DURATION_TICKS = 20L * 90L;
    private static final long NATURAL_DURATION_TICKS = 20L * 75L;

    public record ShoalEntry(BlockPos center, FluidMedium fluid, boolean dredgeSpot, long expiresAtGameTime) {}

    private static final Map<ResourceKey<Level>, List<ShoalEntry>> SHOALS = new ConcurrentHashMap<>();
    private static boolean eventsRegistered;

    private FishingShoalManager() {}

    public static void registerEvents() {
        if (eventsRegistered) {
            return;
        }
        eventsRegistered = true;
        ServerTickEvents.END_SERVER_TICK.register(FishingShoalManager::tickServer);
    }

    public static void spawnChumShoal(ServerLevel level, BlockPos center, FluidMedium fluid) {
        addShoal(level, new ShoalEntry(center.immutable(), fluid == null ? FluidMedium.WATER : fluid, false, level.getGameTime() + CHUM_DURATION_TICKS));
    }

    public static void spawnDredgeSwirl(ServerLevel level, BlockPos center, FluidMedium fluid) {
        addShoal(level, new ShoalEntry(center.immutable(), fluid == null ? FluidMedium.WATER : fluid, true, level.getGameTime() + NATURAL_DURATION_TICKS));
    }

    public static Optional<ShoalEntry> findActiveShoal(ServerLevel level, BlockPos pos, double radius) {
        List<ShoalEntry> entries = SHOALS.get(level.dimension());
        if (entries == null || entries.isEmpty()) {
            return Optional.empty();
        }
        long now = level.getGameTime();
        double maxDistSq = radius * radius;
        synchronized (entries) {
            for (ShoalEntry entry : entries) {
                if (entry.expiresAtGameTime() > now && entry.center().distSqr(pos) <= maxDistSq) {
                    return Optional.of(entry);
                }
            }
        }
        return Optional.empty();
    }

    public static boolean consumeDredgeCharge(ServerLevel level, BlockPos pos) {
        List<ShoalEntry> entries = SHOALS.get(level.dimension());
        if (entries == null || entries.isEmpty()) {
            return false;
        }
        synchronized (entries) {
            Iterator<ShoalEntry> it = entries.iterator();
            while (it.hasNext()) {
                ShoalEntry entry = it.next();
                if (entry.dredgeSpot() && entry.center().distSqr(pos) <= 16.0) {
                    it.remove();
                    return true;
                }
            }
        }
        return false;
    }

    private static void addShoal(ServerLevel level, ShoalEntry entry) {
        List<ShoalEntry> entries = SHOALS.computeIfAbsent(level.dimension(), k -> new ArrayList<>());
        synchronized (entries) {
            if (entries.size() >= MAX_SHOALS_PER_DIMENSION) {
                entries.removeFirst();
            }
            entries.add(entry);
        }
    }

    private static void tickServer(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            long now = level.getGameTime();
            List<ShoalEntry> entries = SHOALS.get(level.dimension());
            if (entries != null) {
                synchronized (entries) {
                    entries.removeIf(e -> e.expiresAtGameTime() <= now);
                    if (now % 8L == 0L && !entries.isEmpty()) {
                        for (ShoalEntry entry : entries) {
                            emitShoalParticles(level, entry, now);
                        }
                    }
                }
            }

            if (now % 100L == 0L && HearthConfigLoader.current().fishing().enableWaterShoals()) {
                tryNaturalSpawn(level);
            }
        }
    }

    private static void emitShoalParticles(ServerLevel level, ShoalEntry entry, long now) {
        double angle = (now % 64L) * (Math.PI * 2.0 / 64.0);
        double rx = entry.center().getX() + 0.5 + Math.cos(angle) * 0.9;
        double rz = entry.center().getZ() + 0.5 + Math.sin(angle) * 0.9;
        double ry = entry.center().getY() + 0.95;

        var particle = switch (entry.fluid()) {
            case WATER -> entry.dredgeSpot() ? ParticleTypes.BUBBLE_POP : ParticleTypes.FISHING;
            case LAVA -> entry.dredgeSpot() ? ParticleTypes.LAVA : ParticleTypes.FLAME;
            case VOID -> ParticleTypes.PORTAL;
        };
        level.sendParticles(particle, rx, ry, rz, 3, 0.25, 0.08, 0.25, 0.02);
    }

    private static void tryNaturalSpawn(ServerLevel level) {
        float chance = HearthConfigLoader.current().fishing().shoalSpawnChance();
        for (ServerPlayer player : level.players()) {
            boolean holdingRod = player.getMainHandItem().getItem() instanceof FishingRodItem
                || player.getOffhandItem().getItem() instanceof FishingRodItem;
            if (!holdingRod || level.getRandom().nextFloat() >= chance) {
                continue;
            }
            BlockPos base = player.blockPosition();
            int dx = level.getRandom().nextInt(17) - 8;
            int dz = level.getRandom().nextInt(17) - 8;
            if (dx * dx + dz * dz < 16) {
                continue;
            }
            for (int dy = 2; dy >= -4; dy--) {
                BlockPos check = base.offset(dx, dy, dz);
                FluidState fluid = level.getFluidState(check);
                if ((fluid.is(FluidTags.WATER) || fluid.is(FluidTags.LAVA)) && level.getBlockState(check.above()).isAir()) {
                    FluidMedium medium = fluid.is(FluidTags.LAVA) ? FluidMedium.LAVA : FluidMedium.WATER;
                    boolean dredge = level.getRandom().nextFloat() < 0.28F;
                    addShoal(level, new ShoalEntry(check.immutable(), medium, dredge, level.getGameTime() + NATURAL_DURATION_TICKS));
                    break;
                }
            }
        }
    }
}
