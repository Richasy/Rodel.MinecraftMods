package dev.richasy.terravista.terrain.landscape;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Local island watersheds. The surrounding continent's drainage map never samples this override. */
public final class SurvivalIsland {
    public enum IslandSize {
        SMALL(0.68f), MEDIUM(1), LARGE(1.55f);
        public final float scale;
        IslandSize(float scale) { this.scale=scale; }
        public float scale(int landformVersion) { return landformVersion >= 3 ? 1.45f * scale : scale; }
    }
    public enum IslandLayout { SINGLE, ARCHIPELAGO }
    public record Center(int x, int z) {}
    public static final int OUTER_LIMIT = 960;
    private static final String CHERRY = "minecraft:cherry_grove", POPLAR = "minecraft:dappled_forest";
    private final long seed;
    private final int x, z, sea;
    private final float major, minor, c, s, p, q, ridge, flank, basinU, basinV, upland, depth;
    private final DrainageBasin drainage;
    private final GrovePatch grove;
    private final float scale;
    private final Axes axes;
    private final List<SurvivalIsland> companions;
    private final List<Center> centers;
    private final HomeIslandMine.Rib mineRib;
    private final boolean streams, ponds;
    private final IslandRelief relief;
    private final IslandHollow hollow;
    private final IslandSeaCave seaCave;
    private final IslandSeaArch seaArch;

    private record GrovePatch(SurvivalIsland host,String biome,int x,int z,float ux,float uz,float length,float width) {
        boolean contains(int wx,int wz) {
            float dx=wx-x,dz=wz-z,along=(dx*ux+dz*uz)/length,across=(-dx*uz+dz*ux)/width;
            return along*along+across*across<1+0.20f*host.noise(wx,wz,29);
        }
    }

    private record Axes(float major,float minor,float c,float s) {
        static Axes draw(SplittableRandom r,float scale) {
            float a=(float)r.nextDouble(154,205)*scale, b=(float)r.nextDouble(90,139)*scale;
            double angle=r.nextDouble(2*Math.PI);
            return new Axes(a,b,(float)Math.cos(angle),(float)Math.sin(angle));
        }
        // Upper support of the perturbed coastline in this direction, including six blocks of shore noise.
        float reach(float nx,float nz) {
            return (1.281f+6.01f/minor)*(float)Math.hypot(major*(nx*c+nz*s),minor*(-nx*s+nz*c));
        }
    }

    @FunctionalInterface public interface Bed { float height(int x, int z); }

    public static SurvivalIsland select(long seed, int sea, float reliefLimit, float depthLimit,
                                        boolean streams, boolean ponds, Bed original) {
        return select(seed,sea,reliefLimit,depthLimit,streams,ponds,IslandSize.MEDIUM,IslandLayout.SINGLE,0,original);
    }

    public static SurvivalIsland select(long seed, int sea, float reliefLimit, float depthLimit,
                                        boolean streams, boolean ponds, IslandSize size, IslandLayout layout, int ecologyVersion, Bed original) {
        return select(seed,sea,reliefLimit,depthLimit,streams,ponds,size,layout,ecologyVersion,0,original);
    }

    public static SurvivalIsland select(long seed,int sea,float reliefLimit,float depthLimit,boolean streams,boolean ponds,
                                       IslandSize size,IslandLayout layout,int ecologyVersion,int landformVersion,Bed original) {
        var r = new SplittableRandom(seed ^ 0x784DCCA91853L);
        float best = -Float.MAX_VALUE;
        int bx = 0, bz = 0;
        for (int i = 0; i < 80; i++) {
            double a = i * 2.39996323 + r.nextDouble(-0.2,0.2), radius = i == 0 ? 0 : 490 * Math.sqrt(i);
            int cx = 16 * (int)Math.round(Math.cos(a) * radius / 16);
            int cz = 16 * (int)Math.round(Math.sin(a) * radius / 16);
            float minimum = 64, sum = 0;
            for (int j = 0; j < 17; j++) {
                double angle = (j%8)*Math.PI/4 + (j>=8 ? 0.28 : 0);
                int d = j==16 ? 0 : j>=8 ? 650 : 330;
                float below = Math.clamp(sea-original.height(cx+(int)(d*Math.cos(angle)),cz+(int)(d*Math.sin(angle))), -64, 32);
                minimum=Math.min(minimum,below); sum+=below;
            }
            float score = minimum*1.6f + sum/17 - (float)radius*0.004f;
            if (score>best) { best=score; bx=cx; bz=cz; }
        }
        return new SurvivalIsland(seed,bx,bz,sea,reliefLimit,depthLimit,streams,ponds,size.scale(landformVersion),layout,ecologyVersion!=0,
                landformVersion==0 ? null : new IslandRelief(seed,null,landformVersion));
    }

