package io.github.richasy.rodel.ui.core.scene;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * In-memory {@link SceneCanvas} recording draw commands for assertions or deferred replay.
 */
public final class RecordingCanvas implements SceneCanvas {
    private final List<DrawCommand> commands = new ArrayList<>();

    @Override
    public void emit(DrawCommand command) {
        commands.add(command);
    }

    public List<DrawCommand> commands() {
        return Collections.unmodifiableList(commands);
    }

    public void clear() {
        commands.clear();
    }
}
