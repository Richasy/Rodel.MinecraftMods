package dev.richasy.terravista.worldgen.structure;

import dev.richasy.terravista.TerraVista;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

public final class HallPiece extends StructurePiece {
    private static final StructurePieceType TYPE = (context, tag) -> new HallPiece(tag);
    enum Part { COURT, EAST_WING, WEST_WING, STAIR, GATE, FLUE }
    private final Part part;
    private final int originX, originZ, originY, gateLevel, courtLevel, toeLevel, patina;
    private final boolean trial;

    public static void bootstrap() {
        Registry.register(BuiltInRegistries.STRUCTURE_PIECE, TerraVista.id("underground_hall"), TYPE);
    }

    HallPiece(Part part, int x, int floor, int z, int surface, int toe, int landing, boolean trial, int patina) {
        super(TYPE, 0, switch (part) {
            case COURT -> new BoundingBox(x-12, floor, z+5, x+12, floor+14, z+32);
            case WEST_WING -> new BoundingBox(x-36, floor, z+12, x-12, floor+10, z+30);
            case EAST_WING -> new BoundingBox(x+12, floor, z+(trial?12:17), x+(trial?36:23), floor+10, z+(trial?30:25));
            case STAIR -> new BoundingBox(x-5, floor, z-5, x+5, surface+5, z+5);
            case GATE -> new BoundingBox(x-9, Math.min(toe,surface)-8, z-27, x+9, Math.max(toe+5,surface+11), z+6);
            case FLUE -> new BoundingBox(x+6, landing, z+26, x+8, floor, z+28);
        });
        this.part = part;
        originX = x - boundingBox.minX();
        originZ = z - boundingBox.minZ();
        originY = landing - boundingBox.minY();
        gateLevel = surface - landing;
        courtLevel = floor - landing;
        toeLevel = toe - surface;
        this.trial = trial;
        this.patina = patina;
    }

