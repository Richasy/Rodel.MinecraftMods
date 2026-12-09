package io.github.richasy.hearthharvest.api.fishing;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Public Fabric lifecycle events emitted by v0.5.0 fishing, blind-box unboxing, and private fisheries. */
public final class FishingEvents {
    private FishingEvents() {}

    public static final Event<FishCaught> FISH_CAUGHT = EventFactory.createArrayBacked(
        FishCaught.class,
        listeners -> (player, record, caughtStack, perfectReel, bonusTreasure) -> {
            for (FishCaught listener : listeners) {
                listener.onFishCaught(player, record, caughtStack, perfectReel, bonusTreasure);
            }
        }
    );

    public static final Event<BlindBoxOpened> BLIND_BOX_OPENED = EventFactory.createArrayBacked(
        BlindBoxOpened.class,
        listeners -> (level, pos, player, sourceId, rarity, rewards) -> {
            for (BlindBoxOpened listener : listeners) {
                listener.onBlindBoxOpened(level, pos, player, sourceId, rarity, rewards);
            }
        }
    );

    public static final Event<PondBred> POND_BRED = EventFactory.createArrayBacked(
        PondBred.class,
        listeners -> (level, pos, speciesId, newPopulation, owner) -> {
            for (PondBred listener : listeners) {
                listener.onPondBred(level, pos, speciesId, newPopulation, owner);
            }
        }
    );

    public static final Event<TrophyMounted> TROPHY_MOUNTED = EventFactory.createArrayBacked(
        TrophyMounted.class,
        listeners -> (level, pos, player, record) -> {
            for (TrophyMounted listener : listeners) {
                listener.onTrophyMounted(level, pos, player, record);
            }
        }
    );

    @FunctionalInterface
    public interface FishCaught {
        void onFishCaught(ServerPlayer player, FishRecord record, ItemStack caughtStack, boolean perfectReel, boolean bonusTreasure);
    }

    @FunctionalInterface
    public interface BlindBoxOpened {
        void onBlindBoxOpened(ServerLevel level, BlockPos pos, @Nullable ServerPlayer player, String sourceId, BlindBoxRarity rarity, List<ItemStack> rewards);
    }

    @FunctionalInterface
    public interface PondBred {
        void onPondBred(ServerLevel level, BlockPos pos, String speciesId, int newPopulation, @Nullable ServerPlayer owner);
    }

    @FunctionalInterface
    public interface TrophyMounted {
        void onTrophyMounted(ServerLevel level, BlockPos pos, ServerPlayer player, FishRecord record);
    }
}
