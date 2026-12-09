package io.github.richasy.hearthharvest.content.fishing;

import io.github.richasy.hearthharvest.api.fishing.RodTackleSpec;
import io.github.richasy.hearthharvest.core.ItemDelivery;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Modular fishing tackle accessory (Hook, Bobber, Bait, or Fish Feed) with instant offhand
 * quick-attach onto any {@link FishingRodItem}.
 */
public class TackleAccessoryItem extends Item {
    public enum AccessoryKind {
        HOOK,
        BOBBER,
        BAIT,
        FISH_FEED
    }

    private final AccessoryKind kind;

    public TackleAccessoryItem(AccessoryKind kind, Properties properties) {
        super(properties);
        this.kind = kind == null ? AccessoryKind.BAIT : kind;
    }

    public AccessoryKind kind() {
        return kind;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (kind == AccessoryKind.FISH_FEED) {
            return super.use(level, player, hand);
        }
        InteractionHand otherHand = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack rodStack = player.getItemInHand(otherHand);
        if (rodStack.isEmpty() || !(rodStack.getItem() instanceof FishingRodItem)) {
            return super.use(level, player, hand);
        }
        ItemStack accessoryStack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        String accessoryId = FishingItemHelper.itemId(accessoryStack);
        RodTackleSpec current = FishingItemHelper.getRodTackle(rodStack);
        String previousId = "";
        RodTackleSpec updated = switch (kind) {
            case HOOK -> {
                previousId = current.hookId();
                yield current.withHook(accessoryId);
            }
            case BOBBER -> {
                previousId = current.bobberId();
                yield current.withBobber(accessoryId);
            }
            case BAIT -> {
                previousId = current.baitId();
                yield current.withBait(accessoryId);
            }
            case FISH_FEED -> current;
        };

        if (accessoryId.equals(previousId)) {
            return InteractionResult.PASS;
        }

        FishingItemHelper.setRodTackle(rodStack, updated);
        if (!player.getAbilities().instabuild) {
            accessoryStack.shrink(1);
            if (!previousId.isEmpty() && kind != AccessoryKind.BAIT) {
                ItemStack returned = FishingItemHelper.itemStack(previousId, 1);
                if (!returned.isEmpty()) {
                    ItemDelivery.giveOrDrop(player, returned);
                }
            }
        }
        level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.7F, 1.25F);
        player.sendOverlayMessage(Component.translatable(
            "hearthharvest.fishing.tackle_attached",
            accessoryStack.getHoverName()
        ).withStyle(ChatFormatting.AQUA));
        return InteractionResult.SUCCESS;
    }
}
