package dev.richasy.terravista.upstream;

import com.mojang.serialization.JsonOps;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Presets;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.terrain.landscape.SurvivalIsland;
import dev.richasy.terravista.terrain.landscape.SurvivalIsland.IslandSize;
import dev.richasy.terravista.terrain.landscape.SurvivalIsland.IslandLayout;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

@Tag("upstream")
class SurvivalIslandTest {
    @Test void boundedLandVariesWithSeedAndLeavesRemoteContinentsAlone() {
        var signatures=new java.util.HashSet<Long>();
        for(long seed:new long[]{0,18421,9251,4294967296L,-4625471208881288385L}) {
            var p=Presets.makeSurvivalIsland();
            var ctx=GeneratorContext.makeUncached(p,PresetNoiseData.createLookup(p),seed,1,1,1);
            var i=ctx.startingIsland();
            var bits=new java.util.BitSet(); int n=0,fresh=0,land=0;float low=1000,high=-1000;
            for(int z=-328;z<=328;z+=8) for(int x=-328;x<=328;x+=8) {
                var cell=ctx.climateCell(i.centerX()+Math.round(x*i.homeScale()),i.centerZ()+Math.round(z*i.homeScale()));
                float h=cell.height*ctx.levels.terrainScaleFactor;
                if(h>ctx.levels.waterLevel && !cell.terrain.isRiver() && !cell.terrain.isLake()) {
                    bits.set(n);land++;low=Math.min(low,h);high=Math.max(high,h);
                    assertTrue(Math.hypot(x,z)<290);
                } else if(cell.terrain.isRiver()||cell.terrain.isLake()) fresh++;
                n++;
            }
            boolean lowKey=i.homeKind()==dev.richasy.terravista.terrain.landscape.IslandRelief.Kind.SAND_KEY;
            assertTrue(land>260 && land<1800 && fresh>0 && (lowKey ? high-low>3 && high-low<20 : high-low>12),
                    "Island must support land, relief and local freshwater: "+seed+" "+land+"/"+fresh+"/"+(high-low));
            int side=83,largest=0;
            var remaining=(java.util.BitSet)bits.clone();
            var pending=new java.util.ArrayDeque<Integer>();
            while(!remaining.isEmpty()){
                int first=remaining.nextSetBit(0),count=0;
                remaining.clear(first);pending.add(first);
                while(!pending.isEmpty()){
                    int at=pending.remove();count++;
                    for(int next:new int[]{at-1,at+1,at-side,at+side}){
                        if(next<0||next>=n||Math.abs(at%side-next%side)>1||!remaining.get(next))continue;
                        remaining.clear(next);pending.add(next);
                    }
                }
                largest=Math.max(largest,count);
            }
            assertTrue(largest>=land*0.76,"A survival island should have one connected main body, not a maze of splinters");
            System.out.printf(java.util.Locale.ROOT,"Island seed=%d centre=(%d,%d) dryAreaEstimate=%d largestDryPercent=%.1f relief=%.1f freshwaterSamples=%d%n",
                    seed,i.centerX(),i.centerZ(),Math.round(land*64*i.homeScale()*i.homeScale()),100.0*largest/land,high-low,fresh);
            for(int r:new int[]{320,450,520}) for(int deg=0;deg<360;deg+=3){
                var c=ctx.climateCell(i.centerX()+(int)(r*i.homeScale()*Math.cos(Math.toRadians(deg))),i.centerZ()+(int)(r*i.homeScale()*Math.sin(Math.toRadians(deg))));
                assertTrue(c.terrain.isDeepOcean() && ctx.levels.scale(c.height)<ctx.levels.waterY-9);
            }
            assertTrue(signatures.add((long)bits.hashCode()), "Different seeds, including their high bits, must not reuse one coastline");
            var plain=Presets.makePerfectWorld(); var outside=GeneratorContext.makeUncached(plain,PresetNoiseData.createLookup(plain),seed,1,1,1);
            assertNull(outside.startingIsland());
            for(int[] at:new int[][]{{1300,0},{-1800,1200},{0,-2100},{2900,500}}) {
                int x=i.centerX()+at[0],z=i.centerZ()+at[1];var a=ctx.climateCell(x,z);var b=outside.climateCell(x,z);
                assertEquals(b.height,a.height);assertEquals(b.terrain,a.terrain);assertEquals(b.natural,a.natural);
            }
        }
    }

