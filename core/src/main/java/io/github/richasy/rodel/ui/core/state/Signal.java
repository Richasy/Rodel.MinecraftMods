package io.github.richasy.rodel.ui.core.state;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Lightweight reactive value holder driving dirty-flagged layout and visual updates.
 */
public final class Signal<T> {
    private T value;
    private final List<Consumer<T>> listeners = new CopyOnWriteArrayList<>();

    public Signal(T initialValue) {
        this.value = initialValue;
    }

    public T get() {
        return value;
    }

    public boolean set(T next) {
        if (Objects.equals(this.value, next)) {
            return false;
        }
        this.value = next;
        for (Consumer<T> listener : listeners) {
            listener.accept(next);
        }
        return true;
    }

    public AutoCloseable subscribe(Consumer<T> listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }
}
