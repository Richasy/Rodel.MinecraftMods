package io.github.richasy.rodel.ui.core;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.PlatformServices;
import io.github.richasy.rodel.ui.core.input.PreeditState;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Checkbox;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.Flyout;
import io.github.richasy.rodel.ui.core.widget.ImageView;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.KeybindRecorder;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ModalDialog;
import io.github.richasy.rodel.ui.core.widget.NavRail;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.Slider;
import io.github.richasy.rodel.ui.core.widget.TabStrip;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

final class DesktopWidgetsTest {

    private static final class MemoryPlatform implements PlatformServices {
        String clipboard = "";
        @Nullable Rect lastImeBounds;
        boolean imeActive;
        int updateCount;
        int clearCompositionCount;

        @Override
        public String getClipboard() {
            return clipboard;
        }

        @Override
        public void setClipboard(String text) {
            clipboard = text;
        }

        @Override
        public void setCursor(CursorShape shape) {}

        @Override
        public void updateTextInput(boolean active, @Nullable Rect logicalBounds) {
            imeActive = active;
            lastImeBounds = logicalBounds;
            updateCount++;
        }

        @Override
        public void clearTextInputComposition() {
            clearCompositionCount++;
        }
    }

    @Test
    void textInputSupportsTypingSelectionClipboardWordNavImePreeditAndSearchEscapeClear() {
        AtomicReference<String> lastSubmitted = new AtomicReference<>("");
        TextInput input = Ui.textInput()
            .id("field")
            .width(260f)
            .validator(s -> s.length() < 3 ? "Too short" : null)
            .onSubmit(lastSubmitted::set);
        TextInput search = Ui.searchBox("Find...")
            .id("search")
            .shortcutHint("Ctrl+F")
            .width(260f);

        UiRoot ui = new UiRoot(Ui.column().fillSize().padding(20f).gap(12f).children(input, search));
        MemoryPlatform platform = new MemoryPlatform();
        ui.setPlatformServices(platform);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 600f, 300f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Focus & type text (control chars < 32 ignored).
        ui.focus(input);
        assertTrue(platform.imeActive);
        assertEquals(CursorShape.IBEAM, input.preferredCursor());
        assertFalse(ui.charTyped(10));
        for (char c : "hello world".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        assertEquals("hello world", input.text());
        assertTrue(input.isValid());

        // Double-click selects word; Ctrl+C copies to clipboard.
        float worldX = input.bounds().x() + 10f + TextMeasurer.MONOSPACE_TEST.measureWidth("hello wo", io.github.richasy.rodel.ui.core.scene.FontRole.UI_REGULAR, 14f);
        float midY = input.bounds().y() + input.bounds().height() * 0.5f;
        assertTrue(ui.pointerDown(worldX, midY, 0));
        assertTrue(ui.pointerUp(worldX, midY, 0));
        assertTrue(ui.pointerDown(worldX, midY, 0));
        assertTrue(ui.pointerUp(worldX, midY, 0));
        assertEquals("world", input.selectedText());
        assertTrue(ui.keyDown(KeyCode.C, KeyCode.MOD_CONTROL));
        assertEquals("world", platform.clipboard);

        // Triple-click selects all; Ctrl+X cuts to clipboard; Ctrl+V pastes back.
        assertTrue(ui.pointerDown(worldX, midY, 0));
        assertTrue(ui.pointerUp(worldX, midY, 0));
        assertEquals("hello world", input.selectedText());
        assertTrue(ui.keyDown(KeyCode.X, KeyCode.MOD_CONTROL));
        assertEquals("", input.text());
        assertEquals("hello world", platform.clipboard);
        assertFalse(input.isValid());
        assertEquals("Too short", input.effectiveError());

        assertTrue(ui.keyDown(KeyCode.V, KeyCode.MOD_CONTROL));
        assertEquals("hello world", input.text());

        // Word backspace & Delete.
        assertTrue(ui.keyDown(KeyCode.BACKSPACE, KeyCode.MOD_CONTROL));
        assertEquals("hello ", input.text());
        assertTrue(ui.keyDown(KeyCode.HOME, 0));
        assertTrue(ui.keyDown(KeyCode.DELETE, KeyCode.MOD_CONTROL));
        assertEquals("", input.text());

        // Ctrl+A & Enter submit.
        for (char c : "abc".toCharArray()) {
            ui.charTyped(c);
        }
        assertTrue(ui.keyDown(KeyCode.A, KeyCode.MOD_CONTROL));
        assertEquals("abc", input.selectedText());
        assertTrue(ui.keyDown(KeyCode.ENTER, 0));
        assertEquals("abc", lastSubmitted.get());

        // CJK IME preedit renders inline text + underline + focused block highlight and anchors textInputBounds near caret.
        input.setCaret(3, false);
        PreeditState preedit = new PreeditState("nihao", 5, List.of("ni", "hao"), 1);
        assertTrue(ui.preeditUpdated(preedit));
        canvas.clear();
        ui.render(canvas, 600f, 300f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && t.text().contains("abcnihao")
        ));
        assertNotNull(platform.lastImeBounds);
        assertTrue(platform.lastImeBounds.x() > input.bounds().x());

        // Committing CJK char clears preedit.
        assertTrue(ui.charTyped('你'));
        assertTrue(input.preedit().isEmpty());
        assertEquals("abc你", input.text());

        // Supplementary-plane Unicode surrogate pair deletes cleanly as a single code point.
        assertTrue(ui.charTyped(0x1F600));
        assertEquals("abc你\uD83D\uDE00", input.text());
        assertTrue(ui.keyDown(KeyCode.BACKSPACE, 0));
        assertEquals("abc你", input.text());

        // IME preedit over a selection renders replacing the selection (matching commit semantics).
        input.text("abcd");
        input.setCaret(1, false);
        input.setCaret(3, true);
        assertEquals("bc", input.selectedText());
        assertTrue(ui.preeditUpdated(new PreeditState("中", 1, List.of("中"), 0)));
        canvas.clear();
        ui.render(canvas, 600f, 300f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "a中d".equals(t.text())
        ), "Preedit over selection must preview replacing selection range");
        assertTrue(ui.charTyped('中'));
        assertEquals("a中d", input.text());

