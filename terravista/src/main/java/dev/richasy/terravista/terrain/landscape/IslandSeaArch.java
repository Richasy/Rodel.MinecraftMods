package dev.richasy.terravista.terrain.landscape;

import java.util.SplittableRandom;

/**
 * A wave-eroded natural sea arch piercing a narrow rocky promontory at waterline so boats
 * can sail cleanly beneath a solid natural rock bridge. Enabled on islandLandformVersion >= 6.
 */
public record IslandSeaArch(float x, float z, float dx, float dz, float halfSpan,
                            float crownCeiling, int sea, float phase, int salt) {

    static IslandSeaArch find(SurvivalIsland island, int sea, long seed) {
        var kind = island.homeKind();
        if (kind == IslandRelief.Kind.LEGACY || kind == IslandRelief.Kind.SAND_KEY) return null;
        var random = new SplittableRandom(seed ^ 0x62A8F41E9B3L);
        float scale = island.homeScale();
        var water = new DrainageBasin.Sample();
        int cx = island.centerX(), cz = island.centerZ();
        IslandSeaArch best = null;
        float bestScore = Float.POSITIVE_INFINITY;

        for (int i = 0; i < 72; i++) {
            double angle = i * (Math.PI * 2 / 72.0) + random.nextDouble(-0.02, 0.02);
            float ox = (float) Math.cos(angle), oz = (float) Math.sin(angle);
            float coastR = -1;
            for (float r = 275 * scale; r >= 48 * scale; r -= 3) {
                if (island.uncollapsedGround(cx + ox * r, cz + oz * r).shore() >= 0) {
                    coastR = r;
                    break;
                }
            }
            if (coastR < 0) continue;
            // Probe 8..24 blocks inward along the promontory axis for a narrow rock neck with sea on both flanks.
            for (int inset = 6; inset <= 28; inset += 4) {
                float px = cx + ox * (coastR - inset);
                float pz = cz + oz * (coastR - inset);
                var center = island.uncollapsedGround(px, pz);
                if (center.shore() < 2.5f || center.height() < sea + 9.5f || center.height() > sea + 38f) continue;
                if (island.hollow() != null && Math.hypot(px - island.hollow().x(), pz - island.hollow().z()) < 44) continue;
                if (island.mineRib() != null && Math.hypot(px - island.mineRib().x(), pz - island.mineRib().z()) < 44) continue;
                if (island.seaCave() != null && Math.hypot(px - island.seaCave().x(), pz - island.seaCave().z()) < 40) continue;

                // Try 4 transverse bearings so tilted peninsulas and angled capes are pierced across their narrowest neck.
                for (double skew : new double[]{0.0, 0.52, -0.52, 1.05}) {
                    double tAng = angle + Math.PI * 0.5 + skew;
                    float tx = (float) Math.cos(tAng), tz = (float) Math.sin(tAng);
                    int posEdge = -1, negEdge = -1;
                    for (int d = 4; d <= 30; d += 2) {
                        if (posEdge < 0 && island.uncollapsedGround(px + tx * d, pz + tz * d).height() < sea - 1.0f) posEdge = d;
                        if (negEdge < 0 && island.uncollapsedGround(px - tx * d, pz - tz * d).height() < sea - 1.0f) negEdge = d;
                    }
                    if (posEdge < 4 || negEdge < 4 || posEdge + negEdge < 10 || posEdge + negEdge > 44) continue;

                    float midShift = (posEdge - negEdge) * 0.5f;
                    float ax = px + tx * midShift, az = pz + tz * midShift;
                    float halfSpan = (posEdge + negEdge) * 0.5f + 3.0f;
                    if (island.uncollapsedGround(ax + tx * (halfSpan + 5), az + tz * (halfSpan + 5)).height() > sea - 1.0f) continue;
                    if (island.uncollapsedGround(ax - tx * (halfSpan + 5), az - tz * (halfSpan + 5)).height() > sea - 1.0f) continue;

                    float minBridge = Float.POSITIVE_INFINITY;
                    boolean safe = true;
                    for (float s = -halfSpan * 0.45f; s <= halfSpan * 0.45f; s += 2.5f) {
                        float wx = ax + tx * s, wz = az + tz * s;
                        island.drainage().sample(wx, wz, water);
                        if (Float.isFinite(water.lakeLevel) || water.riverDistance < 10) { safe = false; break; }
                        minBridge = Math.min(minBridge, island.uncollapsedGround(wx, wz).height());
                    }
                    if (!safe || minBridge < sea + 9.5f) continue;

                    float ceiling = Math.min(sea + 8.2f, minBridge - 3.6f);
                    if (ceiling < sea + 4.8f) continue;
                    float score = Math.abs(halfSpan - 13.5f) * 1.1f
                            + Math.abs((minBridge - ceiling) - 6.0f) * 0.7f
                            - (center.skin() == IslandRelief.Skin.CLIFF || center.skin() == IslandRelief.Skin.VOLCANIC_ROCK ? 8 : 0);
                    if (score < bestScore) {
                        bestScore = score;
                        best = new IslandSeaArch(ax, az, tx, tz, halfSpan, ceiling, sea,
                                random.nextFloat(0, (float) (Math.PI * 2)), random.nextInt());
                    }
                }
            }
        }
        return best;
    }

    public CaveGallery.DeepSection section(float bx, float bz) {
        float along = (bx - x) * dx + (bz - z) * dz;
        if (Math.abs(along) > halfSpan + 6) return null;
        float cross = -(bx - x) * dz + (bz - z) * dx;
        if (Math.abs(cross) > 10) return null;

        float u = along / Math.max(4f, halfSpan); // -1..1 across the headland
        float warp = 1.25f * noise(bx / 7.5f, bz / 7.5f, 1) + 0.55f * noise(bx / 3.5f, bz / 3.5f, 2);
        float s = cross - 0.9f * (float) Math.sin(u * 2.2f + phase);
        float flare = 1f + 0.24f * u * u;
        float halfWidth = (4.6f + 0.5f * warp) * flare;
        float endDist = Math.max(0, Math.abs(along) - halfSpan);
        float lateral = (s * s + endDist * endDist) / (halfWidth * halfWidth);
        if (lateral >= 1) return null;

        float root = (float) Math.sqrt(1 - lateral);
        // Boat-navigable deep water channel throughout the arch; rugged wave-cut vault ceiling.
        float floor = sea - 3.6f + 0.9f * (1 - root) + 0.35f * warp;
        float archHeight = (crownCeiling - floor) * (0.45f + 0.55f * root) + 0.65f * warp * (1 - Math.abs(u) * 0.4f);
        float top = floor + Math.max(2.5f, archHeight);
        // Never carve through the bridge crown above; flare open at both seaward mouths.
        float crownFactor = Math.clamp(1 - Math.abs(u), 0, 1);
        float roof = crownFactor > 0.25f ? 3.8f * smooth((crownFactor - 0.25f) / 0.35f) : -4f;
        return new CaveGallery.DeepSection(floor, top, roof, false, false);
    }

    private float noise(float wx, float wz, int lane) {
        int ix = (int) Math.floor(wx), iz = (int) Math.floor(wz);
        float fx = smooth(wx - ix), fz = smooth(wz - iz);
        float a = hash(ix, iz, lane), b = hash(ix + 1, iz, lane);
        float c = hash(ix, iz + 1, lane), d = hash(ix + 1, iz + 1, lane);
        return a + (b - a) * fx + (c - a + (a - b - c + d) * fx) * fz;
    }

    private float hash(int ix, int iz, int lane) {
        int v = salt ^ ix * 0x7feb352d ^ iz * 0x846ca68b ^ lane * 0x9e3779b9;
        v = (v ^ (v >>> 16)) * 0x7feb352d;
        v = (v ^ (v >>> 15)) * 0x846ca68b;
        return ((v ^ (v >>> 16)) >>> 8) / 8388608f - 1;
    }

    private static float smooth(float v) { float k = Math.clamp(v, 0, 1); return k * k * (3 - 2 * k); }
}

