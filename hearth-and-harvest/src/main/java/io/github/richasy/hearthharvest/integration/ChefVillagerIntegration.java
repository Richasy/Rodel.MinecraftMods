package io.github.richasy.hearthharvest.integration;

import com.google.common.collect.ImmutableSet;
import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.sound.HearthSounds;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Registers the Chef villager profession ({@code hearthharvest:chef}) anchored to Stove,
 * Cooking Pot, and Nether Stove job sites, backed by 5 data-driven 26.3 {@link TradeSet} tiers
 * purchasing cooked dishes and selling specialty culinary ingredients and tools.
 */
public final class ChefVillagerIntegration {
    public static final ResourceKey<PoiType> CHEF_POI_KEY = ResourceKey.create(
        Registries.POINT_OF_INTEREST_TYPE,
        HearthHarvestApi.id("chef")
    );
    public static final ResourceKey<VillagerProfession> CHEF_PROFESSION_KEY = ResourceKey.create(
        Registries.VILLAGER_PROFESSION,
        HearthHarvestApi.id("chef")
    );

    public static final ResourceKey<TradeSet> CHEF_LEVEL_1 = tradeSet("chef/level_1");
    public static final ResourceKey<TradeSet> CHEF_LEVEL_2 = tradeSet("chef/level_2");
    public static final ResourceKey<TradeSet> CHEF_LEVEL_3 = tradeSet("chef/level_3");
    public static final ResourceKey<TradeSet> CHEF_LEVEL_4 = tradeSet("chef/level_4");
    public static final ResourceKey<TradeSet> CHEF_LEVEL_5 = tradeSet("chef/level_5");

    public static PoiType CHEF_POI;
    public static VillagerProfession CHEF_PROFESSION;

    private ChefVillagerIntegration() {}

    public static void register() {
        ImmutableSet.Builder<BlockState> jobStates = ImmutableSet.builder();
        jobStates.addAll(HearthBlocks.STOVE.getStateDefinition().getPossibleStates());
        jobStates.addAll(HearthBlocks.COOKING_POT.getStateDefinition().getPossibleStates());
        jobStates.addAll(HearthBlocks.NETHER_STOVE.getStateDefinition().getPossibleStates());
        CHEF_POI = PoiTypes.register(CHEF_POI_KEY, jobStates.build(), 1, 1).value();

        Int2ObjectMap<ResourceKey<TradeSet>> tradesByLevel = Int2ObjectMap.ofEntries(
            Int2ObjectMap.entry(1, CHEF_LEVEL_1),
            Int2ObjectMap.entry(2, CHEF_LEVEL_2),
            Int2ObjectMap.entry(3, CHEF_LEVEL_3),
            Int2ObjectMap.entry(4, CHEF_LEVEL_4),
            Int2ObjectMap.entry(5, CHEF_LEVEL_5)
        );

        CHEF_PROFESSION = Registry.register(
            BuiltInRegistries.VILLAGER_PROFESSION,
            CHEF_PROFESSION_KEY,
            new VillagerProfession(
                Component.translatable("entity.minecraft.villager.hearthharvest.chef"),
                holder -> holder.is(CHEF_POI_KEY),
                holder -> holder.is(CHEF_POI_KEY),
                ImmutableSet.of(),
                ImmutableSet.of(),
                HearthSounds.BLOCK_COOKING_POT_BOIL,
                tradesByLevel
            )
        );
    }

    private static ResourceKey<TradeSet> tradeSet(String path) {
        return ResourceKey.create(Registries.TRADE_SET, HearthHarvestApi.id(path));
    }
}
