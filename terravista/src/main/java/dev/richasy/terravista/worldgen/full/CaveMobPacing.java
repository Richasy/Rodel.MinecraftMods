package dev.richasy.terravista.worldgen.full;

import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.worldgen.nature.NaturalBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Prevents vanilla's Overworld hostile mob cap from concentrating into a single shallow cave
 * pocket or beneath an ocean-isolated survival island, while leaving surface nights, spawners,
 * trial chambers and player-built mob farms untouched.
 */
public final class CaveMobPacing {
    private CaveMobPacing() {
    }

    public static boolean allowsUndergroundMonsterSpawn(ServerLevel level, MobCategory category, BlockPos pos) {
        if (category != MobCategory.MONSTER) return true;
        var randomState = level.getChunkSource().randomState();
        if (!((Object) randomState instanceof FTFRandomState owner)) return true;
        GeneratorContext context = owner.generatorContext();
        if (context == null || context.preset.caves().entranceVersion < 5) return true;
        // Never alter surface / open-sky nighttime spawning.
        if (level.getBrightness(LightLayer.SKY, pos) > 0) return true;
        // Only pace natural cave terrain; leave player-built cobblestone/brick/wood farms unaffected.
        if (!isNaturalCaveFloor(level.getBlockState(pos.below()))) return true;

        var cell = context.climateCell(pos.getX(), pos.getZ());
        if (cell.natural != null && isInUpperEntrance(cell.natural, pos.getY(), context.levels.scale(cell.height))) {
            int nearEntrance = countMonsters(level, pos, 24, 12);
            if (nearEntrance >= 2) return false;
        }

        var island = context.startingIsland();
        boolean onIsland = island != null && island.weight(pos.getX(), pos.getZ()) > 0.5f;
        int nearRadius = onIsland ? 20 : 18;
        int nearCap = onIsland ? 4 : 5;
        if (countMonsters(level, pos, nearRadius, 12) >= nearCap) return false;

        int broadRadius = onIsland ? 44 : 36;
        int broadCap = onIsland ? 12 : 14;
        return countMonsters(level, pos, broadRadius, 22) < broadCap;
    }

    private static boolean isInUpperEntrance(dev.richasy.terravista.terrain.landscape.NaturalColumn natural,
                                             int y, int surfaceY) {
        float shift = surfaceY - natural.rawHeight();
        if (inSection(natural.passage(), y, surfaceY, shift)
                || inSection(natural.joiningPassage(), y, surfaceY, shift)) {
            return true;
        }
        return natural.mouthWeight() > 0.1f && y >= surfaceY - 24;
    }

    private static boolean inSection(dev.richasy.terravista.terrain.landscape.CaveGallery.Section section,
                                     int y, int surfaceY, float shift) {
        if (section == null) return false;
        float floor = section.floor() + section.lip() * shift;
        float ceiling = section.top(surfaceY, shift);
        return y >= floor - 4 && y <= ceiling + 4;
    }

    static boolean isNaturalCaveFloor(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.DIRT)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.CLAY)
                || state.is(Blocks.MOSS_BLOCK)
                || state.is(Blocks.DRIPSTONE_BLOCK)
                || state.is(Blocks.CALCITE)
                || state.is(Blocks.SANDSTONE)
                || state.is(Blocks.BASALT)
                || state.is(Blocks.SMOOTH_BASALT)
                || state.is(Blocks.BLACKSTONE)
                || state.is(NaturalBlocks.LIMESTONE)
                || state.is(NaturalBlocks.WEATHERED_LIMESTONE)
                || state.is(NaturalBlocks.ALLUVIAL_SILT)
                || state.is(NaturalBlocks.PEAT);
    }

    private static int countMonsters(ServerLevel level, BlockPos pos, int horizontal, int vertical) {
        AABB box = new AABB(
                pos.getX() - horizontal, pos.getY() - vertical, pos.getZ() - horizontal,
                pos.getX() + horizontal + 1, pos.getY() + vertical + 1, pos.getZ() + horizontal + 1);
        return level.getEntitiesOfClass(Monster.class, box, Entity::isAlive).size();
    }
}
