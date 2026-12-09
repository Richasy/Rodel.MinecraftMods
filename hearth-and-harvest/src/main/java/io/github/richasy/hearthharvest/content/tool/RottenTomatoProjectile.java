package io.github.richasy.hearthharvest.content.tool;

import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.content.sound.HearthSounds;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Thrown rotten tomato projectile splattering harmlessly with item particles and sound. */
public final class RottenTomatoProjectile extends ThrowableItemProjectile {
    public RottenTomatoProjectile(EntityType<? extends RottenTomatoProjectile> type, Level level) {
        super(type, level);
    }

    public RottenTomatoProjectile(Level level, LivingEntity owner, ItemStack stack) {
        super(HearthEntities.ROTTEN_TOMATO, owner, level, stack);
    }

    public RottenTomatoProjectile(Level level, double x, double y, double z, ItemStack stack) {
        super(HearthEntities.ROTTEN_TOMATO, x, y, z, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return HearthItems.ROTTEN_TOMATO;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 3) {
            ItemParticleOption particle = new ItemParticleOption(ParticleTypes.ITEM, getDefaultItem());
            for (int i = 0; i < 8; i++) {
                level().addParticle(particle, getX(), getY(), getZ(), 0.0, 0.0, 0.0);
            }
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity target = result.getEntity();
        if (level() instanceof ServerLevel serverLevel) {
            target.hurtServer(serverLevel, damageSources().thrown(this, getOwner()), 0.0F);
        }
        level().playSound(null, getX(), getY(), getZ(), HearthSounds.ENTITY_ROTTEN_TOMATO_HIT, SoundSource.NEUTRAL, 0.9F, 0.9F + level().getRandom().nextFloat() * 0.2F);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide()) {
            level().broadcastEntityEvent(this, (byte) 3);
            level().playSound(null, getX(), getY(), getZ(), HearthSounds.ENTITY_ROTTEN_TOMATO_HIT, SoundSource.NEUTRAL, 0.8F, 1.0F);
            discard();
        }
    }
}
