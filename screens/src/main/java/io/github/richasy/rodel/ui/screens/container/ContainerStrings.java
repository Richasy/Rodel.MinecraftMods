package io.github.richasy.rodel.ui.screens.container;

/**
 * Pure-Java localized label table for Rodel in-game container screens and the shared Recipe Book
 * drawer.
 */
public record ContainerStrings(
    String inventorySectionTitle,
    String craftingSectionTitle,
    String quickWorkbenchTitle,
    String craftingMatrixTitle,
    String quickbarTitle,
    String equipmentTabLabel,
    String offhandLabel,
    String statusEffectsTitle,
    String healthLabel,
    String armorLabel,
    String foodLabel,
    String levelLabel,
    String emptyCraftHint,
    String readyCraftLabel,
    String openRecipeBookAction,
    String craftableShortLabel,
    String allRecipesShortLabel,
    String hotkeyHintLine,
    String keycapQuickMove,
    String keycapSplitStack,
    String keycapOffhandSwap,
    String recipeBookTitle,
    String recipeBookToggleTooltip,
    String recipeSearchPlaceholder,
    String recipeFilterCraftableTooltip,
    String recipeFilterAllTooltip,
    String previousPageTooltip,
    String nextPageTooltip,
    String infinityDuration
) {
    public static final ContainerStrings ENGLISH_DEFAULT = new ContainerStrings(
        "Inventory",
        "Crafting",
        "Quick Craft",
        "Crafting Matrix",
        "Quickbar",
        "Loadout",
        "Offhand",
        "Effects",
        "Health",
        "Armor",
        "Hunger",
        "Level",
        "Place ingredients",
        "Ready",
        "Browse Recipes",
        "Craftable",
        "All",
        "Shift Quick Move · R-Click Split",
        "Shift Move",
        "R-Click Split",
        "F Offhand",
        "Recipe Book",
        "Toggle Recipe Book",
        "Search...",
        "Showing Craftable",
        "Showing All",
        "Previous Page",
        "Next Page",
        "\u221E"
    );
}
