package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.PlatformServices;
import io.github.richasy.rodel.ui.core.input.PreeditState;
import io.github.richasy.rodel.ui.core.input.TooltipRequest;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Full desktop single-line text input and search box supporting pointer caret placement,
 * drag/double-click/triple-click selection, word navigation, OS clipboard copy/cut/paste,
 * CJK IME inline preedit composition with caret-anchored candidate positioning, validation,
 * leading icons, trailing clear button, and shortcut hints.
 */
public final class TextInput extends UiNode<TextInput> {
    private static final float PAD_X = 10f;
    private static final float ICON_GAP = 8f;
    private static final float CLEAR_BUTTON_SIZE = 22f;
    private static final float CARET_BLINK_PERIOD = 1.06f;

    private String text = "";
    private String placeholder = "";
    private @Nullable IconId leadingIcon;
    private boolean clearable;
    private boolean clearOnEscape;
    private @Nullable String shortcutHint;
    private boolean enabled = true;
    private boolean readOnly;
    private boolean frosted;
    private boolean borderless;
    private boolean chromeless;
    private int maxLength;
    private @Nullable Function<String, @Nullable String> validator;
    private @Nullable String errorMessage;
    private @Nullable String tooltip;
    private float fontSize = 14f;
    private float iconSize = 15.5f;
    private @Nullable Consumer<String> onChange;
    private @Nullable Consumer<String> onSubmit;

    private int caretIndex;
    private int selectionAnchor;
    private float scrollOffsetX;
    private PreeditState preedit = PreeditState.EMPTY;
    private float caretBlinkTime;
    private boolean caretAlwaysSolid;
    private boolean draggingSelection;
    private boolean pressingClearButton;
    private TextMeasurer lastMeasurer = TextMeasurer.MONOSPACE_TEST;

