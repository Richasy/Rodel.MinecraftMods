package io.github.richasy.hearthharvest.api.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Fabric lifecycle events emitted by Hearth & Harvest stations so external mods can observe
 * or hook into cooking, cutting, and feast serving without mixins.
 */
public final class CulinaryEvents {
    private CulinaryEvents() {}

    /** Invoked after a Cooking Pot finishes crafting a meal batch. */
    public static final Event<MealCooked> MEAL_COOKED = EventFactory.createArrayBacked(
        MealCooked.class,
        listeners -> (level, pos, result) -> {
            for (MealCooked listener : listeners) {
                listener.onMealCooked(level, pos, result);
            }
        }
    );

    /** Invoked after a Cutting Board finishes carving an item with a tool. */
    public static final Event<ItemCut> ITEM_CUT = EventFactory.createArrayBacked(
        ItemCut.class,
        listeners -> (level, pos, input, tool, outputs, player) -> {
            for (ItemCut listener : listeners) {
                listener.onItemCut(level, pos, input, tool, outputs, player);
            }
        }
    );

    /** Invoked when a player scoops a serving from a Feast block. */
    public static final Event<FeastServed> FEAST_SERVED = EventFactory.createArrayBacked(
        FeastServed.class,
        listeners -> (level, pos, player, portion, remainingServings) -> {
            for (FeastServed listener : listeners) {
                listener.onFeastServed(level, pos, player, portion, remainingServings);
            }
        }
    );

    @FunctionalInterface
    public interface MealCooked {
        void onMealCooked(ServerLevel level, BlockPos pos, ItemStack result);
    }

    @FunctionalInterface
    public interface ItemCut {
        void onItemCut(ServerLevel level, BlockPos pos, ItemStack input, ItemStack tool, List<ItemStack> outputs, @Nullable Player player);
    }

    @FunctionalInterface
    public interface FeastServed {
        void onFeastServed(ServerLevel level, BlockPos pos, Player player, ItemStack portion, int remainingServings);
    }
}
