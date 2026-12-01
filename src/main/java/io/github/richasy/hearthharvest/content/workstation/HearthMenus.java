package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

/** Screen handler / menu type registrations for Hearth & Harvest. */
public final class HearthMenus {
    public static MenuType<CookingPotMenu> COOKING_POT;

    private HearthMenus() {}

    public static void register() {
        COOKING_POT = Registry.register(
            BuiltInRegistries.MENU,
            HearthHarvestApi.id("cooking_pot"),
            new MenuType<>(CookingPotMenu::new, FeatureFlags.DEFAULT_FLAGS)
        );
    }
}
