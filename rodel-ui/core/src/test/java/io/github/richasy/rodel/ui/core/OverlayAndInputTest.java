package io.github.richasy.rodel.ui.core;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.PlatformServices;
import io.github.richasy.rodel.ui.core.input.PreeditState;
import io.github.richasy.rodel.ui.core.input.ShortcutRegistry;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.OverlayEntry;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.Ui;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

final class OverlayAndInputTest {

    private static final class TestTextNode extends UiNode<TestTextNode> {
        final StringBuilder typed = new StringBuilder();
        final List<Integer> clickCounts = new ArrayList<>();
        final List<Integer> keyUps = new ArrayList<>();
        PreeditState lastPreedit = PreeditState.EMPTY;

        TestTextNode() {
            size(200f, 36f);
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public boolean isFocusable() {
            return true;
        }

        @Override
        public boolean acceptsTextInput() {
            return true;
        }

        @Override
        public boolean isComposingText() {
            return !lastPreedit.isEmpty();
        }

        @Override
        public CursorShape preferredCursor() {
            return CursorShape.IBEAM;
        }

        @Override
        public boolean onPointerDown(float x, float y, int button) {
            return true;
        }

        @Override
        public boolean onPointerClick(float x, float y, int button, int clickCount) {
            clickCounts.add(clickCount);
            return true;
        }

        @Override
        public boolean onCharTyped(int codePoint) {
            typed.appendCodePoint(codePoint);
            return true;
        }

        @Override
        public boolean onPreeditUpdated(PreeditState preedit) {
            lastPreedit = preedit;
            return true;
        }

        @Override
        public boolean onKeyUp(int keyCode, int modifiers) {
            keyUps.add(keyCode);
            return true;
        }
    }

    private static final class RecordingPlatformServices implements PlatformServices {
        String clipboard = "";
        final List<CursorShape> cursorUpdates = new ArrayList<>();
        final List<Boolean> textInputStates = new ArrayList<>();
        final List<@Nullable Rect> textInputBounds = new ArrayList<>();

        @Override
        public String getClipboard() {
            return clipboard;
        }

        @Override
        public void setClipboard(String text) {
            clipboard = text;
        }

        @Override
        public void setCursor(CursorShape shape) {
            cursorUpdates.add(shape);
        }

        @Override
        public void updateTextInput(boolean active, @Nullable Rect logicalBounds) {
            textInputStates.add(active);
            textInputBounds.add(logicalBounds);
        }
    }