    private SurvivalIsland(long seed,int x,int z,int sea,float reliefLimit,float depthLimit,boolean streams,boolean ponds,
                           float scale, IslandLayout layout,boolean regionalGroves,IslandRelief relief) {
        this.seed=seed; this.x=x; this.z=z; this.sea=sea;
        this.relief=relief;
        this.mineRib=null; this.streams=streams; this.ponds=ponds;
        this.scale=scale;
        var r=new SplittableRandom(seed ^ 0x719A613E8CL);
        axes=Axes.draw(r,scale);
        major=axes.major;minor=axes.minor;c=axes.c;s=axes.s;
        p=(float)r.nextDouble(2*Math.PI); q=(float)r.nextDouble(2*Math.PI);
        ridge=(float)r.nextDouble(-0.42,0.42); flank=(float)r.nextDouble(0.19,0.46);
        basinU=(float)r.nextDouble(-0.38,0.28); basinV=(float)r.nextDouble(-0.49,-0.23);
        float amplitude=(float)r.nextDouble(32,64);
        if (relief!=null && relief.version>=4) {
            // Size sets coastline extent. Keep the approved medium ridge profile at every size,
            // but give shield volcanoes broad flanks and sea cliffs a lower inland plateau.
            amplitude=switch (relief.kind()) {
                case FOLDED_RIDGE -> amplitude*(float)Math.sqrt(IslandSize.MEDIUM.scale(3))*1.32f;
                case RIFT_SHIELD -> amplitude*0.65f;
                case SEA_CLIFF -> amplitude*0.72f;
                default -> amplitude;
            };
        } else amplitude=amplitude*(float)Math.sqrt(scale)*(scenic() ? 1.32f : 1);
        upland=Math.min(reliefLimit,amplitude); depth=Math.min(depthLimit,(float)r.nextDouble(24,38));
        drainage=buildDrainage();
        hollow=scenic() ? IslandHollow.find(this,sea,seed) : null;
        seaCave=relief!=null && relief.version>=5 ? IslandSeaCave.find(this,sea,seed) : null;
        seaArch=relief!=null && relief.version>=6 ? IslandSeaArch.find(this,sea,seed) : null;
        companions=layout==IslandLayout.ARCHIPELAGO ? neighbors(reliefLimit,depthLimit,streams,ponds) : List.of();
        var points=new ArrayList<Center>(); points.add(new Center(x,z));
        for(var neighbor:companions) points.add(new Center(neighbor.x,neighbor.z));
        centers=List.copyOf(points);
        grove=regionalGroves ? chooseGrove() : null;
    }

