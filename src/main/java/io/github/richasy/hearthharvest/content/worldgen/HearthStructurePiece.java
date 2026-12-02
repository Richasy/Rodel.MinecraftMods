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
import io.github.richasy.hearthharvest.content.aquaculture.TackleBoxBlock;
import io.github.richasy.hearthharvest.content.agriculture.TeaBushBlock;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishBlock;
import io.github.richasy.hearthharvest.content.culinary.PlatedDishBlockEntity;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.content.workstation.CrabTrapBlock;
import io.github.richasy.hearthharvest.content.workstation.KegBlock;
import io.github.richasy.hearthharvest.content.workstation.KettleBlock;
import io.github.richasy.hearthharvest.content.workstation.StoveBlock;
import io.github.richasy.hearthharvest.integration.ChefVillagerIntegration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Procedural vanilla-style builder piece for Hearth &amp; Harvest's three exploration structures:
 * Farmstead Kitchen Cottage, Garden Waystation, and Coastal Crab Shack.
 */
public final class HearthStructurePiece extends ScatteredFeaturePiece {
    public static final ResourceKey<LootTable> FARMSTEAD_CHEST = chestLoot("chests/farmstead_kitchen");
    public static final ResourceKey<LootTable> GARDEN_CHEST = chestLoot("chests/garden_waystation");
    public static final ResourceKey<LootTable> CRAB_SHACK_CHEST = chestLoot("chests/coastal_crab_shack");
    public static final ResourceKey<LootTable> ANGLER_WHARF_CHEST = chestLoot("chests/angler_wharf");

    private final HearthStructure.Variant variant;
    private boolean spawnedChef;

    public HearthStructurePiece(RandomSource random, int x, int z, HearthStructure.Variant variant) {
        super(HearthStructures.CULINARY_PIECE_TYPE, x, 64, z, 9, 8, 9, getRandomHorizontalDirection(random));
        this.variant = variant;
    }

    public HearthStructurePiece(CompoundTag tag) {
        super(HearthStructures.CULINARY_PIECE_TYPE, tag);
        this.variant = HearthStructure.Variant.byName(tag.getStringOr("Variant", "farmstead_kitchen"));
        this.spawnedChef = tag.getBooleanOr("SpawnedChef", false);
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
        if (!updateAverageGroundHeight(level, box, 0)) {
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
        BlockState planks = Blocks.OAK_PLANKS.defaultBlockState();
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        BlockState glass = Blocks.GLASS_PANE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // Clear interior & lay sturdy floor
        generateBox(level, box, 0, 1, 0, 8, 7, 8, air, air, false);
        generateBox(level, box, 1, 0, 1, 7, 0, 7, cobble, planks, false);
        for (int x = 1; x <= 7; x++) {
            for (int z = 1; z <= 7; z++) {
                fillColumnDown(level, cobble, x, -1, z, box);
            }
        }

        // Walls & corner timber posts
        generateBox(level, box, 1, 1, 1, 7, 3, 7, planks, air, false);
        for (int y = 1; y <= 4; y++) {
            placeBlock(level, log, 1, y, 1, box);
            placeBlock(level, log, 7, y, 1, box);
            placeBlock(level, log, 1, y, 7, box);
            placeBlock(level, log, 7, y, 7, box);
        }

        // Windows & front entrance
        placeBlock(level, glass, 3, 2, 1, box);
        placeBlock(level, glass, 5, 2, 1, box);
        placeBlock(level, glass, 1, 2, 4, box);
        placeBlock(level, glass, 7, 2, 4, box);
        placeBlock(level, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 4, 1, 7, box);
        placeBlock(level, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 4, 2, 7, box);
        placeBlock(level, Blocks.COBBLESTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH), 4, 0, 8, box);

        // Pitched oak roof & chimney
        BlockState northStairs = Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
        BlockState southStairs = Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
        for (int x = 0; x <= 8; x++) {
            placeBlock(level, northStairs, x, 4, 0, box);
            placeBlock(level, southStairs, x, 4, 8, box);
            placeBlock(level, northStairs, x, 5, 1, box);
            placeBlock(level, southStairs, x, 5, 7, box);
            placeBlock(level, northStairs, x, 6, 2, box);
            placeBlock(level, southStairs, x, 6, 6, box);
            for (int z = 3; z <= 5; z++) {
                placeBlock(level, Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), x, 7, z, box);
            }
        }
        // Gable fill & cobblestone chimney above stove
        generateBox(level, box, 1, 4, 1, 7, 4, 7, planks, air, false);
        generateBox(level, box, 1, 5, 2, 7, 5, 6, planks, air, false);
        generateBox(level, box, 1, 6, 3, 7, 6, 5, planks, air, false);
        for (int y = 4; y <= 7; y++) {
            placeBlock(level, Blocks.BRICKS.defaultBlockState(), 3, y, 2, box);
        }

