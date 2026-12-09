package dev.richasy.terravista.upstream.world.worldgen.cell.heightmap;

import dev.richasy.terravista.terrain.BoundedCache;
import dev.richasy.terravista.terrain.landscape.DrainageBasin;
import dev.richasy.terravista.terrain.landscape.GeologicalWonders;
import dev.richasy.terravista.terrain.landscape.LivingRegions;
import dev.richasy.terravista.terrain.landscape.NaturalColumn;
import dev.richasy.terravista.terrain.landscape.RiverReach;
import dev.richasy.terravista.terrain.landscape.TablelandRelief;
import dev.richasy.terravista.terrain.landscape.CaveMouth;
import dev.richasy.terravista.terrain.landscape.CaveGallery;
import dev.richasy.terravista.terrain.landscape.SurvivalIsland;
import dev.richasy.terravista.terrain.landscape.HomeIslandMine;
import dev.richasy.terravista.upstream.world.worldgen.cell.climate.Climate;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.RiverSettings;
import dev.richasy.terravista.upstream.world.worldgen.ChunkFlowField;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.Cell;
import dev.richasy.terravista.upstream.world.worldgen.cell.CellPopulator;
import dev.richasy.terravista.upstream.world.worldgen.cell.continent.Continent;
import dev.richasy.terravista.upstream.world.worldgen.cell.rivermap.river.RiverCarverSettings.RiverZone;
import dev.richasy.terravista.upstream.world.worldgen.cell.terrain.TerrainType;
import dev.richasy.terravista.upstream.world.worldgen.cell.terrain.Terrain;
import dev.richasy.terravista.upstream.world.worldgen.noise.module.Noise;
import dev.richasy.terravista.upstream.world.worldgen.noise.module.Noises;
import dev.richasy.terravista.upstream.world.worldgen.util.PosUtil;

public final class CoupledLandscape implements CellPopulator {
    private static final Portal NO_PORTAL = new Portal(false, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 1, 0, false, null);
    private static final Terrain LAKE = TerrainType.lake();
    private final Preset preset;
    private final Levels levels;
    private final CellPopulator base;
    private final CellPopulator regions;
    private final Continent continent;
    private final Climate climate;
    private final boolean variedRivers;
    private final boolean landforms;
    private final MountainRelief mountains;
    private final float protectedBanks;
    private final int portalSpacing;
    private final RiverReach.Settings reaches;
    private static final RiverReach.Settings BROOK = new RiverReach.Settings(3.8f,7.6f,1.4f,2.8f,3.5f,8.5f,0.5f,1.5f,1.0f,2.6f,0.85f,0.75f);
    private SurvivalIsland island; // Set only during construction, before the heightmap is published.
    private final HomeIslandMine homeMine;
    private final float terrainFrequency;
    private final int seed;
    private final Noise warpX;
    private final Noise warpZ;
    private final Noise geology;
    private final TablelandRelief tablelands;
    private final Noise coastalCliffNoise;
    private final Noise valleyStyleNoise;
    private final Noise valleyFlankNoise;
    private final Noise duneWarp;
    private final Noise riverWidthNoise;
    private final Noise bankEdgeNoise;
    private final Noise islandRiverWarpX;
    private final Noise islandRiverWarpZ;
    private final Noise islandRiverDetailX;
    private final Noise islandRiverDetailZ;
    private final BoundedCache<DrainageBasin> basins;
    private final BoundedCache<Portal> portals;
    private final ThreadLocal<Query> queries = ThreadLocal.withInitial(Query::new);

    public CoupledLandscape(GeneratorContext context, CellPopulator base, CellPopulator regions,
                             Continent continent, float terrainFrequency, Climate climate) {
        this.preset = context.preset;
        this.levels = context.levels;
        this.base = base;
        this.regions = regions;
        this.continent = continent;
        this.climate = climate;
        variedRivers = preset.rivers().morphologyVersion == 1;
        landforms = preset.climate().ecotoneVersion >= 2;
        portalSpacing = preset.caves().entranceVersion >= 1 ? 320 : 384;
        var branch = preset.rivers().branchRivers;
        var main = preset.rivers().mainRivers;
        protectedBanks = 1.3f * Math.max(8, 4f * main.bedWidth + branch.bedWidth)
                + 1.7f * Math.max(branch.bankWidth, main.bankWidth);
        int reliefVersion = preset.terrain().general.mountainReliefVersion;
        mountains = reliefVersion > 0
                ? new MountainRelief(context.worldSeed ^ preset.terrain().general.terrainSeedOffset, levels, protectedBanks, reliefVersion) : null;
        reaches = new RiverReach.Settings(branch.bedWidth, main.bedWidth, branch.bedDepth, main.bedDepth,
                branch.bankWidth, main.bankWidth, branch.minBankHeight, branch.maxBankHeight,
                main.minBankHeight, main.maxBankHeight, branch.fade, main.fade);
        this.terrainFrequency = terrainFrequency;
        if (levels.worldHeight - levels.waterLevel < 48) {
            throw new IllegalArgumentException("Coupled landscapes require at least 48 blocks above sea level");
        }
        seed = context.seed.root() + preset.rivers().seedOffset;
        warpX = Noises.simplex(seed + 192371, 420, 2);
        warpZ = Noises.simplex(seed + 593921, 420, 2);
        geology = Noises.simplex(seed + 913731, Math.max(128, preset.climate().biomeShape.undergroundBiomeSize() * 3), 3);
        tablelands = new TablelandRelief(seed ^ 0x41B97E13);
        coastalCliffNoise = Noises.simplex(seed ^ 0x67C2A109, 520, 2);
        valleyStyleNoise = Noises.simplex(seed ^ 0x39E4D821, 960, 2);
        valleyFlankNoise = Noises.simplex(seed ^ 0x1D57A93B, 34, 2);
        duneWarp = Noises.simplex(seed ^ 0x54E81C2F, 128, 2);
        riverWidthNoise = Noises.simplex(seed ^ 0x2F7E9B11, 58, 1);
        bankEdgeNoise = Noises.simplex(seed ^ 0x6A43D1C7, 26, 1);
        islandRiverWarpX = Noises.simplex(seed ^ 0x3D91C4A7, 76, 1);
        islandRiverWarpZ = Noises.simplex(seed ^ 0x7A25E813, 76, 1);
        islandRiverDetailX = Noises.simplex(seed ^ 0x51B6F209, 34, 1);
        islandRiverDetailZ = Noises.simplex(seed ^ 0x1E8C4B65, 34, 1);
        basins = new BoundedCache<>(8, this::buildBasin);
        portals = new BoundedCache<>(512, this::buildPortal);
        Cell probe = new Cell();
        island = !preset.world().properties.startingIsland ? null : SurvivalIsland.select(context.worldSeed, levels.waterY,
                Math.max(12,levels.worldHeight-levels.waterY-38), Math.min(preset.world().properties.oceanDepth,levels.waterY+levels.worldDepth-8),
                preset.rivers().riverCount>0, preset.rivers().lakes.chance>0,
                preset.world().properties.startingIslandSize, preset.world().properties.islandLayout, preset.world().properties.islandEcologyVersion,
                preset.world().properties.islandLandformVersion, (x,z) -> {
                    base(probe,x+(warpX.compute(x,z,0)-0.5f)*80,z+(warpZ.compute(x,z,0)-0.5f)*80);
                    return probe.height*levels.terrainScaleFactor;
                });
        homeMine=island!=null && preset.caves().entranceVersion>=4 ? planHomeMine(context.worldSeed) : null;
    }

    public SurvivalIsland startingIsland() { return island; }
    public HomeIslandMine homeMine() { return homeMine; }

    public java.util.List<LivingRegions.Site> mainlandRegions(int x,int z) {
        if (preset.world().properties.livingRegionVersion == 0) return java.util.List.of();
        Cell probe=new Cell();
        base(probe,x+(warpX.compute(x,z,0)-0.5f)*80,z+(warpZ.compute(x,z,0)-0.5f)*80);
        return basins.get(PosUtil.pack(probe.continentX,probe.continentZ)).livingRegions();
    }

    public java.util.List<GeologicalWonders.Site> mainlandWonders(int x, int z) {
        if (preset.terrain().general.wonderVersion == 0) return java.util.List.of();
        Cell probe = new Cell();
        base(probe, x + (warpX.compute(x, z, 0) - 0.5f) * 80, z + (warpZ.compute(x, z, 0) - 0.5f) * 80);
        return basins.get(PosUtil.pack(probe.continentX, probe.continentZ)).wonders();
    }

    private HomeIslandMine existingHomeMine() {
        CaveMouth chosen=null; double nearest=Double.POSITIVE_INFINITY;
        int cx=island.centerX(),cz=island.centerZ(),radius=(int)Math.ceil(285*island.homeScale())+16;
        for(var mouth:ordinaryMouthsNear(cx,cz,radius)){
            double distance=Math.hypot(mouth.x()-cx,mouth.z()-cz);
            if (island.prefersHighEntrance() && mouth.y()<levels.waterY+26) distance+=radius*3;
            if(distance<nearest && island.homeGround(mouth.x(),mouth.z()).shore()>0) {chosen=mouth;nearest=distance;}
        }
        return chosen==null ? null : new HomeIslandMine(chosen,ordinaryGalleryAt(chosen),false);
    }

