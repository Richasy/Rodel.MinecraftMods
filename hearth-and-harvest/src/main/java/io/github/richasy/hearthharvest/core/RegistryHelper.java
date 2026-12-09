package io.github.richasy.hearthharvest.core;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.List;
import java.util.function.Function;

/**
 * Typed Minecraft 26.3 registry helper eliminating repetitive {@link ResourceKey} boilerplate
 * while enforcing {@code setId} discipline for every block and item.
 */
public final class RegistryHelper {
    private RegistryHelper() {}

    public static Block registerBlock(
        String path,
        BlockBehaviour.Properties properties,
        Function<BlockBehaviour.Properties, Block> factory
    ) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, HearthHarvestApi.id(path));
        Block block = factory.apply(properties.setId(key));
        return Registry.register(BuiltInRegistries.BLOCK, key, block);
    }

    public static Item registerItem(
        String path,
        Function<Item.Properties, Item> factory,
        List<Item> tabSink
    ) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, HearthHarvestApi.id(path));
        Item item = factory.apply(new Item.Properties().setId(key));
        Registry.register(BuiltInRegistries.ITEM, key, item);
        if (tabSink != null) {
            tabSink.add(item);
        }
        return item;
    }

    public static Item registerBlockItem(String path, Block block, List<Item> tabSink) {
        return registerItem(path, props -> new BlockItem(block, props.useBlockDescriptionPrefix()), tabSink);
    }
}
