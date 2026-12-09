package io.github.richasy.hearthharvest.content.fishing;

import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.config.HearthConfig;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.core.AnglerJournalCalculator;
import io.github.richasy.hearthharvest.core.CollectionPityCalculator;
import io.github.richasy.hearthharvest.core.FishingLootCalculator;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Server + client-safe coordinator for Angler's Field Guide stamps, clues, curios, and milestones. */
public final class AnglerJournalService {
    private AnglerJournalService() {}

    public static AnglerJournalData getData(Player player) {
        if (player == null || AnglerJournalAttachment.ANGLER_JOURNAL == null) {
            return AnglerJournalData.EMPTY;
        }
        return player.getAttachedOrElse(AnglerJournalAttachment.ANGLER_JOURNAL, AnglerJournalData.EMPTY);
    }

    public static AnglerJournalCalculator.JournalSummary summarize(Player player) {
        AnglerJournalData data = getData(player);
        return AnglerJournalCalculator.summarize(data.speciesMap(), data.orderedCurios().size());
    }

    /** Lists species IDs whose habitat clue has not yet been discovered by {@code player}. */
    public static List<String> undiscoveredClueSpecies(Player player) {
        AnglerJournalData data = getData(player);
        List<String> list = new ArrayList<>();
        for (FishSpeciesDef def : FishSpeciesCatalog.all()) {
            if (!data.hasClue(def.id())) {
                list.add(def.id());
            }
        }
        return list;
    }

