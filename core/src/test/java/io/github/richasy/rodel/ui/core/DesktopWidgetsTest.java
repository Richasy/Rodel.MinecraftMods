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
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Checkbox;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.Flyout;
import io.github.richasy.rodel.ui.core.widget.ImageView;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.KeybindRecorder;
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
            .primaryAction("Reset", () -> primaryClicked.set(true));
        dialog.openOn(ui, "test-modal", true, null);
        ui.render(canvas, 700f, 500f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.overlays().hasModal());

        BevelButton resetBtn = findButtonByLabel(dialog, "Reset");
        assertNotNull(resetBtn);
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
