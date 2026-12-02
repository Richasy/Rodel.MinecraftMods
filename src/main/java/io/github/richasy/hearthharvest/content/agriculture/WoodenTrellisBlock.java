package io.github.richasy.hearthharvest.content.agriculture;

import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.content.sound.HearthSounds;
import io.github.richasy.hearthharvest.core.TrellisTopology;
import io.github.richasy.hearthharvest.core.TrellisTopology.TrellisShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Modular wooden trellis forming posts, lattice walls, corners, and overhead vineyard arches.
 * Supports climbing Grapes, Tomato Vines, and Glow Berries with shear-trimming to lock height.
 */
public final class WoodenTrellisBlock extends Block implements BonemealableBlock {
    public enum ShapeProp implements StringRepresentable {
        POST("post"),
        WALL_X("wall_x"),
        WALL_Z("wall_z"),
        CROSS("cross"),
        CANOPY("canopy");

        private final String name;

        ShapeProp(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }

        public static ShapeProp fromTopology(TrellisShape shape) {
            return switch (shape) {
                case POST -> POST;
                case WALL_X -> WALL_X;
                case WALL_Z -> WALL_Z;
                case CROSS -> CROSS;
                case CANOPY -> CANOPY;
            };
        }
    }

    public enum TrellisVine implements StringRepresentable {
        NONE("none"),
        GRAPES("grapes"),
        TOMATO("tomato"),
        GLOW_BERRIES("glow_berries");

        private final String name;

        TrellisVine(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final int MAX_AGE = 3;
    public static final EnumProperty<ShapeProp> SHAPE = EnumProperty.create("shape", ShapeProp.class);
    public static final EnumProperty<TrellisVine> VINE = EnumProperty.create("vine", TrellisVine.class);
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    public static final BooleanProperty TRIMMED = BooleanProperty.create("trimmed");

    private static final VoxelShape POST_SHAPE = Block.box(4.0, 0.0, 4.0, 12.0, 16.0, 12.0);
    private static final VoxelShape WALL_X_SHAPE = Block.box(0.0, 0.0, 6.0, 16.0, 16.0, 10.0);
    private static final VoxelShape WALL_Z_SHAPE = Block.box(6.0, 0.0, 0.0, 10.0, 16.0, 16.0);
    private static final VoxelShape CROSS_SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 16.0, 14.0);
    private static final VoxelShape CANOPY_SHAPE = Block.box(0.0, 11.0, 0.0, 16.0, 16.0, 16.0);

    public WoodenTrellisBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
            .setValue(SHAPE, ShapeProp.POST)
            .setValue(VINE, TrellisVine.NONE)
            .setValue(AGE, 0)
            .setValue(TRIMMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, VINE, AGE, TRIMMED);
    }

