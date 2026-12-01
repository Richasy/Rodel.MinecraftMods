package dev.richasy.terravista.terrain.landscape;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sparse, seed-stable geological macro-wonders that emerge where continental elevation, relief,
 * carbonate geology, hydrology and climate converge. Built once per continental DrainageBasin.
 */
public final class GeologicalWonders {
    public enum Kind {
        NONE,
        SANDSTONE_PILLARS,
        TEPUI_MESA,
        ALPINE_CIRQUE,
        KARST_CENOTE,
        TRAVERTINE_TERRACES,
        INCISED_GORGE
    }

    private static final int PITCH = 2304;
    private final long[] keys;
    private final List<Site> sites;

    public static final class Sample {
        public Kind kind = Kind.NONE;
        public float intensity;
        public float heightDelta;
        public float wonderWaterLevel = Float.NaN;
        public boolean cliffFace;
        public boolean terraceRim;
        public boolean cenoteRim;
        public CaveGallery.DeepSection cavity;

        public void reset() {
            kind = Kind.NONE;
            intensity = 0;
            heightDelta = 0;
            wonderWaterLevel = Float.NaN;
            cliffFace = false;
            terraceRim = false;
            cenoteRim = false;
            cavity = null;
        }
    }

    public record Site(int x, int z, float baseHeight, float radius, float dirX, float dirZ,
                       float carbonate, float temperature, float moisture, float seaLevel,
                       int salt, Kind kind) {

        public float weight(float wx, float wz) {
            float dx = wx - x, dz = wz - z;
            float distSq = dx * dx + dz * dz;
            float bound = radius * 1.18f;
            if (distSq >= bound * bound) return 0;
            float dist = (float) Math.sqrt(distSq);
            return smooth(1f - dist / radius);
        }

        public void evaluate(float wx, float wz, float currentHeight, float riverDistance,
                             float protectedBank, float ceiling, float regionFade, Sample out) {
            out.reset();
            if (regionFade <= 0.001f) return;
            float dx = wx - x, dz = wz - z;
            float maxR = radius * 1.18f;
            if (dx * dx + dz * dz >= maxR * maxR) return;

            float along = dx * dirX + dz * dirZ;
            float across = -dx * dirZ + dz * dirX;

            switch (kind) {
                case SANDSTONE_PILLARS -> evalPillars(wx, wz, dx, dz, along, across, currentHeight, ceiling, regionFade, out);
                case TEPUI_MESA -> evalTepui(wx, wz, along, across, currentHeight, ceiling, regionFade, out);
                case ALPINE_CIRQUE -> evalCirque(wx, wz, along, across, currentHeight, ceiling, regionFade, out);
                case KARST_CENOTE -> evalCenote(wx, wz, dx, dz, along, across, currentHeight, regionFade, out);
                case TRAVERTINE_TERRACES -> evalTravertine(wx, wz, along, across, currentHeight, regionFade, out);
                case INCISED_GORGE -> evalGorge(wx, wz, dx, dz, currentHeight, riverDistance, protectedBank, ceiling, regionFade, out);
                default -> {}
            }
        }

        private void evalPillars(float wx, float wz, float dx, float dz, float along, float across,
                                 float currentHeight, float ceiling, float fade, Sample out) {
            float r = (float) Math.hypot(dx, dz) / radius;
            float wEnv = smooth(1f - (r + 0.14f * fbm2(wx / 72f, wz / 72f, salt, 1))) * fade;
            if (wEnv <= 0.001f) return;

            // Domain-warped Voronoi joints aligned with tectonic fracture strike produce polygonal sandstone towers.
            float qx = fbm2(wx / 56f, wz / 56f, salt, 2) * 14f;
            float qz = fbm2(wx / 56f, wz / 56f, salt, 3) * 14f;
            float cellScale = 38f;
            float u = (along + qx) / cellScale;
            float v = (across + qz) / cellScale;
            int ix = (int) Math.floor(u), iz = (int) Math.floor(v);
            float f1 = Float.POSITIVE_INFINITY, f2 = Float.POSITIVE_INFINITY;
            int bestCx = ix, bestCz = iz;
            for (int oz = -1; oz <= 1; oz++) {
                for (int ox = -1; ox <= 1; ox++) {
                    int cx = ix + ox, cz = iz + oz;
                    float jx = cx + 0.18f + 0.64f * hash01(salt, cx, cz, 4);
                    float jz = cz + 0.18f + 0.64f * hash01(salt, cx, cz, 5);
                    float d = (float) Math.hypot(u - jx, v - jz);
                    if (d < f1) {
                        f2 = f1;
                        f1 = d;
                        bestCx = cx;
                        bestCz = cz;
                    } else if (d < f2) {
                        f2 = d;
                    }
                }
            }
            float edge = f2 - f1;
            // Central sky-gate massif sits near the wonder origin so one monumental arch pierces the widest tower.
            float centerDist = (float) Math.hypot(dx, dz);
            float gateCore = smooth((34f - centerDist) / 14f);
            float cellHeight = 0.45f + 0.55f * hash01(salt, bestCx, bestCz, 6);
            boolean tallPillar = hash01(salt, bestCx, bestCz, 7) > 0.24f || gateCore > 0.35f;
            float towerMask = Math.max(smooth((edge - 0.09f) / 0.15f), gateCore * 0.96f);
            float ravineCut = -9f * (1f - towerMask) * smooth(wEnv / 0.4f);
            float rise = tallPillar ? (42f + 42f * cellHeight) * towerMask : (12f + 16f * cellHeight) * towerMask;
            if (gateCore > 0.2f) {
                rise = Math.max(rise, (64f + 16f * hash01(salt, 11, 13, 8)) * smooth((36f - centerDist) / 12f));
            }
            float rawFloor = Math.max(seaLevel + 8f, baseHeight - 8f);
            float target = Math.max(rawFloor, currentHeight + ravineCut + rise);
            // Subtle stepped weathering shelves along vertical sandstone faces.
            float delta = (target - currentHeight) * wEnv;
            out.kind = Kind.SANDSTONE_PILLARS;
            out.intensity = wEnv;
            out.heightDelta = softClampDelta(currentHeight, delta, seaLevel + 6f, ceiling);
            out.cliffFace = wEnv > 0.22f && towerMask > 0.08f && towerMask < 0.94f;

            // Natural Tianmen sky-gate piercing cleanly through the central pillar massif.
            if (centerDist < 42f) {
                float gateAlong = along;
                float gateAcross = across;
                if (Math.abs(gateAlong) < 34f && Math.abs(gateAcross) < 16f) {
                    float wNoise = fbm2(wx / 10f, wz / 10f, salt, 9);
                    float halfW = 11.5f + 2.2f * wNoise;
                    float lateral = (gateAcross * gateAcross) / (halfW * halfW);
                    if (lateral < 1f) {
                        float root = (float) Math.sqrt(1f - lateral);
                        float archFloor = Math.max(seaLevel + 16f, baseHeight + 18f) + 2.5f * (1f - root) + 1.2f * wNoise;
                        float archH = (22f + 6f * hash01(salt, 21, 22, 10)) * (0.35f + 0.65f * root);
                        float archTop = archFloor + archH;
                        // Require generous solid rock bridge overhead (~14+ blocks) at the pillar crown.
                        float roof = Math.abs(gateAlong) < 16f ? 14f : -6f;
                        if (currentHeight + out.heightDelta > archTop + 8f || Math.abs(gateAlong) >= 16f) {
                            out.cavity = new CaveGallery.DeepSection(archFloor, archTop, roof, false, false);
                        }
                    }
                }
            }
        }

        private void evalTepui(float wx, float wz, float along, float across,
                               float currentHeight, float ceiling, float fade, Sample out) {
            // Elongated battleship-shaped Precambrian mesa with angular domain-warped escarpments.
            float qx = fbm2(wx / 68f, wz / 68f, salt, 11) * 26f;
            float qz = fbm2(wx / 68f, wz / 68f, salt, 12) * 26f;
            float u = (along + qx) / (radius * 1.12f);
            float v = (across + qz) / (radius * 0.74f);
            float prow = 0.14f * fbm2(u * 2.6f, v * 2.6f, salt, 13);
            float d = (float) Math.hypot(u, v) + prow;
            if (d >= 1.05f) return;

            float env = smooth((1.05f - d) / 0.25f) * fade;
            // Talus apron (0.64..1.05), sheer stepped vertical cliff (0.52..0.64), sculpted labyrinth plateau (< 0.52).
            float talus = smooth((1.02f - d) / 0.38f);
            float cliff = smooth((0.66f - d) / 0.12f);
            // Stepped differential weathering bench partway up the sheer escarpment.
            float bench = 0.08f * smooth((0.63f - d) / 0.03f) * (1f - smooth((0.57f - d) / 0.03f));
            float mesaRise = 56f + 26f * hash01(salt, 31, 32, 14);
            float summitHeight = Math.min(ceiling - 12f, baseHeight + mesaRise);
            // Rain-dissolved shallow labyrinth fissures & moss hummocks across the summit tableland.
            float fissure = 1f - smooth(Math.abs(fbm2(wx / 19f, wz / 19f, salt, 15)) / 0.20f);
            float summitMicro = 3.2f * fbm2(wx / 28f, wz / 28f, salt, 16) - 4.5f * fissure * smooth((0.46f - d) / 0.12f);
            float talusPart = (talus * talus) * 22f;
            float target = currentHeight + talusPart * (1f - cliff) + (summitHeight + summitMicro - currentHeight) * (cliff + bench);

            // Shallow enclosed summit rainwater tarn nestled safely away from the cliff edge.
            float tarnDist = (float) Math.hypot((along - radius * 0.08f) / 28f, (across + radius * 0.05f) / 22f);
            if (d < 0.42f && tarnDist < 1.15f && fade > 0.85f) {
                float tarnLevel = (float) Math.floor(summitHeight - 2.5f);
                if (tarnDist < 0.75f) {
                    float bowl = smooth((0.75f - tarnDist) / 0.35f);
                    target = Math.min(target, tarnLevel - 0.8f - 2.6f * bowl);
                    out.wonderWaterLevel = tarnLevel;
                } else {
                    // Solid raised rock lip enclosing the tarn completely.
                    target = Math.max(target, tarnLevel + 1.8f);
                }
            }

            out.kind = Kind.TEPUI_MESA;
            out.intensity = env;
            out.heightDelta = softClampDelta(currentHeight, (target - currentHeight) * fade, seaLevel + 4f, ceiling);
            out.cliffFace = d > 0.48f && d < 0.74f && fade > 0.25f;
        }

        private void evalCirque(float wx, float wz, float along, float across,
                                float currentHeight, float ceiling, float fade, Sample out) {
            float qx = fbm2(wx / 64f, wz / 64f, salt, 21) * 18f;
            float qz = fbm2(wx / 64f, wz / 64f, salt, 22) * 18f;
            float u = (along + qx) / radius;   // +u opens downhill
            float v = (across + qz) / radius;
            float r = (float) Math.hypot(u, v);
            if (r >= 1.05f) return;

            float env = smooth((1.05f - r) / 0.28f) * fade;
            // Horseshoe amphitheater: high razor-sharp arête crest on the back and flanks (u <= 0.35), open lip downhill.
            float backArc = smooth((0.42f - u) / 0.65f);
            float crestRing = band(r - 0.62f, 0.28f) * backArc;
            // Serrated pyramidal horn peaks & sharp glacial ridges using ridged absolute noise.
            float ridgeA = 1f - Math.abs(fbm2(wx / 38f, wz / 38f, salt, 23));
            float ridgeB = 1f - Math.abs(fbm2(wx / 18f, wz / 18f, salt, 24));
            float horns = (ridgeA * ridgeA * 0.72f + ridgeB * 0.28f);
            float hornRise = (56f + 38f * hash01(salt, 41, 42, 25)) * crestRing * (0.55f + 0.75f * horns);

            // Glacial cirque bowl scoured cleanly inside r < 0.44, holding an enclosed high-altitude tarn.
            float tarnLevel = Math.max(seaLevel + 28f, (float) Math.floor(baseHeight - 3f));
            float bowlDist = (float) Math.hypot((u + 0.08f) / 0.42f, v / 0.40f);
            float target = currentHeight + hornRise;
            if (bowlDist < 1.28f && fade > 0.92f) {
                if (bowlDist < 0.64f) {
                    float scoop = smooth((0.64f - bowlDist) / 0.36f);
                    target = Math.min(target, tarnLevel - 1.4f - 7.5f * scoop);
                    out.wonderWaterLevel = tarnLevel;
                } else {
                    // Closed moraine & bedrock threshold keeping the glacial tarn 360-degree contained.
                    float rimBlend = smooth((1.28f - bowlDist) / 0.46f);
                    target = Math.max(target, lerp(target, tarnLevel + 4.5f, rimBlend));
                }
            }

            out.kind = Kind.ALPINE_CIRQUE;
            out.intensity = env;
            out.heightDelta = softClampDelta(currentHeight, (target - currentHeight) * fade, seaLevel + 10f, ceiling);
            out.cliffFace = env > 0.25f && (crestRing > 0.32f || bowlDist > 0.74f && bowlDist < 1.05f);
        }

        private void evalCenote(float wx, float wz, float dx, float dz, float along, float across,
                                float currentHeight, float fade, Sample out) {
            float dist = (float) Math.hypot(dx, dz);
            if (dist >= radius) return;
            float env = smooth(1f - dist / radius) * fade;
            if (env <= 0.001f || fade < 0.42f) return;

            float w1 = fbm2(wx / 16f, wz / 16f, salt, 31);
            float w2 = fbm2(wx / 7f, wz / 7f, salt, 32);
            float skyRadius = (18f + 5f * hash01(salt, 51, 52, 33)) * (1f + 0.16f * w1 + 0.06f * w2);
            float vaultRadius = skyRadius * 1.62f;
            float poolY = Math.min(seaLevel, (float) Math.floor(baseHeight - 16f));
            poolY = Math.max(seaLevel - 6f, poolY);
            float floorDepth = 11f + 4f * hash01(salt, 53, 54, 34);

            // Gently cup the outer karst rim toward the vertical sinkhole edge.
            float rimCup = smooth((vaultRadius + 16f - dist) / 24f) * (1f - smooth((skyRadius - dist) / 6f));
            float heightDelta = -3.8f * rimCup * fade;

            out.kind = Kind.KARST_CENOTE;
            out.intensity = env;
            out.heightDelta = heightDelta;
            out.cliffFace = dist < vaultRadius + 8f && dist > skyRadius - 4f;
            out.cenoteRim = dist >= skyRadius - 3.5f && dist <= skyRadius + 7.5f;

            if (dist < vaultRadius + 4f) {
                float lateral = dist / vaultRadius;
                float root = (float) Math.sqrt(Math.max(0, 1f - lateral * lateral));
                float cavernFloor = poolY - floorDepth * (0.28f + 0.72f * root) + 1.4f * w1;

                // Walkable curved stone ledge spiraling gently from rim to water edge on the +dir flank.
                float ang = (float) Math.atan2(across, along); // -PI..PI
                float ledgePathR = skyRadius + 3.2f;
                float ledgeBand = Math.abs(dist - ledgePathR);
                if (ang >= -0.25f && ang <= 2.35f && ledgeBand < 3.6f) {
                    float t = Math.clamp((ang + 0.25f) / 2.60f, 0, 1);
                    float ledgeY = lerp(baseHeight - 1f, poolY + 1.4f, smooth(t));
                    float ledgeW = smooth(1f - ledgeBand / 3.6f);
                    cavernFloor = Math.max(cavernFloor, lerp(cavernFloor, ledgeY, ledgeW));
                }

                // Inside the skylight aperture, roof = -12 pierces cleanly into open daylight sky.
                // Under the overhanging karst collar, roof = 5.5..9 leaves a real dramatic limestone overhang!
                float overhangFrac = Math.clamp((dist - skyRadius) / Math.max(6f, vaultRadius - skyRadius), 0, 1);
                float roof = dist <= skyRadius ? -12f : 4.5f + 5.5f * smooth(overhangFrac);
                float ceilingY = dist <= skyRadius
                        ? currentHeight + 10f
                        : Math.min(currentHeight - roof, poolY + 16f + 12f * (1f - overhangFrac) + 1.8f * w1);

                if (ceilingY > cavernFloor + 2.0f) {
                    out.cavity = new CaveGallery.DeepSection(cavernFloor, ceilingY, roof, false, false);
                    if (cavernFloor < poolY - 0.2f && dist < vaultRadius - 2.5f) {
                        out.wonderWaterLevel = poolY;
                    }
                }
            }
        }

        private void evalTravertine(float wx, float wz, float along, float across,
                                    float currentHeight, float fade, Sample out) {
            float u = along / radius;      // -1 (uphill) .. +1 (downhill)
            float v = across / (radius * 0.82f);
            float r = (float) Math.hypot(u, v);
            if (r >= 1.0f) return;

            float env = smooth((1.0f - r) / 0.26f) * fade;
            if (env <= 0.01f) return;

            // Warped crescent contours stepping smoothly downhill in 2-block travertine rimstone tiers.
            float warp = 0.24f * fbm2(wx / 22f, wz / 22f, salt, 41) + 0.08f * fbm2(wx / 9f, wz / 9f, salt, 42);
            float progress = (u + 0.85f) * 0.52f + 0.22f * v * v + warp; // ~0 at top spring, ~1 at foot
            int tiers = 8;
            float scaled = progress * tiers;
            int tier = Math.clamp((int) Math.floor(scaled), 0, tiers - 1);
            float frac = scaled - tier;
            float topY = (float) Math.floor(baseHeight + 8f);
            float poolY = Math.max(seaLevel + 3f, topY - tier * 2f);

            boolean insidePools = r < 0.72f && Math.abs(v) < 0.68f && env > 0.88f
                    && progress >= 0.04f && progress < 0.94f;
            float terraceY;
            if (insidePools && frac >= 0.14f && frac <= 0.74f) {
                // Calm 1-block-deep travertine basin enclosed on every side by a solid calcite rim dam.
                terraceY = poolY - 1.45f;
                out.wonderWaterLevel = poolY;
            } else {
                // Raised gleaming calcite rimstone dam wall (>= poolY + 1.75) containing the basin water cleanly.
                terraceY = poolY + 1.75f;
                out.terraceRim = true;
            }
            float target = lerp(currentHeight, terraceY, env);
            out.kind = Kind.TRAVERTINE_TERRACES;
            out.intensity = env;
            out.heightDelta = target - currentHeight;
            out.cliffFace = env > 0.35f;
        }

        private void evalGorge(float wx, float wz, float dx, float dz, float currentHeight,
                               float riverDistance, float protectedBank, float ceiling, float fade, Sample out) {
            float dist = (float) Math.hypot(dx, dz);
            if (dist >= radius || !Float.isFinite(riverDistance)) return;
            // Strictly preserve the routed riverbed and inner bank lip; only sculpt dry flanking canyon walls!
            float wallStart = Math.max(18f, protectedBank * 0.58f);
            if (riverDistance <= wallStart) return;

            float env = smooth(1f - dist / radius) * fade;
            float wallRamp = smooth((riverDistance - wallStart) / 28f);
            float wallFade = smooth((150f - riverDistance) / 68f);
            float canyonMask = env * wallRamp * wallFade;
            if (canyonMask <= 0.001f) return;

            float w = fbm2(wx / 44f, wz / 44f, salt, 51);
            float rise = (32f + 26f * hash01(salt, 61, 62, 52)) * (0.82f + 0.28f * w);
            // Stepped horizontal sedimentary canyon benches (Colorado / Antelope Canyon terraces).
            float rawStep = rise * wallRamp;
            float stepped = rawStep + 2.4f * (float) Math.sin(rawStep * 0.42f);
            float delta = stepped * env * wallFade;

            out.kind = Kind.INCISED_GORGE;
            out.intensity = canyonMask;
            out.heightDelta = softClampDelta(currentHeight, delta, seaLevel + 4f, ceiling);
            out.cliffFace = canyonMask > 0.18f && riverDistance < wallStart + 62f;
        }

        private static float softClampDelta(float base, float delta, float floorLimit, float ceiling) {
            float room = delta >= 0 ? ceiling - base : base - floorLimit;
            if (room <= 0) return 0;
            return room * (float) Math.tanh(delta / room);
        }
    }

