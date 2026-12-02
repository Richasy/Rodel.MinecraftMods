package io.github.richasy.hearthharvest.content.fishing;

import io.github.richasy.hearthharvest.core.AnglerJournalCalculator;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * Angler's Field Guide item ({@code 《垂钓博物图鉴》}) opening the native client journal screen
 * and displaying a compact progress summary on server fallback.
 */
public final class AnglerJournalItem extends Item {
    private static volatile Consumer<Player> clientScreenOpener;

    public AnglerJournalItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    /** Registered by client entrypoint to open the native Angler's Field Guide screen. */
    public static void setClientScreenOpener(Consumer<Player> opener) {
        clientScreenOpener = opener;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        level.playSound(player, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.05F);
        if (level.isClientSide()) {
            Consumer<Player> opener = clientScreenOpener;
            if (opener != null) {
                opener.accept(player);
            }
            return InteractionResult.SUCCESS;
        }
        AnglerJournalCalculator.JournalSummary summary = AnglerJournalService.summarize(player);
        player.sendOverlayMessage(Component.translatable(
            "hearthharvest.angler_journal.summary_bar",
            summary.speciesCaught(),
            summary.totalSpecies(),
            summary.curiosCollected(),
            summary.totalCurios()
        ).withStyle(ChatFormatting.AQUA));
        return InteractionResult.SUCCESS;
    }
}
