package io.github.richasy.hearthharvest.api.soil;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Extension hook allowing add-ons (such as season or custom crop mods) to adjust or intercept
 * Rich Soil bonus growth ticks.
 */
public final class SoilGrowthHook {
    private static final List<GrowthModifier> MODIFIERS = new CopyOnWriteArrayList<>();

    private SoilGrowthHook() {}

    /** Registers a growth probability modifier for Rich Soil and Rich Soil Farmland. */
    public static void register(GrowthModifier modifier) {
        MODIFIERS.add(Objects.requireNonNull(modifier, "modifier"));
    }

    /** Computes the effective bonus growth chance clamped to [0, 1]. */
    public static float effectiveChance(ServerLevel level, BlockPos cropPos, BlockState cropState, float baseChance) {
        float chance = baseChance;
        for (GrowthModifier modifier : MODIFIERS) {
            chance = modifier.modifyChance(level, cropPos, cropState, chance);
        }
        return Math.max(0.0F, Math.min(1.0F, chance));
    }

    @FunctionalInterface
    public interface GrowthModifier {
        float modifyChance(ServerLevel level, BlockPos cropPos, BlockState cropState, float currentChance);
    }
}
