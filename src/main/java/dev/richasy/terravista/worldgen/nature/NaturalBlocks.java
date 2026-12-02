package dev.richasy.terravista.worldgen.nature;

import dev.richasy.terravista.TerraVista;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import dev.richasy.terravista.terrain.landscape.SurfaceMaterials;

public final class NaturalBlocks {
    public static final Block LIMESTONE = register("limestone", Blocks.STONE);
    public static final Block WEATHERED_LIMESTONE = register("weathered_limestone", Blocks.STONE);
    public static final Block ALLUVIAL_SILT = register("alluvial_silt", Blocks.DIRT);
    public static final Block PEAT = register("peat", Blocks.MUD);

    public static void bootstrap() {
        net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents.modifyOutputEvent(
                net.minecraft.world.item.CreativeModeTabs.NATURAL_BLOCKS).register(entries -> {
                    entries.accept(LIMESTONE);
                    entries.accept(WEATHERED_LIMESTONE);
                    entries.accept(ALLUVIAL_SILT);
                    entries.accept(PEAT);
                });
    }

    public static SurfaceMaterials.Base surfaceBase(BlockState state) {
        if (state == null || state.is(Blocks.STONE) || state.is(Blocks.GRANITE)
                || state.is(Blocks.DIORITE) || state.is(Blocks.ANDESITE)) return SurfaceMaterials.Base.STONE;
        if (state.is(Blocks.DIRT) || state.is(Blocks.MUD) || state.is(Blocks.CLAY)) return SurfaceMaterials.Base.SOIL;
        if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)) return SurfaceMaterials.Base.GRASS;
        if (state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)) return SurfaceMaterials.Base.SAND;
        return state.is(Blocks.GRAVEL) ? SurfaceMaterials.Base.GRAVEL : SurfaceMaterials.Base.OTHER;
    }

    public static SurfaceMaterials.Base surfaceBase(BlockState state, boolean keepSedimentDeposits) {
        if (keepSedimentDeposits && state != null && (state.is(Blocks.CLAY) || state.is(Blocks.GRAVEL))) {
            return SurfaceMaterials.Base.OTHER;
        }
        return surfaceBase(state);
    }

    public static Block material(SurfaceMaterials.Material material) {
        return switch (material) {
            case KEEP -> null;
            case LIMESTONE -> LIMESTONE;
            case WEATHERED_LIMESTONE -> WEATHERED_LIMESTONE;
            case SILT -> ALLUVIAL_SILT;
            case PEAT -> PEAT;
            case SAND -> Blocks.SAND;
            case GRAVEL -> Blocks.GRAVEL;
            case EXPOSED_STONE -> Blocks.STONE;
            case COARSE_DIRT -> Blocks.COARSE_DIRT;
            case ROOTED_DIRT -> Blocks.ROOTED_DIRT;
            case PODZOL -> Blocks.PODZOL;
            case MOSS -> Blocks.MOSS_BLOCK;
            case MUD -> Blocks.MUD;
            case PACKED_MUD -> Blocks.PACKED_MUD;
            case RED_SAND -> Blocks.RED_SAND;
            case TERRACOTTA -> Blocks.TERRACOTTA;
            case RED_SANDSTONE -> Blocks.RED_SANDSTONE;
            case SANDSTONE -> Blocks.SANDSTONE;
            case TUFF -> Blocks.TUFF;
            case CALCITE -> Blocks.CALCITE;
        };
    }

    private static Block register(String name, Block base) {
        var id = TerraVista.id(name);
        var block = Registry.register(BuiltInRegistries.BLOCK, id, new Block(BlockBehaviour.Properties
                .ofFullCopy(base).setId(ResourceKey.create(Registries.BLOCK, id))
                .overrideLootTable(java.util.Optional.of(ResourceKey.create(Registries.LOOT_TABLE,
                        TerraVista.id("blocks/" + name))))));
        Registry.register(BuiltInRegistries.ITEM, id, new BlockItem(block, new Item.Properties()
                .setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix()));
        return block;
    }

    private NaturalBlocks() { }
}
