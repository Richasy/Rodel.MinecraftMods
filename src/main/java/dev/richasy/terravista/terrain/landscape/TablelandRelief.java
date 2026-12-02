package dev.richasy.terravista.terrain.landscape;

/**
 * Continent-scale regional tablelands and karst mesas.
 * Produces crisp flat-topped benches and occasional two-tier mesas that yield cleanly
 * to routed river valleys, overflow lakes, mountain cores and lowland living regions.
 */
public final class TablelandRelief {
    public static final class Sample {
        public float heightDelta;
        public float topWeight;
        public float cliffStrength;
        public float province;

        public void reset() {
            heightDelta = 0;
            topWeight = 0;
            cliffStrength = 0;
            province = 0;
        }
    }

    private final int seed;

    public TablelandRelief(int seed) {
        this.seed = seed;
    }

    public void evaluate(float x, float z, float continentality, float mountainWeight,
                         float livingRegionWeight, float riverDistance, float protectedBanks,
                         float lakeClearance, float baseHeight, float seaY, float ceiling,
                         Sample out) {
        out.reset();
        if (baseHeight <= seaY + 4f || continentality < 0.08f) return;

        float rawProvince = fbm01(x / 820f, z / 820f, seed ^ 0x2A71C531, 2);
        out.province = rawProvince;
        // Confine regional tablelands to ~14-18% of inland continental area so lowlands stay dominant.
        float provMask = smooth((rawProvince - 0.57f) / 0.16f);
        if (provMask <= 0.001f) return;

        float inlandMask = smooth((continentality - 0.08f) / 0.18f);
        float nonMountain = 1f - smooth((mountainWeight - 0.22f) / 0.32f);
        float nonSettlement = 1f - smooth((livingRegionWeight - 0.24f) / 0.44f);
        float lakeMask = smooth((lakeClearance - 26f) / 44f);
        float envelope = provMask * inlandMask * nonMountain * nonSettlement * lakeMask;
        if (envelope <= 0.001f) return;

        // Pull tablelands smoothly down approaching routed river channels so rivers carve dramatic mesa canyons.
        float riverMask = Float.isFinite(riverDistance)
                ? smooth((riverDistance - Math.max(22f, protectedBanks * 0.58f)) / 42f)
                : 1f;
        if (riverMask <= 0.001f) return;

        // Domain-warped mesa silhouette with crisp canyon indentations.
        float wx = x + (fbm01(x / 92f, z / 92f, seed ^ 0x13D49F25, 2) - 0.5f) * 44f;
        float wz = z + (fbm01(x / 92f, z / 92f, seed ^ 0x4E82A77B, 2) - 0.5f) * 44f;
        float frac = fbm01(wx / 196f, wz / 196f, seed ^ 0x5B93E117, 3);

        // Combine regional presence + local fracture + river pull-down into a continuous signed mask.
        float mesaSignal = (rawProvince - 0.56f) * 1.65f + (frac - 0.45f) * 0.92f - (1f - riverMask) * 0.65f;
        if (mesaSignal <= -0.08f) return;

        // Tier 1: gentle talus foot -> crisp escarpment cliff -> nearly flat summit bench.
        float tier1 = benchSpline(mesaSignal, -0.06f, 0.02f, 0.11f, 0.24f);
        if (tier1 <= 0.001f) return;

        float cliff1 = cliffBell(mesaSignal, 0.015f, 0.125f);
        float top1 = smooth((mesaSignal - 0.115f) / 0.055f);

        // Tier 2: occasional nested upper tableland crown inside strong tableland cores.
        float crownSignal = mesaSignal - 0.25f + (fbm01(wx / 132f, wz / 132f, seed ^ 0x39A86D4F, 2) - 0.52f) * 0.42f;
        float tier2 = crownSignal > -0.05f ? benchSpline(crownSignal, -0.04f, 0.03f, 0.11f, 0.22f) : 0f;
        float cliff2 = crownSignal > -0.02f ? cliffBell(crownSignal, 0.025f, 0.12f) : 0f;

        float benchHeight = 14f + 13f * fbm01(x / 340f, z / 340f, seed ^ 0x71C3B90D, 2);
        float crownHeight = 8f + 7f * fbm01((x + 413f) / 340f, (z - 271f) / 340f, seed ^ 0x71C3B90D, 2);
        float capWave = (fbm01(x / 64f, z / 64f, seed ^ 0x62F104C9, 2) - 0.5f) * 2.4f * top1;

        float rawDelta = envelope * (tier1 * benchHeight + tier2 * crownHeight + capWave);
        float room = Math.max(0f, ceiling - baseHeight);
        if (room <= 1f || rawDelta <= 0.05f) return;

        out.heightDelta = room * (float) Math.tanh(rawDelta / room);
        out.topWeight = Math.clamp(top1 * envelope, 0f, 1f);
        out.cliffStrength = Math.clamp(Math.max(cliff1, cliff2 * 0.9f) * envelope * riverMask, 0f, 1f);
    }

    private static float benchSpline(float v, float a, float b, float c, float d) {
        if (v <= a) return 0f;
        if (v < b) return 0.14f * smooth((v - a) / (b - a));
        if (v < c) return 0.14f + 0.78f * smooth((v - b) / (c - b));
        if (v < d) return 0.92f + 0.08f * smooth((v - c) / (d - c));
        return 1f;
    }

    private static float cliffBell(float v, float lo, float hi) {
        if (v <= lo || v >= hi) return 0f;
        float mid = 0.5f * (lo + hi);
        float half = 0.5f * (hi - lo);
        float d = Math.abs(v - mid) / Math.max(0.001f, half);
        return smooth(1f - d);
    }

    private static float fbm01(float x, float z, int seed, int octaves) {
        float sum = 0f, amp = 1f, total = 0f, freq = 1f;
        for (int o = 0; o < octaves; o++) {
            sum += valueNoise(x * freq + o * 17.3f, z * freq - o * 11.7f, seed ^ (o * 0x9E3779B9)) * amp;
            total += amp;
            amp *= 0.5f;
            freq *= 2.03f;
        }
        return sum / total;
    }

    private static float valueNoise(float x, float z, int seed) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        float fx = quintic(x - ix), fz = quintic(z - iz);
        float a = hash01(seed, ix, iz);
        float b = hash01(seed, ix + 1, iz);
        float c = hash01(seed, ix, iz + 1);
        float d = hash01(seed, ix + 1, iz + 1);
        return a + (b - a) * fx + (c - a + (a - b - c + d) * fx) * fz;
    }

    private static float hash01(int seed, int x, int z) {
        int v = seed ^ x * 0x7FEB352D ^ z * 0x846CA68B;
        v = (v ^ (v >>> 16)) * 0x7FEB352D;
        v = (v ^ (v >>> 15)) * 0x846CA68B;
        return ((v ^ (v >>> 16)) >>> 8) / 16777216f;
    }

    private static float quintic(float t) {
        return t * t * t * (t * (t * 6f - 15f) + 10f);
    }

    private static float smooth(float t) {
        t = Math.clamp(t, 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