    private HomeIslandMine planHomeMine(long worldSeed) {
        var existing=existingHomeMine();
        if(existing!=null && (!island.prefersHighEntrance() || existing.mouth().y()>=levels.waterY+26))return withDeepMine(existing,worldSeed);
        Cell probe=new Cell(); Query q=new Query();
        var fitted=HomeIslandMine.fit(island,worldSeed,levels.waterY,(x,z)->{
            float h=surfaceY(probe,q,x,z);
            return new HomeIslandMine.Column(h,Math.max(levels.waterY,probe.riverWaterLevel*levels.terrainScaleFactor),
                    q.waterDistance,probe.terrain.isRiver()||probe.terrain.isLake()||probe.terrain.isWetland());
        });
        if(existing!=null && (fitted==null || fitted.mouth().y()<levels.waterY+26)) return withDeepMine(existing,worldSeed);
        if(fitted!=null)return withDeepMine(fitted,worldSeed);
        island=island.withMineRib();
        portals.clear(); // Ordinary sites in this small region must now agree with its rebuilt catchment.
        existing=existingHomeMine();
        return withDeepMine(existing!=null ? existing : island.mineRib().passage(), worldSeed);
    }

    private HomeIslandMine withDeepMine(HomeIslandMine mine, long worldSeed) {
        if (mine == null || preset.caves().entranceVersion < 5 || mine.gallery().deep() != null) return mine;
        float prefRadius = Math.clamp(34 * island.homeScale(), 30, 42);
        int deepSeed = (int) (worldSeed ^ (worldSeed >>> 32) ^ 0x4D339B17);
        float carb = smooth((geology.compute(mine.mouth().x(), mine.mouth().z(), 0) - 0.25f) / 0.5f);
        boolean volc = island.homeKind() == dev.richasy.terravista.terrain.landscape.IslandRelief.Kind.RIFT_SHIELD;
        var deep = CaveGallery.DeepSystem.create(mine.inward(), island.centerX(), island.centerZ(),
                prefRadius, deepSeed, -preset.world().properties.worldDepth,
                preset.caves().entranceVersion, carb, volc);
        return new HomeIslandMine(mine.mouth(), mine.gallery().withDeep(deep), mine.added());
    }

    @Override
    public void apply(Cell cell, float x, float z) {
        float beach = cell.beachNoise;
        sampleSurface(cell, x, z, queries.get(), false);
        cell.beachNoise = beach;
    }

    public void applyHydrology(Cell cell, float x, float z) {
        Query query = queries.get();
        if (query.x != x || query.z != z) sampleSurface(cell, x, z, query, false);
        if (!query.waterFinished) carve(cell, query, x, z);
        if (query.islandWeight>0) query.beforeClimate=cell.terrain;
    }

    public void finishClimate(Cell cell, float x, float z) {
        Query query = queries.get();
        if (query.islandWeight>0) {
            float w=query.islandWeight;
            cell.terrain=query.beforeClimate;
            cell.temperature=lerp(cell.temperature,0.12f+0.38f*cell.temperature,w);
            cell.moisture=lerp(cell.moisture,0.20f+0.44f*cell.moisture,w);
            if(query.sandy)cell.temperature=Math.max(0.25f,cell.temperature);
        }
        float riparian = (float) Math.exp(-query.waterDistance / 240);
        // Apply continental orographic rain shadow (+ windward lift, - leeward dry belt).
        float rainShadow = query.islandWeight > 0 ? 0f : query.rainShadow;
        float shadowMoisture = Math.clamp(cell.moisture + rainShadow * 0.28f, -1f, 1f);
        float moisture = Math.clamp((shadowMoisture + 1) * 0.5f, 0, 1);
        float wetness = Math.clamp(moisture * 0.65f + riparian * 0.35f, 0, 1);
        cell.moisture = Math.clamp(shadowMoisture + riparian * 0.3f, -1, 1);
        cell.regionMoisture = Math.clamp(cell.regionMoisture + rainShadow * 0.14f + riparian * 0.15f, 0, 1);
        boolean ecotones = preset.climate().ecotoneVersion >= 1;
        float altitude = Math.max(0, cell.height * levels.terrainScaleFactor - levels.waterY - (ecotones ? 24 : 80));
        cell.temperature = Math.clamp(cell.temperature - altitude * (ecotones ? 0.0038f : 0.14f / 160), -1, 1);
        float localRelief = 0, terrainPosition = 0;
        if (ecotones && query.basin != null) {
            if (!landforms) query.basin.sampleLandform(query.u, query.v, query.sample);
            localRelief = query.sample.localRelief;
            terrainPosition = query.sample.terrainPosition;
        }
        if (query.fineHeight > levels.waterY + 0.25f) preparePortals(query, x, z, true);
        else if (preset.caves().entranceVersion >= 5) preparePortals(query, x, z, false);
        else {
            query.tubeDistance = query.roomDistance = 16;
            query.tubeY = query.roomY = query.mouthWeight = 0;
            query.passage = query.join = null;
            query.deepPassage = null;
            query.deepCaveBias = 0;
        }
        cell.natural = new NaturalColumn(cell.height * levels.terrainScaleFactor, query.waterDistance,
                query.relief, query.carbonate, wetness, query.volcanic,
                query.tubeDistance, query.tubeY, query.mouthWeight, query.roomDistance, query.roomY,
                localRelief, terrainPosition, query.groundSlope, query.bankProcess, query.face.exposure,
                query.passage, query.join, query.deepPassage, query.deepCaveBias,
                query.wonder.kind, query.wonder.intensity, query.wonder.wonderWaterLevel,
                query.wonder.cliffFace, query.wonder.terraceRim, query.wonder.cenoteRim,
                query.tableland.topWeight, query.tableland.cliffStrength, query.coastalCliff,
                query.valleyTerrace, query.gorgeWall, query.continentality, rainShadow);
    }

    private void sampleSurface(Cell cell, float x, float z, Query query, boolean hydrology) {
        float w=island==null ? 0 : island.weight(x,z);
        query.islandWeight=w;
        query.waterFinished=false;
        query.face.exposure=0;
        query.routingHeight=Float.NaN;
        query.onMineDivide=false;
        query.sandy=false;
        query.wonder.reset();
        query.wonderGorgeDelta = 0;
        query.tableland.reset();
        query.coastalCliff = 0;
        query.valleyTerrace = 0;
        query.gorgeWall = 0;
        query.continentality = 0;
        query.rainShadow = 0;
        query.islandShore = Float.POSITIVE_INFINITY;
        if (w == 0) { sampleMainland(cell,x,z,query,hydrology); return; }
        var g=island.ground(x,z);
        if (w<1) {
            sampleMainland(cell,x,z,query,true);
            query.face.exposure *= 1-w;
            cell.regionWeight *= 1-w;
            float h=lerp(cell.height*levels.terrainScaleFactor,g.height(),w);
            cell.height=h/levels.terrainScaleFactor;
            if (cell.riverWaterLevel>0) cell.riverWaterLevel=lerp(cell.riverWaterLevel,levels.water,w);
            if (h<=levels.waterY || h<=levels.waterY+3 && g.height()<levels.waterY && cell.riverWaterLevel==0) {
                seaOrShore(cell,h);
                cell.riverWaterLevel=0; cell.riverZone=RiverZone.None; cell.riverMask=1; cell.hasFlow=false; cell.flowAngle=0;
            }
            query.fineHeight=h; query.waterFinished=true; query.beforeClimate=cell.terrain;
            return;
        }
        cell.reset();
        query.x=query.u=x; query.z=query.v=z; query.fineHeight=g.height();
        query.islandShore=g.shore();
        cell.islandSkin=g.skin();
        cell.islandKind=g.kind();
        cell.islandExposure=g.exposure();
        query.sandy=g.kind()==dev.richasy.terravista.terrain.landscape.IslandRelief.Kind.SAND_KEY;
        cell.height=g.height()/levels.terrainScaleFactor;
        cell.continentX=island.centerX(); cell.continentZ=island.centerZ();
        cell.globalContinentScale=preset.world().continent.continentScale;
        query.basin=null; query.groundSlope=-1; query.bankProcess=0;
        query.volcanic=g.kind()==dev.richasy.terravista.terrain.landscape.IslandRelief.Kind.RIFT_SHIELD && g.shore()>10 && g.height()>levels.waterY+12;
        query.carbonate=smooth((geology.compute(x,z,0)-0.25f)/0.5f);
        query.relief=Math.clamp((g.height()-levels.waterY)/80,0,1);
        query.waterDistance=Math.max(0,g.shore());
        var points=preset.world().controlPoints;
        if (g.height()<=levels.waterY+0.25f) seaOrShore(cell,g.height());
        else {
            cell.terrain=g.shore()<7 ? TerrainType.BEACH : g.height()>levels.waterY+35 ? TerrainType.HILLS : TerrainType.FLATS;
            cell.continentEdge=lerp(points.beach,points.inland,smooth(g.shore()/65));
            cell.erosion=lerp(0.39f,-0.36f,query.relief);
            cell.weirdness=lerp(-0.2f,0.54f,query.relief);
            query.basin=island.drainageAt(x,z);
            float drainX = x, drainZ = z;
            var rib=island.mineRib();
            float warpFade = query.basin.lakeWarpDamping(x, z);
            if (g.skin() == dev.richasy.terravista.terrain.landscape.IslandRelief.Skin.KARST_WALL
                    || g.skin() == dev.richasy.terravista.terrain.landscape.IslandRelief.Skin.HOLLOW_FLOOR) {
                warpFade = 0f;
            } else if (rib != null && g.shore() > 4 && rib.mask(x, z) > 0f) {
                warpFade *= 1f - Math.clamp(rib.mask(x, z), 0f, 1f);
            }
            // Keep warp strictly smooth and low-gradient (|grad| < 0.35) so every straight D8 island reach
            // curves into sweeping alluvial meanders without ever pinching, folding, or creating Voronoi spikes.
            if (warpFade > 0.01f) {
                float coastScale = 0.72f + 0.28f * smooth(g.shore() / 24f);
                float amp = warpFade * coastScale;
                drainX = x + ((islandRiverWarpX.compute(x, z, 0) - 0.5f) * 24f
                        + (islandRiverDetailX.compute(x, z, 0) - 0.5f) * 5.0f) * amp;
                drainZ = z + ((islandRiverWarpZ.compute(x, z, 0) - 0.5f) * 24f
                        + (islandRiverDetailZ.compute(x, z, 0) - 0.5f) * 5.0f) * amp;
            }
            query.basin.sample(drainX, drainZ, query.sample);
            query.basin.sampleLandform(drainX, drainZ, query.sample);
            query.groundSlope=query.basin.groundSlope(x,z);
            query.waterDistance=Math.min(query.waterDistance,query.sample.waterDistance);
            if(rib!=null && g.shore()>5 && rib.mask(x,z)>=1) {
                // The spring-free crown is part of the routed bed. Keep interpolated bank fringes on its flanks.
                query.onMineDivide=true;query.waterDistance=Math.max(9,query.waterDistance);
            }
        }
        if(hydrology) carve(cell,query,x,z);
        query.beforeClimate=cell.terrain;
    }

