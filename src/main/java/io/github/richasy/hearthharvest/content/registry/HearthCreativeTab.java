package io.github.richasy.hearthharvest.content.registry;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Dedicated creative inventory tab showcasing all Hearth & Harvest blocks, utensils, crops, and meals. */
public final class HearthCreativeTab {
    public static final ResourceKey<CreativeModeTab> TAB_KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB, HearthHarvestApi.id("main"));
    public static CreativeModeTab MAIN_TAB;

    private HearthCreativeTab() {}

    public static void register() {
        MAIN_TAB = Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            TAB_KEY,
            FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.hearthharvest"))
                .icon(() -> new ItemStack(HearthItems.STOVE))
                .displayItems((params, output) -> {
                    for (Item item : HearthItems.creativeItems()) {
                        output.accept(item);
                    }
                })
                .build()
        );
    }
}
