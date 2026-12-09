package io.github.richasy.hearthharvest.content.tool;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.core.BackstabbingCalculator;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Server-side handler for the native Minecraft 26.3 data-driven {@code hearthharvest:backstabbing}
 * knife enchantment, amplifying direct melee strikes delivered from behind a target.
 */
public final class BackstabbingEnchantment {
    /** Registry key for {@code data/hearthharvest/enchantment/backstabbing.json}. */
    public static final ResourceKey<Enchantment> KEY = ResourceKey.create(
        Registries.ENCHANTMENT,
        HearthHarvestApi.id("backstabbing")
    );

    private BackstabbingEnchantment() {}

    /**
     * Evaluates whether an incoming direct melee attack triggers Backstabbing and returns the
     * boosted damage amount (emitting crit audio/particles when triggered).
     *
     * @param target victim living entity
     * @param level  server level
     * @param source incoming damage source
     * @param amount base incoming damage
     * @return adjusted damage amount
     */
    public static float applyBackstabDamage(
        LivingEntity target,
        ServerLevel level,
        DamageSource source,
        float amount
    ) {
        if (amount <= 0.0F || !source.isDirect() || !target.isAlive() || target.isInvulnerableTo(level, source)) {
            return amount;
        }
        if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == target) {
            return amount;
        }
        ItemStack weapon = source.getWeaponItem();
        if (weapon == null || weapon.isEmpty()) {
            weapon = attacker.getMainHandItem();
        }
        if (weapon.isEmpty()) {
            return amount;
        }

        Optional<Holder.Reference<Enchantment>> holderOpt = level.registryAccess()
            .lookupOrThrow(Registries.ENCHANTMENT)
            .get(KEY);
        if (holderOpt.isEmpty()) {
            return amount;
        }
        int enchLevel = EnchantmentHelper.getItemEnchantmentLevel(holderOpt.get(), weapon);
        if (enchLevel <= 0) {
            return amount;
        }

        Vec3 targetLook = target.getLookAngle();
        Vec3 attackerPos = attacker.position();
        Vec3 targetPos = target.position();
        if (!BackstabbingCalculator.isBehindTarget(
            targetLook.x, targetLook.z,
            attackerPos.x, attackerPos.z,
            targetPos.x, targetPos.z
        )) {
            return amount;
        }

        float boosted = BackstabbingCalculator.computeDamage(amount, enchLevel);
        level.playSound(
            null,
            target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
            SoundEvents.PLAYER_ATTACK_CRIT,
            SoundSource.PLAYERS,
            1.0F,
            1.25F
        );
        level.sendParticles(
            ParticleTypes.CRIT,
            target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(),
            10,
            0.3, 0.35, 0.3,
            0.15
        );
        return boosted;
    }
}
