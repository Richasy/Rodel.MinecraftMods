package dev.richasy.terravista.terrain.landscape;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.SplittableRandom;

/** A surface entrance and the density path behind it are one immutable generation decision. */
public record HomeIslandMine(CaveMouth mouth, CaveGallery gallery, boolean added) {
    public CaveGallery.Leg inward() {
        var a=gallery.main();
        return a.x()==mouth.x() && a.z()==mouth.z() ? a : gallery.outlet();
    }

    public boolean nearGallery(float x,float z) {
        var leg=gallery.main();
        if (Math.abs(x-leg.x())<=Math.abs(leg.dx())*leg.length()+32 && Math.abs(z-leg.z())<=Math.abs(leg.dz())*leg.length()+32) return true;
        return gallery.deep() != null && gallery.deep().containsBounds(x, z);
    }

    /** Test a late feature's footprint against the walking strip, not against the entire cave or biome. */
    public boolean crossesWalk(int x,int y,int z,int radius,int down,int up) {
        if (crossesWalk(inward(),x,y,z,radius,down,up)) return true;
        return gallery.deep() != null && gallery.deep().crossesWalk(x, y, z, radius, down, up);
    }

    public static boolean crossesWalk(CaveGallery.Leg leg,int x,int y,int z,int radius,int down,int up) {
        float along=(x-leg.x())*leg.dx()+(z-leg.z())*leg.dz();
        float side=-(x-leg.x())*leg.dz()+(z-leg.z())*leg.dx();
        float diagonal=1.415f*(radius+3);
        if(along < -18-diagonal || along>leg.length()+diagonal || Math.abs(side)>diagonal+Math.abs(leg.bend())) return false;
        int lo=Math.max(-18,(int)Math.floor(along-diagonal)),hi=Math.min((int)Math.ceil(leg.length()),(int)Math.ceil(along+diagonal));
        for(int t=lo;t<=hi;t+=2) {
            if(Math.abs(x-leg.xAt(t))>radius+3 || Math.abs(z-leg.zAt(t))>radius+3) continue;
            float floor=t< -10 ? leg.approachY() : leg.floor(t);
            if(y+up>=floor-3 && y-down<=floor+5)return true;
        }
        return false;
    }

    public record Column(float ground, float head, float waterDistance, boolean water) {
        boolean dry(int spare) { return !water && ground >= head + spare; }
    }

    @FunctionalInterface public interface Survey { Column get(float x,float z); }
    private record Site(float x,float z,float y,float dx,float dz,float approach,float score) {}

    public static HomeIslandMine fit(SurvivalIsland island,long seed,int sea,Survey surface) {
        var r=new SplittableRandom(seed ^ 0x07F32B5419DEL);
        float scale=island.homeScale();
        boolean low=!island.prefersHighEntrance() && island.homeKind()==IslandRelief.Kind.SAND_KEY;
        int step=Math.max(6,Math.round(11*scale)),radius=Math.round(280*scale);
        int ox=island.centerX()+r.nextInt(step)-step/2, oz=island.centerZ()+r.nextInt(step)-step/2;
        var sites=new ArrayList<Site>();
        for(int dz=-radius;dz<=radius;dz+=step) for(int dx=-radius;dx<=radius;dx+=step) {
            int x=ox+dx,z=oz+dz;
            var home=island.homeGround(x,z);
            if(home.shore()<15 || home.height()<sea+(low?5:6))continue;
            var entry=surface.get(x,z);
            if(!entry.dry(low?5:6) || entry.waterDistance<10) continue;
            float vx=surface.get(x+6,z).ground-surface.get(x-6,z).ground;
            float vz=surface.get(x,z+6).ground-surface.get(x,z-6).ground;
            float slope=(float)Math.hypot(vx,vz);
            if(slope<(low?0.12f:0.45f) || slope>11) continue;
            vx/=slope;vz/=slope;
            for(float angle:new float[]{0,-0.48f,0.48f}){
                float ax=(float)(vx*Math.cos(angle)-vz*Math.sin(angle)),az=(float)(vx*Math.sin(angle)+vz*Math.cos(angle));
                var approach=surface.get(x-18*ax,z-18*az);
                if(!approach.dry(4) || Math.abs(approach.ground-entry.ground)>4.4f) continue;
                float rise=surface.get(x+26*ax,z+26*az).ground-entry.ground;
                if(rise<(low?-1:1))continue;
                float score=0.16f*Math.abs(entry.ground-sea-14)+0.07f*Math.abs(home.shore()-35)
                        +Math.abs(approach.ground-entry.ground)*0.55f+Math.abs(rise-12)*0.22f;
                if(island.prefersHighEntrance()) score += 2*Math.abs(entry.ground-sea-42) - Math.min(rise,22)*0.4f;
                sites.add(new Site(x,z,entry.ground,ax,az,approach.ground,score));
            }
        }
        sites.sort(Comparator.comparingDouble(Site::score));
        float length=Math.clamp(scale*55+r.nextInt(13),36,94);
        float chamber=(float)r.nextDouble(0.23,0.58),bend=(float)r.nextDouble(-9,9);
        int material=r.nextInt();
        for(double factor:new double[]{1,0.75,0.54}) for(var s:sites) {
            float run=Math.max(27,(float)(length*factor)), size=(float)(chamber*factor);
            var leg=new CaveGallery.Leg(s.x,s.y+1,s.z,s.dx,s.dz,run,Math.max(sea-8,s.y-4.5f-run*(low?0.30f:0.23f)),
                    island.scenic() && s.y>sea+25 ? 5.6f : 3.8f,size,(float)(bend*factor),s.approach,low?5:12);
            if(fits(island,leg,surface)) return added(leg,material);
        }
        return null;
    }