    private record Candidate(Site site, double score) {}

    GeologicalWonders(int size, int spacing, int ox, int oz, float sea, int seed, float[] bed,
                      boolean[] land, int[] lake, int[] water, byte[] mountains, boolean[] volcanic,
                      float[] carbonate, float[] temperature, float[] moisture, LivingRegions livingRegions) {
        Map<Long, Candidate> best = new HashMap<>();
        int clearRadius = Math.max(2, Math.round(160f / spacing));
        int centerX = ox + (size / 2) * spacing, centerZ = oz + (size / 2) * spacing;
        for (int j = clearRadius; j < size - clearRadius; j++) {
            for (int i = clearRadius; i < size - clearRadius; i++) {
                int n = j * size + i;
                int wet = water[n];
                if (!land[n] || wet < 0 || lake[n] >= 0 || (volcanic != null && volcanic[n])) continue;
                if (!land[n - 1] || !land[n + 1] || !land[n - size] || !land[n + size]) continue;
                // Keep all wonders safely clear of lakes and their spill saddles.
                boolean nearLake = false;
                for (int dz = -clearRadius; dz <= clearRadius && !nearLake; dz++) {
                    for (int dx = -clearRadius; dx <= clearRadius; dx++) {
                        int k = (j + dz) * size + (i + dx);
                        if (!land[k] || lake[k] >= 0 || (volcanic != null && volcanic[k])) {
                            nearLake = true;
                            break;
                        }
                    }
                }
                if (nearLake) continue;

                float bankDistance = (float) Math.hypot(i - wet % size, j - wet / size) * spacing;
                float gx = (bed[n + 1] - bed[n - 1]) / (2f * spacing);
                float gz = (bed[n + size] - bed[n - size]) / (2f * spacing);
                float grade = (float) Math.hypot(gx, gz);
                float h = bed[n];
                float carb = carbonate != null ? carbonate[n] : 0.5f;
                float temp = temperature != null ? temperature[n] : 0.2f;
                float moist = moisture != null ? moisture[n] : 0.1f;
                boolean isMountain = mountains != null && mountains[n] != 0;

                int x = ox + i * spacing, z = oz + j * spacing;
                // Leave the immediate continental heart open for peaceful early exploration; wonders reward venturing out.
                if (Math.hypot(x - centerX, z - centerZ) < 900) continue;
                // Keep wonder sites cleanly outside LivingRegions so settlement plains and wonder geometry never clip each other.
                if (livingRegions != null) {
                    var region = livingRegions.at(x, z);
                    if (region != null && region.weight(x, z) > 0.25f) continue;
                }
                int sx = Math.floorDiv(x, PITCH), sz = Math.floorDiv(z, PITCH);
                long key = key(sx, sz);
                float tx = (sx + 0.26f + 0.48f * random(seed, sx, sz, 1)) * PITCH;
                float tz = (sz + 0.26f + 0.48f * random(seed, sx, sz, 2)) * PITCH;
                double offset = Math.hypot(x - tx, z - tz);
                if (offset > 920) continue;

                // Pick the most geomorphologically authentic wonder for this exact landscape setting.
                float effectiveTemp = temp - Math.max(0, h - sea - 24) * 0.0038f;
                Kind kind = Kind.NONE;
                float radius = 170;
                double fitness = 1e9;
                if (bankDistance <= 56 && h >= sea + 32 && h <= sea + 112 && grade >= 0.08f) {
                    kind = Kind.INCISED_GORGE;
                    radius = 190 + 55 * random(seed, sx, sz, 3);
                    fitness = offset * 0.05 + Math.abs(h - (sea + 58)) * 0.35 - grade * 135 - 18;
                } else if (bankDistance >= 105 && ((isMountain && h >= sea + 52) || (h >= sea + 72 && effectiveTemp < 0.25f))) {
                    kind = Kind.ALPINE_CIRQUE;
                    radius = 180 + 52 * random(seed, sx, sz, 3);
                    fitness = offset * 0.045 + Math.abs(h - (sea + 88)) * 0.28 + effectiveTemp * 22 - 46;
                } else if (bankDistance >= 135 && carb >= 0.56f && h >= sea + 20 && h <= sea + 66 && grade <= 0.22f && moist > -0.25f && effectiveTemp > 0.24f) {
                    kind = Kind.KARST_CENOTE;
                    radius = 78 + 24 * random(seed, sx, sz, 3);
                    fitness = offset * 0.055 + grade * 90 - carb * 40 + Math.abs(h - (sea + 36)) * 0.35 - 26;
                } else if (bankDistance >= 120 && carb >= 0.60f && h >= sea + 18 && h <= sea + 56 && grade >= 0.10f && grade <= 0.24f && moist > -0.10f && effectiveTemp > 0.22f) {
                    kind = Kind.TRAVERTINE_TERRACES;
                    radius = 88 + 26 * random(seed, sx, sz, 3);
                    fitness = offset * 0.055 + Math.abs(grade - 0.15f) * 125 - carb * 32 - 14;
                } else if (bankDistance >= 140 && h >= sea + 36 && h <= sea + 108 && grade >= 0.05f) {
                    boolean pillars = carb < 0.66f && moist > -0.25f && random(seed, sx, sz, 4) < 0.58f;
                    kind = pillars ? Kind.SANDSTONE_PILLARS : Kind.TEPUI_MESA;
                    radius = (pillars ? 160 : 175) + 48 * random(seed, sx, sz, 3);
                    fitness = offset * 0.05 + Math.abs(h - (sea + 60)) * 0.28 - grade * 55 - 24;
                }
                if (kind == Kind.NONE) continue;
                if (best.containsKey(key) && fitness >= best.get(key).score) continue;

                float dirX, dirZ;
                if (grade > 0.005f) {
                    // Point downhill along the basin gradient.
                    dirX = -gx / grade;
                    dirZ = -gz / grade;
                } else {
                    double ang = random(seed, sx, sz, 5) * Math.PI * 2;
                    dirX = (float) Math.cos(ang);
                    dirZ = (float) Math.sin(ang);
                }
                int salt = seed ^ sx * 73428767 ^ sz * 912931 ^ kind.ordinal() * 0x51A7;
                best.put(key, new Candidate(
                        new Site(x, z, h, radius, dirX, dirZ, carb, temp, moist, sea, salt, kind), fitness));
            }
        }

        var sorted = new ArrayList<>(best.values());
        sorted.sort(Comparator.comparingDouble(Candidate::score)
                .thenComparingInt(c -> c.site.x)
                .thenComparingInt(c -> c.site.z));
        var kept = new HashMap<Long, Site>();
        for (var c : sorted) {
            var site = c.site;
            int sx = Math.floorDiv(site.x, PITCH), sz = Math.floorDiv(site.z, PITCH);
            boolean spaced = true;
            for (int j = -1; j <= 1 && spaced; j++) {
                for (int i = -1; i <= 1; i++) {
                    var other = kept.get(key(sx + i, sz + j));
                    if (other != null && Math.hypot(other.x - site.x, other.z - site.z) < Math.max(1350, other.radius + site.radius + 320)) {
                        spaced = false;
                        break;
                    }
                }
            }
            if (spaced) kept.put(key(sx, sz), site);
        }
        keys = kept.keySet().stream().mapToLong(Long::longValue).sorted().toArray();
        sites = Arrays.stream(keys).mapToObj(kept::get).toList();
    }

