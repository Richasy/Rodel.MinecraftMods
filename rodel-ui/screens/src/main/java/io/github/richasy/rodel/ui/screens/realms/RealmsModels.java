package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.scene.IconId;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure-Java immutable presentation models shared across the Minecraft Realms screen suite.
 */
public final class RealmsModels {
    private RealmsModels() {}

    public enum RealmFilter {
        ALL,
        OWNED,
        INVITED,
        SNAPSHOT
    }

    public enum RealmStatus {
        OPEN,
        CLOSED,
        EXPIRED,
        UNINITIALIZED
    }

    public enum RegionQuality {
        GREAT,
        GOOD,
        OKAY,
        POOR,
        UNKNOWN
    }

    public enum ConfigureTab {
        WORLDS,
        PLAYERS,
        SETTINGS,
        SUBSCRIPTION
    }

    public record RealmSummary(
        long id,
        String name,
        String motd,
        String owner,
        boolean selfOwned,
        RealmStatus status,
        boolean expiredTrial,
        int daysLeft,
        boolean hardcore,
        boolean minigame,
        String minigameName,
        boolean snapshot,
        String version,
        boolean compatible,
        boolean needsUpgrade,
        boolean needsDowngrade,
        int onlineCount,
        List<String> onlinePlayers,
        boolean playable,
        boolean configurable,
        boolean renewable,
        boolean leavable
    ) {
        public RealmSummary {
            name = name != null ? name : "";
            motd = motd != null ? motd : "";
            owner = owner != null ? owner : "";
            status = status != null ? status : RealmStatus.CLOSED;
            minigameName = minigameName != null ? minigameName : "";
            version = version != null ? version : "";
            onlinePlayers = onlinePlayers != null ? List.copyOf(onlinePlayers) : List.of();
        }
    }

    public record NotificationItem(
        String id,
        String title,
        String message,
        @Nullable String actionLabel,
        boolean dismissable
    ) {
        public NotificationItem {
            id = id != null ? id : "";
            title = title != null ? title : "";
            message = message != null ? message : "";
        }
    }

    public record PendingInviteItem(
        String invitationId,
        String realmName,
        String ownerName,
        String dateText
    ) {
        public PendingInviteItem {
            invitationId = invitationId != null ? invitationId : "";
            realmName = realmName != null ? realmName : "";
            ownerName = ownerName != null ? ownerName : "";
            dateText = dateText != null ? dateText : "";
        }
    }

    public record SlotSummary(
        int slotId,
        String name,
        String gameModeLabel,
        String difficultyLabel,
        boolean active,
        boolean empty,
        boolean hardcore,
        boolean minigame,
        String version
    ) {
        public SlotSummary {
            name = name != null ? name : "";
            gameModeLabel = gameModeLabel != null ? gameModeLabel : "";
            difficultyLabel = difficultyLabel != null ? difficultyLabel : "";
            version = version != null ? version : "";
        }
    }

    public record PlayerSummary(
        String uuid,
        String name,
        boolean operator,
        boolean accepted,
        boolean online
    ) {
        public PlayerSummary {
            uuid = uuid != null ? uuid : "";
            name = name != null ? name : "";
        }
    }

    public record BackupItem(
        String backupId,
        String timestampLabel,
        String sizeLabel,
        boolean uploadedVersion,
        int changeCount,
        Map<String, String> metadata,
        Map<String, String> changeList
    ) {
        public BackupItem {
            backupId = backupId != null ? backupId : "";
            timestampLabel = timestampLabel != null ? timestampLabel : "";
            sizeLabel = sizeLabel != null ? sizeLabel : "";
            metadata = metadata != null ? Map.copyOf(metadata) : Map.of();
            changeList = changeList != null ? Map.copyOf(changeList) : Map.of();
        }
    }

    public record InviteCodeItem(
        String code,
        boolean active,
        String expirationLabel
    ) {
        public InviteCodeItem {
            code = code != null ? code : "";
            expirationLabel = expirationLabel != null ? expirationLabel : "";
        }
    }

    public record RegionOption(
        String id,
        String name,
        RegionQuality quality,
        boolean automatic
    ) {
        public RegionOption {
            id = id != null ? id : "";
            name = name != null ? name : "";
            quality = quality != null ? quality : RegionQuality.UNKNOWN;
        }
    }

    public record TemplateItem(
        String id,
        String name,
        String author,
        String version,
        String recommendedPlayers,
        @Nullable String linkUrl,
        @Nullable String trailerUrl
    ) {
        public TemplateItem {
            id = id != null ? id : "";
            name = name != null ? name : "";
            author = author != null ? author : "";
            version = version != null ? version : "";
            recommendedPlayers = recommendedPlayers != null ? recommendedPlayers : "";
        }
    }

    public record UploadWorldItem(
        String levelId,
        String name,
        String summaryMeta,
        boolean hardcore,
        boolean incompatible
    ) {
        public UploadWorldItem {
            levelId = levelId != null ? levelId : "";
            name = name != null ? name : "";
            summaryMeta = summaryMeta != null ? summaryMeta : "";
        }
    }

    public record BrokenSlotItem(
        int slotId,
        String name,
        boolean empty,
        boolean downloaded,
        boolean active
    ) {
        public BrokenSlotItem {
            name = name != null ? name : "";
        }
    }

    public record FormField(
        String key,
        String label,
        String placeholder,
        String initialValue,
        boolean required,
        int maxLength
    ) {
        public FormField {
            Objects.requireNonNull(key, "key");
            label = label != null ? label : "";
            placeholder = placeholder != null ? placeholder : "";
            initialValue = initialValue != null ? initialValue : "";
            maxLength = Math.max(8, maxLength);
        }
    }

    public record ActionTile(
        String id,
        IconId icon,
        String title,
        String description,
        boolean enabled,
        boolean accented
    ) {
        public ActionTile {
            id = id != null ? id : "";
            icon = icon != null ? icon : IconId.WORLD;
            title = title != null ? title : "";
            description = description != null ? description : "";
        }
    }

    public record FeatureItem(
        IconId icon,
        String title,
        String description
    ) {
        public FeatureItem {
            icon = icon != null ? icon : IconId.SPARKLE;
            title = title != null ? title : "";
            description = description != null ? description : "";
        }
    }

    public record KeyValueRow(
        String key,
        String value
    ) {
        public KeyValueRow {
            key = key != null ? key : "";
            value = value != null ? value : "";
        }
    }
}