    private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);
    private final SpringMotion focusAnim = new SpringMotion(0f, SpringSpec.STIFF);

    public TextInput() {
        minWidth(140f);
        height(34f);
    }

    public TextInput(@Nullable String initialText) {
        this();
        text(initialText);
    }

    public static TextInput searchBox() {
        return new TextInput()
            .leadingIcon(IconId.SEARCH)
            .clearable(true)
            .clearOnEscape(true)
            .placeholder("Search...");
    }

    public String text() {
        return text;
    }

    public TextInput text(@Nullable String value) {
        String clamped = clampToMaxLength(value != null ? value : "");
        if (!clamped.equals(this.text)) {
            this.text = clamped;
            this.caretIndex = clamped.length();
            this.selectionAnchor = this.caretIndex;
            clearPreeditAndNotifyOs();
            ensureCaretVisible();
        }
        return this;
    }

    public String placeholder() {
        return placeholder;
    }

    public TextInput placeholder(@Nullable String placeholder) {
        this.placeholder = placeholder != null ? placeholder : "";
        return this;
    }

    public TextInput leadingIcon(@Nullable IconId icon) {
        this.leadingIcon = icon;
        markLayoutDirty();
        return this;
    }

    public TextInput clearable(boolean clearable) {
        this.clearable = clearable;
        return this;
    }

    public TextInput clearOnEscape(boolean clearOnEscape) {
        this.clearOnEscape = clearOnEscape;
        return this;
    }

    public TextInput shortcutHint(@Nullable String shortcutHint) {
        this.shortcutHint = shortcutHint;
        return this;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public TextInput enabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            clearPreeditAndNotifyOs();
            draggingSelection = false;
            pressingClearButton = false;
        }
        UiRoot r = root();
        if (r != null && isFocused()) {
            r.syncTextInputState();
        }
        return this;
    }

    public boolean isReadOnly() {
        return readOnly;
    }

    public TextInput readOnly(boolean readOnly) {
        this.readOnly = readOnly;
        if (readOnly) {
            clearPreeditAndNotifyOs();
        }
        UiRoot r = root();
        if (r != null && isFocused()) {
            r.syncTextInputState();
        }
        return this;
    }

    public boolean isFrosted() {
        return frosted;
    }

    public TextInput frosted(boolean frosted) {
        this.frosted = frosted;
        return this;
    }

    public boolean isBorderless() {
        return borderless;
    }

    /**
     * Removes the resting 1px box outline in non-High-Contrast themes so the field rests cleanly
     * on a translucent surface and reveals localized 64px Fluent Reveal on pointer proximity.
     */
    public TextInput borderless(boolean borderless) {
        this.borderless = borderless;
        return this;
    }

    public boolean isChromeless() {
        return chromeless;
    }

    /**
     * Suppresses the field's own background fill, border, focus underline, and outer focus ring so
     * it embeds seamlessly inside an enclosing chrome shell such as an inline terminal prompt row.
     */
    public TextInput chromeless(boolean chromeless) {
        this.chromeless = chromeless;
        markLayoutDirty();
        return this;
    }

    public TextInput maxLength(int maxLength) {
        this.maxLength = Math.max(0, maxLength);
        if (this.maxLength > 0 && text.length() > this.maxLength) {
            text = text.substring(0, this.maxLength);
            caretIndex = Math.min(caretIndex, text.length());
            selectionAnchor = Math.min(selectionAnchor, text.length());
            ensureCaretVisible();
        }
        return this;
    }

    public TextInput validator(@Nullable Function<String, @Nullable String> validator) {
        this.validator = validator;
        return this;
    }

    public TextInput errorMessage(@Nullable String errorMessage) {
        this.errorMessage = errorMessage;
        return this;
    }

    public @Nullable String effectiveError() {
        if (errorMessage != null && !errorMessage.isBlank()) {
            return errorMessage;
        }
        if (validator != null) {
            String msg = validator.apply(text);
            if (msg != null && !msg.isBlank()) {
                return msg;
            }
        }
        return null;
    }

    public boolean isValid() {
        return effectiveError() == null;
    }

    public TextInput fontSize(float fontSize) {
        this.fontSize = Math.max(10f, fontSize);
        markLayoutDirty();
        return this;
    }

    public TextInput tooltip(@Nullable String tooltip) {
        this.tooltip = tooltip;
        return this;
    }

    public TextInput onChange(@Nullable Consumer<String> onChange) {
        this.onChange = onChange;
        return this;
    }

    public TextInput onSubmit(@Nullable Consumer<String> onSubmit) {
        this.onSubmit = onSubmit;
        return this;
    }

    public int caretIndex() {
        return caretIndex;
    }

    public int selectionStart() {
        return Math.min(caretIndex, selectionAnchor);
    }

    public int selectionEnd() {
        return Math.max(caretIndex, selectionAnchor);
    }

    public boolean hasSelection() {
        return caretIndex != selectionAnchor;
    }

    public String selectedText() {
        return hasSelection() ? text.substring(selectionStart(), selectionEnd()) : "";
    }

    public PreeditState preedit() {
        return preedit;
    }

    public void setCaret(int index, boolean keepSelection) {
        caretIndex = Math.max(0, Math.min(text.length(), index));
        if (!keepSelection) {
            selectionAnchor = caretIndex;
        }
        caretBlinkTime = 0f;
        ensureCaretVisible();
    }

    public void selectAll() {
        selectionAnchor = 0;
        caretIndex = text.length();
        caretBlinkTime = 0f;
        ensureCaretVisible();
    }

    public void clear() {
        if (!text.isEmpty() || !preedit.isEmpty()) {
            text = "";
            caretIndex = 0;
            selectionAnchor = 0;
            scrollOffsetX = 0f;
            clearPreeditAndNotifyOs();
            caretBlinkTime = 0f;
        }
    }

    private void clearAndNotify() {
        boolean changed = !text.isEmpty();
        clear();
        if (changed && onChange != null) {
            onChange.accept(text);
        }
    }

    private String clampToMaxLength(String value) {
        if (maxLength > 0 && value.length() > maxLength) {
            return value.substring(0, maxLength);
        }
        return value;
    }

    private boolean showClearButton() {
        return clearable && enabled && !readOnly && !text.isEmpty();
    }

    private float textLeft() {
        float leftPad = chromeless ? 2f : PAD_X;
        return bounds().x() + leftPad + (leadingIcon != null ? iconSize + ICON_GAP : 0f);
    }

    private float textRight() {
        float right = bounds().right() - (chromeless ? 6f : PAD_X);
        if (showClearButton()) {
            right -= CLEAR_BUTTON_SIZE + 4f;
        } else if (shortcutHint != null && !shortcutHint.isBlank()) {
            float hintW = lastMeasurer.measureWidth(shortcutHint, FontRole.UI_SEMIBOLD, 10.5f) + 12f;
            right -= hintW + 6f;
        }
        return Math.max(textLeft(), right);
    }

    private Rect clearButtonRect() {
        float cx = bounds().right() - PAD_X - CLEAR_BUTTON_SIZE;
        float cy = bounds().y() + (bounds().height() - CLEAR_BUTTON_SIZE) * 0.5f;
        return new Rect(cx, cy, CLEAR_BUTTON_SIZE, CLEAR_BUTTON_SIZE);
    }

    private float totalVisualOffsetX() {
        float dx = 0f;
        UiNode<?> cur = this;
        while (cur != null) {
            dx += cur.visual().offsetX();
            cur = cur.parent();
        }
        return dx;
    }

    private float totalVisualOffsetY() {
        float dy = 0f;
        UiNode<?> cur = this;
        while (cur != null) {
            dy += cur.visual().offsetY();
            cur = cur.parent();
        }
        return dy;
    }

    private float measurePrefixWidth(String s, int endIndex) {
        if (endIndex <= 0 || s.isEmpty()) {
            return 0f;
        }
        return lastMeasurer.measureWidth(s.substring(0, Math.min(s.length(), endIndex)), FontRole.UI_REGULAR, fontSize);
    }

    private static int prevCodePointIndex(String s, int index) {
        int i = Math.max(0, Math.min(s.length(), index));
        if (i <= 0) {
            return 0;
        }
        i--;
        if (i > 0 && Character.isLowSurrogate(s.charAt(i)) && Character.isHighSurrogate(s.charAt(i - 1))) {
            i--;
        }
        return i;
    }

    private static int nextCodePointIndex(String s, int index) {
        int i = Math.max(0, Math.min(s.length(), index));
        if (i >= s.length()) {
            return s.length();
        }
        if (Character.isHighSurrogate(s.charAt(i)) && i + 1 < s.length() && Character.isLowSurrogate(s.charAt(i + 1))) {
            return i + 2;
        }
        return i + 1;
    }

    private static int snapToCodePointBoundary(String s, int index) {
        int i = Math.max(0, Math.min(s.length(), index));
        if (i > 0 && i < s.length() && Character.isLowSurrogate(s.charAt(i)) && Character.isHighSurrogate(s.charAt(i - 1))) {
            return i - 1;
        }
        return i;
    }

    private static String truncateAtCodePointBoundary(String s, int maxUnits) {
        if (maxUnits <= 0 || s.isEmpty()) {
            return "";
        }
        if (s.length() <= maxUnits) {
            return s;
        }
        int end = maxUnits;
        if (end > 0 && Character.isHighSurrogate(s.charAt(end - 1)) && Character.isLowSurrogate(s.charAt(end))) {
            end--;
        }
        return s.substring(0, end);
    }

    private int charIndexAtX(float screenX) {
        float localX = (screenX - totalVisualOffsetX()) - textLeft() + scrollOffsetX;
        if (localX <= 0f || text.isEmpty()) {
            return 0;
        }
        int len = text.length();
        if (localX >= measurePrefixWidth(text, len)) {
            return len;
        }
        int lo = 0;
        int hi = len;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (measurePrefixWidth(text, mid) < localX) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        int right = snapToCodePointBoundary(text, lo);
        if (right < lo) {
            right = nextCodePointIndex(text, right);
        }
        int left = prevCodePointIndex(text, right);
        float leftW = measurePrefixWidth(text, left);
        float rightW = measurePrefixWidth(text, right);
        return (localX - leftW) < (rightW - localX) ? left : right;
    }

    private void selectWordAt(int index) {
        if (text.isEmpty()) {
            caretIndex = 0;
            selectionAnchor = 0;
            return;
        }
        int pos = Math.max(0, Math.min(text.length() - 1, index));
        boolean wordChar = isWordChar(text.charAt(pos));
        int start = pos;
        int end = pos + 1;
        while (start > 0 && isWordChar(text.charAt(start - 1)) == wordChar) {
            start--;
        }
        while (end < text.length() && isWordChar(text.charAt(end)) == wordChar) {
            end++;
        }
        selectionAnchor = start;
        caretIndex = end;
        caretBlinkTime = 0f;
        ensureCaretVisible();
    }

    private static boolean isWordChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    private int previousWordBoundary(int from) {
        int i = Math.max(0, Math.min(text.length(), from));
        while (i > 0 && !isWordChar(text.charAt(i - 1))) {
            i--;
        }
        while (i > 0 && isWordChar(text.charAt(i - 1))) {
            i--;
        }
        return i;
    }

    private int nextWordBoundary(int from) {
        int i = Math.max(0, Math.min(text.length(), from));
        int len = text.length();
        while (i < len && isWordChar(text.charAt(i))) {
            i++;
        }
        while (i < len && !isWordChar(text.charAt(i))) {
            i++;
        }
        return i;
    }

    private void ensureCaretVisible() {
        float viewW = Math.max(0f, textRight() - textLeft());
        if (viewW <= 1f) {
            scrollOffsetX = 0f;
            return;
        }
        int anchorIndex = preedit.isEmpty() ? caretIndex : selectionStart();
        float caretX = measurePrefixWidth(text, anchorIndex);
        if (!preedit.isEmpty()) {
            caretX += measurePrefixWidth(preedit.text(), preedit.caretPosition());
        }
        String visibleFull = preedit.isEmpty()
            ? text
            : text.substring(0, selectionStart()) + preedit.text() + text.substring(selectionEnd());
        float fullW = lastMeasurer.measureWidth(visibleFull, FontRole.UI_REGULAR, fontSize);
        if (fullW <= viewW) {
            scrollOffsetX = 0f;
            return;
        }
        float margin = Math.min(12f, viewW * 0.25f);
        if (!preedit.isEmpty()) {
            float preStartX = measurePrefixWidth(text, selectionStart());
            float preEndX = preStartX + lastMeasurer.measureWidth(preedit.text(), FontRole.UI_REGULAR, fontSize);
            if (preEndX - scrollOffsetX > viewW - margin) {
                scrollOffsetX = Math.max(0f, preEndX - (viewW - margin));
            }
        }
        if (caretX - scrollOffsetX < margin) {
            scrollOffsetX = Math.max(0f, caretX - margin);
        } else if (caretX - scrollOffsetX > viewW - margin) {
            scrollOffsetX = Math.max(0f, caretX - (viewW - margin));
        }
        scrollOffsetX = Math.min(scrollOffsetX, Math.max(0f, fullW - viewW + 4f));
    }

    private void replaceSelection(String replacement) {
        int start = snapToCodePointBoundary(text, selectionStart());
        int end = snapToCodePointBoundary(text, selectionEnd());
        String sanitized = sanitizeSingleLine(replacement);
        if (maxLength > 0) {
            int remaining = Math.max(0, maxLength - (text.length() - (end - start)));
            if (sanitized.length() > remaining) {
                sanitized = truncateAtCodePointBoundary(sanitized, remaining);
            }
        }
        String next = text.substring(0, start) + sanitized + text.substring(end);
        int nextCaret = start + sanitized.length();
        boolean changed = !next.equals(text);
        text = next;
        caretIndex = nextCaret;
        selectionAnchor = nextCaret;
        caretBlinkTime = 0f;
        ensureCaretVisible();
        if (changed && onChange != null) {
            onChange.accept(text);
        }
    }

    private static String sanitizeSingleLine(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\r' || c == '\n' || c == '\t') {
                sb.append(' ');
            } else if (c >= 32 && c != 127) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private PlatformServices platform() {
        UiRoot r = root();
        return r != null ? r.platform() : PlatformServices.NOOP;
    }

    private void clearPreeditAndNotifyOs() {
        if (!preedit.isEmpty()) {
            preedit = PreeditState.EMPTY;
            platform().clearTextInputComposition();
        }
    }

    @Override
    public boolean isInteractive() {
        return true;
    }

    @Override
    public boolean isFocusable() {
        return enabled;
    }

    @Override
    public boolean acceptsTextInput() {
        return enabled && !readOnly;
    }

    @Override
    public boolean isComposingText() {
        return !preedit.isEmpty();
    }

    @Override
    public CursorShape preferredCursor() {
        return enabled ? CursorShape.IBEAM : CursorShape.NOT_ALLOWED;
    }

    @Override
    public @Nullable Rect textInputBounds() {
        if (bounds().isEmpty()) {
            return null;
        }
        float dx = totalVisualOffsetX();
        float dy = totalVisualOffsetY();
        float leftLimit = textLeft();
        float rightLimit = Math.max(leftLimit, textRight());
        if (preedit.isEmpty()) {
            float caretLocal = leftLimit - scrollOffsetX + measurePrefixWidth(text, caretIndex);
            float clampedX = Math.max(leftLimit, Math.min(Math.max(leftLimit, rightLimit - 2f), caretLocal));
            return new Rect(clampedX + dx, bounds().y() + dy, 2f, bounds().height());
        }
        float preStartLocal = leftLimit - scrollOffsetX + measurePrefixWidth(text, selectionStart());
        float preWidth = lastMeasurer.measureWidth(preedit.text(), FontRole.UI_REGULAR, fontSize);
        float preEndLocal = preStartLocal + preWidth;
        float x0 = Math.max(leftLimit, Math.min(Math.max(leftLimit, rightLimit - 2f), preStartLocal));
        float x1 = Math.max(x0 + 2f, Math.min(Math.max(x0 + 2f, rightLimit), preEndLocal));
        return new Rect(x0 + dx, bounds().y() + dy, Math.max(2f, x1 - x0), bounds().height());
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        this.lastMeasurer = measurer;
        float w = known.hasWidth() ? known.width() : 220f;
        float h = known.hasHeight() ? known.height() : Math.max(34f, measurer.lineHeight(FontRole.UI_REGULAR, fontSize) + 14f);
        return new Size2f(w, h);
    }

    @Override
    public void tick(float deltaSeconds, boolean instant) {
        boolean prevSolid = caretAlwaysSolid;
        float prevBlink = caretBlinkTime;
        caretAlwaysSolid = instant;
        hoverAnim.setTarget(enabled && isHovered() ? 1f : 0f);
        focusAnim.setTarget(enabled && isFocused() ? 1f : 0f);
        boolean changed = hoverAnim.advance(deltaSeconds, instant);
        changed |= focusAnim.advance(deltaSeconds, instant);
        if (isFocused() && enabled && !readOnly && !instant) {
            caretBlinkTime = (caretBlinkTime + Math.max(0f, deltaSeconds)) % CARET_BLINK_PERIOD;
        } else {
            caretBlinkTime = 0f;
        }
        if (changed || caretAlwaysSolid != prevSolid || caretBlinkTime != prevBlink) {
            markVisualDirty();
        }
    }

    @Override
    protected void onFocusChanged(boolean focused) {
        caretBlinkTime = 0f;
        if (!focused) {
            preedit = PreeditState.EMPTY;
            draggingSelection = false;
            pressingClearButton = false;
        }
    }

    @Override
    public boolean onPointerDown(float x, float y, int button) {
        if (!enabled || button != 0) {
            return false;
        }
        float lx = x - totalVisualOffsetX();
        float ly = y - totalVisualOffsetY();
        if (showClearButton() && clearButtonRect().contains(lx, ly)) {
            pressingClearButton = true;
            draggingSelection = false;
            return true;
        }
        pressingClearButton = false;
        clearPreeditAndNotifyOs();
        UiRoot r = root();
        int clicks = r != null ? r.clickCount() : 1;
        if (clicks >= 3) {
            selectAll();
            draggingSelection = false;
        } else if (clicks == 2) {
            selectWordAt(charIndexAtX(x));
            draggingSelection = false;
        } else {
            int idx = charIndexAtX(x);
            caretIndex = idx;
            selectionAnchor = idx;
            draggingSelection = true;
            caretBlinkTime = 0f;
            ensureCaretVisible();
        }
        return true;
    }

    @Override
    public boolean onPointerDrag(float x, float y, int button) {
        if (!enabled || !draggingSelection) {
            return false;
        }
        caretIndex = charIndexAtX(x);
        caretBlinkTime = 0f;
        ensureCaretVisible();
        return true;
    }

    @Override
    public boolean onPointerUp(float x, float y, int button, boolean inside) {
        if (pressingClearButton) {
            pressingClearButton = false;
            float lx = x - totalVisualOffsetX();
            float ly = y - totalVisualOffsetY();
            if (inside && showClearButton() && clearButtonRect().contains(lx, ly)) {
                clearAndNotify();
            }
            return true;
        }
        draggingSelection = false;
        return enabled && button == 0;
    }

    @Override
    public boolean onPointerClick(float x, float y, int button, int clickCount) {
        if (!enabled || button != 0) {
            return false;
        }
        float lx = x - totalVisualOffsetX();
        float ly = y - totalVisualOffsetY();
        if (showClearButton() && clearButtonRect().contains(lx, ly)) {
            return false;
        }
        if (clickCount == 2) {
            selectWordAt(charIndexAtX(x));
            return true;
        }
        if (clickCount >= 3) {
            selectAll();
            return true;
        }
        return false;
    }

    @Override
    public boolean onCharTyped(int codePoint) {
        if (!enabled || readOnly || codePoint < 32 || codePoint == 127) {
            return false;
        }
        preedit = PreeditState.EMPTY;
        replaceSelection(new String(Character.toChars(codePoint)));
        return true;
    }

    @Override
    public boolean onPreeditUpdated(PreeditState next) {
        if (!enabled || readOnly) {
            return false;
        }
        this.preedit = next != null ? next : PreeditState.EMPTY;
        this.caretBlinkTime = 0f;
        ensureCaretVisible();
        return true;
    }

    @Override
    public boolean onKeyDown(int keyCode, int modifiers) {
        if (!enabled) {
            return false;
        }
        if (!preedit.isEmpty()) {
            if (keyCode == KeyCode.ESCAPE) {
                clearPreeditAndNotifyOs();
                ensureCaretVisible();
                return true;
            }
            // While OS IME composition is active, let the native IME own keystrokes without corrupting text or firing submit.
            return true;
        }
        boolean shift = KeyCode.hasShift(modifiers);
        boolean primary = KeyCode.hasPrimaryModifier(modifiers);

        if (primary && keyCode == KeyCode.A) {
            selectAll();
            return true;
        }
        if (primary && keyCode == KeyCode.C) {
            if (hasSelection()) {
                platform().setClipboard(selectedText());
            }
            return true;
        }
        if (primary && keyCode == KeyCode.X) {
            if (hasSelection()) {
                platform().setClipboard(selectedText());
                if (!readOnly) {
                    replaceSelection("");
                }
            }
            return true;
        }
        if (primary && keyCode == KeyCode.V) {
            if (!readOnly) {
                preedit = PreeditState.EMPTY;
                replaceSelection(platform().getClipboard());
            }
            return true;
        }

        return switch (keyCode) {
            case KeyCode.LEFT -> {
                preedit = PreeditState.EMPTY;
                if (!shift && hasSelection()) {
                    caretIndex = selectionStart();
                    selectionAnchor = caretIndex;
                } else {
                    caretIndex = primary ? previousWordBoundary(caretIndex) : prevCodePointIndex(text, caretIndex);
                    if (!shift) {
                        selectionAnchor = caretIndex;
                    }
                }
                caretBlinkTime = 0f;
                ensureCaretVisible();
                yield true;
            }
            case KeyCode.RIGHT -> {
                preedit = PreeditState.EMPTY;
                if (!shift && hasSelection()) {
                    caretIndex = selectionEnd();
                    selectionAnchor = caretIndex;
                } else {
                    caretIndex = primary ? nextWordBoundary(caretIndex) : nextCodePointIndex(text, caretIndex);
                    if (!shift) {
                        selectionAnchor = caretIndex;
                    }
                }
                caretBlinkTime = 0f;
                ensureCaretVisible();
                yield true;
            }
            case KeyCode.HOME -> {
                preedit = PreeditState.EMPTY;
                caretIndex = 0;
                if (!shift) {
                    selectionAnchor = 0;
                }
                caretBlinkTime = 0f;
                ensureCaretVisible();
                yield true;
            }
            case KeyCode.END -> {
                preedit = PreeditState.EMPTY;
                caretIndex = text.length();
                if (!shift) {
                    selectionAnchor = caretIndex;
                }
                caretBlinkTime = 0f;
                ensureCaretVisible();
                yield true;
            }
            case KeyCode.BACKSPACE -> {
                if (readOnly) {
                    yield true;
                }
                preedit = PreeditState.EMPTY;
                if (hasSelection()) {
                    replaceSelection("");
                } else if (caretIndex > 0) {
                    int target = primary ? previousWordBoundary(caretIndex) : prevCodePointIndex(text, caretIndex);
                    selectionAnchor = target;
                    replaceSelection("");
                }
                yield true;
            }
            case KeyCode.DELETE -> {
                if (readOnly) {
                    yield true;
                }
                preedit = PreeditState.EMPTY;
                if (hasSelection()) {
                    replaceSelection("");
                } else if (caretIndex < text.length()) {
                    int target = primary ? nextWordBoundary(caretIndex) : nextCodePointIndex(text, caretIndex);
                    selectionAnchor = caretIndex;
                    caretIndex = target;
                    replaceSelection("");
                }
                yield true;
            }
            case KeyCode.UP, KeyCode.DOWN -> true;
            case KeyCode.ENTER, KeyCode.KP_ENTER -> {
                if (onSubmit != null) {
                    onSubmit.accept(text);
                }
                yield true;
            }
            case KeyCode.ESCAPE -> {
                if (!preedit.isEmpty()) {
                    preedit = PreeditState.EMPTY;
                    yield true;
                }
                if (clearOnEscape && !readOnly && !text.isEmpty()) {
                    clearAndNotify();
                    yield true;
                }
                yield false;
            }
            default -> false;
        };
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        this.lastMeasurer = ctx.textMeasurer();
        ensureCaretVisible();

        UiTheme theme = ctx.theme();
        SemanticPalette sem = theme.semantics();
        @Nullable String activeError = effectiveError();
        boolean invalid = activeError != null;
        float hT = hoverAnim.value();
        float fT = focusAnim.value();
        float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();

        if (!chromeless) {
            int bg;
            int border;
            float borderW;
            if (theme.isHighContrast()) {
                bg = !enabled ? theme.surfaceDisabled() : (isHovered() ? sem.inputSurfaceHover() : sem.inputSurface());
                border = invalid ? sem.critical() : (isFocused() ? sem.inputBorderFocus() : sem.inputBorder());
                borderW = (isFocused() || invalid) ? 1.5f : 1f;
            } else if (!enabled) {
                bg = theme.surfaceDisabled();
                border = borderless ? 0 : sem.inputBorder();
                borderW = borderless ? 0f : 1f;
            } else if (borderless) {
                boolean light = theme.isLight();
                int restFill = ColorUtil.withAlpha(sem.inputSurface(), light ? 0.62f : 0.48f);
                int hoverFill = ColorUtil.withAlpha(sem.inputSurfaceHover(), light ? 0.78f : 0.62f);
                int focusFill = ColorUtil.withAlpha(sem.inputSurfaceFocus(), light ? 0.88f : 0.74f);
                bg = ColorUtil.lerp(ColorUtil.lerp(restFill, hoverFill, hT), focusFill, fT);
                border = invalid ? sem.critical() : 0;
                borderW = invalid ? 1.5f : 0f;
            } else {
                int hoverBg = ColorUtil.lerp(sem.inputSurface(), sem.inputSurfaceHover(), hT);
                bg = ColorUtil.lerp(hoverBg, sem.inputSurfaceFocus(), fT);
                int restBorder = ColorUtil.lerp(sem.inputBorder(), theme.edge(), hT);
                border = invalid ? sem.critical() : ColorUtil.lerp(restBorder, sem.inputBorderFocus(), fT);
                borderW = (isFocused() || invalid) ? 1.5f : 1f;
            }

            if (frosted && !theme.isHighContrast() && theme.acrylicBlurRadius() > 0f) {
                int glassTint = borderless
                    ? bg
                    : ColorUtil.withAlpha(bg, theme.isLight() ? 0.80f : 0.72f);
                canvas.acrylic(bounds(), radius, glassTint, theme.acrylicBlurRadius());
                if (borderW > 0f && (border >>> 24) > 0) {
                    canvas.surface(bounds(), radius, 0, 0, borderW, border, BevelStyle.FLAT, 0, 0, 0);
                }
            } else {
                canvas.surface(bounds(), radius, bg, bg, borderW, border, BevelStyle.FLAT, 0, 0, 0);
            }

            if (borderless && enabled && !theme.isHighContrast() && isWithinRevealRange(ctx, 64f)) {
                boolean light = theme.isLight();
                int lightBase = light ? theme.primary() : sem.selectionIndicator();
                canvas.reveal(
                    bounds(),
                    radius,
                    toLocalPointerX(ctx),
                    toLocalPointerY(ctx),
                    64f,
                    104f,
                    1.0f,
                    ColorUtil.withAlpha(lightBase, light ? 0.42f : 0.56f),
                    ColorUtil.withAlpha(lightBase, hT * (light ? 0.045f : 0.075f)),
                    0f
                );
            }

            if ((isFocused() || invalid) && !theme.isHighContrast() && enabled) {
                int underline = invalid ? sem.critical() : sem.inputBorderFocus();
                Rect bottomAccent = new Rect(bounds().x() + 1f, bounds().bottom() - 2f, Math.max(0f, bounds().width() - 2f), 2f);
                canvas.surface(bottomAccent, 0f, underline, underline, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }

        float cy = bounds().y() + bounds().height() * 0.5f;
        if (leadingIcon != null) {
            int iconCol = !enabled ? theme.quiet() : (isFocused() ? theme.ink() : theme.muted());
            canvas.icon(leadingIcon, bounds().x() + PAD_X, cy - iconSize * 0.5f, iconSize, iconCol, false);
        }

        float tLeft = textLeft();
        float tRight = textRight();
        Rect textClip = new Rect(tLeft, bounds().y() + 2f, Math.max(0f, tRight - tLeft), Math.max(0f, bounds().height() - 4f));
        float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, fontSize);
        float textY = bounds().y() + (bounds().height() - lineH) * 0.5f;

        if (!textClip.isEmpty()) {
            canvas.pushClip(textClip);
            if (text.isEmpty() && preedit.isEmpty()) {
                if (!placeholder.isEmpty()) {
                    canvas.text(
                        placeholder,
                        tLeft,
                        textY,
                        textClip.width(),
                        FontRole.UI_REGULAR,
                        fontSize,
                        sem.inputPlaceholder(),
                        DrawCommand.TextAlign.LEFT,
                        true
                    );
                }
            } else {
                float drawX = tLeft - scrollOffsetX;
                if (hasSelection() && preedit.isEmpty()) {
                    float selX0 = drawX + measurePrefixWidth(text, selectionStart());
                    float selX1 = drawX + measurePrefixWidth(text, selectionEnd());
                    float selW = Math.max(2f, selX1 - selX0);
                    Rect selRect = new Rect(selX0, textY - 1f, selW, lineH + 2f);
                    canvas.surface(selRect, 0f, sem.inputSelection(), sem.inputSelection(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                }

                String displayText;
                int preStartIdx = selectionStart();
                if (preedit.isEmpty()) {
                    displayText = text;
                } else {
                    displayText = text.substring(0, preStartIdx) + preedit.text() + text.substring(selectionEnd());
                }
                if (!preedit.isEmpty()) {
                    renderPreeditBackground(canvas, sem, drawX, textY, lineH, preStartIdx);
                }
                int textCol = !enabled ? theme.quiet() : theme.ink();
                canvas.text(
                    displayText,
                    drawX,
                    textY,
                    0f,
                    FontRole.UI_REGULAR,
                    fontSize,
                    textCol,
                    DrawCommand.TextAlign.LEFT,
                    false
                );

                if (!preedit.isEmpty()) {
                    renderPreeditUnderline(canvas, theme, drawX, textY, lineH, preStartIdx);
                }
            }

            if (isFocused() && enabled && !readOnly) {
                boolean showCaret = caretAlwaysSolid || caretBlinkTime < CARET_BLINK_PERIOD * 0.52f;
                if (showCaret) {
                    int caretAnchor = preedit.isEmpty() ? caretIndex : selectionStart();
                    float caretOffset = measurePrefixWidth(text, caretAnchor);
                    if (!preedit.isEmpty()) {
                        caretOffset += measurePrefixWidth(preedit.text(), preedit.caretPosition());
                    }
                    float cx = tLeft - scrollOffsetX + caretOffset;
                    Rect caretRect = new Rect(cx, textY, 1.5f, lineH);
                    canvas.surface(caretRect, 0f, theme.ink(), theme.ink(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                }
            }
            canvas.popClip();
        }

        if (showClearButton()) {
            Rect clearRect = clearButtonRect();
            float px = (ctx.pointerNormX() + 1f) * 0.5f * ctx.viewportWidth() - totalVisualOffsetX();
            float py = (ctx.pointerNormY() + 1f) * 0.5f * ctx.viewportHeight() - totalVisualOffsetY();
            boolean overClear = isHovered() && clearRect.contains(px, py);
            if (overClear) {
                ctx.requestCursor(CursorShape.POINTER);
                int wash = ColorUtil.withAlpha(theme.surfaceHover(), 0.7f);
                canvas.surface(clearRect, 0f, wash, wash, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
            float clearIcon = 14f;
            canvas.icon(
                IconId.DISMISS_CIRCLE,
                clearRect.x() + (clearRect.width() - clearIcon) * 0.5f,
                clearRect.y() + (clearRect.height() - clearIcon) * 0.5f,
                clearIcon,
                overClear ? theme.ink() : theme.muted(),
                false
            );
        } else if (shortcutHint != null && !shortcutHint.isBlank()) {
            float hintSize = 10.5f;
            float hintW = ctx.textMeasurer().measureWidth(shortcutHint, FontRole.UI_SEMIBOLD, hintSize) + 12f;
            float hintH = 20f;
            Rect hintRect = new Rect(bounds().right() - PAD_X - hintW, cy - hintH * 0.5f, hintW, hintH);
            int hintBg = ColorUtil.withAlpha(theme.surfaceHover(), 0.55f);
            canvas.surface(hintRect, 0f, hintBg, hintBg, 1f, sem.divider(), BevelStyle.FLAT, 0, 0, 0);
            float hintLineH = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, hintSize);
            canvas.text(
                shortcutHint,
                hintRect.x(),
                hintRect.y() + (hintH - hintLineH) * 0.5f,
                hintW,
                FontRole.UI_SEMIBOLD,
                hintSize,
                theme.muted(),
                DrawCommand.TextAlign.CENTER,
                false
            );
        }

        if (!chromeless && isFocused() && ctx.focusVisible()) {
            canvas.focusRing(bounds(), theme.focus(), 2f, 2f);
        }

        boolean showTip = isHovered() || (isFocused() && ctx.focusVisible());
        if (showTip) {
            if (invalid && activeError != null) {
                ctx.requestTooltip(new TooltipRequest(activeError, bounds()));
            } else if (tooltip != null && !tooltip.isBlank()) {
                ctx.requestTooltip(new TooltipRequest(tooltip, bounds()));
            }
        }
    }

    private void renderPreeditBackground(
        SceneCanvas canvas,
        SemanticPalette sem,
        float drawX,
        float textY,
        float lineH,
        int preStartIdx
    ) {
        float preStart = drawX + measurePrefixWidth(text, preStartIdx);
        float preWidth = lastMeasurer.measureWidth(preedit.text(), FontRole.UI_REGULAR, fontSize);
        if (preWidth <= 0.5f) {
            return;
        }
        int fullWash = ColorUtil.withAlpha(sem.inputSelection(), 0.45f);
        Rect fullBg = new Rect(preStart, textY - 1f, preWidth, lineH + 1f);
        canvas.surface(fullBg, 0f, fullWash, fullWash, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

        int focusedIdx = preedit.focusedBlock();
        if (focusedIdx >= 0 && focusedIdx < preedit.blocks().size()) {
            int offset = 0;
            for (int i = 0; i < focusedIdx; i++) {
                offset += preedit.blocks().get(i).length();
            }
            String block = preedit.blocks().get(focusedIdx);
            float bx0 = preStart + measurePrefixWidth(preedit.text(), offset);
            float bw = lastMeasurer.measureWidth(block, FontRole.UI_REGULAR, fontSize);
            if (bw > 0.5f) {
                Rect blockBg = new Rect(bx0, textY - 1f, bw, lineH + 1f);
                canvas.surface(blockBg, 0f, sem.inputSelection(), sem.inputSelection(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }

    private void renderPreeditUnderline(
        SceneCanvas canvas,
        UiTheme theme,
        float drawX,
        float textY,
        float lineH,
        int preStartIdx
    ) {
        float preStart = drawX + measurePrefixWidth(text, preStartIdx);
        float preWidth = lastMeasurer.measureWidth(preedit.text(), FontRole.UI_REGULAR, fontSize);
        if (preWidth <= 0.5f) {
            return;
        }
        int baseLineColor = theme.isHighContrast() ? theme.ink() : theme.muted();
        Rect fullLine = new Rect(preStart, textY + lineH, preWidth, 1.5f);
        canvas.surface(fullLine, 0f, baseLineColor, baseLineColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

        int focusedIdx = preedit.focusedBlock();
        if (focusedIdx >= 0 && focusedIdx < preedit.blocks().size()) {
            int offset = 0;
            for (int i = 0; i < focusedIdx; i++) {
                offset += preedit.blocks().get(i).length();
            }
            String block = preedit.blocks().get(focusedIdx);
            float bx0 = preStart + measurePrefixWidth(preedit.text(), offset);
            float bw = lastMeasurer.measureWidth(block, FontRole.UI_REGULAR, fontSize);
            if (bw > 0.5f) {
                int focusLineColor = theme.isHighContrast() ? theme.focus() : theme.primary();
                Rect blockUnderline = new Rect(bx0, textY + lineH, bw, 2f);
                canvas.surface(blockUnderline, 0f, focusLineColor, focusLineColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }
}
