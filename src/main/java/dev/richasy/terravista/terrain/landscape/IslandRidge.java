package dev.richasy.terravista.terrain.landscape;

import java.util.ArrayList;
import java.util.SplittableRandom;

/** A divide with descending side ridges. Coordinates are fractions of the island's two axes. */
final class IslandRidge {
    private record Crest(float x, float z, float height, float width) {}

    private record Segment(Crest start, Crest end, float dx, float dz, float inverseLengthSquared) {
        Segment(Crest start, Crest end) {
            this(start, end, end.x - start.x, end.z - start.z,
                    1 / (square(end.x - start.x) + square(end.z - start.z)));
        }

        float flank(float x, float z) {
            float t = Math.clamp(((x - start.x) * dx + (z - start.z) * dz) * inverseLengthSquared, 0, 1);
            float across = x - (start.x + dx * t);
            float down = z - (start.z + dz * t);
            float width = start.width + t * (end.width - start.width);
            float distanceSquared = square(across) + square(down);
            if (distanceSquared >= square(width)) return 0;
            float crestHeight = start.height + t * (end.height - start.height);
            // Round low shoulders over a broader band than the exposed summit. The outside
            // of either flank still runs into the same zero-gradient apron at its foot.
            float rounding = 0.02f + 0.12f * square(1 - Math.min(1, crestHeight));
            float relativeDistance = distanceSquared / square(width);
            float distance = (float) Math.sqrt(relativeDistance + square(rounding) * (1 - relativeDistance));
            return crestHeight * square(1 - distance);
        }
    }

    private final Segment[] segments;

    IslandRidge(SplittableRandom random) {
        var ridges = new ArrayList<Segment>();
        int count = random.nextInt(2, 4);
        int highest = random.nextInt(count);
        Crest previous = null;
        for (int i = 0; i < count; i++) {
            float x = -0.47f + i * 0.96f / (count - 1) + random.nextFloat(-0.14f, 0.14f);
            float z = random.nextFloat(-0.24f, 0.26f);
            var summit = new Crest(x, z, i == highest ? 1.14f : random.nextFloat(0.55f, 0.82f),
                    random.nextFloat(0.45f, 0.63f));
            if (previous != null) {
                float t = random.nextFloat(0.36f, 0.66f);
                var pass = new Crest(previous.x + t * (x - previous.x),
                        previous.z + t * (z - previous.z) + random.nextFloat(-0.12f, 0.12f),
                        Math.min(previous.height, summit.height) * random.nextFloat(0.49f, 0.76f), 0.40f);
                ridges.add(new Segment(previous, pass));
                ridges.add(new Segment(pass, summit));
            }
            int longSide = random.nextBoolean() ? 1 : -1;
            for (int side = -1; side <= 1; side += 2) {
                float drift = random.nextFloat(-0.24f, 0.24f);
                float reach = side == longSide ? 1.24f : 0.76f;
                var shoulder = new Crest(x + drift, z + side * reach * random.nextFloat(0.17f, 0.34f),
                        summit.height * random.nextFloat(0.46f, 0.70f), random.nextFloat(0.22f, 0.35f));
                var foot = new Crest(shoulder.x + drift * 0.65f + random.nextFloat(-0.12f, 0.12f),
                        shoulder.z + side * random.nextFloat(0.24f, 0.41f), random.nextFloat(0.04f, 0.12f), 0.26f);
                ridges.add(new Segment(summit, shoulder));
                ridges.add(new Segment(shoulder, foot));
                if (side == longSide) {
                    float spread = drift > 0 ? -0.22f : 0.22f;
                    var toe = new Crest(shoulder.x + spread, shoulder.z + side * 0.22f, 0.10f, 0.24f);
                    ridges.add(new Segment(shoulder, toe));
                }
            }
            previous = summit;
        }
        segments = ridges.toArray(Segment[]::new);
    }

    float height(float x, float z) {
        float height = 0;
        for (var segment : segments) height = Math.max(height, segment.flank(x, z));
        return height;
    }

    private static float square(float x) { return x * x; }
}