    public List<Site> all() { return sites; }

    public Site at(float x, float z) {
        if (keys.length == 0) return null;
        int sx = Math.floorDiv((int) Math.floor(x), PITCH), sz = Math.floorDiv((int) Math.floor(z), PITCH);
        int nx = Math.floorMod((int) Math.floor(x), PITCH) < PITCH / 2 ? -1 : 1;
        int nz = Math.floorMod((int) Math.floor(z), PITCH) < PITCH / 2 ? -1 : 1;
        for (int dz = 0; dz < 2; dz++) {
            for (int dx = 0; dx < 2; dx++) {
                int k = Arrays.binarySearch(keys, key(sx + nx * dx, sz + nz * dz));
                if (k >= 0 && sites.get(k).weight(x, z) > 0) return sites.get(k);
            }
        }
        return null;
    }

    private static long key(int x, int z) { return ((long) x << 32) ^ Integer.toUnsignedLong(z); }

    private static float random(int seed, int x, int z, int salt) {
        long n = ((long) seed + salt * 0x632be59bL) ^ x * 0x9e3779b97f4a7c15L ^ z * 0xc2b2ae3d27d4eb4fL;
        n = (n ^ (n >>> 30)) * 0xbf58476d1ce4e5b9L;
        n = (n ^ (n >>> 27)) * 0x94d049bb133111ebL;
        return ((n ^ (n >>> 31)) >>> 40) * 0x1.0p-24f;
    }

