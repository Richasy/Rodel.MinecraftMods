package io.github.richasy.rodel.buildsim.core.model;

import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Complete internal ABP v3 engineering document serialized over {@code abp-package/2} +
 * {@code extensions/rodel-buildsim/*} for interoperability with {@code Rodel.MinecraftLauncher}.
 */
public record BuildProjectDocument(
    String projectId,
    String name,
    String description,
    String gameVersion,
    @Nullable Integer dataVersion,
    SiteBox siteBox,
    List<SceneComponent> components,
    List<PlacedCell> cells,
    List<FloorSpec> floors,
    List<MaterialRoleBinding> materialRoles,
    TerrainContract terrainContract,
    List<ModulePort> ports,
    List<HostSlot> hostSlots,
    List<EntityAnchor> entityAnchors,
    List<GrammarOpRecord> grammarOps,
    List<PreservedAbpEntry> preservedEntries,
    Map<String, String> preservedExtensionDescriptors
) {
    public BuildProjectDocument {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(name, "name");
        description = description != null ? description : "";
        Objects.requireNonNull(gameVersion, "gameVersion");
        Objects.requireNonNull(siteBox, "siteBox");
        components = components != null ? List.copyOf(components) : List.of();
        cells = cells != null ? List.copyOf(cells) : List.of();
        floors = floors != null ? List.copyOf(floors) : List.of();
        materialRoles = materialRoles != null ? List.copyOf(materialRoles) : List.of();
        Objects.requireNonNull(terrainContract, "terrainContract");
        ports = ports != null ? List.copyOf(ports) : List.of();
        hostSlots = hostSlots != null ? List.copyOf(hostSlots) : List.of();
        entityAnchors = entityAnchors != null ? List.copyOf(entityAnchors) : List.of();
        grammarOps = grammarOps != null ? List.copyOf(grammarOps) : List.of();
        preservedEntries = preservedEntries != null ? List.copyOf(preservedEntries) : List.of();
        Map<String, String> descCopy = new LinkedHashMap<>();
        if (preservedExtensionDescriptors != null) {
            for (Map.Entry<String, String> entry : preservedExtensionDescriptors.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    descCopy.put(entry.getKey(), entry.getValue());
                }
            }
        }
        preservedExtensionDescriptors = Collections.unmodifiableMap(descCopy);
    }

    public @Nullable PreservedAbpEntry findPreservedEntry(String path) {
        for (PreservedAbpEntry entry : preservedEntries) {
            if (entry.path().equals(path)) {
                return entry;
            }
        }
        return null;
    }
}
