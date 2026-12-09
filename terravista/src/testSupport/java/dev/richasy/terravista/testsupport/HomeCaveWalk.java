package dev.richasy.terravista.testsupport;

import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape;
import dev.richasy.terravista.worldgen.nature.CaveMouthFeature;
import dev.richasy.terravista.terrain.landscape.CaveMouth;
import dev.richasy.terravista.terrain.landscape.CaveGallery;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Diagnostic only. Find a continuous path in the actual decorated chunks, including the first approach from daylight. */
public final class HomeCaveWalk {
    public record Evidence(String kind,boolean added,boolean rib,float length,float dx,float dz,List<Integer> mouth,
                           List<Integer> outside,List<Integer> landing,int steps,int maxHeadroom,int coveredSteps,int stoneFootings) {}
    private record Column(float t,float floor) {}

    public static Evidence inspect(ServerLevel level) {
        var c=((FTFRandomState)(Object)level.getChunkSource().randomState()).generatorContext();
        var terrain=(CoupledLandscape)c.generator.getHeightmap().terrain();
        var mine=terrain.homeMine();
        if(mine==null)throw new IllegalStateException("Missing guaranteed main island cave");
        return inspect(level,CaveMouthFeature.resolve(c,mine.mouth()),mine.inward(),mine.added(),-18);
    }

    public static Evidence inspectHollow(ServerLevel level,CaveGallery.Leg leg) {
        var mouth=new CaveMouth(leg.x(),leg.y(),leg.z(),leg.dx(),leg.dz(),leg.mouthWidth(),false,0,leg.approachY());
        return inspect(level,mouth,leg,true,-4);
    }

    private static Evidence inspect(ServerLevel level,CaveMouth m,CaveGallery.Leg leg,boolean added,int outside) {
        var c=((FTFRandomState)(Object)level.getChunkSource().randomState()).generatorContext();
        var columns=new HashMap<Long,Column>();
        var prev=new HashMap<BlockPos,BlockPos>();var todo=new ArrayDeque<BlockPos>();
        float furthest=-100;
        int margin=(int)Math.ceil(Math.abs(leg.bend()))+8;
        for(int z=(int)Math.floor(Math.min(leg.zAt(-22),leg.zAt(leg.length())))-margin;
            z<=Math.ceil(Math.max(leg.zAt(-22),leg.zAt(leg.length())))+margin;z++){
            for(int x=(int)Math.floor(Math.min(leg.xAt(-22),leg.xAt(leg.length())))-margin;
                x<=Math.ceil(Math.max(leg.xAt(-22),leg.xAt(leg.length())))+margin;x++){
                float t=m.forward(x,z);if(t< -23||t>leg.length()+2 || Math.abs(m.side(x,z)-leg.offset(t))>(t<13?4.5f:5.5f))continue;
                var cell=c.cache.provideAtChunk(x>>4,z>>4).lookup(x,z);
                var section=leg.section(x,z);
                float floor=outside==-4 ? leg.floor(t) : t<9 ? m.floor(t) : leg.floor(t)+(section==null?0:section.lip())*(c.levels.scale(cell.height)-cell.natural.rawHeight());
                columns.put(key(x,z),new Column(t,floor));
                if(t>=outside || t<outside-5)continue;
                var chunk=level.getChunk(x>>4,z>>4);
                int y=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x&15,z&15);
                var foot=new BlockPos(x,y,z);
                if(Math.abs(y-floor)<=5 && stands(level,foot)){todo.add(foot);prev.put(foot,foot);}
            }
        }
        BlockPos end=null;
        while(!todo.isEmpty()) {
            var p=todo.remove();var a=columns.get(key(p.getX(),p.getZ()));
            furthest=Math.max(furthest,a.t);
            if(a.t>=leg.length()-2 && ceiling(level,p)>0){end=p;break;}
            for(var d:Direction.Plane.HORIZONTAL){
                var flat=p.relative(d);var b=columns.get(key(flat.getX(),flat.getZ()));if(b==null)continue;
                for(int dy=-1;dy<=1;dy++){
                    var n=flat.above(dy);
                    if(Math.abs(n.getY()-b.floor)>5 || prev.containsKey(n) || !stands(level,n))continue;
                    if(dy>0&&!clear(level,p.above(3)) || dy<0&&!clear(level,n.above(3)))continue;
                    prev.put(n,p);todo.add(n);
                }
            }
        }
        if(end==null)throw new IllegalStateException("No dry walking route to chamber at seed "+level.getSeed()+", reached t="+furthest+" / "+leg.length()+"; entrance="+m+" leg="+leg);
        int steps=0,covered=0,high=0,stone=0;
        var p=end;
        while(!p.equals(prev.get(p))){
            int roof=ceiling(level,p);
            if(roof>0){covered++;high=Math.max(high,roof);}
            if(level.getBlockState(p).is(BlockTags.BASE_STONE_OVERWORLD))stone++;
            p=prev.get(p);steps++;
        }
        if(covered<10 || stone<4 || high<3)throw new IllegalStateException("Not a covered mineable cave: "+covered+"/"+stone+"/"+high);
        return new Evidence(c.startingIsland().homeKind().name(),added,c.startingIsland().mineRib()!=null,leg.length(),
                leg.dx(),leg.dz(),List.of(Math.round(m.x()),m.floor(0),Math.round(m.z())),xyz(p),xyz(end),steps,high,covered,stone);
    }

    private static int ceiling(ServerLevel level,BlockPos p) {
        for(int h=1;h<=32;h++){
            var b=level.getBlockState(p.above(h));
            if(!b.getFluidState().isEmpty())return -1;
            if(!b.getCollisionShape(level,p.above(h)).isEmpty()) return b.is(BlockTags.BASE_STONE_OVERWORLD)
                    || b.is(BlockTags.DIRT) || b.is(Blocks.SANDSTONE) ? h-1 : -1;
        }
        return -1;
    }
    private static boolean clear(ServerLevel l,BlockPos p) {
        var b=l.getBlockState(p);var collision=b.getCollisionShape(l,p);
        return b.getFluidState().isEmpty() && (collision.isEmpty() || b.is(Blocks.SNOW) && collision.max(Direction.Axis.Y)<=0.5);
    }
    private static boolean stands(ServerLevel l,BlockPos p) {
        var b=l.getBlockState(p);var shape=b.getCollisionShape(l,p);
        return b.getFluidState().isEmpty() && !shape.isEmpty() && shape.max(Direction.Axis.Y)>=0.9375
                && clear(l,p.above()) && clear(l,p.above(2));
    }
    private static List<Integer> xyz(BlockPos p){return List.of(p.getX(),p.getY(),p.getZ());}
    private static long key(int x,int z){return ((long)x<<32)|Integer.toUnsignedLong(z);}
    private HomeCaveWalk(){}
}