    private DrainageBasin buildDrainage() {
        int step=Math.max(4,Math.round(8*(float)Math.sqrt(scale))), half=(int)Math.ceil(288*scale/step), size=half*2+1;
        float[] h=new float[size*size], rainfall=new float[h.length];
        boolean[] land=new boolean[h.length];
        for (int j=0;j<size;j++) for(int i=0;i<size;i++) {
            var g=uncollapsedGround(x+(i-half)*step,z+(j-half)*step);
            int index=j*size+i;h[index]=g.height;land[index]=h[index]>sea+0.25f;
            float infiltration=mineRib==null ? 0 : mineRib.mask(x+(i-half)*step,z+(j-half)*step);
            rainfall[index]=(0.85f+0.38f*g.exposure)*(1-infiltration);
        }
        return new DrainageBasin(size,step,x-half*step,z-half*step,sea,h,land,rainfall,
                new DrainageBasin.Parameters(streams?1:0,1.3f,2.4f,ponds?1:0,64,4300,0,1,(int)(seed ^ seed>>>32)),
                (wx,wz,coarse)->uncollapsedGround(wx,wz).height);
    }

    /** Constructive last resort, entirely inside even the smallest home ellipse. Keep every satellite unchanged. */
    public SurvivalIsland withMineRib() {
        float sign=(seed&1)==0 ? 1 : -1;
        float wx=Math.round(x-14*c*sign),wz=Math.round(z-14*s*sign);
        boolean low=homeKind()==IslandRelief.Kind.SAND_KEY;
        var rib=new HomeIslandMine.Rib(wx,wz,c*sign,s*sign,Math.max(sea+(low?7:10),localGround(wx,wz).height),
                low,(int)(seed^seed>>>32^0x72173));
        return new SurvivalIsland(this,rib);
    }

    private SurvivalIsland(SurvivalIsland from,HomeIslandMine.Rib rib) {
        seed=from.seed;x=from.x;z=from.z;sea=from.sea;scale=from.scale;axes=from.axes;
        major=from.major;minor=from.minor;c=from.c;s=from.s;p=from.p;q=from.q;
        ridge=from.ridge;flank=from.flank;basinU=from.basinU;basinV=from.basinV;upland=from.upland;depth=from.depth;
        streams=from.streams;ponds=from.ponds;companions=from.companions;centers=from.centers;mineRib=rib;
        relief=from.relief;
        drainage=buildDrainage();
        hollow=scenic() ? IslandHollow.find(this,sea,seed) : null;
        seaCave=relief!=null && relief.version>=5 ? IslandSeaCave.find(this,sea,seed) : null;
        seaArch=relief!=null && relief.version>=6 ? IslandSeaArch.find(this,sea,seed) : null;
        var old=from.grove;
        grove=old!=null && old.host==from ? new GrovePatch(this,old.biome,old.x,old.z,old.ux,old.uz,old.length,old.width) : old;
    }
    public HomeIslandMine.Rib mineRib(){return mineRib;}
    public IslandSeaCave seaCave(){return seaCave;}
    public IslandSeaArch seaArch(){return seaArch;}

    private List<SurvivalIsland> neighbors(float reliefLimit,float depthLimit,boolean streams,boolean ponds) {
        var ring=new SplittableRandom(seed ^ 0x5C10B7EF8492L);
        int count=2+ring.nextInt(3);
        double rotation=ring.nextDouble(2*Math.PI);
        var result=new ArrayList<SurvivalIsland>(count);
        IslandRelief.Kind[] palette = {
                IslandRelief.Kind.SAND_KEY, IslandRelief.Kind.SEA_CLIFF,
                IslandRelief.Kind.RIFT_SHIELD, IslandRelief.Kind.FOLDED_RIDGE
        };
        int startKind = relief != null && relief.version >= 5 ? ring.nextInt(palette.length) : 0;
        if (relief != null && relief.version >= 5 && palette[startKind] == relief.kind()) {
            startKind = (startKind + 1) % palette.length;
        }
        for(int ordinal=0;ordinal<count;ordinal++) {
            long otherSeed=ring.nextLong();
            float otherScale=scale*(float)ring.nextDouble(0.46,0.82);
            var otherAxes=Axes.draw(new SplittableRandom(otherSeed ^ 0x719A613E8CL),otherScale);
            double dir=rotation+(ordinal+ring.nextDouble(-0.2,0.2))*2*Math.PI/count;
            float nx=(float)Math.cos(dir),nz=(float)Math.sin(dir);
            float distance=axes.reach(nx,nz)+otherAxes.reach(nx,nz)+(float)ring.nextDouble(58,103);
            int bx,bz;
            while(true) {
                bx=x+Math.round(nx*distance); bz=z+Math.round(nz*distance);
                boolean clear=true;
                for(var placed:result) {
                    float d=(float)Math.hypot(bx-placed.x,bz-placed.z);
                    float ux=(bx-placed.x)/d,uz=(bz-placed.z)/d;
                    if(d<placed.axes.reach(ux,uz)+otherAxes.reach(ux,uz)+56){clear=false;break;}
                }
                if(clear) break;
                distance+=24;
            }
            IslandRelief satRelief;
            if (relief == null) {
                satRelief = null;
            } else if (relief.version >= 5) {
                // Contrasting coastal personalities across the archipelago make boating between islands rewarding.
                IslandRelief.Kind preferred = palette[(startKind + ordinal) % palette.length];
                satRelief = new IslandRelief(otherSeed, relief.kind(), relief.version, preferred);
            } else {
                satRelief = new IslandRelief(otherSeed, relief.kind(), Math.min(2, relief.version));
            }
            result.add(new SurvivalIsland(otherSeed,bx,bz,sea,reliefLimit,depthLimit,streams,ponds,otherScale,IslandLayout.SINGLE,false,satRelief));
        }
        return List.copyOf(result);
    }

