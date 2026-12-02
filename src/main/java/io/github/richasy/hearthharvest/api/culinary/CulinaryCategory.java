package io.github.richasy.hearthharvest.api.culinary;

/**
 * High-level Taste Journal ({@code 味蕾手账}) grouping used for summary breakdowns and progression tips.
 */
public enum CulinaryCategory {
    SOUP_AND_STEW("hearthharvest.category.soup_and_stew"),
    PLATED_MEAL("hearthharvest.category.plated_meal"),
    HANDHELD("hearthharvest.category.handheld"),
    DESSERT("hearthharvest.category.dessert"),
    DRINK("hearthharvest.category.drink"),
    SNACK("hearthharvest.category.snack"),
    FEAST_PORTION("hearthharvest.category.feast_portion"),
    OTHER("hearthharvest.category.other");

    private final String translationKey;

    CulinaryCategory(String translationKey) {
        this.translationKey = translationKey;
    }

    public String translationKey() {
        return translationKey;
    }
}