    private HallPiece(CompoundTag tag) {
        super(TYPE, tag);
        part = Part.valueOf(tag.getStringOr("Part", "COURT"));
        originX = tag.getIntOr("OriginX", 0);
        originY = tag.getIntOr("OriginY", 0);
        originZ = tag.getIntOr("OriginZ", 0);
        gateLevel = tag.getIntOr("Gate", 0);
        courtLevel = tag.getIntOr("Court", 0);
        toeLevel = tag.getIntOr("Toe", 0);
        trial = tag.getBooleanOr("Trial", false);
        patina = tag.getIntOr("Patina", 0);
    }

    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("Gate", gateLevel);
        tag.putInt("Court", courtLevel);
        tag.putBoolean("Trial", trial);
        tag.putInt("Patina", patina);
        tag.putString("Part", part.name());
        tag.putInt("Toe", toeLevel);
        tag.putInt("OriginX", originX);
        tag.putInt("OriginY", originY);
        tag.putInt("OriginZ", originZ);
    }

    public BlockPos gate() { return new BlockPos(boundingBox.minX() + originX, boundingBox.minY() + originY + gateLevel, boundingBox.minZ() + originZ); }
    public int courtY() { return boundingBox.minY() + originY + courtLevel; }
    public BlockPos toe() { return gate().offset(0, toeLevel, -27); }
    public boolean trial() { return trial; }

    @Override public void postProcess(WorldGenLevel level, StructureManager manager, ChunkGenerator generator, RandomSource random,
                                      BoundingBox clip, ChunkPos chunk, BlockPos pivot) {
        var gate = gate();
        var pos = new BlockPos.MutableBlockPos();
        for (int wz = Math.max(clip.minZ(), boundingBox.minZ()); wz <= Math.min(clip.maxZ(), boundingBox.maxZ()); wz++) {
            for (int wx = Math.max(clip.minX(), boundingBox.minX()); wx <= Math.min(clip.maxX(), boundingBox.maxX()); wx++) {
                int x = wx - gate.getX(), z = wz - gate.getZ();
                for (int wy=Math.max(clip.minY(),boundingBox.minY()); wy<=Math.min(clip.maxY(),boundingBox.maxY()); wy++) {
                    int h = wy - boundingBox.minY() - originY;
                    Block block = switch (part) {
                        case STAIR -> stairTower(x,h,z);
                        case GATE -> gatehouse(x,h-gateLevel,z);
                        case FLUE -> x==7 && z==27 ? Blocks.LADDER : Math.abs(x-7)+Math.abs(z-27)==1 && (x==8 || h>=4)
                                ? masonry(x,h,z) : null;
                        default -> planCourt(x,h-courtLevel,z);
                    };
                    if (block == null) continue;
                    pos.set(wx, wy, wz);
                    if (part==Part.FLUE && h<courtLevel && level.getBlockState(pos).hasBlockEntity()) continue;
                    BlockState state = block.defaultBlockState();
                    if (block == Blocks.LADDER) state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST);
                    if (block == Blocks.COPPER_BULB.waxed().exposed()) state = state.setValue(BlockStateProperties.LIT, true);
                    level.setBlock(pos, state, 2);
                }
            }
        }
    }

    // Two treads per vertical block, with a full landing below the last flight. No open drop down the centre.
    private Block stairTower(int x, int h, int z) {
        int ax = Math.abs(x), az = Math.abs(z), radius = Math.max(ax, az);
        if (h == courtLevel) return paving(x, z);
        if (h > gateLevel + 4) return h == gateLevel + 5 ? masonry(x, h, z) : null;
        if (radius >= 4) {
            if (z >= 4 && ax <= 2 && h <= courtLevel + 4) return Blocks.CAVE_AIR;
            if (z <= -4 && ax <= 2 && h >= gateLevel && h <= gateLevel + 4 - ax / 2)
                return h == gateLevel ? paving(x, z) : Blocks.AIR;
            if ((ax == 4 || az == 4) && radius == 4 && Math.floorMod(h - courtLevel, 9) == 3 && x == 4 && z == 0)
                return lamp();
            return masonry(x, h, z);
        }
        if (radius <= 1) return h % 5 == 0 ? trim() : masonry(x, h, z);
        int xx = ax >= az ? Integer.signum(x) * 3 : x, zz = az >= ax ? Integer.signum(z) * 3 : z;
        int index = zz == -3 ? Math.floorMod(xx, 24) : xx == 3 ? 6 + zz
                : zz == 3 ? 12 - xx : 18 - zz;
        if (h <= gateLevel && Math.floorMod(gateLevel - h - index / 2, 12) == 0) return paving(x, z);
        return Blocks.CAVE_AIR;
    }

    private Block gatehouse(int x, int h, int z) {
        int a = Math.abs(x);
        if (a <= 5 && Math.abs(z) <= 5) return null;
        if (a <= 3 && z <= -6) {
            int step = Math.round(toeLevel * Math.clamp((-9-z)/18f,0,1));
            if (h < step - 6) return null;
            if (h <= step) return h == step ? paving(x, z) : masonry(x,h,z);
            if (h <= step + 4 - a / 2) return Blocks.AIR;
        }
        if (a >= 4 && a <= (trial ? 6 : 8) && z >= -9 && z <= -3 && !(a >= 7 && (z == -9 || z == -3))) {
            int height = (trial ? 5 : 8) + (x < 0 ? 1 : -1);
            if (h < 0) return masonry(x, h, z);
            if (h == height + 1 && (a + z & 1) == 0) return trim();
            if (h > height) return null;
            if ((z == -8 || z == -4) && a == 5 && h == 4) return lamp();
            if (a == 6 && h >= 3 && h <= height - 2 && (z == -9 || z == -3)) return Blocks.AIR;
            if (h == 1 || h == height - 1) return trim();
            return masonry(x, h, z);
        }
        if (a <= 4 && z >= -8 && z <= -6 && h >= 5 - a / 2 && h <= (trial ? 6 : 7) - a / 3)
            return h == 5 - a / 2 ? trim() : masonry(x, h, z);
        return null;
    }

    private Block planCourt(int x, int h, int z) {
        int a = Math.abs(x);
        if (z >= 5 && z <= 10 && a <= 4) {
            if (h == 0) return paving(x, z);
            if (h <= 6 - a / 2) return a == 4 ? masonry(x, h, z) : Blocks.CAVE_AIR;
            return h <= 7 ? masonry(x, h, z) : null;
        }
        boolean nave = a <= 12 && z >= 10 && z <= 32;
        boolean aisle = trial ? a >= 12 && a <= 36 && z >= 12 && z <= 30
                : x >= 12 && x <= 23 && z >= 17 && z <= 25;
        if (!nave && !aisle) return null;
        int height = nave ? (trial ? 10 : 9) + (12 - a) / 3 : trial ? 6 + Math.min(3, (9 - Math.abs(z - 21)) / 2) : 6;
        if (h > height) return null;
        if (h == 0) return paving(x, z);
        boolean door = (z == 10 && a <= 2 || a == 12 && (trial || x > 0) && Math.abs(z - 21) <= 2
                || !trial && x == 23 && Math.abs(z - 21) <= 1) && h <= 4;
        if (door) return Blocks.CAVE_AIR;
        boolean wall = nave ? a == 12 || z == 10 || z == 32
                : trial ? a == 36 || z == 12 || z == 30 : x == 23 || z == 17 || z == 25;
        if (wall || h == height) {
            if (wall && (z == 10 || z == 32) && a == 6 && h == 4) return lamp();
            if (wall && z % 7 == 0 && h == 4 && (a == 12 || a == 36)) return lamp();
            if (!trial && a == 12 && x > 0 && (z == 18 || z == 24) && h >= 1 && h <= 5)
                return Blocks.CHISELED_STONE_BRICKS;
            if (h == 2 || h == height - 1 || h == height && (z - 11) % 7 == 0) return trim();
            return masonry(x, h, z);
        }
        if (nave && (z == 13 || z == 21 || z == 29)) {
            if (a == 8 || a == 9 && h <= 2 || a >= 5 && a <= 9 && h >= height - 1 - (a - 5) / 2)
                return h == 2 || h == 7 ? trim() : masonry(x, h, z);
            if (a == 7 && h == 4) return trim();
            if (a == 7 && h == 5) return lamp();
        }
        if (trial && aisle && (a == 24 || a == 27) && (z == 15 || z == 26) && h <= (a == 27 ? 3 : 2))
            return h == 1 ? trim() : masonry(x, h, z);
        if (!trial && nave && z >= 18 && z <= 24 && a <= 3 && (a == 3 || z == 18 || z == 24) && h == 1)
            return Blocks.STONE_BRICK_SLAB;
        return Blocks.CAVE_AIR;
    }

    private Block masonry(int x, int h, int z) {
        int n = Math.floorMod(x * 7349 ^ h * 373 ^ z * 9151 ^ patina, 23);
        return trial ? n < 3 ? Blocks.CHISELED_TUFF : n < 9 ? Blocks.POLISHED_TUFF : Blocks.TUFF_BRICKS
                : n < 3 ? Blocks.MOSSY_STONE_BRICKS : n < 7 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS;
    }

    private Block trim() { return trial ? Blocks.POLISHED_TUFF : Blocks.DEEPSLATE_BRICKS; }
    private Block lamp() { return trial ? Blocks.COPPER_BULB.waxed().exposed() : Blocks.TORCH; }
    private Block paving(int x, int z) {
        if (trial && Math.abs(x) == 4 && z % 4 == 0) return Blocks.CUT_COPPER.waxed().weathered();
        if (Math.abs(x) == 3 || Math.floorMod(z, 8) == 0) return trim();
        return masonry(x, 0, z);
    }
}