    @Test
    void anchoredPopupClampsHorizontallyMatchesAnchorWidthAndFlipsAboveNearBottomEdge() {
        UiRoot ui = new UiRoot(Ui.box().fillSize());
        RecordingCanvas canvas = new RecordingCanvas();

        // Popup near right & bottom edges of a 600x400 viewport must clamp X within [8, 600-8-w]
        // and flip above the anchor when there is more vertical space above than below.
        Rect anchor = new Rect(460f, 340f, 180f, 32f);
        Box popupContent = Ui.column().height(120f).children(
            Ui.button("Option A").height(40f).widthPercent(1f),
            Ui.button("Option B").height(40f).widthPercent(1f)
        );
        OverlayEntry entry = ui.overlays().showPopup("combo", popupContent, anchor, true, true, null);
        ui.render(canvas, 600f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        Rect bounds = entry.bounds();
        assertEquals(180f, bounds.width(), 0.5f, "matchAnchorWidth must size popup to anchor width");
        assertEquals(120f, bounds.height(), 0.5f);
        assertTrue(bounds.x() >= 8f && bounds.right() <= 600f - 8f + 0.5f,
            "Popup must be horizontally clamped within viewport margin: " + bounds);
        assertTrue(bounds.bottom() <= anchor.y(),
            "Popup near bottom edge must flip above anchor: popup=" + bounds + ", anchor=" + anchor);

        // Showing the same ID again replaces the existing entry without duplicating.
        Box replacement = Ui.column().size(150f, 60f);
        Rect topAnchor = new Rect(40f, 40f, 120f, 30f);
        OverlayEntry replaced = ui.overlays().showPopup("combo", replacement, topAnchor, false, true, null);
        ui.render(canvas, 600f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(1, ui.overlays().entries().size());
        assertEquals(40f, replaced.bounds().x(), 0.5f);
        assertEquals(topAnchor.bottom() + 4f, replaced.bounds().y(), 0.5f);
    }

    @Test
    void lightDismissClosesOnOutsideClickOrEscapeAndRestoresFocus() {
        AtomicInteger bgClicks = new AtomicInteger();
        BevelButton trigger = Ui.button("Open Menu").id("trigger").size(160f, 40f);
        BevelButton dangerBtn = Ui.button("Danger").id("danger").size(160f, 40f).onClick(bgClicks::incrementAndGet);
        UiRoot ui = new UiRoot(Ui.row().fillSize().padding(20f).gap(20f).children(trigger, dangerBtn));
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 800f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        ui.focus(trigger);
        AtomicInteger dismissedCount = new AtomicInteger();
        BevelButton menuItem = Ui.button("Choice").id("choice").size(140f, 36f);
        Box menu = Ui.column().padding(6f).children(menuItem);
        ui.overlays().showPopup("menu", menu, trigger.bounds(), true, true, dismissedCount::incrementAndGet);
        ui.render(canvas, 800f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.overlays().isOpen("menu"));

        // Clicking outside on dangerBtn dismisses the popup and consumes the click (dangerBtn must NOT fire).
        assertTrue(ui.pointerDown(dangerBtn.bounds().x() + 10f, dangerBtn.bounds().y() + 10f, 0));
        ui.pointerUp(dangerBtn.bounds().x() + 10f, dangerBtn.bounds().y() + 10f, 0);
        assertFalse(ui.overlays().isOpen("menu"));
        assertEquals(1, dismissedCount.get());
        assertEquals(0, bgClicks.get(), "Light-dismiss click must not pass through to underlying button");
        assertSame(trigger, ui.focusedNode(), "Dismissing overlay must restore previous focus");

        // Re-open popup, move focus inside it, then press ESC to dismiss and restore focus.
        ui.overlays().showPopup("menu", menu, trigger.bounds(), true, true, dismissedCount::incrementAndGet);
        ui.render(canvas, 800f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        ui.focus(menuItem);
        assertSame(menuItem, ui.focusedNode());
        assertTrue(ui.keyDown(KeyCode.ESCAPE, 0));
        assertFalse(ui.overlays().isOpen("menu"));
        assertEquals(2, dismissedCount.get());
        assertSame(trigger, ui.focusedNode());
    }

    @Test
    void modalEmitsScrimBlocksBackgroundClicksTrapsTabFocusAndRestoresFocusOnDismiss() {
        AtomicInteger bgClicks = new AtomicInteger();
        BevelButton bgBtn = Ui.button("Background").id("bg").size(160f, 44f).onClick(bgClicks::incrementAndGet);
        ScrollArea bgScroll = Ui.scrollArea().size(200f, 80f).gap(8f);
        for (int i = 0; i < 6; i++) {
            bgScroll.add(Ui.button("Row " + i).height(32f).widthPercent(1f));
        }
        UiRoot ui = new UiRoot(Ui.column().fillSize().padding(20f).gap(12f).children(bgBtn, bgScroll));
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 800f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        ui.focus(bgBtn);

        BevelButton okBtn = Ui.button("Confirm").id("ok").size(100f, 36f);
        BevelButton cancelBtn = Ui.button("Cancel").id("cancel").size(100f, 36f);
        Box dialog = Ui.row().size(320f, 160f).padding(16f).gap(12f).children(okBtn, cancelBtn);
        OverlayEntry modal = ui.overlays().showModal("confirm", dialog, false, null);

        canvas.clear();
        ui.render(canvas, 800f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Modal must be centered inside viewport.
        assertEquals((800f - 320f) * 0.5f, modal.bounds().x(), 1f);
        assertEquals((600f - 160f) * 0.5f, modal.bounds().y(), 1f);

        // Scrim surface with theme overlayScrim must be emitted after NextStratum.
        int expectedScrim = RodelThemes.DARK.semantics().overlayScrim();
        assertTrue(canvas.commands().stream().anyMatch(DrawCommand.NextStratum.class::isInstance));
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Surface s
                && s.fillTop() == expectedScrim
                && s.bounds().width() == 800f
                && s.bounds().height() == 600f
        ), "Modal must emit full-viewport scrim surface using theme overlayScrim token");

        // Clicking and scrolling over background controls must be blocked while modal is open.
        assertTrue(ui.pointerDown(bgBtn.bounds().x() + 10f, bgBtn.bounds().y() + 10f, 0));
        ui.pointerUp(bgBtn.bounds().x() + 10f, bgBtn.bounds().y() + 10f, 0);
        assertEquals(0, bgClicks.get());
        assertFalse(bgBtn.isHovered());
        assertFalse(ui.mouseScrolled(bgScroll.bounds().x() + 10f, bgScroll.bounds().y() + 10f, 0, -2.0));
        assertEquals(0f, bgScroll.scrollY(), 0.01f);

        // Modal immediately takes focus off background controls so background text inputs cannot receive typing.
        assertSame(okBtn, ui.focusedNode());
        // Attempting to force focus back onto a background node while modal is open must be rejected.
        ui.focus(bgBtn);
        assertSame(okBtn, ui.focusedNode());

        // Tabbing must trap focus strictly between okBtn and cancelBtn inside the modal.
        assertTrue(ui.keyDown(KeyCode.TAB, 0));
        assertSame(cancelBtn, ui.focusedNode());
        assertTrue(ui.keyDown(KeyCode.TAB, 0));
        assertSame(okBtn, ui.focusedNode());
        assertTrue(ui.keyDown(KeyCode.TAB, KeyCode.MOD_SHIFT));
        assertSame(cancelBtn, ui.focusedNode());

        // Non-light-dismiss modal consumes Escape (preventing host screen from closing) while staying open.
        assertTrue(ui.keyDown(KeyCode.ESCAPE, 0));
        assertTrue(ui.overlays().isOpen("confirm"));

        // Explicit dismiss restores focus to bgBtn.
        assertTrue(ui.overlays().dismiss("confirm"));
        assertFalse(ui.overlays().hasModal());
        assertSame(bgBtn, ui.focusedNode());
    }

    @Test
    void secondaryButtonDoesNotCancelDragAndPopupScrollDoesNotBleedToBackground() {
        BevelButton dragBtn = Ui.button("Drag").id("drag").size(140f, 40f);
        ScrollArea bgScroll = Ui.scrollArea().size(200f, 80f).gap(8f);
        for (int i = 0; i < 6; i++) {
            bgScroll.add(Ui.button("Bg " + i).height(32f).widthPercent(1f));
        }
        UiRoot ui = new UiRoot(Ui.column().fillSize().padding(20f).gap(12f).children(dragBtn, bgScroll));
        ui.render(new RecordingCanvas(), 500f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        float bx = dragBtn.bounds().x() + 10f;
        float by = dragBtn.bounds().y() + 10f;
        assertTrue(ui.pointerDown(bx, by, 0));
        assertTrue(dragBtn.isPressed());
        // Pressing/releasing right mouse button must NOT terminate the active left-button capture.
        assertTrue(ui.pointerDown(bx, by, 1));
        assertFalse(ui.pointerUp(bx, by, 1));
        assertTrue(dragBtn.isPressed());
        assertTrue(ui.pointerUp(bx, by, 0));
        assertFalse(dragBtn.isPressed());

        // Scrolling inside a non-modal popup at its scroll boundary must NOT scroll the background ScrollArea.
        ScrollArea popupScroll = Ui.scrollArea().size(180f, 70f).gap(4f);
        popupScroll.add(Ui.button("Only One").height(30f).widthPercent(1f));
        Rect anchor = new Rect(bgScroll.bounds().x(), bgScroll.bounds().y() - 10f, 180f, 10f);
        ui.overlays().showPopup("popup-scroll", popupScroll, anchor, true, true, null);
        ui.render(new RecordingCanvas(), 500f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.mouseScrolled(popupScroll.bounds().x() + 10f, popupScroll.bounds().y() + 10f, 0.0, -2.0));
        assertEquals(0f, bgScroll.scrollY(), 0.01f);
    }

    @Test
    void shortcutRegistryMatchesExactModifiersAndUiRootDispatchesCtrlFAndShiftF9() {
        ShortcutRegistry registry = new ShortcutRegistry();
        AtomicInteger findHits = new AtomicInteger();
        AtomicInteger shiftFindHits = new AtomicInteger();
        registry.register(KeyCode.F, KeyCode.MOD_CONTROL, findHits::incrementAndGet);
        registry.register(KeyCode.F, KeyCode.MOD_CONTROL | KeyCode.MOD_SHIFT, shiftFindHits::incrementAndGet);

        assertFalse(registry.dispatch(KeyCode.F, 0));
        assertTrue(registry.dispatch(KeyCode.F, KeyCode.MOD_CONTROL));
        assertEquals(1, findHits.get());
        assertEquals(0, shiftFindHits.get());

        assertTrue(registry.dispatch(KeyCode.F, KeyCode.MOD_CONTROL | KeyCode.MOD_SHIFT));
        assertEquals(1, findHits.get());
        assertEquals(1, shiftFindHits.get());

        // Verify UiRoot shortcut dispatch + F9 vs Shift+F9 behavior.
        UiRoot ui = new UiRoot(Ui.box().fillSize());
        AtomicBoolean ctrlFFired = new AtomicBoolean(false);
        AtomicBoolean shiftF9Fired = new AtomicBoolean(false);
        ui.shortcuts().register(KeyCode.F, KeyCode.MOD_CONTROL, () -> ctrlFFired.set(true));
        ui.shortcuts().register(KeyCode.F9, KeyCode.MOD_SHIFT, () -> shiftF9Fired.set(true));

        assertTrue(ui.keyDown(KeyCode.F, KeyCode.MOD_CONTROL));
        assertTrue(ctrlFFired.get());

        assertTrue(ui.keyDown(KeyCode.F9, KeyCode.MOD_SHIFT));
        assertTrue(shiftF9Fired.get());
        assertFalse(ui.inspector().isEnabled(), "Shift+F9 must NOT toggle F9 inspector");

        assertTrue(ui.keyDown(KeyCode.F9, 0));
        assertTrue(ui.inspector().isEnabled(), "Unmodified F9 must toggle inspector");
    }

    @Test
    void multiClickTextInputImePreeditAndPlatformServicesSyncProperly() {
        TestTextNode input = new TestTextNode().id("search");
        BevelButton other = Ui.button("Other").id("other").size(120f, 36f);
        UiRoot ui = new UiRoot(Ui.column().fillSize().padding(20f).gap(12f).children(input, other));
        RecordingPlatformServices platform = new RecordingPlatformServices();
        ui.setPlatformServices(platform);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 600f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        float ix = input.bounds().x() + 20f;
        float iy = input.bounds().y() + 18f;

        // Hover over text node updates cursor to IBEAM.
        ui.pointerMoved(ix, iy);
        assertEquals(CursorShape.IBEAM, ui.currentCursor());
        assertEquals(CursorShape.IBEAM, platform.cursorUpdates.getLast());

        // Three rapid clicks within 5px produce clickCount 1, 2, 3.
        for (int i = 0; i < 3; i++) {
            assertTrue(ui.pointerDown(ix, iy, 0));
            assertTrue(ui.pointerUp(ix, iy, 0));
        }
        assertEquals(List.of(1, 2, 3), input.clickCounts);

        // Moving > 5px away resets clickCount to 1.
        assertTrue(ui.pointerDown(ix + 12f, iy, 0));
        assertTrue(ui.pointerUp(ix + 12f, iy, 0));
        assertEquals(List.of(1, 2, 3, 1), input.clickCounts);

        // Releasing outside does NOT trigger onPointerClick.
        assertTrue(ui.pointerDown(ix, iy, 0));
        ui.pointerUp(580f, 380f, 0);
        assertEquals(4, input.clickCounts.size());

        // Focusing text-accepting node activates platform IME with bounds and capturesTextInput() == true.
        assertTrue(ui.capturesTextInput());
        assertTrue(platform.textInputStates.getLast());
        assertEquals(input.bounds(), platform.textInputBounds.getLast());

        // Ancestor visual offsets propagate into transformed textInputBounds for IME candidate positioning.
        input.visual().offsetX(30f).offsetY(-12f);
        Rect shiftedIme = input.textInputBounds();
        assertNotNull(shiftedIme);
        assertEquals(input.bounds().x() + 30f, shiftedIme.x(), 0.01f);
        assertEquals(input.bounds().y() - 12f, shiftedIme.y(), 0.01f);
        input.visual().offsetX(0f).offsetY(0f);

        // Left/Right arrows must NOT steal focus away from a text-accepting node.
        assertTrue(ui.keyDown(KeyCode.LEFT, 0));
        assertTrue(ui.keyDown(KeyCode.RIGHT, 0));
        assertSame(input, ui.focusedNode());

        // charTyped, preeditUpdated, and keyUp route directly to focused text node.
        assertTrue(ui.charTyped('H'));
        assertTrue(ui.charTyped('i'));
        assertEquals("Hi", input.typed.toString());

        PreeditState preedit = new PreeditState("nihao", 5, List.of("ni", "hao"), 1);
        assertTrue(ui.preeditUpdated(preedit));
        assertEquals(preedit, input.lastPreedit);
        assertFalse(input.lastPreedit.isEmpty());

        assertTrue(ui.keyUp(KeyCode.A, 0));
        assertEquals(List.of(KeyCode.A), input.keyUps);

        // Blurring deactivates platform IME and capturesTextInput() becomes false.
        ui.focus(other);
        assertFalse(ui.capturesTextInput());
        assertFalse(platform.textInputStates.getLast());
        assertNull(platform.textInputBounds.getLast());
    }

    @Test
    void recordingCanvasCapturesTextureDrawCommandsAndScrollIntoViewWorks() {
        RecordingCanvas canvas = new RecordingCanvas();
        TextureHandle handle = new TextureHandle("world_icon_1", 64, 64);
        Rect bounds = new Rect(10f, 20f, 48f, 48f);

        canvas.texture(bounds, handle, 0xFFFFFFFF);
        canvas.texture(bounds, handle, 0.25f, 0.25f, 0.75f, 0.75f, 0xCCFFFFFF);

        assertEquals(2, canvas.commands().size());
        DrawCommand.Texture full = assertInstanceOf(DrawCommand.Texture.class, canvas.commands().get(0));
        assertEquals(handle, full.handle());
        assertEquals(0f, full.u0());
        assertEquals(0f, full.v0());
        assertEquals(1f, full.u1());
        assertEquals(1f, full.v1());

        DrawCommand.Texture cropped = assertInstanceOf(DrawCommand.Texture.class, canvas.commands().get(1));
        assertEquals(0.25f, cropped.u0());
        assertEquals(0.75f, cropped.v1());
        assertEquals(0xCCFFFFFF, cropped.tintColor());

        // Verify ScrollArea.scrollIntoView brings off-screen child into view.
        ScrollArea scroller = Ui.scrollArea().size(200f, 80f).gap(8f);
        List<BevelButton> items = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            BevelButton item = Ui.button("Item " + i).height(32f).widthPercent(1f);
            items.add(item);
            scroller.add(item);
        }
        UiRoot ui = new UiRoot(Ui.box().fillSize().children(scroller));
        ui.render(new RecordingCanvas(), 300f, 200f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        BevelButton last = items.getLast();
        assertTrue(last.bounds().bottom() > scroller.bounds().bottom());
        scroller.scrollIntoView(last);
        assertTrue(scroller.scrollY() > 0f);
        assertTrue(last.bounds().bottom() <= scroller.bounds().bottom() + 0.5f);
    }

    private static final class CursorRequestNode extends UiNode<CursorRequestNode> {
        CursorRequestNode() {
            size(100f, 40f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            ctx.requestCursor(CursorShape.RESIZE_EW);
        }
    }

    @Test
    void customNodeCanRequestCursorDuringRender() {
        CursorRequestNode resizer = new CursorRequestNode();
        UiRoot ui = new UiRoot(Ui.box().fillSize().children(resizer));
        RecordingPlatformServices platform = new RecordingPlatformServices();
        ui.setPlatformServices(platform);

        ui.render(new RecordingCanvas(), 400f, 300f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertEquals(CursorShape.RESIZE_EW, ui.currentCursor());
        assertEquals(CursorShape.RESIZE_EW, platform.cursorUpdates.getLast());
    }

    @Test
    void composingNodeBlocksTabArrowFocusStealAndShortcuts() {
        TestTextNode input = new TestTextNode().id("composer");
        BevelButton other = Ui.button("Other").id("other").size(120f, 36f);
        UiRoot ui = new UiRoot(Ui.column().fillSize().padding(20f).gap(12f).children(input, other));
        AtomicBoolean shortcutFired = new AtomicBoolean(false);
        ui.shortcuts().register(KeyCode.F, KeyCode.MOD_CONTROL, () -> shortcutFired.set(true));
        ui.render(new RecordingCanvas(), 600f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        ui.focus(input);
        assertTrue(ui.preeditUpdated(new PreeditState("ce", 2, List.of("ce"), 0)));
        assertTrue(ui.isComposingText());

        assertTrue(ui.keyDown(KeyCode.TAB, 0));
        assertSame(input, ui.focusedNode(), "TAB must not steal focus while composing");
        assertTrue(ui.keyDown(KeyCode.UP, 0));
        assertTrue(ui.keyDown(KeyCode.DOWN, 0));
        assertSame(input, ui.focusedNode(), "UP/DOWN must not steal focus from a text node");
        assertFalse(ui.keyDown(KeyCode.F, KeyCode.MOD_CONTROL));
        assertFalse(shortcutFired.get(), "Shortcuts must be suppressed while composing");

        // Clearing preedit restores normal TAB traversal.
        assertTrue(ui.preeditUpdated(PreeditState.EMPTY));
        assertFalse(ui.isComposingText());
        assertTrue(ui.keyDown(KeyCode.TAB, 0));
        assertSame(other, ui.focusedNode());
    }
}
