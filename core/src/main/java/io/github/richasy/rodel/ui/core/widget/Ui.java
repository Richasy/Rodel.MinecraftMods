package io.github.richasy.rodel.ui.core.widget;

import dev.vfyjxf.taffy.style.TrackSizingFunction;
import io.github.richasy.rodel.ui.core.scene.IconId;

/**
 * Concise declarative DSL entry point for composing Rodel UI node trees.
 */
public final class Ui {
    private Ui() {}

    public static Box box() {
        return new Box();
    }

    public static Box row() {
        return new Box().row();
    }

    public static Box column() {
        return new Box().column();
    }

    public static Box grid(TrackSizingFunction... columns) {
        return new Box().gridColumns(columns);
    }

    public static Box spacer() {
        return new Box().grow(1f);
    }

    public static SurfacePanel panel() {
        return new SurfacePanel();
    }

    public static Label label(String text) {
        return new Label(text);
    }

    public static IconView icon(IconId icon) {
        return new IconView(icon);
    }

    public static BevelButton button(String label) {
        return new BevelButton(label);
    }

    public static BevelButton accentButton(String label) {
        return new BevelButton(label).accent();
    }

    public static BevelButton subtleButton(String label) {
        return new BevelButton(label).subtle();
    }

    public static PosterTitleNode posterTitle() {
        return new PosterTitleNode();
    }

    public static AtmosphereNode atmosphere() {
        return new AtmosphereNode();
    }

    public static EditorialButton editorialButton(String label) {
        return new EditorialButton(label);
    }

    public static EditorialNavGroup editorialNavGroup() {
        return new EditorialNavGroup();
    }

    public static BevelButton iconButton(IconId icon, String tooltip) {
        return new BevelButton(tooltip).leadingIcon(icon).iconOnly(true).tooltip(tooltip);
    }

    public static ToggleSwitch toggle(boolean initial) {
        return new ToggleSwitch(initial);
    }

    public static Slider slider(double initial) {
        return new Slider(initial);
    }

    public static ScrollArea scrollArea() {
        return new ScrollArea();
    }

    public static Divider divider() {
        return new Divider();
    }
}
