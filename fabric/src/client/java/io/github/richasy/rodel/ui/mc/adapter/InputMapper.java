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
            case InputConstants.KEY_ESCAPE -> KeyCode.ESCAPE;
            case InputConstants.KEY_RETURN -> KeyCode.ENTER;
            case InputConstants.KEY_NUMPADENTER -> KeyCode.KP_ENTER;
            case InputConstants.KEY_TAB -> KeyCode.TAB;
            case InputConstants.KEY_RIGHT -> KeyCode.RIGHT;
            case InputConstants.KEY_LEFT -> KeyCode.LEFT;
            case InputConstants.KEY_DOWN -> KeyCode.DOWN;
            case InputConstants.KEY_UP -> KeyCode.UP;
            case InputConstants.KEY_HOME -> KeyCode.HOME;
            case InputConstants.KEY_END -> KeyCode.END;
            case InputConstants.KEY_F7 -> KeyCode.F7;
            case InputConstants.KEY_F8 -> KeyCode.F8;
            case InputConstants.KEY_F9 -> KeyCode.F9;
            default -> -1;
        };
    }

    public static int toCoreModifiers(int mcModifiers) {
        int out = 0;
        if ((mcModifiers & InputConstants.MOD_SHIFT) != 0) {
            out |= KeyCode.MOD_SHIFT;
        }
        return out;
    }
}
