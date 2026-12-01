package io.github.richasy.hearthharvest.content.tool;

import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.sound.HearthSounds;
import io.github.richasy.hearthharvest.core.ItemDelivery;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Optional;

/**
 * Cast-iron Skillet usable as a placeable frying workstation, high-knockback melee utensil,
 * and handheld offhand cooker when standing beside an active heat source.
 */
public final class SkilletItem extends BlockItem {
    private static final int DEFAULT_HANDHELD_TICKS = 100;

    public SkilletItem(Block block, Properties properties) {
        super(block, properties
            .stacksTo(1)
            .durability(250)
            .repairable(Items.IRON_INGOT)
            .enchantable(14)
            .attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, 5.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, -3.1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build()));
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
        double dx = target.getX() - attacker.getX();
        double dz = target.getZ() - attacker.getZ();
        var source = attacker instanceof Player player
            ? attacker.damageSources().playerAttack(player)
            : attacker.damageSources().mobAttack(attacker);
        target.knockback(0.6, -dx, -dz, source, 0.0F);
        attacker.level().playSound(
            null,
            target.getX(),
            target.getY(),
            target.getZ(),
            HearthSounds.ITEM_SKILLET_ATTACK_STRONG,
            SoundSource.PLAYERS,
            0.9F,
            0.9F + attacker.getRandom().nextFloat() * 0.2F
        );
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack skillet = player.getItemInHand(hand);
        if (!isPlayerNearHeatSource(player, level) || player.isUnderWater()) {
            return InteractionResult.PASS;
        }
        InteractionHand otherHand = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack food = player.getItemInHand(otherHand);
        if (food.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel) {
            Optional<RecipeHolder<CampfireCookingRecipe>> recipe = serverLevel.recipeAccess()
                .getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(food), serverLevel);
            if (recipe.isEmpty()) {
                return InteractionResult.PASS;
            }
            ItemStack single = player.getAbilities().instabuild ? food.copyWithCount(1) : food.split(1);
            skillet.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(single)));
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        int fireAspect = entity.level().registryAccess()
            .lookupOrThrow(Registries.ENCHANTMENT)
            .get(Enchantments.FIRE_ASPECT)
            .map(h -> EnchantmentHelper.getItemEnchantmentLevel(h, stack))
            .orElse(0);
        float mult = Math.max(0.1F, HearthConfigLoader.current().cookingSpeedMultiplier());
        return Math.max(10, Math.round((DEFAULT_HANDHELD_TICKS - fireAspect * 20) / mult));
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseTicks) {
        if (!level.isClientSide() && remainingUseTicks % 12 == 0) {
            level.playSound(null, entity.blockPosition(), HearthSounds.BLOCK_SKILLET_SIZZLE, SoundSource.PLAYERS, 0.45F, 1.0F);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (level instanceof ServerLevel serverLevel && entity instanceof Player player) {
            ItemContainerContents contents = stack.remove(DataComponents.CONTAINER);
            if (contents != null) {
                ItemStack raw = contents.copyOne();
                if (!raw.isEmpty()) {
                    SingleRecipeInput input = new SingleRecipeInput(raw);
                    ItemStack cooked = serverLevel.recipeAccess()
                        .getRecipeFor(RecipeType.CAMPFIRE_COOKING, input, serverLevel)
                        .map(h -> h.value().assemble(input))
                        .orElse(raw);
                    ItemDelivery.giveOrDrop(player, cooked);
                    stack.hurtAndBreak(1, player, player.getUsedItemHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                }
            }
        }
        return stack;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!level.isClientSide() && entity instanceof Player player) {
            ItemContainerContents contents = stack.remove(DataComponents.CONTAINER);
            if (contents != null) {
                ItemStack raw = contents.copyOne();
                if (!raw.isEmpty()) {
                    ItemDelivery.giveOrDrop(player, raw);
                }
            }
        }
        return false;
    }

    public static boolean isPlayerNearHeatSource(Player player, LevelReader level) {
        if (player.isOnFire()) {
            return true;
        }
        BlockPos pos = player.blockPosition();
        for (BlockPos cursor : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            if (level.getBlockState(cursor).is(HearthTags.Blocks.HEAT_SOURCES)) {
                return true;
            }
        }
        return false;
    }
}
