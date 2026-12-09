package io.github.richasy.hearthharvest.api.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

    /** Invoked after a player consumes any food or beverage (handheld or directly from a plated table). */
    public static final Event<FoodConsumed> FOOD_CONSUMED = EventFactory.createArrayBacked(
        FoodConsumed.class,
        listeners -> (level, player, food, fromTable) -> {
            for (FoodConsumed listener : listeners) {
                listener.onFoodConsumed(level, player, food, fromTable);
            }
        }
    );

    /** Invoked when a player unlocks a brand-new dish entry in their Taste Journal. */
    public static final Event<FoodTasted> FOOD_TASTED = EventFactory.createArrayBacked(
        FoodTasted.class,
        listeners -> (player, foodId, totalUniqueCount, unlockedNewHeart) -> {
            for (FoodTasted listener : listeners) {
                listener.onFoodTasted(player, foodId, totalUniqueCount, unlockedNewHeart);
            }
        }
    );

    /** Invoked when a player performs an in-world hands-on workstation action (stir, chop, flip). */
    public static final Event<WorkstationInteracted> WORKSTATION_INTERACTED = EventFactory.createArrayBacked(
        WorkstationInteracted.class,
        listeners -> (level, pos, player, action) -> {
            for (WorkstationInteracted listener : listeners) {
                listener.onWorkstationInteracted(level, pos, player, action);
            }
        }
    );

    /** Invoked when dining off a varied table spread triggers Homestead Banquet Synergy. */
    public static final Event<BanquetShared> BANQUET_SHARED = EventFactory.createArrayBacked(
        BanquetShared.class,
        listeners -> (level, tablePos, diner, distinctDishes, distinctCategories, companionCount) -> {
            for (BanquetShared listener : listeners) {
                listener.onBanquetShared(level, tablePos, diner, distinctDishes, distinctCategories, companionCount);
            }
        }
    );

    public enum WorkstationAction {
        POT_STIR,
        BOARD_CHOP,
        SKILLET_FLIP
    }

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

    @FunctionalInterface
    public interface FoodConsumed {
        void onFoodConsumed(ServerLevel level, ServerPlayer player, ItemStack food, boolean fromTable);
    }

    @FunctionalInterface
    public interface FoodTasted {
        void onFoodTasted(ServerPlayer player, Identifier foodId, int totalUniqueCount, boolean unlockedNewHeart);
    }

    @FunctionalInterface
    public interface WorkstationInteracted {
        void onWorkstationInteracted(ServerLevel level, BlockPos pos, @Nullable Player player, WorkstationAction action);
    }

    @FunctionalInterface
    public interface BanquetShared {
        void onBanquetShared(
            ServerLevel level,
            BlockPos tablePos,
            ServerPlayer diner,
            int distinctDishes,
            int distinctCategories,
            int companionCount
        );
    }
}
