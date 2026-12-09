package dev.richasy.terravista.worldgen.full;

import dev.richasy.terravista.mixin.SinglePoolTemplateAccessor;
import dev.richasy.terravista.terrain.landscape.LivingRegions.Site;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.SpawnType;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/** Pick the first home from the same regional plan that operates in the rest of the world. */
public final class LivingStart {
    private LivingStart() {}
    public record Choice(BlockPos ground, Site site, BlockPos resident) {}
    private record Home(BlockPos pos, Site site, double score) {}
    private record Neighbor(Home home, ChunkPos chunk, double cost) {}

    public static Choice choose(ServerLevel level, GeneratorContext context, BlockPos fallback) {
        var properties=context.preset.world().properties;
        var unchanged=new Choice(fallback,null,null);
        if(properties.livingRegionVersion==0 || properties.startingIsland || properties.spawnType!=SpawnType.CONTINENT_CENTER
                || !(context.generator.getHeightmap().terrain() instanceof CoupledLandscape terrain)) return unchanged;
        var regions=terrain.mainlandRegions(fallback.getX(),fallback.getZ()).stream()
                .filter(s->distance(s.x(),s.z(),fallback)<=6144)
                .sorted(Comparator.comparingDouble(s->distance(s.x(),s.z(),fallback))).limit(6).toList();
        if(regions.isEmpty())return unchanged;
        var chunks=level.getChunkSource();
        var source=chunks.getGenerator().getBiomeSource();
        var climate=chunks.randomState().createClimateSampler(SamplerContext.EMPTY_UNCACHED);
        var resolver=source instanceof FullBiomeSource full ? full.createSurfaceSurveyResolver(climate) : source.createResolver(climate);
        var homes=new ArrayList<Home>();
        for(var site:regions) {
            var home=survey(level,context,resolver,site,fallback);
            if(home!=null)homes.add(home);
        }
        if(homes.isEmpty())return unchanged;
        homes.sort(Comparator.comparingDouble(Home::score).reversed());
        var best=homes.getFirst();
        if(level.structureManager().shouldGenerateStructures()) {
            var attempts=new ArrayList<Neighbor>();
            for(var home:homes) nearby(level,context,resolver,home,attempts);
            attempts.sort(Comparator.comparingDouble(Neighbor::cost));
            var inspected=new HashMap<ChunkPos,List<BlockPos>>();
            for(var attempt:attempts) {
                var candidates=inspected.get(attempt.chunk);
                if(candidates==null) {
                    if(inspected.size()>=8)continue;
                    var cp=attempt.chunk;
                    var chunk=chunks.getChunk(cp.x(),cp.z(),ChunkStatus.STRUCTURE_STARTS,true);
                    var registry=level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
                    candidates=new ArrayList<>();
                    for(var entry:chunk.getAllStarts().entrySet()) {
                        if(registry.wrapAsHolder(entry.getKey()).is(StructureTags.VILLAGE))
                            candidates.addAll(residents(entry.getValue()));
                    }
                    inspected.put(cp,candidates);
                }
                for(var resident:candidates) if(distance(resident.getX(),resident.getZ(),attempt.home.pos)<=608
                        && reachable(context,attempt.home.pos,resident))
                    return new Choice(attempt.home.pos,attempt.home.site,resident);
            }
        }
        return new Choice(best.pos,best.site,null);
    }

