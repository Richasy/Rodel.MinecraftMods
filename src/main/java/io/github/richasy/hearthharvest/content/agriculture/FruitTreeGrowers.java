package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.levelgen.feature.Feature;

/** Native 26.3 {@link TreeGrower} definitions linking Lemon and Peach saplings to their tree features. */
public final class FruitTreeGrowers {
    public static final ResourceKey<Feature> LEMON_TREE_FEATURE = ResourceKey.create(
        Registries.FEATURE,
        HearthHarvestApi.id("tree_lemon")
    );
    public static final ResourceKey<Feature> PEACH_TREE_FEATURE = ResourceKey.create(
        Registries.FEATURE,
        HearthHarvestApi.id("tree_peach")
    );

    public static final TreeGrower LEMON = new TreeGrower(
        "hearthharvest_lemon",
        WeightedList.of(LEMON_TREE_FEATURE),
        WeightedList.of(),
        WeightedList.of(),
        null
    );

    public static final TreeGrower PEACH = new TreeGrower(
        "hearthharvest_peach",
        WeightedList.of(PEACH_TREE_FEATURE),
        WeightedList.of(),
        WeightedList.of(),
        null
    );

    private FruitTreeGrowers() {}
}
