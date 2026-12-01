package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.content.registry.HearthItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import java.util.List;
import java.util.function.Supplier;

/** Eight-serving sushi platter dispensing Kelp Roll Slices, Salmon Rolls, and Cod Rolls in sequence. */
public final class RiceRollMedleyBlock extends FeastBlock {
    public static final int MAX_ROLL_SERVINGS = 8;
    public static final IntegerProperty ROLL_SERVINGS = IntegerProperty.create("servings", 0, MAX_ROLL_SERVINGS);

    private static final List<Supplier<Item>> SERVING_ORDER = List.of(
        () -> HearthItems.COD_ROLL,
        () -> HearthItems.COD_ROLL,
        () -> HearthItems.COD_ROLL,
        () -> HearthItems.SALMON_ROLL,
        () -> HearthItems.SALMON_ROLL,
        () -> HearthItems.SALMON_ROLL,
        () -> HearthItems.KELP_ROLL_SLICE,
        () -> HearthItems.KELP_ROLL_SLICE
    );

    public RiceRollMedleyBlock(Properties properties) {
        super(() -> HearthItems.KELP_ROLL_SLICE, true, properties);
    }

    @Override
    public IntegerProperty getServingsProperty() {
        return ROLL_SERVINGS;
    }

    @Override
    public int getMaxServings() {
        return MAX_ROLL_SERVINGS;
    }

    @Override
    public boolean requiresBowl() {
        return false;
    }

    @Override
    public ItemStack getServingItem(BlockState state) {
        int servings = state.getValue(ROLL_SERVINGS);
        int idx = Math.max(0, Math.min(SERVING_ORDER.size() - 1, servings - 1));
        return new ItemStack(SERVING_ORDER.get(idx).get());
    }
}
