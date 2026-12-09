package io.github.richasy.rodel.ui.core;

import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.UiPopTransform;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.widget.Box;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies pure-2D affine pop-in transforms ({@link UiPopTransform}) and compositor scale/pivot
 * alignment across {@link UiNode#transformedBounds()}, {@link UiNode#hitTest(float, float)}, and
 * {@link DrawCommand.PushTransform}.
 */
final class UiPopTransformAndScaleTest {

    @Test
    void popTransformForwardAndInverseAgreeAcrossTranslationScaleAndPivot() {
        UiPopTransform pop = new UiPopTransform(24f, -12f, 0.92f, 640f, 360f, 0.75f);
        assertTrue(pop.hasScale());
        assertFalse(pop.isIdentity());

        float layoutX = 480f;
        float layoutY = 220f;
        float screenX = pop.toScreenX(layoutX);
        float screenY = pop.toScreenY(layoutY);
        assertEquals(layoutX, pop.toLayoutX(screenX), 1e-3f);
        assertEquals(layoutY, pop.toLayoutY(screenY), 1e-3f);

        Rect layoutRect = new Rect(400f, 200f, 160f, 80f);
        Rect screenRect = pop.toScreenRect(layoutRect);
        assertEquals(layoutRect.width() * 0.92f, screenRect.width(), 1e-3f);
        assertEquals(layoutRect.height() * 0.92f, screenRect.height(), 1e-3f);
        assertEquals(pop.toScreenX(layoutRect.x()), screenRect.x(), 1e-3f);
        assertEquals(pop.toScreenY(layoutRect.y()), screenRect.y(), 1e-3f);

        UiPopTransform gui = pop.scaledCoordinates(0.5f);
        assertEquals(12f, gui.offsetX(), 1e-4f);
        assertEquals(-6f, gui.offsetY(), 1e-4f);
        assertEquals(0.92f, gui.scale(), 1e-4f);
        assertEquals(320f, gui.pivotX(), 1e-4f);
        assertEquals(180f, gui.pivotY(), 1e-4f);
        assertEquals(0.75f, gui.opacity(), 1e-4f);
    }

    @Test
    void popTransformEvaluateSnapsInReducedMotionAndAtCompletion() {
        UiPopTransform reduced = UiPopTransform.evaluate(0.25f, 22f, 6f, 0.965f, 900f, 360f, true);
        assertSame(UiPopTransform.IDENTITY, reduced);
        assertTrue(reduced.isIdentity());

        UiPopTransform settled = UiPopTransform.evaluate(1.0f, 22f, 6f, 0.965f, 900f, 360f, false);
        assertSame(UiPopTransform.IDENTITY, settled);

        UiPopTransform mid = UiPopTransform.evaluate(0.35f, 20f, 10f, 0.95f, 800f, 360f, false);
        assertFalse(mid.isIdentity());
        assertTrue(mid.offsetX() > 0f && mid.offsetX() < 20f);
        assertTrue(mid.scale() > 0.95f && mid.scale() < 1.0f);
        assertTrue(mid.opacity() > 0f && mid.opacity() < 1.0f);
    }

    @Test
    void uiNodeScaleAndPivotAlignBoundsHitTestingAndPushTransformCommands() {
        Box root = new Box().id("root").width(1280f).height(720f);
        Box studio = new Box().id("studio").absolute().left(0f).top(0f).width(1280f).height(720f);
        Box button = new Box() {
            @Override
            public boolean isInteractive() {
                return true;
            }
        }.id("btn").absolute().left(800f).top(300f).width(100f).height(40f);
        studio.add(button);
        root.add(studio);

        studio.visual().offsetX(30f).offsetY(20f).scale(0.8f).pivot(850f, 320f).opacity(0.9f);

        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        Rect btnBounds = button.transformedBounds();
        // Original button is [800..900, 300..340] centered right on pivot (850, 320).
        // Scaled by 0.8 around (850, 320) -> [810..890, 304..336], then offset (+30, +20) -> [840..920, 324..356].
        assertEquals(840f, btnBounds.x(), 0.25f);
        assertEquals(324f, btnBounds.y(), 0.25f);
        assertEquals(80f, btnBounds.width(), 0.25f);
        assertEquals(32f, btnBounds.height(), 0.25f);

        // Transformed center hits button cleanly.
        assertSame(button, root.hitTest(880f, 340f));
        assertTrue(button.containsTransformedPoint(880f, 340f));

        // Original top-left corner (805, 305) is now outside the shifted+shrunk bounds.
        assertFalse(button.containsTransformedPoint(805f, 305f));
        assertNotSame(button, root.hitTest(805f, 305f));

        DrawCommand.PushTransform push = canvas.commands().stream()
            .filter(DrawCommand.PushTransform.class::isInstance)
            .map(DrawCommand.PushTransform.class::cast)
            .findFirst()
            .orElse(null);
        assertTrue(push != null, "Expected DrawCommand.PushTransform for scaled studio layer");
        assertEquals(30f, push.offsetX(), 1e-3f);
        assertEquals(20f, push.offsetY(), 1e-3f);
        assertEquals(0.8f, push.scale(), 1e-3f);
        assertEquals(850f, push.pivotX(), 1e-3f);
        assertEquals(320f, push.pivotY(), 1e-3f);
        assertEquals(0.9f, push.opacity(), 1e-3f);

        // Resetting visual back to identity leaves hit-testing at exact layout bounds.
        studio.visual().offsetX(0f).offsetY(0f).scale(1f).clearPivot().opacity(1f);
        assertSame(button, root.hitTest(805f, 305f));
        assertNull(button.hitTest(50f, 50f));
    }
}
