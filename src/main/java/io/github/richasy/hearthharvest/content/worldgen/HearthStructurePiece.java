package io.github.richasy.hearthharvest.content.worldgen;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.api.culinary.PlatingForm;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.aquaculture.AquacultureCageBlock;
import io.github.richasy.hearthharvest.content.aquaculture.CurioShelfBlock;
import io.github.richasy.hearthharvest.content.aquaculture.CurioShelfBlockEntity;
import io.github.richasy.hearthharvest.content.aquaculture.FishTrophyPlaqueBlock;
import io.github.richasy.hearthharvest.content.aquaculture.FishTrophyPlaqueBlockEntity;
import io.github.richasy.hearthharvest.content.aquaculture.SunkenCrateBlock;
import io.github.richasy.hearthharvest.content.aquaculture.TackleBoxBlock;
import io.github.richasy.hearthharvest.content.agriculture.TeaBushBlock;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishBlock;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishBlockEntity;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.content.workstation.BasketBlock;
import io.github.richasy.hearthharvest.content.workstation.CabinetBlock;
import io.github.richasy.hearthharvest.content.workstation.CookingPotBlock;
import io.github.richasy.hearthharvest.content.workstation.CrabTrapBlock;
import io.github.richasy.hearthharvest.content.workstation.CuttingBoardBlock;
import io.github.richasy.hearthharvest.content.workstation.KegBlock;
import io.github.richasy.hearthharvest.content.workstation.KettleBlock;
import io.github.richasy.hearthharvest.content.workstation.SkilletBlock;
import io.github.richasy.hearthharvest.content.workstation.StoveBlock;
import io.github.richasy.hearthharvest.integration.ChefVillagerIntegration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Procedural vanilla-style builder piece for Hearth &amp; Harvest's four exploration structures:
 * Farmstead Kitchen Cottage, Garden Waystation, Coastal Crab Shack, and Angler Wharf.
 *
 * <p>Canonical local coordinate frame (identical to world directions when {@code orientation == NORTH}):
 * <ul>
 *   <li>{@code +Z} (local front / doorway / pier edge): {@link #LOCAL_PLUS_Z} ({@link Direction#NORTH})</li>
 *   <li>{@code -Z} (local back wall): {@link #LOCAL_MINUS_Z} ({@link Direction#SOUTH})</li>
 *   <li>{@code +X} (local right): {@link #LOCAL_PLUS_X} ({@link Direction#EAST})</li>
 *   <li>{@code -X} (local left): {@link #LOCAL_MINUS_X} ({@link Direction#WEST})</li>
 * </ul>
 */
public final class HearthStructurePiece extends ScatteredFeaturePiece {
    public static final int PIECE_WIDTH = 9;
    public static final int PIECE_HEIGHT = 10;
    public static final int PIECE_DEPTH = 9;

    /** Canonical local direction pointing toward increasing local Z (+Z, structure front). */
    public static final Direction LOCAL_PLUS_Z = Direction.NORTH;
    /** Canonical local direction pointing toward decreasing local Z (-Z, structure back). */
    public static final Direction LOCAL_MINUS_Z = Direction.SOUTH;
    /** Canonical local direction pointing toward increasing local X (+X). */
    public static final Direction LOCAL_PLUS_X = Direction.EAST;
    /** Canonical local direction pointing toward decreasing local X (-X). */
    public static final Direction LOCAL_MINUS_X = Direction.WEST;

    public static final ResourceKey<LootTable> FARMSTEAD_CHEST = chestLoot("chests/farmstead_kitchen");
    public static final ResourceKey<LootTable> GARDEN_CHEST = chestLoot("chests/garden_waystation");
    public static final ResourceKey<LootTable> CRAB_SHACK_CHEST = chestLoot("chests/coastal_crab_shack");
    public static final ResourceKey<LootTable> ANGLER_WHARF_CHEST = chestLoot("chests/angler_wharf");

    private final HearthStructure.Variant variant;
    private boolean spawnedChef;

    public HearthStructurePiece(RandomSource random, int x, int z, HearthStructure.Variant variant) {
        this(x, z, variant, getRandomHorizontalDirection(random));
    }

    public HearthStructurePiece(int x, int z, HearthStructure.Variant variant, Direction orientation) {
        super(HearthStructures.CULINARY_PIECE_TYPE, x, 64, z, PIECE_WIDTH, PIECE_HEIGHT, PIECE_DEPTH, orientation);
        this.variant = variant;
    }

    public HearthStructurePiece(CompoundTag tag) {
        super(HearthStructures.CULINARY_PIECE_TYPE, tag);
        this.variant = HearthStructure.Variant.byName(tag.getStringOr("Variant", "farmstead_kitchen"));
        this.spawnedChef = tag.getBooleanOr("SpawnedChef", false);
    }

    public HearthStructure.Variant variant() {
        return variant;
    }

    /** Maps a local structure-space coordinate to its current world position. */
    public BlockPos worldPosOf(int localX, int localY, int localZ) {
        return getWorldPos(localX, localY, localZ).immutable();
    }

    /** Maps a canonical local horizontal direction into world space for this piece's orientation. */
    public Direction worldDirectionOf(Direction localDirection) {
        return transformLocalDirection(localDirection, getOrientation());
    }

    /**
     * Pure horizontal direction transform matching {@code StructurePiece.placeBlock}'s
     * {@code state.mirror(mirror).rotate(rotation)} semantics for any horizontal piece orientation.
     */
    public static Direction transformLocalDirection(Direction localDirection, Direction pieceOrientation) {
        if (pieceOrientation == null || localDirection.getAxis().isVertical()) {
            return localDirection;
        }
        return switch (pieceOrientation) {
            case SOUTH -> localDirection.getAxis() == Direction.Axis.Z ? localDirection.getOpposite() : localDirection;
            case WEST -> {
                Direction mirrored = localDirection.getAxis() == Direction.Axis.Z ? localDirection.getOpposite() : localDirection;
                yield mirrored.getClockWise();
            }
            case EAST -> localDirection.getClockWise();
            default -> localDirection;
        };
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Variant", variant.getSerializedName());
        tag.putBoolean("SpawnedChef", spawnedChef);
    }

    @Override
    public void postProcess(
        WorldGenLevel level,
        StructureManager structureManager,
        ChunkGenerator generator,
        RandomSource random,
        BoundingBox box,
        ChunkPos chunkPos,
        BlockPos pos
    ) {
        int groundOffset = variant == HearthStructure.Variant.FARMSTEAD_KITCHEN ? 0 : -1;
        if (!updateAverageGroundHeight(level, box, groundOffset)) {
            return;
        }
        switch (variant) {
            case FARMSTEAD_KITCHEN -> buildFarmsteadKitchen(level, random, box);
            case GARDEN_WAYSTATION -> buildGardenWaystation(level, random, box);
            case COASTAL_CRAB_SHACK -> buildCoastalCrabShack(level, random, box);
            case ANGLER_WHARF -> buildAnglerWharf(level, random, box);
        }
    }

    private void buildFarmsteadKitchen(WorldGenLevel level, RandomSource random, BoundingBox box) {
        BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
        BlockState oakPlanks = Blocks.OAK_PLANKS.defaultBlockState();
        BlockState oakLogY = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState oakLogX = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState oakLogZ = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        BlockState bricks = Blocks.BRICKS.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // Clear full cottage envelope so trees or hillsides never clip the interior or roof
        fillSolid(level, box, 0, 1, 0, 8, 9, 8, air);

        // Raised cobblestone foundation perimeter with warm oak plank interior floor at y = 0
        buildBorderedFloor(level, box, 1, 1, 7, 7, 0, cobble, oakPlanks);
        placeBlock(level, bricks, 3, 0, 1, box);
        for (int x = 1; x <= 7; x++) {
            for (int z = 1; z <= 7; z++) {
                fillColumnDown(level, cobble, x, -1, z, box);
            }
        }

        // Perimeter walls only (y = 1..3), preserving full open interior space at x = 2..6, z = 2..6
        buildPerimeterWalls(level, box, 1, 1, 7, 7, 1, 3, oakPlanks);
        for (int y = 1; y <= 4; y++) {
            placeBlock(level, oakLogY, 1, y, 1, box);
            placeBlock(level, oakLogY, 7, y, 1, box);
            placeBlock(level, oakLogY, 1, y, 7, box);
            placeBlock(level, oakLogY, 7, y, 7, box);
        }

        // Wall top timber plates at y = 4
        for (int x = 2; x <= 6; x++) {
            placeBlock(level, oakLogX, x, 4, 1, box);
            placeBlock(level, oakLogX, x, 4, 7, box);
        }
        for (int z = 2; z <= 6; z++) {
            placeBlock(level, oakLogZ, 1, 4, z, box);
            placeBlock(level, oakLogZ, 7, 4, z, box);
        }

        // Windows with explicit horizontal connections + inward-opening front door & step
        placeBlock(level, glassPaneX(), 5, 2, 1, box);
        placeBlock(level, glassPaneZ(), 1, 2, 4, box);
        placeBlock(level, glassPaneZ(), 7, 2, 4, box);
        placeBlock(level, glassPaneX(), 2, 2, 7, box);
        placeBlock(level, glassPaneX(), 6, 2, 7, box);

        placeBlock(
            level,
            Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, LOCAL_MINUS_Z)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER),
            4,
            1,
            7,
            box
        );
        placeBlock(
            level,
            Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, LOCAL_MINUS_Z)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER),
            4,
            2,
            7,
            box
        );
        placeBlock(
            level,
            Blocks.COBBLESTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, LOCAL_MINUS_Z),
            4,
            0,
            8,
            box
        );
        fillColumnDown(level, cobble, 4, -1, 8, box);

        // Vaulted gable walls ONLY at x = 1 and x = 7 so the upper interior remains airy and open
        for (int z = 2; z <= 6; z++) {
            placeBlock(level, oakPlanks, 1, 5, z, box);
            placeBlock(level, oakPlanks, 7, 5, z, box);
        }
        placeBlock(level, glassPaneZ(), 1, 5, 4, box);
        placeBlock(level, glassPaneZ(), 7, 5, 4, box);
        for (int z = 3; z <= 5; z++) {
            placeBlock(level, oakPlanks, 1, 6, z, box);
            placeBlock(level, oakPlanks, 7, 6, z, box);
        }
        placeBlock(level, oakPlanks, 1, 7, 4, box);
        placeBlock(level, oakPlanks, 7, 7, 4, box);

        // Interior timber collar beam & ridge beam
        for (int x = 2; x <= 6; x++) {
            placeBlock(level, oakLogX, x, 5, 4, box);
            placeBlock(level, oakPlanks, x, 7, 4, box);
        }

        // Pitched spruce roof with dark oak gable verge trim and underside eave stairs
        BlockState backSlopeMain = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, LOCAL_PLUS_Z);
        BlockState frontSlopeMain = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, LOCAL_MINUS_Z);
        BlockState backSlopeTrim = Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, LOCAL_PLUS_Z);
        BlockState frontSlopeTrim = Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, LOCAL_MINUS_Z);
        BlockState backUnderTrim = Blocks.DARK_OAK_STAIRS.defaultBlockState()
            .setValue(StairBlock.FACING, LOCAL_MINUS_Z)
            .setValue(StairBlock.HALF, Half.TOP);
        BlockState frontUnderTrim = Blocks.DARK_OAK_STAIRS.defaultBlockState()
            .setValue(StairBlock.FACING, LOCAL_PLUS_Z)
            .setValue(StairBlock.HALF, Half.TOP);
        BlockState ridgeCap = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState ridgeSoffit = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);

        for (int x = 0; x <= 8; x++) {
            boolean outerVerge = x == 0 || x == 8;
            BlockState backStair = outerVerge ? backSlopeTrim : backSlopeMain;
            BlockState frontStair = outerVerge ? frontSlopeTrim : frontSlopeMain;

            placeBlock(level, backStair, x, 4, 0, box);
            placeBlock(level, frontStair, x, 4, 8, box);
            placeBlock(level, backStair, x, 5, 1, box);
            placeBlock(level, frontStair, x, 5, 7, box);
            placeBlock(level, backStair, x, 6, 2, box);
            placeBlock(level, frontStair, x, 6, 6, box);
            placeBlock(level, backStair, x, 7, 3, box);
            placeBlock(level, frontStair, x, 7, 5, box);
            placeBlock(level, ridgeCap, x, 8, 4, box);

            if (outerVerge) {
                placeBlock(level, backUnderTrim, x, 4, 1, box);
                placeBlock(level, frontUnderTrim, x, 4, 7, box);
                placeBlock(level, backUnderTrim, x, 5, 2, box);
                placeBlock(level, frontUnderTrim, x, 5, 6, box);
                placeBlock(level, backUnderTrim, x, 6, 3, box);
                placeBlock(level, frontUnderTrim, x, 6, 5, box);
                placeBlock(level, ridgeSoffit, x, 7, 4, box);
            }
        }

        // Grounded masonry chimney integrated into back wall directly behind the stove
        for (int y = 1; y <= 7; y++) {
            placeBlock(level, bricks, 3, y, 1, box);
        }
        placeBlock(level, Blocks.BRICK_WALL.defaultBlockState(), 3, 8, 1, box);
        placeBlock(
            level,
            Blocks.BRICK_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, LOCAL_MINUS_Z)
                .setValue(StairBlock.HALF, Half.TOP),
            3,
            4,
            2,
            box
        );

        // Interior hearth & culinary workstations along back wall (all facing +Z into the kitchen)
        placeBlock(level, HearthBlocks.OAK_CABINET.defaultBlockState().setValue(CabinetBlock.FACING, LOCAL_PLUS_Z), 2, 1, 2, box);
        placeBlock(level, HearthBlocks.CUTTING_BOARD.defaultBlockState().setValue(CuttingBoardBlock.FACING, LOCAL_PLUS_Z), 2, 2, 2, box);
        placeBlock(
            level,
            HearthBlocks.STOVE.defaultBlockState()
                .setValue(StoveBlock.FACING, LOCAL_PLUS_Z)
                .setValue(StoveBlock.LIT, true),
            3,
            1,
            2,
            box
        );
        placeBlock(level, HearthBlocks.COOKING_POT.defaultBlockState().setValue(CookingPotBlock.FACING, LOCAL_PLUS_Z), 3, 2, 2, box);
        placeBlock(level, HearthBlocks.KEG.defaultBlockState().setValue(KegBlock.FACING, LOCAL_PLUS_Z), 5, 1, 2, box);
        placeOrientedChest(level, box, random, 6, 1, 2, LOCAL_PLUS_Z, FARMSTEAD_CHEST);

        // Warm hanging lantern suspended cleanly from the oak collar beam at (4, 5, 4)
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 4, 4, 4, box);

        // Dining table with 3D plated beef stew & spruce chair
        placeBlock(
            level,
            Blocks.SPRUCE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, LOCAL_PLUS_X)
                .setValue(StairBlock.HALF, Half.TOP),
            6,
            1,
            5,
            box
        );
        placeBlock(
            level,
            HearthBlocks.PLATED_DISH.defaultBlockState()
                .setValue(PlatedDishBlock.FACING, LOCAL_MINUS_X)
                .setValue(PlatedDishBlock.FORM, PlatingForm.BOWL),
            6,
            2,
            5,
            box
        );
        BlockPos dishPos = getWorldPos(6, 2, 5);
        if (box.isInside(dishPos) && level.getBlockEntity(dishPos) instanceof PlatedDishBlockEntity dishBe) {
            dishBe.setInitialFood(new ItemStack(HearthItems.BEEF_STEW));
        }
        placeBlock(level, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, LOCAL_PLUS_Z), 6, 1, 6, box);

        // Grounded outdoor tea planter & cabbage crate flanking the front step
        placeBlock(level, HearthBlocks.PLANTER_BOX.defaultBlockState(), 2, 0, 8, box);
        fillColumnDown(level, cobble, 2, -1, 8, box);
        placeBlock(level, HearthBlocks.TEA_BUSH.defaultBlockState().setValue(TeaBushBlock.AGE, 3), 2, 1, 8, box);
        placeBlock(level, HearthBlocks.CABBAGE_CRATE.defaultBlockState(), 6, 0, 8, box);
        fillColumnDown(level, cobble, 6, -1, 8, box);

        // Spawn resident Chef villager on clear open floor and bind to the kitchen stove job site
        if (!spawnedChef && HearthConfigLoader.current().world().enableChefVillager()) {
            BlockPos spawnPos = getWorldPos(4, 1, 4);
            if (box.isInside(spawnPos)) {
                spawnedChef = true;
                BlockPos stovePos = getWorldPos(3, 1, 2).immutable();
                Villager chef = EntityTypes.VILLAGER.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
                if (chef != null) {
                    chef.setPersistenceRequired();
                    chef.snapTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, 0.0F, 0.0F);
                    chef.finalizeSpawn(level, level.getCurrentDifficultyAt(spawnPos), EntitySpawnReason.STRUCTURE, null);
                    chef.setVillagerData(chef.getVillagerData().withProfession(level.registryAccess(), ChefVillagerIntegration.CHEF_PROFESSION_KEY));
                    chef.refreshBrain(level.getLevel());
                    chef.getBrain().setMemory(
                        MemoryModuleType.JOB_SITE,
                        GlobalPos.of(level.getLevel().dimension(), stovePos)
                    );
                    level.addFreshEntityWithPassengers(chef);
                    if (level instanceof ServerLevel serverLevel) {
                        serverLevel.getServer().execute(() -> serverLevel.getPoiManager().take(
                            holder -> holder.is(ChefVillagerIntegration.CHEF_POI_KEY),
                            (holder, pos) -> pos.equals(stovePos),
                            stovePos,
                            1
                        ));
                    }
                }
            }
        }
    }

    private void buildGardenWaystation(WorldGenLevel level, RandomSource random, BoundingBox box) {
        BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState path = Blocks.DIRT_PATH.defaultBlockState();
        BlockState oakLogY = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState oakLogX = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState oakLogZ = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        BlockState ridgeCap = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState ridgeSoffit = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState farmland = HearthBlocks.RICH_SOIL_FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE);
        BlockState air = Blocks.AIR.defaultBlockState();

        fillSolid(level, box, 0, 1, 0, 8, 8, 8, air);
        fillSolid(level, box, 0, 0, 0, 8, 0, 8, path);
        // Stone hearthstone pad in center & under the four corner timber posts
        fillSolid(level, box, 3, 0, 3, 5, 0, 5, cobble);
        placeBlock(level, cobble, 1, 0, 1, box);
        placeBlock(level, cobble, 7, 0, 1, box);
        placeBlock(level, cobble, 1, 0, 7, box);
        placeBlock(level, cobble, 7, 0, 7, box);

        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                boolean perimeter = x == 0 || x == 8 || z == 0 || z == 8;
                fillColumnDown(level, perimeter ? cobble : dirt, x, -1, z, box);
            }
        }

        // Two Rich Soil Farmland garden strips with water irrigation in center
        placeBlock(level, Blocks.WATER.defaultBlockState(), 4, 0, 2, box);
        placeBlock(level, Blocks.WATER.defaultBlockState(), 4, 0, 6, box);
        for (int x : new int[] { 2, 3, 5, 6 }) {
            placeBlock(level, farmland, x, 0, 2, box);
            placeBlock(level, HearthBlocks.CABBAGE_CROP.defaultBlockState().setValue(CropBlock.AGE, 6), x, 1, 2, box);
            placeBlock(level, farmland, x, 0, 6, box);
            placeBlock(level, HearthBlocks.ONION_CROP.defaultBlockState().setValue(CropBlock.AGE, 6), x, 1, 6, box);
        }

        // Structurally connected timber pergola frame (posts + knee braces + full perimeter beams)
        for (int y = 1; y <= 4; y++) {
            placeBlock(level, oakLogY, 1, y, 1, box);
            placeBlock(level, oakLogY, 7, y, 1, box);
            placeBlock(level, oakLogY, 1, y, 7, box);
            placeBlock(level, oakLogY, 7, y, 7, box);
        }
        BlockState leftBrace = Blocks.OAK_STAIRS.defaultBlockState()
            .setValue(StairBlock.FACING, LOCAL_MINUS_X)
            .setValue(StairBlock.HALF, Half.TOP);
        BlockState rightBrace = Blocks.OAK_STAIRS.defaultBlockState()
            .setValue(StairBlock.FACING, LOCAL_PLUS_X)
            .setValue(StairBlock.HALF, Half.TOP);
        BlockState backBrace = Blocks.OAK_STAIRS.defaultBlockState()
            .setValue(StairBlock.FACING, LOCAL_MINUS_Z)
            .setValue(StairBlock.HALF, Half.TOP);
        BlockState frontBrace = Blocks.OAK_STAIRS.defaultBlockState()
            .setValue(StairBlock.FACING, LOCAL_PLUS_Z)
            .setValue(StairBlock.HALF, Half.TOP);
        placeBlock(level, leftBrace, 2, 3, 1, box);
        placeBlock(level, rightBrace, 6, 3, 1, box);
        placeBlock(level, leftBrace, 2, 3, 7, box);
        placeBlock(level, rightBrace, 6, 3, 7, box);
        placeBlock(level, backBrace, 1, 3, 2, box);
        placeBlock(level, frontBrace, 1, 3, 6, box);
        placeBlock(level, backBrace, 7, 3, 2, box);
        placeBlock(level, frontBrace, 7, 3, 6, box);

        for (int z = 2; z <= 6; z++) {
            placeBlock(level, oakLogZ, 1, 4, z, box);
            placeBlock(level, oakLogZ, 7, 4, z, box);
        }
        for (int x = 2; x <= 6; x++) {
            placeBlock(level, oakLogX, x, 4, 1, box);
            placeBlock(level, oakLogX, x, 4, 7, box);
        }

        // Pitched spruce shade canopy over central pavilion (z = 3..5), leaving garden beds sunlit
        BlockState backCanopyStairs = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, LOCAL_PLUS_Z);
        BlockState frontCanopyStairs = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, LOCAL_MINUS_Z);
        for (int x = 0; x <= 8; x++) {
            placeBlock(level, backCanopyStairs, x, 5, 3, box);
            placeBlock(level, frontCanopyStairs, x, 5, 5, box);
            placeBlock(level, ridgeCap, x, 6, 4, box);
            if (x >= 1 && x <= 7) {
                placeBlock(level, oakLogX, x, 5, 4, box);
            } else {
                placeBlock(level, ridgeSoffit, x, 5, 4, box);
            }
        }

        // Waystation tea kettle hearth, compost, tea bushes, crates & chest
        placeBlock(
            level,
            HearthBlocks.STOVE.defaultBlockState()
                .setValue(StoveBlock.FACING, LOCAL_PLUS_Z)
                .setValue(StoveBlock.LIT, true),
            4,
            1,
            4,
            box
        );
        placeBlock(level, HearthBlocks.KETTLE.defaultBlockState().setValue(KettleBlock.FACING, LOCAL_PLUS_Z), 4, 2, 4, box);
        placeBlock(level, HearthBlocks.ORGANIC_COMPOST.defaultBlockState(), 2, 1, 4, box);
        placeBlock(level, HearthBlocks.TOMATO_CRATE.defaultBlockState(), 2, 1, 5, box);
        placeBlock(level, HearthBlocks.RICH_SOIL.defaultBlockState(), 6, 0, 4, box);
        placeBlock(level, HearthBlocks.TEA_BUSH.defaultBlockState().setValue(TeaBushBlock.AGE, 3), 6, 1, 4, box);
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 4, 4, 4, box);
        placeOrientedChest(level, box, random, 6, 1, 3, LOCAL_MINUS_X, GARDEN_CHEST);
    }

    private void buildCoastalCrabShack(WorldGenLevel level, RandomSource random, BoundingBox box) {
        BlockState spruce = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState spruceLogY = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState bottomSlab = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState topSlab = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState air = Blocks.AIR.defaultBlockState();

        fillSolid(level, box, 0, 1, 0, 8, 8, 8, air);

        // Raised pier deck at y = 1 (1 block above sand/water surface at y = 0) with stilted pilings
        fillSolid(level, box, 1, 1, 1, 7, 1, 7, spruce);
        for (int x : new int[] { 1, 4, 7 }) {
            for (int z : new int[] { 1, 4, 7 }) {
                fillColumnDown(level, spruceLogY, x, 0, z, box);
            }
        }
        placeBlock(level, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, LOCAL_MINUS_Z), 4, 1, 8, box);
        fillColumnDown(level, spruceLogY, 4, 0, 8, box);

        // Three-sided coastal windbreak walls stepped cleanly to meet the slanted shed roof
        fillSolid(level, box, 2, 2, 1, 6, 6, 1, spruce);
        placeBlock(level, glassPaneX(), 4, 5, 1, box);
        fillSolid(level, box, 1, 2, 2, 1, 6, 2, spruce);
        fillSolid(level, box, 7, 2, 2, 7, 6, 2, spruce);
        fillSolid(level, box, 1, 2, 3, 1, 5, 4, spruce);
        fillSolid(level, box, 7, 2, 3, 7, 5, 4, spruce);
        placeBlock(level, glassPaneZ(), 1, 3, 3, box);
        placeBlock(level, glassPaneZ(), 7, 3, 3, box);
        for (int y = 2; y <= 6; y++) {
            placeBlock(level, spruceLogY, 1, y, 1, box);
            placeBlock(level, spruceLogY, 7, y, 1, box);
        }
        for (int y = 2; y <= 4; y++) {
            placeBlock(level, spruceLogY, 1, y, 5, box);
            placeBlock(level, spruceLogY, 7, y, 5, box);
        }
        placeBlock(
            level,
            Blocks.SPRUCE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, LOCAL_MINUS_X)
                .setValue(StairBlock.HALF, Half.TOP),
            2,
            4,
            5,
            box
        );
        placeBlock(
            level,
            Blocks.SPRUCE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, LOCAL_PLUS_X)
                .setValue(StairBlock.HALF, Half.TOP),
            6,
            4,
            5,
            box
        );

        // Slanted coastal shed roof rising gently toward the back wall with a solid rafter beam at z = 3
        for (int x = 0; x <= 8; x++) {
            placeBlock(level, bottomSlab, x, 5, 6, box);
            placeBlock(level, topSlab, x, 5, 5, box);
            placeBlock(level, bottomSlab, x, 6, 4, box);
            placeBlock(level, (x >= 1 && x <= 7) ? spruce : topSlab, x, 6, 3, box);
            placeBlock(level, bottomSlab, x, 7, 2, box);
            placeBlock(level, topSlab, x, 7, 1, box);
            placeBlock(level, topSlab, x, 7, 0, box);
        }

        // Connected rope railing around the front pier deck
        placeBlock(level, ropeFence(true, false, true, false), 1, 2, 6, box);
        placeBlock(level, ropeFence(true, false, true, false), 7, 2, 6, box);
        placeBlock(level, ropeFence(false, true, true, false), 1, 2, 7, box);
        placeBlock(level, ropeFence(false, true, false, true), 2, 2, 7, box);
        placeBlock(level, ropeFence(false, false, false, true), 3, 2, 7, box);
        placeBlock(level, ropeFence(false, true, false, false), 5, 2, 7, box);
        placeBlock(level, ropeFence(false, true, false, true), 6, 2, 7, box);
        placeBlock(level, ropeFence(false, false, true, true), 7, 2, 7, box);

        // Interior seafood station along back wall (all facing +Z toward the open pier)
        placeOrientedChest(level, box, random, 2, 2, 2, LOCAL_PLUS_Z, CRAB_SHACK_CHEST);
        placeBlock(
            level,
            HearthBlocks.STOVE.defaultBlockState()
                .setValue(StoveBlock.FACING, LOCAL_PLUS_Z)
                .setValue(StoveBlock.LIT, true),
            3,
            2,
            2,
            box
        );
        placeBlock(level, HearthBlocks.SKILLET.defaultBlockState().setValue(SkilletBlock.FACING, LOCAL_PLUS_Z), 3, 3, 2, box);
        placeBlock(level, HearthBlocks.SPRUCE_CABINET.defaultBlockState().setValue(CabinetBlock.FACING, LOCAL_PLUS_Z), 4, 2, 2, box);
        placeBlock(level, HearthBlocks.CUTTING_BOARD.defaultBlockState().setValue(CuttingBoardBlock.FACING, LOCAL_PLUS_Z), 4, 3, 2, box);
        placeBlock(level, HearthBlocks.BASKET.defaultBlockState().setValue(BasketBlock.FACING, Direction.UP), 5, 2, 2, box);
        placeBlock(level, HearthBlocks.WOODEN_BASKET.defaultBlockState().setValue(BasketBlock.FACING, Direction.UP), 6, 2, 2, box);
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 4, 5, 3, box);

        // Water-aware crab traps deployed off the pier edge
        BlockState crabTrap = HearthBlocks.CRAB_TRAP.defaultBlockState().setValue(CrabTrapBlock.FACING, LOCAL_PLUS_Z);
        placeWaterAwareTrap(level, box, 2, 0, 8, crabTrap, CrabTrapBlock.WATERLOGGED, Blocks.SAND.defaultBlockState());
        placeWaterAwareTrap(level, box, 6, 0, 8, crabTrap, CrabTrapBlock.WATERLOGGED, Blocks.SAND.defaultBlockState());
    }

    private void buildAnglerWharf(WorldGenLevel level, RandomSource random, BoundingBox box) {
        BlockState spruce = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState spruceLogY = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState spruceLogX = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState spruceLogZ = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        BlockState bottomSlab = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState topSlab = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState air = Blocks.AIR.defaultBlockState();

        fillSolid(level, box, 0, 1, 0, 8, 8, 8, air);

        // Timber dock deck at y = 1 (1 block above river water at y = 0) with stilted pilings
        fillSolid(level, box, 1, 1, 1, 7, 1, 7, spruce);
        for (int x : new int[] { 1, 4, 7 }) {
            for (int z : new int[] { 1, 4, 7 }) {
                fillColumnDown(level, spruceLogY, x, 0, z, box);
            }
        }
        placeBlock(level, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, LOCAL_MINUS_Z), 4, 1, 8, box);
        fillColumnDown(level, spruceLogY, 4, 0, 8, box);

        // Back trophy display wall & open-sided canopy posts
        fillSolid(level, box, 2, 2, 1, 6, 5, 1, spruce);
        for (int y = 2; y <= 5; y++) {
            placeBlock(level, spruceLogY, 1, y, 1, box);
            placeBlock(level, spruceLogY, 7, y, 1, box);
            placeBlock(level, spruceLogY, 1, y, 4, box);
            placeBlock(level, spruceLogY, 7, y, 4, box);
        }
        for (int x = 2; x <= 6; x++) {
            placeBlock(level, spruceLogX, x, 5, 4, box);
        }
        for (int z = 2; z <= 3; z++) {
            placeBlock(level, spruceLogZ, 1, 5, z, box);
            placeBlock(level, spruceLogZ, 7, 5, z, box);
        }

        // Pitched nautical canopy roof (z = 0..5, ascending cleanly toward z = 2..3 ridge)
        BlockState backSlope = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, LOCAL_PLUS_Z);
        BlockState frontSlope = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, LOCAL_MINUS_Z);
        for (int x = 0; x <= 8; x++) {
            placeBlock(level, backSlope, x, 5, 0, box);
            placeBlock(level, frontSlope, x, 5, 5, box);
            placeBlock(level, backSlope, x, 6, 1, box);
            placeBlock(level, frontSlope, x, 6, 4, box);
            BlockState deckCap = (x >= 1 && x <= 7) ? spruce : topSlab;
            placeBlock(level, deckCap, x, 6, 2, box);
            placeBlock(level, deckCap, x, 6, 3, box);
            placeBlock(level, bottomSlab, x, 7, 2, box);
            placeBlock(level, bottomSlab, x, 7, 3, box);
        }

        // Mooring bollards, beacon lantern & connected dock rope railings
        placeBlock(level, spruceLogY, 1, 2, 7, box);
        placeBlock(level, spruceLogY, 7, 2, 7, box);
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 7, 3, 7, box);
        placeBlock(level, ropeFence(true, false, true, false), 1, 2, 5, box);
        placeBlock(level, ropeFence(true, false, true, false), 1, 2, 6, box);
        placeBlock(level, ropeFence(true, false, true, false), 7, 2, 5, box);
        placeBlock(level, ropeFence(true, false, true, false), 7, 2, 6, box);
        placeBlock(level, ropeFence(false, true, false, true), 2, 2, 7, box);
        placeBlock(level, ropeFence(false, false, false, true), 3, 2, 7, box);
        placeBlock(level, ropeFence(false, true, false, false), 5, 2, 7, box);
        placeBlock(level, ropeFence(false, true, false, true), 6, 2, 7, box);

        // Signature wharf showcase along back display wall (all facing +Z toward the open dock)
        placeOrientedChest(level, box, random, 2, 2, 2, LOCAL_PLUS_Z, ANGLER_WHARF_CHEST);
        placeBlock(level, HearthBlocks.TACKLE_BOX.defaultBlockState().setValue(TackleBoxBlock.FACING, LOCAL_PLUS_Z), 3, 2, 2, box);
        placeBlock(level, HearthBlocks.SPRUCE_CABINET.defaultBlockState().setValue(CabinetBlock.FACING, LOCAL_PLUS_Z), 5, 2, 2, box);
        placeBlock(level, HearthBlocks.SUNKEN_CRATE.defaultBlockState().setValue(SunkenCrateBlock.FACING, LOCAL_PLUS_Z), 6, 2, 2, box);
        placeBlock(
            level,
            HearthBlocks.DRIFTWOOD_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y),
            6,
            2,
            5,
            box
        );
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 4, 5, 3, box);

        placeBlock(
            level,
            HearthBlocks.FISH_TROPHY_PLAQUE.defaultBlockState()
                .setValue(FishTrophyPlaqueBlock.FACING, LOCAL_PLUS_Z)
                .setValue(FishTrophyPlaqueBlock.WALL, true)
                .setValue(FishTrophyPlaqueBlock.GILDED, true),
            4,
            3,
            2,
            box
        );
        BlockPos plaquePos = getWorldPos(4, 3, 2);
        if (box.isInside(plaquePos) && level.getBlockEntity(plaquePos) instanceof FishTrophyPlaqueBlockEntity plaque) {
            plaque.mountFish(FishRecord.createDefault("hearthharvest:bluefin_tuna", FishGrade.TROPHY, FishVariant.NORMAL, 0L, "Harbor Master"));
        }

        placeBlock(level, HearthBlocks.CURIO_SHELF.defaultBlockState().setValue(CurioShelfBlock.FACING, LOCAL_PLUS_Z), 5, 3, 2, box);
        BlockPos shelfPos = getWorldPos(5, 3, 2);
        if (box.isInside(shelfPos) && level.getBlockEntity(shelfPos) instanceof CurioShelfBlockEntity shelf) {
            shelf.tryPlaceItem(new ItemStack(HearthItems.DRIFT_BOTTLE));
            shelf.tryPlaceItem(new ItemStack(HearthItems.CONCH_SHELL));
            shelf.tryPlaceItem(new ItemStack(HearthItems.GLASS_FISHING_FLOAT));
        }

        // Water-aware Aquaculture Cage & Crab Trap off the dock edge
        placeWaterAwareTrap(
            level,
            box,
            2,
            0,
            8,
            HearthBlocks.AQUACULTURE_CAGE.defaultBlockState().setValue(AquacultureCageBlock.FACING, LOCAL_PLUS_Z),
            AquacultureCageBlock.WATERLOGGED,
            Blocks.GRAVEL.defaultBlockState()
        );
        placeWaterAwareTrap(
            level,
            box,
            6,
            0,
            8,
            HearthBlocks.CRAB_TRAP.defaultBlockState().setValue(CrabTrapBlock.FACING, LOCAL_PLUS_Z),
            CrabTrapBlock.WATERLOGGED,
            Blocks.GRAVEL.defaultBlockState()
        );
    }

    /** Fills a rectangular volume uniformly with a single block state. */
    private void fillSolid(
        WorldGenLevel level,
        BoundingBox box,
        int x0,
        int y0,
        int z0,
        int x1,
        int y1,
        int z1,
        BlockState state
    ) {
        generateBox(level, box, x0, y0, z0, x1, y1, z1, state, state, false);
    }

    /** Builds a single-layer floor with a distinct perimeter border and inner flooring. */
    private void buildBorderedFloor(
        WorldGenLevel level,
        BoundingBox box,
        int x0,
        int z0,
        int x1,
        int z1,
        int y,
        BlockState borderState,
        BlockState innerState
    ) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean border = x == x0 || x == x1 || z == z0 || z == z1;
                placeBlock(level, border ? borderState : innerState, x, y, z, box);
            }
        }
    }

    /** Builds only the four vertical perimeter walls, leaving interior floor and ceiling untouched. */
    private void buildPerimeterWalls(
        WorldGenLevel level,
        BoundingBox box,
        int x0,
        int z0,
        int x1,
        int z1,
        int y0,
        int y1,
        BlockState wallState
    ) {
        fillSolid(level, box, x0, y0, z0, x1, y1, z0, wallState);
        fillSolid(level, box, x0, y0, z1, x1, y1, z1, wallState);
        fillSolid(level, box, x0, y0, z0, x0, y1, z1, wallState);
        fillSolid(level, box, x1, y0, z0, x1, y1, z1, wallState);
    }

    /** Places a loot chest with an explicit local facing so corner chests rotate reliably. */
    private void placeOrientedChest(
        WorldGenLevel level,
        BoundingBox box,
        RandomSource random,
        int x,
        int y,
        int z,
        Direction localFacing,
        ResourceKey<LootTable> lootTable
    ) {
        BlockPos worldPos = getWorldPos(x, y, z);
        if (!box.isInside(worldPos)) {
            return;
        }
        placeBlock(level, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, localFacing), x, y, z, box);
        if (level.getBlockEntity(worldPos) instanceof ChestBlockEntity chest) {
            chest.setLootTable(lootTable, random.nextLong());
        }
    }

    /** Places a waterloggable trap/cage, enabling waterlogging only when placed inside water. */
    private void placeWaterAwareTrap(
        WorldGenLevel level,
        BoundingBox box,
        int x,
        int y,
        int z,
        BlockState baseState,
        BooleanProperty waterloggedProperty,
        BlockState drySupportBlock
    ) {
        BlockPos worldPos = getWorldPos(x, y, z);
        if (!box.isInside(worldPos)) {
            return;
        }
        boolean inWater = level.getFluidState(worldPos).is(FluidTags.WATER);
        placeBlock(level, baseState.setValue(waterloggedProperty, inWater), x, y, z, box);
        if (!inWater) {
            fillColumnDown(level, drySupportBlock, x, y - 1, z, box);
        }
    }

    private static BlockState glassPaneX() {
        return Blocks.GLASS_PANE.defaultBlockState()
            .setValue(IronBarsBlock.EAST, true)
            .setValue(IronBarsBlock.WEST, true);
    }

    private static BlockState glassPaneZ() {
        return Blocks.GLASS_PANE.defaultBlockState()
            .setValue(IronBarsBlock.NORTH, true)
            .setValue(IronBarsBlock.SOUTH, true);
    }

    private static BlockState ropeFence(boolean plusZ, boolean plusX, boolean minusZ, boolean minusX) {
        return HearthBlocks.ROPE_FENCE.defaultBlockState()
            .setValue(CrossCollisionBlock.NORTH, plusZ)
            .setValue(CrossCollisionBlock.EAST, plusX)
            .setValue(CrossCollisionBlock.SOUTH, minusZ)
            .setValue(CrossCollisionBlock.WEST, minusX);
    }

    private static ResourceKey<LootTable> chestLoot(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, HearthHarvestApi.id(path));
    }
}
