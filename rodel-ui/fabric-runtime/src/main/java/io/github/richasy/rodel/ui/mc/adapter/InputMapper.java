package io.github.richasy.rodel.ui.mc.adapter;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.input.KeyCode;

/**
 * Translates Minecraft 26.3's SDL 3.4 mouse buttons, USB HID scancodes, and modifier bitmasks
 * into platform-agnostic {@code :core} input constants.
 *
 * <p>In Minecraft 26.3 (SDL 3.4), {@code MOUSE_BUTTON_LEFT} is {@code 1} (not GLFW {@code 0})
 * and keyboard scancodes follow USB HID values ({@code KEY_F7=64}, {@code KEY_F8=65}, etc.).
 */
public final class InputMapper {
    private InputMapper() {}

    public static int toCoreMouseButton(int mcButton) {
        return switch (mcButton) {
            case InputConstants.MOUSE_BUTTON_LEFT -> 0;
            case InputConstants.MOUSE_BUTTON_RIGHT -> 1;
            case InputConstants.MOUSE_BUTTON_MIDDLE -> 2;
            default -> -1;
        };
    }

    public static int toCoreKeyCode(int mcKey) {
        return switch (mcKey) {
            case InputConstants.KEY_SPACE -> KeyCode.SPACE;
            case InputConstants.KEY_COMMA -> KeyCode.COMMA;
            case InputConstants.KEY_MINUS -> KeyCode.MINUS;
            case InputConstants.KEY_PERIOD -> KeyCode.PERIOD;
            case InputConstants.KEY_SLASH -> KeyCode.SLASH;
            case InputConstants.KEY_0 -> KeyCode.DIGIT_0;
            case InputConstants.KEY_1 -> KeyCode.DIGIT_1;
            case InputConstants.KEY_2 -> KeyCode.DIGIT_2;
            case InputConstants.KEY_3 -> KeyCode.DIGIT_3;
            case InputConstants.KEY_4 -> KeyCode.DIGIT_4;
            case InputConstants.KEY_5 -> KeyCode.DIGIT_5;
            case InputConstants.KEY_6 -> KeyCode.DIGIT_6;
            case InputConstants.KEY_7 -> KeyCode.DIGIT_7;
            case InputConstants.KEY_8 -> KeyCode.DIGIT_8;
            case InputConstants.KEY_9 -> KeyCode.DIGIT_9;
            case InputConstants.KEY_EQUALS -> KeyCode.EQUAL;
            case InputConstants.KEY_A -> KeyCode.A;
            case InputConstants.KEY_B -> KeyCode.B;
            case InputConstants.KEY_C -> KeyCode.C;
            case InputConstants.KEY_D -> KeyCode.D;
            case InputConstants.KEY_E -> KeyCode.E;
            case InputConstants.KEY_F -> KeyCode.F;
            case InputConstants.KEY_G -> KeyCode.G;
            case InputConstants.KEY_H -> KeyCode.H;
            case InputConstants.KEY_I -> KeyCode.I;
            case InputConstants.KEY_J -> KeyCode.J;
            case InputConstants.KEY_K -> KeyCode.K;
            case InputConstants.KEY_L -> KeyCode.L;
            case InputConstants.KEY_M -> KeyCode.M;
            case InputConstants.KEY_N -> KeyCode.N;
            case InputConstants.KEY_O -> KeyCode.O;
            case InputConstants.KEY_P -> KeyCode.P;
            case InputConstants.KEY_Q -> KeyCode.Q;
            case InputConstants.KEY_R -> KeyCode.R;
            case InputConstants.KEY_S -> KeyCode.S;
            case InputConstants.KEY_T -> KeyCode.T;
            case InputConstants.KEY_U -> KeyCode.U;
            case InputConstants.KEY_V -> KeyCode.V;
            case InputConstants.KEY_W -> KeyCode.W;
            case InputConstants.KEY_X -> KeyCode.X;
            case InputConstants.KEY_Y -> KeyCode.Y;
            case InputConstants.KEY_Z -> KeyCode.Z;
            case InputConstants.KEY_ESCAPE -> KeyCode.ESCAPE;
            case InputConstants.KEY_RETURN -> KeyCode.ENTER;
            case InputConstants.KEY_NUMPADENTER -> KeyCode.KP_ENTER;
            case InputConstants.KEY_TAB -> KeyCode.TAB;
            case InputConstants.KEY_BACKSPACE -> KeyCode.BACKSPACE;
            case InputConstants.KEY_INSERT -> KeyCode.INSERT;
            case InputConstants.KEY_DELETE -> KeyCode.DELETE;
            case InputConstants.KEY_RIGHT -> KeyCode.RIGHT;
            case InputConstants.KEY_LEFT -> KeyCode.LEFT;
            case InputConstants.KEY_DOWN -> KeyCode.DOWN;
            case InputConstants.KEY_UP -> KeyCode.UP;
            case InputConstants.KEY_PAGEUP -> KeyCode.PAGE_UP;
            case InputConstants.KEY_PAGEDOWN -> KeyCode.PAGE_DOWN;
            case InputConstants.KEY_HOME -> KeyCode.HOME;
            case InputConstants.KEY_END -> KeyCode.END;
            case InputConstants.KEY_F1 -> KeyCode.F1;
            case InputConstants.KEY_F2 -> KeyCode.F2;
            case InputConstants.KEY_F3 -> KeyCode.F3;
            case InputConstants.KEY_F4 -> KeyCode.F4;
            case InputConstants.KEY_F5 -> KeyCode.F5;
            case InputConstants.KEY_F6 -> KeyCode.F6;
            case InputConstants.KEY_F7 -> KeyCode.F7;
            case InputConstants.KEY_F8 -> KeyCode.F8;
            case InputConstants.KEY_F9 -> KeyCode.F9;
            case InputConstants.KEY_F10 -> KeyCode.F10;
            case InputConstants.KEY_F11 -> KeyCode.F11;
            case InputConstants.KEY_F12 -> KeyCode.F12;
            default -> -1;
        };
    }

    public static int toCoreModifiers(int mcModifiers) {
        int out = 0;
        if ((mcModifiers & InputConstants.MOD_SHIFT) != 0) {
            out |= KeyCode.MOD_SHIFT;
        }
        if ((mcModifiers & InputConstants.MOD_CONTROL) != 0) {
            out |= KeyCode.MOD_CONTROL;
        }
        if ((mcModifiers & InputConstants.MOD_ALT) != 0) {
            out |= KeyCode.MOD_ALT;
        }
        if ((mcModifiers & InputConstants.MOD_SUPER) != 0) {
            out |= KeyCode.MOD_SUPER;
        }
        return out;
    }
}
