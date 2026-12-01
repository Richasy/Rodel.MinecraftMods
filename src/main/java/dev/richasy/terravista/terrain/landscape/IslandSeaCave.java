package dev.richasy.terravista.terrain.landscape;

import java.util.SplittableRandom;

/**
 * A coastal sea grotto carved into a steep rocky headland at waterline so boats can row inside
 * to a sheltered stone landing ledge. Only attempted on landformVersion >= 5 rocky islands.
 */
public record IslandSeaCave(float x, float z, float dx, float dz, float length, int sea, float bend, float phase) {
    static IslandSeaCave find(SurvivalIsland island, int sea, long seed) {
        var kind = island.homeKind();
        if (kind == IslandRelief.Kind.LEGACY || kind == IslandRelief.Kind.SAND_KEY) return null;
        var random = new SplittableRandom(seed ^ 0x39E2B7A14DL);
        float scale = island.homeScale();
        var water = new DrainageBasin.Sample();
        IslandSeaCave best = null;
        float bestScore = Float.POSITIVE_INFINITY;
        int cx = island.centerX(), cz = island.centerZ();
        for (int i = 0; i < 64; i++) {
            double angle = i * (Math.PI * 2 / 64.0) + random.nextDouble(-0.03, 0.03);
            float ox = (float) Math.cos(angle), oz = (float) Math.sin(angle);
            // March inward from sea until shore crosses 0.
            float startR = 265 * scale;
            float coastR = -1;
            for (float r = startR; r >= 32 * scale; r -= 4) {
                var g = island.uncollapsedGround(cx + ox * r, cz + oz * r);
                if (g.shore() >= 0) {
                    coastR = r;
                    break;
                }
            }
            if (coastR < 0) continue;
            float mx = cx + ox * (coastR + 3), mz = cz + oz * (coastR + 3);
            float ix = -ox, iz = -oz;
            var mouthGround = island.uncollapsedGround(mx, mz);
            var cliffGround = island.uncollapsedGround(mx + ix * 14, mz + iz * 14);
            var backGround = island.uncollapsedGround(mx + ix * 28, mz + iz * 28);
            if (mouthGround.shore() > 4 || cliffGround.height() < sea + 8 || backGround.height() < sea + 12) continue;
            if (cliffGround.skin() != IslandRelief.Skin.CLIFF && cliffGround.skin() != IslandRelief.Skin.VOLCANIC_ROCK
                    && cliffGround.exposure() < 0.35f) continue;
            if (island.hollow() != null && Math.hypot(mx - island.hollow().x(), mz - island.hollow().z()) < 48) continue;
            if (island.mineRib() != null && Math.hypot(mx - island.mineRib().x(), mz - island.mineRib().z()) < 48) continue;
            // Verify clear open sea outside and dry rock cover inside (no freshwater lake/river breach).
            var outside = island.uncollapsedGround(mx - ix * 12, mz - iz * 12);
            if (outside.height() > sea - 1.2f) continue;
            float length = 24 + random.nextFloat(0, 10);
            float bend = random.nextFloat(-4.5f, 4.5f);
            float phase = random.nextFloat(0, (float) (Math.PI * 2));
            boolean clear = true;
            for (int t = 10; t <= length + 4; t += 4) {
                float u = Math.min(1, t / length);
                float off = bend * (float) Math.sin(Math.PI * u);
                float wx = mx + ix * t - iz * off;
                float wz = mz + iz * t + ix * off;
                island.drainage().sample(wx, wz, water);
                if (Float.isFinite(water.lakeLevel) || water.riverDistance < 10) { clear = false; break; }
                if (island.uncollapsedGround(wx, wz).height() < sea + 8) { clear = false; break; }
            }
            if (!clear) continue;
            float score = Math.abs(cliffGround.height() - sea - 22) - mouthGround.exposure() * 8;
            if (score < bestScore) {
                bestScore = score;
                best = new IslandSeaCave(mx, mz, ix, iz, length, sea, bend, phase);
            }
        }
        return best;
    }

    public CaveGallery.DeepSection section(float bx, float bz) {
        float along = (bx - x) * dx + (bz - z) * dz;
        if (along < -6 || along > length + 6) return null;
        float cross = -(bx - x) * dz + (bz - z) * dx;
        if (Math.abs(cross) > 12 + Math.abs(bend)) return null;
        float t = Math.clamp(along, 0, length);
        float u = t / length;
        float offset = bend * (float) Math.sin(Math.PI * u);
        float s = cross - offset;
        float chamber = smooth(1 - Math.abs(u - 0.85f) / 0.25f);
        float width = 3.8f + 2.4f * chamber + 0.6f * (float) Math.sin(t * 0.28f + phase);
        float endCap = along - t;
        float lateral = (s * s + endCap * endCap) / (width * width);
        if (lateral >= 1) return null;
        float root = (float) Math.sqrt(1 - lateral);
        // Water-navigable channel up to 75% depth, rising to a dry rock landing ledge at the rear.
        float floor = sea - 3.2f + 4.8f * smooth((u - 0.65f) / 0.25f);
        float height = (6.8f + 2.6f * chamber) * root;
        float bottom = floor + 1.1f * (1 - root);
        float top = bottom + Math.max(2.0f, height);
        float roof = along < 6 ? -4 : 5 * smooth((along - 6) / 10);
        return new CaveGallery.DeepSection(bottom, top, roof, false, false);
    }

    private static float smooth(float v) { float k = Math.clamp(v, 0, 1); return k * k * (3 - 2 * k); }
}
