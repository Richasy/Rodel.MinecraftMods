package io.github.richasy.rodel.buildsim.core.model;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Searchable architectural block palette item populated from the live Minecraft block registry on
 * the client or from curated defaults in pure-Java tests.
 */
public record BlockCatalogEntry(
    String blockId,
    String displayName,
    BlockCategory category,
    int swatchArgb,
    String searchTokens
) {
    public BlockCatalogEntry {
        Objects.requireNonNull(blockId, "blockId");
        displayName = displayName != null && !displayName.isBlank() ? displayName : blockId;
        Objects.requireNonNull(category, "category");
        searchTokens = (searchTokens != null ? searchTokens : "").toLowerCase(Locale.ROOT);
    }

    public boolean matchesQuery(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return true;
        }
        String trimmed = rawQuery.trim().toLowerCase(Locale.ROOT);
        String hayName = displayName.toLowerCase(Locale.ROOT);
        String hayId = blockId.toLowerCase(Locale.ROOT);
        int len = trimmed.length();
        int i = 0;
        while (i < len) {
            while (i < len && Character.isWhitespace(trimmed.charAt(i))) {
                i++;
            }
            int start = i;
            while (i < len && !Character.isWhitespace(trimmed.charAt(i))) {
                i++;
            }
            if (start < i) {
                String term = trimmed.substring(start, i);
                if (!hayName.contains(term) && !hayId.contains(term) && !searchTokens.contains(term)) {
                    return false;
                }
            }
        }
        return true;
    }

    public BlockStateSpec defaultState() {
        return BlockStateSpec.of(blockId);
    }

    public static List<BlockCatalogEntry> curatedDefaults() {
        return List.of(
            new BlockCatalogEntry("minecraft:stone_bricks", "Stone Bricks", BlockCategory.STONE, 0xFF7D7D7D, "stone brick wall foundation"),
            new BlockCatalogEntry("minecraft:stripped_spruce_log", "Stripped Spruce Log", BlockCategory.WOOD, 0xFF6B5036, "spruce log wood pillar timber"),
            new BlockCatalogEntry("minecraft:spruce_log", "Spruce Log", BlockCategory.WOOD, 0xFF3E2916, "spruce log wood beam timber"),
            new BlockCatalogEntry("minecraft:oak_planks", "Oak Planks", BlockCategory.WOOD, 0xFFA2824E, "oak planks floor wall wood"),
            new BlockCatalogEntry("minecraft:spruce_planks", "Spruce Planks", BlockCategory.WOOD, 0xFF725430, "spruce planks wall wood"),
            new BlockCatalogEntry("minecraft:deepslate_tile_stairs", "Deepslate Tile Stairs", BlockCategory.ROOF, 0xFF37373B, "deepslate tile stairs roof"),
            new BlockCatalogEntry("minecraft:deepslate_tile_slab", "Deepslate Tile Slab", BlockCategory.ROOF, 0xFF3B3B40, "deepslate tile slab ridge roof"),
            new BlockCatalogEntry("minecraft:spruce_stairs", "Spruce Stairs", BlockCategory.ROOF, 0xFF6E5030, "spruce stairs roof"),
            new BlockCatalogEntry("minecraft:spruce_slab", "Spruce Slab", BlockCategory.ROOF, 0xFF6E5030, "spruce slab roof"),
            new BlockCatalogEntry("minecraft:white_concrete", "White Concrete", BlockCategory.STONE, 0xFFCFD5D6, "white concrete plaster stucco wall"),
            new BlockCatalogEntry("minecraft:calcite", "Calcite", BlockCategory.STONE, 0xFFE0E1DD, "calcite plaster white wall"),
            new BlockCatalogEntry("minecraft:cobblestone", "Cobblestone", BlockCategory.STONE, 0xFF7F7F7F, "cobblestone foundation stone"),
            new BlockCatalogEntry("minecraft:glass_pane", "Glass Pane", BlockCategory.GLASS_DOOR, 0xFFB8D8E6, "glass pane window"),
            new BlockCatalogEntry("minecraft:lantern", "Lantern", BlockCategory.LIGHTING, 0xFFE8A948, "lantern light lamp"),
            new BlockCatalogEntry("minecraft:oak_leaves", "Oak Leaves", BlockCategory.NATURE, 0xFF4F7A32, "oak leaves hedge bush garden")
        );
    }
}