    private void seaOrShore(Cell cell,float height) {
        var points=preset.world().controlPoints;
        float depth=levels.waterY-height;
        cell.terrain=depth<0 ? TerrainType.BEACH : depth>13 ? TerrainType.DEEP_OCEAN : TerrainType.SHALLOW_OCEAN;
        cell.continentEdge=depth<0 ? points.beach : depth>13 ? points.deepOcean*(1-smooth((depth-13)/30))
                : lerp(points.shallowOcean,points.deepOcean,smooth(depth/13));
    }

    private void sampleMainland(Cell cell, float x, float z, Query query, boolean hydrology) {
        query.x = x;
        query.z = z;
        query.groundSlope = -1;
        query.bankProcess = 0;
        query.u = x + (warpX.compute(x, z, 0) - 0.5f) * 80;
        query.v = z + (warpZ.compute(x, z, 0) - 0.5f) * 80;
        base(cell, query.u, query.v);
        query.fineHeight = cell.height * levels.terrainScaleFactor;
        if (query.fineHeight <= levels.waterY + 0.25f) {
            query.basin = null;
            query.waterDistance = 0;
            query.carbonate = query.relief = 0;
            query.volcanic = false;
            return;
        }
        query.basin = basins.get(PosUtil.pack(cell.continentX, cell.continentZ));
        query.basin.sample(query.u, query.v, query.sample);
        query.rainShadow = query.sample.rainShadow;
        var cpts = preset.world().controlPoints;
        query.continentality = smooth((cell.continentEdge - cpts.coast) / Math.max(0.08f, 0.85f - cpts.coast));
        float residual = query.fineHeight - query.sample.height;
        float detail = Math.clamp(residual, -3, 3);
        if (landforms) {
            query.basin.sampleLandform(query.u, query.v, query.sample);
            query.groundSlope = query.basin.groundSlope(query.u, query.v);
            // Keep the watershed surface authoritative at shorelines and spill saddles.
            if (!Float.isFinite(query.sample.lakeLevel)) {
                float shoulder = smooth((query.sample.waterDistance - 48) / 72)
                        * smooth((query.groundSlope - 0.08f) / 0.24f)
                        * smooth((query.fineHeight - levels.waterY - 12) / 24);
                detail = lerp(detail, Math.clamp(residual, -8, 9), shoulder);
            }
        }
        float coastal = smooth((query.fineHeight - levels.waterY - 0.25f) / 6);
        float height = lerp(query.fineHeight, query.sample.height + detail, coastal);
        float mountainDelta = 0f;
        if (mountains != null && query.sample.mountainWeight > 0) {
            if (!landforms) query.basin.sampleLandform(query.u, query.v, query.sample);
            float sculpted = mountains.detail(query.basin, query.sample, query.u, query.v, query.fineHeight, detail, query.face);
            mountainDelta = lerp(query.fineHeight, query.sample.height + sculpted, coastal) - height;
        }
        float terraceDelta = 0f;
        var site = query.basin.livingRegionAt(query.u,query.v);
        if (site != null) {
            cell.livingRegion = site;
            cell.regionWeight = site.weight(query.u,query.v) * smooth((query.fineHeight-levels.waterY-1)/8);
            if (!cell.terrain.isVolcano() && !Float.isFinite(query.sample.lakeLevel) && cell.regionWeight>0
                    && landforms && query.sample.waterDistance>32) {
                float clearance = query.basin.lakeClearance(query.u, query.v,
                        Math.min(query.sample.waterDistance-32,query.sample.riverDistance-protectedBanks));
                terraceDelta = site.terrace(query.u,query.v,height,cell.regionWeight*smooth(clearance/96)
                        * smooth((height-levels.waterY-7)/12) * (1-query.sample.mountainWeight),query.groundSlope);
                height += terraceDelta;
            }
        }
        if (Float.isFinite(query.sample.isletFloor)) height=Math.max(height,query.sample.isletFloor);
        // Selective wave-cut coastal cliffs along ~26% of exposed continental headlands away from rivers & lakes.
        if (!Float.isFinite(query.sample.lakeLevel) && !cell.terrain.isVolcano() && cell.regionWeight < 0.25f) {
            float coastBand = smooth((cell.continentEdge - cpts.beach) / Math.max(0.02f, cpts.coast - cpts.beach))
                    * (1f - smooth((cell.continentEdge - (cpts.inland + 0.04f)) / 0.14f));
            if (coastBand > 0.01f) {
                float cliffRegion = smooth((coastalCliffNoise.compute(query.u, query.v, 0) - 0.65f) / 0.14f);
                float riverMouthClear = Float.isFinite(query.sample.riverDistance)
                        ? smooth((query.sample.riverDistance - protectedBanks * 0.85f) / 48f) : 1f;
                float lakeClear = smooth((query.basin.lakeClearance(query.u, query.v, 96f) - 24f) / 36f);
                float cliffEnv = coastBand * cliffRegion * riverMouthClear * lakeClear
                        * (1f - smooth(query.sample.mountainWeight / 0.35f))
                        * (1f - smooth(cell.regionWeight / 0.25f))
                        * (1f - smooth((height - levels.waterY - 34f) / 26f));
                if (cliffEnv > 0.01f) {
                    float escarp = smooth((cell.continentEdge - (cpts.beach + 0.025f)) / 0.048f);
                    float cliffLift = 13f + 9f * smooth((coastalCliffNoise.compute(query.u + 317f, query.v - 191f, 0) - 0.25f) / 0.55f);
                    height += cliffEnv * escarp * cliffLift;
                    float rimFace = escarp * (1f - smooth((cell.continentEdge - (cpts.coast + 0.024f)) / 0.045f));
                    query.coastalCliff = Math.clamp(cliffEnv * (0.35f + 1.4f * rimFace), 0f, 1f);
                }
            }
        }
        // Continent-scale regional tablelands / karst mesas yielding cleanly to routed rivers & lakes.
        if (!Float.isFinite(query.sample.lakeLevel) && !cell.terrain.isVolcano()) {
            float lakeClear = query.basin.lakeClearance(query.u, query.v, 96f);
            tablelands.evaluate(query.u, query.v, query.continentality, query.sample.mountainWeight,
                    cell.regionWeight, query.sample.riverDistance, protectedBanks, lakeClear,
                    height, levels.waterY, levels.worldHeight - 40, query.tableland);
            if (query.tableland.heightDelta > 0f) {
                height += query.tableland.heightDelta;
            }
            // Wind-sculpted asymmetric aeolian dunes in warm, arid inland lowlands (Tectonic/Terralith inspired).
            float aridTemp = smooth((query.sample.basinTemperature - 0.34f) / 0.24f);
            float aridDry = smooth((-0.24f - (query.sample.basinMoisture + query.rainShadow * 0.28f)) / 0.28f);
            if (aridTemp * aridDry > 0.02f && query.tableland.heightDelta < 1f && query.coastalCliff < 0.05f) {
                float flatEnv = aridTemp * aridDry
                        * smooth((query.sample.waterDistance - 26f) / 36f)
                        * (1f - smooth((query.sample.mountainWeight - 0.10f) / 0.22f))
                        * (1f - smooth((cell.regionWeight - 0.15f) / 0.35f))
                        * smooth((lakeClear - 24f) / 32f)
                        * coastal;
                if (flatEnv > 0.01f) {
                    float phaseWarp = (duneWarp.compute(query.u, query.v, 0) - 0.5f) * 3.8f;
                    float phase = (query.u * 0.088f + query.v * 0.036f) + phaseWarp;
                    // Asymmetric sawtooth-like dune crest: gentle windward climb, crisper leeward slip face.
                    float crest = (float) Math.sin(phase) + 0.28f * (float) Math.sin(2.0 * phase - 0.55);
                    float ridge = Math.max(0f, 0.5f + 0.42f * crest);
                    float mod = 0.55f + 0.45f * duneWarp.compute(query.u * 0.4f + 211f, query.v * 0.4f - 173f, 0);
                    height += flatEnv * ridge * mod * 4.8f;
                }
            }
        }
        if (preset.terrain().general.wonderVersion >= 1 && !Float.isFinite(query.sample.lakeLevel)) {
            var wonderSite = query.basin.wonderAt(query.u, query.v);
            if (wonderSite != null) {
                // Keep the peaceful core of living settlement plains undisturbed while letting wonders emerge on outer hills.
                float regionFade = cell.regionWeight > 0 ? smooth((0.76f - cell.regionWeight) / 0.36f) : 1f;
                float clear = query.basin.lakeClearance(query.u, query.v, 256);
                regionFade *= smooth((clear - 40) / 56) * coastal;
                if (regionFade > 0.001f) {
                    float ceiling = levels.worldHeight - 36;
                    wonderSite.evaluate(query.u, query.v, height, query.sample.riverDistance,
                            protectedBanks, ceiling, regionFade, query.wonder);
                    if (query.wonder.kind == GeologicalWonders.Kind.INCISED_GORGE) {
                        // Apply gorge canyon walls after river carving so the routed bed and inner bank stay untouched.
                        query.wonderGorgeDelta = query.wonder.heightDelta;
                    } else {
                        height += query.wonder.heightDelta;
                    }
                }
            }
        }
        // Valley width belongs to the routed bed, not to living-region terraces or sculpted mountain flanks.
        query.routingHeight = height - terraceDelta;
        if (mountainDelta != 0f) {
            height = Math.min(levels.worldHeight - 34f, height + mountainDelta);
        }
        cell.height = height / levels.terrainScaleFactor;
        query.carbonate = smooth((geology.compute(x, z, 0) - 0.25f) / 0.5f);
        query.volcanic = cell.terrain.isVolcano();
        query.relief = Math.clamp((height - levels.waterY - 18) / 140, 0, 1);
        query.waterDistance = query.sample.waterDistance;
        if (hydrology) carve(cell, query, x, z);
    }

