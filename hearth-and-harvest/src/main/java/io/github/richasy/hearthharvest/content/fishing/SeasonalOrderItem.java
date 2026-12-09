package io.github.richasy.hearthharvest.content.fishing;

import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;
import io.github.richasy.hearthharvest.api.fishing.RodTackleSpec;
import io.github.richasy.hearthharvest.content.culinary.HearthComponents;
import io.github.richasy.hearthharvest.core.ItemDelivery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

/**
 * Seasonal Catch Order slip specifying a target fish species and minimum grade via
 * {@link HearthComponents#ORDER_TARGET} ({@code "speciesId|gradeName"}).
 */
public class SeasonalOrderItem extends Item {
    public static final String DEFAULT_TARGET = "hearthharvest:swamp_catfish|plump";
    private static final String[] BONUS_TACKLE_GIFTS = {
        RodTackleSpec.BAIT_WORM,
        RodTackleSpec.BAIT_GRAIN,
        RodTackleSpec.BAIT_SHRIMP,
        "hearthharvest:chum_ball",
        "hearthharvest:fish_feed"
    };

    public SeasonalOrderItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack orderStack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }

        String raw = orderStack.get(HearthComponents.ORDER_TARGET);
        if (raw == null || raw.isBlank()) {
            raw = DEFAULT_TARGET;
        }
        String[] parts = raw.split("\\|", 2);
        String targetSpeciesId = parts[0].trim();
        FishGrade targetGrade = parts.length > 1 ? FishGrade.fromName(parts[1]) : FishGrade.PLUMP;

        int matchedSlot = findMatchingFishSlot(serverPlayer.getInventory(), targetSpeciesId, targetGrade);
        if (matchedSlot < 0) {
            serverPlayer.sendOverlayMessage(Component.translatable(
                "hearthharvest.fishing.order_missing",
                AnglerJournalService.speciesDisplayName(targetSpeciesId),
                Component.translatable(targetGrade.translationKey())
            ).withStyle(ChatFormatting.YELLOW));
            return InteractionResult.SUCCESS;
        }

        if (!serverPlayer.getAbilities().instabuild) {
            ItemStack matched = serverPlayer.getInventory().getItem(matchedSlot);
            if (FishingItemHelper.LIVE_FISH_BUCKET_ID.equals(FishingItemHelper.itemId(matched))) {
                serverPlayer.getInventory().setItem(matchedSlot, new ItemStack(Items.BUCKET));
            } else {
                matched.shrink(1);
            }
            orderStack.shrink(1);
        }

        int emeraldCount = 3 + serverLevel.getRandom().nextInt(4);
        ItemDelivery.giveOrDrop(serverPlayer, new ItemStack(Items.EMERALD, emeraldCount));
        ItemStack oyster = FishingItemHelper.itemStack("hearthharvest:pearl_oyster", 1);
        if (!oyster.isEmpty()) {
            ItemDelivery.giveOrDrop(serverPlayer, oyster);
        }
        String giftId = BONUS_TACKLE_GIFTS[serverLevel.getRandom().nextInt(BONUS_TACKLE_GIFTS.length)];
        ItemStack gift = FishingItemHelper.itemStack(giftId, 2);
        if (!gift.isEmpty()) {
            ItemDelivery.giveOrDrop(serverPlayer, gift);
        }

        serverLevel.playSound(null, serverPlayer.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.25F);
        serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, serverPlayer.getX(), serverPlayer.getY() + 1.0, serverPlayer.getZ(), 16, 0.4, 0.4, 0.4, 0.04);
        serverPlayer.sendOverlayMessage(Component.translatable(
            "hearthharvest.fishing.order_completed",
            emeraldCount
        ).withStyle(ChatFormatting.GOLD));
        return InteractionResult.SUCCESS;
    }

    private static int findMatchingFishSlot(Inventory inv, String targetSpeciesId, FishGrade minGrade) {
        String expectedItemId = FishSpeciesCatalog.byId(targetSpeciesId)
            .map(FishSpeciesDef::itemId)
            .orElse(targetSpeciesId);
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            String id = FishingItemHelper.itemId(stack);
            if (FishingItemHelper.LIVE_FISH_BUCKET_ID.equals(id)) {
                FishRecord rec = stack.get(HearthComponents.FISH_RECORD);
                if (rec != null && targetSpeciesId.equals(rec.speciesId()) && rec.grade().tier() >= minGrade.tier()) {
                    return i;
                }
            } else if (expectedItemId.equals(id)) {
                FishGrade grade = FishingItemHelper.getFishGrade(stack);
                if (grade.tier() >= minGrade.tier()) {
                    return i;
                }
            }
        }
        return -1;
    }
}
