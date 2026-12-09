package io.github.richasy.rodel.ui.core;

import io.github.richasy.rodel.ui.core.input.InputMode;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.Easing;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.motion.ThemeTransition;
import io.github.richasy.rodel.ui.core.motion.TweenMotion;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.state.Signal;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.Slider;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

final class CoreFrameworkTest {

    @Test
    void layoutCachesUntilViewportOrTreeChanges() {
        Box root = Ui.row().fillSize().padding(16f).gap(12f).children(
            Ui.button("Play").id("play").height(48f).grow(1f),
            Ui.button("Options").id("options").height(48f).grow(1f)
        );
        UiRoot ui = new UiRoot(root);
        RecordingCanvas canvas = new RecordingCanvas();

        ui.render(canvas, 800f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(1L, ui.layoutCount());

        // Steady-state re-renders at identical size must not recompute Taffy layout.
        ui.render(canvas, 800f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        ui.render(canvas, 800f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(1L, ui.layoutCount());

        // Resizing triggers exactly one new layout pass.
        ui.render(canvas, 1024f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(2L, ui.layoutCount());

        var play = ui.findById("play").bounds();
        var options = ui.findById("options").bounds();
        assertEquals(16f, play.x(), 0.5f);
        assertEquals(play.right() + 12f, options.x(), 0.5f);
        assertEquals(play.width(), options.width(), 1f);
    }

    @Test
    void pointerClickRequiresReleaseInsideAndKeyboardFocusRingRespectsInputMode() {
        AtomicInteger clicks = new AtomicInteger();
        BevelButton btn = Ui.accentButton("Singleplayer").id("sp").size(200f, 52f).onClick(clicks::incrementAndGet);
        BevelButton second = Ui.button("Multiplayer").id("mp").size(200f, 52f);
        UiRoot ui = new UiRoot(Ui.column().fillSize().padding(20f).gap(10f).children(btn, second));
        RecordingCanvas canvas = new RecordingCanvas();

        ui.render(canvas, 600f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        float cx = btn.bounds().x() + 50f;
        float cy = btn.bounds().y() + 20f;

        // Press inside, drag outside and release: click must NOT fire.
        assertTrue(ui.pointerDown(cx, cy, 0));
        assertTrue(btn.isPressed());
        ui.pointerUp(550f, 350f, 0);
        assertFalse(btn.isPressed());
        assertEquals(0, clicks.get());

        // Press and release inside: click fires, and pointer mode must NOT paint a FocusRing.
        assertTrue(ui.pointerDown(cx, cy, 0));
        assertTrue(ui.pointerUp(cx, cy, 0));
        assertEquals(1, clicks.get());
        canvas.clear();
        ui.render(canvas, 600f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.FocusRing.class::isInstance));

        // Tabbing switches to KEYBOARD mode and paints FocusRing on the next button.
        assertTrue(ui.keyDown(KeyCode.TAB, 0));
        assertEquals(InputMode.KEYBOARD, ui.inputMode());
        assertSame(second, ui.focusedNode());
        canvas.clear();
        ui.render(canvas, 600f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(1, canvas.commands().stream().filter(DrawCommand.FocusRing.class::isInstance).count());

        // Shift+Tab returns focus to first button and Enter triggers click.
        assertTrue(ui.keyDown(KeyCode.TAB, KeyCode.MOD_SHIFT));
        assertSame(btn, ui.focusedNode());
        assertTrue(ui.keyDown(KeyCode.ENTER, 0));
        assertEquals(2, clicks.get());
    }

    @Test
    void visualTransformOffsetSynchronizesHitTestAndPointerUp() {
        AtomicInteger clicks = new AtomicInteger();
        BevelButton btn = Ui.button("Animated").id("anim-btn").size(160f, 44f).onClick(clicks::incrementAndGet);
        Box wrapper = Ui.box().padding(20f).children(btn);
        UiRoot ui = new UiRoot(Ui.box().fillSize().children(wrapper));
        RecordingCanvas canvas = new RecordingCanvas();

        ui.render(canvas, 600f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        // Apply compositor-only visual offset (+120px X, +60px Y) without dirtying layout!
        wrapper.visual().offsetX(120f).offsetY(60f);

        // Old unshifted layout position must NOT hit or click the shifted button.
        float oldX = btn.bounds().x() + 20f;
        float oldY = btn.bounds().y() + 20f;
        assertFalse(ui.pointerDown(oldX, oldY, 0));
        assertEquals(0, clicks.get());

        // Visually rendered position MUST hit, press, and fire click on release.
        float shiftedX = oldX + 120f;
        float shiftedY = oldY + 60f;
        assertTrue(ui.pointerDown(shiftedX, shiftedY, 0));
        assertTrue(ui.pointerUp(shiftedX, shiftedY, 0));
        assertEquals(1, clicks.get());
    }

    @Test
    void tooltipPolicySuppressesFullTextButtonsAndShowsForIconOnlyAndTruncated() {
        BevelButton fullBtn = Ui.button("Play").id("full").size(160f, 44f).tooltip("Play");
        BevelButton iconBtn = Ui.iconButton(IconId.SETTINGS, "Settings").id("icon").size(44f, 44f);
        BevelButton narrowBtn = Ui.button("Very Long Translated Button Caption That Must Truncate")
            .id("narrow").size(80f, 44f);

        UiRoot ui = new UiRoot(Ui.row().fillSize().padding(20f).gap(12f).children(fullBtn, iconBtn, narrowBtn));
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 600f, 200f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Hover full-text button -> no NextStratum tooltip emitted.
        ui.pointerMoved(fullBtn.bounds().x() + 10f, fullBtn.bounds().y() + 10f);
        canvas.clear();
        ui.render(canvas, 600f, 200f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.NextStratum.class::isInstance));

        // Hover icon-only button -> top-stratum tooltip emitted.
        ui.pointerMoved(iconBtn.bounds().x() + 10f, iconBtn.bounds().y() + 10f);
        canvas.clear();
        ui.render(canvas, 600f, 200f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().stream().anyMatch(DrawCommand.NextStratum.class::isInstance));

        // Hover truncated label button -> top-stratum tooltip emitted with full label.
        ui.pointerMoved(narrowBtn.bounds().x() + 10f, narrowBtn.bounds().y() + 10f);
        canvas.clear();
        ui.render(canvas, 600f, 200f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && t.text().startsWith("Very Long") && t.size() == 12f
        ));
    }

    @Test
    void toggleSliderScrollAndReactiveSignalWorkCleanly() {
        AtomicBoolean toggled = new AtomicBoolean(false);
        ToggleSwitch sw = Ui.toggle(false).onChange(toggled::set);
        AtomicReference<Double> sliderVal = new AtomicReference<>(0.25);
        Slider slider = Ui.slider(0.25).width(200f).onChange(sliderVal::set);

        ScrollArea scroller = Ui.scrollArea().size(240f, 100f).gap(8f);
        for (int i = 0; i < 6; i++) {
            scroller.add(Ui.button("Item " + i).height(36f).widthPercent(1f));
        }

        UiRoot ui = new UiRoot(Ui.column().fillSize().padding(16f).gap(12f).children(sw, slider, scroller));
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 400f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Toggle via click.
        ui.pointerDown(sw.bounds().x() + 10f, sw.bounds().y() + 10f, 0);
        ui.pointerUp(sw.bounds().x() + 10f, sw.bounds().y() + 10f, 0);
        assertTrue(sw.isChecked());
        assertTrue(toggled.get());

        // Slider drag towards right edge increases value.
        ui.pointerDown(slider.bounds().right() - 10f, slider.bounds().y() + 14f, 0);
        ui.pointerUp(slider.bounds().right() - 10f, slider.bounds().y() + 14f, 0);
        assertTrue(sliderVal.get() > 0.9);

        // ScrollArea smoothly scrolls downward via critically-damped inertial glide (no abrupt 45% jump).
        float firstYBefore = scroller.children().getFirst().bounds().y();
        assertTrue(scroller.maxScrollY() > 0f);
        assertTrue(ui.mouseScrolled(scroller.bounds().x() + 20f, scroller.bounds().y() + 20f, 0.0, -1.0));
        assertTrue(scroller.targetScrollY() > 0f);
        assertEquals(0f, scroller.scrollY(), 0.001f, "Wheel scroll must start smoothly on render ticks without instant teleport");

        ui.render(canvas, 400f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        float scrollAfterFrame1 = scroller.scrollY();
        assertTrue(scrollAfterFrame1 > 0f && scrollAfterFrame1 < scroller.targetScrollY(),
            "Frame 1 must advance partway smoothly toward targetScrollY");
        assertTrue(scroller.children().getFirst().bounds().y() < firstYBefore);

        float prevScroll = scrollAfterFrame1;
        for (int i = 0; i < 40; i++) {
            ui.render(canvas, 400f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertTrue(scroller.scrollY() >= prevScroll - 0.01f, "Smooth wheel glide must remain monotonic");
            assertTrue(scroller.scrollY() <= scroller.targetScrollY() + 0.05f, "Smooth wheel glide must not overshoot target");
            prevScroll = scroller.scrollY();
        }
        assertEquals(scroller.targetScrollY(), scroller.scrollY(), 0.2f);

        // Signal deduplication and AnimatedFloat instant snap in HighContrast.
        Signal<String> sig = new Signal<>("a");
        AtomicInteger notifications = new AtomicInteger();
        sig.subscribe(v -> notifications.incrementAndGet());
        assertFalse(sig.set("a"));
        assertTrue(sig.set("b"));
        assertEquals(1, notifications.get());

        SpringMotion spring = new SpringMotion(0f, SpringSpec.SNAPPY);
        spring.setTarget(1f);
        spring.advance(0.016f, RodelThemes.HIGH_CONTRAST.isHighContrast());
        assertEquals(1f, spring.value(), 1e-4f);
        assertFalse(spring.isActive());
    }

    @Test
    void motionEngineAnimatesVisualTransformsAndThemeCrossFadeWithoutRecomputingLayout() {
        var card = Ui.panel().id("card").size(240f, 120f);
        UiRoot ui = new UiRoot(Ui.column().fillSize().padding(24f).children(card));
        ui.setTheme(RodelThemes.DARK);
        ui.motion().animateEntrance(card, 0f, 16f, 0.25f, 0f);
        ui.transitionTheme(RodelThemes.LIGHT, 0.20f);

        RecordingCanvas canvas = new RecordingCanvas();
        // Frame 1: mid-entrance & mid-theme-transition -> emits PushTransform and interpolated theme.
        ui.render(canvas, 800f, 600f, 0.05f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(1L, ui.layoutCount());
        assertTrue(ui.isAnimating());
        assertTrue(canvas.commands().stream().anyMatch(DrawCommand.PushTransform.class::isInstance));
        assertNotEquals(RodelThemes.DARK.ink(), ui.theme().ink());
        assertNotEquals(RodelThemes.LIGHT.ink(), ui.theme().ink());

        // Advance until all animations settle: layoutCount MUST remain 1 (motion never dirties layout!).
        for (int i = 0; i < 30; i++) {
            canvas.clear();
            ui.render(canvas, 800f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        assertEquals(1L, ui.layoutCount());
        assertFalse(ui.isAnimating());
        assertEquals(RodelThemes.LIGHT, ui.theme());
        assertTrue(card.visual().isIdentity());

        // Verify TweenMotion delay + easing monotonicity using realistic frame steps.
        TweenMotion tween = new TweenMotion(0f);
        tween.start(0f, 100f, 0.2f, 0.1f, Easing.FLUENT_DECELERATE);
        tween.advance(0.05f, false);
        assertEquals(0f, tween.value(), 1e-3f);
        tween.advance(0.1f, false);
        tween.advance(0.05f, false);
        assertTrue(tween.value() > 50f && tween.value() < 100f);
        tween.advance(0.1f, false);
        tween.advance(0.05f, false);
        assertEquals(100f, tween.value(), 1e-3f);

        // Verify ThemeTransition snaps immediately into High Contrast.
        ThemeTransition transition = new ThemeTransition(RodelThemes.DARK);
        transition.transitionTo(RodelThemes.HIGH_CONTRAST, 0.3f, false);
        assertFalse(transition.isActive());
        assertEquals(RodelThemes.HIGH_CONTRAST, transition.current());
    }

    @Test
    void widthPercentWithMaxWidthStabilizesWrappedChildHeightWithoutBottomOverflow() {
        TextMeasurer cjkMeasurer = new TextMeasurer() {
            @Override
            public float measureWidth(String text, FontRole role, float size) {
                float width = 0f;
                for (int i = 0; i < text.length(); i++) {
                    width += text.charAt(i) > 0x7F ? size : size * 0.55f;
                }
                return width;
            }

            @Override
            public float lineHeight(FontRole role, float size) {
                return size * 1.25f;
            }
        };

        String wrappedCopy = "此世界使用了实验性设置，这些设置可能会在未来停止运作。我们无法保证此世界能正常加载或运作。务必谨慎！";
        Box body = Ui.column()
            .id("body")
            .widthPercent(1f)
            .padding(20f, 16f, 20f, 16f)
            .children(Ui.paragraph(wrappedCopy).id("copy").fontSize(13.5f));
        BevelButton primaryBtn = Ui.button("Backup & Load").id("btn-primary").grow(1f).minWidth(0f).height(38f);
        BevelButton cancelBtn = Ui.button("Cancel").id("btn-cancel").grow(1f).minWidth(0f).height(38f);
        Box footer = Ui.row()
            .id("footer")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 14f, 20f, 14f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(primaryBtn, cancelBtn);
        Box panel = Ui.column()
            .id("panel")
            .widthPercent(1f)
            .minWidth(340f)
            .maxWidth(582f)
            .children(
                Ui.box().id("header").widthPercent(1f).height(56f).shrink(0f),
                body,
                footer
            );
        Box stage = Ui.column()
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(24f)
            .children(panel);

        UiRoot ui = new UiRoot(stage);
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();

        // Wide viewport clamps panel to 582px: panel height must include all wrapped lines + footer + bottom padding.
        ui.render(canvas, 1280f, 720f, 0.016f, cjkMeasurer);
        Rect widePanel = panel.bounds();
        Rect wideFooter = footer.bounds();
        assertEquals(582f, widePanel.width(), 0.5f);
        assertEquals(widePanel.bottom(), wideFooter.bottom(), 0.5f, "Clamped panel must enclose footer without bottom overflow");
        assertTrue(widePanel.bottom() - primaryBtn.bounds().bottom() >= 13.5f, "Footer bottom padding must remain intact");

        // Resizing down below maxWidth must re-resolve percentage width without stale pinned dimensions.
        ui.render(canvas, 440f, 720f, 0.016f, cjkMeasurer);
        Rect midPanel = panel.bounds();
        assertEquals(392f, midPanel.width(), 0.5f);
        assertEquals(midPanel.bottom(), footer.bounds().bottom(), 0.5f, "Unclamped panel must enclose wrapped content and footer");

        // Resizing down below minWidth exercises minWidth clamping and wraps the prose onto a third line.
        ui.render(canvas, 380f, 720f, 0.016f, cjkMeasurer);
        Rect minClampedPanel = panel.bounds();
        assertEquals(340f, minClampedPanel.width(), 0.5f);
        assertEquals(minClampedPanel.bottom(), footer.bounds().bottom(), 0.5f, "Min-clamped panel must enclose wrapped content and footer");
        assertTrue(minClampedPanel.height() > widePanel.height(), "Narrower min-clamped panel must wrap taller than wide panel");

        // Resizing back up restores exact clamped width and height.
        ui.render(canvas, 1280f, 720f, 0.016f, cjkMeasurer);
        assertEquals(582f, panel.bounds().width(), 0.5f);
        assertEquals(panel.bounds().bottom(), footer.bounds().bottom(), 0.5f);
    }
}
