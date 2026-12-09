package io.github.richasy.hearthharvest.content.fishing;

import io.github.richasy.hearthharvest.api.fishing.BlindBoxRarity;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.api.fishing.FishingEvents;
import io.github.richasy.hearthharvest.content.culinary.HearthComponents;
import io.github.richasy.hearthharvest.core.FishingLootCalculator;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Sea-worn Drift Bottle containing a habitat clue for the Angler's Field Guide plus a surprise gift.
 */
public class DriftBottleItem extends Item {
    public DriftBottleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }

        List<String> undiscovered = AnglerJournalService.undiscoveredClueSpecies(serverPlayer);
        FishingLootCalculator.DriftBottleOutcome outcome = FishingLootCalculator.rollDriftBottle(
            undiscovered,
            serverLevel.getRandom().nextFloat(),
            serverLevel.getRandom().nextFloat()
        );

        AnglerJournalService.unlockClue(serverPlayer, outcome.clueSpeciesId());

        ItemStack bonus = FishingItemHelper.itemStack(outcome.bonusItemId(), outcome.bonusCount());
        if (!bonus.isEmpty() && "hearthharvest:seasonal_catch_order".equals(outcome.bonusItemId())) {
            FishGrade targetGrade = serverLevel.getRandom().nextFloat() < 0.35F ? FishGrade.TROPHY : FishGrade.PLUMP;
            bonus.set(HearthComponents.ORDER_TARGET, outcome.clueSpeciesId() + "|" + targetGrade.serializedName());
        }
        if (!bonus.isEmpty()) {
            ItemDelivery.giveOrDrop(serverPlayer, bonus.copy());
        }
        if (!serverPlayer.getAbilities().instabuild) {
            stack.shrink(1);
            ItemDelivery.giveOrDrop(serverPlayer, new ItemStack(Items.GLASS_BOTTLE));
        }

        AnglerJournalService.recordCurio(serverPlayer, outcome.bonusItemId());

        serverLevel.playSound(null, serverPlayer.blockPosition(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 0.85F, 1.15F);
        serverLevel.playSound(null, serverPlayer.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.65F, outcome.rarity().chimePitch());
        serverLevel.sendParticles(ParticleTypes.SPLASH, serverPlayer.getX(), serverPlayer.getY() + 1.0, serverPlayer.getZ(), 14, 0.35, 0.25, 0.35, 0.04);

        serverPlayer.sendOverlayMessage(Component.translatable(
            "hearthharvest.fishing.drift_bottle_clue",
            AnglerJournalService.speciesDisplayName(outcome.clueSpeciesId())
        ).withStyle(ChatFormatting.AQUA));

        if (outcome.rarity() == BlindBoxRarity.RARE || outcome.rarity() == BlindBoxRarity.LEGENDARY) {
            FishingNetworking.sendRevealToast(
                serverPlayer,
                "hearthharvest.fishing.reveal.drift_bottle",
                outcome.bonusItemId(),
                0,
                FishGrade.STANDARD,
                FishVariant.NORMAL,
                outcome.rarity(),
                false
            );
        }

        FishingEvents.BLIND_BOX_OPENED.invoker().onBlindBoxOpened(
            serverLevel,
            serverPlayer.blockPosition(),
            serverPlayer,
            "hearthharvest:drift_bottle",
            outcome.rarity(),
            bonus.isEmpty() ? List.of() : List.of(bonus)
        );
        return InteractionResult.SUCCESS;
    }
}
