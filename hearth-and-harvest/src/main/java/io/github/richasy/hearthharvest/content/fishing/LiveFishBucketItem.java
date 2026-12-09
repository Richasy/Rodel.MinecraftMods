package io.github.richasy.hearthharvest.content.fishing;

import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.content.culinary.HearthComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Universal single-item live fish bucket carrying {@link HearthComponents#FISH_RECORD}.
 * Releases vanilla fish species as live mob entities and custom species with joyful splash particles.
 */
public class LiveFishBucketItem extends Item {
    public LiveFishBucketItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public Component getName(ItemStack stack) {
        FishRecord record = stack.get(HearthComponents.FISH_RECORD);
        if (record != null) {
            return Component.translatable(
                "item.hearthharvest.live_fish_bucket.named",
                AnglerJournalService.speciesDisplayName(record.speciesId())
            );
        }
        return super.getName(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos releasePos = context.getClickedPos().relative(context.getClickedFace());
        return releaseFish(level, player, context.getHand(), context.getItemInHand(), releasePos);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        BlockPos releasePos = player.blockPosition().relative(player.getDirection());
        return releaseFish(level, player, hand, player.getItemInHand(hand), releasePos);
    }

    private InteractionResult releaseFish(Level level, Player player, InteractionHand hand, ItemStack stack, BlockPos pos) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }
        FishRecord record = stack.get(HearthComponents.FISH_RECORD);
        String speciesId = record == null ? "minecraft:cod" : record.speciesId();

        EntityType<?> vanillaType = switch (speciesId) {
            case "minecraft:cod" -> EntityTypes.COD;
            case "minecraft:salmon" -> EntityTypes.SALMON;
            case "minecraft:tropical_fish" -> EntityTypes.TROPICAL_FISH;
            case "minecraft:pufferfish" -> EntityTypes.PUFFERFISH;
            default -> null;
        };

        if (vanillaType != null) {
            Entity spawned = vanillaType.create(serverLevel, EntitySpawnReason.BUCKET);
            if (spawned != null) {
                spawned.setPos(pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() + 0.5);
                serverLevel.addFreshEntity(spawned);
            }
        } else {
            serverLevel.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 16, 0.35, 0.25, 0.35, 0.05);
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0.02);
        }

        serverLevel.playSound(null, pos, SoundEvents.BUCKET_EMPTY_FISH, SoundSource.PLAYERS, 0.9F, 1.0F);
        if (player != null && !player.getAbilities().instabuild) {
            player.setItemInHand(hand, new ItemStack(Items.BUCKET));
        }
        return InteractionResult.SUCCESS;
    }
}
