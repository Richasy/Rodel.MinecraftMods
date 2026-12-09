package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

/**
 * Fabric Data Attachment registration storing persistent, death-preserving, target-synced
 * {@link TasteJournalData} directly on players.
 */
public final class TasteJournalAttachment {
    public static AttachmentType<TasteJournalData> TASTE_JOURNAL;

    private TasteJournalAttachment() {}

    public static void register() {
        TASTE_JOURNAL = AttachmentRegistry.create(
            HearthHarvestApi.id("taste_journal"),
            builder -> builder
                .initializer(() -> TasteJournalData.EMPTY)
                .persistent(TasteJournalData.CODEC)
                .copyOnDeath()
                .syncWith(TasteJournalData.STREAM_CODEC, AttachmentSyncPredicate.targetOnly())
        );
    }
}