    public int centerX(){return x;}
    public int centerZ(){return z;}
    public DrainageBasin drainage(){return drainage;}
    public List<Center> centers(){return centers;}
    public float homeScale(){return scale;}
    public boolean scenic(){return relief!=null && relief.version>=3;}
    public boolean prefersHighEntrance(){return scenic() && (relief.version==3 || homeKind()==IslandRelief.Kind.FOLDED_RIDGE);}
    public IslandHollow hollow(){return hollow;}
    public IslandRelief.Kind homeKind(){return relief==null ? IslandRelief.Kind.LEGACY : relief.kind();}
    public Ground homeGround(float wx,float wz){return localGround(wx,wz);}

    private SurvivalIsland landOwner(float wx,float wz) {
        for(var part:companions) {
            float dx=wx-part.x,dz=wz-part.z,u=(dx*part.c+dz*part.s)/part.major,v=(-dx*part.s+dz*part.c)/part.minor;
            float bound=1.281f+6.01f/part.minor;
            if(u*u+v*v<=bound*bound) return part;
        }
        return this;
    }
    public DrainageBasin drainageAt(float wx,float wz){return landOwner(wx,wz).drainage;}

    public float weight(float wx,float wz) {
        float w=localWeight(wx,wz);
        for(var part:companions) {
            if(w==1) return w;
            w=Math.max(w,part.localWeight(wx,wz));
        }
        return w;
    }

    private float localWeight(float wx,float wz) {
        float envelope=Math.max(0.55f,scale);
        float dx=(wx-x)/envelope,dz=(wz-z)/envelope;
        if (Math.abs(dx)>=OUTER_LIMIT || Math.abs(dz)>=OUTER_LIMIT) return 0;
        float r=(float)Math.hypot(dx,dz);
        if (r<530) return 1;
        return 1-smooth((r-575+52*noise(wx,wz,180))/310);
    }

    public record Ground(float height,float shore,float exposure,float u,float v,IslandRelief.Kind kind,IslandRelief.Skin skin) {
        public Ground(float h,float shore,float exposure,float u,float v){this(h,shore,exposure,u,v,IslandRelief.Kind.LEGACY,IslandRelief.Skin.ORDINARY);}
    }

    public Ground ground(float wx,float wz) {
        var best=localGround(wx,wz);
        for(var part:companions) {
            if(best.height>sea) return best;
            var candidate=part.localGround(wx,wz);
            if(candidate.height>best.height) best=candidate;
        }
        return best;
    }

    private Ground localGround(float wx,float wz) {
        var ground = uncollapsedGround(wx,wz);
        return hollow == null ? ground : hollow.collapse(wx,wz,ground);
    }

