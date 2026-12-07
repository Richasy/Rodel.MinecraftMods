package io.github.richasy.rodel.ui.screens.container;

import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Provider-agnostic pure-Java presentation model for the pluggable Left Wing catalog docked
 * inside Rodel's Spatial Field Studio containers.
 *
 * <p>Currently populated by {@code VanillaRecipeBookCatalogProvider} and designed so a future
 * Rodel JEI-style item/recipe guide can drop in behind {@code ContainerCatalogProvider} without
 * modifying layout, painter, or container screen code.
 */
public record SideCatalogState(
    String providerId,
    String title,
    IconId icon,
    boolean visible,
    boolean narrowMode,
    String searchQuery,
    String searchPlaceholder,
    boolean supportsFilterToggle,
    boolean filterActive,
    String filterLabel,
    String filterTooltip,
    int currentPage,
    int totalPages,
    boolean hasPrevPage,
    boolean hasNextPage,
    List<CatalogTab> tabs,
    List<CatalogEntry> entries,
    @Nullable CatalogOverlayState overlay
) {
    public static final SideCatalogState HIDDEN = new SideCatalogState(
        "none",
        "",
        IconId.BOOK_OPEN,
        false,
        false,
        "",
        "",
        false,
        false,
        "",
        "",
        0,
        0,
        false,
        false,
        List.of(),
        List.of(),
        null
    );

    public SideCatalogState {
        providerId = providerId != null ? providerId : "none";
        title = title != null ? title : "";
        icon = icon != null ? icon : IconId.BOOK_OPEN;
        searchQuery = searchQuery != null ? searchQuery : "";
        searchPlaceholder = searchPlaceholder != null ? searchPlaceholder : "";
        filterLabel = filterLabel != null ? filterLabel : "";
        filterTooltip = filterTooltip != null ? filterTooltip : "";
        tabs = tabs != null ? List.copyOf(tabs) : List.of();
        entries = entries != null ? List.copyOf(entries) : List.of();
    }

    /**
     * Projection of one horizontal category tab along the top of the catalog wing.
     */
    public record CatalogTab(
        int tabIndex,
        String label,
        Rect rectLogical,
        boolean selected,
        boolean hovered
    ) {
        public CatalogTab {
            label = label != null ? label : "";
            rectLogical = rectLogical != null ? rectLogical : Rect.ZERO;
        }
    }

    /**
     * Projection of one visible catalog tile in the spacious 5x4 grid.
     */
    public record CatalogEntry(
        int entryIndex,
        Rect rectLogical,
        boolean available,
        boolean hasSubEntries,
        boolean bookmarked,
        boolean hovered
    ) {
        public CatalogEntry {
            rectLogical = rectLogical != null ? rectLogical : Rect.ZERO;
        }
    }

    /**
     * Projection of one option cell inside a floating variant/recipe detail popover.
     */
    public record CatalogOverlayEntry(
        int index,
        float xGui,
        float yGui,
        float widthGui,
        float heightGui,
        boolean available,
        boolean hovered
    ) {}

    /**
     * Projection of an active floating popover above the catalog grid (e.g. multi-variant
     * recipe selector or future quick recipe preview).
     */
    public record CatalogOverlayState(
        Rect boundsGui,
        List<CatalogOverlayEntry> variants
    ) {
        public CatalogOverlayState {
            variants = variants != null ? List.copyOf(variants) : List.of();
        }
    }
}
