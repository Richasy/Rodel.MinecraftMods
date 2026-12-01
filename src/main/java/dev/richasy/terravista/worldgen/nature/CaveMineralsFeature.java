package dev.richasy.terravista.worldgen.nature;

import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.Cell;
import dev.richasy.terravista.worldgen.compat.Feature;
import dev.richasy.terravista.worldgen.compat.FeaturePlaceContext;
import dev.richasy.terravista.worldgen.compat.NoneFeatureConfiguration;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Places depth-stratified, geologically coherent ore seams along exposed cave walls and
 * sparse natural glow lichen inside upper entrance galleries. Runs only for entranceVersion >= 5.
 */
public final class CaveMineralsFeature extends Feature<NoneFeatureConfiguration> {
    public static final CaveMineralsFeature INSTANCE = new CaveMineralsFeature();
    private static final Direction[] DIRECTIONS = Direction.values();

    private CaveMineralsFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    public static void bootstrap() {
        INSTANCE.register("cave_minerals");
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var state = level.getLevel().getChunkSource().randomState();
        if (!((Object) state instanceof FTFRandomState owner)) return false;
        GeneratorContext generator = owner.generatorContext();
        if (generator == null || generator.preset.caves().entranceVersion < 5) return false;

        int minX = context.origin().getX() & ~15;
        int minZ = context.origin().getZ() & ~15;
        var tile = generator.cache.provideAtChunk(minX >> 4, minZ >> 4);
        var random = context.random();
        int minY = Math.max(level.getMinY() + 6, -56);

        int[] surfaceY = new int[256];
        Cell[] cells = new Cell[256];
        int maxScanY = minY;
        boolean hasGallery = false;
        boolean hasDeepFeature = false;
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                Cell cell = tile.lookup(minX + lx, minZ + lz);
                int idx = (lz << 4) | lx;
                cells[idx] = cell;
                int sy = generator.levels.scale(cell.height);
                surfaceY[idx] = sy;
                int cap = Math.min(level.getMaxY() - 2, sy - 8);
                if (cap > maxScanY) maxScanY = cap;
                if (cell.natural != null) {
                    if (cell.natural.passage() != null || cell.natural.joiningPassage() != null) hasGallery = true;
                    if (cell.natural.deepPassage() != null || cell.natural.deepCaveBias() > 0) hasDeepFeature = true;
                }
            }
        }
        if (maxScanY <= minY) return false;

        // Collect exposed cave-wall host rock anchors on a fast 2x2x2 lattice.
        var anchors = new ArrayList<BlockPos>(64);
        var pos = new BlockPos.MutableBlockPos();
        var neighborPos = new BlockPos.MutableBlockPos();
        for (int lz = 1; lz < 16; lz += 2) {
            for (int lx = 1; lx < 16; lx += 2) {
                int idx = (lz << 4) | lx;
                int topY = Math.min(level.getMaxY() - 2, surfaceY[idx] - 8);
                if (topY <= minY) continue;
                int wx = minX + lx, wz = minZ + lz;
                for (int y = minY; y <= topY; y += 2) {
                    pos.set(wx, y, wz);
                    var block = level.getBlockState(pos);
                    if (!isHostRock(block)) continue;
                    if (touchesCaveAir(level, pos, neighborPos)) {
                        anchors.add(pos.immutable());
                    }
                }
            }
        }

        boolean changed = false;
        if (!anchors.isEmpty()) {
            int baseBudget = hasDeepFeature ? 10 : hasGallery ? 8 : 5;
            int extra = Math.min(4, anchors.size() / 24);
            int veins = Math.min(anchors.size(), baseBudget + extra);
            for (int i = 0; i < veins; i++) {
                int pick = i + random.nextInt(anchors.size() - i);
                BlockPos anchor = anchors.get(pick);
                anchors.set(pick, anchors.get(i));
                int idx = ((anchor.getZ() & 15) << 4) | (anchor.getX() & 15);
                Cell cell = cells[idx];
                changed |= growVein(level, anchor, surfaceY[idx] - 7, cell, random);
            }
        }

        if (hasGallery) {
            changed |= placeUpperGalleryLichen(level, cells, surfaceY, minX, minZ, random);
        }
        return changed;
    }

    private static boolean placeUpperGalleryLichen(WorldGenLevel level, Cell[] cells, int[] surfaceY,
                                                   int minX, int minZ, RandomSource random) {
        boolean changed = false;
        var pos = new BlockPos.MutableBlockPos();
        // Sparse natural glow lichen inside the upper entrance gallery only; deep ramps and deep hubs stay dark.
        for (int lz = 1; lz < 15; lz += 4) {
            for (int lx = 1; lx < 15; lx += 4) {
                int idx = (lz << 4) | lx;
                Cell cell = cells[idx];
                if (cell.natural == null) continue;
                var sec = cell.natural.passage() != null ? cell.natural.passage() : cell.natural.joiningPassage();
                if (sec == null) continue;
                int wx = minX + lx, wz = minZ + lz;
                int sy = surfaceY[idx];
                float shift = sy - cell.natural.rawHeight();
                int floorY = Math.max(level.getMinY() + 2, (int) Math.floor(sec.floor() + sec.lip() * shift));
                int ceilY = Math.min(sy - 3, (int) Math.ceil(sec.top(sy, shift)));
                if (ceilY <= floorY + 2) continue;
                // Only softly light the upper cave zone (avoid lighting below Y=28).
                if (floorY < 28) continue;
                int targetY = Math.min(ceilY - 1, floorY + 1 + random.nextInt(Math.min(3, ceilY - floorY - 1)));
                pos.set(wx, targetY, wz);
                if (!level.getBlockState(pos).isAir()) continue;
                // Prefer walls/floor edges where glow lichen looks organic.
                BlockState lichen = CaveMouthFeature.attachGlowLichen(level, pos);
                if (lichen != null && level.setBlock(pos, lichen, 2)) {
                    changed = true;
                }
            }
        }
        return changed;
    }

    private static boolean growVein(WorldGenLevel level, BlockPos anchor, int maxY, Cell cell, RandomSource random) {
        int y = anchor.getY();
        float carbonate = cell.natural != null ? cell.natural.carbonate() : 0;
        boolean volcanic = cell.natural != null && cell.natural.volcanic();
        OreKind kind = chooseOre(y, carbonate, volcanic, random);
        int size = kind.minSize + random.nextInt(kind.maxSize - kind.minSize + 1);
        boolean placeRawCore = (kind == OreKind.IRON || kind == OreKind.COPPER) && y < -12 && size >= 6 && random.nextInt(5) == 0;

        int cx = anchor.getX(), cy = anchor.getY(), cz = anchor.getZ();
        int minChunkX = cx & ~15, maxChunkX = minChunkX + 15;
        int minChunkZ = cz & ~15, maxChunkZ = minChunkZ + 15;
        var pos = new BlockPos.MutableBlockPos();
        boolean placedAny = false;
        int placed = 0;
        for (int step = 0; step < size * 2 && placed < size; step++) {
            if (cx >= minChunkX && cx <= maxChunkX && cz >= minChunkZ && cz <= maxChunkZ
                    && cy >= level.getMinY() + 4 && cy <= maxY) {
                pos.set(cx, cy, cz);
                BlockState before = level.getBlockState(pos);
                if (isHostRock(before)) {
                    boolean deep = cy < 0 || before.is(Blocks.DEEPSLATE) || before.is(Blocks.TUFF);
                    Block oreBlock = (placeRawCore && placed == 1)
                            ? (kind == OreKind.IRON ? Blocks.RAW_IRON_BLOCK : Blocks.RAW_COPPER_BLOCK)
                            : (deep ? kind.deepslate : kind.stone);
                    if (level.setBlock(pos, oreBlock.defaultBlockState(), 2)) {
                        placedAny = true;
                        placed++;
                    }
                }
            }
            Direction dir = DIRECTIONS[random.nextInt(DIRECTIONS.length)];
            cx += dir.getStepX();
            cy += dir.getStepY();
            cz += dir.getStepZ();
        }
        return placedAny;
    }

    private static OreKind chooseOre(int y, float carbonate, boolean volcanic, RandomSource random) {
        int roll = random.nextInt(100);
        if (y >= 28) {
            if (roll < 40) return OreKind.COAL;
            if (roll < 70) return OreKind.COPPER;
            return OreKind.IRON;
        }
        if (y >= 0) {
            int lapisTop = carbonate > 0.55f ? 22 : 14;
            if (roll < 36) return OreKind.IRON;
            if (roll < 54) return OreKind.COPPER;
            if (roll < 70) return OreKind.GOLD;
            if (roll < 70 + lapisTop) return OreKind.LAPIS;
            return OreKind.COAL;
        }
        // Deep deepslate cavern strata (Y < 0): rich visible iron, gold, redstone, lapis and diamond veins.
        int diamondWeight = y <= -16 ? 22 : 14;
        int goldWeight = volcanic ? 25 : 18;
        int lapisWeight = carbonate > 0.55f ? 19 : 14;
        int redstoneWeight = 21;
        if (roll < diamondWeight) return OreKind.DIAMOND;
        if (roll < diamondWeight + goldWeight) return OreKind.GOLD;
        if (roll < diamondWeight + goldWeight + redstoneWeight) return OreKind.REDSTONE;
        if (roll < diamondWeight + goldWeight + redstoneWeight + lapisWeight) return OreKind.LAPIS;
        return OreKind.IRON;
    }

    private static boolean touchesCaveAir(WorldGenLevel level, BlockPos pos, BlockPos.MutableBlockPos scratch) {
        for (Direction dir : DIRECTIONS) {
            scratch.setWithOffset(pos, dir);
            BlockState state = level.getBlockState(scratch);
            if (state.is(Blocks.CAVE_AIR) || state.isAir()) return true;
        }
        return false;
    }

    private static boolean isHostRock(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(NaturalBlocks.LIMESTONE)
                || state.is(NaturalBlocks.WEATHERED_LIMESTONE);
    }

    private enum OreKind {
        COAL(Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE, 4, 8),
        COPPER(Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE, 4, 7),
        IRON(Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE, 4, 7),
        GOLD(Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE, 3, 5),
        LAPIS(Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE, 3, 5),
        REDSTONE(Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE, 4, 6),
        DIAMOND(Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE, 2, 5);

        final Block stone;
        final Block deepslate;
        final int minSize;
        final int maxSize;

        OreKind(Block stone, Block deepslate, int minSize, int maxSize) {
            this.stone = stone;
            this.deepslate = deepslate;
            this.minSize = minSize;
            this.maxSize = maxSize;
        }
    }
}
