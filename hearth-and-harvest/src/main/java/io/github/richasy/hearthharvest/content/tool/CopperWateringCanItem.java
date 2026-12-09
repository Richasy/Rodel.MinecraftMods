package io.github.richasy.hearthharvest.content.tool;

import io.github.richasy.hearthharvest.api.soil.SoilGrowthHook;
import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.culinary.HearthComponents;
import io.github.richasy.hearthharvest.core.HarvestCalculator;
import io.github.richasy.hearthharvest.core.IrrigationCalculator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Early-game copper watering can storing 32 manual 3x3 watering charges that hydrate farmland,
 * extinguish minor flames, and gently accelerate crop growth through {@link SoilGrowthHook}.
 */
public final class CopperWateringCanItem extends Item {
    public static final int WATER_RADIUS = 1;

    public CopperWateringCanItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static int getCharges(ItemStack stack) {
        int raw = stack.getOrDefault(HearthComponents.WATER_CHARGES, IrrigationCalculator.WATERING_CAN_MAX_CHARGES);
        return Math.max(0, Math.min(IrrigationCalculator.WATERING_CAN_MAX_CHARGES, raw));
    }

    public static void setCharges(ItemStack stack, int charges) {
        int clamped = Math.max(0, Math.min(IrrigationCalculator.WATERING_CAN_MAX_CHARGES, charges));
        stack.set(HearthComponents.WATER_CHARGES, clamped);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getCharges(stack) < IrrigationCalculator.WATERING_CAN_MAX_CHARGES;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return IrrigationCalculator.wateringCanBarWidth(getCharges(stack), IrrigationCalculator.WATERING_CAN_MAX_CHARGES);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return IrrigationCalculator.WATERING_CAN_BAR_COLOR;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() == HitResult.Type.BLOCK && isWaterRefillSource(level, hit.getBlockPos())) {
            if (!level.isClientSide()) {
                setCharges(stack, IrrigationCalculator.WATERING_CAN_MAX_CHARGES);
                level.playSound(null, hit.getBlockPos(), SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 0.8F, 1.1F);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        ItemStack stack = context.getItemInHand();
        Player player = context.getPlayer();

        if (isWaterRefillSource(level, clicked) || isWaterRefillSource(level, clicked.relative(context.getClickedFace()))) {
            if (!level.isClientSide()) {
                setCharges(stack, IrrigationCalculator.WATERING_CAN_MAX_CHARGES);
                level.playSound(null, clicked, SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 0.8F, 1.1F);
            }
            return InteractionResult.SUCCESS;
        }

        int charges = getCharges(stack);
        if (charges <= 0) {
            if (!level.isClientSide()) {
                level.playSound(null, clicked, SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.5F, 1.2F);
            }
            return InteractionResult.FAIL;
        }

        if (level instanceof ServerLevel serverLevel) {
            float baseChance = HearthConfigLoader.current().farming().wateringCanGrowthChance();
            for (HarvestCalculator.GridOffset offset : HarvestCalculator.squareOffsets(WATER_RADIUS)) {
                BlockPos target = clicked.offset(offset.dx(), 0, offset.dz());
                hydrateAndBoostColumn(serverLevel, target, baseChance);
                hydrateAndBoostColumn(serverLevel, target.below(), baseChance);
                hydrateAndBoostColumn(serverLevel, target.above(), baseChance);
            }
            if (player == null || !player.getAbilities().instabuild) {
                setCharges(stack, charges - 1);
            }
            serverLevel.playSound(null, clicked, SoundEvents.WEATHER_RAIN, SoundSource.PLAYERS, 0.35F, 1.35F);
            serverLevel.sendParticles(
                ParticleTypes.SPLASH,
                clicked.getX() + 0.5,
                clicked.getY() + 1.05,
                clicked.getZ() + 0.5,
                16,
                0.95,
                0.15,
                0.95,
                0.08
            );
        }
        return InteractionResult.SUCCESS;
    }

    private static void hydrateAndBoostColumn(ServerLevel level, BlockPos pos, float baseChance) {
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.FIRE)) {
            level.removeBlock(pos, false);
            return;
        }
        if (state.getBlock() instanceof FarmlandBlock && state.hasProperty(FarmlandBlock.MOISTURE)) {
            if (state.getValue(FarmlandBlock.MOISTURE) < FarmlandBlock.MAX_MOISTURE) {
                level.setBlock(pos, state.setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE), Block.UPDATE_CLIENTS);
            }
            return;
        }
        if (!state.is(HearthTags.Blocks.UNAFFECTED_BY_RICH_SOIL) && state.getBlock() instanceof BonemealableBlock growable) {
            float chance = SoilGrowthHook.effectiveChance(level, pos, state, baseChance);
            if (chance > 0.0F
                && level.getRandom().nextFloat() <= chance
                && growable.isValidBonemealTarget(level, pos, state, BonemealSource.INTERACTION)) {
                growable.performBonemeal(level, level.getRandom(), pos, state, BonemealSource.INTERACTION);
                level.sendParticles(
                    ParticleTypes.HAPPY_VILLAGER,
                    pos.getX() + 0.5,
                    pos.getY() + 0.5,
                    pos.getZ() + 0.5,
                    2,
                    0.22,
                    0.2,
                    0.22,
                    0.01
                );
            }
        }
    }

    private static boolean isWaterRefillSource(Level level, BlockPos pos) {
        if (level.getFluidState(pos).is(FluidTags.WATER)) {
            return true;
        }
        BlockState state = level.getBlockState(pos);
        return state.is(Blocks.WATER_CAULDRON) && state.getValue(LayeredCauldronBlock.LEVEL) > 0;
    }
}