    private void base(Cell cell, float x, float z) {
        cell.reset();
        cell.terrain = TerrainType.FLATS;
        continent.apply(cell, x, z);
        regions.apply(cell, x, z);
        base.apply(cell, x * terrainFrequency, z * terrainFrequency);
        float height = cell.height * levels.terrainScaleFactor;
        float ceiling = levels.worldHeight - 40;
        float shoulder = Math.min(levels.waterY + 108, ceiling - 16);
        if (height > shoulder) {
            float range = ceiling - shoulder;
            height = ceiling - range * (float) Math.exp(-(height - shoulder) / range);
            cell.height = height / levels.terrainScaleFactor;
        }
    }

    private DrainageBasin buildBasin(long key) {
        int centerX = PosUtil.unpackLeft(key), centerZ = PosUtil.unpackRight(key);
        int radius = preset.world().continent.continentScale * 4;
        for (int attempt = 0; ; attempt++, radius *= 2) {
            int spacing = Math.max(64, (int) Math.ceil(radius / (128.0 * 16)) * 16);
            int half = (int) Math.ceil(radius / (double) spacing);
            int size = half * 2 + 1;
            int originX = centerX - half * spacing, originZ = centerZ - half * spacing;
            float[] heights = new float[size * size];
            boolean[] land = new boolean[heights.length];
            boolean buildLiving = preset.world().properties.livingRegionVersion > 0;
            boolean buildWonders = preset.terrain().general.wonderVersion >= 1;
            boolean[] volcanic = (buildLiving || buildWonders) ? new boolean[heights.length] : null;
            // The lowland terrace needs the geographic belt even when mountain sculpting is disabled.
            byte[] mountainMask = mountains == null && volcanic == null ? null : new byte[heights.length];
            float[] runoff = variedRivers ? new float[heights.length] : null;
            float[] carbonateGrid = buildWonders ? new float[heights.length] : null;
            float[] tempGrid = buildWonders ? new float[heights.length] : null;
            float[] moistGrid = buildWonders ? new float[heights.length] : null;
            boolean clipped = false;
            Cell sample = new Cell();
            for (int z = 0; z < size; z++) {
                for (int x = 0; x < size; x++) {
                    base(sample, originX + x * spacing, originZ + z * spacing);
                    int i = z * size + x;
                    heights[i] = sample.height * levels.terrainScaleFactor;
                    land[i] = sample.continentX == centerX && sample.continentZ == centerZ
                            && heights[i] > levels.waterY + 0.5f;
                    if (mountainMask != null && land[i] && sample.terrain.isMountain() && !sample.terrain.isVolcano())
                        mountainMask[i] = 1;
                    if (volcanic != null) volcanic[i] = land[i] && sample.terrain.isVolcano();
                    if ((runoff != null || buildWonders) && land[i]) {
                        float wx = originX + x * spacing, wz = originZ + z * spacing;
                        climate.apply(sample, wx, wz, true);
                        float carbonate = smooth((geology.compute(wx, wz, 0) - 0.25f) / 0.5f);
                        if (runoff != null) runoff[i] = RiverReach.runoff(sample.moisture, carbonate);
                        if (buildWonders) {
                            carbonateGrid[i] = carbonate;
                            tempGrid[i] = sample.temperature;
                            moistGrid[i] = sample.moisture;
                        }
                    }
                    if (land[i] && (x == 0 || z == 0 || x == size - 1 || z == size - 1)) clipped = true;
                }
            }
            if (clipped && attempt < 2) continue;
            var rivers = preset.rivers();
            return new DrainageBasin(size, spacing, originX, originZ, levels.waterY, heights, land, runoff,
                    new DrainageBasin.Parameters(rivers.riverCount, rivers.branchRivers.bedDepth,
                            rivers.mainRivers.bedDepth, rivers.lakes.chance,
                            Math.max(spacing * (double) spacing * 2, rivers.lakes.sizeMin * (double) rivers.lakes.sizeMin * 0.1),
                            Math.pow(rivers.lakes.sizeMax * 2.0, 2), rivers.lakes.minStartDistance,
                            rivers.lakes.maxStartDistance, seed ^ centerX * 73428767 ^ centerZ * 912931),
                    rivers.lakes.shorelineVersion<1 ? null : (wx,wz,coarse) -> {
                        base(sample,wx,wz);
                        float h=sample.height*levels.terrainScaleFactor;
                        return lerp(h,coarse+Math.clamp(h-coarse,-3,3),smooth((h-levels.waterY-0.25f)/6));
                    }, mountainMask, volcanic, buildLiving, carbonateGrid, tempGrid, moistGrid);
        }
    }

    private void carve(Cell cell, Query query, float x, float z) {
        var sample = query.sample;
        float height = cell.height * levels.terrainScaleFactor;
        cell.riverWaterLevel = 0;
        cell.riverMask = 1;
        cell.riverZone = RiverZone.None;
        cell.hasFlow = false;
        cell.flowAngle = 0;
        if (query.fineHeight <= levels.waterY + 0.25f || query.onMineDivide) return;
        if (Float.isFinite(sample.lakeLevel) && height < sample.lakeLevel - 0.15f) {
            float shore = smooth((sample.lakeLevel - height) / 4);
            cell.height = Math.min(height, sample.lakeLevel - 0.5f - preset.rivers().lakes.depth * shore)
                    / levels.terrainScaleFactor;
            cell.riverWaterLevel = sample.lakeLevel / levels.terrainScaleFactor;
            cell.terrain = LAKE;
            cell.riverZone = RiverZone.Riverbed;
            cell.riverMask = 0;
            cell.erosionMask = true;
            query.waterDistance = 0;
            return;
        }
        if (Float.isFinite(sample.isletFloor) && height >= sample.lakeLevel-0.15f) return;
        if (!Float.isFinite(sample.riverDistance)) return;
        if (variedRivers) {
            carveReach(cell, query, x, z);
            if (query.wonderGorgeDelta != 0 && !cell.terrain.isRiver() && !cell.terrain.isLake()
                    && cell.riverZone != RiverZone.Riverbed && cell.riverZone != RiverZone.Banks) {
                float cur = cell.height * levels.terrainScaleFactor;
                float ceiling = levels.worldHeight - 36;
                float room = Math.max(0, ceiling - cur);
                if (room > 0) {
                    cell.height = (cur + room * (float) Math.tanh(query.wonderGorgeDelta / room)) / levels.terrainScaleFactor;
                }
            }
            return;
        }
        float mainness = smooth((sample.accumulation - query.basin.channelThreshold())
                / (query.basin.mainThreshold() - (float) query.basin.channelThreshold()));
        RiverSettings.River branch = preset.rivers().branchRivers, main = preset.rivers().mainRivers;
        float fade = Math.max(0.05f, lerp(branch.fade, main.fade, mainness));
        float head = smooth((sample.accumulation / query.basin.channelThreshold() - 1) / fade);
        float radius = Math.max(1.5f, lerp(branch.bedWidth, main.bedWidth, mainness) * (0.3f + 0.7f * head));
        float bankWidth = Math.max(2, lerp(branch.bankWidth, main.bankWidth, mainness));
        float bankMin = lerp(branch.minBankHeight, main.minBankHeight, mainness);
        float bankMax = lerp(branch.maxBankHeight, main.maxBankHeight, mainness);
        float bankHeight = lerp(bankMin, bankMax, query.carbonate);
        float water = estuaryWater(sample.riverLevel, cell.continentEdge, query.islandWeight == 1);
        float incision = Math.max(0, (Float.isNaN(query.routingHeight) ? height : query.routingHeight) - water);
        float valley = radius + bankWidth + Math.clamp(incision * 4, 24, 180);
        float distance = sample.riverDistance;
        query.waterDistance = Math.min(query.waterDistance, Math.max(0, distance - radius));
        cell.riverMask = Math.clamp(distance / valley, 0, 1);
        if (distance < radius) {
            float depth = 0.5f + lerp(branch.bedDepth, main.bedDepth, mainness)
                    * (float) Math.sqrt(Math.max(0, 1 - distance * distance / (radius * radius)));
            cell.height = Math.min(height, water - depth) / levels.terrainScaleFactor;
            cell.riverWaterLevel = water / levels.terrainScaleFactor;
            cell.terrain = TerrainType.RIVER;
            cell.riverZone = RiverZone.Riverbed;
            cell.erosionMask = true;
            double angle = worldFlowAngle(x, z, sample.flowX, sample.flowZ);
            cell.flowAngle = ChunkFlowField.pack(0.45f + 0.35f * mainness, angle);
            cell.hasFlow = cell.flowAngle != 0;
        } else if (distance < valley) {
            float bank = water + 0.25f + bankHeight * smooth((distance - radius) / bankWidth);
            float blend = smooth((distance - radius - bankWidth) / Math.max(1, valley - radius - bankWidth));
            float target = lerp(bank, height, blend);
            cell.height = (height >= bank ? Math.min(height, target) : Math.max(height, bank * (1 - blend) + height * blend))
                    / levels.terrainScaleFactor;
            cell.riverWaterLevel = water / levels.terrainScaleFactor;
            cell.riverZone = distance < radius + bankWidth ? RiverZone.Banks : RiverZone.ValleyFadeout;
            if (distance < radius + bankWidth) cell.terrain = TerrainType.FLATS;
        }
    }

