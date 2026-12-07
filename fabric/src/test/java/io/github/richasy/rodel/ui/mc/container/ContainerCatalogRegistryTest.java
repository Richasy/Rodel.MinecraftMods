package io.github.richasy.rodel.ui.mc.container;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ContainerCatalogRegistryTest {
    @Test
    void higherPriorityFactoryOverridesVanillaRecipeBookAndUnregisterRestoresOrder() {
        List<ContainerCatalogProvider.Factory> initial = ContainerCatalogRegistry.registeredFactories();
        assertFalse(initial.isEmpty(), "Expected default VanillaRecipeBookCatalogProvider factory");
        assertEquals(VanillaRecipeBookCatalogProvider.PROVIDER_ID, initial.getFirst().id());
        assertEquals(0, initial.getFirst().priority());

        String customId = "rodel_jei_test_stub";
        ContainerCatalogProvider.Factory jeiStub = new ContainerCatalogProvider.Factory() {
            @Override
            public String id() {
                return customId;
            }

            @Override
            public int priority() {
                return 100;
            }

            @Override
            public @Nullable ContainerCatalogProvider create(AbstractContainerScreen<?> screen) {
                return null;
            }
        };

        try {
            ContainerCatalogRegistry.registerFactory(jeiStub);
            List<ContainerCatalogProvider.Factory> withJei = ContainerCatalogRegistry.registeredFactories();
            assertEquals(customId, withJei.getFirst().id());
            assertEquals(100, withJei.getFirst().priority());

            // Re-registering the same id replaces the entry without duplicating it.
            ContainerCatalogProvider.Factory updatedStub = new ContainerCatalogProvider.Factory() {
                @Override
                public String id() {
                    return customId;
                }

                @Override
                public int priority() {
                    return 250;
                }

                @Override
                public @Nullable ContainerCatalogProvider create(AbstractContainerScreen<?> screen) {
                    return null;
                }
            };
            ContainerCatalogRegistry.registerFactory(updatedStub);
            List<ContainerCatalogProvider.Factory> replaced = ContainerCatalogRegistry.registeredFactories();
            long count = replaced.stream().filter(f -> f.id().equals(customId)).count();
            assertEquals(1L, count, "Duplicate factory id must replace existing entry");
            assertEquals(250, replaced.getFirst().priority());
        } finally {
            assertTrue(ContainerCatalogRegistry.unregisterFactory(customId));
        }

        List<ContainerCatalogProvider.Factory> restored = ContainerCatalogRegistry.registeredFactories();
        assertEquals(VanillaRecipeBookCatalogProvider.PROVIDER_ID, restored.getFirst().id());
    }
}
