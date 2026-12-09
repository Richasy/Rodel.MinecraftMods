package io.github.richasy.hearthharvest.content.fishing;

import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.core.ItemDelivery;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/**
 * Portable live-fish keepnet storing up to 8 {@link FishRecord}s.
 * Right-click inspects stored count & top specimen; sneak-right-click with an empty bucket extracts the top fish.
 */
public class WovenKeepnetItem extends Item {
    public WovenKeepnetItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack keepnet = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        List<FishRecord> stored = FishingItemHelper.getKeepnetFish(keepnet);
        if (player.isShiftKeyDown()) {
            if (stored.isEmpty()) {
                player.sendOverlayMessage(Component.translatable("hearthharvest.fishing.keepnet_empty").withStyle(ChatFormatting.GRAY));
                return InteractionResult.SUCCESS;
            }
            if (consumeEmptyBucket(player, hand)) {
                Optional<FishRecord> popped = FishingItemHelper.popFromKeepnet(keepnet);
                if (popped.isPresent()) {
                    ItemStack bucket = FishingItemHelper.createLiveFishBucket(popped.get());
                    if (!bucket.isEmpty()) {
                        ItemDelivery.giveOrDrop(player, bucket);
                    }
                    level.playSound(null, player.blockPosition(), SoundEvents.BUCKET_FILL_FISH, SoundSource.PLAYERS, 0.85F, 1.1F);
                    player.sendOverlayMessage(Component.translatable(
                        "hearthharvest.fishing.keepnet_extracted",
                        AnglerJournalService.speciesDisplayName(popped.get().speciesId()),
                        FishingItemHelper.getKeepnetFish(keepnet).size(),
                        FishingItemHelper.MAX_KEEPNET_CAPACITY
                    ).withStyle(ChatFormatting.AQUA));
                }
                return InteractionResult.SUCCESS;
            }
        }

        if (stored.isEmpty()) {
            player.sendOverlayMessage(Component.translatable(
                "hearthharvest.fishing.keepnet_summary_empty",
                0,
                FishingItemHelper.MAX_KEEPNET_CAPACITY
            ).withStyle(ChatFormatting.GRAY));
        } else {
            FishRecord top = stored.getLast();
            player.sendOverlayMessage(Component.translatable(
                "hearthharvest.fishing.keepnet_summary",
                stored.size(),
                FishingItemHelper.MAX_KEEPNET_CAPACITY,
                AnglerJournalService.speciesDisplayName(top.speciesId()),
                top.lengthCm()
            ).withStyle(ChatFormatting.AQUA));
        }
        return InteractionResult.SUCCESS;
    }

    private static boolean consumeEmptyBucket(Player player, InteractionHand keepnetHand) {
        if (player.getAbilities().instabuild) {
            return true;
        }
        InteractionHand other = keepnetHand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack otherStack = player.getItemInHand(other);
        if (otherStack.is(Items.BUCKET)) {
            otherStack.shrink(1);
            return true;
        }
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(Items.BUCKET)) {
                s.shrink(1);
                return true;
            }
        }
        return false;
    }
}