    private static float hash01(int seed, int x, int z, int lane) {
        int v = seed ^ x * 0x7feb352d ^ z * 0x846ca68b ^ lane * 0x9e3779b9;
        v = (v ^ (v >>> 16)) * 0x7feb352d;
        v = (v ^ (v >>> 15)) * 0x846ca68b;
        return ((v ^ (v >>> 16)) >>> 8) / 16777216f;
    }

    private static float fbm2(float x, float z, int seed, int lane) {
        return 0.67f * noise2(x, z, seed, lane) + 0.33f * noise2(x * 2.07f + 1.9f, z * 2.07f - 1.3f, seed, lane + 37);
    }

    private static float noise2(float x, float z, int seed, int lane) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        float fx = smooth(x - ix), fz = smooth(z - iz);
        float a = 2f * hash01(seed, ix, iz, lane) - 1f;
        float b = 2f * hash01(seed, ix + 1, iz, lane) - 1f;
        float c = 2f * hash01(seed, ix, iz + 1, lane) - 1f;
        float d = 2f * hash01(seed, ix + 1, iz + 1, lane) - 1f;
        return a + (b - a) * fx + (c - a + (a - b - c + d) * fx) * fz;
    }

    private static float band(float distance, float width) { return smooth(1f - Math.abs(distance) / width); }
    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    private static float smooth(float t) { t = Math.clamp(t, 0, 1); return t * t * (3 - 2 * t); }
}

