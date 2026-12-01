package dev.richasy.terravista.acceptance;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Last-mile field test. No worldgen data, target coordinates, structure query, teleport or block edit. */
final class EyeApproach {
    final ClientLevel world;
    final Vec3 start;
    final boolean oldPause;
    final int initialEyes;
    Vec3 previous, throwFrom;
    float bearing;
    int ticks, uses, eyeSamples, lastUse = -1000;
    double metres;
    String outcome = "walking";
    final List<List<Number>> trace = new ArrayList<>();

    EyeApproach(Minecraft mc) {
        world=mc.level; start=previous=mc.player.position();
        initialEyes=mc.player.getMainHandItem().getCount();
        oldPause=mc.options.pauseOnLostFocus; mc.options.pauseOnLostFocus=false;
    }

    void step(Minecraft mc) {
        if (!outcome.equals("walking")) return;
        var p=mc.player;
        if (p==null || mc.level!=world || mc.gameMode.getPlayerMode()!=GameType.SURVIVAL || !p.isAlive()
                || mc.gui.screen()!=null || mc.getSingleplayerServer()==null || mc.getSingleplayerServer().isPublished())
            { finish(mc,"interrupted"); return; }
        var here=p.position(); var eye=p.getEyePosition(); ticks++;
        double d=here.subtract(previous).horizontalDistance(); previous=here;
        if (d>1.8) { finish(mc,"position-discontinuity"); return; }
        metres+=d;
        if (ticks % 20 == 1) trace.add(List.of(ticks,p.getBlockX(),p.getBlockY(),p.getBlockZ()));
        if (ticks>2400) { finish(mc,"time-limit"); return; }
        if (ticks-lastUse>190 && uses<8 && p.getMainHandItem().is(Items.ENDER_EYE)) {
            mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
            throwFrom=here; lastUse=ticks; uses++;
        }
        if (throwFrom != null && ticks-lastUse<45) {
            for (var e:world.getEntitiesOfClass(EyeOfEnder.class,p.getBoundingBox().inflate(26))) {
                var v=e.position().subtract(throwFrom);
                if (v.horizontalDistance()>3) { bearing=(float)Math.toDegrees(Math.atan2(-v.x,v.z));eyeSamples++; }
            }
        }
        if (ticks-lastUse<35 || eyeSamples==0) { mc.options.keyUp.setDown(false); return; }
        if (ticks%6==0) {
            float best=-Float.MAX_VALUE, heading=bearing;
            for (int i=-11;i<=12;i++) {
                float yaw=bearing+i*15; var ray=Vec3.directionFromRotation(0,yaw);
                var hit=world.clip(new ClipContext(eye,eye.add(ray.scale(48)),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
                double free=hit.getLocation().distanceTo(eye);
                float score=3*(float)Math.cos(Math.toRadians(yaw-bearing)) + (float)Math.min(free,8)*0.45f;
                var upper=world.clip(new ClipContext(eye,eye.add(Vec3.directionFromRotation(-9,yaw).scale(45)),
                        ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
                if (upper.getType()==HitResult.Type.BLOCK && built(upper.getBlockPos()) && free>upper.getLocation().distanceTo(eye)+1.2) score+=12;
                else if (hit.getType()==HitResult.Type.BLOCK && built(hit.getBlockPos()) && free>6) score+=3.5f;
                if (free<2.1) score-=9;
                if (score>best) { best=score; heading=yaw; }
            }
            p.setYRot(Mth.wrapDegrees(heading));p.setXRot(1);
        }
        var up=world.clip(new ClipContext(eye,eye.add(0,7,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        if (p.onGround() && metres>8 && built(p.blockPosition().below()) && up.getType()==HitResult.Type.BLOCK && built(up.getBlockPos())) {
            finish(mc,"under-masonry-gate"); return;
        }
        mc.options.keyUp.setDown(true);mc.options.keyJump.setDown(p.horizontalCollision || p.isInWater());
    }

    private boolean built(net.minecraft.core.BlockPos pos) {
        var s=world.getBlockState(pos);
        return s.is(Blocks.STONE_BRICKS)||s.is(Blocks.MOSSY_STONE_BRICKS)||s.is(Blocks.CRACKED_STONE_BRICKS)||s.is(Blocks.DEEPSLATE_BRICKS);
    }
    private void finish(Minecraft mc,String result) {
        outcome=result;mc.options.keyUp.setDown(false);mc.options.keyJump.setDown(false);mc.options.pauseOnLostFocus=oldPause;
    }
    Map<String,Object> info() {
        return Map.of("state",outcome,"ticks",ticks,"walkedXZ",Math.round(metres),"itemUses",uses,"visibleEyeSamples",eyeSamples,
                "initialEyes",initialEyes,"trace",List.copyOf(trace));
    }
}
