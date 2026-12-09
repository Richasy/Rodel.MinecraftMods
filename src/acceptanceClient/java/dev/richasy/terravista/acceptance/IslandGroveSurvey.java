package dev.richasy.terravista.acceptance;

import com.google.gson.Gson;
import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.worldgen.full.FullBiomeSource;
import java.util.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

final class IslandGroveSurvey {
    static int run(CommandSourceStack source) {
        var l=source.getLevel();
        var c=((FTFRandomState)(Object)l.getChunkSource().randomState()).generatorContext();
        var island=c==null?null:c.startingIsland();
        if(island==null || !(l.getChunkSource().getGenerator().getBiomeSource() instanceof FullBiomeSource full)) return 0;
        var props=c.preset.world().properties;var bio=full.preset().value().world().properties;
        if(props.islandEcologyVersion!=bio.islandEcologyVersion || props.islandLayout!=bio.islandLayout || props.startingIslandSize!=bio.startingIslandSize)
            throw new IllegalStateException("Data pack did not bind the same options to terrain and biomes");
        String expected=null;
        var player=source.getPlayer().blockPosition();
        int sx=0,sz=0;double best=Double.POSITIVE_INFINITY;
        int span=(int)Math.ceil(256*island.homeScale());
        for(var site:island.centers()) for(int dz=-span;dz<=span;dz+=6) for(int dx=-span;dx<=span;dx+=6){
            int x=site.x()+dx,z=site.z()+dz; double cost=Math.hypot(x-player.getX(),z-player.getZ());
            if(cost>=best || island.ground(x,z).shore()<13) continue;
            var cell=c.climateCell(x,z);
            if(cell.terrain.isRiver() || cell.terrain.isLake())continue;
            String habitat=island.landBiome(x,z,cell.natural.rawHeight(),cell.temperature);
            if("minecraft:cherry_grove".equals(habitat)||"minecraft:dappled_forest".equals(habitat)){
                sx=x;sz=z;best=cost;expected=habitat;
            }
        }
        if(!Double.isFinite(best)){
            source.sendSuccess(()->Component.literal(new Gson().toJson(Map.of("woodland","ordinary","seed",l.getSeed(),"centers",island.centers()))),false);
            return 1;
        }
        boolean cherry="minecraft:cherry_grove".equals(expected);
        var log=cherry?Blocks.CHERRY_LOG:Blocks.POPLAR_LOG;
        int rooted=0,wood=0;BlockPos stump=null;double nearest=Double.POSITIVE_INFINITY;
        var foliage=new TreeMap<String,Integer>(); var habitats=new TreeMap<String,Integer>();
        var pos=new BlockPos.MutableBlockPos();
        for(int cz=(sz>>4)-1;cz<=(sz>>4)+1;cz++) for(int cx=(sx>>4)-1;cx<=(sx>>4)+1;cx++){
            var chunk=l.getChunk(cx,cz);
            for(int dz=0;dz<16;dz++) for(int dx=0;dx<16;dx++){
                int x=cx*16+dx,z=cz*16+dz;
                var cell=c.cache.provideAtChunk(cx,cz).lookup(x,z);
                int ground=c.levels.scale(cell.height);
                String biome=chunk.getBiome(x,ground+1,z).unwrapKey().orElseThrow().identifier().toString();
                habitats.merge(biome,1,Integer::sum);
                for(int y=ground-5;y<=ground+32;y++){
                    pos.set(x,y,z);var b=chunk.getBlockState(pos);
                    if(b.is(log)){
                        wood++;
                        if(expected.equals(biome) && chunk.getBlockState(pos.below()).is(BlockTags.DIRT)
                                && chunk.getBlockState(pos.above()).is(log) && chunk.getBlockState(pos.above(2)).is(log)){
                            rooted++;double dist=Math.hypot(x-player.getX(),z-player.getZ());
                            if(dist<nearest){nearest=dist;stump=pos.immutable();}
                        }
                    } else if(b.is(Blocks.CHERRY_LEAVES)||b.is(Blocks.ORANGE_POPLAR_LEAVES)||b.is(Blocks.YELLOW_POPLAR_LEAVES)||b.is(Blocks.RED_POPLAR_LEAVES)){
                        foliage.merge(BuiltInRegistries.BLOCK.getKey(b.getBlock()).toString(),1,Integer::sum);
                    }
                }
            }
        }
        if(stump==null || rooted<2 || foliage.isEmpty())throw new IllegalStateException("Biome label without a real grove: "+rooted+" / "+foliage);
        ItemStack plank=ItemStack.EMPTY;int stock=0;
        for(int j=0;j<3;j++){
            var p=stump.above(j);
            var drop=Block.getDrops(l.getBlockState(p),l,p,null,null,ItemStack.EMPTY).stream().filter(i->i.is(log.asItem())).findFirst().orElseThrow();
            plank=craft(l,1,1,List.of(drop));stock+=plank.getCount();
        }
        var one=plank.copyWithCount(1);var table=craft(l,2,2,Collections.nCopies(4,one));
        var slots=new ArrayList<>(Collections.nCopies(6,one));slots.set(1,ItemStack.EMPTY);var boat=craft(l,3,2,slots);
        if(stock<9 || !table.is(Items.CRAFTING_TABLE)||!boat.is(cherry?Items.CHERRY_BOAT:Items.POPLAR_BOAT))throw new IllegalStateException("Native wood progression broken");
        var channels=new ArrayList<Integer>();
        for(var point:island.centers().subList(1,island.centers().size())){
            int n=(int)Math.ceil(Math.hypot(point.x()-island.centerX(),point.z()-island.centerZ()));int wet=0,longest=0;
            for(int t=0;t<=n;t++){
                int x=island.centerX()+Math.round((point.x()-island.centerX())*(t/(float)n));
                int z=island.centerZ()+Math.round((point.z()-island.centerZ())*(t/(float)n));
                pos.set(x,c.levels.waterY,z);var chunk=l.getChunk(pos);
                if(chunk.getFluidState(pos).is(FluidTags.WATER) && chunk.getFluidState(pos.below(3)).is(FluidTags.WATER)
                        && chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15)<=c.levels.waterLevel) longest=Math.max(longest,++wet);
                else wet=0;
            }
            if(longest<40)throw new IllegalStateException("Missing open water between islands: "+point+" "+longest);
            channels.add(longest);
        }
        int vx=stump.getX()+15,vz=stump.getZ()-19;
        l.getChunk(vx>>4,vz>>4);
        var result=new LinkedHashMap<String,Object>();
        result.put("seed",l.getSeed());result.put("world",source.getServer().getWorldData().getLevelName());
        result.put("layout",props.islandLayout);result.put("size",props.startingIslandSize);result.put("woodland",expected);
        result.put("birth",List.of(player.getX(),player.getY(),player.getZ()));result.put("centers",island.centers());
        result.put("rootedTrees",rooted);result.put("nativeLogs",wood);result.put("leafCounts",foliage);result.put("surfaceBiomes",habitats);
        result.put("root",List.of(stump.getX(),stump.getY(),stump.getZ()));
        result.put("camera",List.of(vx,l.getHeight(Heightmap.Types.WORLD_SURFACE,vx,vz)+2,vz));
        result.put("woodRecipe",List.of(stock+" "+BuiltInRegistries.ITEM.getKey(plank.getItem()),boat.toString()));
        result.put("openWaterRuns",channels);
        source.sendSuccess(()->Component.literal(new Gson().toJson(result)),false);return 1;
    }
    private static ItemStack craft(ServerLevel l,int w,int h,List<ItemStack> slots){
        var in=CraftingInput.of(w,h,slots);return l.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING,in,l).orElseThrow().value().assemble(in);
    }
    private IslandGroveSurvey(){}
}
