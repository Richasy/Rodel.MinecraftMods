package io.github.richasy.hearthharvest.content.fishing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.core.AnglerJournalCalculator;
import io.github.richasy.hearthharvest.core.AnglerJournalCalculator.SpeciesProgress;
import io.github.richasy.hearthharvest.core.CollectionPityCalculator;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Immutable player-attached Angler's Field Guide ({@code 《垂钓博物志》}) snapshot persisting
 * per-species 4-stamp progress, unlocked drift-bottle habitat clues, and collected seabed curios.
 */
public final class AnglerJournalData {
    public static final AnglerJournalData EMPTY = new AnglerJournalData(Map.of(), List.of(), List.of(), CollectionPityCalculator.PityState.EMPTY);

    public static final Codec<SpeciesProgress> PROGRESS_CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.BOOL.optionalFieldOf("caught", false).forGetter(SpeciesProgress::caught),
        Codec.INT.optionalFieldOf("best_cm", 0).forGetter(SpeciesProgress::bestLengthCm),
        Codec.BOOL.optionalFieldOf("rare_variant", false).forGetter(SpeciesProgress::rareVariantUnlocked),
        Codec.BOOL.optionalFieldOf("home_bred", false).forGetter(SpeciesProgress::homeBred)
    ).apply(instance, SpeciesProgress::new));

    public static final Codec<AnglerJournalData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.unboundedMap(Codec.STRING, PROGRESS_CODEC).optionalFieldOf("species", Map.of()).forGetter(AnglerJournalData::speciesMap),
        Codec.STRING.listOf().optionalFieldOf("clues", List.of()).forGetter(AnglerJournalData::orderedClues),
        Codec.STRING.listOf().optionalFieldOf("curios", List.of()).forGetter(AnglerJournalData::orderedCurios),
        Codec.INT.optionalFieldOf("pearl_pity", 0).forGetter(d -> d.pityState().pearlDryStreak()),
        Codec.INT.optionalFieldOf("crate_pity", 0).forGetter(d -> d.pityState().crateDryStreak()),
        Codec.INT.optionalFieldOf("variant_pity", 0).forGetter(d -> d.pityState().variantDryStreak()),
        Codec.STRING.listOf().optionalFieldOf("crate_cycle", List.of()).forGetter(d -> d.pityState().crateCycleDrawn())
    ).apply(instance, (species, clues, curios, pearlPity, cratePity, variantPity, crateCycle) ->
        new AnglerJournalData(species, clues, curios, new CollectionPityCalculator.PityState(pearlPity, cratePity, variantPity, crateCycle))
    ));

    public static final StreamCodec<RegistryFriendlyByteBuf, AnglerJournalData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public AnglerJournalData decode(RegistryFriendlyByteBuf buf) {
            int spCount = buf.readVarInt();
            Map<String, SpeciesProgress> map = new LinkedHashMap<>(spCount);
            for (int i = 0; i < spCount; i++) {
                String key = buf.readUtf(128);
                boolean caught = buf.readBoolean();
                int best = buf.readVarInt();
                boolean rare = buf.readBoolean();
                boolean bred = buf.readBoolean();
                map.put(key, new SpeciesProgress(caught, best, rare, bred));
            }
            int clueCount = buf.readVarInt();
            List<String> clues = new ArrayList<>(clueCount);
            for (int i = 0; i < clueCount; i++) {
                clues.add(buf.readUtf(128));
            }
            int curioCount = buf.readVarInt();
            List<String> curios = new ArrayList<>(curioCount);
            for (int i = 0; i < curioCount; i++) {
                curios.add(buf.readUtf(128));
            }
            int pearlPity = buf.readVarInt();
            int cratePity = buf.readVarInt();
            int variantPity = buf.readVarInt();
            int cycleCount = buf.readVarInt();
            List<String> cycle = new ArrayList<>(cycleCount);
            for (int i = 0; i < cycleCount; i++) {
                cycle.add(buf.readUtf(192));
            }
            return new AnglerJournalData(map, clues, curios, new CollectionPityCalculator.PityState(pearlPity, cratePity, variantPity, cycle));
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, AnglerJournalData data) {
            buf.writeVarInt(data.speciesMap.size());
            for (var entry : data.speciesMap.entrySet()) {
                buf.writeUtf(entry.getKey(), 128);
                SpeciesProgress p = entry.getValue();
                buf.writeBoolean(p.caught());
                buf.writeVarInt(p.bestLengthCm());
                buf.writeBoolean(p.rareVariantUnlocked());
                buf.writeBoolean(p.homeBred());
            }
            buf.writeVarInt(data.orderedClues.size());
            for (String clue : data.orderedClues) {
                buf.writeUtf(clue, 128);
            }
            buf.writeVarInt(data.orderedCurios.size());
            for (String curio : data.orderedCurios) {
                buf.writeUtf(curio, 128);
            }
            CollectionPityCalculator.PityState pity = data.pityState();
            buf.writeVarInt(pity.pearlDryStreak());
            buf.writeVarInt(pity.crateDryStreak());
            buf.writeVarInt(pity.variantDryStreak());
            buf.writeVarInt(pity.crateCycleDrawn().size());
            for (String entry : pity.crateCycleDrawn()) {
                buf.writeUtf(entry, 192);
            }
        }
    };

    private final Map<String, SpeciesProgress> speciesMap;
    private final Set<String> clueSet;
    private final List<String> orderedClues;
    private final Set<String> curioSet;
    private final List<String> orderedCurios;
    private final CollectionPityCalculator.PityState pityState;

    public AnglerJournalData(Map<String, SpeciesProgress> species, List<String> clues, List<String> curios) {
        this(species, clues, curios, CollectionPityCalculator.PityState.EMPTY);
    }

    public AnglerJournalData(
        Map<String, SpeciesProgress> species,
        List<String> clues,
        List<String> curios,
        CollectionPityCalculator.PityState pityState
    ) {
        Map<String, SpeciesProgress> copyMap = new LinkedHashMap<>();
        if (species != null) {
            for (var entry : species.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    copyMap.put(entry.getKey(), entry.getValue());
                }
            }
        }
        this.speciesMap = Collections.unmodifiableMap(copyMap);

        LinkedHashSet<String> uniqueClues = new LinkedHashSet<>();
        if (clues != null) {
            for (String c : clues) {
                if (c != null && !c.isBlank()) {
                    uniqueClues.add(c);
                }
            }
        }
        this.clueSet = Collections.unmodifiableSet(uniqueClues);
        this.orderedClues = List.copyOf(uniqueClues);

        LinkedHashSet<String> uniqueCurios = new LinkedHashSet<>();
        if (curios != null) {
            for (String c : curios) {
                if (c != null && !c.isBlank()) {
                    uniqueCurios.add(c);
                }
            }
        }
        this.curioSet = Collections.unmodifiableSet(uniqueCurios);
        this.orderedCurios = List.copyOf(uniqueCurios);
        this.pityState = pityState == null ? CollectionPityCalculator.PityState.EMPTY : pityState;
    }

    public Map<String, SpeciesProgress> speciesMap() {
        return speciesMap;
    }

    public SpeciesProgress progressFor(String speciesId) {
        return speciesMap.getOrDefault(speciesId, SpeciesProgress.EMPTY);
    }

    public boolean hasClue(String speciesId) {
        return speciesId != null && (clueSet.contains(speciesId) || progressFor(speciesId).caught());
    }

    public List<String> orderedClues() {
        return orderedClues;
    }

    public boolean hasCurio(String curioItemId) {
        return curioItemId != null && curioSet.contains(curioItemId);
    }

    public List<String> orderedCurios() {
        return orderedCurios;
    }

    public Set<String> curioSet() {
        return curioSet;
    }

    public CollectionPityCalculator.PityState pityState() {
        return pityState;
    }

    public AnglerJournalData withPityState(CollectionPityCalculator.PityState nextPity) {
        return new AnglerJournalData(speciesMap, orderedClues, orderedCurios, nextPity);
    }

    public AnglerJournalData withCatch(FishRecord record) {
        if (record == null) {
            return this;
        }
        Map<String, SpeciesProgress> next = new LinkedHashMap<>(speciesMap);
        SpeciesProgress updated = AnglerJournalCalculator.mergeCatch(next.get(record.speciesId()), record);
        next.put(record.speciesId(), updated);
        List<String> nextClues = orderedClues;
        if (!clueSet.contains(record.speciesId())) {
            nextClues = new ArrayList<>(orderedClues);
            nextClues.add(record.speciesId());
        }
        return new AnglerJournalData(next, nextClues, orderedCurios, pityState);
    }

    public AnglerJournalData withHomeBred(String speciesId) {
        if (speciesId == null || speciesId.isBlank()) {
            return this;
        }
        Map<String, SpeciesProgress> next = new LinkedHashMap<>(speciesMap);
        next.put(speciesId, AnglerJournalCalculator.mergeHomeBred(next.get(speciesId)));
        return new AnglerJournalData(next, orderedClues, orderedCurios, pityState);
    }

    public AnglerJournalData withClue(String speciesId) {
        if (speciesId == null || speciesId.isBlank() || clueSet.contains(speciesId)) {
            return this;
        }
        List<String> next = new ArrayList<>(orderedClues.size() + 1);
        next.addAll(orderedClues);
        next.add(speciesId);
        return new AnglerJournalData(speciesMap, next, orderedCurios, pityState);
    }

    public AnglerJournalData withCurio(String curioItemId) {
        if (curioItemId == null || curioItemId.isBlank() || curioSet.contains(curioItemId)) {
            return this;
        }
        List<String> next = new ArrayList<>(orderedCurios.size() + 1);
        next.addAll(orderedCurios);
        next.add(curioItemId);
        return new AnglerJournalData(speciesMap, orderedClues, next, pityState);
    }
}
