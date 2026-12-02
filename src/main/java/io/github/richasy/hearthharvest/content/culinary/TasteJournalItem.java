package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.core.TasteJournalCalculator;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * Craftable culinary journal item ({@code 《味蕾手账》}) allowing players to inspect their
 * tasted dish collection, category progress, and permanent bonus heart milestones.
 */
public final class TasteJournalItem extends Item {
    private static volatile Consumer<Player> clientScreenOpener;

    public TasteJournalItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    /** Registered by client entrypoint to open the native Taste Journal summary screen. */
    public static void setClientScreenOpener(Consumer<Player> opener) {
        clientScreenOpener = opener;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            Consumer<Player> opener = clientScreenOpener;
            if (opener != null) {
                opener.accept(player);
            }
            return InteractionResult.SUCCESS;
        }
        if (!HearthConfigLoader.current().tasteJournal().enabled()) {
            player.sendOverlayMessage(Component.translatable("hearthharvest.taste_journal.disabled").withStyle(ChatFormatting.GRAY));
            return InteractionResult.SUCCESS;
        }
        TasteJournalCalculator.TasteSummary summary = TasteJournalService.summarize(player);
        player.sendOverlayMessage(Component.translatable(
            "hearthharvest.taste_journal.summary_bar",
            summary.uniqueDishes(),
            summary.bonusHearts(),
            summary.dishesUntilNextHeart()
        ).withStyle(ChatFormatting.GOLD));
        return InteractionResult.SUCCESS;
    }
}
