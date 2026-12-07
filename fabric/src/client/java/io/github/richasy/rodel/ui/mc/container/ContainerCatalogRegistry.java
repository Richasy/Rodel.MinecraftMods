package io.github.richasy.rodel.ui.mc.container;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Global priority-ordered registry resolving the active {@link ContainerCatalogProvider} for any
 * Rodel container screen.
 *
 * <p>Pre-registers {@link VanillaRecipeBookCatalogProvider#FACTORY} at priority {@code 0}. Future
 * Rodel JEI-style catalog implementations register a higher-priority {@link ContainerCatalogProvider.Factory}
 * to replace the vanilla Recipe Book across all Rodel container screens without modifying screen
 * classes.
 */
public final class ContainerCatalogRegistry {
    private static final List<ContainerCatalogProvider.Factory> FACTORIES = new ArrayList<>();

    static {
        registerFactory(VanillaRecipeBookCatalogProvider.FACTORY);
    }

    private ContainerCatalogRegistry() {}

    public static synchronized void registerFactory(ContainerCatalogProvider.Factory factory) {
        Objects.requireNonNull(factory, "factory");
        FACTORIES.removeIf(existing -> existing.id().equals(factory.id()));
        FACTORIES.add(factory);
        FACTORIES.sort(Comparator.comparingInt(ContainerCatalogProvider.Factory::priority).reversed());
    }

    public static synchronized boolean unregisterFactory(String id) {
        Objects.requireNonNull(id, "id");
        return FACTORIES.removeIf(existing -> existing.id().equals(id));
    }

    public static synchronized List<ContainerCatalogProvider.Factory> registeredFactories() {
        return List.copyOf(FACTORIES);
    }

    public static synchronized @Nullable ContainerCatalogProvider createFor(AbstractContainerScreen<?> screen) {
        Objects.requireNonNull(screen, "screen");
        for (ContainerCatalogProvider.Factory factory : FACTORIES) {
            ContainerCatalogProvider provider = factory.create(screen);
            if (provider != null) {
                return provider;
            }
        }
        return null;
    }
}
