package io.github.richasy.hearthharvest.content.fishing;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

/**
 * Fabric Data Attachment persisting per-player Angler's Field Guide progress with {@code copyOnDeath}
 * and target-scoped client sync (mirroring {@code TasteJournalAttachment}).
 */
public final class AnglerJournalAttachment {
    public static AttachmentType<AnglerJournalData> ANGLER_JOURNAL;

    private AnglerJournalAttachment() {}

    public static void register() {
        ANGLER_JOURNAL = AttachmentRegistry.create(
            HearthHarvestApi.id("angler_journal"),
            builder -> builder
                .initializer(() -> AnglerJournalData.EMPTY)
                .persistent(AnglerJournalData.CODEC)
                .copyOnDeath()
                .syncWith(AnglerJournalData.STREAM_CODEC, AttachmentSyncPredicate.targetOnly())
        );
    }
}
