package io.github.richasy.hearthharvest.content.workstation;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.content.aquaculture.AquacultureRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

/** Screen handler / menu type registrations for Hearth & Harvest. */
public final class HearthMenus {
    public static MenuType<CookingPotMenu> COOKING_POT;
    public static MenuType<KegMenu> KEG;
    public static MenuType<KettleMenu> KETTLE;
    public static MenuType<CrabTrapMenu> CRAB_TRAP;

    private HearthMenus() {}

    public static void register() {
        COOKING_POT = Registry.register(
            BuiltInRegistries.MENU,
            HearthHarvestApi.id("cooking_pot"),
            new MenuType<>(CookingPotMenu::new, FeatureFlags.DEFAULT_FLAGS)
        );
        KEG = Registry.register(
            BuiltInRegistries.MENU,
            HearthHarvestApi.id("keg"),
            new MenuType<>(KegMenu::new, FeatureFlags.DEFAULT_FLAGS)
        );
        KETTLE = Registry.register(
            BuiltInRegistries.MENU,
            HearthHarvestApi.id("kettle"),
            new MenuType<>(KettleMenu::new, FeatureFlags.DEFAULT_FLAGS)
        );
        CRAB_TRAP = Registry.register(
            BuiltInRegistries.MENU,
            HearthHarvestApi.id("crab_trap"),
            new MenuType<>(CrabTrapMenu::new, FeatureFlags.DEFAULT_FLAGS)
        );
        AquacultureRegistries.registerMenus();
    }
}