    private void carveReach(Cell cell, Query query, float x, float z) {
        var sample = query.sample;
        var section = query.section;
        boolean brook=query.islandWeight==1;
        RiverReach.sample(brook ? BROOK : reaches, sample.discharge, query.basin.channelThreshold(), query.basin.mainThreshold(),
                sample.grade, sample.confinement, sample.bend, sample.bankTilt, query.carbonate, section);
        float height = cell.height * levels.terrainScaleFactor;
        float side = sample.signedDistance, distance = sample.riverDistance;
        float water = estuaryWater(sample.riverLevel, cell.continentEdge, brook);
        applyOrganicSectionVariation(section, query.x, query.z,
                brook, query.continentality, query.islandShore, water);
        float radius = section.widthAt(side), bankWidth = section.bankWidthAt(side);
        if (landforms) {
            // Positive is the depositional inner bank, negative is the eroding outer bank.
            float fringe = smooth((distance / radius - 0.35f) / 0.5f)
                    * (1 - smooth((distance - radius) / Math.max(5, bankWidth)));
            query.bankProcess = Math.signum(side) * section.bend * fringe;
        }
        float wallRef = Float.isNaN(query.routingHeight) ? height : query.routingHeight;
        float incision = Math.max(0, wallRef - water);
        float valleyWidth = bankWidth + Math.clamp(incision * 3 / (1 + section.confinement), brook ? 5 : 16, brook ? 30 : 160);
        query.waterDistance = Math.min(query.waterDistance, Math.max(0, distance - radius));
        cell.riverMask = Math.clamp(distance / (radius + valleyWidth), 0, 1);
        if (distance < radius) {
            float depth = section.depthAt(side);
            // Keep dry inner point bars cleanly at the waterline bench rather than restoring uncarved canyon walls.
            cell.height = (depth > 0 ? Math.min(height, water - depth) : water + 1.05f) / levels.terrainScaleFactor;
            cell.riverWaterLevel = water / levels.terrainScaleFactor;
            cell.terrain = depth > 0 ? TerrainType.RIVER : TerrainType.FLATS;
            cell.riverZone = depth > 0 ? RiverZone.Riverbed : RiverZone.Banks;
            cell.erosionMask = true;
            if (depth > 0) {
                cell.flowAngle = ChunkFlowField.pack(section.strengthAt(side), brook ? Math.atan2(sample.flowZ,sample.flowX)
                        : worldFlowAngle(x, z, sample.flowX, sample.flowZ));
                cell.hasFlow = cell.flowAngle != 0;
            }
            return;
        }
        float style = brook ? 0f : valleyStyleNoise.compute(query.u, query.v, 0);
        float flank = valleyFlankNoise.compute(query.u, query.v, 0);
        float tableInf = brook ? 0f : Math.max(query.tableland.topWeight, query.tableland.cliffStrength);

        if (brook) {
            // Multi-reach lower-envelope valley blending for island brooks with gentle flank roughness beyond the
            // smooth waterline apron so bends and confluences never leave stiff parallel ditches or shear creases.
            int active = 0;
            float minCarved = height;
            float maxLift = 0f;
            float minWater = Float.POSITIVE_INFINITY;
            boolean anyBank = false;
            boolean anyDeepCarve = false;
            int reachesFound = sample.reachCount;
            for (int i = 0; i < reachesFound; i++) {
                float distI = sample.reachDistance[i];
                float waterI = sample.reachWater[i];
                float incI = Math.max(0, wallRef - waterI);
                if (distI >= 24f + Math.clamp(incI * 3f, 5f, 30f)) continue;
                RiverReach.sample(BROOK, sample.reachDischarge[i], query.basin.channelThreshold(), query.basin.mainThreshold(),
                        sample.reachGrade[i], sample.reachConfinement[i], sample.reachBend[i], sample.reachBankTilt[i],
                        query.carbonate, section);
                applyOrganicSectionVariation(section, query.x, query.z, true, 0f, query.islandShore, waterI);
                float sideI = sample.reachSignedDistance[i];
                float radI = section.widthAt(sideI);
                float bwI = section.bankWidthAt(sideI);
                float vwI = bwI + Math.clamp(incI * 3 / (1 + section.confinement), 5, 30);
                query.waterDistance = Math.min(query.waterDistance, Math.max(0, distI - radI));
                cell.riverMask = Math.min(cell.riverMask, Math.clamp(distI / (radI + vwI), 0, 1));
                if (distI < radI + vwI) {
                    float outI = Math.max(0f, distI - radI);
                    float roughMask = smooth((outI - 2.2f) / 7f) * (1f - smooth((outI - vwI * 0.78f) / Math.max(4f, vwI * 0.25f)));
                    float effOut = Math.max(0f, outI + (flank - 0.5f) * 2f * roughMask * Math.min(4.5f, vwI * 0.16f));
                    float exponent = 1f + 0.45f * Math.signum(sideI) * section.bend;
                    float bFrac = Math.clamp(effOut / Math.max(1f, bwI), 0f, 1f);
                    float bank = waterI + 1.05f + section.bankHeightAt(sideI) * (float) Math.pow(bFrac, exponent);
                    float recovery = smooth(Math.clamp(effOut / Math.max(1f, vwI), 0f, 1f));
                    float target = lerp(bank, height, recovery);
                    float hI = height >= waterI + 1.05f ? Math.min(height, target)
                            : Math.max(height, lerp(waterI + 1.05f, height, recovery));
                    float liftI = Math.max(0f, hI - height);
                    query.reachCarve[active] = hI;
                    query.reachWater[active] = waterI;
                    query.reachOut[active] = outI;
                    query.reachBankWidth[active] = bwI;
                    if (hI < minCarved) {
                        minCarved = hI;
                        anyDeepCarve = true;
                    }
                    if (liftI > maxLift) maxLift = liftI;
                    if (waterI < minWater) minWater = waterI;
                    if (outI < bwI) anyBank = true;
                    active++;
                }
            }
            if (active == 0) return;
            float carved;
            float activeWater = water;
            if (anyDeepCarve) {
                float sumP = 0f, sumW = 0f;
                for (int j = 0; j < active; j++) {
                    float hI = query.reachCarve[j];
                    if (hI >= height) continue;
                    float delta = hI - minCarved;
                    if (delta > 16f) continue;
                    float w = (float) Math.exp(-delta * 0.30f);
                    sumP += w;
                    sumW += w * query.reachWater[j];
                }
                float minSafe = minWater + 1.05f;
                carved = Math.max(minCarved, minSafe);
                for (int j = 0; j < active; j++) {
                    if (query.reachOut[j] < query.reachBankWidth[j]) {
                        float lock = 1f - smooth(query.reachOut[j] / Math.max(1f, query.reachBankWidth[j]));
                        carved = Math.max(carved, lerp(minSafe, query.reachWater[j] + 1.05f, lock));
                    }
                }
                if (sumP > 0f) activeWater = sumW / sumP;
            } else {
                carved = height + maxLift;
            }
            cell.height = carved / levels.terrainScaleFactor;
            cell.riverWaterLevel = activeWater / levels.terrainScaleFactor;
            cell.riverZone = anyBank ? RiverZone.Banks : RiverZone.ValleyFadeout;
            return;
        }

        // Evaluate the continuous lower envelope across every nearby river segment so bend medial axes,
        // parallel valleys and multi-branch confluences never produce vertical shear walls.
        int active = 0;
        float minCarved = height;
        float maxLift = 0f;
        float minWater = Float.POSITIVE_INFINITY;
        boolean anyBank = false;
        boolean anyDeepCarve = false;
        int reachesFound = sample.reachCount;
        for (int i = 0; i < reachesFound; i++) {
            float distI = sample.reachDistance[i];
            float waterI = estuaryWater(sample.reachWater[i], cell.continentEdge, false);
            float incI = Math.max(0, wallRef - waterI);
            if (distI >= protectedBanks * 1.35f + Math.clamp(incI * 3f, 16f, 160f)) continue;
            RiverReach.sample(reaches, sample.reachDischarge[i], query.basin.channelThreshold(), query.basin.mainThreshold(),
                    sample.reachGrade[i], sample.reachConfinement[i], sample.reachBend[i], sample.reachBankTilt[i],
                    query.carbonate, section);
            applyOrganicSectionVariation(section, query.x, query.z, false, query.continentality, Float.POSITIVE_INFINITY, waterI);
            float sideI = sample.reachSignedDistance[i];
            float radI = section.widthAt(sideI);
            float bwI = section.bankWidthAt(sideI);
            float vwI = bwI + Math.clamp(incI * 3 / (1 + section.confinement), 16, 160);
            query.waterDistance = Math.min(query.waterDistance, Math.max(0, distI - radI));
            cell.riverMask = Math.min(cell.riverMask, Math.clamp(distI / (radI + vwI), 0, 1));
            if (distI < radI + vwI) {
                float outI = Math.max(0f, distI - radI);
                RiverReach.sampleValley(outI, bwI, vwI, waterI, section.bankHeightAt(sideI), height,
                        Math.signum(sideI) * section.bend, section.confinement, style, tableInf,
                        cell.regionWeight, flank, query.valley);
                float recI = smooth(outI / vwI);
                float hI = height >= waterI + 1.05f ? Math.min(height, query.valley.targetHeight)
                        : Math.max(height, lerp(waterI + 1.05f, height, recI));
                float liftI = Math.max(0f, hI - height);
                query.reachCarve[active] = hI;
                query.reachGorge[active] = query.valley.gorgeStrength;
                query.reachTerrace[active] = query.valley.terraceStrength;
                query.reachWater[active] = waterI;
                query.reachOut[active] = outI;
                query.reachBankWidth[active] = bwI;
                if (hI < minCarved) {
                    minCarved = hI;
                    anyDeepCarve = true;
                }
                if (liftI > maxLift) maxLift = liftI;
                if (waterI < minWater) minWater = waterI;
                if (outI < bwI) anyBank = true;
                active++;
            }
        }

        if (active == 0) return;

        float carved, gorge = 0f, terrace = 0f;
        float activeWater = water;
        if (anyDeepCarve) {
            float sumP = 0f, sumG = 0f, sumT = 0f, sumW = 0f;
            for (int j = 0; j < active; j++) {
                float hI = query.reachCarve[j];
                if (hI >= height) continue;
                float delta = hI - minCarved;
                if (delta > 30f) continue;
                float w = (float) Math.exp(-delta * 0.22f);
                sumP += w;
                sumG += w * query.reachGorge[j];
                sumT += w * query.reachTerrace[j];
                sumW += w * query.reachWater[j];
            }
            float minSafe = minWater + 1.05f;
            carved = Math.max(minCarved, minSafe);
            for (int j = 0; j < active; j++) {
                if (query.reachOut[j] < query.reachBankWidth[j]) {
                    float lock = 1f - smooth(query.reachOut[j] / Math.max(1f, query.reachBankWidth[j]));
                    carved = Math.max(carved, lerp(minSafe, query.reachWater[j] + 1.05f, lock));
                }
            }
            if (sumP > 0f) {
                gorge = sumG / sumP;
                terrace = sumT / sumP;
                activeWater = sumW / sumP;
            }
        } else {
            carved = height + maxLift;
        }

        cell.height = carved / levels.terrainScaleFactor;
        query.valleyTerrace = terrace;
        query.gorgeWall = gorge;
        cell.riverWaterLevel = activeWater / levels.terrainScaleFactor;
        cell.riverZone = anyBank ? RiverZone.Banks : RiverZone.ValleyFadeout;
    }

