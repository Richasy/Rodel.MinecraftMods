package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.layout.TrackSize;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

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

    public static Box grid(TrackSize... columns) {
        return new Box().gridColumns(columns);
    }

    public static Box spacer() {
        return new Box().grow(1f);
    }

    public static SurfacePanel panel() {
        return new SurfacePanel();
    }

    public static LocalBlurPanel localBlurPanel() {
        return new LocalBlurPanel();
    }

    public static Label label(String text) {
        return new Label(text);
    }

    public static Paragraph paragraph(@Nullable String text) {
        return new Paragraph(text);
    }

    public static DynamicLabel dynamicLabel(Supplier<String> textSupplier) {
        return new DynamicLabel(textSupplier);
    }

    public static DynamicLabel dynamicLabel(String initialText) {
        return new DynamicLabel(initialText);
    }

    public static AnchorSlot anchorSlot(String anchorId) {
        return new AnchorSlot(anchorId);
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

    public static BevelButton criticalButton(String label) {
        return new BevelButton(label).critical();
    }

    public static EditorialButton editorialButton(String label) {
        return new EditorialButton(label);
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

    public static Slider slider(double initial, double min, double max) {
        return new Slider(initial, min, max);
    }

    public static ScrollArea scrollArea() {
        return new ScrollArea();
    }

    public static Divider divider() {
        return new Divider();
    }

    public static TextInput textInput() {
        return new TextInput();
    }

    public static TextInput textInput(@Nullable String initial) {
        return new TextInput(initial);
    }

    public static TextInput searchBox() {
        return TextInput.searchBox();
    }

    public static TextInput searchBox(@Nullable String placeholder) {
        return TextInput.searchBox().placeholder(placeholder);
    }

    public static TextArea textArea() {
        return new TextArea();
    }

    public static TextArea textArea(@Nullable String initial) {
        return new TextArea(initial);
    }

    public static <T> SegmentedControl<T> segmented(List<SegmentedControl.Item<T>> items, @Nullable T initial) {
        return new SegmentedControl<>(items, initial);
    }

    public static <T> ComboBox<T> comboBox(List<ComboBox.Item<T>> items, @Nullable T initial) {
        return new ComboBox<>(items, initial);
    }

    public static Checkbox checkbox(boolean initial) {
        return new Checkbox(initial);
    }

    public static Checkbox checkbox(String label, boolean initial) {
        return new Checkbox(label, initial);
    }

    public static <T> NavRail<T> navRail(List<NavRail.Item<T>> items, @Nullable T initial) {
        return new NavRail<>(items, initial);
    }

    public static <T> TabStrip<T> tabStrip(List<TabStrip.Tab<T>> tabs, @Nullable T initial) {
        return new TabStrip<>(tabs, initial);
    }

    public static Badge badge(String text) {
        return new Badge(text);
    }

    public static Badge badge(String text, Badge.Tone tone) {
        return new Badge(text).tone(tone);
    }

    public static InfoBar infoBar(InfoBar.Tone tone, String title, @Nullable String message) {
        return new InfoBar(tone, title, message);
    }

    public static SettingRow settingRow(String title) {
        return new SettingRow(title);
    }

    public static SettingRow settingRow(String title, @Nullable String description) {
        return new SettingRow(title, description);
    }

    public static SettingGroupCard settingGroup(String title) {
        return new SettingGroupCard(title);
    }

    public static ModalDialog modalDialog(String title) {
        return new ModalDialog(title);
    }

    public static Flyout flyout() {
        return new Flyout();
    }

    public static KeybindRecorder keybindRecorder(@Nullable String bindingLabel) {
        return new KeybindRecorder(bindingLabel);
    }

    public static ImageView image(@Nullable TextureHandle texture) {
        return new ImageView(texture);
    }

    public static ProgressBar progressBar(double progress) {
        return new ProgressBar(progress);
    }

    public static ProgressBar indeterminateProgressBar() {
        return new ProgressBar(0.0).indeterminate(true);
    }

    public static EmptyState emptyState(IconId icon, String title, @Nullable String description) {
        return new EmptyState(icon, title, description);
    }

    public static SlotWellNode slotWell(int slotIndex) {
        return new SlotWellNode(slotIndex);
    }

    public static SlotWellNode slotWell(int slotIndex, SlotWellNode.Variant variant) {
        return new SlotWellNode(slotIndex).variant(variant);
    }
}
