package dev.richasy.terravista.upstream.world.worldgen.cell.heightmap;

import dev.richasy.terravista.terrain.landscape.DrainageBasin;
import dev.richasy.terravista.upstream.world.worldgen.noise.module.Noise;
import dev.richasy.terravista.upstream.world.worldgen.noise.module.Noises;

/** Mesoscale relief inside an existing mountain belt; never an input to water routing. */
final class MountainRelief {
    static final class Face {
        float exposure;
    }

    private final Noise spurs, forks, passes;
    private final Noise fluteDetail, weathering;
    private final float sea, ceiling, banks;
    private final boolean gradedFlanks;

    MountainRelief(long seed, Levels levels, float protectedBanks, int version) {
        int salt = Long.hashCode(seed);
        gradedFlanks = version >= 2;
        spurs = Noises.simplex(salt ^ 0x375abe91, gradedFlanks ? 192 : 128, 1);
        forks = Noises.simplex(salt ^ 0x52d63a0b, gradedFlanks ? 84 : 58, 1);
        passes = Noises.simplex(salt ^ 0x6ab184cd, 248, 2);
        fluteDetail = Noises.simplex(salt ^ 0x24E17C93, 62, 2);
        weathering = Noises.simplex(salt ^ 0x79C2B31D, 46, 1);
        sea = levels.waterY;
        ceiling = levels.worldHeight - 40;
        banks = protectedBanks;
    }

    float detail(DrainageBasin basin, DrainageBasin.Sample s, float x, float z, float fine,
                 float oldDetail, Face face) {
        float envelope = s.mountainWeight * smooth((s.localRelief - 22) / 46)
                * smooth((Math.min(s.height, fine) - sea - 22) / 40)
                * smooth((s.terrainPosition + 0.65f) / 0.55f);
        if (envelope <= 0 || Float.isFinite(s.lakeLevel)) return oldDetail;
        float dry = basin.lakeClearance(x, z, Math.min(s.waterDistance - 40, s.riverDistance - banks));
        envelope *= smooth(dry / 72);
        if (envelope <= 0) return oldDetail;

        float w = basin.groundHeight(x-96, z), e = basin.groundHeight(x+96, z);
        float n = basin.groundHeight(x, z-96), so = basin.groundHeight(x, z+96);
        float nw = basin.groundHeight(x-68, z-68), se = basin.groundHeight(x+68, z+68);
        float ne = basin.groundHeight(x+68, z-68), sw = basin.groundHeight(x-68, z+68);
        float opposite = Math.min(Math.min(Math.max(w,e), Math.max(n,so)), Math.min(Math.max(nw,se), Math.max(ne,sw)));
        float crest = smooth((s.height - opposite - 1) / 19);
        float gx = (e-w + 0.7071f*(se-nw+ne-sw)) / 384;
        float gz = (so-n + 0.7071f*(se-nw+sw-ne)) / 384;
        float grade2 = gx*gx + gz*gz;

        // Project toward a common elevation along the local ascent. On a planar flank this
        // contracts the sampling domain *along* the fall line, leaving long downhill ribs.
        float t = (sea + 92 - s.height) / (0.023f + grade2);
        t /= (float) Math.sqrt(1 + t*t*grade2 / (144*144));
        float u = x + gx*t, v = z + gz*t;
        float split = 2*forks.compute(u + 0.24f*(x-u), v + 0.24f*(z-v), 0) - 1;
        float trunk = 2*spurs.compute(u, v, 0) - 1;
        float rib = 1 - smooth(Math.abs(trunk) / 0.46f);
        // A shorter rib peels off its parent rather than crossing the whole hillside.
        float branch = (1 - smooth(Math.abs(trunk - 0.52f*split) / 0.32f)) * 0.72f;
        float shoulder = Math.max(rib, branch);
        // Slope-shifted downhill micro-fluting and sharp weathered rock gullies (Tectonic-inspired),
        // anchored in the projected fall-line coordinates (u, v) so ribs stay aligned downhill.
        float grade = (float) Math.sqrt(grade2);
        float shiftScale = Math.min(18f, grade * 42f);
        float su = u + Math.abs(gx) * shiftScale;
        float sv = v + Math.abs(gz) * shiftScale;
        float micro = 2f * fluteDetail.compute(su, sv, 0) - 1f;
        float microRib = 1f - smooth(Math.abs(micro) / 0.38f);
        float weatherVal = Math.abs(2f * weathering.compute(su * 1.15f, sv * 1.15f, 0) - 1f);
        float crevice = 1f - smooth(weatherVal / 0.22f);
        float highSteep = gradedFlanks ? smooth((s.height - sea - 44f) / 48f) * smooth((grade - 0.16f) / 0.24f) : 0f;
        float pass = smooth((passes.compute(x, z, 0) - 0.39f) / 0.25f);
        float backbone = crest * (25 - 38*pass);
        float flanks = (34*shoulder - 16 + highSteep * (6f * microRib - 4.5f * crevice)) * (1 - 0.48f*crest);
        float finer = Math.clamp(fine - s.height, -18, 19);
        float fineWeight = 0.7f;
        if (gradedFlanks) {
            // A sustained incline has net rise but little departure from opposing 192-block
            // chords. Don't spend its entire rise on short ribs; keep full relief on divides.
            float twiceCenter = 2*s.height;
            float bend = (Math.abs(w+e-twiceCenter) + Math.abs(n+so-twiceCenter)
                    + Math.abs(nw+se-twiceCenter) + Math.abs(ne+sw-twiceCenter)) * 0.125f;
            float rise = 96*grade;
            float sustained = (1-crest) * smooth((rise-5)/18) * rise / (rise + 2*bend + 3);
            flanks *= 1 - 0.55f*sustained;
            fineWeight *= 1 - 0.68f*sustained;
        }
        float delta = envelope * (backbone + flanks + fineWeight*(finer - oldDetail));
        float room = delta >= 0 ? ceiling - (s.height + oldDetail) : s.height + oldDetail - sea - 8;
        if (room <= 0) return oldDetail;
        face.exposure = envelope * smooth((grade - 0.12f) / 0.28f)
                * (shoulder + 0.45f*crest + 0.24f*highSteep*microRib - 0.36f*highSteep*crevice - 0.50f) * 1.85f;
        return oldDetail + room * (float) Math.tanh(delta / room);
    }

    private static float smooth(float t) {
        t = Math.clamp(t, 0, 1);
        return t*t*(3-2*t);
    }
}