    @Test void fullPresetsPersistNewLayoutAndKeepOldIslandSpawnMeaning() {
        var json=Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE,Presets.makeSurvivalIsland().copy()).getOrThrow().getAsJsonObject();
        assertTrue(Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE,json).getOrThrow().world().properties.startingIsland);
        var props=json.getAsJsonObject("world").getAsJsonObject("properties");props.remove("startingIsland");props.addProperty("spawnType","ISLANDS");
        json.getAsJsonObject("rivers").getAsJsonObject("lakes").remove("shorelineVersion");
        var old=Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE,json).getOrThrow();
        assertFalse(old.world().properties.startingIsland);assertEquals(0,old.rivers().lakes.shorelineVersion);
    }

    @Test void savedAlpha22IslandsKeepTheirFootprintAndReliefAfterCodecRoundTrip() {
        var preset=Presets.makeSurvivalIsland();
        preset.world().properties.islandLandformVersion=2;
        var restored=Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE,
                Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE,preset).getOrThrow()).getOrThrow();
        var before=GeneratorContext.makeUncached(preset,PresetNoiseData.createLookup(preset),-6879726259017187849L,1,1,1);
        var after=GeneratorContext.makeUncached(restored,PresetNoiseData.createLookup(restored),-6879726259017187849L,1,1,1);
        assertFalse(after.startingIsland().scenic());
        assertNull(after.startingIsland().hollow());
        for(int z=-240;z<=240;z+=16) for(int x=-240;x<=240;x+=16) {
            var a=before.climateCell(x,z);
            var b=after.climateCell(x,z);
            assertEquals(a.height,b.height);
            assertEquals(a.terrain,b.terrain);
            assertEquals(a.natural,b.natural);
        }
    }

    @Test void sizeChangesLandAreaAndEachMemberKeepsItsOwnWatershed() {
        int previous=0;
        for(var size:IslandSize.values()) {
            var p=Presets.makeSurvivalIsland();p.world().properties.startingIslandSize=size;p.world().properties.islandLayout=IslandLayout.ARCHIPELAGO;
            var restored=Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE,Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE,p.copy()).getOrThrow()).getOrThrow();
            var c=GeneratorContext.makeUncached(restored,PresetNoiseData.createLookup(restored),20L,1,1,1);
            var island=c.startingIsland();
            assertEquals(size,restored.world().properties.startingIslandSize);assertTrue(island.centers().size()>=3 && island.centers().size()<=5);
            int area=0;
            for(int z=-450;z<=450;z+=6) for(int x=-450;x<=450;x+=6) {
                if(island.homeGround(island.centerX()+x,island.centerZ()+z).height()>64) area+=36;
            }
            assertTrue(area>previous*1.7);previous=area;
            var basins=new java.util.HashSet<>();
            for(var i:island.centers()) {
                assertTrue(basins.add(island.drainageAt(i.x(),i.z())));
                assertTrue(island.ground(i.x(),i.z()).height()>64);
                for(var j:island.centers()) if(!i.equals(j)){
                    int steps=(int)Math.ceil(Math.hypot(i.x()-j.x(),i.z()-j.z())),run=0,longest=0;
                    for(int t=0;t<=steps;t++) {
                        float x=i.x()+(j.x()-i.x())*(t/(float)steps),z=i.z()+(j.z()-i.z())*(t/(float)steps);
                        if(island.weight(x,z)==1 && island.ground(x,z).height()<58)longest=Math.max(longest,++run);else run=0;
                    }
                    assertTrue(longest>=40,"Adjacent coasts need a navigable deep channel, not a land bridge");
                }
            }
            var spawn=dev.richasy.terravista.worldgen.full.UpstreamSpawnFinder.findNaturalStart(null,c);
            assertTrue(island.homeGround(spawn.getX(),spawn.getZ()).shore()>15 && !c.climateCell(spawn.getX(),spawn.getZ()).terrain.isRiver());
            assertEquals(0f,island.weight(island.centerX()+3500,island.centerZ()-3200));
            System.out.printf("Seed 20 %s archipelago: home dry area estimate %d; islands %d%n",size,area,island.centers().size());
        }
        var json=Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE,Presets.makeSurvivalIsland()).getOrThrow().getAsJsonObject();
        var world=json.getAsJsonObject("world").getAsJsonObject("properties");world.remove("islandEcologyVersion");world.remove("islandLayout");world.remove("startingIslandSize");world.remove("islandLandformVersion");
        var old=Preset.DIRECT_CODEC.parse(JsonOps.INSTANCE,json).getOrThrow().world().properties;
        assertTrue(old.startingIsland);assertEquals(0,old.islandEcologyVersion);assertEquals(0,old.islandLandformVersion);assertEquals(IslandSize.MEDIUM,old.startingIslandSize);assertEquals(IslandLayout.SINGLE,old.islandLayout);
    }

    @Test void grovesAreOccasionalAndDoNotMultiplyAcrossAnArchipelago() {
        int cherry=0,poplar=0,ordinary=0;
        for(long seed=0;seed<64;seed++){
            var layout=seed%2==0?IslandLayout.ARCHIPELAGO:IslandLayout.SINGLE;
            var island=SurvivalIsland.select(seed,62,90,40,true,true,IslandSize.MEDIUM,layout,1,(x,z)->32);
            var kinds=new java.util.HashSet<String>();
            int hosts=0;
            for(var center:island.centers()){
                int special=0,land=0;
                for(int dz=-260;dz<=260;dz+=8)for(int dx=-260;dx<=260;dx+=8){
                    int x=center.x()+dx,z=center.z()+dz;
                    if(island.drainageAt(x,z)!=island.drainageAt(center.x(),center.z())) continue;
                    var g=island.ground(x,z); if(g.height()<64)continue;land++;
                    var h=island.landBiome(x,z,g.height(),0.15f);
                    if("minecraft:cherry_grove".equals(h) || "minecraft:dappled_forest".equals(h)){special++;kinds.add(h);}
                }
                if(special>0){hosts++;assertTrue(special<land*0.15,"A grove should accent the island, not replace its landscape");}
            }
            assertTrue(kinds.size()<=1 && hosts<=1);
            if(kinds.contains("minecraft:cherry_grove"))cherry++;else if(kinds.contains("minecraft:dappled_forest"))poplar++;else ordinary++;
        }
        assertTrue(cherry>0 && poplar>0 && ordinary>=38,"Most regions should keep their ordinary vegetation");
        System.out.printf("64 layout samples (terrain fixture): cherry=%d poplar=%d ordinary=%d%n",cherry,poplar,ordinary);
    }

    @Test void islandStreamsCurveOrganicallyAndVaryInWidth() {
        int verifiedIslands = 0;
        int wideRangeIslands = 0;
        for (long seed : new long[]{0L, 4L, 9251L, 18421L, -6879726259017187849L}) {
            var p = Presets.makeSurvivalIsland();
            var ctx = GeneratorContext.makeUncached(p, PresetNoiseData.createLookup(p), seed, 1, 1, 1);
            var island = ctx.startingIsland();
            var widths = new java.util.ArrayList<Integer>();
            var directions = new java.util.HashSet<Integer>();
            int radius = Math.round(250 * island.homeScale());
            for (int dz = -radius; dz <= radius; dz += 6) {
                for (int dx = -radius; dx <= radius; dx += 6) {
                    int wx = island.centerX() + dx, wz = island.centerZ() + dz;
                    var cell = ctx.climateCell(wx, wz);
                    if (!cell.terrain.isRiver() || !cell.hasFlow || cell.height >= cell.riverWaterLevel) continue;
                    int dir = cell.flowAngle & 31;
                    directions.add(dir);
                    double angle = dir * Math.PI / 16.0;
                    float nx = -(float) Math.sin(angle), nz = (float) Math.cos(angle);
                    int w = 1;
                    boolean valid = true;
                    for (int sign : new int[]{-1, 1}) {
                        for (int step = 1; step <= 20; step++) {
                            var probe = ctx.climateCell(Math.round(wx + nx * step * sign), Math.round(wz + nz * step * sign));
                            if (probe.terrain.isLake()) { valid = false; break; }
                            if (!probe.terrain.isRiver() || probe.height >= probe.riverWaterLevel) break;
                            if (step == 20) valid = false;
                            w++;
                        }
                    }
                    if (valid) widths.add(w);
                }
            }
            if (widths.size() >= 8) {
                java.util.Collections.sort(widths);
                int minW = widths.getFirst(), maxW = widths.getLast();
                System.out.printf(java.util.Locale.ROOT,
                        "Island stream seed=%d kind=%s samples=%d dirs=%d width=%d..%d%n",
                        seed, island.homeKind(), widths.size(), directions.size(), minW, maxW);
                assertTrue(directions.size() >= 4,
                        "Island streams should curve across multiple flow directions instead of rigid diagonals: seed="
                                + seed + " dirs=" + directions);
                assertTrue(maxW - minW >= 2,
                        "Island streams should vary organically between narrow riffles and wider pools: seed="
                                + seed + " minW=" + minW + " maxW=" + maxW);
                if (maxW - minW >= 3) wideRangeIslands++;
                verifiedIslands++;
            }
        }
        assertTrue(verifiedIslands >= 3, "Expected at least 3 survival islands with measurable streams: " + verifiedIslands);
        assertTrue(wideRangeIslands >= 3, "Expected at least 3 survival islands with wide pool-riffle range (>=3 blocks): " + wideRangeIslands);
    }
}
