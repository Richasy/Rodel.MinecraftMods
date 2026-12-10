package io.github.richasy.rodel.buildsim.core.grammar;

import io.github.richasy.rodel.buildsim.core.model.BlockPos3i;
import io.github.richasy.rodel.buildsim.core.model.SiteBox;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * Immutable deterministic structural preview produced by a grammar generator. Enforces unique
 * cell coordinates so overlapping elements never silently overwrite each other.
 */
public record GrammarPreview(
    List<CellProposal> proposals,
    SiteBox bounds,
    Map<String, Integer> materialCounts,
    String symmetrySummary,
    String generatorKind,
    Map<String, String> parameterMap
) {
    public GrammarPreview {
        Objects.requireNonNull(proposals, "proposals");
        Set<BlockPos3i> seen = new HashSet<>(proposals.size());
        for (CellProposal proposal : proposals) {
            if (!seen.add(proposal.pos())) {
                throw new IllegalArgumentException("Duplicate cell position in grammar preview: " + proposal.pos());
            }
        }
        proposals = List.copyOf(proposals);
        Objects.requireNonNull(bounds, "bounds");
        materialCounts = Collections.unmodifiableMap(new TreeMap<>(materialCounts != null ? materialCounts : Map.of()));
        Objects.requireNonNull(symmetrySummary, "symmetrySummary");
        Objects.requireNonNull(generatorKind, "generatorKind");
        parameterMap = Collections.unmodifiableMap(new TreeMap<>(parameterMap != null ? parameterMap : Map.of()));
    }

    public static GrammarPreview empty(String generatorKind, SiteBox fallbackBounds) {
        return new GrammarPreview(List.of(), fallbackBounds, Map.of(), "", generatorKind, Map.of());
    }

    public static GrammarPreview fromProposals(
        String generatorKind,
        List<CellProposal> rawProposals,
        SiteBox fallbackBounds
    ) {
        if (rawProposals == null || rawProposals.isEmpty()) {
            return empty(generatorKind, fallbackBounds);
        }
        Map<BlockPos3i, CellProposal> dedup = new java.util.LinkedHashMap<>(rawProposals.size());
        Map<String, Integer> counts = new TreeMap<>();
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (CellProposal p : rawProposals) {
            dedup.put(p.pos(), p);
        }
        List<CellProposal> unique = new java.util.ArrayList<>(dedup.values());
        for (CellProposal p : unique) {
            minX = Math.min(minX, p.pos().x());
            minY = Math.min(minY, p.pos().y());
            minZ = Math.min(minZ, p.pos().z());
            maxX = Math.max(maxX, p.pos().x());
            maxY = Math.max(maxY, p.pos().y());
            maxZ = Math.max(maxZ, p.pos().z());
            counts.merge(p.state().blockId(), 1, Integer::sum);
        }
        SiteBox bounds = new SiteBox(new BlockPos3i(minX, minY, minZ), new BlockPos3i(maxX, maxY, maxZ));
        return new GrammarPreview(unique, bounds, counts, "", generatorKind, Map.of());
    }
}
