package io.github.richasy.hearthharvest.content.fishing;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Artisan Bamboo-Copper Fishing Rod supporting modular tackle customization, portable Tackle Box
 * auto-bait replenishment on cast, and responsive interactive/relaxed reeling pulses.
 */
public class BambooCopperRodItem extends FishingRodItem {
    public BambooCopperRodItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.fishing != null) {
            if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer
                && FishingSessionManager.hasActiveSession(serverPlayer)) {
                FishingSessionManager.onRodUse(serverPlayer);
                return InteractionResult.SUCCESS;
            }
            return super.use(level, player, hand);
        }

        if (!level.isClientSide()) {
            TackleAutoBaitHelper.tryReplenishBaitFromInventory(player, stack);
        }
        return super.use(level, player, hand);
    }
}
