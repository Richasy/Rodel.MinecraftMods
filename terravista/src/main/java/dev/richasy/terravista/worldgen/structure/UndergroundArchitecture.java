package dev.richasy.terravista.worldgen.structure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.structures.StrongholdPieces;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

public final class UndergroundArchitecture {
    private UndergroundArchitecture() {}

    public static StructureStart plan(StructureStart start, boolean trial, ChunkGenerator generator, LevelHeightAccessor height,
                                      RandomState state, StructureTemplateManager templates, long seed) {
        var old = start.getPieces();
        var origin = start.getChunkPos().getMiddleBlockPosition(0);
        BlockPos landing;
        StructurePiece portal = null;
        if (trial) {
            var corridor = old.stream().filter(p -> path(p).equals("hallway/straight")
                    || path(p).equals("hallway/corridor_connector_1") || path(p).startsWith("corridor/straight_"))
                    .min(Comparator.comparingDouble(p -> horizontalDistance(origin, p.getBoundingBox().getCenter())))
                    .orElse(null);
            if (!(corridor instanceof PoolElementStructurePiece pool)) return start;
            BlockPos local = path(pool).startsWith("corridor/straight_") ? new BlockPos(9, 2, 2) : new BlockPos(2, 2, 1);
            landing = pool.getPosition().offset(StructureTemplate.transform(local, Mirror.NONE,
                    pool.getRotation(), BlockPos.ZERO));
        } else {
            var stairs = old.stream().filter(p -> p instanceof StrongholdPieces.StartPiece).findFirst().orElse(null);
            portal = old.stream().filter(p -> p instanceof StrongholdPieces.PortalRoom).findFirst().orElse(null);
            if (stairs == null || portal == null) return start;
            var box = stairs.getBoundingBox();
            var center = box.getCenter();
            landing = new BlockPos(center.getX(), box.minY() + 7, center.getZ())
                    .relative(stairs.getOrientation().getOpposite());
        }
        int x = landing.getX() - 7, z = landing.getZ() - 27;
        if (Math.abs(origin.getX() - x) + 40 > 120 || Math.abs(origin.getZ() - z) + 36 > 120) return start;
        int floor = landing.getY() + 7;
        for (var p : old) {
            var box = p.getBoundingBox();
            if (p != portal && box.intersects(x - 39, z - 6, x + 40, z + 33)) floor = Math.max(floor, box.maxY() + 2);
        }
        int surface = generator.getFirstOccupiedHeight(x, z - 5, Heightmap.Types.WORLD_SURFACE_WG, height, state);
        if (floor + 16 > surface || surface + 11 > height.getMaxY()) return start;
        int toe = generator.getFirstOccupiedHeight(x, z - 27, Heightmap.Types.WORLD_SURFACE_WG, height, state);
        if (Math.abs(toe - surface) > 18 || toe + 5 > height.getMaxY()) return start;
        if (generator.getBiomeSource() instanceof dev.richasy.terravista.worldgen.full.FullBiomeSource full
                && full.preset().value().world().properties.startingIsland
                && (Object)state instanceof dev.richasy.terravista.upstream.world.worldgen.FTFRandomState owner) {
            var context=owner.generatorContext();
            var island=context==null ? null : context.startingIsland();
            if(island!=null && island.weight(x,z)>0) {
                for(int dz:new int[]{0,-8,-27}) for(int dx:new int[]{-3,3}) {
                    var cell=context.climateCell(x+dx,z+dz);
                    if(cell.terrain.isShallowOcean() || cell.terrain.isDeepOcean()
                            || dev.richasy.terravista.worldgen.full.UpstreamHydrology.isWater(cell)) return start;
                }
            }
        }
        var result = new ArrayList<>(old);
        for (var part : HallPiece.Part.values()) if (trial || part != HallPiece.Part.WEST_WING)
            result.add(new HallPiece(part, x, floor, z, surface, toe, landing.getY(), trial, (int) seed ^ start.getChunkPos().hashCode()));
        if (trial) {
            var spawners = old.stream().filter(p -> path(p).startsWith("spawner/") && !path(p).startsWith("spawner/connectors/"))
                    .map(p -> (PoolElementStructurePiece) p).toList();
            var chosen = new ArrayList<PoolElementStructurePiece>();
            for (String kind : List.of("breeze", "melee", "ranged", "small_melee", "slow_ranged"))
                spawners.stream().filter(p -> path(p).startsWith("spawner/" + kind + "/")).findFirst().ifPresent(chosen::add);
            for (var p : spawners) if (!chosen.contains(p) && chosen.size() < 4) chosen.add(p);
            if (chosen.size() < 2) return start;
            for (int i = 0; i < Math.min(4, chosen.size()); i++) {
                int side = i % 2 == 0 ? -1 : 1;
                transplant(result, chosen.get(i), templates, new BlockPos(x + side * (i < 2 ? 21 : 29), floor + 1,
                        z + (i < 2 ? 18 : 25)), new BlockPos(1, 1, 1));
            }
            for (String kind : List.of("reward/vault", "reward/ominous_vault")) {
                var vault = old.stream().filter(p -> path(p).equals(kind)).findFirst().orElse(null);
                boolean ominous = kind.endsWith("ominous_vault");
                if (vault instanceof PoolElementStructurePiece p) transplant(result, p, templates,
                        new BlockPos(x + (ominous ? 34 : -34), floor + (ominous ? 1 : 2), z + 21),
                        new BlockPos(1, ominous ? 1 : 2, 1));
            }
        } else {
            result.remove(portal);
            result.add(new StrongholdPieces.PortalRoom(portal.getGenDepth(),
                    new BoundingBox(x + 24, floor, z + 16, x + 39, floor + 7, z + 26), Direction.EAST));
        }
        return new StructureStart(start.getStructure(), start.getChunkPos(), start.getReferences(), new PiecesContainer(result));
    }

