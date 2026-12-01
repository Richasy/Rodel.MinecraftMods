package dev.richasy.terravista.terrain.landscape;

public record CaveMouth(float x, float y, float z, float dx, float dz, float radius, boolean ruins, int seed,
                        float approachY, boolean bedded) {
    public CaveMouth(float x, float y, float z, float dx, float dz, float radius, boolean ruins, int seed, float approachY) {
        this(x, y, z, dx, dz, radius, ruins, seed, approachY, false);
    }
    public CaveMouth(float x, float y, float z, float dx, float dz, float radius, boolean ruins, int seed) {
        this(x, y, z, dx, dz, radius, ruins, seed, y - 3);
    }
    public float forward(float bx, float bz) { return (bx - x) * dx + (bz - z) * dz; }
    public float side(float bx, float bz) { return -(bx - x) * dz + (bz - z) * dx; }
    public float axis(float forward) {
        float t = Math.clamp(forward / 24, 0, 1);
        return y - forward * (forward < 0 ? 0.08f : 0.18f) - 3 * t * t * (3 - 2 * t);
    }
    public int floor(float forward) {
        float target = axis(-10) - 2.5f;
        if (forward < -10) {
            float t = Math.clamp((forward + 18) / 8, 0, 1);
            return (int) Math.floor(approachY + (target - approachY) * t);
        }
        return (int) Math.floor(axis(forward) - 2.5f);
    }

    public CaveMouth shifted(float delta) {
        return new CaveMouth(x, y + delta, z, dx, dz, radius, ruins, seed, approachY + delta, bedded);
    }

    public boolean protectsVegetation(float bx, float bz) {
        if (bedded) {
            float t = forward(bx, bz), s = side(bx, bz);
            return t > -26 && t < 15 && Math.abs(s) < 10 + 2 * weather(s * 0.4f, t * 0.3f);
        }
        return Math.abs(side(bx, bz)) < 14 && forward(bx, bz) > -26 && forward(bx, bz) < 16;
    }

    public boolean doorway(float bx, int by, float bz) {
        float t = forward(bx, bz);
        return t >= -18 && t <= 8 && Math.abs(side(bx, bz)) < 1.9f
                && by > floor(t) && by <= floor(t) + 3
                && (by < floor(t) + 3 || Math.abs(side(bx, bz)) < 1.15f || t < -3);
    }

    public boolean walkwayFloor(float bx, int by, float bz) {
        float t = forward(bx, bz);
        return t >= -18 && t <= 8 && Math.abs(side(bx, bz)) < 2.1f && by == floor(t);
    }

    public boolean rock(float bx, int by, float bz) {
        float s = side(bx, bz), t = forward(bx, bz), h = by - y;
        if (bedded) return h >= -4 && h <= ledgeTop(s, t);
        h += (weather(s * 0.6f, t * 0.6f) - 0.5f) * 2;
        float threshold = 0.76f + weather(s * 0.8f + h * 0.4f, t - h * 0.2f) * 0.35f;
        return ellipsoid(s + 0.8f, t - 3.5f, h + 0.4f, 5.7f, 5.8f, 2.8f) < threshold
                || ellipsoid(s + 4.2f, t - 0.2f, h + 0.7f, 2.9f, 4.2f, 2.1f) < threshold
                || ellipsoid(s - 3.8f, t - 4.2f, h - 0.2f, 3.1f, 3.9f, 3.1f) < threshold
                || ellipsoid(s - 0.6f, t - 7, h - 0.4f, 3.8f, 3.6f, 2.8f) < threshold;
    }

    public float erosion(float bx, float bz) {
        float s = side(bx, bz), t = forward(bx, bz);
        if (bedded) {
            float axis = talusAxis(t);
            float width = 3.2f + Math.clamp(-t * 0.13f, 0, 3.5f);
            float chute = Math.max(0, 1 - Math.abs(s - axis) / width);
            float run = Math.clamp((t + 37) / 22, 0, 1) * Math.clamp((9 - t) / 8, 0, 1);
            float toe = Math.max(0, 1 - Math.abs(s + handed() * 4) / 5)
                    * Math.max(0, 1 - Math.abs(t - 1) / 7);
            return Math.max(chute * run, toe * 0.8f) * (0.45f + 0.55f * weather(s * 0.77f, t * 0.71f));
        }
        float fan = Math.max(0, 1 - s * s / 169 - (t + 5) * (t + 5) / 289);
        return fan * (0.55f + 0.45f * weather(s, t));
    }

    // A dipping, jointed bed follows the hillside across the opening; its exposed front is not a dome.
    public float ledgeTop(float s, float t) {
        float u = s * handed(), w = radius + 1.5f;
        float span = w * 1.65f + weather(3, -17) * 3;
        float front = 0.5f - u * (0.22f + 0.24f * weather(9, 2)) + Math.abs(u) * 0.14f
                + (weather(u * 0.7f, 1) - 0.5f) * 3;
        float depth = t - front;
        if (depth < 0 || depth > 12 || u < -w - 2 || u > span) return Float.NEGATIVE_INFINITY;
        float tip = Math.min(Math.min(u + w + 2, span - u), Math.min(depth, 12 - depth));
        float seam = weather(0.55f * u + 4, t + 0.25f * u);
        return 1.25f + u * 0.10f + depth * 0.12f + (seam - 0.5f) * 1.9f
                - 1.5f * Math.max(0, 1 - tip / 2.5f)
                - (Math.abs(u - w * 1.12f + depth * 0.22f) < 0.8f ? 1.8f : 0);
    }

    private float handed() { return (seed & 64) == 0 ? 1 : -1; }

    private float talusAxis(float t) {
        return handed() * (3 + Math.clamp(-t * 0.12f, 0, 4))
                + (weather(-11, t * 0.42f) - 0.5f) * 3.5f;
    }

    public float weather(float s, float t) {
        int x = (int) Math.floor(s / 3), z = (int) Math.floor(t / 3);
        float fx = s / 3 - x, fz = t / 3 - z;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        float a = hash(x, z), b = hash(x + 1, z), c = hash(x, z + 1), d = hash(x + 1, z + 1);
        return (a + (b - a) * fx) * (1 - fz) + (c + (d - c) * fx) * fz;
    }

    private float hash(int x, int z) {
        int value = seed ^ x * 73428767 ^ z * 912931;
        value ^= value >>> 16;
        value *= 0x7feb352d;
        value ^= value >>> 15;
        return (value >>> 8 & 65535) / 65535f;
    }

    private static float ellipsoid(float s, float t, float h, float rs, float rt, float rh) {
        return s * s / (rs * rs) + t * t / (rt * rt) + h * h / (rh * rh);
    }
}
