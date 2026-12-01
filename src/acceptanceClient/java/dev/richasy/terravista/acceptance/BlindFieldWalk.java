package dev.richasy.terravista.acceptance;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Opt-in acceptance fixture. Steering sees first-hit surfaces only; the outcome is graded separately. */
final class BlindFieldWalk {
    private final Map<Long,Integer> visited = new HashMap<>();
    private final List<List<Number>> trace = new ArrayList<>();
    private final ClientLevel world;
    private final boolean oldPause;
    final long started = System.currentTimeMillis();
    int ticks, firstStone = -1, firstWater = -1;
    double length;
    String result = "walking";
    private Vec3 previous, checkpoint;
    private float heading;
    private int stuck;

    BlindFieldWalk(Minecraft client) {
        world = client.level;
        previous = checkpoint = client.player.position();
        heading = client.player.getYRot();
        oldPause = client.options.pauseOnLostFocus;
        client.options.pauseOnLostFocus = false;
        logPoint(client);
    }

    boolean active() { return result.equals("walking"); }

    void finish(Minecraft client, String outcome) {
        if (!active()) return;
        result = outcome;
        client.options.keyUp.setDown(false);
        client.options.keyJump.setDown(false);
        client.options.pauseOnLostFocus = oldPause;
        if (client.level == world && client.player != null) logPoint(client);
    }

    void step(Minecraft client) {
        if (!active()) return;
        var player = client.player;
        if (client.level != world || player == null || client.getSingleplayerServer() == null
                || client.getSingleplayerServer().isPublished() || client.gameMode == null
                || client.gameMode.getPlayerMode() != GameType.SURVIVAL || !player.isAlive()) {
            finish(client, "world-mode-or-life-changed");
            return;
        }
        if (client.gui.screen() != null || client.gui.overlay() != null) {
            finish(client, "screen-interrupted");
            return;
        }
        ticks++;
        var here = player.position();
        double step = here.subtract(previous).horizontalDistance();
        if (step > 1.8) { finish(client, "position-discontinuity"); return; }
        length += step;
        previous = here;
        if (ticks % 20 == 0) {
            visited.merge(cell(here), 1, Integer::sum);
            stuck = here.subtract(checkpoint).horizontalDistance() < 0.9 ? stuck + 1 : 0;
            checkpoint = here;
        }
        if (ticks % 40 == 0) logPoint(client);
        if (ticks >= 12_000 || System.currentTimeMillis() - started >= 600_000) {
            finish(client, "time-limit");
            return;
        }
        if (ticks % 8 == 1) {
            float best = -Float.MAX_VALUE, choice = heading;
            float bias = stuck < 2 ? heading : heading + 100 + (stuck % 3) * 23;
            var eye = player.getEyePosition();
            for (int i = 0; i < 24; i++) {
                float yaw = bias + (i - 12) * 15;
                var ahead = Vec3.directionFromRotation(0, yaw);
                var foot = ray(client, eye, here.add(ahead.scale(3.2)).add(0, -2.4, 0));
                if (foot.getType() == HitResult.Type.MISS && !player.isInWater()) continue;
                var face = ray(client, eye, eye.add(ahead.scale(48)));
                var high = ray(client, eye, eye.add(Vec3.directionFromRotation(-5, yaw).scale(45)));
                var toe = ray(client, eye, eye.add(Vec3.directionFromRotation(8, yaw).scale(36)));
                var base = world.getBlockState(foot.getBlockPos());
                if (!base.getFluidState().isEmpty() && firstWater < 0) firstWater = ticks;
                double free = face.getType() == HitResult.Type.MISS ? 48 : face.getLocation().distanceTo(eye);
                float score = (float) Math.min(free, 10) * 0.23f;
                score += 1.9f * (float) Math.cos(Math.toRadians(yaw - bias));
                score -= Math.min(7, visited.getOrDefault(cell(here.add(ahead.scale(9))), 0)) * 0.95f;
                if (!base.getFluidState().isEmpty()) score -= player.isInWater() ? 1 : 4;
                if (base.is(BlockTags.LEAVES)) score -= 2;
                if (free < 2.2 && face.getLocation().y > here.y + 1) score -= 7;
                if (toe.getType() == HitResult.Type.BLOCK) {
                    var state = world.getBlockState(toe.getBlockPos());
                    if (stone(state) || state.is(Blocks.GRAVEL) || state.is(Blocks.COARSE_DIRT)) {
                        if (firstStone < 0) firstStone = ticks;
                        if (free > 3) score += 2.3f;
                    }
                }
                if (high.getType() == HitResult.Type.BLOCK && stone(world.getBlockState(high.getBlockPos()))
                        && high.getLocation().distanceTo(eye) + 2.3 < free) score += 9;
                if (face.getType() == HitResult.Type.BLOCK && free > 4 && stone(world.getBlockState(face.getBlockPos()))
                        && world.getBrightness(LightLayer.SKY, face.getBlockPos().relative(face.getDirection())) < 8) score += 5;
                if (score > best) { best = score; choice = yaw; }
            }
            heading = Mth.wrapDegrees(choice);
        }
        player.setYRot(heading);
        player.setXRot(3);
        client.options.keyUp.setDown(true);
        client.options.keyJump.setDown(player.horizontalCollision || player.isInWater());
    }

    private static BlockHitResult ray(Minecraft client, Vec3 from, Vec3 to) {
        return client.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, client.player));
    }

    private static boolean stone(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.COBBLESTONE);
    }

    private static long cell(Vec3 p) {
        return ((long)Mth.floor(p.x / 8) << 32) | Integer.toUnsignedLong(Mth.floor(p.z / 8));
    }

    private void logPoint(Minecraft client) {
        var p = client.player.blockPosition();
        trace.add(List.of(ticks, p.getX(), p.getY(), p.getZ()));
    }

    Map<String,Object> info(boolean withTrace) {
        var info = new java.util.LinkedHashMap<String,Object>();
        info.put("state", result); info.put("ticks", ticks); info.put("walkedXZ", Math.round(length));
        info.put("firstVisibleRockOrTalusTick", firstStone); info.put("firstWaterTick", firstWater);
        if (withTrace) info.put("trace", trace);
        return info;
    }
}
