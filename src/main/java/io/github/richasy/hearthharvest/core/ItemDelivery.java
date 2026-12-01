package io.github.richasy.hearthharvest.core;

import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Safe item delivery helper returning items to a player's inventory or spawning them cleanly at their feet.
 */
public final class ItemDelivery {
    private ItemDelivery() {}

    public static void giveOrDrop(Player player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        if (!player.getInventory().add(stack) && !stack.isEmpty()) {
            Containers.dropItemStack(player.level(), player.getX(), player.getY() + 0.25, player.getZ(), stack);
        }
    }
}
