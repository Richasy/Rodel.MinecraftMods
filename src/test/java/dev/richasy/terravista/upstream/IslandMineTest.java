package dev.richasy.terravista.upstream;

import dev.richasy.terravista.terrain.landscape.*;
import dev.richasy.terravista.terrain.landscape.SurvivalIsland.*;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.*;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

@Tag("upstream")
class IslandMineTest {
    private static GeneratorContext context(Preset p,long seed){
        return GeneratorContext.makeUncached(p,PresetNoiseData.createLookup(p),seed,1,1,1);
    }

    @Test void obligatoryRouteIsOneNaturalPassageOnTheMainIslandNotOnePerGridOrSatellite() {
        int fitted=0,ribs=0;
        for(var size:IslandSize.values()) for(var layout:IslandLayout.values()) for(long seed:new long[]{0,4,18421,9251}) {
            var p=Presets.makeSurvivalIsland();p.world().properties.islandLayout=layout;p.world().properties.startingIslandSize=size;
            p.caves().entranceCaveProbability=0; // No lucky ordinary entrance can satisfy this test.
            var c=context(p,seed);var i=c.startingIsland();var terrain=(CoupledLandscape)c.generator.getHeightmap().terrain();
            var home=terrain.homeMine();assertNotNull(home);assertTrue(home.added());assertFalse(home.mouth().ruins());
            assertTrue(i.homeGround(home.mouth().x(),home.mouth().z()).shore()>6);
            assertEquals(java.util.List.of(home.mouth()),terrain.mouthsNear(i.centerX(),i.centerZ(),1500));
            assertSame(home.gallery(),terrain.galleryAt(home.mouth()));
            if(i.mineRib()==null)fitted++;else ribs++;
            var leg=home.inward();
            for(int t=0;t<=leg.length();t+=2){
                int x=Math.round(leg.xAt(t)),z=Math.round(leg.zAt(t));
                var cell=c.climateCell(x,z);int h=c.levels.scale(cell.height);
                assertNotNull(cell.natural.passage());assertFalse(cell.terrain.isRiver()||cell.terrain.isLake());
                assertTrue(i.homeGround(x,z).shore()>5 && leg.floor(t)>=c.levels.waterY-9);
                assertTrue(cell.natural.portalDensity((int)Math.floor(leg.floor(t))+2,h)<0,"Uncut centreline "+seed+" "+size+" "+t);
            }
        }
        System.out.println("Main cave with zero ordinary chance: fitted="+fitted+" constructiveRib="+ribs);
    }

    @Test void existingHomeGalleryIsReusedAndOldIslandAndNonIslandAreNotPromoted(){
        var p=Presets.makeSurvivalIsland();p.world().properties.startingIslandSize=IslandSize.LARGE;
        p.world().properties.islandLandformVersion=0;p.caves().entranceVersion=3;
        var old=(CoupledLandscape)context(p,5).generator.getHeightmap().terrain();var island=old.startingIsland();
        assertNull(old.homeMine());var baseline=old.mouthsNear(island.centerX(),island.centerZ(),450);
        assertTrue(baseline.stream().anyMatch(m->island.homeGround(m.x(),m.z()).shore()>0));
        var upgraded=p.copy();upgraded.caves().entranceVersion=4;
        var fresh=(CoupledLandscape)context(upgraded,5).generator.getHeightmap().terrain();
        assertNotNull(fresh.homeMine());assertFalse(fresh.homeMine().added());assertTrue(baseline.contains(fresh.homeMine().mouth()));
        assertEquals(baseline,fresh.mouthsNear(island.centerX(),island.centerZ(),450));
        assertNull(((CoupledLandscape)context(Presets.makePerfectWorld(),0).generator.getHeightmap().terrain()).homeMine());
    }

    @Test void latePoolsDoNotSeverTheVolcanicWalkingStripButTheRestOfTheBiomeIsUnaffected(){
        var p=Presets.makeSurvivalIsland();p.world().properties.islandLayout=IslandLayout.ARCHIPELAGO;p.world().properties.startingIslandSize=IslandSize.LARGE;
        p.world().properties.islandLandformVersion=2; // Saved alpha.22 pool and walking-strip coordinates.
        var terrain=(CoupledLandscape)context(p,9251).generator.getHeightmap().terrain();var mine=terrain.homeMine();
        assertTrue(mine.crossesWalk(-1634,82,-666,8,4,4),"Exact sulfur pool on the formerly dry approach");
        assertTrue(mine.crossesWalk(-1603,80,-691,0,12,12),"Exact column of sulfur spikes at the second walking break");
        assertFalse(mine.crossesWalk(-1634,35,-666,8,4,4));assertFalse(mine.crossesWalk(-1580,82,-640,8,4,4));
    }

    @Test void compactBackupFitsTheLowKeyWithoutBuildingAMountainOrMovingASatellite(){
        var i=SurvivalIsland.select(4,62,90,40,true,true,IslandSize.SMALL,IslandLayout.ARCHIPELAGO,1,1,(x,z)->32);
        assertEquals(IslandRelief.Kind.SAND_KEY,i.homeKind());
        var noSite=HomeIslandMine.fit(i,4,62,(x,z)->new HomeIslandMine.Column(62,62,0,true));
        assertNull(noSite);
        var fixed=i.withMineRib();var leg=fixed.mineRib().passage().inward();
        assertEquals(i.centers(),fixed.centers());
        for(var center:i.centers().subList(1,i.centers().size()))assertEquals(i.ground(center.x(),center.z()),fixed.ground(center.x(),center.z()));
        for(int t=-18;t<=leg.length();t++){
            float x=leg.xAt(t),z=leg.zAt(t);var g=fixed.homeGround(x,z);
            assertTrue(g.shore()>5 && g.height()<82);
            if(t>=12)assertTrue(leg.section(x,z).top(g.height(),0)-leg.floor(t)>3.5);
        }

    }

    @Test void scenicPitGalleryProtectsItsWalkingStripFromLateSulfurPoolsAndSpikes() {
        var saved=Presets.makeSurvivalIsland();
        saved.world().properties.islandLandformVersion=3;
        var terrain=(CoupledLandscape)context(saved,9251).generator.getHeightmap().terrain();
        var hollow=terrain.startingIsland().hollow();
        assertNotNull(hollow);
        var leg=hollow.gallery();
        assertTrue(HomeIslandMine.crossesWalk(leg,-1633,78,-733,8,4,4),
                "The native sulfur pool that severed the pit gallery must intersect the protected strip");
        assertTrue(HomeIslandMine.crossesWalk(leg,-1631,85,-732,0,4,4),
                "The native hanging sulfur spike must not block the gallery");
        assertFalse(HomeIslandMine.crossesWalk(leg,-1633,30,-733,8,4,4));
        assertFalse(HomeIslandMine.crossesWalk(leg,-1500,78,-733,8,4,4));
    }
}
