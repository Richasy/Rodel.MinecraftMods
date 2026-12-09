package io.github.richasy.hearthharvest.content.fishing;

import io.github.richasy.hearthharvest.api.fishing.BlindBoxRarity;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.api.fishing.FishingEvents;
import io.github.richasy.hearthharvest.core.FishingLootCalculator;
import io.github.richasy.hearthharvest.core.ItemDelivery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Tactile Pearl Oyster blind-box consumable. Right-clicking shucks the oyster (enhanced by Fortune
 * on an offhand knife/tool), awarding Clam Meat, White Pearl, Black Pearl, or Neptune Pearl.
 */
public class PearlOysterItem extends Item {
    public PearlOysterItem(Properties properties) {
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

        InteractionHand otherHand = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack offhand = player.getItemInHand(otherHand);
        int fortune = resolveFortuneLevel(serverLevel, offhand);

        FishingLootCalculator.PearlShuckOutcome outcome = AnglerJournalService.rollPearlOysterForPlayer(
            serverPlayer,
            serverLevel.getRandom().nextFloat(),
            fortune
        );
        ItemStack reward = FishingItemHelper.itemStack(outcome.itemId(), outcome.count());
        if (!reward.isEmpty()) {
            ItemDelivery.giveOrDrop(serverPlayer, reward.copy());
        }

        if (!serverPlayer.getAbilities().instabuild) {
            stack.shrink(1);
        }

        serverLevel.playSound(null, serverPlayer.blockPosition(), SoundEvents.TURTLE_EGG_CRACK, SoundSource.PLAYERS, 0.75F, 1.15F);
        serverLevel.playSound(null, serverPlayer.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, outcome.rarity().chimePitch());

        var particle = switch (outcome.rarity()) {
            case COMMON -> ParticleTypes.WAX_ON;
            case UNCOMMON -> ParticleTypes.GLOW;
            case RARE, LEGENDARY -> ParticleTypes.END_ROD;
        };
        serverLevel.sendParticles(
            particle,
            serverPlayer.getX(),
            serverPlayer.getY() + 1.1,
            serverPlayer.getZ(),
            outcome.rarity().particleBurstCount(),
            0.35, 0.35, 0.35, 0.05
        );

        AnglerJournalService.recordCurio(serverPlayer, outcome.itemId());
        if (outcome.rarity() != BlindBoxRarity.COMMON) {
            FishingNetworking.sendRevealToast(
                serverPlayer,
                "hearthharvest.fishing.reveal.pearl_oyster",
                outcome.itemId(),
                0,
                FishGrade.STANDARD,
                FishVariant.NORMAL,
                outcome.rarity(),
                false
            );
        } else if (!reward.isEmpty()) {
            serverPlayer.sendOverlayMessage(Component.translatable(
                "hearthharvest.fishing.oyster_shucked",
                reward.getHoverName()
            ).withStyle(ChatFormatting.AQUA));
        }

        FishingEvents.BLIND_BOX_OPENED.invoker().onBlindBoxOpened(
            serverLevel,
            serverPlayer.blockPosition(),
            serverPlayer,
            "hearthharvest:pearl_oyster",
            outcome.rarity(),
            reward.isEmpty() ? List.of() : List.of(reward)
        );
        return InteractionResult.SUCCESS;
    }

    private static int resolveFortuneLevel(ServerLevel level, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        return level.registryAccess()
            .lookup(Registries.ENCHANTMENT)
            .flatMap(reg -> reg.get(Enchantments.FORTUNE))
            .map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, stack))
            .orElse(0);
    }
}
