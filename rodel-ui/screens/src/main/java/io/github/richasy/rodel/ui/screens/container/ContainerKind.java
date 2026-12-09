package io.github.richasy.rodel.ui.screens.container;

/**
 * Canonical catalog of all 23 Minecraft 26.3 concrete {@code AbstractContainerScreen} container
 * categories supported across the Rodel in-game container architecture.
 */
public enum ContainerKind {
    // Batch 1: Core Player & Crafting Prototypes
    SURVIVAL_INVENTORY,
    CRAFTING_TABLE,

    // Batch 2: Storage & Redstone Automation
    CHEST,
    SHULKER_BOX,
    DISPENSER,
    HOPPER,
    CRAFTER,

    // Batch 3: Thermal Smelting & Brewing
    FURNACE,
    BLAST_FURNACE,
    SMOKER,
    BREWING_STAND,

    // Batch 4: Equipment Forging, Repair & Enchanting
    ANVIL,
    SMITHING,
    ENCHANTING,
    GRINDSTONE,

    // Batch 5: Specialty Workstations
    STONECUTTER,
    LOOM,
    CARTOGRAPHY,
    BEACON,

    // Batch 6: Trading, Mounts & Creative Mode
    MERCHANT,
    HORSE,
    NAUTILUS,
    CREATIVE
}