    public static net.minecraft.world.phys.Vec3 eyeBearing(net.minecraft.server.level.ServerLevel level,
                                                          BlockPos from, net.minecraft.world.phys.Vec3 vanilla) {
        var target = BlockPos.containing(vanilla);
        if (horizontalDistance(target, from) > 112
                || !(level.getChunkSource().getGenerator().getBiomeSource() instanceof dev.richasy.terravista.worldgen.full.FullBiomeSource full)
                || full.preset().value().structures().architectureVersion != 1) return vanilla;
        // Only refine the result of the successful native lookup. Never search for or generate another start.
        var chunk = level.getChunkSource().getChunk(target.getX() >> 4, target.getZ() >> 4,
                net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS, false);
        if (chunk == null) return vanilla;
        var stronghold = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                .getOrThrow(net.minecraft.world.level.levelgen.structure.BuiltinStructures.STRONGHOLD).value();
        var start = chunk.getStartForStructure(stronghold);
        if (start == null || start.getPieces().isEmpty()) return vanilla;
        for (var piece : start.getPieces()) if (piece instanceof HallPiece hall && !hall.trial()) {
            var gate = hall.gate();
            var toe = hall.toe();
            if (from.getY() < gate.getY() - 12) return vanilla;
            boolean approaching = horizontalDistance(from, toe) < 11
                    || Math.abs(from.getX() - gate.getX()) <= 4 && from.getZ() >= toe.getZ()-2 && from.getZ() <= gate.getZ();
            return net.minecraft.world.phys.Vec3.atCenterOf(approaching ? gate.offset(0, 2, -7) : toe.above(2));
        }
        return vanilla;
    }

    private static double horizontalDistance(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    private static String path(StructurePiece p) {
        if (p instanceof PoolElementStructurePiece pool && pool.getElement() instanceof SinglePoolElement single) {
            var id = single.getTemplateLocation();
            if (id != null && id.getNamespace().equals("minecraft") && id.getPath().startsWith("trial_chambers/"))
                return id.getPath().substring("trial_chambers/".length());
        }
        return "";
    }

    private static void transplant(List<StructurePiece> pieces, PoolElementStructurePiece old, StructureTemplateManager templates,
                                   BlockPos target, BlockPos local) {
        var rotation = old.getRotation();
        var origin = target.subtract(StructureTemplate.transform(local, Mirror.NONE, rotation, BlockPos.ZERO));
        pieces.remove(old);
        pieces.add(new PoolElementStructurePiece(templates, old.getElement(), origin, old.getGroundLevelDelta(), rotation,
                old.getElement().getBoundingBox(templates, origin, rotation), LiquidSettings.IGNORE_WATERLOGGING));
    }
}
