package io.github.richasy.rodel.ui.core.input;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Screen-scoped keyboard shortcut registry matching exact key codes and modifier masks.
 */
public final class ShortcutRegistry {
    private static final int MODIFIER_MASK =
        KeyCode.MOD_SHIFT | KeyCode.MOD_CONTROL | KeyCode.MOD_ALT | KeyCode.MOD_SUPER;

    private final List<Binding> bindings = new ArrayList<>();

    private record Binding(int keyCode, int requiredModifiers, Runnable action) {}

    public void register(int keyCode, int requiredModifiers, Runnable action) {
        Objects.requireNonNull(action, "action");
        int normalizedMods = requiredModifiers & MODIFIER_MASK;
        for (int i = 0; i < bindings.size(); i++) {
            Binding existing = bindings.get(i);
            if (existing.keyCode == keyCode && existing.requiredModifiers == normalizedMods) {
                bindings.set(i, new Binding(keyCode, normalizedMods, action));
                return;
            }
        }
        bindings.add(new Binding(keyCode, normalizedMods, action));
    }

    public void unregister(int keyCode, int requiredModifiers) {
        int normalizedMods = requiredModifiers & MODIFIER_MASK;
        bindings.removeIf(b -> b.keyCode == keyCode && b.requiredModifiers == normalizedMods);
    }

    public void clear() {
        bindings.clear();
    }

    public boolean dispatch(int keyCode, int modifiers) {
        int normalizedMods = modifiers & MODIFIER_MASK;
        for (Binding binding : bindings) {
            if (binding.keyCode == keyCode && binding.requiredModifiers == normalizedMods) {
                binding.action.run();
                return true;
            }
        }
        return false;
    }
}