    private static Home survey(ServerLevel level, GeneratorContext c, NoiseBiomeResolver resolver, Site site, BlockPos origin) {
        int cx=(site.x()&~15)+8, cz=(site.z()&~15)+8;
        var cover=new HashMap<Holder<Biome>,Integer>();
        int woodland=0, open=0;
        double water=Double.POSITIVE_INFINITY, bestFit=Double.NEGATIVE_INFINITY;
        BlockPos ground=null;
        for(int j=-2;j<=2;j++)for(int i=-2;i<=2;i++) {
            int x=cx+i*112,z=cz+j*112;
            if(!level.getWorldBorder().isWithinBounds(x,z))continue;
            var cell=c.climateCell(x,z);
            if(cell.livingRegion==null || !cell.livingRegion.equals(site) || cell.regionWeight<0.08f)continue;
            water=Math.min(water,cell.natural.waterDistance());
            if(cell.terrain.isSubmerged() || cell.terrain.isWetland())continue;
            var biome=resolver.getNoiseBiome(x>>2,(c.levels.scale(cell.height)+4)>>2,z>>2);
            cover.merge(biome,1,Integer::sum);
            boolean forest=biome.is(BiomeTags.IS_FOREST)||biome.is(BiomeTags.IS_TAIGA)||biome.is(BiomeTags.IS_JUNGLE);
            boolean meadow=!forest && (biome.is(BiomeTags.HAS_VILLAGE_PLAINS)||biome.is(BiomeTags.HAS_VILLAGE_SNOWY)
                    || biome.is(BiomeTags.HAS_VILLAGE_SAVANNA));
            if(forest)woodland++;
            if(meadow)open++;
            double fit=cell.regionWeight*5+(meadow?4:0)-Math.abs(cell.natural.waterDistance()-95)*0.012
                    -Math.max(0,cell.natural.rawHeight()-c.levels.waterY-32)*0.14;
            if(fit>bestFit && UpstreamSpawnFinder.dryPatch(c,x,z)) {
                ground=new BlockPos(x,0,z);bestFit=fit;
            }
        }
        if(ground==null)return null;
        long substantial=cover.values().stream().filter(n->n>=2).count();
        double score=bestFit+Math.min(5,substantial)*3+Math.min(3,woodland)*2+Math.min(3,open)*2
                +(water<96?4:0)-distance(ground.getX(),ground.getZ(),origin)/700;
        return new Home(ground,site,score);
    }

    private static void nearby(ServerLevel level, GeneratorContext c, NoiseBiomeResolver resolver, Home home,List<Neighbor> out) {
        var state=level.getChunkSource().getGeneratorState(); var found=new HashSet<ChunkPos>();
        var center=ChunkPos.containing(home.pos);
        for(var holder:state.possibleStructureSets()) {
            var set=holder.value();
            if(!(set.placement() instanceof RandomSpreadStructurePlacement spread)
                    || set.structures().stream().noneMatch(entry->entry.structure().is(StructureTags.VILLAGE)))continue;
            int spacing=spread.spacing(), reach=Math.min(3,1+38/spacing);
            int ox=Math.floorDiv(center.x(),spacing)*spacing, oz=Math.floorDiv(center.z(),spacing)*spacing;
            for(int j=-reach;j<=reach;j++)for(int i=-reach;i<=reach;i++) {
                var cp=spread.getPotentialStructureChunk(state.getLevelSeed(),ox+i*spacing,oz+j*spacing);
                int x=cp.getMiddleBlockX(),z=cp.getMiddleBlockZ();
                double d=distance(x,z,home.pos);
                if(d>600 || !level.getWorldBorder().isWithinBounds(cp) || found.contains(cp)
                        || !spread.isStructureChunk(state,cp.x(),cp.z()))continue;
                var cell=c.climateCell(x,z);
                if(cell.terrain.isSubmerged())continue;
                var biome=resolver.getNoiseBiome(x>>2,(c.levels.scale(cell.height)+4)>>2,z>>2);
                if(set.structures().stream().noneMatch(entry->entry.structure().is(StructureTags.VILLAGE)
                        && entry.structure().value().biomes().contains(biome)))continue;
                found.add(cp);out.add(new Neighbor(home,cp,d/32-home.score));
            }
        }
    }

    public static List<BlockPos> residents(StructureStart start) {
        if(start==null || start.getPieces().isEmpty())return List.of();
        var result=new ArrayList<BlockPos>();
        for(var piece:start.getPieces()) if(piece instanceof PoolElementStructurePiece pool
                && pool.getElement() instanceof SinglePoolTemplateAccessor single) {
            var id=single.terravista$template().left().orElse(null);
            if(id!=null && id.getNamespace().equals("minecraft") && id.getPath().startsWith("village/")
                    && id.getPath().contains("/villagers/") && !id.getPath().contains("/zombie/"))
                result.add(piece.getBoundingBox().getCenter());
        }
        return result;
    }

    private static boolean reachable(GeneratorContext c,BlockPos a,BlockPos b) {
        int steps=Math.max(1,(int)Math.ceil(distance(b.getX(),b.getZ(),a)/48));
        for(int i=1;i<steps;i++) {
            var cell=c.climateCell(a.getX()+(b.getX()-a.getX())*i/steps,a.getZ()+(b.getZ()-a.getZ())*i/steps);
            if(cell.terrain.isDeepOcean() || cell.terrain.isShallowOcean() || cell.terrain.isVolcano())return false;
        }
        return true;
    }

    private static double distance(int x,int z,BlockPos p) {return Math.hypot((double)x-p.getX(),(double)z-p.getZ());}
}