    Ground uncollapsedGround(float wx,float wz) {
        float dx=wx-x,dz=wz-z,u=(dx*c+dz*s)/major,v=(-dx*s+dz*c)/minor;
        if(relief!=null) {
            var g=relief.sample(u,v,wx,wz,minor,sea,upland,depth);
            if(mineRib==null || g.shore<=5 || mineRib.mask(wx,wz)==0) return g;
            return new Ground(mineRib.height(wx,wz,g.height),g.shore,g.exposure,u,v,g.kind,IslandRelief.Skin.ORDINARY);
        }
        float r=(float)Math.hypot(u,v), a=(float)Math.atan2(v,u);
        float edge=1+0.11f*sin(2*a+p)+0.115f*sin(3*a+q)+0.055f*sin(5*a+p-q);
        float shore=(edge-r)*minor+4.5f*noise(wx,wz,34)+1.5f*noise(wx,wz,11);
        float exposure=smooth((v+0.20f+0.22f*sin(u*3+q))/0.78f);
        if(shore<0) {
            float shelf=1-(float)Math.exp(shore*(0.012f+0.029f*exposure));
            return new Ground(sea-shelf*(depth+2.8f*noise(wx,wz,59)),shore,exposure,u,v);
        }
        float inland=smooth(shore/29), toes=1-(float)Math.exp(-shore*(0.024f+exposure*0.075f));
        float summit=bell((u-ridge)/0.70f,(v-flank-0.18f*sin(3*u+p))/0.36f);
        float spur=bell((u+0.57f)/0.46f,(v-0.2f*sin(2*u+q))/0.52f);
        float bowl=bell((u-basinU)/0.175f,(v-basinV)/0.155f);
        float detail=3.0f*noise(wx,wz,42)+1.1f*noise(wx,wz,15);
        float h=toes*(8+13*exposure)+inland*(3+upland*(summit+0.42f*spur)+detail-11*bowl);
        float ground=sea+Math.max(shore*0.035f,h);
        return new Ground(mineRib==null || shore<5 ? ground : mineRib.height(wx,wz,ground),shore,exposure,u,v);
    }

    private GrovePatch chooseGrove() {
        var r=new SplittableRandom(seed ^ 0x6358F5DA8B17L);
        int roll=r.nextInt(8);
        if(roll>1) return null;
        // One roll for the entire region, so adding islands does not multiply the frequency.
        int hostId=r.nextInt(centers.size());
        var host=hostId==0 ? this : companions.get(hostId-1);
        boolean cherry=roll==0;
        var sample=new DrainageBasin.Sample();
        int bx=0,bz=0;float best=Float.POSITIVE_INFINITY,axisX=host.c,axisZ=host.s;
        for(int j=0;j<96;j++){
            float u=(float)r.nextDouble(-0.88,0.88)*host.major,v=(float)r.nextDouble(-0.9,0.22)*host.minor;
            int wx=host.x+Math.round(u*host.c-v*host.s),wz=host.z+Math.round(u*host.s+v*host.c);
            var g=host.localGround(wx,wz);
            if(g.shore<16 || g.height<sea+5 || host.cover(g,wx,wz)>-0.18f || g.skin!=IslandRelief.Skin.ORDINARY) continue;
            host.drainage.sample(wx,wz,sample);
            if((Float.isFinite(sample.lakeLevel) && g.height<=sample.lakeLevel+1) || sample.riverDistance<3) continue;
            float slope=host.drainage.groundSlope(wx,wz),h=g.height-sea;
            if(slope>0.48f || !cherry && h>28)continue;
            float score=cherry ? Math.abs(h-23)*0.45f+Math.abs(slope-0.20f)*18+Math.max(0,13-sample.waterDistance)*0.4f
                    : Math.min(Math.abs(sample.waterDistance-14),65)*0.22f+Math.abs(h-10)*0.6f+slope*24;
            if(score<best){
                best=score;bx=wx;bz=wz;
                if(!cherry && Float.isFinite(sample.riverDistance)){
                    axisX=sample.flowX;axisZ=sample.flowZ;
                }else{axisX=host.c;axisZ=host.s;}
            }
        }
        return Float.isFinite(best)?new GrovePatch(host,cherry?CHERRY:POPLAR,bx,bz,axisX,axisZ,
                (float)r.nextDouble(29,43)*host.scale,(float)r.nextDouble(18,28)*host.scale):null;
    }

