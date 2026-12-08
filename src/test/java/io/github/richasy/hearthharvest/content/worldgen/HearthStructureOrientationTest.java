package io.github.richasy.hearthharvest.content.worldgen;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies canonical local-to-world coordinate and direction transforms across all four
 * horizontal {@link HearthStructurePiece} orientations and all four structure variants.
 */
final class HearthStructureOrientationTest {
    @BeforeAll
    static void bootstrapMinecraftRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void localDirectionsMatchWorldPosStepsForAllFourOrientations() {
        for (Direction orientation : Direction.Plane.HORIZONTAL) {
            for (HearthStructure.Variant variant : HearthStructure.Variant.values()) {
                HearthStructurePiece piece = new HearthStructurePiece(100, 200, variant, orientation);
                assertEquals(variant, piece.variant());
                assertEquals(orientation, piece.getOrientation());
                assertEquals(HearthStructurePiece.PIECE_WIDTH, piece.getBoundingBox().getXSpan());
                assertEquals(HearthStructurePiece.PIECE_HEIGHT, piece.getBoundingBox().getYSpan());
                assertEquals(HearthStructurePiece.PIECE_DEPTH, piece.getBoundingBox().getZSpan());

                BlockPos center = piece.worldPosOf(4, 1, 4);
                assertEquals(
                    center.relative(piece.worldDirectionOf(HearthStructurePiece.LOCAL_PLUS_Z)),
                    piece.worldPosOf(4, 1, 5),
                    () -> "+Z step mismatch for orientation " + orientation
                );
                assertEquals(
                    center.relative(piece.worldDirectionOf(HearthStructurePiece.LOCAL_MINUS_Z)),
                    piece.worldPosOf(4, 1, 3),
                    () -> "-Z step mismatch for orientation " + orientation
                );
                assertEquals(
                    center.relative(piece.worldDirectionOf(HearthStructurePiece.LOCAL_PLUS_X)),
                    piece.worldPosOf(5, 1, 4),
                    () -> "+X step mismatch for orientation " + orientation
                );
                assertEquals(
                    center.relative(piece.worldDirectionOf(HearthStructurePiece.LOCAL_MINUS_X)),
                    piece.worldPosOf(3, 1, 4),
                    () -> "-X step mismatch for orientation " + orientation
                );
            }
        }
    }

    @Test
    void canonicalNorthOrientationMatchesVanillaStructurePieceCoordinateSystem() {
        HearthStructurePiece north = new HearthStructurePiece(1008, 672, HearthStructure.Variant.FARMSTEAD_KITCHEN, Direction.NORTH);
        // In canonical NORTH orientation, +Z moves toward world NORTH (decreasing world Z)
        assertEquals(Direction.NORTH, north.worldDirectionOf(HearthStructurePiece.LOCAL_PLUS_Z));
        assertEquals(Direction.SOUTH, north.worldDirectionOf(HearthStructurePiece.LOCAL_MINUS_Z));
        assertEquals(Direction.EAST, north.worldDirectionOf(HearthStructurePiece.LOCAL_PLUS_X));
        assertEquals(Direction.WEST, north.worldDirectionOf(HearthStructurePiece.LOCAL_MINUS_X));

        BlockPos z0 = north.worldPosOf(4, 0, 0);
        BlockPos z8 = north.worldPosOf(4, 0, 8);
        assertEquals(z0.getZ() - 8, z8.getZ(), "Local +Z must decrease world Z under NORTH orientation");
    }

    @Test
    void directionalBlockStatesMatchStructurePieceMirrorAndRotateInAllOrientations() {
        for (Direction orientation : Direction.Plane.HORIZONTAL) {
            HearthStructurePiece piece = new HearthStructurePiece(0, 0, HearthStructure.Variant.FARMSTEAD_KITCHEN, orientation);
            var mirror = piece.getMirror();
            var rotation = piece.getRotation();

            for (Direction localDir : Direction.Plane.HORIZONTAL) {
                Direction expected = piece.worldDirectionOf(localDir);

                BlockState stair = Blocks.SPRUCE_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING, localDir)
                    .mirror(mirror)
                    .rotate(rotation);
                assertEquals(expected, stair.getValue(StairBlock.FACING), () -> "Stair facing mismatch: " + orientation + " / " + localDir);

                BlockState door = Blocks.OAK_DOOR.defaultBlockState()
                    .setValue(DoorBlock.FACING, localDir)
                    .mirror(mirror)
                    .rotate(rotation);
                assertEquals(expected, door.getValue(DoorBlock.FACING), () -> "Door facing mismatch: " + orientation + " / " + localDir);

                BlockState chest = Blocks.CHEST.defaultBlockState()
                    .setValue(ChestBlock.FACING, localDir)
                    .mirror(mirror)
                    .rotate(rotation);
                assertEquals(expected, chest.getValue(ChestBlock.FACING), () -> "Chest facing mismatch: " + orientation + " / " + localDir);
            }

            // Glass panes aligned along X (z-constant wall) must connect along world +/-X axis
            BlockState paneX = Blocks.GLASS_PANE.defaultBlockState()
                .setValue(IronBarsBlock.EAST, true)
                .setValue(IronBarsBlock.WEST, true)
                .mirror(mirror)
                .rotate(rotation);
            Direction worldPlusX = piece.worldDirectionOf(HearthStructurePiece.LOCAL_PLUS_X);
            Direction worldMinusX = piece.worldDirectionOf(HearthStructurePiece.LOCAL_MINUS_X);
            assertTrue(paneX.getValue(IronBarsBlock.PROPERTY_BY_DIRECTION.get(worldPlusX)), "PaneX missing +X connection for " + orientation);
            assertTrue(paneX.getValue(IronBarsBlock.PROPERTY_BY_DIRECTION.get(worldMinusX)), "PaneX missing -X connection for " + orientation);
        }
    }
}