    /**
     * Adds natural pool-riffle width/depth breathing, independent left/right bank micro-wobble, and smooth
     * coastal mouth flaring onto a river cross-section while preserving continuity across the centerline.
     */
    private void applyOrganicSectionVariation(RiverReach.Section section, float wx, float wz,
                                              boolean brook, float continentality, float islandShore, float water) {
        // Evaluate width/edge modulation in continuous world coordinates so every segment boundary and bend
        // stays C2 smooth with zero Voronoi discontinuities, while opposite banks naturally sample different edge values.
        float pool = smooth((riverWidthNoise.compute(wx, wz, 0) - 0.22f) / 0.56f);
        float edge = smooth((bankEdgeNoise.compute(wx, wz, 0) - 0.22f) / 0.56f);
        float poolScale = brook ? (0.80f + 0.48f * pool) : (0.88f + 0.24f * pool);
        float edgeScale = 1f + (edge - 0.5f) * (brook ? 0.24f : 0.14f);
        float mouthFlare = 1f;
        if (brook) {
            if (islandShore < 28f && water <= levels.waterY + 3.5f) {
                float coastNear = smooth((28f - islandShore) / 28f);
                float lowHead = smooth((levels.waterY + 3.5f - water) / 2.8f);
                mouthFlare = 1f + 0.55f * coastNear * lowHead;
            }
        } else if (continentality < 0.14f) {
            float estuary = 1f - smooth(continentality / 0.14f);
            mouthFlare = 1f + 0.28f * estuary;
        }
        float minRad = brook ? 1.35f : 1.5f;
        float totalScale = poolScale * edgeScale * mouthFlare;
        section.leftWidth = Math.max(minRad, section.leftWidth * totalScale);
        section.rightWidth = Math.max(minRad, section.rightWidth * totalScale);
        section.depth *= brook ? (0.84f + 0.36f * pool) : (0.92f + 0.18f * pool);
        section.thalweg = Math.clamp(section.thalweg, -section.rightWidth * 0.55f, section.leftWidth * 0.55f);
    }

    private float estuaryWater(float rawRiverLevel, float continentEdge, boolean brook) {
        if (brook) return rawRiverLevel;
        var cpts = preset.world().controlPoints;
        float mouthGrade = smooth((continentEdge - cpts.beach) / Math.max(0.06f, cpts.coast + 0.07f - cpts.beach));
        return lerp(levels.waterY, rawRiverLevel, mouthGrade);
    }

    private double worldFlowAngle(float x, float z, float dx, float dz) {
        float a = 1 + (warpX.compute(x + 2, z, 0) - warpX.compute(x - 2, z, 0)) * 20;
        float b = (warpX.compute(x, z + 2, 0) - warpX.compute(x, z - 2, 0)) * 20;
        float c = (warpZ.compute(x + 2, z, 0) - warpZ.compute(x - 2, z, 0)) * 20;
        float d = 1 + (warpZ.compute(x, z + 2, 0) - warpZ.compute(x, z - 2, 0)) * 20;
        float determinant = a * d - b * c;
        if (Math.abs(determinant) < 0.1f) return Math.atan2(dz, dx);
        return Math.atan2((-c * dx + a * dz) / determinant, (d * dx - b * dz) / determinant);
    }

    private Portal buildPortal(long key) {
        int gx = PosUtil.unpackLeft(key), gz = PosUtil.unpackRight(key);
        if (random(gx, gz, 0) >= preset.caves().entranceCaveProbability) return NO_PORTAL;
        float x = (gx + 0.5f + (random(gx, gz, 1) - 0.5f) * 0.5f) * portalSpacing;
        float z = (gz + 0.5f + (random(gx, gz, 2) - 0.5f) * 0.5f) * portalSpacing;
        Cell probe = new Cell();
        Query query = new Query();
        Portal primary = probePortal(gx, gz, x, z, probe, query, false);
        if (primary.valid || preset.caves().entranceVersion < 2) return primary;
        // One entrance at most per eligible cell. Try different footslopes, not a bigger probability or a deeper tunnel.
        int rotation = (int) (random(gx, gz, 7) * 4);
        for (int i = 0; i < 4; i++) {
            int quadrant = (i + rotation) & 3;
            x = (gx + 0.24f + (quadrant & 1) * 0.52f + (random(gx, gz, 10 + i * 2) - 0.5f) * 0.16f) * portalSpacing;
            z = (gz + 0.24f + (quadrant >> 1) * 0.52f + (random(gx, gz, 11 + i * 2) - 0.5f) * 0.16f) * portalSpacing;
            Portal candidate = probePortal(gx, gz, x, z, probe, query, true);
            if (candidate.valid) return candidate;
        }
        return NO_PORTAL;
    }