        // SearchBox: Escape clears text and consumes Escape; second Escape does NOT consume.
        ui.focus(search);
        for (char c : "shader".toCharArray()) {
            ui.charTyped(c);
        }
        assertEquals("shader", search.text());
        assertTrue(ui.keyDown(KeyCode.ESCAPE, 0));
        assertEquals("", search.text());
        assertFalse(ui.keyDown(KeyCode.ESCAPE, 0));
    }

    @Test
    void segmentedControlStepsAcrossEnabledItemsViaClickAndKeyboard() {
        List<String> changes = new ArrayList<>();
        SegmentedControl<String> seg = Ui.segmented(
            List.of(
                SegmentedControl.Item.of("fast", "Fast"),
                new SegmentedControl.Item<>("locked", "Locked", null, false, "Unavailable"),
                SegmentedControl.Item.of("fancy", "Fancy"),
                SegmentedControl.Item.of("fabulous", "Fabulous")
            ),
            "fast"
        ).onChange(changes::add);

        UiRoot ui = new UiRoot(Ui.box().fillSize().padding(20f).children(seg));
        ui.render(new RecordingCanvas(), 500f, 200f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Right arrow skips disabled item "locked" and lands on "fancy".
        ui.focus(seg);
        assertTrue(ui.keyDown(KeyCode.RIGHT, 0));
        assertEquals("fancy", seg.value());
        assertTrue(ui.keyDown(KeyCode.END, 0));
        assertEquals("fabulous", seg.value());
        assertTrue(ui.keyDown(KeyCode.HOME, 0));
        assertEquals("fast", seg.value());

        // Click on last segment directly.
        UiNode<?> lastSegment = seg.children().getLast();
        float cx = lastSegment.bounds().x() + lastSegment.bounds().width() * 0.5f;
        float cy = lastSegment.bounds().y() + lastSegment.bounds().height() * 0.5f;
        assertTrue(ui.pointerDown(cx, cy, 0));
        assertTrue(ui.pointerUp(cx, cy, 0));
        assertEquals("fabulous", seg.value());
        assertEquals(List.of("fancy", "fabulous", "fast", "fabulous"), changes);
    }

    @Test
    void comboBoxOpensAnchoredSearchablePopupSelectsItemAndLightDismisses() {
        List<ComboBox.Item<String>> items = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            items.add(ComboBox.Item.of("lang_" + i, "Language " + i, "Code " + i, IconId.LANGUAGE));
        }
        AtomicReference<String> selected = new AtomicReference<>("lang_0");
        ComboBox<String> combo = Ui.comboBox(items, "lang_0").id("lang-combo").width(220f).onChange(selected::set);
        BevelButton outside = Ui.button("Outside").size(100f, 34f);

        UiRoot ui = new UiRoot(Ui.row().fillSize().padding(20f).gap(20f).children(combo, outside));
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 600f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(combo.isSearchable(), "ComboBox with >8 items must automatically enable search filter");

        // Click trigger to open popup.
        float tx = combo.bounds().x() + 30f;
        float ty = combo.bounds().y() + 16f;
        assertTrue(ui.pointerDown(tx, ty, 0));
        assertTrue(ui.pointerUp(tx, ty, 0));
        assertTrue(combo.isOpen());

        canvas.clear();
        ui.render(canvas, 600f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Verify popup ScrollArea preserves full 44px row heights and overflows cleanly.
        ScrollArea popupList = assertInstanceOf(ScrollArea.class, ui.findById("combobox-popup-lang-combo-list"));
        assertTrue(popupList.maxScrollY() > 0f, "ComboBox popup with 10 subtitle items must be scrollable");
        UiNode<?> firstOption = ui.findById("combobox-popup-lang-combo-item-0");
        assertNotNull(firstOption);
        assertEquals(44f, firstOption.bounds().height(), 0.5f);

        // Filter box should be auto-focused; typing "7" filters list down to Language 7, Enter selects it!
        assertInstanceOf(TextInput.class, ui.focusedNode());
        assertTrue(ui.charTyped('7'));
        ui.render(canvas, 600f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.keyDown(KeyCode.ENTER, 0));
        assertEquals("lang_7", combo.value());
        assertEquals("lang_7", selected.get());
        assertFalse(combo.isOpen());
        assertSame(combo, ui.focusedNode(), "Closing ComboBox popup must restore focus to trigger");

        // Reopen and light-dismiss by clicking outside.
        combo.openPopup();
        ui.render(canvas, 600f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(combo.isOpen());
        assertTrue(ui.pointerDown(outside.bounds().x() + 10f, outside.bounds().y() + 10f, 0));
        assertFalse(combo.isOpen());
    }

    @Test
    void checkboxTogglesCheckedAndIndeterminateStates() {
        AtomicBoolean lastValue = new AtomicBoolean(false);
        Checkbox cb = Ui.checkbox("Enable feature", false)
            .subtitle("Applies immediately")
            .indeterminate(true)
            .onChange(lastValue::set);

        UiRoot ui = new UiRoot(Ui.box().fillSize().padding(20f).children(cb));
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 400f, 200f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Indeterminate renders SUBTRACT icon.
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Icon ic && ic.icon() == IconId.SUBTRACT
        ));

        // Clicking indeterminate clears indeterminate and checks the box.
        assertTrue(ui.pointerDown(cb.bounds().x() + 8f, cb.bounds().y() + 8f, 0));
        assertTrue(ui.pointerUp(cb.bounds().x() + 8f, cb.bounds().y() + 8f, 0));
        assertTrue(cb.isChecked());
        assertFalse(cb.isIndeterminate());
        assertTrue(lastValue.get());

        canvas.clear();
        ui.render(canvas, 400f, 200f, 0.1f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Icon ic && ic.icon() == IconId.CHECK
        ));

        // Space key toggles off.
        ui.focus(cb);
        assertTrue(ui.keyDown(KeyCode.SPACE, 0));
        assertFalse(cb.isChecked());
        assertFalse(lastValue.get());
    }

    @Test
    void navRailAndTabStripEnforceStrictSelectionIndicatorDiscipline() {
        AtomicReference<String> navSelected = new AtomicReference<>("general");
        NavRail<String> nav = Ui.navRail(
            List.of(
                NavRail.Item.of("general", "General", IconId.SETTINGS, "3", Badge.Tone.NEUTRAL),
                NavRail.Item.of("video", "Video", IconId.DISPLAY),
                NavRail.Item.of("audio", "Audio", IconId.VOLUME)
            ),
            "general"
        ).onSelect(navSelected::set);

        AtomicReference<String> tabSelected = new AtomicReference<>("a");
        TabStrip<String> tabs = Ui.tabStrip(
            List.of(
                TabStrip.Tab.of("a", "Overview", IconId.GRID),
                TabStrip.Tab.of("b", "Details", IconId.LIST)
            ),
            "a"
        ).onSelect(tabSelected::set);

        UiRoot ui = new UiRoot(Ui.row().fillSize().padding(12f).gap(12f).children(nav, tabs));
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 700f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Hover unselected "video" nav item: MUST NOT draw a 3px left Selection Indicator pill on it!
        UiNode<?> videoItem = nav.children().get(1);
        ui.pointerMoved(videoItem.bounds().x() + 20f, videoItem.bounds().y() + 18f);
        canvas.clear();
        ui.render(canvas, 700f, 400f, 0.05f, TextMeasurer.MONOSPACE_TEST);

        long pillCount = canvas.commands().stream()
            .filter(cmd -> cmd instanceof DrawCommand.Surface s
                && Math.abs(s.bounds().width() - 3f) < 0.01f
                && s.fillTop() == RodelThemes.DARK.primary()
                && s.bounds().x() >= nav.bounds().x()
                && s.bounds().x() <= nav.bounds().right())
            .count();
        assertEquals(1L, pillCount, "NavRail must render the 3px left Selection Indicator strictly on the selected item only");

        // Down arrow moves selection to "video".
        ui.focus(nav);
        assertTrue(ui.keyDown(KeyCode.DOWN, 0));
        assertEquals("video", nav.selected());
        assertEquals("video", navSelected.get());

        // TabStrip switches to "b" via Right arrow and draws exactly one 2.5px bottom underline.
        ui.focus(tabs);
        assertTrue(ui.keyDown(KeyCode.RIGHT, 0));
        assertEquals("b", tabs.selected());
        assertEquals("b", tabSelected.get());
        canvas.clear();
        ui.render(canvas, 700f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        long tabUnderlines = canvas.commands().stream()
            .filter(cmd -> cmd instanceof DrawCommand.Surface s
                && Math.abs(s.bounds().height() - 2.5f) < 0.01f
                && s.fillTop() == RodelThemes.DARK.primary())
            .count();
        assertEquals(1L, tabUnderlines, "TabStrip must draw bottom 2.5px underline strictly on selected tab");
    }

    @Test
    void settingRowGroupCardModalFlyoutAndKeybindRecorderWorkEndToEnd() {
        AtomicBoolean primaryClicked = new AtomicBoolean(false);
        AtomicReference<String> captured = new AtomicReference<>("");
        AtomicBoolean unbound = new AtomicBoolean(false);
        AtomicBoolean reset = new AtomicBoolean(false);

        KeybindRecorder recorder = Ui.keybindRecorder("L-Shift")
            .defaultLabel("L-Shift")
            .conflict(true, "Duplicate keybind")
            .onKeyCapture((code, mods) -> captured.set(KeybindRecorder.formatKey(code, mods)))
            .onMouseCapture(btn -> captured.set(KeybindRecorder.formatMouseButton(btn)))
            .onUnbind(() -> unbound.set(true))
            .onReset(() -> reset.set(true));

        SettingRow row = Ui.settingRow("Sneak", "Hold to crouch")
            .icon(IconId.KEYBOARD)
            .badge("Modified", Badge.Tone.WARNING)
            .highlighted(true)
            .control(recorder);
        SettingRow secondRow = Ui.settingRow("Auto Jump").control(Ui.toggle(true).showStateText(true));
        SettingGroupCard card = Ui.settingGroup("Controls")
            .subtitle("Movement bindings")
            .row(row, secondRow);

        UiRoot ui = new UiRoot(Ui.column().fillSize().padding(20f).children(card));
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 700f, 500f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Highlighted SettingRow uses subtle selectionSurface wash ONLY — NEVER a 3px left Selection Indicator pill!
        assertTrue(canvas.commands().stream().noneMatch(
            cmd -> cmd instanceof DrawCommand.Surface s
                && Math.abs(s.bounds().width() - 3f) < 0.01f
                && s.fillTop() == RodelThemes.DARK.primary()
        ), "Search-highlighted SettingRow must NOT draw the 3px left Selection Indicator reserved strictly for selected items");

        // KeybindRecorder: click to record -> press K -> captures "K".
        float rx = recorder.bounds().x() + 24f;
        float ry = recorder.bounds().y() + 16f;
        assertTrue(ui.pointerDown(rx, ry, 0));
        assertTrue(ui.pointerUp(rx, ry, 0));
        assertTrue(recorder.isRecording());
        assertTrue(ui.keyDown(KeyCode.K, KeyCode.MOD_CONTROL));
        assertFalse(recorder.isRecording());
        assertEquals("Ctrl+K", captured.get());
        assertEquals("Ctrl+K", recorder.bindingLabel());
        assertTrue(recorder.isModified());

        // Record again -> right-click captures Mouse 2.
        recorder.startRecording();
        assertTrue(ui.pointerDown(rx, ry, 1));
        assertTrue(ui.pointerUp(rx, ry, 1));
        assertEquals("Mouse 2", captured.get());

        // Record again -> Escape unbinds.
        recorder.startRecording();
        assertTrue(ui.keyDown(KeyCode.ESCAPE, 0));
        assertTrue(unbound.get());
        assertEquals("Unbound", recorder.bindingLabel());

        // Click reset button restores defaultLabel.
        ui.render(canvas, 700f, 500f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        float resetX = recorder.bounds().right() - 10f;
        assertTrue(ui.pointerDown(resetX, ry, 0));
        assertTrue(ui.pointerUp(resetX, ry, 0));
        assertTrue(reset.get());
        assertEquals("L-Shift", recorder.bindingLabel());

        // ModalDialog mounts via OverlayHost, renders scrim, invokes primaryAction, and dismisses.
        ModalDialog dialog = Ui.modalDialog("Confirm")
            .subtitle("Reset settings?")
            .icon(IconId.WARNING)
            .body(Ui.label("All controls will return to defaults."))
            .secondaryAction("Cancel", null)
            .primaryAction("Reset All Preferences", () -> primaryClicked.set(true));
        dialog.openOn(ui, "test-modal", true, null);
        ui.render(canvas, 700f, 500f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.overlays().hasModal());
        assertNull(dialog.findById("modal-close"), "ModalDialog must not render a top-right close button by default");

        BevelButton resetBtn = findButtonByLabel(dialog, "Reset All Preferences");
        BevelButton cancelBtn = findButtonByLabel(dialog, "Cancel");
        assertNotNull(resetBtn);
        assertNotNull(cancelBtn);
        // Footer buttons must evenly divide full footer width and ALWAYS place Cancel on the right,
        // even when secondaryAction was registered before primaryAction.
        assertEquals(resetBtn.bounds().width(), cancelBtn.bounds().width(), 1.5f,
            "ModalDialog footer buttons must evenly divide footer width");
        assertTrue(resetBtn.bounds().right() < cancelBtn.bounds().x(),
            "Cancel button must always be anchored to the right of the primary action");
        assertEquals(dialog.bounds().x() + 18f, resetBtn.bounds().x(), 1.5f,
            "Leftmost footer button must align flush to modal footer left padding");
        assertEquals(dialog.bounds().right() - 18f, cancelBtn.bounds().right(), 1.5f,
            "Rightmost footer button must align flush to modal footer right padding");
        assertTrue(ui.pointerDown(resetBtn.bounds().x() + 10f, resetBtn.bounds().y() + 10f, 0));
        assertTrue(ui.pointerUp(resetBtn.bounds().x() + 10f, resetBtn.bounds().y() + 10f, 0));
        assertTrue(primaryClicked.get());
        assertFalse(ui.overlays().hasModal());

        // Flyout mounts anchored popup and light-dismisses on outside click.
        Flyout flyout = Ui.flyout().title("Info").body(Ui.label("Anchored body"));
        flyout.showAnchored(ui, "test-flyout", new Rect(40f, 40f, 120f, 32f), false, null);
        ui.render(canvas, 700f, 500f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.overlays().isOpen("test-flyout"));
        assertTrue(ui.pointerDown(650f, 450f, 0));
        assertFalse(ui.overlays().isOpen("test-flyout"));
    }

    @Test
    void sliderReadoutDefaultResetScrollAreaThumbDragAndMediaFeedbackWidgetsWork() {
        AtomicReference<Double> sliderVal = new AtomicReference<>(20.0);
        Slider slider = Ui.slider(20.0)
            .range(2.0, 32.0)
            .step(1.0)
            .defaultValue(16.0)
            .width(240f)
            .valueFormatter(v -> Math.round(v) + " chunks")
            .onChange(sliderVal::set);

        ScrollArea scroller = Ui.scrollArea().size(220f, 100f).gap(6f);
        for (int i = 0; i < 10; i++) {
            scroller.add(Ui.button("Row " + i).height(32f).widthPercent(1f));
        }

        AtomicBoolean infoAction = new AtomicBoolean(false);
        InfoBar infoBar = Ui.infoBar(InfoBar.Tone.WARNING, "Notice", "Check GPU drivers")
            .action("Details", () -> infoAction.set(true));
        ProgressBar progress = Ui.progressBar(0.75).showPercentage(true).width(220f);
        ProgressBar indet = Ui.indeterminateProgressBar().width(220f);
        ImageView withTex = Ui.image(new TextureHandle("world_thumb", 64, 64)).size(48f, 48f);
        ImageView fallbackImg = Ui.image(null).size(48f, 48f);
        EmptyState empty = Ui.emptyState(IconId.SEARCH, "Empty", "Nothing here").action("Retry", () -> {});
        ToggleSwitch toggleWithText = Ui.toggle(false).stateLabels("Enabled", "Disabled");

        UiRoot ui = new UiRoot(Ui.column().fillSize().padding(16f).gap(10f).children(
            slider, scroller, infoBar, progress, indet, withTex, fallbackImg, empty, toggleWithText
        ));
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 600f, 800f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Slider renders formatted readout pill and supports Shift fine stepping + right-click default reset.
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "20 chunks".equals(t.text())
        ));
        ui.focus(slider);
        assertTrue(ui.keyDown(KeyCode.RIGHT, KeyCode.MOD_SHIFT));
        assertEquals(20.2, slider.value(), 1e-4);
        assertTrue(ui.pointerDown(slider.bounds().x() + 30f, slider.bounds().y() + 14f, 1));
        assertTrue(ui.pointerUp(slider.bounds().x() + 30f, slider.bounds().y() + 14f, 1));
        assertEquals(16.0, slider.value(), 1e-4);
        assertEquals(16.0, sliderVal.get(), 1e-4);

        // ScrollArea thumb drag on right edge scrolls downward even though children span widthPercent(1f).
        float sbX = scroller.bounds().right() - 4f;
        float sbTopY = scroller.bounds().y() + 8f;
        float sbBottomY = scroller.bounds().bottom() - 8f;
        assertTrue(ui.pointerDown(sbX, sbTopY, 0));
        ui.pointerMoved(sbX, sbBottomY);
        ui.pointerUp(sbX, sbBottomY, 0);
        assertTrue(scroller.scrollY() > 40f, "Dragging scrollbar thumb must scroll viewport downward");

        // ProgressBar, ImageView (texture + fallback), InfoBar, and ToggleSwitch state text all emit cleanly.
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "75%".equals(t.text())
        ));
        assertTrue(canvas.commands().stream().anyMatch(DrawCommand.Texture.class::isInstance));
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "Disabled".equals(t.text())
        ));

        BevelButton detailsBtn = findButtonByLabel(infoBar, "Details");
        assertNotNull(detailsBtn);
        detailsBtn.triggerClick();
        assertTrue(infoAction.get());
    }

    @Test
    void glassWidgetsEmitAcrylicInDarkAndLightAndSolidSurfaceInHighContrast() {
        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT, RodelThemes.HIGH_CONTRAST)) {
            boolean expectAcrylic = !theme.isHighContrast();

            // SettingGroupCard (default acrylic=true) and TextInput.frosted(true)
            SettingGroupCard glassCard = Ui.settingGroup("Display")
                .subtitle("Graphics & Performance")
                .row(Ui.settingRow("VSync").control(Ui.toggle(true)));
            SettingGroupCard flatCard = Ui.settingGroup("Nested")
                .acrylic(false)
                .row(Ui.settingRow("Inner").control(Ui.toggle(false)));
            TextInput frostedSearch = Ui.searchBox("Search settings...").frosted(true).width(240f);
            ComboBox<String> combo = Ui.comboBox(
                List.of(ComboBox.Item.of("a", "Alpha"), ComboBox.Item.of("b", "Beta")),
                "a"
            ).id("glass-combo").width(180f);

            UiRoot ui = new UiRoot(Ui.column().fillSize().padding(16f).gap(12f).children(
                glassCard, flatCard, frostedSearch, combo
            ));
            ui.setTheme(theme);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, 700f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);

            boolean cardAcrylic = canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Acrylic ac && ac.bounds().equals(glassCard.bounds())
            );
            boolean flatCardAcrylic = canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Acrylic ac && ac.bounds().equals(flatCard.bounds())
            );
            boolean inputAcrylic = canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Acrylic ac && ac.bounds().equals(frostedSearch.bounds())
            );
            assertEquals(expectAcrylic, cardAcrylic, "SettingGroupCard acrylic mismatch in " + theme.mode());
            assertFalse(flatCardAcrylic, "SettingGroupCard.acrylic(false) must never emit Acrylic");
            assertEquals(expectAcrylic, inputAcrylic, "TextInput.frosted(true) acrylic mismatch in " + theme.mode());

            if (theme.isHighContrast()) {
                assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Acrylic.class::isInstance));
                assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Shadow.class::isInstance));
                assertTrue(canvas.commands().stream().anyMatch(
                    cmd -> cmd instanceof DrawCommand.Surface s
                        && s.bounds().equals(glassCard.bounds())
                        && s.fillTop() == theme.surface()
                ));
                assertTrue(canvas.commands().stream().anyMatch(
                    cmd -> cmd instanceof DrawCommand.Surface s
                        && s.bounds().equals(frostedSearch.bounds())
                        && s.fillTop() == theme.semantics().inputSurface()
                ));
            }

            // ComboBox popup
            combo.openPopup();
            canvas.clear();
            ui.render(canvas, 700f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            long popupAcrylicCount = canvas.commands().stream()
                .filter(DrawCommand.Acrylic.class::isInstance)
                .count();
            if (expectAcrylic) {
                // glassCard + frostedSearch + ComboBox popup = 3 Acrylic surfaces
                assertEquals(3L, popupAcrylicCount, "ComboBox popup must emit Acrylic in " + theme.mode());
            } else {
                assertEquals(0L, popupAcrylicCount, "ComboBox popup must emit 0 Acrylic in High Contrast");
                assertTrue(canvas.commands().stream().anyMatch(
                    cmd -> cmd instanceof DrawCommand.Surface s
                        && s.fillTop() == theme.semantics().popoverSurface()
                ));
            }
            combo.closePopup();

            // Flyout
            Flyout flyout = Ui.flyout().title("Tip").body(Ui.label("Glass flyout"));
            flyout.showAnchored(ui, "glass-flyout", new Rect(40f, 40f, 120f, 32f), false, null);
            canvas.clear();
            ui.render(canvas, 700f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            boolean flyoutAcrylic = canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Acrylic ac && ac.bounds().equals(flyout.bounds())
            );
            assertEquals(expectAcrylic, flyoutAcrylic, "Flyout acrylic mismatch in " + theme.mode());
            if (theme.isHighContrast()) {
                assertTrue(canvas.commands().stream().anyMatch(
                    cmd -> cmd instanceof DrawCommand.Surface s
                        && s.bounds().equals(flyout.bounds())
                        && s.fillTop() == theme.semantics().popoverSurface()
                ));
            }
            ui.overlays().dismiss("glass-flyout");

            // ModalDialog
            ModalDialog dialog = Ui.modalDialog("Confirm")
                .body(Ui.label("Glass modal"))
                .primaryAction("OK", null);
            dialog.openOn(ui, "glass-modal", true, null);
            canvas.clear();
            ui.render(canvas, 700f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            boolean modalAcrylic = canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Acrylic ac && ac.bounds().equals(dialog.bounds())
            );
            assertEquals(expectAcrylic, modalAcrylic, "ModalDialog acrylic mismatch in " + theme.mode());
            if (theme.isHighContrast()) {
                assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Acrylic.class::isInstance));
                assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Shadow.class::isInstance));
                assertTrue(canvas.commands().stream().anyMatch(
                    cmd -> cmd instanceof DrawCommand.Surface s
                        && s.bounds().equals(dialog.bounds())
                        && s.fillTop() == theme.semantics().popoverSurface()
                ));
            }
        }
    }

    @Test
    void framelessNavRailRendersNoSidebarSlabGlidesVisuallyAndKeepsStrictSelectionIndicator() {
        NavRail<String> nav = Ui.navRail(
            List.of(
                NavRail.Item.of("video", "Video", IconId.DISPLAY, "DISPLAY"),
                NavRail.Item.of("audio", "Audio", IconId.VOLUME, "AUDIO"),
                NavRail.Item.of("controls", "Controls", IconId.KEYBOARD, "INPUT")
            ),
            "video"
        ).frameless(true).width(240f);

        UiRoot ui = new UiRoot(Ui.row().fillSize().padding(16f).children(nav));
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas restCanvas = new RecordingCanvas();
        ui.render(restCanvas, 600f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        assertTrue(nav.isFrameless());
        UiNode<?> audioItem = nav.children().get(1);
        Rect audioBoundsBefore = audioItem.bounds();
        assertEquals(42f, audioBoundsBefore.height(), 0.5f, "Frameless NavRail items should default to 42px height");

        // Zero opaque sidebar background slab covering the NavRail container itself.
        assertTrue(restCanvas.commands().stream().noneMatch(
            cmd -> cmd instanceof DrawCommand.Surface s && s.bounds().equals(nav.bounds())
        ), "Frameless NavRail must not render a container background slab");

        // Whisper metaRight hints render when row width >= 205px.
        assertTrue(restCanvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "DISPLAY".equals(t.text())
        ), "Frameless NavRail wide enough must render metaRight whisper hints");

        float restAudioIconX = restCanvas.commands().stream()
            .filter(cmd -> cmd instanceof DrawCommand.Icon ic && ic.icon() == IconId.VOLUME)
            .map(cmd -> ((DrawCommand.Icon) cmd).x())
            .findFirst()
            .orElseThrow();

        // Hover unselected "Audio" item and advance hover spring.
        ui.pointerMoved(audioBoundsBefore.x() + 24f, audioBoundsBefore.y() + 20f);
        RecordingCanvas hoverCanvas = new RecordingCanvas();
        for (int i = 0; i < 15; i++) {
            hoverCanvas.clear();
            ui.render(hoverCanvas, 600f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }

        // Hitbox stays 100% stationary while visual icon smoothly micro-glides right (~+3.5px).
        assertEquals(audioBoundsBefore, audioItem.bounds(), "Hover micro-glide must not move item hitbox");
        float hoverAudioIconX = hoverCanvas.commands().stream()
            .filter(cmd -> cmd instanceof DrawCommand.Icon ic && ic.icon() == IconId.VOLUME)
            .map(cmd -> ((DrawCommand.Icon) cmd).x())
            .findFirst()
            .orElseThrow();
        assertTrue(hoverAudioIconX > restAudioIconX + 2.5f && hoverAudioIconX <= restAudioIconX + 3.6f,
            "Expected ~+3.5px hover icon glide, got delta=" + (hoverAudioIconX - restAudioIconX));

        // Strictly one 3px left Selection Indicator pill in semantic selectionIndicator — on selected "video" ONLY!
        long pillCount = hoverCanvas.commands().stream()
            .filter(cmd -> cmd instanceof DrawCommand.Surface s
                && Math.abs(s.bounds().width() - 3f) < 0.01f
                && s.fillTop() == RodelThemes.DARK.semantics().selectionIndicator())
            .count();
        assertEquals(1L, pillCount, "Frameless NavRail must render 3px left Selection Indicator on selected item only");

        // Selected = Filled icon discipline: selected "video" (DISPLAY) is filled, unselected "audio" (VOLUME) is regular.
        assertTrue(hoverCanvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Icon ic && ic.icon() == IconId.DISPLAY && ic.filled()
        ), "Selected NavRail item icon must render as filled");
        assertTrue(hoverCanvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Icon ic && ic.icon() == IconId.VOLUME && !ic.filled()
        ), "Unselected NavRail item icon must render as regular (not filled)");

        // Narrow frameless NavRail (< 205px) automatically hides metaRight for compact responsiveness.
        nav.width(180f);
        RecordingCanvas narrowCanvas = new RecordingCanvas();
        ui.render(narrowCanvas, 600f, 400f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(narrowCanvas.commands().stream().noneMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "DISPLAY".equals(t.text())
        ), "Compact frameless NavRail (< 205px) must hide metaRight whisper hints");
    }

    @Test
    void monochromeThemesTogglePressedContrastAndBorderlessSliderWorkCleanly() {
        // DARK & LIGHT themes use Title-Screen monochrome primary tokens (zero legacy grass green).
        assertEquals(0xFFE6E0D4, RodelThemes.DARK.primary());
        assertEquals(0xFF14181D, RodelThemes.DARK.primaryInk());
        assertEquals(0xFFEBE6DC, RodelThemes.DARK.semantics().inputBorderFocus());
        assertEquals(0xFF22303F, RodelThemes.LIGHT.primary());
        assertEquals(0xFFF5F3EE, RodelThemes.LIGHT.primaryInk());
        assertEquals(0xFF22303F, RodelThemes.LIGHT.semantics().inputBorderFocus());

        // LIGHT surfaces, borders, inputs, and popovers must stay neutral-cool porcelain/slate (never yellowish parchment).
        for (int color : new int[] {
            RodelThemes.LIGHT.surface(),
            RodelThemes.LIGHT.surfaceBottomSheen(),
            RodelThemes.LIGHT.surfaceHover(),
            RodelThemes.LIGHT.surfaceDisabled(),
            RodelThemes.LIGHT.edge(),
            RodelThemes.LIGHT.buttonEdge(),
            RodelThemes.LIGHT.semantics().inputSurface(),
            RodelThemes.LIGHT.semantics().popoverSurface()
        }) {
            int red = (color >>> 16) & 0xFF;
            int blue = color & 0xFF;
            assertTrue(blue >= red, () -> String.format("Expected neutral-cool Light token (B>=R), got 0x%08X", color));
        }

        // Disabled SegmentedControl must use a borderless soft muted active pill and dimmed text (never hollow outline).
        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT)) {
            SegmentedControl<String> disabledSeg = Ui.segmented(
                List.of(
                    SegmentedControl.Item.of("survival", "Survival"),
                    SegmentedControl.Item.of("creative", "Creative")
                ),
                "survival"
            ).enabled(false).width(240f);
            UiRoot segUi = new UiRoot(Ui.box().fillSize().padding(16f).children(disabledSeg));
            segUi.setTheme(theme);
            RecordingCanvas segCanvas = new RecordingCanvas();
            segUi.render(segCanvas, 400f, 120f, 0.016f, TextMeasurer.MONOSPACE_TEST);

            UiNode<?> activeSeg = disabledSeg.children().get(0);
            DrawCommand.Surface activePill = segCanvas.commands().stream()
                .filter(DrawCommand.Surface.class::isInstance)
                .map(DrawCommand.Surface.class::cast)
                .filter(s -> s.bounds().equals(activeSeg.bounds()))
                .findFirst()
                .orElseThrow();
            assertEquals(0f, activePill.borderWidth(), 0.01f,
                "Disabled selected segment must render a soft borderless muted pill instead of a hollow wireframe");
            assertTrue((activePill.fillTop() >>> 24) > 0, "Disabled selected segment must keep a soft tinted fill");

            DrawCommand.Text activeText = segCanvas.commands().stream()
                .filter(cmd -> cmd instanceof DrawCommand.Text t && "Survival".equals(t.text()))
                .map(DrawCommand.Text.class::cast)
                .findFirst()
                .orElseThrow();
            DrawCommand.Text inactiveText = segCanvas.commands().stream()
                .filter(cmd -> cmd instanceof DrawCommand.Text t && "Creative".equals(t.text()))
                .map(DrawCommand.Text.class::cast)
                .findFirst()
                .orElseThrow();
            int activeAlpha = (activeText.color() >>> 24) & 0xFF;
            int inactiveAlpha = (inactiveText.color() >>> 24) & 0xFF;
            assertTrue(activeAlpha <= 128, "Disabled selected segment text must be dimmed, alpha=" + activeAlpha);
            assertTrue(inactiveAlpha < activeAlpha, "Disabled unselected segment text must be quieter than active");
        }

        for (UiTheme theme : List.of(RodelThemes.DARK, RodelThemes.LIGHT)) {
            ToggleSwitch onToggle = Ui.toggle(true).id("sw-on");
            ToggleSwitch offToggle = Ui.toggle(false).id("sw-off");
            Slider slider = Ui.slider(16.0, 2.0, 32.0)
                .id("sl")
                .width(240f)
                .valueFormatter(v -> Math.round(v) + " chunks");

            UiRoot ui = new UiRoot(
                Ui.column()
                    .fillSize()
                    .padding(16f)
                    .gap(12f)
                    .alignItems(io.github.richasy.rodel.ui.core.layout.FlexAlign.START)
                    .children(onToggle, offToggle, slider)
            );
            ui.setTheme(theme);
            RecordingCanvas canvas = new RecordingCanvas();
            ui.render(canvas, 500f, 300f, 0.016f, TextMeasurer.MONOSPACE_TEST);

            // Refined 46x24 ToggleSwitch geometry.
            assertEquals(46f, onToggle.bounds().width(), 0.5f);
            assertEquals(24f, onToggle.bounds().height(), 0.5f);

            // Pressed ON toggle must use primaryPressed track + primaryInk thumb (never surfacePressed!).
            assertTrue(ui.pointerDown(onToggle.bounds().x() + 12f, onToggle.bounds().y() + 12f, 0));
            canvas.clear();
            ui.render(canvas, 500f, 300f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertTrue(canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Surface s
                    && s.bounds().equals(onToggle.bounds())
                    && s.fillTop() == theme.primaryPressed()
            ), "Pressed checked ToggleSwitch must use primaryPressed track in " + theme.mode());
            assertTrue(canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Surface s
                    && s.bounds().width() < onToggle.bounds().width()
                    && s.bounds().x() > onToggle.bounds().x()
                    && s.bounds().y() > onToggle.bounds().y()
                    && s.bounds().bottom() < onToggle.bounds().bottom()
                    && s.fillTop() == theme.primaryInk()
            ), "Pressed checked ToggleSwitch must keep primaryInk thumb in " + theme.mode());
            ui.pointerUp(0f, 0f, 0);

            // Pressed OFF toggle uses surfacePressed track + ink thumb.
            assertTrue(ui.pointerDown(offToggle.bounds().x() + 12f, offToggle.bounds().y() + 12f, 0));
            canvas.clear();
            ui.render(canvas, 500f, 300f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertTrue(canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Surface s
                    && s.bounds().equals(offToggle.bounds())
                    && s.fillTop() == theme.surfacePressed()
            ), "Pressed unchecked ToggleSwitch must use surfacePressed track in " + theme.mode());
            assertTrue(canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Surface s
                    && s.bounds().width() < offToggle.bounds().width()
                    && s.bounds().x() > offToggle.bounds().x()
                    && s.bounds().y() > offToggle.bounds().y()
                    && s.bounds().bottom() < offToggle.bounds().bottom()
                    && s.fillTop() == theme.ink()
            ), "Pressed unchecked ToggleSwitch must use ink thumb in " + theme.mode());
            ui.pointerUp(0f, 0f, 0);

            // Slider renders sleek 4px track and borderless right-aligned readout (NO rectangular box around readout!).
            canvas.clear();
            ui.render(canvas, 500f, 300f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertTrue(canvas.commands().stream().anyMatch(
                cmd -> cmd instanceof DrawCommand.Surface s
                    && Math.abs(s.bounds().height() - 4f) < 0.01f
                    && s.bounds().y() >= slider.bounds().y()
                    && s.bounds().bottom() <= slider.bounds().bottom()
            ), "Slider track must be 4px sleek height");
            DrawCommand.Text readout = canvas.commands().stream()
                .filter(DrawCommand.Text.class::isInstance)
                .map(DrawCommand.Text.class::cast)
                .filter(t -> "16 chunks".equals(t.text()))
                .findFirst()
                .orElseThrow();
            assertEquals(DrawCommand.TextAlign.RIGHT, readout.align());
            assertTrue(canvas.commands().stream().noneMatch(
                cmd -> cmd instanceof DrawCommand.Surface s
                    && s.bounds().x() >= readout.x() - 2f
                    && s.bounds().height() >= 18f
                    && s.bounds().y() >= slider.bounds().y()
                    && s.bounds().bottom() <= slider.bounds().bottom()
            ), "Slider readout must be borderless with zero rectangular box around value text");
        }
    }

    @Test
    void disabledEditorialPrimarySolidRendersMutedWithoutSheenShadowOrGlint() {
        EditorialButton cta = Ui.editorialButton("Play World")
            .variant(EditorialButton.Variant.PRIMARY_SOLID)
            .icon(IconId.PLAY)
            .metaRight("ENTER")
            .enabled(false)
            .size(240f, 48f);

        UiRoot ui = new UiRoot(Ui.box().fillSize().padding(20f).children(cta));
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 400f, 200f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Hover over disabled CTA and tick multiple frames.
        ui.pointerMoved(cta.bounds().x() + 40f, cta.bounds().y() + 20f);
        for (int i = 0; i < 10; i++) {
            canvas.clear();
            ui.render(canvas, 400f, 200f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }

        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Shadow.class::isInstance),
            "Disabled PRIMARY_SOLID must not emit drop shadow");
        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.ShadeGradient.class::isInstance),
            "Disabled PRIMARY_SOLID must not emit hover sheen sweep");
        // Only the single flat background surface — zero bevel/glint sub-rects!
        long surfaceCount = canvas.commands().stream().filter(DrawCommand.Surface.class::isInstance).count();
        assertEquals(1L, surfaceCount, "Disabled PRIMARY_SOLID must omit raised bevel & glint surfaces");
        int expectedInk = ColorUtil.withAlpha(RodelThemes.DARK.ink(), 0.45f);
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "Play World".equals(t.text()) && t.color() == expectedInk
        ), "Disabled PRIMARY_SOLID must use crisp 45% ink");
    }

    @Test
    void overflowOnlyTooltipsWrapMultiLineAndRespectClipAndOverlayOcclusion() {
        String longCjkAndLatin = "开启独占全屏模式后将直接交由显示器驱动呈现画面，可有效降低输入延迟并提升 Vulkan 1.4 帧率稳定性，但切换桌面窗口时屏幕可能会短暂闪烁。";
        Label shortLabel = Ui.label("VSync").id("short-lbl").width(180f);
        Label truncatedLabel = Ui.label(longCjkAndLatin).id("trunc-lbl").width(180f);

        ScrollArea scroll = Ui.scrollArea().id("tip-scroll").size(220f, 60f).gap(6f);
        Label scrolledFirst = Ui.label("A very long truncated first row text inside scroll area that definitely overflows width")
            .id("scrolled-first")
            .width(180f)
            .height(28f)
            .shrink(0f);
        for (int i = 0; i < 4; i++) {
            scroll.add(i == 0 ? scrolledFirst : Ui.label("Item " + i).width(180f).height(28f).shrink(0f));
        }

        ComboBox<String> narrowCombo = Ui.comboBox(
            List.of(
                ComboBox.Item.of("long", "Super Long Graphics Device Descriptor That Truncates"),
                ComboBox.Item.of("short", "Auto")
            ),
            "long"
        ).id("narrow-combo").width(120f);

        SegmentedControl<String> seg = Ui.segmented(
            List.of(
                new SegmentedControl.Item<>("fit", "Fast", null, true, "Redundant description tooltip"),
                new SegmentedControl.Item<>("locked", "Off", null, false, "Requires Vulkan")
            ),
            "fit"
        ).id("audit-seg").width(180f);

        UiRoot ui = new UiRoot(Ui.column().fillSize().padding(24f).gap(12f).children(
            shortLabel, truncatedLabel, scroll, narrowCombo, seg
        ));
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 600f, 460f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        assertFalse(shortLabel.isTruncated());
        assertTrue(truncatedLabel.isTruncated());

        // 1. Hovering non-overflowing Label emits ZERO tooltip.
        ui.pointerMoved(shortLabel.bounds().x() + 12f, shortLabel.bounds().y() + 6f);
        canvas.clear();
        ui.render(canvas, 600f, 460f, 0.05f, TextMeasurer.MONOSPACE_TEST);
        assertNull(ui.activeTooltip(), "Non-overflowing Label must emit ZERO tooltip");
        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.NextStratum.class::isInstance));

        // 2. Hovering truncated CJK+Latin Label emits a multi-line wrapped NextStratum tooltip with full text.
        ui.pointerMoved(truncatedLabel.bounds().x() + 20f, truncatedLabel.bounds().y() + 6f);
        canvas.clear();
        ui.render(canvas, 600f, 460f, 0.05f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(ui.activeTooltip());
        assertEquals(longCjkAndLatin, ui.activeTooltip().text());
        assertTrue(canvas.commands().stream().anyMatch(DrawCommand.NextStratum.class::isInstance));
        int stratumIdx = -1;
        for (int i = 0; i < canvas.commands().size(); i++) {
            if (canvas.commands().get(i) instanceof DrawCommand.NextStratum) {
                stratumIdx = i;
                break;
            }
        }
        assertTrue(stratumIdx >= 0);
        List<DrawCommand.Text> tipLines = new ArrayList<>();
        for (int i = stratumIdx + 1; i < canvas.commands().size(); i++) {
            if (canvas.commands().get(i) instanceof DrawCommand.Text t) {
                tipLines.add(t);
            }
        }
        assertTrue(tipLines.size() >= 2, "Long CJK+Latin tooltip must wrap into multiple lines, got " + tipLines.size());
        String joined = String.join("", tipLines.stream().map(DrawCommand.Text::text).toList());
        assertTrue(joined.contains("开启独占全屏") && joined.contains("短暂闪烁"), "Wrapped tooltip must preserve full text");

        // 3. Truncated Label scrolled outside ScrollArea clip bounds must NEVER trigger a tooltip!
        scroll.setScrollY(50f);
        ui.render(canvas, 600f, 460f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(scrolledFirst.bounds().bottom() <= scroll.bounds().y() + 2f);
        ui.pointerMoved(scrolledFirst.bounds().x() + 20f, scrolledFirst.bounds().y() + 6f);
        canvas.clear();
        ui.render(canvas, 600f, 460f, 0.05f, TextMeasurer.MONOSPACE_TEST);
        assertNull(ui.activeTooltip(), "Clipped off-screen scrolled Label must NOT emit a tooltip");

        // 4. Unrelated non-modal popup elsewhere does NOT block uncovered Label, while an occluding popup or modal DOES!
        Flyout distantFlyout = Ui.flyout().title("Popup").body(Ui.label("Short"));
        distantFlyout.showAnchored(ui, "tip-distant", new Rect(350f, 200f, 120f, 32f), false, null);
        ui.pointerMoved(truncatedLabel.bounds().x() + 20f, truncatedLabel.bounds().y() + 6f);
        canvas.clear();
        ui.render(canvas, 600f, 460f, 0.05f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(ui.activeTooltip(), "Uncovered truncated Label must keep tooltip when distant non-modal popup is open");
        ui.overlays().dismiss("tip-distant");

        ModalDialog blockingModal = Ui.modalDialog("Modal").body(Ui.label("Blocking"));
        blockingModal.openOn(ui, "tip-blocker", true, null);
        canvas.clear();
        ui.render(canvas, 600f, 460f, 0.05f, TextMeasurer.MONOSPACE_TEST);
        assertNull(ui.activeTooltip(), "Background truncated Label must be suppressed while a modal overlay is open");
        ui.overlays().dismiss("tip-blocker");

        // 5. ComboBox emits overflow tooltip when selected label truncates, and ZERO when it fits.
        ui.pointerMoved(narrowCombo.bounds().x() + 20f, narrowCombo.bounds().y() + 14f);
        canvas.clear();
        ui.render(canvas, 600f, 460f, 0.05f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(ui.activeTooltip());
        assertEquals("Super Long Graphics Device Descriptor That Truncates", ui.activeTooltip().text());

        narrowCombo.select("short");
        canvas.clear();
        ui.render(canvas, 600f, 460f, 0.05f, TextMeasurer.MONOSPACE_TEST);
        assertNull(ui.activeTooltip(), "ComboBox whose selected label fits must emit ZERO tooltip");

        // 6. SegmentedControl suppresses redundant tooltip on fitting enabled segment, keeps disabled-reason tooltip.
        UiNode<?> fitSeg = seg.children().get(0);
        UiNode<?> lockedSeg = seg.children().get(1);
        ui.pointerMoved(fitSeg.bounds().x() + 14f, fitSeg.bounds().y() + 14f);
        canvas.clear();
        ui.render(canvas, 600f, 460f, 0.05f, TextMeasurer.MONOSPACE_TEST);
        assertNull(ui.activeTooltip(), "Fitting enabled SegmentedControl segment must NOT emit redundant tooltip");

        ui.pointerMoved(lockedSeg.bounds().x() + 14f, lockedSeg.bounds().y() + 14f);
        canvas.clear();
        ui.render(canvas, 600f, 460f, 0.05f, TextMeasurer.MONOSPACE_TEST);
        assertNotNull(ui.activeTooltip());
        assertEquals("Requires Vulkan", ui.activeTooltip().text());
    }

    @Test
    void fluentRevealIlluminatesHoveredCardAdjacentBordersAndSuppressesInHighContrastAndReducedMotion() {
        SettingRow twoAboveCard = Ui.settingRow("Two Above Card").id("rev-two-above").cardStyle(true).control(Ui.toggle(false));
        SettingRow aboveCard = Ui.settingRow("Above Card").id("rev-above").cardStyle(true).control(Ui.toggle(true));
        SettingRow hoveredCard = Ui.settingRow("Hovered Card").id("rev-hover").cardStyle(true).control(Ui.toggle(false));
        SettingRow belowCard = Ui.settingRow("Below Card").id("rev-below").cardStyle(true).control(Ui.toggle(true));
        SettingRow distantCard = Ui.settingRow("Distant Card").id("rev-far").cardStyle(true).control(Ui.toggle(false));
        EditorialButton navBtn = Ui.editorialButton("Multiplayer")
            .id("rev-nav-btn")
            .variant(EditorialButton.Variant.TYPO_VERTICAL)
            .icon(IconId.SERVER)
            .width(240f)
            .height(44f);

        UiNode<?> stack = Ui.column()
            .id("rev-stack")
            .widthPercent(1f)
            .gap(6f)
            .children(
                twoAboveCard,
                aboveCard,
                hoveredCard,
                belowCard,
                Ui.box().widthPercent(1f).height(180f).shrink(0f),
                distantCard,
                navBtn
            );
        UiRoot ui = new UiRoot(Ui.column().fillSize().padding(16f).children(stack));
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 640f, 760f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Position pointer inside hoveredCard and advance hover spring across multiple frames.
        float ptrX = hoveredCard.bounds().x() + 120f;
        float ptrY = hoveredCard.bounds().y() + hoveredCard.bounds().height() * 0.5f;
        ui.pointerMoved(ptrX, ptrY);
        for (int i = 0; i < 16; i++) {
            canvas.clear();
            ui.render(canvas, 640f, 760f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }

        DrawCommand.Reveal hoveredRev = canvas.commands().stream()
            .filter(DrawCommand.Reveal.class::isInstance)
            .map(DrawCommand.Reveal.class::cast)
            .filter(rev -> rev.bounds().equals(hoveredCard.bounds()))
            .findFirst()
            .orElse(null);
        DrawCommand.Reveal aboveRev = canvas.commands().stream()
            .filter(DrawCommand.Reveal.class::isInstance)
            .map(DrawCommand.Reveal.class::cast)
            .filter(rev -> rev.bounds().equals(aboveCard.bounds()))
            .findFirst()
            .orElse(null);
        DrawCommand.Reveal belowRev = canvas.commands().stream()
            .filter(DrawCommand.Reveal.class::isInstance)
            .map(DrawCommand.Reveal.class::cast)
            .filter(rev -> rev.bounds().equals(belowCard.bounds()))
            .findFirst()
            .orElse(null);
        boolean twoAboveHasReveal = canvas.commands().stream()
            .filter(DrawCommand.Reveal.class::isInstance)
            .map(DrawCommand.Reveal.class::cast)
            .anyMatch(rev -> rev.bounds().equals(twoAboveCard.bounds()));
        boolean distantHasReveal = canvas.commands().stream()
            .filter(DrawCommand.Reveal.class::isInstance)
            .map(DrawCommand.Reveal.class::cast)
            .anyMatch(rev -> rev.bounds().equals(distantCard.bounds()));

        assertNotNull(hoveredRev, "Hovered cardStyle SettingRow must emit DrawCommand.Reveal");
        assertTrue(((hoveredRev.borderColor() >>> 24) & 0xFF) > 0, "Hovered card must have non-zero border light alpha");
        assertTrue(((hoveredRev.fillColor() >>> 24) & 0xFF) > 0, "Hovered card must have non-zero interior spotlight alpha");

        assertNotNull(aboveRev, "Immediately adjacent card above must emit proximity DrawCommand.Reveal");
        assertTrue(((aboveRev.borderColor() >>> 24) & 0xFF) > 0, "Adjacent card above must illuminate its border");
        assertEquals(0, (aboveRev.fillColor() >>> 24) & 0xFF, "Un-hovered neighbor must NOT illuminate interior fill");

        assertNotNull(belowRev, "Immediately adjacent card below must emit proximity DrawCommand.Reveal");
        assertTrue(((belowRev.borderColor() >>> 24) & 0xFF) > 0, "Adjacent card below must illuminate its border");
        assertEquals(0, (belowRev.fillColor() >>> 24) & 0xFF, "Un-hovered neighbor must NOT illuminate interior fill");

        assertFalse(twoAboveHasReveal, "Card two rows away must emit ZERO Reveal (light stays localized to adjacent edges)");
        assertFalse(distantHasReveal, "Distant card must emit ZERO DrawCommand.Reveal commands");

        // Ancestor visual transform offsets keep pointer coordinates strictly localized to card bounds.
        stack.visual().offsetY(24f);
        ui.pointerMoved(ptrX, ptrY + 24f);
        canvas.clear();
        ui.render(canvas, 640f, 760f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        DrawCommand.Reveal shiftedRev = canvas.commands().stream()
            .filter(DrawCommand.Reveal.class::isInstance)
            .map(DrawCommand.Reveal.class::cast)
            .filter(rev -> rev.bounds().equals(hoveredCard.bounds()))
            .findFirst()
            .orElseThrow();
        assertEquals(ptrY, shiftedRev.pointerY(), 0.01f, "Reveal pointerY must subtract ancestor visual offsetY");
        stack.visual().offsetY(0f);

        // EditorialButton TYPO_VERTICAL emits pressBloom click pulse when pressed.
        float btnX = navBtn.bounds().x() + 40f;
        float btnY = navBtn.bounds().y() + navBtn.bounds().height() * 0.5f;
        ui.pointerMoved(btnX, btnY);
        assertTrue(ui.pointerDown(btnX, btnY, 0));
        canvas.clear();
        ui.render(canvas, 640f, 760f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        DrawCommand.Reveal btnRev = canvas.commands().stream()
            .filter(DrawCommand.Reveal.class::isInstance)
            .map(DrawCommand.Reveal.class::cast)
            .filter(rev -> rev.bounds().equals(navBtn.bounds()))
            .findFirst()
            .orElseThrow();
        assertTrue(btnRev.pressBloom() > 0.5f, "Pressed EditorialButton must emit Reveal pressBloom pulse");
        ui.pointerUp(btnX, btnY, 0);

        // Modal overlay suppresses background Reveal illumination cleanly.
        ui.pointerMoved(ptrX, ptrY);
        ModalDialog modal = Ui.modalDialog("Modal").body(Ui.label("Blocking"));
        modal.openOn(ui, "rev-modal", true, null);
        canvas.clear();
        ui.render(canvas, 640f, 760f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Reveal.class::isInstance),
            "Background cards must emit ZERO Reveal while a modal overlay is active");
        ui.overlays().dismiss("rev-modal");

        // High-Contrast theme disables Reveal 100%.
        ui.setTheme(RodelThemes.HIGH_CONTRAST);
        canvas.clear();
        ui.render(canvas, 640f, 760f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Reveal.class::isInstance),
            "High-Contrast mode must emit ZERO DrawCommand.Reveal");

        // Reduced-motion mode disables Reveal 100% even in DARK theme.
        ui.setTheme(RodelThemes.DARK);
        ui.motion().setReducedMotion(true);
        canvas.clear();
        ui.render(canvas, 640f, 760f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Reveal.class::isInstance),
            "Reduced-motion mode must emit ZERO DrawCommand.Reveal");
    }

    @Test
    void typoHorizontalOmitsHoverUnderlineByDefaultAndSupportsOptIn() {
        EditorialButton plainBtn = Ui.editorialButton("Plain Action")
            .id("plain-typo")
            .variant(EditorialButton.Variant.TYPO_HORIZONTAL)
            .width(140f)
            .height(36f);
        EditorialButton navBtn = Ui.editorialButton("Center Nav")
            .id("nav-typo")
            .variant(EditorialButton.Variant.TYPO_HORIZONTAL)
            .hoverUnderline(true)
            .width(140f)
            .height(36f);

        UiRoot ui = new UiRoot(Ui.row().fillSize().padding(16f).gap(16f).children(plainBtn, navBtn));
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 400f, 120f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Hover plain TYPO_HORIZONTAL button -> zero 2px bottom underline bar.
        ui.pointerMoved(plainBtn.bounds().x() + 40f, plainBtn.bounds().y() + 18f);
        for (int i = 0; i < 12; i++) {
            canvas.clear();
            ui.render(canvas, 400f, 120f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        assertTrue(canvas.commands().stream().noneMatch(
            cmd -> cmd instanceof DrawCommand.Surface s
                && Math.abs(s.bounds().height() - 2f) < 0.01f
                && Math.abs(s.bounds().bottom() - plainBtn.bounds().bottom()) < 0.1f
        ), "Default TYPO_HORIZONTAL button must NOT draw bottom hover underline");

        // Hover opt-in hoverUnderline(true) nav button -> draws 2px bottom underline bar.
        ui.pointerMoved(navBtn.bounds().x() + 40f, navBtn.bounds().y() + 18f);
        for (int i = 0; i < 12; i++) {
            canvas.clear();
            ui.render(canvas, 400f, 120f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Surface s
                && Math.abs(s.bounds().height() - 2f) < 0.01f
                && Math.abs(s.bounds().bottom() - navBtn.bounds().bottom()) < 0.1f
        ), "Opt-in hoverUnderline(true) TYPO_HORIZONTAL button must draw 2px hover underline");

        // Unified Minecraft 90-degree sharp corners: ALL EditorialButton variants, frameless NavRail,
        // and tooltips under default RodelThemes must strictly emit cornerRadius == 0f!
        EditorialButton vertBtn = Ui.editorialButton("Singleplayer")
            .variant(EditorialButton.Variant.TYPO_VERTICAL)
            .selected(true)
            .icon(IconId.PLAY)
            .size(200f, 44f);
        EditorialButton iconBtn = Ui.editorialButton("Back")
            .variant(EditorialButton.Variant.MINIMAL_ICON)
            .icon(IconId.ARROW_LEFT)
            .tooltip("Back")
            .size(36f, 36f);
        NavRail<String> nav = Ui.navRail(List.of(
            NavRail.Item.of("a", "Display", IconId.DISPLAY, "DISPLAY"),
            NavRail.Item.of("b", "Audio", IconId.VOLUME, "AUDIO")
        ), "a").frameless(true).width(220f);
        UiRoot sharpUi = new UiRoot(Ui.column().fillSize().padding(12f).gap(8f).children(vertBtn, iconBtn, nav));
        sharpUi.setTheme(RodelThemes.DARK);
        RecordingCanvas sharpCanvas = new RecordingCanvas();
        sharpUi.render(sharpCanvas, 480f, 360f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        sharpUi.pointerMoved(iconBtn.bounds().x() + 16f, iconBtn.bounds().y() + 16f);
        for (int i = 0; i < 12; i++) {
            sharpCanvas.clear();
            sharpUi.render(sharpCanvas, 480f, 360f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        assertNotNull(sharpUi.activeTooltip(), "Icon-only EditorialButton must emit tooltip");
        for (DrawCommand cmd : sharpCanvas.commands()) {
            if (cmd instanceof DrawCommand.Surface s) {
                assertEquals(0f, s.cornerRadius(), 1e-4f, "All surfaces must use strict 90-degree sharp corners");
            } else if (cmd instanceof DrawCommand.Reveal rev) {
                assertEquals(0f, rev.cornerRadius(), 1e-4f, "All Reveal highlights must use strict 90-degree sharp corners");
            } else if (cmd instanceof DrawCommand.Shadow sh) {
                assertEquals(0f, sh.cornerRadius(), 1e-4f, "All shadows must use strict 90-degree sharp corners");
            } else if (cmd instanceof DrawCommand.Acrylic ac) {
                assertEquals(0f, ac.cornerRadius(), 1e-4f, "All Acrylic sheets must use strict 90-degree sharp corners");
            }
        }
    }

    @Test
    void scrollAreaSmoothCenteringAndDeferredAutoLocateWorkCleanly() {
        ScrollArea scroller = Ui.scrollArea().size(240f, 160f).gap(4f);
        List<UiNode<?>> rows = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            UiNode<?> row = Ui.button("Row " + i).height(36f).widthPercent(1f).shrink(0f);
            rows.add(row);
            scroller.add(row);
        }

        // Request centering BEFORE the first layout pass (e.g. right after mounting a Flyout).
        UiNode<?> row20 = rows.get(20);
        scroller.scrollIntoViewCentered(row20, true, 120f);

        UiRoot ui = new UiRoot(Ui.box().fillSize().padding(16f).children(scroller));
        ui.setTheme(RodelThemes.DARK);
        RecordingCanvas canvas = new RecordingCanvas();

        // First frame lays out and begins smooth glide without overshoot.
        ui.render(canvas, 400f, 300f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        float targetY = scroller.targetScrollY();
        assertTrue(targetY > 500f, "Deferred center must target row 20 cleanly");
        assertTrue(scroller.scrollY() <= targetY + 0.5f, "Smooth glide must not overshoot target");

        for (int i = 0; i < 45; i++) {
            ui.render(canvas, 400f, 300f, 0.016f, TextMeasurer.MONOSPACE_TEST);
            assertTrue(scroller.scrollY() <= targetY + 0.5f, "Critically-damped scroll must never overshoot");
        }
        assertEquals(targetY, scroller.scrollY(), 0.5f);
        float viewportCenter = scroller.bounds().y() + scroller.bounds().height() * 0.5f;
        float row20Center = row20.bounds().y() + row20.bounds().height() * 0.5f;
        assertEquals(viewportCenter, row20Center, 1.5f, "Row 20 must settle centered in ScrollArea viewport");

        // High-Contrast snaps instantaneously on smooth centering request.
        ui.setTheme(RodelThemes.HIGH_CONTRAST);
        UiNode<?> row4 = rows.get(4);
        scroller.scrollIntoViewCentered(row4, true, 120f);
        assertEquals(scroller.targetScrollY(), scroller.scrollY(), 0.01f, "High-Contrast must snap scroll instantaneously");

        // Tooltip sizing must ceiling-round fractional measured widths so short labels never suffer phantom ellipsis.
        TextMeasurer fractionalMeasurer = new TextMeasurer() {
            @Override
            public float measureWidth(String text, io.github.richasy.rodel.ui.core.scene.FontRole role, float size) {
                return text.length() * 12.2f;
            }

            @Override
            public float lineHeight(io.github.richasy.rodel.ui.core.scene.FontRole role, float size) {
                return size * 1.2f;
            }
        };
        EditorialButton tipBtn = Ui.editorialButton("文")
            .variant(EditorialButton.Variant.MINIMAL_ICON)
            .icon(IconId.LANGUAGE)
            .tooltip("文言")
            .size(36f, 36f);
        UiRoot tipUi = new UiRoot(Ui.box().fillSize().padding(40f).children(tipBtn));
        tipUi.setTheme(RodelThemes.DARK);
        RecordingCanvas tipCanvas = new RecordingCanvas();
        tipUi.render(tipCanvas, 400f, 300f, 0.016f, fractionalMeasurer);
        tipUi.pointerMoved(tipBtn.bounds().x() + 18f, tipBtn.bounds().y() + 18f);
        for (int i = 0; i < 12; i++) {
            tipCanvas.clear();
            tipUi.render(tipCanvas, 400f, 300f, 0.016f, fractionalMeasurer);
        }
        DrawCommand.Text tipText = tipCanvas.commands().stream()
            .filter(cmd -> cmd instanceof DrawCommand.Text t && "文言".equals(t.text()))
            .map(DrawCommand.Text.class::cast)
            .findFirst()
            .orElseThrow();
        float measuredTipW = fractionalMeasurer.measureWidth("文言", io.github.richasy.rodel.ui.core.scene.FontRole.UI_REGULAR, 12f);
        assertTrue(tipText.maxWidth() >= measuredTipW,
            "Tooltip textMaxW (" + tipText.maxWidth() + ") must never shrink below measured width (" + measuredTipW + ")");
    }

    @Test
    void textInputImeCompositionIsolatesKeysRendersBehindTextTracksStableBoundsAndRecoversSync() {
        AtomicReference<String> submitted = new AtomicReference<>("");
        AtomicBoolean shortcutFired = new AtomicBoolean(false);
        TextInput first = Ui.textInput("Hello")
            .id("first")
            .clearOnEscape(true)
            .width(240f)
            .onSubmit(submitted::set);
        TextInput second = Ui.textInput()
            .id("second")
            .width(240f);
        BevelButton sibling = Ui.button("Next").id("next").size(120f, 34f);

        // Before layout, textInputBounds() must return null rather than a bogus 0-height rect.
        assertNull(first.textInputBounds());

        UiRoot ui = new UiRoot(Ui.column().fillSize().padding(20f).gap(12f).children(first, second, sibling));
        ui.shortcuts().register(KeyCode.F, KeyCode.MOD_CONTROL, () -> shortcutFired.set(true));
        MemoryPlatform platform = new MemoryPlatform();
        ui.setPlatformServices(platform);
        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 600f, 300f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        // Focusing reports tight 2px caret rect immediately.
        ui.focus(first);
        assertTrue(platform.imeActive);
        assertNotNull(platform.lastImeBounds);
        assertEquals(2f, platform.lastImeBounds.width(), 0.01f);
        assertEquals(first.bounds().height(), platform.lastImeBounds.height(), 0.01f);

        // UP / DOWN on a focused TextInput must NEVER steal focus even when not composing.
        assertTrue(ui.keyDown(KeyCode.UP, 0));
        assertSame(first, ui.focusedNode());
        assertTrue(ui.keyDown(KeyCode.DOWN, 0));
        assertSame(first, ui.focusedNode());

        // Start Chinese IME preedit composition: candidate bounds anchor at preedit start without horizontal jitter.
        int updatesBeforePreedit = platform.updateCount;
        assertTrue(ui.preeditUpdated(new PreeditState("ni", 2, List.of("ni"), 0)));
        assertTrue(first.isComposingText());
        assertTrue(ui.isComposingText());
        assertTrue(platform.updateCount > updatesBeforePreedit, "preeditUpdated must immediately sync IME bounds");
        Rect boundsNi = platform.lastImeBounds;
        assertNotNull(boundsNi);
        assertTrue(boundsNi.width() > 2f);

        assertTrue(ui.preeditUpdated(new PreeditState("nihao", 5, List.of("ni", "hao"), 1)));
        Rect boundsNihao = platform.lastImeBounds;
        assertNotNull(boundsNihao);
        assertEquals(boundsNi.x(), boundsNihao.x(), 0.01f, "Preedit X anchor must remain stable as pinyin grows");
        assertTrue(boundsNihao.width() > boundsNi.width(), "Preedit width must expand to exclude full preedit span");

        // Preedit background surfaces must be emitted BEFORE DrawCommand.Text, and underlines AFTER.
        canvas.clear();
        ui.render(canvas, 600f, 300f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        int textCmdIdx = -1;
        for (int i = 0; i < canvas.commands().size(); i++) {
            if (canvas.commands().get(i) instanceof DrawCommand.Text t && "Hellonihao".equals(t.text())) {
                textCmdIdx = i;
                break;
            }
        }
        assertTrue(textCmdIdx > 0, "Expected inline preedit DrawCommand.Text");
        int selColor = RodelThemes.DARK.semantics().inputSelection();
        int primaryColor = RodelThemes.DARK.primary();
        boolean foundHighlightBeforeText = false;
        boolean foundHighlightAfterText = false;
        boolean foundUnderlineAfterText = false;
        for (int i = 0; i < canvas.commands().size(); i++) {
            if (canvas.commands().get(i) instanceof DrawCommand.Surface s) {
                if (s.fillTop() == selColor && s.bounds().height() >= 10f) {
                    if (i < textCmdIdx) {
                        foundHighlightBeforeText = true;
                    } else {
                        foundHighlightAfterText = true;
                    }
                }
                if (s.fillTop() == primaryColor && Math.abs(s.bounds().height() - 2f) < 0.01f && i > textCmdIdx) {
                    foundUnderlineAfterText = true;
                }
            }
        }
        assertTrue(foundHighlightBeforeText, "Preedit highlight must paint behind text");
        assertFalse(foundHighlightAfterText, "Preedit highlight must never paint over text");
        assertTrue(foundUnderlineAfterText, "Preedit focused-block underline must paint after text");

        // While composing, editing/navigation/TAB/ENTER/shortcuts must NOT corrupt text, submit, or steal focus.
        int[] protectedKeys = {
            KeyCode.BACKSPACE, KeyCode.DELETE, KeyCode.LEFT, KeyCode.RIGHT,
            KeyCode.UP, KeyCode.DOWN, KeyCode.HOME, KeyCode.END,
            KeyCode.TAB, KeyCode.ENTER, KeyCode.KP_ENTER, KeyCode.SPACE,
            KeyCode.PAGE_UP, KeyCode.PAGE_DOWN
        };
        for (int key : protectedKeys) {
            assertTrue(ui.keyDown(key, 0), "Key " + key + " must be consumed during active preedit");
            assertSame(first, ui.focusedNode(), "Key " + key + " must not steal focus during preedit");
            assertEquals("Hello", first.text(), "Key " + key + " must not mutate committed text during preedit");
            assertEquals("nihao", first.preedit().text(), "Key " + key + " must preserve preedit");
            assertEquals("", submitted.get(), "Key " + key + " must not fire onSubmit during preedit");
        }
        assertTrue(ui.keyDown(KeyCode.A, KeyCode.MOD_CONTROL));
        assertFalse(first.hasSelection(), "Ctrl+A during preedit must not alter selection");
        assertTrue(ui.keyDown(KeyCode.F, KeyCode.MOD_CONTROL));
        assertFalse(shortcutFired.get(), "Shortcuts must not fire during active IME composition");

        // ESCAPE cancels preedit and notifies OS composition clear without wiping committed text (even with clearOnEscape).
        int clearsBeforeEsc = platform.clearCompositionCount;
        assertTrue(ui.keyDown(KeyCode.ESCAPE, 0));
        assertTrue(first.preedit().isEmpty());
        assertFalse(first.isComposingText());
        assertEquals("Hello", first.text(), "Escape during preedit must cancel composition without clearing text");
        assertEquals(clearsBeforeEsc + 1, platform.clearCompositionCount);

        // Direct focus switch between two TextInputs must clear OS composition so field A never bleeds into field B.
        assertTrue(ui.preeditUpdated(new PreeditState("zhong", 5, List.of("zhong"), 0)));
        int clearsBeforeSwitch = platform.clearCompositionCount;
        ui.focus(second);
        assertSame(second, ui.focusedNode());
        assertTrue(first.preedit().isEmpty());
        assertTrue(platform.imeActive);
        assertEquals(clearsBeforeSwitch + 1, platform.clearCompositionCount);
        assertNotNull(platform.lastImeBounds);
        assertEquals(second.bounds().y(), platform.lastImeBounds.y(), 0.01f);

        // Simulated screen hide/return or external SDL_StopTextInput recovery via invalidateTextInputSync().
        platform.imeActive = false;
        int updatesBeforeRecover = platform.updateCount;
        ui.invalidateTextInputSync();
        ui.syncTextInputState();
        assertTrue(platform.imeActive, "invalidateTextInputSync + syncTextInputState must re-enable IME");
        assertEquals(updatesBeforeRecover + 1, platform.updateCount);
    }

    private static @Nullable BevelButton findButtonByLabel(UiNode<?> node, String label) {
        if (node instanceof BevelButton btn && label.equals(btn.label())) {
            return btn;
        }
        for (UiNode<?> child : node.children()) {
            BevelButton found = findButtonByLabel(child, label);
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