    public static int lightEmission(BlockState state) {
        if (state.getValue(VINE) != TrellisVine.GLOW_BERRIES) {
            return 0;
        }
        int age = state.getValue(AGE);
        if (age >= MAX_AGE) {
            return 14;
        }
        return age >= 2 ? 6 : 0;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(SHAPE)) {
            case POST -> POST_SHAPE;
            case WALL_X -> WALL_X_SHAPE;
            case WALL_Z -> WALL_Z_SHAPE;
            case CROSS -> CROSS_SHAPE;
            case CANOPY -> CANOPY_SHAPE;
        };
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return computeShapeState(context.getLevel(), context.getClickedPos(), defaultBlockState());
    }

    @Override
    protected BlockState updateShape(
        BlockState state,
        LevelReader level,
        ScheduledTickAccess ticks,
        BlockPos pos,
        Direction direction,
        BlockPos neighborPos,
        BlockState neighborState,
        RandomSource random
    ) {
        return computeShapeState(level, pos, state);
    }

    private BlockState computeShapeState(LevelReader level, BlockPos pos, BlockState base) {
        boolean north = level.getBlockState(pos.north()).is(this);
        boolean south = level.getBlockState(pos.south()).is(this);
        boolean east = level.getBlockState(pos.east()).is(this);
        boolean west = level.getBlockState(pos.west()).is(this);
        BlockPos belowPos = pos.below();
        BlockState belowState = level.getBlockState(belowPos);
        boolean hasTrellisBelow = belowState.is(this);
        boolean hasSolidBelow = !hasTrellisBelow && belowState.isFaceSturdy(level, belowPos, Direction.UP);
        TrellisShape resolved = TrellisTopology.resolveShape(north, south, east, west, hasSolidBelow, hasTrellisBelow);
        return base.setValue(SHAPE, ShapeProp.fromTopology(resolved));
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(VINE) != TrellisVine.NONE;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        TrellisVine vine = state.getValue(VINE);
        if (vine == TrellisVine.NONE || level.getRawBrightness(pos, 0) < 9) {
            return;
        }
        int age = state.getValue(AGE);
        if (age < MAX_AGE && random.nextInt(4) == 0) {
            level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_ALL);
        } else if (age == MAX_AGE && !state.getValue(TRIMMED) && random.nextInt(4) == 0) {
            attemptVineSpread(level, pos, state);
        }
    }

    public boolean attemptVineSpread(ServerLevel level, BlockPos pos, BlockState state) {
        TrellisVine vine = state.getValue(VINE);
        if (vine == TrellisVine.NONE || state.getValue(TRIMMED)) {
            return false;
        }
        BlockPos abovePos = pos.above();
        BlockState aboveState = level.getBlockState(abovePos);
        if (aboveState.is(this) && aboveState.getValue(VINE) == TrellisVine.NONE) {
            int columnHeight = countVerticalVineColumn(level, pos, vine);
            if (TrellisTopology.canClimbUp(columnHeight, false)) {
                level.setBlock(
                    abovePos,
                    aboveState.setValue(VINE, vine).setValue(AGE, 0).setValue(TRIMMED, false),
                    Block.UPDATE_ALL
                );
                return true;
            }
        }
        int canopyDistance = distanceFromVerticalStem(level, pos, vine);
        if (TrellisTopology.canSpreadAcrossCanopy(canopyDistance, false)) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos sidePos = pos.relative(dir);
                BlockState sideState = level.getBlockState(sidePos);
                if (sideState.is(this)
                    && sideState.getValue(SHAPE) == ShapeProp.CANOPY
                    && sideState.getValue(VINE) == TrellisVine.NONE) {
                    level.setBlock(
                        sidePos,
                        sideState.setValue(VINE, vine).setValue(AGE, 0).setValue(TRIMMED, false),
                        Block.UPDATE_ALL
                    );
                    return true;
                }
            }
        }
        return false;
    }

    private int countVerticalVineColumn(LevelReader level, BlockPos pos, TrellisVine vine) {
        int count = 1;
        BlockPos cursor = pos.below();
        while (count < TrellisTopology.MAX_VERTICAL_CLIMB + 1) {
            BlockState s = level.getBlockState(cursor);
            if (s.is(this) && s.getValue(VINE) == vine) {
                count++;
                cursor = cursor.below();
            } else {
                break;
            }
        }
        return count;
    }

    private int distanceFromVerticalStem(LevelReader level, BlockPos pos, TrellisVine vine) {
        if (level.getBlockState(pos).getValue(SHAPE) != ShapeProp.CANOPY) {
            return 0;
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos cursor = pos;
            for (int step = 1; step <= TrellisTopology.MAX_CANOPY_REACH; step++) {
                cursor = cursor.relative(dir);
                BlockState s = level.getBlockState(cursor);
                if (!s.is(this) || s.getValue(VINE) != vine) {
                    break;
                }
                if (s.getValue(SHAPE) != ShapeProp.CANOPY) {
                    return step;
                }
            }
        }
        return TrellisTopology.MAX_CANOPY_REACH;
    }

    @Override
    protected InteractionResult useItemOn(
        ItemStack stack,
        BlockState state,
        Level level,
        BlockPos pos,
        Player player,
        InteractionHand hand,
        BlockHitResult hit
    ) {
        TrellisVine vine = state.getValue(VINE);
        if (vine == TrellisVine.NONE) {
            TrellisVine planted = vineForItem(stack);
            if (planted != null) {
                if (!level.isClientSide()) {
                    level.setBlock(pos, state.setValue(VINE, planted).setValue(AGE, 0).setValue(TRIMMED, false), Block.UPDATE_ALL);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 0.9F, 1.0F);
                }
                return InteractionResult.SUCCESS;
            }
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }

        if (stack.is(Items.BONE_MEAL)) {
            return InteractionResult.PASS;
        }

        if (stack.is(Items.SHEARS) && !state.getValue(TRIMMED)) {
            if (!level.isClientSide()) {
                level.setBlock(pos, state.setValue(TRIMMED, true), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.85F, 1.1F);
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 4, 0.25, 0.25, 0.25, 0.02);
                }
                if (!player.getAbilities().instabuild) {
                    stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                }
            }
            return InteractionResult.SUCCESS;
        }

        if (tryHarvest(level, pos, state)) {
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (tryHarvest(level, pos, state)) {
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    public boolean tryHarvest(Level level, BlockPos pos, BlockState state) {
        TrellisVine vine = state.getValue(VINE);
        if (vine == TrellisVine.NONE || state.getValue(AGE) < MAX_AGE) {
            return false;
        }
        if (!level.isClientSide()) {
            RandomSource random = level.getRandom();
            switch (vine) {
                case GRAPES -> {
                    Block.popResource(level, pos, new ItemStack(HearthItems.GRAPES, 2 + random.nextInt(2)));
                    level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 0.9F, 1.0F + random.nextFloat() * 0.2F);
                }
                case TOMATO -> {
                    Block.popResource(level, pos, new ItemStack(HearthItems.TOMATO, 1 + random.nextInt(2)));
                    if (random.nextFloat() < 0.05F) {
                        Block.popResource(level, pos, new ItemStack(HearthItems.ROTTEN_TOMATO));
                    }
                    level.playSound(null, pos, HearthSounds.BLOCK_TOMATO_PICK_FROM_BUSH, SoundSource.BLOCKS, 1.0F, 0.85F + random.nextFloat() * 0.3F);
                }
                case GLOW_BERRIES -> {
                    Block.popResource(level, pos, new ItemStack(Items.GLOW_BERRIES, 1 + random.nextInt(2)));
                    level.playSound(null, pos, SoundEvents.CAVE_VINES_PICK_BERRIES, SoundSource.BLOCKS, 0.9F, 1.0F);
                }
                case NONE -> {}
            }
            level.setBlock(pos, state.setValue(AGE, 1), Block.UPDATE_ALL);
        }
        return true;
    }

    private static @Nullable TrellisVine vineForItem(ItemStack stack) {
        if (stack.is(HearthItems.GRAPES)) {
            return TrellisVine.GRAPES;
        }
        if (stack.is(HearthItems.TOMATO_SEEDS)) {
            return TrellisVine.TOMATO;
        }
        if (stack.is(Items.GLOW_BERRIES)) {
            return TrellisVine.GLOW_BERRIES;
        }
        return null;
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        TrellisVine vine = state.getValue(VINE);
        if (vine == TrellisVine.NONE) {
            return false;
        }
        if (state.getValue(AGE) < MAX_AGE) {
            return true;
        }
        if (state.getValue(TRIMMED)) {
            return false;
        }
        BlockState above = level.getBlockState(pos.above());
        if (above.is(this) && above.getValue(VINE) == TrellisVine.NONE) {
            return true;
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockState side = level.getBlockState(pos.relative(dir));
            if (side.is(this) && side.getValue(SHAPE) == ShapeProp.CANOPY && side.getValue(VINE) == TrellisVine.NONE) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        int age = state.getValue(AGE);
        if (age < MAX_AGE) {
            level.setBlock(pos, state.setValue(AGE, Math.min(MAX_AGE, age + 1 + random.nextInt(2))), Block.UPDATE_ALL);
        } else {
            attemptVineSpread(level, pos, state);
        }
    }
}