    private Portal probePortal(int gx, int gz, float x, float z, Cell probe, Query query, boolean alternate) {
        float dx = surfaceY(probe, query, x + 24, z) - surfaceY(probe, query, x - 24, z);
        float dz = surfaceY(probe, query, x, z + 24) - surfaceY(probe, query, x, z - 24);
        float length = (float) Math.hypot(dx, dz);
        if (length < 4) return NO_PORTAL;
        dx /= length;
        dz /= length;
        x -= dx * 32;
        z -= dz * 32;
        float entryY = surfaceY(probe, query, x, z);
        boolean landmarks = preset.caves().entranceVersion >= 1;
        if (landmarks) {
            float waterY = probe.riverWaterLevel > 0 ? probe.riverWaterLevel * levels.terrainScaleFactor : levels.waterY;
            if (entryY < waterY + 6 || query.waterDistance < 16 || probe.terrain.isRiver() || probe.terrain.isLake()
                    || probe.terrain.isDeepOcean() || probe.terrain.isShallowOcean()) return NO_PORTAL;
        } else if (entryY < levels.waterY + 10 || query.waterDistance < 24 || probe.riverWaterLevel > 0) return NO_PORTAL;
        if (surfaceY(probe, query, x + dx * 64, z + dz * 64) < entryY + 6) return NO_PORTAL;
        float tunnelLength = alternate ? 76 + random(gx, gz, 3) * 36 : (landmarks ? 96 : 120) + random(gx, gz, 3) * 60;
        float endX = x + dx * tunnelLength, endZ = z + dz * tunnelLength;
        float roomY = entryY - 4 - tunnelLength * 0.18f;
        if (surfaceY(probe, query, endX, endZ) - roomY < (landmarks ? 28 : 32)) return NO_PORTAL;
        for (float distance = 16; distance < tunnelLength; distance += 16) {
            float cover = surfaceY(probe, query, x + dx * distance, z + dz * distance)
                    - (entryY - 2 - distance * 0.18f);
            if (cover < Math.min(24, 4 + distance * 0.18f)) return NO_PORTAL;
        }
        float approachY = entryY - 2;
        if (landmarks) {
            approachY = surfaceY(probe, query, x - dx * 18, z - dz * 18);
            if (probe.terrain.isRiver() || probe.terrain.isLake()
                    || Math.abs(approachY - (entryY - 0.7f)) > 5) return NO_PORTAL;
        }
        if (preset.caves().entranceVersion >= 2) {
            for (int t = -18; t <= 12; t += 6) {
                for (int side = -3; side <= 3; side += 3) {
                    float surface = surfaceY(probe, query, x + dx * t - dz * side, z + dz * t + dx * side);
                    float head = Math.max(levels.waterY, probe.riverWaterLevel * levels.terrainScaleFactor);
                    if (surface < head + 2 || query.waterDistance < 8) return NO_PORTAL;
                }
            }
        }
        float carbonate = smooth((geology.compute(x, z, 0) - 0.25f) / 0.5f);
        float radius = 3.5f + carbonate * 1.5f;
        CaveGallery gallery = null;
        if (preset.caves().entranceVersion >= 3) {
            float size = (alternate ? 0.60f : 1) * random(gx, gz, 25);
            float bend = (random(gx, gz, 26) - 0.5f) * 24;
            var main = new CaveGallery.Leg(x, entryY + 1, z, dx, dz, tunnelLength, roomY - 0.5f,
                    radius, size, bend, approachY);
            if (!safeGallery(main, probe, query)) return NO_PORTAL;
            CaveGallery.Leg outlet = null;
            for (int i = 0; i < 6 && outlet == null; i++) {
                float across = (i % 2 == (bend < 0 ? 1 : 0) ? -1 : 1)
                        * (42 + i / 2 * 19 + 10 * random(gx, gz, 28));
                float bx = x - dz * across, bz = z + dx * across;
                float by = surfaceY(probe, query, bx, bz);
                if (Math.abs(by - entryY) > 10 || by <= levels.waterY + 6 || query.waterDistance < 18) continue;
                float l = (float) Math.hypot(endX - bx, endZ - bz), vx = (endX - bx) / l, vz = (endZ - bz) / l;
                float approach = surfaceY(probe, query, bx - vx * 18, bz - vz * 18);
                if (Math.abs(approach - by + 0.7f) > 4 || query.waterDistance < 10) continue;
                var leg = new CaveGallery.Leg(bx, by + 1, bz, vx, vz, l, main.endFloor(),
                        3.5f, size * 0.52f, -bend * 0.6f, approach);
                if (safeGallery(leg, probe, query)) outlet = leg;
            }
            CaveGallery.DeepSystem deep = null;
            if (preset.caves().entranceVersion >= 5) {
                boolean onIsland = island != null && island.weight(endX, endZ) > 0.5f;
                float anchorX = onIsland ? island.centerX() : endX + dx * 28;
                float anchorZ = onIsland ? island.centerZ() : endZ + dz * 28;
                float prefRadius = onIsland ? Math.clamp(34 * island.homeScale(), 30, 42) : 34 + 10 * random(gx, gz, 29);
                int deepSeed = seed ^ gx * 73428767 ^ gz * 912931 ^ 0x51A7;
                boolean volc = probe.terrain.isVolcano() || (onIsland && island.homeKind() == dev.richasy.terravista.terrain.landscape.IslandRelief.Kind.RIFT_SHIELD);
                deep = CaveGallery.DeepSystem.create(main, anchorX, anchorZ, prefRadius, deepSeed,
                        -preset.world().properties.worldDepth, preset.caves().entranceVersion, carbonate, volc);
            }
            gallery = new CaveGallery(main, outlet, deep);
        }
        return new Portal(true, x, z, dx, dz, entryY - 2, tunnelLength,
                radius, endX, endZ, roomY, alternate ? 9 : 12 + carbonate * 10, approachY, alternate, gallery);
    }

    private boolean safeGallery(CaveGallery.Leg leg, Cell probe, Query q) {
        // Walk every 1-block step of the entrance approach and mouth to reject sheer terrace steps
        // (badlands/plateau risers, tableland escarpments, gorge walls) that break step-walkable aprons.
        float prevApron = Float.NaN;
        for (int t = -18; t <= 14; t++) {
            float surface = surfaceY(probe, q, leg.xAt(t), leg.zAt(t));
            float head = Math.max(levels.waterY, probe.riverWaterLevel * levels.terrainScaleFactor);
            if (surface < head + 2 || q.waterDistance < 8) return false;
            String terrainName = probe.terrain.getName();
            if (terrainName.contains("badlands") || terrainName.contains("plateau")) return false;
            if (q.tableland.cliffStrength > 0.08f || q.coastalCliff > 0.08f
                    || q.gorgeWall > 0.12f || q.valleyTerrace > 0.12f) return false;
            if (!Float.isNaN(prevApron) && Math.abs(surface - prevApron) > 1.15f) return false;
            prevApron = surface;
        }
        for (int t = -18; t <= leg.length() + 6; t += 6) {
            for (int side : SIDES) {
                float across = side * (t < 12 ? 3 : leg.width(t));
                float surface = surfaceY(probe, q, leg.xAt(t) - leg.dz() * across, leg.zAt(t) + leg.dx() * across);
                if (surface < Math.max(levels.waterY, probe.riverWaterLevel * levels.terrainScaleFactor) + 2
                        || q.waterDistance < 8 || t >= 12 && surface - leg.floor(t) < 5 + Math.min(12, (t - 10) * 0.42f))
                    return false;
            }
        }
        return true;
    }

    private static final int[] SIDES = {-1, 0, 1};

    private float surfaceY(Cell cell, Query query, float x, float z) {
        sampleSurface(cell, x, z, query, true);
        return cell.height * levels.terrainScaleFactor;
    }