    /** Records a caught fish; returns true if it was a new species OR broke the player's length record. */
    public static boolean recordCatch(ServerPlayer player, FishRecord record) {
        if (player == null || record == null || AnglerJournalAttachment.ANGLER_JOURNAL == null) {
            return false;
        }
        AnglerJournalData before = getData(player);
        var prevProgress = before.progressFor(record.speciesId());
        boolean isNewSpecies = !prevProgress.caught();
        boolean isNewRecord = record.lengthCm() > prevProgress.bestLengthCm();
        AnglerJournalData after = before.withCatch(record);
        player.setAttached(AnglerJournalAttachment.ANGLER_JOURNAL, after);
        if (isNewSpecies) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.55F, 1.35F);
        }
        return isNewSpecies || isNewRecord;
    }

    /** Marks a species as home-bred inside a player's private Ecology Pond or Aquaculture Cage. */
    public static boolean recordHomeBred(ServerPlayer player, String speciesId) {
        if (player == null || speciesId == null || speciesId.isBlank() || AnglerJournalAttachment.ANGLER_JOURNAL == null) {
            return false;
        }
        AnglerJournalData before = getData(player);
        if (before.progressFor(speciesId).homeBred()) {
            return false;
        }
        player.setAttached(AnglerJournalAttachment.ANGLER_JOURNAL, before.withHomeBred(speciesId));
        player.sendOverlayMessage(Component.translatable(
            "hearthharvest.angler_journal.home_bred",
            speciesDisplayName(speciesId)
        ).withStyle(ChatFormatting.AQUA));
        return true;
    }

    /** Unlocks a species habitat clue (typically from opening a Drift Bottle). */
    public static boolean unlockClue(ServerPlayer player, String speciesId) {
        if (player == null || speciesId == null || speciesId.isBlank() || AnglerJournalAttachment.ANGLER_JOURNAL == null) {
            return false;
        }
        AnglerJournalData before = getData(player);
        if (before.hasClue(speciesId)) {
            return false;
        }
        player.setAttached(AnglerJournalAttachment.ANGLER_JOURNAL, before.withClue(speciesId));
        return true;
    }

    /** Records discovery of one of the 10 tracked seabed curios/pearls. */
    public static boolean recordCurio(ServerPlayer player, String curioItemId) {
        if (player == null || !FishingItemHelper.isTrackedCurio(curioItemId) || AnglerJournalAttachment.ANGLER_JOURNAL == null) {
            return false;
        }
        AnglerJournalData before = getData(player);
        if (before.hasCurio(curioItemId)) {
            return false;
        }
        player.setAttached(AnglerJournalAttachment.ANGLER_JOURNAL, before.withCurio(curioItemId));
        return true;
    }

    /** Rolls a Pearl Oyster blind-box honoring the player's persisted soft-pity streak. */
    public static FishingLootCalculator.PearlShuckOutcome rollPearlOysterForPlayer(
        @Nullable ServerPlayer player,
        float roll01,
        int fortuneLevel
    ) {
        HearthConfig.FishingConfig cfg = HearthConfigLoader.current().fishing();
        AnglerJournalData data = player != null ? getData(player) : AnglerJournalData.EMPTY;
        CollectionPityCalculator.PearlPityOutcome res = CollectionPityCalculator.rollPearlOysterWithPity(
            roll01,
            fortuneLevel,
            data.pityState(),
            data.curioSet(),
            cfg.enableBlindBoxPity() && player != null,
            cfg.blindBoxPityThreshold()
        );
        if (player != null && AnglerJournalAttachment.ANGLER_JOURNAL != null) {
            player.setAttached(AnglerJournalAttachment.ANGLER_JOURNAL, data.withPityState(res.nextState()));
        }
        return res.outcome();
    }

    /**
     * Rolls crate loot combining thematic supply slots with a per-player non-repeating shuffle-bag
     * and soft-pity guarantee for the mystery blind-box slot.
     */
    public static List<FishingLootCalculator.BlindBoxDrop> rollCrateLootForPlayer(
        @Nullable ServerPlayer player,
        String crateId,
        float roll1,
        float roll2,
        float rollMystery
    ) {
        List<FishingLootCalculator.BlindBoxDrop> base = new ArrayList<>(
            FishingLootCalculator.rollCrateLoot(crateId, roll1, roll2, rollMystery)
        );
        HearthConfig.FishingConfig cfg = HearthConfigLoader.current().fishing();
        if (player == null || !cfg.enableBlindBoxPity() || base.isEmpty()) {
            return List.copyOf(base);
        }
        AnglerJournalData data = getData(player);
        CollectionPityCalculator.CratePityOutcome res = CollectionPityCalculator.rollCrateMysteryWithPity(
            crateId,
            rollMystery,
            data.pityState(),
            data.curioSet(),
            true,
            cfg.blindBoxPityThreshold()
        );
        base.set(base.size() - 1, res.mysteryDrop());
        if (AnglerJournalAttachment.ANGLER_JOURNAL != null) {
            player.setAttached(AnglerJournalAttachment.ANGLER_JOURNAL, data.withPityState(res.nextState()));
        }
        return List.copyOf(base);
    }

    /** Computes the player's effective rare fish variant probability including soft pity. */
    public static float effectiveVariantChanceForPlayer(@Nullable ServerPlayer player, float baseChance) {
        HearthConfig.FishingConfig cfg = HearthConfigLoader.current().fishing();
        if (player == null || !cfg.enableBlindBoxPity()) {
            return baseChance;
        }
        int dry = getData(player).pityState().variantDryStreak();
        return CollectionPityCalculator.effectiveRareVariantChance(baseChance, dry, true, cfg.blindBoxPityThreshold());
    }

    /** Updates the player's rare fish variant dry-streak counter after landing a catch. */
    public static void recordCatchVariantPity(@Nullable ServerPlayer player, FishVariant variant) {
        if (player == null || AnglerJournalAttachment.ANGLER_JOURNAL == null) {
            return;
        }
        AnglerJournalData data = getData(player);
        CollectionPityCalculator.PityState next = CollectionPityCalculator.recordVariantCatch(data.pityState(), variant);
        player.setAttached(AnglerJournalAttachment.ANGLER_JOURNAL, data.withPityState(next));
    }

    /** Selects a dredge haul item prioritizing curios not yet recorded in the player's journal. */
    public static String pickDredgeHaulForPlayer(@Nullable ServerPlayer player, List<String> pool, float roll01) {
        HearthConfig.FishingConfig cfg = HearthConfigLoader.current().fishing();
        Set<String> collected = player != null ? getData(player).curioSet() : Set.of();
        return CollectionPityCalculator.pickDredgeWithUncollectedPriority(pool, collected, roll01, cfg.enableBlindBoxPity());
    }

    /** Resolves a localized display name for any cataloged fish species ID. */
    public static Component speciesDisplayName(String speciesId) {
        if (speciesId == null || speciesId.isBlank()) {
            return Component.literal("Fish");
        }
        int colon = speciesId.indexOf(':');
        String ns = colon > 0 ? speciesId.substring(0, colon) : "hearthharvest";
        String path = colon > 0 ? speciesId.substring(colon + 1) : speciesId;
        return Component.translatable("item." + ns + "." + path);
    }
}
