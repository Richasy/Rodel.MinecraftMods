package dev.richasy.terravista.terrain.landscape;

import dev.richasy.terravista.terrain.landscape.SurvivalIsland.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IslandReliefTest {
    @Test void broadDuneIslandsStayLowAndTheApprovedMediumRidgeDoesNotMove() {
        for(var size:IslandSize.values()) {
            var dune=SurvivalIsland.select(4,62,100,40,true,true,size,IslandLayout.SINGLE,1,4,(x,z)->30);
            float peak=62;
            var habitats=new java.util.HashSet<String>();
            for(int z=-500;z<=500;z+=6) for(int x=-500;x<=500;x+=6) {
                var ground=dune.homeGround(x,z);
                peak=Math.max(peak,ground.height());
                if(ground.height()>64) habitats.add(dune.landBiome(x,z,ground.height(),0.15f));
            }
            assertTrue(peak>68 && peak<82,"A large dune island needs land, not a mountain: "+peak);
            assertTrue(habitats.contains("terravista:mixed_woodland") && habitats.contains("terravista:wildflower_meadow"));
            assertNull(dune.hollow());
        }
        var before=ridge(-6879726259017187849L,3);
        var after=ridge(-6879726259017187849L,4);
        assertEquals(before.hollow(),after.hollow());
        for(int z=-320;z<=320;z+=8) for(int x=-320;x<=320;x+=8)
            assertEquals(before.homeGround(x,z),after.homeGround(x,z));
    }

    @Test void version5IslandsAddStratifiedFeaturesSeaCavesAndContrastingArchipelagos() {
        int seaCaves = 0;
        for (long seed : new long[]{-6879726259017187849L, 4L, 9251L, 18421L, 60L}) {
            var island = SurvivalIsland.select(seed, 62, 100, 40, true, true, IslandSize.MEDIUM,
                    IslandLayout.ARCHIPELAGO, 1, 5, (x, z) -> 30);
            if (island.seaCave() != null) seaCaves++;
            float peak = 62;
            int cliff = 0, sand = 0, volcanic = 0;
            for (int dz = -340; dz <= 340; dz += 6) for (int dx = -340; dx <= 340; dx += 6) {
                var g = island.homeGround(island.centerX() + dx, island.centerZ() + dz);
                peak = Math.max(peak, g.height());
                if (g.height() > 62) {
                    if (g.skin() == IslandRelief.Skin.CLIFF) cliff++;
                    if (g.skin() == IslandRelief.Skin.SAND) sand++;
                    if (g.skin() == IslandRelief.Skin.VOLCANIC_ROCK) volcanic++;
                }
            }
            if (island.homeKind() == IslandRelief.Kind.SAND_KEY) {
                assertTrue(peak > 68 && peak < 82, "v5 sand key must stay low and broad: " + peak);
                assertTrue(sand > 40);
            } else if (island.homeKind() == IslandRelief.Kind.RIFT_SHIELD) {
                assertTrue(volcanic > 30);
            } else {
                assertTrue(cliff > 20, "Rocky v5 island should expose stratified cliff faces: " + seed + " " + island.homeKind());
            }
            var satKinds = new java.util.HashSet<IslandRelief.Kind>();
            for (var c : island.centers().subList(1, island.centers().size())) {
                satKinds.add(island.ground(c.x(), c.z()).kind());
            }
            assertTrue(satKinds.size() >= 2, "Archipelago satellites should offer contrasting coastal families: " + satKinds);
        }
        assertTrue(seaCaves >= 2, "Rocky v5 islands should generate coastal sea grottos: " + seaCaves);
    }

    @Test void version6IslandsBreakCircularSymmetryWithSeaArchesAndOrganicCoastlines() {
        int seaArches = 0;
        double v5ComplexitySum = 0, v6ComplexitySum = 0;
        long[] seeds = {-6879726259017187849L, 4L, 9251L, 18421L, 60L, 1024L, 7777L};
        for (long seed : seeds) {
            var v5 = SurvivalIsland.select(seed, 62, 100, 40, true, true, IslandSize.MEDIUM,
                    IslandLayout.ARCHIPELAGO, 1, 5, (x, z) -> 30);
            var v6 = SurvivalIsland.select(seed, 62, 100, 40, true, true, IslandSize.MEDIUM,
                    IslandLayout.ARCHIPELAGO, 1, 6, (x, z) -> 30);
            assertNull(v5.seaArch(), "Saved v5 islands must not gain v6 sea arches");
            if (v6.seaArch() != null) seaArches++;
            double c5 = coastIrregularity(v5);
            double c6 = coastIrregularity(v6);
            v5ComplexitySum += c5;
            v6ComplexitySum += c6;
            float peak = 62;
            for (int dz = -340; dz <= 340; dz += 6) for (int dx = -340; dx <= 340; dx += 6) {
                peak = Math.max(peak, v6.homeGround(v6.centerX() + dx, v6.centerZ() + dz).height());
            }
            if (v6.homeKind() == IslandRelief.Kind.SAND_KEY) {
                assertTrue(peak > 68 && peak < 82, "v6 sand key with barrier spit must stay low: " + peak);
            }
            System.out.printf(java.util.Locale.ROOT,
                    "Island v5->v6 seed=%d kind=%s irregularity=%.3f->%.3f peak=%.1f seaCave=%s seaArch=%s%n",
                    seed, v6.homeKind(), c5, c6, peak, v6.seaCave() != null, v6.seaArch() != null);
        }
        assertTrue(v6ComplexitySum > v5ComplexitySum * 1.12,
                "v6 coastlines must measurably reduce circular regularity: " + v5ComplexitySum + " -> " + v6ComplexitySum);
        assertTrue(seaArches >= 1, "Rocky v6 islands should produce natural coastal sea arches: " + seaArches);
    }

    @Test void version6CoastsRiseAboveSeaWithSandyNonCliffShores() {
        long[] seeds = {4030261487659391L, -6879726259017187849L, 4L, 9251L, 18421L, 60L, 7777L, 2026L};
        for (long seed : seeds) {
            var island = SurvivalIsland.select(seed, 62, 100, 40, true, true, IslandSize.MEDIUM,
                    IslandLayout.ARCHIPELAGO, 1, 6, (x, z) -> 30);
            int shore3 = 0, lowShore3 = 0, coast = 0, sand = 0, rock = 0, ord = 0;
            for (int dz = -340; dz <= 340; dz += 3) for (int dx = -340; dx <= 340; dx += 3) {
                var g = island.homeGround(island.centerX() + dx, island.centerZ() + dz);
                if (g.shore() > 0 && g.shore() <= 14) {
                    coast++;
                    switch (g.skin()) {
                        case SAND -> sand++;
                        case CLIFF, VOLCANIC_ROCK -> rock++;
                        default -> ord++;
                    }
                }
                if (g.shore() >= 3 && g.shore() <= 14) {
                    shore3++;
                    if (g.height() < 64.0f) lowShore3++;
                }
            }
            int nonRock = Math.max(1, sand + ord);
            double nonRockSandRatio = sand / (double) nonRock;
            double totalSandRatio = sand / (double) Math.max(1, coast);
            if (island.homeKind() == IslandRelief.Kind.SAND_KEY) {
                assertTrue(lowShore3 <= shore3 * 0.02,
                        "Sand key main coast must sit above sea level (allowing tidal offshore bars): seed="
                                + seed + " low=" + lowShore3 + "/" + shore3);
                assertTrue(totalSandRatio >= 0.90, "Sand key coast must be sandy: " + seed + " " + totalSandRatio);
            } else {
                assertEquals(0, lowShore3,
                        "v6 island coast at shore>=3 must sit strictly above sea level (>=64): seed="
                                + seed + " kind=" + island.homeKind() + " low=" + lowShore3 + "/" + shore3);
                assertTrue(nonRockSandRatio >= 0.85,
                        "Non-cliff v6 coastal band must be predominantly sandy: seed=" + seed + " kind="
                                + island.homeKind() + " nonRockSand=" + nonRockSandRatio);
                if (island.homeKind() != IslandRelief.Kind.SEA_CLIFF) {
                    assertTrue(totalSandRatio >= 0.75,
                            "Non-sea-cliff v6 coast should be mostly beach: seed=" + seed + " kind="
                                    + island.homeKind() + " sand=" + totalSandRatio);
                }
            }
        }
    }

    private static double coastIrregularity(SurvivalIsland island) {
        int step = 4, half = 340, n = (half * 2) / step + 1;
        boolean[] land = new boolean[n * n];
        int area = 0, perimeter = 0;
        for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
            boolean dry = island.homeGround(island.centerX() + (i * step - half), island.centerZ() + (j * step - half)).height() > 62.5f;
            land[j * n + i] = dry;
            if (dry) area++;
        }
        for (int j = 1; j < n - 1; j++) for (int i = 1; i < n - 1; i++) {
            if (!land[j * n + i]) continue;
            if (!land[j * n + i - 1]) perimeter++;
            if (!land[j * n + i + 1]) perimeter++;
            if (!land[(j - 1) * n + i]) perimeter++;
            if (!land[(j + 1) * n + i]) perimeter++;
        }
        // Isoperimetric ratio P^2 / (4 * pi * A): 1.0 for a pure circle, much higher for fjords/spits/headlands.
        return area == 0 ? 0 : (perimeter * (double) perimeter) / (4.0 * Math.PI * area);
    }

    @Test void savedAlpha23IslandsKeepTheirHighlandsAndHabitatBelts() {
        var kinds = new java.util.HashSet<IslandRelief.Kind>();
        int hollows = 0;
        for (long seed : new long[]{-6879726259017187849L, 0, 4, 9251, 18421}) {
            var old = SurvivalIsland.select(seed,62,90,40,true,true,IslandSize.MEDIUM,
                    IslandLayout.SINGLE,1,2,(x,z)->30);
            var island = SurvivalIsland.select(seed,62,90,40,true,true,IslandSize.MEDIUM,
                    IslandLayout.SINGLE,1,3,(x,z)->30);
            kinds.add(island.homeKind());
            assertEquals(old.homeKind(),island.homeKind());
            assertFalse(old.scenic());
            assertNull(old.hollow());
            int before = 0, after = 0, coastal = 0;
            float peak = 62;
            var habitats = new java.util.HashSet<String>();
            for (int z=-400;z<=400;z+=4) for (int x=-400;x<=400;x+=4) {
                if (old.homeGround(x,z).height()>64) before++;
                var g = island.homeGround(x,z);
                if (g.height()>62 && (g.skin()==IslandRelief.Skin.SAND || g.skin()==IslandRelief.Skin.CLIFF
                        || g.skin()==IslandRelief.Skin.VOLCANIC_ROCK)) coastal++;
                if (g.height()<=64) continue;
                after++;
                peak=Math.max(peak,g.height());
                habitats.add(island.landBiome(x,z,g.height(),0.15f));
            }
            assertTrue(after>before*1.7,"Expansion must add usable land: "+seed);
            assertTrue(peak>110 && coastal>20 && habitats.size()>=6,
                    "Keep native coasts alongside highland and lowland habitats: "+seed+" "+peak+" "+coastal+" "+habitats);
            var hollow = island.hollow();
            if (hollow!=null) {
                hollows++;
                var center=island.homeGround(hollow.x(),hollow.z());
                assertTrue(center.height()>64 && island.uncollapsedGround(hollow.x(),hollow.z()).height()-center.height()>13);
                assertEquals(IslandRelief.Skin.HOLLOW_FLOOR,center.skin());
                assertTrue(hollow.gallery().endFloor()>62);
                var water=new DrainageBasin.Sample();
                island.drainage().sample(hollow.x(),hollow.z(),water);
                assertFalse(Float.isFinite(water.lakeLevel));
                assertTrue(water.waterDistance>hollow.radius());
            }
            System.out.printf(java.util.Locale.ROOT,
                    "Scenic seed=%d kind=%s dryArea=%d->%d peak=%.1f habitats=%s hollow=%s%n",
                    seed,island.homeKind(),before*16,after*16,peak,habitats,hollow);
        }
        assertEquals(4,kinds.size());
        assertTrue(hollows>=2,"Suitable sampled islands should retain vertical exploration sites");
    }

    @Test void ridgeSummitsNarrowAboveTheShouldersWithoutLosingTheirRelief() {
        for (long seed : new long[]{-6879726259017187849L, 0L}) {
            var old = ridge(seed, 1);
            var current = ridge(seed, 2);
            float oldPeak = 0, peak = 0;
            for (int z = -200; z <= 200; z += 4) for (int x = -200; x <= 200; x += 4) {
                var before = old.homeGround(x, z);
                var after = current.homeGround(x, z);
                assertEquals(before.shore(), after.shore());
                oldPeak = Math.max(oldPeak, before.height());
                peak = Math.max(peak, after.height());
            }
            assertTrue(peak - 62 >= 0.85f * (oldPeak - 62));
            // The former wide crest occupied a large part of the upper mountain on both seeds.
            // Compare equivalent elevation bands so lowering the whole island cannot pass.
            assertTrue(upperArea(current, peak) < upperArea(old, oldPeak) * 0.6);
        }
    }

    private static SurvivalIsland ridge(long seed, int version) {
        var island = SurvivalIsland.select(seed, 62, 90, 40, true, true, IslandSize.MEDIUM,
                IslandLayout.SINGLE, 1, version, (x,z) -> 30);
        assertEquals(IslandRelief.Kind.FOLDED_RIDGE, island.homeKind());
        return island;
    }

    private static int upperArea(SurvivalIsland island, float peak) {
        int count = 0;
        for (int z = -200; z <= 200; z += 4) for (int x = -200; x <= 200; x += 4) {
            if (island.homeGround(x, z).height() >= 62 + 0.70f * (peak - 62)) count++;
        }
        return count;
    }

    @Test void dunesHaveLowReliefShieldsHaveADepressedCraterAndSeaCliffsHaveShelteredBeaches(){
        for(long seed:new long[]{4,9251,18421,0}){
            var i=SurvivalIsland.select(seed,62,85,40,true,true,IslandSize.MEDIUM,IslandLayout.SINGLE,1,1,(x,z)->30);
            float max=0,steep=0,bowl=0;int sand=0,cliff=0,volcanic=0,land=0;
            for(int dz=-260;dz<=260;dz+=4)for(int dx=-260;dx<=260;dx+=4){
                int x=i.centerX()+dx,z=i.centerZ()+dz;var g=i.homeGround(x,z);if(g.shore()<0)continue;
                land++; max=Math.max(max,g.height()-62);
                if(g.skin()==IslandRelief.Skin.SAND)sand++;
                if(g.skin()==IslandRelief.Skin.CLIFF){
                    cliff++;
                    steep=Math.max(steep,(float)Math.hypot(i.homeGround(x+2,z).height()-i.homeGround(x-2,z).height(),
                            i.homeGround(x,z+2).height()-i.homeGround(x,z-2).height())/4);
                }
                if(g.skin()==IslandRelief.Skin.VOLCANIC_ROCK){
                    volcanic++;float[] rim=new float[8];
                    for(int j=0;j<8;j++)for(int d=8;d<=46;d+=4)rim[j]=Math.max(rim[j],
                            i.homeGround(x+d*(float)Math.cos(j*Math.PI/4),z+d*(float)Math.sin(j*Math.PI/4)).height()-g.height());
                    java.util.Arrays.sort(rim);bowl=Math.max(bowl,rim[2]);
                }
            }
            switch(i.homeKind()){
                case SAND_KEY -> assertTrue(max<18 && sand>land*0.18);
                case RIFT_SHIELD -> assertTrue(volcanic>30 && bowl>7,"A collapsed summit needs a floor materially below its rim, not a coloured cone: "+bowl);
                case SEA_CLIFF -> assertTrue(steep>0.85f && cliff>25 && sand>25,"One coast must be steep while protected beaches survive");
                case FOLDED_RIDGE -> assertTrue(max>25);
                default -> fail();
            }
            System.out.printf(java.util.Locale.ROOT,"Island morphology %d %s relief=%.1f sand=%d/%d cliff=%d peakFaceSlope=%.2f volcanic=%d rimRise=%.1f%n",
                    seed,i.homeKind(),max,sand,land,cliff,steep,volcanic,bowl);
        }
    }
}
