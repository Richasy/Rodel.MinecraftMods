package io.github.richasy.hearthharvest.content.advancement;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/** Custom advancement criterion trigger registrations for Hearth & Harvest. */
public final class HearthAdvancements {
    public static CuttingBoardTrigger USE_CUTTING_BOARD;

    private HearthAdvancements() {}

    public static void register() {
        USE_CUTTING_BOARD = Registry.register(
            BuiltInRegistries.TRIGGER_TYPES,
            HearthHarvestApi.id("use_cutting_board"),
            new CuttingBoardTrigger()
        );
    }
}