        // Interior hearth & culinary workstations
        placeBlock(level, HearthBlocks.STOVE.defaultBlockState().setValue(StoveBlock.FACING, Direction.SOUTH).setValue(StoveBlock.LIT, true), 3, 1, 2, box);
        placeBlock(level, HearthBlocks.COOKING_POT.defaultBlockState(), 3, 2, 2, box);
        placeBlock(level, HearthBlocks.OAK_CABINET.defaultBlockState(), 2, 1, 2, box);
        placeBlock(level, HearthBlocks.CUTTING_BOARD.defaultBlockState(), 2, 2, 2, box);
        placeBlock(level, HearthBlocks.KEG.defaultBlockState().setValue(KegBlock.FACING, Direction.SOUTH), 5, 1, 2, box);
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 4, 4, 4, box);

        // Dining table with 3D plated beef stew
        placeBlock(level, Blocks.SPRUCE_PLANKS.defaultBlockState(), 6, 1, 5, box);
        placeBlock(level, HearthBlocks.PLATED_DISH.defaultBlockState().setValue(PlatedDishBlock.FORM, PlatingForm.BOWL), 6, 2, 5, box);
        BlockPos dishPos = getWorldPos(6, 2, 5);
        if (box.isInside(dishPos) && level.getBlockEntity(dishPos) instanceof PlatedDishBlockEntity dishBe) {
            dishBe.setInitialFood(new ItemStack(HearthItems.BEEF_STEW));
        }

        // Outdoor tea & herb planter
        placeBlock(level, HearthBlocks.RICH_SOIL.defaultBlockState(), 2, 0, 8, box);
        placeBlock(level, HearthBlocks.TEA_BUSH.defaultBlockState().setValue(TeaBushBlock.AGE, 3), 2, 1, 8, box);
        placeBlock(level, HearthBlocks.CABBAGE_CRATE.defaultBlockState(), 6, 1, 8, box);

        // Kitchen pantry chest
        createChest(level, box, random, 6, 1, 2, FARMSTEAD_CHEST);

        // Spawn resident Chef villager
        if (!spawnedChef && HearthConfigLoader.current().world().enableChefVillager()) {
            BlockPos spawnPos = getWorldPos(4, 1, 4);
            if (box.isInside(spawnPos)) {
                spawnedChef = true;
                Villager chef = EntityTypes.VILLAGER.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
                if (chef != null) {
                    chef.setPersistenceRequired();
                    chef.snapTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, 0.0F, 0.0F);
                    chef.finalizeSpawn(level, level.getCurrentDifficultyAt(spawnPos), EntitySpawnReason.STRUCTURE, null);
                    chef.setVillagerData(chef.getVillagerData().withProfession(level.registryAccess(), ChefVillagerIntegration.CHEF_PROFESSION_KEY));
                    level.addFreshEntityWithPassengers(chef);
                }
            }
        }
    }

    private void buildGardenWaystation(WorldGenLevel level, RandomSource random, BoundingBox box) {
        BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
        BlockState path = Blocks.DIRT_PATH.defaultBlockState();
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        BlockState fence = Blocks.OAK_FENCE.defaultBlockState();
        BlockState slab = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState air = Blocks.AIR.defaultBlockState();

        generateBox(level, box, 0, 1, 0, 8, 5, 8, air, air, false);
        generateBox(level, box, 0, 0, 0, 8, 0, 8, path, path, false);
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                fillColumnDown(level, cobble, x, -1, z, box);
            }
        }

        // Two Rich Soil Farmland garden strips with water irrigation in center
        placeBlock(level, Blocks.WATER.defaultBlockState(), 4, 0, 2, box);
        placeBlock(level, Blocks.WATER.defaultBlockState(), 4, 0, 6, box);
        for (int x : new int[] { 2, 3, 5, 6 }) {
            placeBlock(level, HearthBlocks.RICH_SOIL_FARMLAND.defaultBlockState(), x, 0, 2, box);
            placeBlock(level, HearthBlocks.CABBAGE_CROP.defaultBlockState(), x, 1, 2, box);
            placeBlock(level, HearthBlocks.RICH_SOIL_FARMLAND.defaultBlockState(), x, 0, 6, box);
            placeBlock(level, HearthBlocks.ONION_CROP.defaultBlockState(), x, 1, 6, box);
        }

        // Open timber pergola corners & shade roof
        for (int y = 1; y <= 3; y++) {
            placeBlock(level, log, 1, y, 1, box);
            placeBlock(level, log, 7, y, 1, box);
            placeBlock(level, log, 1, y, 7, box);
            placeBlock(level, log, 7, y, 7, box);
        }
        for (int x = 1; x <= 7; x++) {
            for (int z = 3; z <= 5; z++) {
                placeBlock(level, slab, x, 4, z, box);
            }
        }
        placeBlock(level, fence, 1, 1, 3, box);
        placeBlock(level, fence, 7, 1, 5, box);

        // Waystation tea kettle hearth, compost, tea bushes, crates & chest
        placeBlock(level, HearthBlocks.STOVE.defaultBlockState().setValue(StoveBlock.FACING, Direction.SOUTH).setValue(StoveBlock.LIT, true), 4, 1, 4, box);
        placeBlock(level, HearthBlocks.KETTLE.defaultBlockState().setValue(KettleBlock.FACING, Direction.SOUTH), 4, 2, 4, box);
        placeBlock(level, HearthBlocks.ORGANIC_COMPOST.defaultBlockState(), 2, 1, 4, box);
        placeBlock(level, HearthBlocks.RICH_SOIL.defaultBlockState(), 6, 0, 4, box);
        placeBlock(level, HearthBlocks.TEA_BUSH.defaultBlockState().setValue(TeaBushBlock.AGE, 2), 6, 1, 4, box);
        placeBlock(level, HearthBlocks.TOMATO_CRATE.defaultBlockState(), 2, 1, 5, box);
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 4, 3, 4, box);
        createChest(level, box, random, 6, 1, 3, GARDEN_CHEST);
    }

    private void buildCoastalCrabShack(WorldGenLevel level, RandomSource random, BoundingBox box) {
        BlockState spruce = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState();
        BlockState slab = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState ropeFence = HearthBlocks.ROPE_FENCE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        generateBox(level, box, 0, 1, 0, 8, 6, 8, air, air, false);
        // Raised pier deck at y=1 with stilted pillars down into sand/water
        generateBox(level, box, 1, 1, 1, 7, 1, 7, spruce, spruce, false);
        for (int x : new int[] { 1, 4, 7 }) {
            for (int z : new int[] { 1, 4, 7 }) {
                fillColumnDown(level, log, x, 0, z, box);
            }
        }

        // Three-sided coastal windbreak shack + slanted roof
        generateBox(level, box, 1, 2, 1, 7, 4, 1, spruce, spruce, false);
        generateBox(level, box, 1, 2, 1, 1, 4, 5, spruce, spruce, false);
        generateBox(level, box, 7, 2, 1, 7, 4, 5, spruce, spruce, false);
        for (int y = 2; y <= 4; y++) {
            placeBlock(level, log, 1, y, 1, box);
            placeBlock(level, log, 7, y, 1, box);
            placeBlock(level, log, 1, y, 5, box);
            placeBlock(level, log, 7, y, 5, box);
        }
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 5; z++) {
                placeBlock(level, slab, x, 5, z, box);
            }
        }
        // Pier railing
        for (int x = 1; x <= 7; x++) {
            if (x != 4) {
                placeBlock(level, ropeFence, x, 2, 7, box);
            }
        }

        // Interior seafood station + deployed submerged crab traps off the pier
        placeBlock(level, HearthBlocks.STOVE.defaultBlockState().setValue(StoveBlock.FACING, Direction.SOUTH).setValue(StoveBlock.LIT, true), 3, 2, 2, box);
        placeBlock(level, HearthBlocks.SKILLET.defaultBlockState(), 3, 3, 2, box);
        placeBlock(level, HearthBlocks.BASKET.defaultBlockState(), 5, 2, 2, box);
        placeBlock(level, HearthBlocks.WOODEN_BASKET.defaultBlockState(), 6, 2, 2, box);
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 4, 4, 3, box);
        placeBlock(level, HearthBlocks.CRAB_TRAP.defaultBlockState().setValue(CrabTrapBlock.WATERLOGGED, true), 2, 0, 8, box);
        placeBlock(level, HearthBlocks.CRAB_TRAP.defaultBlockState().setValue(CrabTrapBlock.WATERLOGGED, true), 6, 0, 8, box);
        createChest(level, box, random, 2, 2, 2, CRAB_SHACK_CHEST);
    }

    private void buildAnglerWharf(WorldGenLevel level, RandomSource random, BoundingBox box) {
        BlockState spruce = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState();
        BlockState slab = Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState ropeFence = HearthBlocks.ROPE_FENCE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        generateBox(level, box, 0, 1, 0, 8, 6, 8, air, air, false);
        // Timber dock deck with stilted pilings
        generateBox(level, box, 1, 1, 1, 7, 1, 7, spruce, spruce, false);
        for (int x : new int[] { 1, 4, 7 }) {
            for (int z : new int[] { 1, 4, 7 }) {
                fillColumnDown(level, log, x, 0, z, box);
            }
        }
        // Back display wall & canopy shelter
        generateBox(level, box, 1, 2, 1, 7, 4, 1, spruce, spruce, false);
        for (int y = 2; y <= 4; y++) {
            placeBlock(level, log, 1, y, 1, box);
            placeBlock(level, log, 7, y, 1, box);
            placeBlock(level, log, 1, y, 4, box);
            placeBlock(level, log, 7, y, 4, box);
        }
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 4; z++) {
                placeBlock(level, slab, x, 5, z, box);
            }
        }
        for (int x = 1; x <= 7; x++) {
            if (x != 4) {
                placeBlock(level, ropeFence, x, 2, 7, box);
            }
        }

        // v0.5.0 Signature wharf showcase: Tackle Box, Trophy Plaque, Curio Shelf, Sunken Crate, Cage & Chest
        placeBlock(level, HearthBlocks.TACKLE_BOX.defaultBlockState().setValue(TackleBoxBlock.FACING, Direction.SOUTH), 3, 2, 2, box);
        placeBlock(level, HearthBlocks.SUNKEN_CRATE.defaultBlockState(), 6, 2, 2, box);
        placeBlock(level, HearthBlocks.DRIFTWOOD_LOG.defaultBlockState(), 6, 2, 3, box);
        placeBlock(level, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 4, 4, 3, box);

        placeBlock(level, HearthBlocks.FISH_TROPHY_PLAQUE.defaultBlockState()
            .setValue(FishTrophyPlaqueBlock.FACING, Direction.SOUTH)
            .setValue(FishTrophyPlaqueBlock.WALL, true)
            .setValue(FishTrophyPlaqueBlock.GILDED, true), 4, 3, 2, box);
        BlockPos plaquePos = getWorldPos(4, 3, 2);
        if (box.isInside(plaquePos) && level.getBlockEntity(plaquePos) instanceof FishTrophyPlaqueBlockEntity plaque) {
            plaque.mountFish(FishRecord.createDefault("hearthharvest:bluefin_tuna", FishGrade.TROPHY, FishVariant.NORMAL, 0L, "Harbor Master"));
        }

        placeBlock(level, HearthBlocks.CURIO_SHELF.defaultBlockState().setValue(CurioShelfBlock.FACING, Direction.SOUTH), 5, 3, 2, box);
        BlockPos shelfPos = getWorldPos(5, 3, 2);
        if (box.isInside(shelfPos) && level.getBlockEntity(shelfPos) instanceof CurioShelfBlockEntity shelf) {
            shelf.tryPlaceItem(new ItemStack(HearthItems.DRIFT_BOTTLE));
            shelf.tryPlaceItem(new ItemStack(HearthItems.CONCH_SHELL));
            shelf.tryPlaceItem(new ItemStack(HearthItems.GLASS_FISHING_FLOAT));
        }

        placeBlock(level, HearthBlocks.AQUACULTURE_CAGE.defaultBlockState().setValue(AquacultureCageBlock.WATERLOGGED, true), 2, 0, 8, box);
        placeBlock(level, HearthBlocks.CRAB_TRAP.defaultBlockState().setValue(CrabTrapBlock.WATERLOGGED, true), 6, 0, 8, box);
        createChest(level, box, random, 2, 2, 2, ANGLER_WHARF_CHEST);
    }

    private static ResourceKey<LootTable> chestLoot(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, HearthHarvestApi.id(path));
    }
}
