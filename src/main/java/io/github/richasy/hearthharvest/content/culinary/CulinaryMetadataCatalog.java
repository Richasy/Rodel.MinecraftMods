package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.api.culinary.ConsumeMotionStyle;
import io.github.richasy.hearthharvest.api.culinary.CulinaryCategory;
import io.github.richasy.hearthharvest.api.culinary.CulinaryFoodMetadata;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.api.culinary.FoodSpecialEffect;
import io.github.richasy.hearthharvest.api.culinary.PlatingForm;
import io.github.richasy.hearthharvest.content.effect.HearthEffects;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Single declarative metadata catalog populating {@link CulinaryRegistry} for every Hearth & Harvest
 * food/drink and curated vanilla dishes. Drives 3D table plating, first/third-person consume
 * animations, native tooltips, special actions, and Taste Journal categorization simultaneously.
 */
public final class CulinaryMetadataCatalog {
    private CulinaryMetadataCatalog() {}

    public static void register() {
        // Bottled beverages
        drink(HearthItems.MILK_BOTTLE, FoodSpecialEffect.CLEAR_ONE_EFFECT, 0xF5F5F0);
        drink(HearthItems.HOT_COCOA, FoodSpecialEffect.CLEAR_ONE_HARMFUL_EFFECT, 0x6D3E25);
        drink(HearthItems.APPLE_CIDER, FoodSpecialEffect.NONE, 0xD98B32);
        drink(HearthItems.MELON_JUICE, FoodSpecialEffect.HEAL_LIGHT, 0xD94848);
        CulinaryRegistry.register(
            HearthItems.GLOW_BERRY_CUSTARD,
            CulinaryFoodMetadata.builder(PlatingForm.CUP, ConsumeMotionStyle.CUP_SIP, CulinaryCategory.DESSERT)
                .accentColor(0xF0C24B)
                .build()
        );
        CulinaryRegistry.register(
            Items.HONEY_BOTTLE,
            CulinaryFoodMetadata.builder(PlatingForm.BOTTLE, ConsumeMotionStyle.BOTTLE_DRINK, CulinaryCategory.DRINK)
                .accentColor(0xE8A82E)
                .build()
        );

        // Bowl soups, stews, salads, broths
        bowl(HearthItems.TOMATO_SAUCE, CulinaryCategory.SOUP_AND_STEW, 0xC63527);
        bowl(HearthItems.FRUIT_SALAD, CulinaryCategory.SOUP_AND_STEW, 0xE67E5A);
        bowl(HearthItems.MIXED_SALAD, CulinaryCategory.SOUP_AND_STEW, 0x76B041);
        bowl(HearthItems.NETHER_SALAD, CulinaryCategory.SOUP_AND_STEW, 0x9E3D64);
        bowl(HearthItems.COOKED_RICE, CulinaryCategory.SOUP_AND_STEW, 0xF0EDE4);
        bowl(HearthItems.BONE_BROTH, CulinaryCategory.SOUP_AND_STEW, 0xE3CFA3);
        bowl(HearthItems.BEEF_STEW, CulinaryCategory.SOUP_AND_STEW, 0x7A3E24);
        bowl(HearthItems.CHICKEN_SOUP, CulinaryCategory.SOUP_AND_STEW, 0xE0B45A);
        bowl(HearthItems.VEGETABLE_SOUP, CulinaryCategory.SOUP_AND_STEW, 0x8BA848);
        bowl(HearthItems.FISH_STEW, CulinaryCategory.SOUP_AND_STEW, 0xC96242);
        bowl(HearthItems.PUMPKIN_SOUP, CulinaryCategory.SOUP_AND_STEW, 0xE07D28);
        bowl(HearthItems.BAKED_COD_STEW, CulinaryCategory.SOUP_AND_STEW, 0xDFBF84);
        bowl(HearthItems.NOODLE_SOUP, CulinaryCategory.SOUP_AND_STEW, 0xD9A754);
        bowl(HearthItems.ONION_SOUP, CulinaryCategory.SOUP_AND_STEW, 0xA86B38);
        bowl(HearthItems.MUSHROOM_RICE, CulinaryCategory.SOUP_AND_STEW, 0x9C7A56);
        bowl(HearthItems.VEGETABLE_NOODLES, CulinaryCategory.SOUP_AND_STEW, 0xB8984C);
        bowl(HearthItems.FRIED_RICE, CulinaryCategory.SOUP_AND_STEW, 0xDFB763);
        bowl(HearthItems.STUFFED_PUMPKIN, CulinaryCategory.FEAST_PORTION, 0xD47124);
        bowl(HearthItems.GLEAMING_SALAD, CulinaryCategory.FEAST_PORTION, 0xF5D25E);

        // Vanilla soups with declarative Nourishment bonus (replaces hardcoded VanillaSoupEffectMixin)
        CulinaryRegistry.register(
            Items.MUSHROOM_STEW,
            CulinaryFoodMetadata.builder(PlatingForm.BOWL, ConsumeMotionStyle.HEARTY_BOWL, CulinaryCategory.SOUP_AND_STEW)
                .bonusEffect(HearthEffects.NOURISHMENT, HearthFoods.MEDIUM_DURATION, 0)
                .accentColor(0xA67554)
                .build()
        );
        CulinaryRegistry.register(
            Items.BEETROOT_SOUP,
            CulinaryFoodMetadata.builder(PlatingForm.BOWL, ConsumeMotionStyle.HEARTY_BOWL, CulinaryCategory.SOUP_AND_STEW)
                .bonusEffect(HearthEffects.NOURISHMENT, HearthFoods.MEDIUM_DURATION, 0)
                .accentColor(0x9E2B38)
                .build()
        );
        CulinaryRegistry.register(
            Items.RABBIT_STEW,
            CulinaryFoodMetadata.builder(PlatingForm.BOWL, ConsumeMotionStyle.HEARTY_BOWL, CulinaryCategory.SOUP_AND_STEW)
                .bonusEffect(HearthEffects.NOURISHMENT, HearthFoods.LONG_DURATION, 0)
                .accentColor(0xB86A39)
                .build()
        );
        CulinaryRegistry.register(
            Items.SUSPICIOUS_STEW,
            CulinaryFoodMetadata.builder(PlatingForm.BOWL, ConsumeMotionStyle.HEARTY_BOWL, CulinaryCategory.SOUP_AND_STEW)
                .accentColor(0x88A352)
                .build()
        );

        // Plated hearty entrees & banquet portions
        plate(HearthItems.BACON_AND_EGGS, CulinaryCategory.PLATED_MEAL, 0xE8C858);
        plate(HearthItems.PASTA_WITH_MEATBALLS, CulinaryCategory.PLATED_MEAL, 0xC4492D);
        plate(HearthItems.PASTA_WITH_MUTTON_CHOP, CulinaryCategory.PLATED_MEAL, 0xB87344);
        plate(HearthItems.ROASTED_MUTTON_CHOPS, CulinaryCategory.PLATED_MEAL, 0x9C5535);
        plate(HearthItems.STEAK_AND_POTATOES, CulinaryCategory.PLATED_MEAL, 0x8F4C2D);
        plate(HearthItems.RATATOUILLE, CulinaryCategory.PLATED_MEAL, 0xC9593B);
        plate(HearthItems.SQUID_INK_PASTA, CulinaryCategory.PLATED_MEAL, 0x3A3D4A);
        plate(HearthItems.GRILLED_SALMON, CulinaryCategory.PLATED_MEAL, 0xE07855);
        plate(HearthItems.ROAST_CHICKEN, CulinaryCategory.FEAST_PORTION, 0xCC7B3B);
        plate(HearthItems.HONEY_GLAZED_HAM, CulinaryCategory.FEAST_PORTION, 0xC96747);
        plate(HearthItems.SHEPHERDS_PIE, CulinaryCategory.FEAST_PORTION, 0xD9B36C);

        // Handheld sandwiches, burgers, wraps, skewers, rolls & dumplings
        handheld(HearthItems.BARBECUE_STICK, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.HANDHELD);
        handheld(HearthItems.EGG_SANDWICH, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.HANDHELD);
        handheld(HearthItems.CHICKEN_SANDWICH, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.HANDHELD);
        handheld(HearthItems.HAMBURGER, ConsumeMotionStyle.STANDARD_EAT, CulinaryCategory.HANDHELD);
        handheld(HearthItems.BACON_SANDWICH, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.HANDHELD);
        handheld(HearthItems.MUTTON_WRAP, ConsumeMotionStyle.STANDARD_EAT, CulinaryCategory.HANDHELD);
        handheld(HearthItems.DUMPLINGS, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.HANDHELD);
        handheld(HearthItems.STUFFED_POTATO, ConsumeMotionStyle.STANDARD_EAT, CulinaryCategory.HANDHELD);
        handheld(HearthItems.CABBAGE_ROLLS, ConsumeMotionStyle.STANDARD_EAT, CulinaryCategory.HANDHELD);
        handheld(HearthItems.SALMON_ROLL, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.HANDHELD);
        handheld(HearthItems.COD_ROLL, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.HANDHELD);
        handheld(HearthItems.KELP_ROLL, ConsumeMotionStyle.STANDARD_EAT, CulinaryCategory.HANDHELD);
        handheld(HearthItems.KELP_ROLL_SLICE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);

        // Desserts, pie slices, cookies, popsicle
        handheld(HearthItems.CAKE_SLICE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.DESSERT);
        handheld(HearthItems.APPLE_PIE_SLICE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.DESSERT);
        handheld(HearthItems.SWEET_BERRY_CHEESECAKE_SLICE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.DESSERT);
        handheld(HearthItems.CHOCOLATE_PIE_SLICE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.DESSERT);
        handheld(HearthItems.PUMPKIN_PIE_SLICE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.DESSERT);
        handheld(HearthItems.SWEET_BERRY_COOKIE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.DESSERT);
        handheld(HearthItems.HONEY_COOKIE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.DESSERT);
        CulinaryRegistry.register(
            HearthItems.MELON_POPSICLE,
            CulinaryFoodMetadata.builder(PlatingForm.HANDHELD, ConsumeMotionStyle.FROZEN_LICK, CulinaryCategory.DESSERT)
                .specialEffect(FoodSpecialEffect.EXTINGUISH_FIRE)
                .accentColor(0xE85656)
                .build()
        );

        // Simple cooked cuts & hearth snacks
        handheld(HearthItems.FRIED_EGG, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheld(HearthItems.BEEF_PATTY, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheld(HearthItems.COOKED_CHICKEN_CUTS, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheld(HearthItems.COOKED_BACON, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheld(HearthItems.COOKED_COD_SLICE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheld(HearthItems.COOKED_SALMON_SLICE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheld(HearthItems.COOKED_MUTTON_CHOPS, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        plate(HearthItems.SMOKED_HAM, CulinaryCategory.PLATED_MEAL, 0xB3523B);

        // Raw ingredients / pet food excluded from Taste Journal rewards (still edible & animated cleanly)
        rawIngredient(HearthItems.CABBAGE, PlatingForm.NONE);
        rawIngredient(HearthItems.CABBAGE_LEAF, PlatingForm.NONE);
        rawIngredient(HearthItems.TOMATO, PlatingForm.NONE);
        rawIngredient(HearthItems.ONION, PlatingForm.NONE);
        rawIngredient(HearthItems.WHEAT_DOUGH, PlatingForm.NONE);
        rawIngredient(HearthItems.RAW_PASTA, PlatingForm.NONE);
        rawIngredient(HearthItems.PUMPKIN_SLICE, PlatingForm.HANDHELD);
        rawIngredient(HearthItems.MINCED_BEEF, PlatingForm.NONE);
        rawIngredient(HearthItems.CHICKEN_CUTS, PlatingForm.NONE);
        rawIngredient(HearthItems.BACON, PlatingForm.NONE);
        rawIngredient(HearthItems.COD_SLICE, PlatingForm.NONE);
        rawIngredient(HearthItems.SALMON_SLICE, PlatingForm.NONE);
        rawIngredient(HearthItems.MUTTON_CHOPS, PlatingForm.NONE);
        rawIngredient(HearthItems.HAM, PlatingForm.NONE);
        rawIngredient(HearthItems.PIE_CRUST, PlatingForm.NONE);
        CulinaryRegistry.register(
            HearthItems.DOG_FOOD,
            CulinaryFoodMetadata.builder(PlatingForm.BOWL, ConsumeMotionStyle.HEARTY_BOWL, CulinaryCategory.OTHER)
                .countsForTasteJournal(false)
                .accentColor(0x9C5A3C)
                .build()
        );

        // Curated vanilla dining items for rich 3D plating variety
        plate(Items.COOKED_BEEF, CulinaryCategory.PLATED_MEAL, 0x7A3D29);
        plate(Items.COOKED_PORKCHOP, CulinaryCategory.PLATED_MEAL, 0xC9956B);
        plate(Items.COOKED_CHICKEN, CulinaryCategory.PLATED_MEAL, 0xC48A47);
        plate(Items.COOKED_MUTTON, CulinaryCategory.PLATED_MEAL, 0x914B33);
        plate(Items.COOKED_RABBIT, CulinaryCategory.PLATED_MEAL, 0xB57A4B);
        plate(Items.COOKED_COD, CulinaryCategory.PLATED_MEAL, 0xC7B48E);
        plate(Items.COOKED_SALMON, CulinaryCategory.PLATED_MEAL, 0xC96245);
        handheld(Items.BREAD, ConsumeMotionStyle.STANDARD_EAT, CulinaryCategory.HANDHELD);
        handheld(Items.BAKED_POTATO, ConsumeMotionStyle.STANDARD_EAT, CulinaryCategory.SNACK);
        handheld(Items.COOKIE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.DESSERT);
        handheld(Items.GOLDEN_APPLE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.DESSERT);
        handheld(Items.APPLE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);

        // Phase 2 · Fermented Tankard brews & End wine
        cupDrink(HearthItems.BEER, FoodSpecialEffect.TIPSY_MILD, 0xD99636);
        cupDrink(HearthItems.PALE_JANE, FoodSpecialEffect.TIPSY_MILD, 0xE6D89C);
        cupDrink(HearthItems.MEAD, FoodSpecialEffect.TIPSY_MILD, 0xE0A832);
        cupDrink(HearthItems.RICE_WINE, FoodSpecialEffect.TIPSY_MILD, 0xEFECE1);
        cupDrink(HearthItems.STRONGROOT_ALE, FoodSpecialEffect.TIPSY_STRONG, 0x7D4228);
        cupDrink(HearthItems.DREAD_NOG, FoodSpecialEffect.TIPSY_STRONG, 0xE8D4A2);
        cupDrink(HearthItems.BLOODY_MARY, FoodSpecialEffect.TIPSY_MILD, 0xB82E28);
        drink(HearthItems.CHORUS_FRUIT_WINE, FoodSpecialEffect.TIPSY_MILD, 0x9B5EC2);

        // Phase 2 · Tactical Kettle teas & coffee (sober Tipsy)
        drink(HearthItems.GREEN_TEA, FoodSpecialEffect.SOBER_TIPSY, 0x7EB356);
        drink(HearthItems.YELLOW_TEA, FoodSpecialEffect.SOBER_TIPSY, 0xD9B44A);
        drink(HearthItems.BLACK_TEA, FoodSpecialEffect.SOBER_TIPSY, 0x8F4226);
        drink(HearthItems.ROSE_HIP_TEA, FoodSpecialEffect.SOBER_TIPSY, 0xC94B5A);
        cupDrink(HearthItems.COFFEE, FoodSpecialEffect.SOBER_TIPSY, 0x5A3520);
        cupDrinkWithEffect(HearthItems.CHORUS_FRUIT_MILK_TEA, FoodSpecialEffect.SOBER_TIPSY, 0xB88AD9, HearthEffects.VOID_GRACE, HearthFoods.MEDIUM_DURATION, 0);

        // Phase 2 · Portable Copper Cup soup carrier
        CulinaryRegistry.register(
            HearthItems.FILLED_COPPER_CUP,
            CulinaryFoodMetadata.builder(PlatingForm.CUP, ConsumeMotionStyle.CUP_SIP, CulinaryCategory.SOUP_AND_STEW)
                .accentColor(0xC97A4B)
                .build()
        );

        // Phase 2 · Aged cheese, subterranean & tri-dimensional cuisine
        handheld(HearthItems.FLAXEN_CHEESE_WEDGE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheld(HearthItems.SCARLET_CHEESE_WEDGE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        plateWithEffect(HearthItems.CHEESY_PASTA, CulinaryCategory.PLATED_MEAL, 0xE6BD4E, HearthEffects.ARTISAN_REACH, HearthFoods.MEDIUM_DURATION, 0);

        handheld(HearthItems.BAKED_CAVE_CARROT, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        bowl(HearthItems.CAVE_SOUP, CulinaryCategory.SOUP_AND_STEW, 0xC9A86B);
        bowlWithEffect(HearthItems.WEIRD_CAVIAR, CulinaryCategory.SOUP_AND_STEW, 0x7A8C84, HearthEffects.ANGLER_INSTINCT, HearthFoods.SHORT_DURATION, 0);

        handheld(HearthItems.COOKED_HOGLIN_LOIN, ConsumeMotionStyle.STANDARD_EAT, CulinaryCategory.SNACK);
        bowlWithEffect(HearthItems.SPICY_HOGLIN_STEW, CulinaryCategory.SOUP_AND_STEW, 0xBA3B27, HearthEffects.HEARTH_WARMTH, HearthFoods.MEDIUM_DURATION, 0);
        plateWithEffect(HearthItems.STRIDER_WITH_FUNGUS, CulinaryCategory.PLATED_MEAL, 0xA8425B, HearthEffects.HEARTH_WARMTH, HearthFoods.MEDIUM_DURATION, 0);

        handheld(HearthItems.COOKED_CRAB, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheld(HearthItems.COOKED_SHRIMP, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheld(HearthItems.CLAM_MEAT, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        plateWithEffect(HearthItems.CRAB_CAKES, CulinaryCategory.PLATED_MEAL, 0xD97D45, HearthEffects.SEA_STRIDE, HearthFoods.SHORT_DURATION, 0);
        bowlWithEffect(HearthItems.SEAFOOD_GUMBO, CulinaryCategory.SOUP_AND_STEW, 0xC45633, HearthEffects.SEA_STRIDE, HearthFoods.MEDIUM_DURATION, 0);

        handheld(HearthItems.ROASTED_SHULKER_MEAT, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        bowlWithEffect(HearthItems.ENDER_CONGEE, CulinaryCategory.SOUP_AND_STEW, 0xA67BC4, HearthEffects.VOID_GRACE, HearthFoods.MEDIUM_DURATION, 0);
        bowlWithEffect(HearthItems.DRAGON_BREATH_STEW, CulinaryCategory.FEAST_PORTION, 0xB84CE0, HearthEffects.VOID_GRACE, HearthFoods.LONG_DURATION, 0);

        // Phase 2 raw ingredients (edible & animated, excluded from Taste Journal milestones)
        rawIngredient(HearthItems.CAVE_CARROT, PlatingForm.NONE);
        rawIngredient(HearthItems.SILVERFISH_EGGS, PlatingForm.NONE);
        rawIngredient(HearthItems.CHILI_PEPPER, PlatingForm.NONE);
        rawIngredient(HearthItems.HOGLIN_LOIN, PlatingForm.NONE);
        rawIngredient(HearthItems.STRIDER_SLICE, PlatingForm.NONE);
        rawIngredient(HearthItems.CRAB, PlatingForm.NONE);
        rawIngredient(HearthItems.SHRIMP, PlatingForm.NONE);
        rawIngredient(HearthItems.SHULKER_MEAT, PlatingForm.NONE);

        // Phase 3 · Cooking Pot mains, soups & jellies
        bowl(HearthItems.CORN_CHOWDER, CulinaryCategory.SOUP_AND_STEW, 0xF0CA5E);
        bowlWithEffect(HearthItems.MAPO_TOFU, CulinaryCategory.SOUP_AND_STEW, 0xC93822, HearthEffects.HEARTH_WARMTH, HearthFoods.SHORT_DURATION, 0);
        bowl(HearthItems.MISO_TOFU_SOUP, CulinaryCategory.SOUP_AND_STEW, 0xD9AE6B);
        plate(HearthItems.TERIYAKI_TOFU_RICE, CulinaryCategory.PLATED_MEAL, 0x9C582B);
        plate(HearthItems.STUFFED_BELL_PEPPER, CulinaryCategory.PLATED_MEAL, 0xD94E2E);
        bowl(HearthItems.SWEET_POTATO_STEW, CulinaryCategory.SOUP_AND_STEW, 0xD97B38);
        plateWithEffect(HearthItems.GARLIC_CREAM_PASTA, CulinaryCategory.PLATED_MEAL, 0xEDE0B8, HearthEffects.ARTISAN_REACH, HearthFoods.SHORT_DURATION, 0);
        bowl(HearthItems.GARLIC_MUSHROOM_STEW, CulinaryCategory.SOUP_AND_STEW, 0x8F684A);
        plate(HearthItems.PEACH_BRAISED_CHICKEN, CulinaryCategory.PLATED_MEAL, 0xE69260);
        CulinaryRegistry.register(
            HearthItems.GRAPE_JELLY,
            CulinaryFoodMetadata.builder(PlatingForm.CUP, ConsumeMotionStyle.CUP_SIP, CulinaryCategory.DESSERT)
                .accentColor(0x7D3CA8)
                .build()
        );

        // Phase 3 · Skillet, Stove & oven dishes
        handheld(HearthItems.BUTTERED_GRILLED_CORN, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheld(HearthItems.POPCORN, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheld(HearthItems.BAKED_SWEET_POTATO, ConsumeMotionStyle.STANDARD_EAT, CulinaryCategory.SNACK);
        handheld(HearthItems.PAN_SEARED_TOFU, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheld(HearthItems.ROASTED_GARLIC, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheld(HearthItems.ROASTED_BELL_PEPPER, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        bowl(HearthItems.CREAMY_MASHED_SWEET_POTATO, CulinaryCategory.SOUP_AND_STEW, 0xE8964A);
        handheld(HearthItems.GARLIC_BUTTER_BREAD, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.HANDHELD);
        plate(HearthItems.STRAWBERRY_PANCAKES, CulinaryCategory.DESSERT, 0xE85872);
        handheld(HearthItems.GRILLED_PEPPER_SKEWER, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.HANDHELD);

        // Phase 3 · Cold salads, wraps, pickles & bakery
        handheld(HearthItems.CORN_TORTILLA, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheld(HearthItems.CORN_TACO, ConsumeMotionStyle.STANDARD_EAT, CulinaryCategory.HANDHELD);
        bowl(HearthItems.SMASHED_CUCUMBER, CulinaryCategory.SOUP_AND_STEW, 0x5CA84A);
        CulinaryRegistry.register(
            HearthItems.PICKLED_CUCUMBER,
            CulinaryFoodMetadata.builder(PlatingForm.BOTTLE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK)
                .specialEffect(FoodSpecialEffect.SOBER_TIPSY)
                .accentColor(0x6BA848)
                .build()
        );
        bowl(HearthItems.GARDEN_HARVEST_SALAD, CulinaryCategory.SOUP_AND_STEW, 0x7DC452);
        handheld(HearthItems.STRAWBERRY_CREAM_SANDWICH, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.DESSERT);
        handheld(HearthItems.RAISIN_SCONE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.DESSERT);
        handheld(HearthItems.LEMON_GLAZED_COOKIE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.DESSERT);
        handheld(HearthItems.PEACH_TART, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.DESSERT);

        // Phase 3 · Wines, fruit teas, warm soy milk, pies & orchard feast
        drink(HearthItems.RED_WINE, FoodSpecialEffect.TIPSY_MILD, 0x8A1F38);
        drink(HearthItems.WHITE_WINE, FoodSpecialEffect.TIPSY_MILD, 0xE6DB91);
        drink(HearthItems.PEACH_WINE, FoodSpecialEffect.TIPSY_MILD, 0xF0A678);
        drinkWithEffect(HearthItems.HONEY_LEMON_TEA, FoodSpecialEffect.SOBER_TIPSY, 0xF0D24B, HearthEffects.ARTISAN_REACH, HearthFoods.SHORT_DURATION, 0);
        cupDrink(HearthItems.WARM_SOY_MILK, FoodSpecialEffect.SOBER_TIPSY, 0xF4EBD6);
        drink(HearthItems.STRAWBERRY_FRUIT_TEA, FoodSpecialEffect.SOBER_TIPSY, 0xE64E6B);
        drinkWithEffect(HearthItems.PEACH_OOLONG_TEA, FoodSpecialEffect.SOBER_TIPSY, 0xE8A068, HearthEffects.ARTISAN_REACH, HearthFoods.MEDIUM_DURATION, 0);

        handheld(HearthItems.STRAWBERRY_CREAM_PIE_SLICE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.DESSERT);
        handheld(HearthItems.SWEET_POTATO_PIE_SLICE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.DESSERT);
        plateWithEffect(HearthItems.ORCHARD_HARVEST_FEAST, CulinaryCategory.FEAST_PORTION, 0xED9B58, HearthEffects.ARTISAN_REACH, HearthFoods.LONG_DURATION, 0);

        // Phase 3 raw produce & prep ingredients (edible & animated, excluded from Taste Journal milestones)
        rawIngredient(HearthItems.CORN, PlatingForm.HANDHELD);
        rawIngredient(HearthItems.GRAPES, PlatingForm.HANDHELD);
        rawIngredient(HearthItems.SOYBEAN, PlatingForm.NONE);
        rawIngredient(HearthItems.GARLIC, PlatingForm.NONE);
        rawIngredient(HearthItems.SWEET_POTATO, PlatingForm.NONE);
        rawIngredient(HearthItems.CUCUMBER, PlatingForm.HANDHELD);
        rawIngredient(HearthItems.BELL_PEPPER, PlatingForm.HANDHELD);
        rawIngredient(HearthItems.STRAWBERRY, PlatingForm.HANDHELD);
        rawIngredient(HearthItems.LEMON, PlatingForm.HANDHELD);
        rawIngredient(HearthItems.PEACH, PlatingForm.HANDHELD);
        rawIngredient(HearthItems.TOFU, PlatingForm.NONE);

        // Phase 4 (v0.5.0) · Seafood & Tri-Realm Culinary Metadata
        plateWithEffect(HearthItems.LEMON_BUTTER_SNAPPER, CulinaryCategory.PLATED_MEAL, 0xE6A548, HearthEffects.SEA_STRIDE, HearthFoods.SHORT_DURATION, 0);
        bowl(HearthItems.UNAGI_DON, CulinaryCategory.PLATED_MEAL, 0x8F4D2A);
        plate(HearthItems.SEA_URCHIN_PASTA, CulinaryCategory.PLATED_MEAL, 0xE8B84A);
        plate(HearthItems.GARLIC_BUTTER_SHRIMP, CulinaryCategory.PLATED_MEAL, 0xE67E52);
        bowl(HearthItems.SWAMP_CATFISH_CHOWDER, CulinaryCategory.SOUP_AND_STEW, 0xB5A66E);
        bowlWithEffect(HearthItems.SPICY_MAGMA_FISH_SOUP, CulinaryCategory.SOUP_AND_STEW, 0xD94524, HearthEffects.HEARTH_WARMTH, HearthFoods.LONG_DURATION, 0);
        CulinaryRegistry.register(
            HearthItems.FISH_OCHAZUKE,
            CulinaryFoodMetadata.builder(PlatingForm.BOWL, ConsumeMotionStyle.HEARTY_BOWL, CulinaryCategory.SOUP_AND_STEW)
                .specialEffect(FoodSpecialEffect.SOBER_TIPSY)
                .bonusEffect(HearthEffects.ANGLER_INSTINCT, HearthFoods.SHORT_DURATION, 0)
                .accentColor(0x94BF68)
                .build()
        );
        plateWithEffect(HearthItems.CHORUS_SASHIMI_PLATE, CulinaryCategory.PLATED_MEAL, 0xB86CE6, HearthEffects.VOID_GRACE, HearthFoods.SHORT_DURATION, 0);
        handheldWithEffect(HearthItems.CAVIAR_TOAST, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.HANDHELD, HearthEffects.ANGLER_INSTINCT, HearthFoods.SHORT_DURATION, 0, 0xD9A43B);
        handheld(HearthItems.GRILLED_SEAFOOD_SKEWER, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.HANDHELD);
        cupDrinkWithEffect(HearthItems.GLACIAL_BERRY_FIZZ, FoodSpecialEffect.SOBER_TIPSY, 0x5EE8FF, HearthEffects.SEA_STRIDE, HearthFoods.MEDIUM_DURATION, 0);
        CulinaryRegistry.register(
            HearthItems.VOID_JELLY_PARFAIT,
            CulinaryFoodMetadata.builder(PlatingForm.CUP, ConsumeMotionStyle.CUP_SIP, CulinaryCategory.DESSERT)
                .bonusEffect(HearthEffects.VOID_GRACE, HearthFoods.MEDIUM_DURATION, 0)
                .accentColor(0xA65EFF)
                .build()
        );
        bowlWithEffect(HearthItems.TUNA_SASHIMI_BOWL, CulinaryCategory.PLATED_MEAL, 0xC9474A, HearthEffects.SEA_STRIDE, HearthFoods.MEDIUM_DURATION, 0);
        plateWithEffect(HearthItems.HARBOR_SEAFOOD_PLATTER, CulinaryCategory.FEAST_PORTION, 0xE8824B, HearthEffects.ANGLER_INSTINCT, HearthFoods.LONG_DURATION, 0);
        handheldWithEffect(HearthItems.GOLDEN_ROE_QUICHE_SLICE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.DESSERT, HearthEffects.ANGLER_INSTINCT, HearthFoods.MEDIUM_DURATION, 0, 0xE8B84A);
        CulinaryRegistry.register(
            HearthItems.AGED_CAVIAR,
            CulinaryFoodMetadata.builder(PlatingForm.BOTTLE, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK)
                .bonusEffect(HearthEffects.ANGLER_INSTINCT, HearthFoods.MEDIUM_DURATION, 0)
                .accentColor(0xD9A43B)
                .build()
        );
        handheld(HearthItems.COOKED_WHITE_FISH_FILLET, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheld(HearthItems.COOKED_FATTY_FISH_FILLET, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheld(HearthItems.GRILLED_EEL, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);
        handheldWithEffect(HearthItems.SEARED_MAGMA_FISH, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK, HearthEffects.HEARTH_WARMTH, HearthFoods.SHORT_DURATION, 0, 0xE8632C);
        handheld(HearthItems.CHILLED_VOID_SASHIMI, ConsumeMotionStyle.CRISP_BITE, CulinaryCategory.SNACK);

        // Raw v0.5.0 fish & fillets (edible & animated, excluded from Taste Journal milestones)
        for (Item rawFish : new Item[] {
            HearthItems.KOI, HearthItems.RIVER_TROUT, HearthItems.SWAMP_CATFISH,
            HearthItems.BLUEFIN_TUNA, HearthItems.RED_SNAPPER, HearthItems.CORAL_BUTTERFLYFISH,
            HearthItems.FROST_SALMON, HearthItems.GLACIAL_LANTERNFISH, HearthItems.SEA_URCHIN,
            HearthItems.CRYSTAL_CAVEFISH, HearthItems.MOSS_EEL, HearthItems.ABYSSAL_FLOUNDER,
            HearthItems.MAGMA_CARP, HearthItems.BASALT_EEL, HearthItems.SOUL_LANTERNFISH,
            HearthItems.CHORUS_KOI, HearthItems.VOID_JELLY, HearthItems.STARLIGHT_RAY,
            HearthItems.WHITE_FISH_FILLET, HearthItems.FATTY_FISH_FILLET, HearthItems.EEL_CUT,
            HearthItems.MAGMA_FISH_CUT, HearthItems.VOID_FISH_FILLET, HearthItems.FISH_ROE, HearthItems.GOLDEN_ROE
        }) {
            rawIngredient(rawFish, PlatingForm.NONE);
        }
    }

    private static void cupDrink(Item item, FoodSpecialEffect specialEffect, int accentRgb) {
        CulinaryRegistry.register(
            item,
            CulinaryFoodMetadata.builder(PlatingForm.CUP, ConsumeMotionStyle.CUP_SIP, CulinaryCategory.DRINK)
                .specialEffect(specialEffect)
                .accentColor(accentRgb)
                .build()
        );
    }

    private static void cupDrinkWithEffect(Item item, FoodSpecialEffect specialEffect, int accentRgb, Holder<MobEffect> effect, int duration, int amplifier) {
        CulinaryRegistry.register(
            item,
            CulinaryFoodMetadata.builder(PlatingForm.CUP, ConsumeMotionStyle.CUP_SIP, CulinaryCategory.DRINK)
                .specialEffect(specialEffect)
                .bonusEffect(effect, duration, amplifier)
                .accentColor(accentRgb)
                .build()
        );
    }

    private static void drink(Item item, FoodSpecialEffect specialEffect, int accentRgb) {
        CulinaryRegistry.register(
            item,
            CulinaryFoodMetadata.builder(PlatingForm.BOTTLE, ConsumeMotionStyle.BOTTLE_DRINK, CulinaryCategory.DRINK)
                .specialEffect(specialEffect)
                .accentColor(accentRgb)
                .build()
        );
    }

    private static void drinkWithEffect(Item item, FoodSpecialEffect specialEffect, int accentRgb, Holder<MobEffect> effect, int duration, int amplifier) {
        CulinaryRegistry.register(
            item,
            CulinaryFoodMetadata.builder(PlatingForm.BOTTLE, ConsumeMotionStyle.BOTTLE_DRINK, CulinaryCategory.DRINK)
                .specialEffect(specialEffect)
                .bonusEffect(effect, duration, amplifier)
                .accentColor(accentRgb)
                .build()
        );
    }

    private static void bowl(Item item, CulinaryCategory category, int accentRgb) {
        CulinaryRegistry.register(
            item,
            CulinaryFoodMetadata.builder(PlatingForm.BOWL, ConsumeMotionStyle.HEARTY_BOWL, category)
                .accentColor(accentRgb)
                .build()
        );
    }

    private static void bowlWithEffect(Item item, CulinaryCategory category, int accentRgb, Holder<MobEffect> effect, int duration, int amplifier) {
        CulinaryRegistry.register(
            item,
            CulinaryFoodMetadata.builder(PlatingForm.BOWL, ConsumeMotionStyle.HEARTY_BOWL, category)
                .bonusEffect(effect, duration, amplifier)
                .accentColor(accentRgb)
                .build()
        );
    }

    private static void plate(Item item, CulinaryCategory category, int accentRgb) {
        CulinaryRegistry.register(
            item,
            CulinaryFoodMetadata.builder(PlatingForm.PLATE, ConsumeMotionStyle.HEARTY_BOWL, category)
                .accentColor(accentRgb)
                .build()
        );
    }

    private static void plateWithEffect(Item item, CulinaryCategory category, int accentRgb, Holder<MobEffect> effect, int duration, int amplifier) {
        CulinaryRegistry.register(
            item,
            CulinaryFoodMetadata.builder(PlatingForm.PLATE, ConsumeMotionStyle.HEARTY_BOWL, category)
                .bonusEffect(effect, duration, amplifier)
                .accentColor(accentRgb)
                .build()
        );
    }

    private static void handheld(Item item, ConsumeMotionStyle motion, CulinaryCategory category) {
        CulinaryRegistry.register(
            item,
            CulinaryFoodMetadata.builder(PlatingForm.HANDHELD, motion, category).build()
        );
    }

    private static void handheldWithEffect(Item item, ConsumeMotionStyle motion, CulinaryCategory category, Holder<MobEffect> effect, int duration, int amplifier, int accentRgb) {
        CulinaryRegistry.register(
            item,
            CulinaryFoodMetadata.builder(PlatingForm.HANDHELD, motion, category)
                .bonusEffect(effect, duration, amplifier)
                .accentColor(accentRgb)
                .build()
        );
    }

    private static void rawIngredient(Item item, PlatingForm form) {
        CulinaryRegistry.register(
            item,
            CulinaryFoodMetadata.builder(form, ConsumeMotionStyle.STANDARD_EAT, CulinaryCategory.OTHER)
                .countsForTasteJournal(false)
                .build()
        );
    }
}
