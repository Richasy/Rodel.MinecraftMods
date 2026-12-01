package dev.richasy.terravista.terrain.landscape;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Sparse, seed-stable settlement landscapes selected from an already routed mainland. */
public final class LivingRegions {
    public enum Kind { RIVER_PLAIN, BASIN, LAKESHORE, VOLCANIC_FOOTHILLS }
    private static final int PITCH = 1792;
    private final long[] keys;
    private final List<Site> sites;

    public record Site(int x, int z, float height, float radius, float axisX, float axisZ,
                       float gradeX, float gradeZ, Kind kind) {
        public float weight(float wx, float wz) {
            float dx=wx-x, dz=wz-z;
            float along=(dx*axisX+dz*axisZ)/radius, across=(dz*axisX-dx*axisZ)/(0.78f*radius);
            return smooth(1-(along*along+across*across));
        }

        public float canopyBias(float wx, float wz, float weight, float position, long seed) {
            float patch = SurfaceEcology.patch(seed ^ 0x6bb416a2, (int)wx, (int)wz, 196);
            float cross = ((wx-x)*axisZ-(wz-z)*axisX)/radius;
            // Riparian woods follow water, basin woods climb the sides; lakes keep a more open frontage.
            float flank=switch(kind) {
                case RIVER_PLAIN -> 2.8f*cross+0.6f*position;
                case BASIN -> 1.4f*cross+1.6f*position;
                case LAKESHORE -> -2.2f*cross+0.8f*position;
                case VOLCANIC_FOOTHILLS -> 1.2f*cross-1.1f*position;
            };
            return weight * (-0.25f + 0.67f*smooth(0.18f + flank + 0.6f*(patch-0.5f)));
        }

        public float terrace(float wx, float wz, float ground, float weight, float slope) {
            float room = kind == Kind.BASIN ? 7 : kind == Kind.RIVER_PLAIN ? 5 : 3;
            float plane = height+(wx-x)*gradeX+(wz-z)*gradeZ;
            return weight * (1-smooth((slope-0.08f)/0.17f)) * room * (float)Math.tanh((plane-ground)/13);
        }
    }

    private record Candidate(Site site, double score) {}

    LivingRegions(int size, int spacing, int ox, int oz, float sea, int seed, float[] bed,
                  boolean[] land, int[] lake, int[] water, boolean[] volcanic) {
        Map<Long,Candidate> best=new HashMap<>();
        for(int j=1;j<size-1;j++) for(int i=1;i<size-1;i++) {
            int n=j*size+i, wet=water[n];
            if(!land[n] || wet<0 || lake[n]>=0 || volcanic[n] || bed[n]<sea+6 || bed[n]>sea+64) continue;
            if(!land[n-1] || !land[n+1] || !land[n-size] || !land[n+size]) continue;
            float bankDistance=(float)Math.hypot(i-wet%size,j-wet/size)*spacing;
            if(bankDistance<36 || bankDistance>365) continue;
            float gx=(bed[n+1]-bed[n-1])/(2*spacing), gz=(bed[n+size]-bed[n-size])/(2*spacing);
            float grade=(float)Math.hypot(gx,gz);
            if(grade>0.21f) continue;
            int x=ox+i*spacing, z=oz+j*spacing, sx=Math.floorDiv(x,PITCH), sz=Math.floorDiv(z,PITCH);
            long key=key(sx,sz);
            float tx=(sx+0.32f+0.36f*random(seed,sx,sz,1))*PITCH;
            float tz=(sz+0.32f+0.36f*random(seed,sx,sz,2))*PITCH;
            double offset=Math.hypot(x-tx,z-tz);
            if(offset>760) continue;
            int r=Math.max(1,Math.round(320f/spacing));
            if(i<r || j<r || i+r>=size || j+r>=size) continue;
            int raised=0, highMask=0; boolean nearbyLake=false, cone=false;
            for(int dz=-r;dz<=r;dz+=r) for(int dx=-r;dx<=r;dx+=r) {
                int k=n+dz*size+dx;
                if(land[k] && bed[k]>bed[n]+14) {
                    raised++;
                    highMask |= 1<<((dz/r+1)*3+dx/r+1);
                }
                if(lake[k]>=0) nearbyLake=true;
                if(volcanic[k]) cone=true;
            }
            boolean enclosed=raised>=3 && (highMask & (Integer.reverse(highMask)>>>23))!=0;
            Kind kind=cone ? Kind.VOLCANIC_FOOTHILLS : nearbyLake || lake[wet]>=0 ? Kind.LAKESHORE
                    : enclosed ? Kind.BASIN : Kind.RIVER_PLAIN;
            double score=offset*0.055+grade*115+Math.abs(bankDistance-134)*0.065+Math.abs(bed[n]-sea-22)*0.2
                    - Math.min(3,raised)*2.5;
            if(best.containsKey(key) && score>=best.get(key).score) continue;
            float len=(float)Math.hypot(i-wet%size,j-wet/size);
            var site=new Site(x,z,bed[n],620+190*random(seed,sx,sz,3),
                    (j-wet/size)/len,(wet%size-i)/len, Math.clamp(gx,-0.05f,0.05f),Math.clamp(gz,-0.05f,0.05f),kind);
            best.put(key,new Candidate(site,score));
        }
        var sorted=new ArrayList<>(best.values());
        sorted.sort(Comparator.comparingDouble(Candidate::score).thenComparingInt(c->c.site.x).thenComparingInt(c->c.site.z));
        var kept=new HashMap<Long,Site>();
        for(var c:sorted) {
            var site=c.site;
            int sx=Math.floorDiv(site.x,PITCH),sz=Math.floorDiv(site.z,PITCH);
            boolean spaced=true;
            for(int j=-1;j<=1 && spaced;j++)for(int i=-1;i<=1;i++) {
                var s=kept.get(key(sx+i,sz+j));
                if(s!=null && Math.hypot(s.x-site.x,s.z-site.z)<s.radius+site.radius+96){spaced=false;break;}
            }
            if(spaced)kept.put(key(sx,sz),site);
        }
        keys=kept.keySet().stream().mapToLong(Long::longValue).sorted().toArray();
        sites=Arrays.stream(keys).mapToObj(k->kept.get(k)).toList();
    }

    List<Site> all() { return sites; }

    Site at(float x,float z) {
        int sx=Math.floorDiv((int)Math.floor(x),PITCH), sz=Math.floorDiv((int)Math.floor(z),PITCH);
        int nx=Math.floorMod((int)Math.floor(x),PITCH)<PITCH/2 ? -1 : 1;
        int nz=Math.floorMod((int)Math.floor(z),PITCH)<PITCH/2 ? -1 : 1;
        for(int dz=0;dz<2;dz++) for(int dx=0;dx<2;dx++) {
            int k=Arrays.binarySearch(keys,key(sx+nx*dx,sz+nz*dz));
            if(k>=0 && sites.get(k).weight(x,z)>0) return sites.get(k);
        }
        return null;
    }

    private static long key(int x,int z) { return ((long)x<<32) ^ Integer.toUnsignedLong(z); }
    private static float random(int seed,int x,int z,int salt) {
        long n=((long)seed+salt*0x632be59bL)^x*0x9e3779b97f4a7c15L^z*0xc2b2ae3d27d4eb4fL;
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;
        n=(n^(n>>>27))*0x94d049bb133111ebL;
        return ((n^(n>>>31))>>>40)*0x1.0p-24f;
    }
    static float smooth(float t) { t=Math.clamp(t,0,1); return t*t*(3-2*t); }
}
