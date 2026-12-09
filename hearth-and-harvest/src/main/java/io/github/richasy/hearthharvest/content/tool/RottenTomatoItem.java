package io.github.richasy.hearthharvest.content.tool;

import io.github.richasy.hearthharvest.content.sound.HearthSounds;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.level.Level;

/** Throwable spoiled tomato item supporting both player throws and Dispenser launching. */
public final class RottenTomatoItem extends Item implements ProjectileItem {
    public RottenTomatoItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), HearthSounds.ENTITY_ROTTEN_TOMATO_THROW, SoundSource.NEUTRAL, 0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
        if (level instanceof ServerLevel serverLevel) {
            Projectile.spawnProjectileFromRotation(
                (lvl, owner, item) -> new RottenTomatoProjectile(lvl, owner, item),
                serverLevel,
                stack,
                player,
                0.0F,
                1.5F,
                1.0F
            );
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public Projectile asProjectile(Level level, Position pos, ItemStack stack, Direction direction) {
        return new RottenTomatoProjectile(level, pos.x(), pos.y(), pos.z(), stack);
    }
}