    private static boolean fits(SurvivalIsland island,CaveGallery.Leg leg,Survey probe) {
        for(int along=-18;along<=Math.ceil(leg.length()+leg.width(leg.length()));along+=3){
            float t=Math.min(along,leg.length()),width=along<10 ? 3 : leg.width(t)*1.12f;
            for(int side=-1;side<=1;side++){
                float x=leg.xAt(t)+(along-t)*leg.dx()-leg.dz()*side*width;
                float z=leg.zAt(t)+(along-t)*leg.dz()+leg.dx()*side*width;
                if(island.homeGround(x,z).shore()<8) return false;
                var c=probe.get(x,z);
                if(!c.dry(3) || c.waterDistance<9) return false;
                if(t>=10 && c.ground-leg.floor(t)<(leg.roofCap()<12?4.6f:6)+Math.min(leg.roofCap(),(t-10)*0.42f))return false;
                if(t<0 && side==0 && Math.abs(c.ground-leg.floor(t))>4.5f)return false;
            }
        }
        return true;
    }

    static HomeIslandMine added(CaveGallery.Leg leg,int seed) {
        return new HomeIslandMine(new CaveMouth(leg.x(),leg.y(),leg.z(),leg.dx(),leg.dz(),leg.mouthWidth(),
                false,seed,leg.approachY(),true),new CaveGallery(leg,null),true);
    }

    /** A short bedrock spur for sites that cannot carry a longer gallery. Part of the watershed, not placed blocks. */
    public record Rib(float x,float z,float dx,float dz,float base,boolean low,int seed) {
        private float forward(float wx,float wz) {return (wx-x)*dx+(wz-z)*dz;}
        private float side(float wx,float wz) {return -(wx-x)*dz+(wz-z)*dx;}
        public float mask(float wx,float wz) {
            float t=forward(wx,wz),s=Math.abs(side(wx,wz));
            return smooth((t+34)/14)*smooth((59-t)/15)*smooth((23-s)/12);
        }
        float height(float wx,float wz,float original) {
            float k=mask(wx,wz);
            if(k==0)return original;
            float t=forward(wx,wz),s=side(wx,wz);
            float spine=base+Math.min(0,t)*0.09f+(low?4:15)*smooth(t/24)-0.02f*s*s
                    +0.65f*(float)Math.sin(s*0.27+t*0.12)*smooth(Math.abs(s)/6);
            return original+(spine-original)*k;
        }
        public HomeIslandMine passage() {
            return added(new CaveGallery.Leg(x,base+1,z,dx,dz,32,base-12,3.55f,0.20f,1.8f,base-1.62f,low?4:12),seed);
        }
        private static float smooth(float v){float k=Math.clamp(v,0,1);return k*k*(3-2*k);}
    }
}
