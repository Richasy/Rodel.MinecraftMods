package dev.richasy.terravista.worldgen.structure;

import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Screen the rolled village's actual lots, not the empty corners of its enclosing rectangle. */
public final class IslandVillageSite {
    private IslandVillageSite() {}

    public static boolean fits(GeneratorContext context, StructureStart start) {
        var island=context.startingIsland();
        var center=start.getPieces().getFirst().getBoundingBox().getCenter();
        if(island==null || island.weight(center.getX(),center.getZ())!=1) return true;
        for(var piece:start.getPieces()) if(!fitsLot(context,piece.getBoundingBox())) return false;
        return true;
    }

    static boolean fitsLot(GeneratorContext context, BoundingBox lot) {
        int spanX=lot.maxX()-lot.minX(), spanZ=lot.maxZ()-lot.minZ();
        int nx=Math.clamp((spanX+7)/8,1,6), nz=Math.clamp((spanZ+7)/8,1,6);
        int min=Integer.MAX_VALUE, max=Integer.MIN_VALUE;
        for(int j=0;j<=nz;j++) for(int i=0;i<=nx;i++) {
            var cell=context.climateCell(lot.minX()+i*spanX/nx,lot.minZ()+j*spanZ/nz);
            int h=context.levels.scale(cell.height);
            if(h<=context.levels.waterY+1 || cell.terrain.isSubmerged() || cell.terrain.isWetland()) return false;
            min=Math.min(min,h); max=Math.max(max,h);
            if(max-min>3+Math.min(5,Math.max(spanX,spanZ)/5)) return false;
        }
        return true;
    }
}
