package dev.richasy.terravista.terrain.landscape;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.PriorityQueue;

/** Recheck a proposed coarse lake against the saddles between its drainage nodes. */
final class SpillPool {
    @FunctionalInterface interface Bed { float at(int x,int z); }
    private record Node(int i,float head) {}
    private final int x,z,step,width,rows;
    private final boolean[] wet;
    final float head;
    private final Islet islet;

    SpillPool(int minX,int minZ,int maxX,int maxZ,int step,int deepX,int deepZ,float proposed,float sea,Bed bed) {
        this(minX,minZ,maxX,maxZ,step,deepX,deepZ,proposed,sea,bed,false,0);
    }

    SpillPool(int minX,int minZ,int maxX,int maxZ,int step,int deepX,int deepZ,float proposed,float sea,Bed bed,
              boolean regional,int seed) {
        this.x=minX;this.z=minZ;
        this.step=Math.max(step,Math.max(maxX-minX,maxZ-minZ)/112+1);
        width=(maxX-minX)/this.step+2; rows=(maxZ-minZ)/this.step+2;
        float[] h=new float[width*rows];
        for(int j=0;j<rows;j++) for(int i=0;i<width;i++) h[j*width+i]=bed.at(x+i*this.step,z+j*this.step);
        int start=Math.round((deepX-x)/(float)this.step)+width*Math.round((deepZ-z)/(float)this.step);
        var q=new PriorityQueue<>(Comparator.comparingDouble(Node::head).thenComparingInt(Node::i));
        boolean[] seen=new boolean[h.length];
        q.add(new Node(start,h[start]));seen[start]=true;
        float escape=proposed;
        while(!q.isEmpty()) {
            var n=q.remove(); int i=n.i%width,j=n.i/width;
            if(i==0||j==0||i==width-1||j==rows-1){escape=Math.min(proposed,n.head);break;}
            for(int dz=-1;dz<=1;dz++) for(int dx=-1;dx<=1;dx++) {
                int k=n.i+dz*width+dx;
                if(!seen[k]) {seen[k]=true;q.add(new Node(k,Math.max(h[k],n.head)));}
            }
        }
        // The density surface and post-erosion grass lie below the continuous watershed surface.
        head=(float)Math.floor(escape-2.5f);
        wet=new boolean[h.length];
        if(head<=sea+1 || head<=h[start]+0.55f) { islet=null; return; }
        var pending=new ArrayDeque<Integer>();pending.add(start);wet[start]=true;
        while(!pending.isEmpty()) {
            int n=pending.remove(),i=n%width,j=n/width;
            if(i==0||j==0||i==width-1||j==rows-1) continue;
            for(int dz=-1;dz<=1;dz++) for(int dx=-1;dx<=1;dx++) {
                int k=n+dz*width+dx;
                if(!wet[k] && h[k]<=head+0.65f){wet[k]=true;pending.add(k);}
            }
        }
        islet=regional ? selectIslet(h,seed) : null;
    }

    private record Islet(float x,float z,float radius,float dx,float dz,float crown) {}

    private Islet selectIslet(float[] h,int seed) {
        long salt=seed^(long)x*0x9e3779b9L^(long)z*0x632be59bL;
        var rng=new java.util.SplittableRandom(salt);
        if(rng.nextInt(3)!=0) return null;
        int radius=18+rng.nextInt(14), ring=(int)Math.ceil((radius+20)/(double)step);
        int best=-1; float score=Float.NEGATIVE_INFINITY;
        for(int j=ring;j<rows-ring;j++) for(int i=ring;i<width-ring;i++){
            int n=j*width+i;
            if(!wet[n] || h[n]>=head || h[n]<head-15)continue;
            float low=Float.POSITIVE_INFINITY; boolean enclosed=true;
            for(int dz=-ring;dz<=ring && enclosed;dz++) for(int dx=-ring;dx<=ring;dx++){
                int k=n+dz*width+dx;
                if(!wet[k] || h[k]>head-1){enclosed=false;break;}
                if(Math.abs(dx)==ring || Math.abs(dz)==ring)low=Math.min(low,h[k]);
            }
            if(!enclosed || h[n]-low<1)continue;
            float value=h[n]-head+Math.min(6,h[n]-low)*0.6f;
            if(value>score){best=n;score=value;}
        }
        if(best<0)return null;
        double angle=rng.nextDouble()*2*Math.PI;
        return new Islet(x+best%width*step,z+best/width*step,radius,
                (float)Math.cos(angle),(float)Math.sin(angle),4+rng.nextInt(5));
    }

    float isletFloor(float wx,float wz) {
        if(islet==null)return Float.NaN;
        float x=wx-islet.x,z=wz-islet.z;
        float a=(x*islet.dx+z*islet.dz)/islet.radius, b=(z*islet.dx-x*islet.dz)/islet.radius;
        b=(b-0.14f*(1-a*a))*1.55f;
        float q=1-a*a-b*b;
        if(q<=0)return Float.NaN;
        return head-18+(18+islet.crown)*LivingRegions.smooth(q);
    }

    float distanceToSurvey(float wx, float wz) {
        float dx = Math.max(0, Math.max(x-wx, wx-(x+(width-1)*step)));
        float dz = Math.max(0, Math.max(z-wz, wz-(z+(rows-1)*step)));
        return (float) Math.hypot(dx, dz);
    }

    boolean contains(float wx,float wz) {
        if(wx<x||wz<z) return false;
        int i=(int)((wx-x)/step),j=(int)((wz-z)/step);
        if(i>=width-1||j>=rows-1) return false;
        int n=j*width+i;
        return wet[n]||wet[n+1]||wet[n+width]||wet[n+width+1];
    }
}