    private float cover(Ground g,int wx,int wz){return g.v+0.43f*sin(g.u*3+p)+0.36f*noise(wx,wz,65);}

    public String landBiome(int wx,int wz,float height,float temperature) {
        var host=landOwner(wx,wz);
        var g=host.localGround(wx,wz);
        if (g.shore<0) return null;
        if(g.skin==IslandRelief.Skin.SAND)return "minecraft:beach";
        if(g.skin==IslandRelief.Skin.CLIFF)return "minecraft:stony_shore";
        if(g.skin==IslandRelief.Skin.VOLCANIC_ROCK)return "terravista:rocky_uplands";
        if (g.kind==IslandRelief.Kind.LEGACY && (g.exposure>0.67f && g.shore<11 || height>sea+42 && g.exposure>0.74f))
            return g.shore<11 ? "minecraft:stony_shore" : "terravista:rocky_uplands";
        if (g.shore<6) return "minecraft:beach";
        float cover=host.cover(g,wx,wz);
        if (host.scenic()) {
            if (g.skin==IslandRelief.Skin.KARST_WALL) return "terravista:limestone_hills";
            if (g.skin==IslandRelief.Skin.HOLLOW_FLOOR) return "terravista:misty_woodland";
            float elevation = height-sea + 5*host.noise(wx,wz,48);
            if (elevation > 70) return "terravista:rocky_uplands";
            if (elevation > 48) return cover > 0 ? "terravista:alpine_meadow" : "terravista:pine_foothills";
            if (g.shore < 24 && g.exposure > 0.35f) return "terravista:coastal_heath";
            boolean dunes=host.relief.version>=4 && g.kind==IslandRelief.Kind.SAND_KEY;
            if (elevation < 16 && host.drainage.groundSlope(wx,wz)<0.22f) {
                var water = new DrainageBasin.Sample();
                host.drainage.sample(wx,wz,water);
                if (dunes && cover>=0 && height<sea+8 && water.waterDistance<16) return "terravista:reed_marsh";
                if (water.riverDistance < 18) return "terravista:floodplain_woodland";
            }
            if (dunes && cover>=0 && g.shore<65 && g.exposure>0.48f) return "terravista:coastal_heath";
            if (dunes && cover>=0 && height>sea+8.5f) return "terravista:wildflower_meadow";
        }
        if (cover < -0.06f && g.shore>9) {
            if(grove!=null && grove.host==host && g.shore>12 && grove.contains(wx,wz)) return grove.biome;
            if (host.relief != null && host.relief.version >= 5 && height > sea + 24 && height < sea + 46
                    && g.exposure < 0.42f && host.noise(wx, wz, 53) > 0.28f) {
                return "terravista:birch_uplands";
            }
            return temperature < -0.11f ? "terravista:pine_foothills"
                    : temperature>0.39f ? "terravista:tropical_woodland" : "terravista:mixed_woodland";
        }
        return height>sea+25 ? "terravista:wildflower_meadow" : "terravista:valley_meadow";
    }

    private float noise(float wx,float wz,int scale) {
        return 2*SurfaceEcology.patch(seed+scale*317L,(int)Math.floor(wx),(int)Math.floor(wz),scale)-1;
    }
    private static float bell(float u,float v){float k=Math.max(0,1-u*u-v*v);return k*k;}
    private static float sin(float v){return (float)Math.sin(v);}
    private static float smooth(float v){float k=Math.clamp(v,0,1);return k*k*(3-2*k);}
}