    private void preparePortals(Query query, float x, float z, boolean drySurface) {
        query.tubeDistance = query.roomDistance = 16;
        query.tubeY = query.roomY = query.mouthWeight = 0;
        query.passage = query.join = null;
        query.deepPassage = null;
        query.deepCaveBias = 0;
        if (homeMine != null && homeMine.added() && homeMine.nearGallery(x, z)) {
            if (drySurface) sampleLeg(query, homeMine.gallery().main(), x, z);
            if (homeMine.gallery().deep() != null) sampleDeep(query, homeMine.gallery().deep(), x, z);
        }
        if (query.islandWeight == 1 && island != null && island.seaCave() != null && preset.caves().entranceVersion >= 5) {
            var grotto = island.seaCave().section(x, z);
            if (grotto != null) query.deepPassage = CaveGallery.DeepSection.merge(query.deepPassage, grotto);
        }
        if (query.islandWeight == 1 && island != null && island.seaArch() != null && preset.caves().entranceVersion >= 6) {
            var arch = island.seaArch().section(x, z);
            if (arch != null) query.deepPassage = CaveGallery.DeepSection.merge(query.deepPassage, arch);
        }
        if (query.wonder.cavity != null) {
            query.deepPassage = CaveGallery.DeepSection.merge(query.deepPassage, query.wonder.cavity);
        }
        if (drySurface && query.islandWeight == 1 && island.hollow() != null && preset.caves().entranceVersion >= 4) {
            var leg=island.hollow().gallery();
            var section=leg.section(x,z);
            if(section!=null) {
                // Erosion rounds the pit wall. Tying this lateral opening to that steep
                // surface delta would turn its walkable floor into a flight of vertical drops.
                sampleLeg(query,leg,x,z,new CaveGallery.Section(section.floor(),section.ceiling(),0,section.roof(),section.spine()));
            }
        }
        int gx = (int) Math.floor(x / portalSpacing), gz = (int) Math.floor(z / portalSpacing);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                Portal portal = portals.get(PosUtil.pack(gx + dx, gz + dz));
                if (!portal.valid) continue;
                if (portal.gallery != null) {
                    if (drySurface) {
                        sampleLeg(query, portal.gallery.main(), x, z);
                        if (portal.gallery.outlet() != null) sampleLeg(query, portal.gallery.outlet(), x, z);
                    }
                    if (portal.gallery.deep() != null) sampleDeep(query, portal.gallery.deep(), x, z);
                    continue;
                }
                if (!drySurface) continue;
                boolean landmarks = preset.caves().entranceVersion >= 1;
                float t = Math.clamp((x - portal.x) * portal.dx + (z - portal.z) * portal.dz, landmarks ? -10 : 0, portal.length);
                float px = portal.x + portal.dx * t, pz = portal.z + portal.dz * t;
                float distance = ((x - px) * (x - px) + (z - pz) * (z - pz)) / (portal.radius * portal.radius);
                if (distance < query.tubeDistance) {
                    query.tubeDistance = distance;
                    query.mouthWeight = 1 - smooth(t / 24);
                    query.tubeY = portal.y - t * (landmarks && t < 0 ? 0.08f : 0.18f)
                            + (landmarks ? 3 * query.mouthWeight : 0);
                }
                float room = ((x - portal.endX) * (x - portal.endX) + (z - portal.endZ) * (z - portal.endZ))
                        / (portal.roomRadius * portal.roomRadius);
                if (room < query.roomDistance) {
                    query.roomDistance = room;
                    query.roomY = portal.roomY;
                }
            }
        }
    }

    public long generatedBasins() { return basins.builds(); }
    public int cachedBasins() { return basins.size(); }

    private static void sampleLeg(Query q, CaveGallery.Leg leg, float x, float z) {
        var section = leg.section(x, z);
        if (section == null) return;
        sampleLeg(q,leg,x,z,section);
    }

    private static void sampleLeg(Query q,CaveGallery.Leg leg,float x,float z,CaveGallery.Section section) {
        if (q.passage == null) q.passage = section;
        else if (q.join == null || section.spine() && !q.join.spine()) q.join = section;
        float t = (x - leg.x()) * leg.dx() + (z - leg.z()) * leg.dz();
        float side = -(x - leg.x()) * leg.dz() + (z - leg.z()) * leg.dx() - leg.offset(t);
        float d = side / leg.width(t);
        if (d * d < q.tubeDistance) {
            q.tubeDistance = d * d;
            q.tubeY = (section.floor() + section.ceiling()) * 0.5f;
            q.mouthWeight = section.lip();
        }
        if (t / leg.length() > 0.78f && d * d < q.roomDistance) {
            q.roomDistance = d * d;
            q.roomY = (section.floor() + section.ceiling()) * 0.5f;
        }
    }

    private static void sampleDeep(Query q, CaveGallery.DeepSystem deep, float x, float z) {
        if (!deep.containsBounds(x, z)) return;
        var section = deep.section(x, z);
        if (section != null) q.deepPassage = CaveGallery.DeepSection.merge(q.deepPassage, section);
        float bias = deep.deepBias(x, z);
        if (bias > q.deepCaveBias) q.deepCaveBias = bias;
    }

    public boolean crossesDeepWalk(int x, int y, int z, int radius, int down, int up) {
        if (preset.caves().entranceVersion < 5) return false;
        if (homeMine != null && homeMine.gallery().deep() != null
                && homeMine.gallery().deep().crossesWalk(x, y, z, radius, down, up)) return true;
        int gx = Math.floorDiv(x, portalSpacing), gz = Math.floorDiv(z, portalSpacing);
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
            var g = portals.get(PosUtil.pack(gx + dx, gz + dz)).gallery;
            if (g != null && g.deep() != null && g.deep().crossesWalk(x, y, z, radius, down, up)) return true;
        }
        return false;
    }

    public CaveGallery galleryAt(CaveMouth mouth) {
        if(homeMine!=null && homeMine.added() && mouth.x()==homeMine.mouth().x() && mouth.z()==homeMine.mouth().z()) return homeMine.gallery();
        return ordinaryGalleryAt(mouth);
    }

    private CaveGallery ordinaryGalleryAt(CaveMouth mouth) {
        int gx = (int) Math.floor(mouth.x() / portalSpacing), gz = (int) Math.floor(mouth.z() / portalSpacing);
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
            var g = portals.get(PosUtil.pack(gx + dx, gz + dz)).gallery;
            if (g != null && (g.main().x() == mouth.x() && g.main().z() == mouth.z()
                    || g.outlet() != null && g.outlet().x() == mouth.x() && g.outlet().z() == mouth.z())) return g;
        }
        return null;
    }

    public java.util.List<CaveMouth> mouthsNear(int x, int z, int range) {
        if (preset.caves().entranceVersion < 1) return java.util.List.of();
        var result=ordinaryMouthsNear(x,z,range);
        if(homeMine!=null && homeMine.added() && Math.abs(homeMine.mouth().x()-x)<=range+14 && Math.abs(homeMine.mouth().z()-z)<=range+14)
            result.add(homeMine.mouth());
        return java.util.List.copyOf(result);
    }

    private java.util.ArrayList<CaveMouth> ordinaryMouthsNear(int x,int z,int range) {
        var result = new java.util.ArrayList<CaveMouth>();
        int margin = preset.caves().entranceVersion >= 3 ? 112 : 14;
        for (int gz = Math.floorDiv(z - range - margin, portalSpacing); gz <= Math.floorDiv(z + range + margin, portalSpacing); gz++) {
            for (int gx = Math.floorDiv(x - range - margin, portalSpacing); gx <= Math.floorDiv(x + range + margin, portalSpacing); gx++) {
                var portal = portals.get(PosUtil.pack(gx, gz));
                if (!portal.valid) continue;
                int materialSeed = Float.floatToIntBits(random(gx, gz, 5));
                var outlet = portal.gallery == null ? null : portal.gallery.outlet();
                if (outlet != null && Math.abs(outlet.x() - x) <= range + 14 && Math.abs(outlet.z() - z) <= range + 14)
                    result.add(new CaveMouth(outlet.x(), outlet.y(), outlet.z(), outlet.dx(), outlet.dz(), outlet.mouthWidth(),
                            false, materialSeed ^ 0x5ca7, outlet.approachY(), true));
                if (Math.abs(portal.x - x) > range + 14 || Math.abs(portal.z - z) > range + 14) continue;
                result.add(new CaveMouth(portal.x, portal.y + 3, portal.z, portal.dx, portal.dz, portal.radius,
                        !portal.alternate && random(gx, gz, 4) < 0.12f, materialSeed, portal.approachY,
                        preset.caves().entranceVersion >= 2));
            }
        }
        return result;
    }

    private float random(int x, int z, int salt) {
        int value = seed ^ x * 73428767 ^ z * 912931 ^ salt * 0x9e3779b9;
        value ^= value >>> 16;
        value *= 0x7feb352d;
        value ^= value >>> 15;
        value *= 0x846ca68b;
        return (value >>> 8 & 0xffffff) / (float) 0x1000000;
    }

    private static float smooth(float value) {
        float t = Math.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    private record Portal(boolean valid, float x, float z, float dx, float dz, float y, float length,
                          float radius, float endX, float endZ, float roomY, float roomRadius, float approachY, boolean alternate,
                          CaveGallery gallery) {
    }

    private static final class Query {
        float x = Float.NaN, z = Float.NaN;
        float u, v, fineHeight, carbonate, relief, waterDistance;
        float groundSlope, bankProcess, routingHeight;
        float islandWeight;
        Terrain beforeClimate;
        boolean waterFinished;
        boolean onMineDivide;
        boolean sandy;
        boolean volcanic;
        DrainageBasin basin;
        final DrainageBasin.Sample sample = new DrainageBasin.Sample();
        final MountainRelief.Face face = new MountainRelief.Face();
        final RiverReach.Section section = new RiverReach.Section();
        final TablelandRelief.Sample tableland = new TablelandRelief.Sample();
        final RiverReach.ValleySample valley = new RiverReach.ValleySample();
        final float[] reachCarve = new float[DrainageBasin.Sample.MAX_REACHES];
        final float[] reachGorge = new float[DrainageBasin.Sample.MAX_REACHES];
        final float[] reachTerrace = new float[DrainageBasin.Sample.MAX_REACHES];
        final float[] reachWater = new float[DrainageBasin.Sample.MAX_REACHES];
        final float[] reachOut = new float[DrainageBasin.Sample.MAX_REACHES];
        final float[] reachBankWidth = new float[DrainageBasin.Sample.MAX_REACHES];
        float coastalCliff, valleyTerrace, gorgeWall, continentality, rainShadow;
        float islandShore;
        float tubeDistance, tubeY, mouthWeight, roomDistance, roomY;
        CaveGallery.Section passage, join;
        CaveGallery.DeepSection deepPassage;
        float deepCaveBias;
        final GeologicalWonders.Sample wonder = new GeologicalWonders.Sample();
        float wonderGorgeDelta;
    }
}
