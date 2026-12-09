package io.github.richasy.hearthharvest.content.fishing;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.api.fishing.BlindBoxRarity;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiConsumer;

/**
 * Lightweight 26.3 S2C/C2S networking payloads powering the interactive crosshair reeling tension HUD,
 * tactile blind-box / trophy celebration banner, and client reel-pull input sync.
 */
public final class FishingNetworking {
    private static boolean registered;
    private static BiConsumer<ServerPlayer, Boolean> reelInputHandler = (player, pulling) -> {};

    private FishingNetworking() {}

    /** S2C payload streaming active crosshair tension state (or active=false to dismiss). */
    public record ReelStatePayload(
        boolean active,
        String speciesId,
        float fishPos,
        float barPos,
        float barWidth,
        float progress,
        boolean hasTreasure,
        float treasurePos,
        float treasureProgress,
        boolean treasureCaptured,
        boolean relaxedMode,
        int accentRgb
    ) implements CustomPacketPayload {
        public static final Type<ReelStatePayload> TYPE = new Type<>(HearthHarvestApi.id("fishing_reel_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ReelStatePayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public ReelStatePayload decode(RegistryFriendlyByteBuf buf) {
                return new ReelStatePayload(
                    buf.readBoolean(),
                    buf.readUtf(128),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readBoolean(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readInt()
                );
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, ReelStatePayload p) {
                buf.writeBoolean(p.active);
                buf.writeUtf(p.speciesId, 128);
                buf.writeFloat(p.fishPos);
                buf.writeFloat(p.barPos);
                buf.writeFloat(p.barWidth);
                buf.writeFloat(p.progress);
                buf.writeBoolean(p.hasTreasure);
                buf.writeFloat(p.treasurePos);
                buf.writeFloat(p.treasureProgress);
                buf.writeBoolean(p.treasureCaptured);
                buf.writeBoolean(p.relaxedMode);
                buf.writeInt(p.accentRgb);
            }
        };

        public static final ReelStatePayload INACTIVE = new ReelStatePayload(
            false, "", 0.5F, 0.5F, 0.25F, 0.0F, false, 0.5F, 0.0F, false, false, 0xFFFFFF
        );

        @Override
        public Type<ReelStatePayload> type() {
            return TYPE;
        }
    }

    /** S2C celebratory reveal toast for Trophy catches, Rare Variants, Pearl Oyster jackpots, and Crate openings. */
    public record RevealToastPayload(
        String titleKey,
        String subjectItemId,
        int lengthCm,
        String gradeName,
        String variantName,
        String rarityName,
        boolean newRecord
    ) implements CustomPacketPayload {
        public static final Type<RevealToastPayload> TYPE = new Type<>(HearthHarvestApi.id("fishing_reveal_toast"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RevealToastPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public RevealToastPayload decode(RegistryFriendlyByteBuf buf) {
                return new RevealToastPayload(
                    buf.readUtf(128),
                    buf.readUtf(128),
                    buf.readVarInt(),
                    buf.readUtf(32),
                    buf.readUtf(32),
                    buf.readUtf(32),
                    buf.readBoolean()
                );
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, RevealToastPayload p) {
                buf.writeUtf(p.titleKey, 128);
                buf.writeUtf(p.subjectItemId, 128);
                buf.writeVarInt(p.lengthCm);
                buf.writeUtf(p.gradeName, 32);
                buf.writeUtf(p.variantName, 32);
                buf.writeUtf(p.rarityName, 32);
                buf.writeBoolean(p.newRecord);
            }
        };

        @Override
        public Type<RevealToastPayload> type() {
            return TYPE;
        }
    }

    /** C2S payload informing the server whether the player is currently pulling/reeling during an active session. */
    public record ReelInputPayload(boolean pulling) implements CustomPacketPayload {
        public static final Type<ReelInputPayload> TYPE = new Type<>(HearthHarvestApi.id("fishing_reel_input"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ReelInputPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public ReelInputPayload decode(RegistryFriendlyByteBuf buf) {
                return new ReelInputPayload(buf.readBoolean());
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, ReelInputPayload p) {
                buf.writeBoolean(p.pulling);
            }
        };

        @Override
        public Type<ReelInputPayload> type() {
            return TYPE;
        }
    }

    public static void setReelInputHandler(BiConsumer<ServerPlayer, Boolean> handler) {
        reelInputHandler = handler == null ? (p, b) -> {} : handler;
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        PayloadTypeRegistry.clientboundPlay().register(ReelStatePayload.TYPE, ReelStatePayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RevealToastPayload.TYPE, RevealToastPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ReelInputPayload.TYPE, ReelInputPayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ReelInputPayload.TYPE, (payload, context) ->
            reelInputHandler.accept(context.player(), payload.pulling())
        );
    }

    public static void sendReelState(ServerPlayer player, ReelStatePayload payload) {
        if (player != null && ServerPlayNetworking.canSend(player, ReelStatePayload.TYPE)) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    public static void sendRevealToast(
        ServerPlayer player,
        String titleKey,
        String subjectItemId,
        int lengthCm,
        FishGrade grade,
        FishVariant variant,
        BlindBoxRarity rarity,
        boolean newRecord
    ) {
        if (player != null && ServerPlayNetworking.canSend(player, RevealToastPayload.TYPE)) {
            ServerPlayNetworking.send(player, new RevealToastPayload(
                titleKey == null ? "" : titleKey,
                subjectItemId == null ? "" : subjectItemId,
                Math.max(0, lengthCm),
                grade == null ? FishGrade.STANDARD.serializedName() : grade.serializedName(),
                variant == null ? FishVariant.NORMAL.serializedName() : variant.serializedName(),
                rarity == null ? BlindBoxRarity.COMMON.serializedName() : rarity.serializedName(),
                newRecord
            ));
        }
    }
}
