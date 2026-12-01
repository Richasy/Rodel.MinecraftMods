package dev.richasy.terravista.terrain.landscape;

import java.util.SplittableRandom;

/** A collapsed pocket on a dry limestone shoulder, with a gallery in its uphill wall. */
public record IslandHollow(int x, int z, float dx, float dz, float radius, float floor,
                           float skew, CaveGallery.Leg gallery) {
    static IslandHollow find(SurvivalIsland island, int sea, long seed) {
        var random = new SplittableRandom(seed ^ 0x5BA4D73C21L);
        float scale = (float)Math.sqrt(island.homeScale());
        float radius = random.nextFloat(15, 21) * scale;
        float skew = random.nextFloat(-0.23f, 0.23f);
        float best = Float.POSITIVE_INFINITY;
        IslandHollow result = null;
        var water = new DrainageBasin.Sample();
        for (int i = 0; i < 720; i++) {
            int x = island.centerX() + Math.round(random.nextFloat(-160,160)*island.homeScale());
            int z = island.centerZ() + Math.round(random.nextFloat(-160,160)*island.homeScale());
            var g = island.uncollapsedGround(x,z);
            if (g.shore()<radius+20 || g.height()<sea+30 || g.skin()!=IslandRelief.Skin.ORDINARY) continue;
            if (island.mineRib()!=null && Math.hypot(x-island.mineRib().x(),z-island.mineRib().z())<radius+70) continue;
            island.drainage().sample(x,z,water);
            if (water.waterDistance<radius*1.4f+16 || Float.isFinite(water.lakeLevel)) continue;
            float gx = island.uncollapsedGround(x+6,z).height()-island.uncollapsedGround(x-6,z).height();
            float gz = island.uncollapsedGround(x,z+6).height()-island.uncollapsedGround(x,z-6).height();
            float rise = (float)Math.hypot(gx,gz);
            if (rise<0.5f || rise>16) continue;
            float dx=gx/rise, dz=gz/rise;
            float rim=g.height();
            for (int bearing=0; bearing<8; bearing++) {
                double angle=bearing*Math.PI/4;
                rim=Math.min(rim,island.uncollapsedGround(x+radius*(float)Math.cos(angle),
                        z+radius*(float)Math.sin(angle)).height());
            }
            float floor=Math.max(sea+7,rim-23*scale);
            if (rim-floor<13) continue;
            float score=Math.abs(g.height()-sea-48*scale)+0.4f*Math.abs(rise-6);
            if (score>=best) continue;
            var leg=new CaveGallery.Leg(x+dx*radius*0.38f,floor+2,z+dz*radius*0.38f,dx,dz,
                    1.6f*radius+12,Math.max(sea+2,floor-8),4.3f,0.44f,skew*12,floor,7);
            boolean covered=true;
            for(int t=12;t<=leg.length()+9;t+=4) {
                for(int side=-1;side<=1;side++) {
                    float width=side*leg.width(Math.min(t,leg.length()));
                    float wx=leg.xAt(t)-dz*width,wz=leg.zAt(t)+dx*width;
                    island.drainage().sample(wx,wz,water);
                    if(water.waterDistance<12 || Float.isFinite(water.lakeLevel) ||
                            island.uncollapsedGround(wx,wz).height()<leg.floor(t)+16) covered=false;
                }
                if(!covered) break;
            }
            if(covered) { best=score; result=new IslandHollow(x,z,dx,dz,radius,floor,skew,leg); }
        }
        return result;
    }

    SurvivalIsland.Ground collapse(float wx,float wz,SurvivalIsland.Ground ground) {
        float ox=(wx-x)/radius, oz=(wz-z)/radius;
        if(Math.abs(ox)>1.6f || Math.abs(oz)>1.6f) return ground;
        float along=ox*dx+oz*dz, across=-ox*dz+oz*dx+skew*along*along;
        float r=(float)Math.hypot(along,across*(1.13f+0.18f*along));
        if(r>=1) return ground;
        // A broader apron on the downhill side gives way to a narrow uphill rock face.
        float inner=0.39f+0.13f*along;
        float blend=Math.clamp((r-inner)/(1-inner),0,1);
        blend=blend*blend*(3-2*blend);
        float bottom=floor+2*r*r;
        float h=bottom+blend*(ground.height()-bottom);
        var skin=r<inner ? IslandRelief.Skin.HOLLOW_FLOOR : r<0.94f ? IslandRelief.Skin.KARST_WALL : ground.skin();
        return new SurvivalIsland.Ground(Math.min(h,ground.height()),ground.shore(),ground.exposure(),
                ground.u(),ground.v(),ground.kind(),skin);
    }
}
