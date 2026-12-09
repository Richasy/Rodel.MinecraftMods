package io.github.richasy.rodel.ui.screens.container;

import io.github.richasy.rodel.ui.core.scene.IconId;

/**
 * Pure-Java sealed presentation model union carrying station-specific state beyond the common
 * Spatial Field Studio header, slots, backpack, quickbar, and optional Side Catalog.
 */
public sealed interface ContainerStationModel permits
    ContainerStationModel.None,
    ContainerStationModel.Storage,
    ContainerStationModel.Crafter,
    ContainerStationModel.Smelting,
    ContainerStationModel.Brewing,
    ContainerStationModel.Anvil,
    ContainerStationModel.Smithing,
    ContainerStationModel.Enchanting,
    ContainerStationModel.Grindstone,
    ContainerStationModel.Stonecutter,
    ContainerStationModel.Loom,
    ContainerStationModel.Cartography,
    ContainerStationModel.Beacon,
    ContainerStationModel.Merchant,
    ContainerStationModel.Mount,
    ContainerStationModel.Creative {

    None NONE = new None();

    /**
     * Sentinel model used by Batch 1 Survival Inventory and Crafting Table screens.
     */
    record None() implements ContainerStationModel {}

    /**
     * Storage and redstone inventory grids: Chest (1–6 rows), Shulker Box (3x9), Dispenser /
     * Dropper (3x3), and Hopper (1x5).
     */
    record Storage(
        int rows,
        int cols,
        int usedSlots,
        int totalSlots,
        String sectionTitle,
        IconId sectionIcon,
        String badgeText
    ) implements ContainerStationModel {
        public Storage {
            sectionTitle = sectionTitle != null ? sectionTitle : "";
            sectionIcon = sectionIcon != null ? sectionIcon : IconId.BOX;
            badgeText = badgeText != null ? badgeText : "";
        }
    }

    /**
     * Automatic Crafter (3x3 lockable slots, redstone power state, and non-interactive output
     * preview pedestal).
     */
    record Crafter(
        boolean powered,
        boolean resultReady,
        String resultName,
        int resultCount,
        int lockedCount,
        String powerLabel,
        String lockSummaryLabel
    ) implements ContainerStationModel {
        public Crafter {
            resultName = resultName != null ? resultName : "";
            powerLabel = powerLabel != null ? powerLabel : "";
            lockSummaryLabel = lockSummaryLabel != null ? lockSummaryLabel : "";
        }
    }

    /**
     * Thermal smelting stations: Furnace, Blast Furnace, and Smoker.
     */
    record Smelting(
        boolean lit,
        float litProgress,
        float burnProgress,
        boolean resultReady,
        String resultName,
        int resultCount,
        String stationSubtitle
    ) implements ContainerStationModel {
        public Smelting {
            litProgress = Math.max(0f, Math.min(1f, litProgress));
            burnProgress = Math.max(0f, Math.min(1f, burnProgress));
            resultName = resultName != null ? resultName : "";
            stationSubtitle = stationSubtitle != null ? stationSubtitle : "";
        }
    }

    /**
     * Alchemical Brewing Stand with blaze-powder fuel bar, brewing countdown, and 3 potion slots.
     */
    record Brewing(
        int fuel,
        int totalFuel,
        int brewTicks,
        int totalBrewTicks,
        boolean brewingActive,
        String statusLabel
    ) implements ContainerStationModel {
        public Brewing {
            totalFuel = Math.max(1, totalFuel);
            fuel = Math.max(0, Math.min(totalFuel, fuel));
            totalBrewTicks = Math.max(1, totalBrewTicks);
            brewTicks = Math.max(0, Math.min(totalBrewTicks, brewTicks));
            statusLabel = statusLabel != null ? statusLabel : "";
        }

        public float fuelFraction() {
            return (float) fuel / (float) totalFuel;
        }

        public float brewProgress() {
            if (!brewingActive || brewTicks <= 0) {
                return 0f;
            }
            return Math.max(0f, Math.min(1f, 1f - ((float) brewTicks / (float) totalBrewTicks)));
        }
    }

    /**
     * Anvil repair &amp; rename workstation.
     */
    record Anvil(
        boolean hasInput,
        boolean hasOutput,
        boolean hasError,
        int cost,
        boolean tooExpensive,
        boolean affordable,
        String costText,
        String resultName
    ) implements ContainerStationModel {
        public Anvil {
            costText = costText != null ? costText : "";
            resultName = resultName != null ? resultName : "";
        }
    }

    /**
     * Smithing Table with template/base/addition slots and live 3D Armor Stand preview.
     */
    record Smithing(
        boolean hasError,
        boolean hasOutput,
        String resultName,
        String guidanceText
    ) implements ContainerStationModel {
        public Smithing {
            resultName = resultName != null ? resultName : "";
            guidanceText = guidanceText != null ? guidanceText : "";
        }
    }

    /**
     * Enchanting Table with live 3D book lectern and 3 enchantment tier offer cards.
     */
    record Enchanting(
        int lapisCount,
        int playerLevel,
        boolean infiniteMaterials,
        java.util.List<EnchantOffer> offers
    ) implements ContainerStationModel {
        public Enchanting {
            offers = offers != null ? java.util.List.copyOf(offers) : java.util.List.of();
        }
    }

    record EnchantOffer(
        int tierIndex,
        int cost,
        int lapisRequired,
        String clueTitle,
        String runeFlavor,
        boolean present,
        boolean available,
        boolean hovered
    ) {
        public EnchantOffer {
            clueTitle = clueTitle != null ? clueTitle : "";
            runeFlavor = runeFlavor != null ? runeFlavor : "";
        }
    }

    /**
     * Grindstone repair &amp; disenchant workstation.
     */
    record Grindstone(
        boolean hasError,
        boolean hasOutput,
        String resultName,
        String statusHint
    ) implements ContainerStationModel {
        public Grindstone {
            resultName = resultName != null ? resultName : "";
            statusHint = statusHint != null ? statusHint : "";
        }
    }

    /**
     * Stonecutter scrollable recipe grid &amp; output pedestal.
     */
    record Stonecutter(
        int totalRecipes,
        int selectedIndex,
        int startIndex,
        int visibleSlots,
        int hoveredTileIndex,
        boolean canScroll,
        float scrollFraction,
        boolean hasOutput,
        String resultName
    ) implements ContainerStationModel {
        public Stonecutter {
            scrollFraction = Math.max(0f, Math.min(1f, scrollFraction));
            resultName = resultName != null ? resultName : "";
        }
    }

    /**
     * Loom live 3D banner showcase &amp; scrollable pattern selector grid.
     */
    record Loom(
        int totalPatterns,
        int selectedPatternIndex,
        int startRow,
        int visiblePatterns,
        int hoveredTileIndex,
        boolean displayPatterns,
        boolean hasMaxPatterns,
        boolean hasBannerPreview,
        boolean hasOutput,
        boolean canScroll,
        float scrollFraction,
        String statusHint
    ) implements ContainerStationModel {
        public Loom {
            scrollFraction = Math.max(0f, Math.min(1f, scrollFraction));
            statusHint = statusHint != null ? statusHint : "";
        }
    }

    /**
     * Cartography Table live map preview (view / zoom / copy / lock / locked-error).
     */
    record Cartography(
        MapMode mode,
        boolean hasMap,
        boolean hasOutput,
        String scaleBadge,
        String actionLabel,
        String resultName
    ) implements ContainerStationModel {
        public Cartography {
            mode = mode != null ? mode : MapMode.EMPTY;
            scaleBadge = scaleBadge != null ? scaleBadge : "";
            actionLabel = actionLabel != null ? actionLabel : "";
            resultName = resultName != null ? resultName : "";
        }

        public enum MapMode {
            EMPTY,
            VIEW,
            ZOOM,
            COPY,
            LOCK,
            LOCKED_ERROR
        }
    }

    /**
     * Beacon power matrix (Tier 1–3 primary effects + Tier 4 secondary power + payment/confirm/cancel).
     */
    record Beacon(
        int pyramidTier,
        boolean hasPayment,
        boolean canConfirm,
        boolean confirmHovered,
        boolean cancelHovered,
        java.util.List<BeaconEffectButton> primaryButtons,
        java.util.List<BeaconEffectButton> secondaryButtons
    ) implements ContainerStationModel {
        public Beacon {
            pyramidTier = Math.max(0, Math.min(4, pyramidTier));
            primaryButtons = primaryButtons != null ? java.util.List.copyOf(primaryButtons) : java.util.List.of();
            secondaryButtons = secondaryButtons != null ? java.util.List.copyOf(secondaryButtons) : java.util.List.of();
        }
    }

    record BeaconEffectButton(
        int index,
        int requiredTier,
        String label,
        boolean unlocked,
        boolean selected,
        boolean hovered
    ) {
        public BeaconEffectButton {
            label = label != null ? label : "";
        }
    }

    /**
     * Villager &amp; Wandering Trader workstation with scrollable Left Wing Trade Ledger,
     * villager progression rail, and Pay1 / Pay2 -> Result trading desk.
     */
    record Merchant(
        int traderLevel,
        boolean showProgressBar,
        float xpProgress,
        float futureXpProgress,
        String levelLabel,
        int totalOffers,
        int scrollOffset,
        int selectedOfferIndex,
        int hoveredRowIndex,
        boolean canScroll,
        float scrollFraction,
        boolean selectedOutOfStock,
        boolean hasOutput,
        String resultName,
        java.util.List<MerchantOfferRow> visibleOffers
    ) implements ContainerStationModel {
        public Merchant {
            traderLevel = Math.max(0, Math.min(5, traderLevel));
            xpProgress = Math.max(0f, Math.min(1f, xpProgress));
            futureXpProgress = Math.max(0f, Math.min(1f - xpProgress, futureXpProgress));
            levelLabel = levelLabel != null ? levelLabel : "";
            scrollFraction = Math.max(0f, Math.min(1f, scrollFraction));
            resultName = resultName != null ? resultName : "";
            visibleOffers = visibleOffers != null ? java.util.List.copyOf(visibleOffers) : java.util.List.of();
        }
    }

    record MerchantOfferRow(
        int offerIndex,
        boolean selected,
        boolean hovered,
        boolean outOfStock,
        boolean hasCostB,
        boolean discounted,
        String baseCostAText,
        String finalCostAText
    ) {
        public MerchantOfferRow {
            baseCostAText = baseCostAText != null ? baseCostAText : "";
            finalCostAText = finalCostAText != null ? finalCostAText : "";
        }
    }

    /**
     * Mount inventory studio shared by Equine mounts (Horse, Donkey, Mule, Llama, Camel) and
     * Nautilus mounts: live 3D mount stage, conditional Saddle/Armor rig, live stats, and
     * optional 3xN saddlebag cargo grid.
     */
    record Mount(
        boolean nautilus,
        boolean hasSaddleSlot,
        boolean hasArmorSlot,
        boolean saddleEquipped,
        boolean armorEquipped,
        boolean tamed,
        int chestColumns,
        int chestUsedSlots,
        int chestTotalSlots,
        int health,
        int maxHealth,
        int armorValue,
        String primaryStatLabel,
        String primaryStatValue,
        String secondaryStatLabel,
        String secondaryStatValue
    ) implements ContainerStationModel {
        public Mount {
            chestColumns = Math.max(0, Math.min(5, chestColumns));
            chestTotalSlots = Math.max(0, chestTotalSlots);
            chestUsedSlots = Math.max(0, Math.min(chestTotalSlots, chestUsedSlots));
            maxHealth = Math.max(1, maxHealth);
            health = Math.max(0, Math.min(maxHealth, health));
            armorValue = Math.max(0, armorValue);
            primaryStatLabel = primaryStatLabel != null ? primaryStatLabel : "";
            primaryStatValue = primaryStatValue != null ? primaryStatValue : "";
            secondaryStatLabel = secondaryStatLabel != null ? secondaryStatLabel : "";
            secondaryStatValue = secondaryStatValue != null ? secondaryStatValue : "";
        }
    }

    /**
     * Creative Mode full-canvas Spatial Studio with vertical category navigation rail, 5x9
     * scrollable item catalog, chromeless CJK IME search bar, Saved Hotbars hints, and Survival
     * Inventory tab with 3D player rig + destroy trash well.
     */
    record Creative(
        CreativeTabMode tabMode,
        String activeTabTitle,
        int selectedTabIndex,
        int hoveredTabIndex,
        int totalItems,
        int visibleCategorySeparatorIndex,
        boolean canScroll,
        float scrollFraction,
        boolean destroyHovered,
        String helperBannerText,
        java.util.List<CreativeTabEntry> tabs,
        boolean canScrollTabs,
        float tabScrollFraction
    ) implements ContainerStationModel {
        public Creative(
            CreativeTabMode tabMode,
            String activeTabTitle,
            int selectedTabIndex,
            int hoveredTabIndex,
            int totalItems,
            int visibleCategorySeparatorIndex,
            boolean canScroll,
            float scrollFraction,
            boolean destroyHovered,
            String helperBannerText,
            java.util.List<CreativeTabEntry> tabs
        ) {
            this(
                tabMode,
                activeTabTitle,
                selectedTabIndex,
                hoveredTabIndex,
                totalItems,
                visibleCategorySeparatorIndex,
                canScroll,
                scrollFraction,
                destroyHovered,
                helperBannerText,
                tabs,
                false,
                0f
            );
        }

        public Creative {
            tabMode = tabMode != null ? tabMode : CreativeTabMode.CATEGORY;
            activeTabTitle = activeTabTitle != null ? activeTabTitle : "";
            scrollFraction = Math.max(0f, Math.min(1f, scrollFraction));
            tabScrollFraction = Math.max(0f, Math.min(1f, tabScrollFraction));
            helperBannerText = helperBannerText != null ? helperBannerText : "";
            tabs = tabs != null ? java.util.List.copyOf(tabs) : java.util.List.of();
        }

        public enum CreativeTabMode {
            CATEGORY,
            SEARCH,
            HOTBAR,
            INVENTORY
        }
    }

    record CreativeTabEntry(
        int index,
        String label,
        Creative.CreativeTabMode mode,
        boolean selected,
        boolean hovered
    ) {
        public CreativeTabEntry {
            label = label != null ? label : "";
            mode = mode != null ? mode : Creative.CreativeTabMode.CATEGORY;
        }
    }
}
