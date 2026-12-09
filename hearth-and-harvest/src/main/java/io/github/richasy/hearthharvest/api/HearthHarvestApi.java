package io.github.richasy.hearthharvest.api;

import net.minecraft.resources.Identifier;

/**
 * Stable public entrypoint constants and identifier factories for Hearth & Harvest add-ons.
 */
public final class HearthHarvestApi {
    /** Canonical mod identifier. */
    public static final String MOD_ID = "hearthharvest";

    private HearthHarvestApi() {}

    /**
     * Creates a namespaced {@link Identifier} under the {@value #MOD_ID} namespace.
     *
     * @param path resource path within Hearth & Harvest
     * @return namespaced identifier
     */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
