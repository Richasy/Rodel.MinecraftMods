package dev.richasy.terravista.upstream.data.worldgen.preset.settings;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.richasy.terravista.upstream.world.worldgen.noise.function.DistanceFunction;
import dev.richasy.terravista.terrain.landscape.SurvivalIsland.IslandSize;
import dev.richasy.terravista.terrain.landscape.SurvivalIsland.IslandLayout;

import java.util.Optional;

public class WorldSettings {
	public static final Codec<WorldSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Continent.CODEC.fieldOf("continent").forGetter((o) -> o.continent),
		ControlPoints.CODEC.fieldOf("controlPoints").forGetter((o) -> o.controlPoints),
		Properties.CODEC.fieldOf("properties").forGetter((o) -> o.properties)
	).apply(instance, WorldSettings::new));
	
    public Continent continent;
    public ControlPoints controlPoints;
    public Properties properties;
    
    public WorldSettings(Continent continent, ControlPoints controlPoints, Properties properties) {
        this.continent = continent;
        this.controlPoints = controlPoints;
        this.properties = properties;
    }
    
    public WorldSettings copy() {
    	return new WorldSettings(this.continent.copy(), this.controlPoints.copy(), this.properties.copy());
    }
    
    public static class Continent {
    	public static final Codec<Continent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
    		ContinentType.CODEC.fieldOf("continentType").forGetter((o) -> o.continentType),
    		DistanceFunction.CODEC.optionalFieldOf("continentShape", DistanceFunction.EUCLIDEAN).forGetter((o) -> o.continentShape),
    		Codec.INT.fieldOf("continentScale").forGetter((o) -> o.continentScale),
    		Codec.FLOAT.fieldOf("continentJitter").forGetter((o) -> o.continentJitter),
    		Codec.FLOAT.optionalFieldOf("continentSkipping", 0.25F).forGetter((o) -> o.continentSkipping),
    		Codec.FLOAT.optionalFieldOf("continentSizeVariance", 0.25F).forGetter((o) -> o.continentSizeVariance),
    		Codec.INT.optionalFieldOf("continentNoiseOctaves", 5).forGetter((o) -> o.continentNoiseOctaves),
    		Codec.FLOAT.optionalFieldOf("continentNoiseGain", 0.26F).forGetter((o) -> o.continentNoiseGain),
    		Codec.FLOAT.optionalFieldOf("continentNoiseLacunarity", 4.33F).forGetter((o) -> o.continentNoiseLacunarity)
    	).apply(instance, Continent::new));
    	
        public ContinentType continentType;
        public DistanceFunction continentShape;
        public int continentScale;
        public float continentJitter;
        public float continentSkipping;
        public float continentSizeVariance;
        public int continentNoiseOctaves;
        public float continentNoiseGain;
        public float continentNoiseLacunarity;
        
        public Continent(ContinentType continentType, DistanceFunction continentShape, int continentScale, float continentJitter, float continentSkipping, float continentSizeVariance, int continentNoiseOctaves, float continentNoiseGain, float continentNoiseLacunarity) {
            this.continentType = continentType;
            this.continentShape = continentShape;
            this.continentScale = continentScale;
            this.continentJitter = continentJitter;
            this.continentSkipping = continentSkipping;
            this.continentSizeVariance = continentSizeVariance;
            this.continentNoiseOctaves = continentNoiseOctaves;
            this.continentNoiseGain = continentNoiseGain;
            this.continentNoiseLacunarity = continentNoiseLacunarity;
        }
        
        public Continent copy() {
        	return new Continent(this.continentType, this.continentShape, this.continentScale, this.continentJitter, this.continentSkipping, this.continentSizeVariance, this.continentNoiseOctaves, this.continentNoiseGain, this.continentNoiseLacunarity);
        }
    }
    
    public static class ControlPoints {
    	public static final Codec<ControlPoints> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.optionalFieldOf("islandInland").xmap(opt -> opt.orElse(0.0F), Optional::of).forGetter((o) -> o.islandInland),
            Codec.FLOAT.optionalFieldOf("islandCoast").xmap(opt -> opt.orElse(0.074F), Optional::of).forGetter((o) -> o.islandCoast),
    		Codec.FLOAT.fieldOf("deepOcean").forGetter((o) -> o.deepOcean),
    		Codec.FLOAT.fieldOf("shallowOcean").forGetter((o) -> o.shallowOcean),
    		Codec.FLOAT.fieldOf("beach").forGetter((o) -> o.beach),
    		Codec.FLOAT.fieldOf("coast").forGetter((o) -> o.coast),
    		Codec.FLOAT.fieldOf("inland").forGetter((o) -> o.inland)
        ).apply(instance, ControlPoints::new));

    	public float islandInland;
    	public float islandCoast;
        public float deepOcean;
        public float shallowOcean;
        public float beach;
        public float coast;
        public float inland;
        
        public ControlPoints(float islandInland, float islandCoast, float deepOcean, float shallowOcean, float beach, float coast, float inland) {
        	this.islandInland = islandInland;
        	this.islandCoast = islandCoast;
            this.deepOcean = deepOcean;
            this.shallowOcean = shallowOcean;
            this.beach = beach;
            this.coast = coast;
            this.inland = inland;
        }
        
        public float coastMarker() {
        	return this.coast + (this.inland - this.coast) / 2.0F;
        }
        
        public ControlPoints copy() {
        	return new ControlPoints(this.islandInland, this.islandCoast, this.deepOcean, this.shallowOcean, this.beach, this.coast, this.inland);
        }
    }
    
    public static class Properties {
    	public static final int DEFAULT_OCEAN_DEPTH = 63;
        private static <E extends Enum<E>> Codec<E> choice(E[] values) {
            var keys=new java.util.HashMap<String,E>();
            for(var value:values) keys.put(value.name().toLowerCase(java.util.Locale.ROOT),value);
            return Codec.stringResolver(value->value.name().toLowerCase(java.util.Locale.ROOT),keys::get);
        }

    	public static final Codec<Properties> CODEC = RecordCodecBuilder.create(instance -> instance.group(
    		SpawnType.CODEC.fieldOf("spawnType").forGetter((o) -> o.spawnType),
    		Codec.INT.fieldOf("worldHeight").forGetter((o) -> o.worldHeight),
    		Codec.INT.optionalFieldOf("worldDepth", 64).forGetter((o) -> o.worldDepth),
    		Codec.INT.fieldOf("seaLevel").forGetter((o) -> o.seaLevel),
    		Codec.INT.optionalFieldOf("lavaLevel", -54).forGetter((o) -> o.lavaLevel),
    		Codec.INT.optionalFieldOf("oceanDepth", DEFAULT_OCEAN_DEPTH).forGetter((o) -> o.oceanDepth),
            Codec.INT.optionalFieldOf("spawnX", 0).forGetter((o) -> o.spawnX),
            Codec.INT.optionalFieldOf("spawnZ", 0).forGetter((o) -> o.spawnZ),
            Codec.BOOL.optionalFieldOf("startingIsland", false).forGetter(o -> o.startingIsland),
            Codec.intRange(0,1).optionalFieldOf("islandEcologyVersion", 0).forGetter(o -> o.islandEcologyVersion),
            choice(IslandSize.values()).optionalFieldOf("startingIslandSize", IslandSize.MEDIUM).forGetter(o -> o.startingIslandSize),
            choice(IslandLayout.values()).optionalFieldOf("islandLayout", IslandLayout.SINGLE).forGetter(o -> o.islandLayout),
            Codec.intRange(0,6).optionalFieldOf("islandLandformVersion",0).forGetter(o -> o.islandLandformVersion),
            Codec.intRange(0,1).optionalFieldOf("livingRegionVersion",0).forGetter(o -> o.livingRegionVersion)
    	).apply(instance, Properties::new));

        public SpawnType spawnType;
        public int worldHeight;
        public int worldDepth;
        public int seaLevel;
        public int lavaLevel;
        public int oceanDepth;
        public int spawnX;
        public int spawnZ;
        public boolean startingIsland;
        public int islandEcologyVersion;
        public IslandSize startingIslandSize;
        public IslandLayout islandLayout;
        public int islandLandformVersion;
        public int livingRegionVersion;

        public Properties(SpawnType spawnType, int worldHeight, int worldDepth, int seaLevel, int lavaLevel, int oceanDepth, int spawnX, int spawnZ) {
            this(spawnType, worldHeight, worldDepth, seaLevel, lavaLevel, oceanDepth, spawnX, spawnZ, false);
        }

        public Properties(SpawnType spawnType, int worldHeight, int worldDepth, int seaLevel, int lavaLevel, int oceanDepth, int spawnX, int spawnZ, boolean startingIsland) {
            this(spawnType,worldHeight,worldDepth,seaLevel,lavaLevel,oceanDepth,spawnX,spawnZ,startingIsland,0,IslandSize.MEDIUM,IslandLayout.SINGLE);
        }

        public Properties(SpawnType spawnType, int worldHeight, int worldDepth, int seaLevel, int lavaLevel, int oceanDepth,
                          int spawnX, int spawnZ, boolean startingIsland, int islandEcologyVersion,
                          IslandSize startingIslandSize, IslandLayout islandLayout) {
            this(spawnType,worldHeight,worldDepth,seaLevel,lavaLevel,oceanDepth,spawnX,spawnZ,startingIsland,islandEcologyVersion,
                    startingIslandSize,islandLayout,0);
        }

        public Properties(SpawnType spawnType,int worldHeight,int worldDepth,int seaLevel,int lavaLevel,int oceanDepth,
                          int spawnX,int spawnZ,boolean startingIsland,int islandEcologyVersion,IslandSize startingIslandSize,
                          IslandLayout islandLayout,int islandLandformVersion) {
            this(spawnType,worldHeight,worldDepth,seaLevel,lavaLevel,oceanDepth,spawnX,spawnZ,startingIsland,islandEcologyVersion,
                    startingIslandSize,islandLayout,islandLandformVersion,0);
        }

        private Properties(SpawnType spawnType,int worldHeight,int worldDepth,int seaLevel,int lavaLevel,int oceanDepth,
                          int spawnX,int spawnZ,boolean startingIsland,int islandEcologyVersion,IslandSize startingIslandSize,
                          IslandLayout islandLayout,int islandLandformVersion,int livingRegionVersion) {
        	this.spawnType = spawnType;
        	this.worldHeight = worldHeight;
        	this.worldDepth = worldDepth;
        	this.seaLevel = seaLevel;
        	this.lavaLevel = lavaLevel;
        	this.oceanDepth = Math.max(10, oceanDepth);
            this.spawnX = spawnX;
            this.spawnZ = spawnZ;
            this.startingIsland = startingIsland;
            this.islandEcologyVersion = islandEcologyVersion;
            this.startingIslandSize = startingIslandSize;
            this.islandLayout = islandLayout;
            this.islandLandformVersion = islandLandformVersion;
            this.livingRegionVersion = livingRegionVersion;
        }

        public Properties copy() {
        	return new Properties(this.spawnType, this.worldHeight, this.worldDepth, this.seaLevel, this.lavaLevel, this.oceanDepth, this.spawnX, this.spawnZ, this.startingIsland, this.islandEcologyVersion, this.startingIslandSize, this.islandLayout, this.islandLandformVersion, this.livingRegionVersion);
        }
        
        @Deprecated
        public int terrainScaler() {
        	return Math.min(this.worldHeight, 256);
        }
    }
}
