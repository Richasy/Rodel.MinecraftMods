package io.github.richasy.rodel.ui.core.motion;

/**
 * Physical parameters for a damped harmonic oscillator spring.
 */
public record SpringSpec(float stiffness, float dampingRatio, float restThreshold) {
    public static final SpringSpec SNAPPY = new SpringSpec(420f, 0.88f, 0.002f);
    public static final SpringSpec GENTLE = new SpringSpec(220f, 0.92f, 0.002f);
    public static final SpringSpec BOUNCY = new SpringSpec(340f, 0.68f, 0.002f);
    public static final SpringSpec STIFF = new SpringSpec(620f, 0.96f, 0.002f);

    public float dampingCoefficient() {
        return 2f * dampingRatio * (float) Math.sqrt(Math.max(1f, stiffness));
    }
}
