package io.github.richasy.hearthharvest.content.worldgen;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Registers Hearth &amp; Harvest worldgen structure types and pieces. */
public final class HearthStructures {
    public static StructureType<HearthStructure> CULINARY_STRUCTURE_TYPE;
    public static StructurePieceType CULINARY_PIECE_TYPE;

    private HearthStructures() {}

    public static void register() {
        CULINARY_PIECE_TYPE = Registry.register(
            BuiltInRegistries.STRUCTURE_PIECE,
            HearthHarvestApi.id("culinary_structure_piece"),
            (StructurePieceType.ContextlessType) HearthStructurePiece::new
        );
        CULINARY_STRUCTURE_TYPE = Registry.register(
            BuiltInRegistries.STRUCTURE_TYPE,
            HearthHarvestApi.id("culinary_structure"),
            () -> HearthStructure.CODEC
        );
    }
}
