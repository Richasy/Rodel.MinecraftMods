package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Pure-Java presentation state for the Single Biome customizer replacing vanilla
 * {@code CreateBuffetWorldScreen}.
 */
public final class CreateBuffetWorldState {
    public static final String ALL_NAMESPACES = "__all__";

    public record BiomeEntry(String id, String name, String namespace) {
        public BiomeEntry {
            id = id != null ? id : "";
            name = name != null ? name : "";
            namespace = namespace != null ? namespace : "minecraft";
        }

        public boolean matches(String namespaceFilter, String query) {
            if (!ALL_NAMESPACES.equals(namespaceFilter) && !namespace.equals(namespaceFilter)) {
                return false;
            }
            if (query == null || query.isBlank()) {
                return true;
            }
            String q = query.trim().toLowerCase(Locale.ROOT);
            return name.toLowerCase(Locale.ROOT).contains(q)
                || id.toLowerCase(Locale.ROOT).contains(q)
                || namespace.toLowerCase(Locale.ROOT).contains(q);
        }
    }

    public record Strings(
        String eyebrow,
        String title,
        String backLabel,
        String cancelLabel,
        String doneLabel,
        String allNamespacesLabel,
        String searchPlaceholder,
        String selectedPrefix,
        String emptyTitle,
        String emptyDesc
    ) {
        public static Strings englishDefaults() {
            return new Strings(
                "Single Biome Generator",
                "Single Biome Customization",
                "Back",
                "Cancel",
                "Done",
                "All Sources",
                "Search biomes by name or ID…",
                "Selected: ",
                "No Matching Biomes",
                "Try a different biome name or clear the source filter."
            );
        }
    }

    private final List<BiomeEntry> biomes;
    private final List<String> namespaces;
    private final Signal<String> selectedNamespace = new Signal<>(ALL_NAMESPACES);
    private final Signal<String> searchQuery = new Signal<>("");
    private final Signal<String> selectedBiomeId;
    private final Strings strings;
    private final @Nullable Consumer<String> onApplyBiome;
    private final @Nullable Runnable onCancel;
    private @Nullable Runnable viewSyncHook;

    public CreateBuffetWorldState(
        List<BiomeEntry> biomes,
        @Nullable String initialSelectedBiomeId,
        Strings strings,
        @Nullable Consumer<String> onApplyBiome,
        @Nullable Runnable onCancel
    ) {
        this.biomes = biomes != null ? List.copyOf(biomes) : List.of();
        Set<String> ns = new LinkedHashSet<>();
        for (BiomeEntry b : this.biomes) {
            ns.add(b.namespace());
        }
        this.namespaces = List.copyOf(ns);
        this.selectedBiomeId = new Signal<>(initialSelectedBiomeId != null ? initialSelectedBiomeId : "");
        this.strings = Objects.requireNonNull(strings, "strings");
        this.onApplyBiome = onApplyBiome;
        this.onCancel = onCancel;
    }

    public List<BiomeEntry> biomes() {
        return biomes;
    }

    public List<String> namespaces() {
        return namespaces;
    }

    public Signal<String> selectedNamespace() {
        return selectedNamespace;
    }

    public Signal<String> searchQuery() {
        return searchQuery;
    }

    public Signal<String> selectedBiomeId() {
        return selectedBiomeId;
    }

    public Strings strings() {
        return strings;
    }

    public List<BiomeEntry> filteredBiomes() {
        String ns = selectedNamespace.get();
        String q = searchQuery.get();
        return biomes.stream().filter(b -> b.matches(ns, q)).toList();
    }

    public @Nullable BiomeEntry selectedBiome() {
        String id = selectedBiomeId.get();
        if (id.isEmpty()) {
            return null;
        }
        for (BiomeEntry b : biomes) {
            if (b.id().equals(id)) {
                return b;
            }
        }
        return null;
    }

    public void setViewSyncHook(@Nullable Runnable hook) {
        this.viewSyncHook = hook;
    }

    public void syncView() {
        if (viewSyncHook != null) {
            viewSyncHook.run();
        }
    }

    public void selectBiome(String biomeId) {
        selectedBiomeId.set(biomeId);
        syncView();
    }

    public void updateNamespace(String namespace) {
        selectedNamespace.set(namespace != null ? namespace : ALL_NAMESPACES);
        syncView();
    }

    public void updateSearchQuery(String query) {
        searchQuery.set(query != null ? query : "");
        syncView();
    }

    public void invokeDone() {
        String id = selectedBiomeId.get();
        if (id != null && !id.isBlank() && onApplyBiome != null) {
            onApplyBiome.accept(id);
        }
    }

    public void invokeCancel() {
        if (onCancel != null) {
            onCancel.run();
        }
    }
}
