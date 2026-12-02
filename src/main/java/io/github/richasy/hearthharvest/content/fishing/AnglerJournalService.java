package io.github.richasy.hearthharvest.content.fishing;

import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;
import io.github.richasy.hearthharvest.core.AnglerJournalCalculator;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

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
