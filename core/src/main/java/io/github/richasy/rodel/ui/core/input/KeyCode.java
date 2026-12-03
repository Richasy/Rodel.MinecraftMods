package io.github.richasy.rodel.ui.core.input;

/**
 * Standard GLFW key codes decoupled from LWJGL imports so :core remains pure Java.
 */
public final class KeyCode {
    private KeyCode() {}

    public static final int SPACE = 32;
    public static final int ESCAPE = 256;
    public static final int ENTER = 257;
    public static final int TAB = 258;
    public static final int RIGHT = 262;
    public static final int LEFT = 263;
    public static final int DOWN = 264;
    public static final int UP = 265;
    public static final int HOME = 268;
    public static final int END = 269;
    public static final int F7 = 296;
    public static final int F8 = 297;
    public static final int F9 = 298;
    public static final int KP_ENTER = 335;

    public static final int MOD_SHIFT = 1;
}
