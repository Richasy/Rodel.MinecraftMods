package io.github.richasy.rodel.ui.core.layout;

/**
 * Grid column/row track sizing specification owned by the framework.
 */
public sealed interface TrackSize {
    record Px(float pixels) implements TrackSize {}

    record Fr(float weight) implements TrackSize {}

    record Auto() implements TrackSize {}

    static TrackSize px(float pixels) {
        return new Px(pixels);
    }

    static TrackSize fr(float weight) {
        return new Fr(weight);
    }

    static TrackSize auto() {
        return new Auto();
    }
}
