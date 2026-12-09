package io.github.richasy.hearthharvest.content.culinary;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Immutable player-attached Taste Journal ({@code 味蕾手账}) snapshot persisting every unique
 * culinary item tasted by the player in discovery order.
 */
public final class TasteJournalData {
    public static final TasteJournalData EMPTY = new TasteJournalData(List.of());

    public static final Codec<TasteJournalData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Identifier.CODEC.listOf().optionalFieldOf("tasted_foods", List.of()).forGetter(TasteJournalData::orderedTastedFoods)
    ).apply(instance, TasteJournalData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, TasteJournalData> STREAM_CODEC = StreamCodec.composite(
        Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()),
        TasteJournalData::orderedTastedFoods,
        TasteJournalData::new
    );

    private final Set<Identifier> tastedSet;
    private final List<Identifier> orderedList;

    public TasteJournalData(List<Identifier> foods) {
        LinkedHashSet<Identifier> unique = new LinkedHashSet<>();
        if (foods != null) {
            for (Identifier id : foods) {
                if (id != null) {
                    unique.add(id);
                }
            }
        }
        this.tastedSet = Collections.unmodifiableSet(unique);
        this.orderedList = List.copyOf(unique);
    }

    /** Returns true if the player has already tasted {@code foodId}. */
    public boolean hasTasted(Identifier foodId) {
        return foodId != null && tastedSet.contains(foodId);
    }

    /** Number of distinct qualifying dishes tasted so far. */
    public int uniqueCount() {
        return orderedList.size();
    }

    /** Discovery-ordered immutable list of tasted food identifiers. */
    public List<Identifier> orderedTastedFoods() {
        return orderedList;
    }

    /** Returns a new snapshot containing {@code foodId}, or {@code this} if already recorded. */
    public TasteJournalData withTasted(Identifier foodId) {
        if (foodId == null || tastedSet.contains(foodId)) {
            return this;
        }
        List<Identifier> next = new ArrayList<>(orderedList.size() + 1);
        next.addAll(orderedList);
        next.add(foodId);
        return new TasteJournalData(next);
    }
}
