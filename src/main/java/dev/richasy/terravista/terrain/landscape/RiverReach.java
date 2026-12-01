package dev.richasy.terravista.terrain.landscape;

public final class RiverReach {
    public record Settings(float branchWidth, float mainWidth, float branchDepth, float mainDepth,
                           float branchBankWidth, float mainBankWidth, float branchBankMin, float branchBankMax,
                           float mainBankMin, float mainBankMax, float branchFade, float mainFade) { }

    public static final class Section {
        public float leftWidth, rightWidth, depth, thalweg, leftBankWidth, rightBankWidth;
        public float leftBankHeight, rightBankHeight, bend, strength, confinement;

        public float widthAt(float side) { return side >= 0 ? leftWidth : rightWidth; }
        public float bankWidthAt(float side) { return side >= 0 ? leftBankWidth : rightBankWidth; }
        public float bankHeightAt(float side) { return side >= 0 ? leftBankHeight : rightBankHeight; }

        public float depthAt(float side) {
            float span = side >= thalweg ? leftWidth - thalweg : rightWidth + thalweg;
            float cross = Math.clamp(Math.abs(side - thalweg) / Math.max(0.5f, span), 0, 1);
            float bar = Math.max(0, side * Math.signum(bend)) / Math.max(1, widthAt(side));
            return Math.max(-0.45f, 0.35f + depth * (1 - (float) Math.pow(cross, 1.65))
                    - depth * Math.abs(bend) * 0.3f * bar);
        }

        public float strengthAt(float side) {
            float span = side >= thalweg ? leftWidth - thalweg : rightWidth + thalweg;
            float cross = Math.clamp(Math.abs(side - thalweg) / Math.max(0.5f, span), 0, 1);
            return strength * (0.25f + 0.75f * (float) Math.sqrt(1 - cross * cross));
        }
    }

    public static void sample(Settings settings, float discharge, float sourceThreshold, float mainThreshold,
                              float grade, float confinement, float bend, float bankTilt, float carbonate,
                              Section result) {
        float q = Math.max(1, discharge / Math.max(1, sourceThreshold));
        float mainQ = Math.max(2, mainThreshold / Math.max(1, sourceThreshold));
        float size = Math.clamp((float) (Math.log(q) / Math.log(mainQ)), 0, 1);
        float widthExponent = (float) (Math.log(Math.max(1.05f,
                settings.mainWidth / Math.max(1, settings.branchWidth * 0.5f))) / Math.log(mainQ));
        widthExponent = Math.clamp(widthExponent, 0.25f, 0.6f);
        float fade = Math.max(0.1f, lerp(settings.branchFade, settings.mainFade, size));
        float head = 0.35f + 0.65f * smooth((q - 1) / fade);
        float slope = Math.max(0.0004f, grade);
        float slopeScale = (slope + 0.002f) / 0.008f;
        float confined = Math.clamp(confinement, 0, 1);
        float turn = Math.clamp(bend, -0.9f, 0.9f);
        float radius = Math.max(1, settings.branchWidth * 0.5f) * (float) Math.pow(q, widthExponent) * head;
        radius *= (1 + 0.15f * Math.abs(turn)) * (float) Math.pow(slopeScale, -0.13)
                / (1 + 0.55f * confined + 0.12f * carbonate);
        float limit = Math.max(8, settings.mainWidth * 4 + settings.branchWidth);
        radius = Math.max(1.25f, limit * (float) Math.tanh(radius / limit));
        float depthExponent = (float) (Math.log(Math.max(1.05f,
                settings.mainDepth / Math.max(0.7f, settings.branchDepth * 0.6f))) / Math.log(mainQ));
        float depth = Math.max(0.7f, settings.branchDepth * 0.6f) * (float) Math.pow(q, Math.clamp(depthExponent, 0.15f, 0.4f));
        depth *= (float) Math.pow(slopeScale, -0.12) * (1 + 0.4f * confined) * (1 + 0.15f * Math.abs(turn));
        float asymmetry = Math.clamp(turn * 0.2f - bankTilt * 0.12f, -0.3f, 0.3f);
        result.leftWidth = radius * (1 + asymmetry);
        result.rightWidth = radius * (1 - asymmetry);
        result.depth = depth;
        result.thalweg = -turn * radius * 0.28f;
        result.bend = turn;
        result.confinement = confined;
        float bankWidth = lerp(settings.branchBankWidth, settings.mainBankWidth, size)
                * (0.3f + 0.7f * size) / (1 + confined);
        result.leftBankWidth = Math.max(2, bankWidth * (1 + turn * 0.5f - bankTilt * 0.2f));
        result.rightBankWidth = Math.max(2, bankWidth * (1 - turn * 0.5f + bankTilt * 0.2f));
        float bankHeight = lerp(lerp(settings.branchBankMin, settings.mainBankMin, size),
                lerp(settings.branchBankMax, settings.mainBankMax, size), carbonate);
        result.leftBankHeight = Math.max(0.4f, bankHeight * (1 - turn * 0.4f + bankTilt * 0.25f));
        result.rightBankHeight = Math.max(0.4f, bankHeight * (1 + turn * 0.4f - bankTilt * 0.25f));
        float referenceArea = Math.max(1, settings.mainWidth * 2 * settings.mainDepth * 0.65f);
        float area = Math.max(1, (result.leftWidth + result.rightWidth) * depth * 0.65f);
        result.strength = Math.clamp(0.42f * referenceArea * (q / mainQ) / area, 0.06f, 0.98f);
    }

    public static float runoff(float moisture, float carbonate) {
        float rain = Math.clamp((moisture + 1) * 0.5f, 0, 1);
        return (0.35f + 1.3f * (float) Math.pow(rain, 1.2)) * (1 - 0.15f * Math.clamp(carbonate, 0, 1));
    }

    private static float smooth(float value) {
        float t = Math.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    private RiverReach() { }
}
