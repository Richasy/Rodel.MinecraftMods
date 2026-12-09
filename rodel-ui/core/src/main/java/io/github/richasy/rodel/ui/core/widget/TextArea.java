package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.PlatformServices;
import io.github.richasy.rodel.ui.core.input.PreeditState;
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
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Full desktop multi-line text editor supporting soft CJK/Latin wrapping, explicit newlines,
 * pointer caret placement and drag selection, keyboard navigation, OS clipboard copy/cut/paste,
 * smooth vertical scrolling, and full SDL 3.4 CJK IME inline preedit composition with
 * caret-anchored candidate positioning.
 */
public final class TextArea extends UiNode<TextArea> {
    private static final float PAD_X = 12f;
    private static final float PAD_Y = 10f;
    private static final float SCROLLBAR_WIDTH = 4f;
    private static final float CARET_BLINK_PERIOD = 1.06f;

    private record VisualLine(int start, int end, boolean hardBreakAfter) {}

    private String text = "";
    private String placeholder = "";
    private boolean enabled = true;
    private boolean readOnly;
    private boolean borderless;
    private boolean chromeless;
    private int maxLength;
    private float fontSize = 15f;
    private float lineGap = 5f;
    private @Nullable Consumer<String> onChange;

    private int caretIndex;
    private int selectionAnchor;
    private float desiredCaretX = -1f;
    private float scrollOffsetY;
    private PreeditState preedit = PreeditState.EMPTY;
    private float caretBlinkTime;
    private boolean caretAlwaysSolid;
    private boolean draggingSelection;
    private TextMeasurer lastMeasurer = TextMeasurer.MONOSPACE_TEST;
    private List<VisualLine> cachedLines = List.of(new VisualLine(0, 0, false));
    private String cachedDisplayText = "";
    private float cachedWrapWidth = -1f;

    private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);
    private final SpringMotion focusAnim = new SpringMotion(0f, SpringSpec.STIFF);

    public TextArea() {
        minWidth(180f);
        minHeight(96f);
    }

    public TextArea(@Nullable String initialText) {
        this();
        text(initialText);
    }

    public String text() {
        return text;
    }

    public TextArea text(@Nullable String value) {
        String normalized = sanitizeMultiLine(value != null ? value : "");
        String clamped = clampToMaxLength(normalized);
        if (!clamped.equals(this.text)) {
            this.text = clamped;
            this.caretIndex = clamped.length();
            this.selectionAnchor = this.caretIndex;
            this.desiredCaretX = -1f;
            clearPreeditAndNotifyOs();
            invalidateLineCache();
            ensureCaretVisible();
            markVisualDirty();
        }
        return this;
    }

    public String placeholder() {
        return placeholder;
    }

    public TextArea placeholder(@Nullable String placeholder) {
        this.placeholder = placeholder != null ? placeholder : "";
        markVisualDirty();
        return this;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public TextArea enabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            clearPreeditAndNotifyOs();
            draggingSelection = false;
        }
        UiRoot r = root();
        if (r != null && isFocused()) {
            r.syncTextInputState();
        }
        markVisualDirty();
        return this;
    }

    public boolean isReadOnly() {
        return readOnly;
    }

    public TextArea readOnly(boolean readOnly) {
        this.readOnly = readOnly;
        if (readOnly) {
            clearPreeditAndNotifyOs();
        }
        UiRoot r = root();
        if (r != null && isFocused()) {
            r.syncTextInputState();
        }
        markVisualDirty();
        return this;
    }

    public TextArea borderless(boolean borderless) {
        this.borderless = borderless;
        markVisualDirty();
        return this;
    }

    public TextArea chromeless(boolean chromeless) {
        this.chromeless = chromeless;
        invalidateLineCache();
        markLayoutDirty();
        return this;
    }

    public TextArea maxLength(int maxLength) {
        this.maxLength = Math.max(0, maxLength);
        if (this.maxLength > 0 && text.length() > this.maxLength) {
            text = truncateAtCodePointBoundary(text, this.maxLength);
            caretIndex = Math.min(caretIndex, text.length());
            selectionAnchor = Math.min(selectionAnchor, text.length());
            invalidateLineCache();
            ensureCaretVisible();
        }
        return this;
    }

    public TextArea fontSize(float fontSize) {
        this.fontSize = Math.max(10f, fontSize);
        invalidateLineCache();
        markLayoutDirty();
        return this;
    }

    public TextArea lineGap(float lineGap) {
        this.lineGap = Math.max(1f, lineGap);
        markVisualDirty();
        return this;
    }

    public TextArea onChange(@Nullable Consumer<String> onChange) {
        this.onChange = onChange;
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
        desiredCaretX = -1f;
        caretBlinkTime = 0f;
        ensureCaretVisible();
        markVisualDirty();
    }

    public void selectAll() {
        selectionAnchor = 0;
        caretIndex = text.length();
        desiredCaretX = -1f;
        caretBlinkTime = 0f;
        ensureCaretVisible();
        markVisualDirty();
    }

    private void invalidateLineCache() {
        cachedWrapWidth = -1f;
    }

    private float contentLeft() {
        return bounds().x() + (chromeless ? 4f : PAD_X);
    }

    private float contentTop() {
        return bounds().y() + (chromeless ? 4f : PAD_Y);
    }

    private float contentWidth() {
        float pad = chromeless ? 12f : (PAD_X * 2f + SCROLLBAR_WIDTH + 4f);
        return Math.max(24f, bounds().width() - pad);
    }

    private float contentHeight() {
        float pad = chromeless ? 8f : PAD_Y * 2f;
        return Math.max(16f, bounds().height() - pad);
    }

    private float lineStep() {
        return Math.max(14f, lastMeasurer.lineHeight(FontRole.UI_REGULAR, fontSize) + lineGap);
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

    private String activeDisplayText() {
        if (preedit.isEmpty()) {
            return text;
        }
        int s = selectionStart();
        int e = selectionEnd();
        return text.substring(0, s) + preedit.text() + text.substring(e);
    }

    private int activeDisplayCaret() {
        if (preedit.isEmpty()) {
            return caretIndex;
        }
        return selectionStart() + preedit.caretPosition();
    }

    private List<VisualLine> ensureVisualLines() {
        String display = activeDisplayText();
        float wrapW = contentWidth();
        if (Math.abs(wrapW - cachedWrapWidth) < 0.5f && display.equals(cachedDisplayText)) {
            return cachedLines;
        }
        cachedDisplayText = display;
        cachedWrapWidth = wrapW;
        cachedLines = wrapLines(display, wrapW, lastMeasurer, fontSize);
        return cachedLines;
    }

    private static List<VisualLine> wrapLines(String src, float maxWidth, TextMeasurer measurer, float size) {
        List<VisualLine> out = new ArrayList<>();
        int len = src.length();
        if (len == 0) {
            out.add(new VisualLine(0, 0, false));
            return out;
        }
        int lineStart = 0;
        int i = 0;
        while (i < len) {
            char c = src.charAt(i);
            if (c == '\n') {
                out.add(new VisualLine(lineStart, i, true));
                i++;
                lineStart = i;
                continue;
            }
            int nextIdx = nextCodePointIndex(src, i);
            float w = measurer.measureWidth(src.substring(lineStart, nextIdx), FontRole.UI_REGULAR, size);
            if (w > maxWidth && i > lineStart) {
                int breakAt = i;
                int lastSpace = -1;
                for (int k = i - 1; k > lineStart; k--) {
                    char kc = src.charAt(k);
                    if (kc == ' ' || kc == '\t') {
                        lastSpace = k + 1;
                        break;
                    }
                }
                if (lastSpace > lineStart) {
                    breakAt = lastSpace;
                }
                out.add(new VisualLine(lineStart, breakAt, false));
                lineStart = breakAt;
                i = breakAt;
                continue;
            }
            i = nextIdx;
        }
        out.add(new VisualLine(lineStart, len, false));
        return out;
    }

    private int lineIndexForOffset(List<VisualLine> lines, int offset) {
        int clamped = Math.max(0, Math.min(cachedDisplayText.length(), offset));
        for (int i = 0; i < lines.size(); i++) {
            VisualLine line = lines.get(i);
            boolean isLast = i == lines.size() - 1;
            if (clamped >= line.start() && clamped < line.end()) {
                return i;
            }
            if (clamped == line.end() && (line.hardBreakAfter() || isLast)) {
                return i;
            }
        }
        return Math.max(0, lines.size() - 1);
    }

    private float xForOffsetInLine(String display, VisualLine line, int offset) {
        int end = Math.max(line.start(), Math.min(line.end(), offset));
        if (end <= line.start()) {
            return 0f;
        }
        return lastMeasurer.measureWidth(display.substring(line.start(), end), FontRole.UI_REGULAR, fontSize);
    }

    private int offsetAtPosition(float screenX, float screenY) {
        List<VisualLine> lines = ensureVisualLines();
        float step = lineStep();
        float localY = (screenY - totalVisualOffsetY()) - contentTop() + scrollOffsetY;
        int lineIdx = Math.max(0, Math.min(lines.size() - 1, (int) Math.floor(localY / step)));
        VisualLine line = lines.get(lineIdx);
        float localX = (screenX - totalVisualOffsetX()) - contentLeft();
        return offsetInLineAtX(text, line, localX);
    }

    private int offsetInLineAtX(String src, VisualLine line, float localX) {
        if (localX <= 0f || line.end() <= line.start()) {
            return line.start();
        }
        String slice = src.substring(line.start(), line.end());
        int len = slice.length();
        if (localX >= lastMeasurer.measureWidth(slice, FontRole.UI_REGULAR, fontSize)) {
            return line.end();
        }
        int lo = 0;
        int hi = len;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (lastMeasurer.measureWidth(slice.substring(0, mid), FontRole.UI_REGULAR, fontSize) < localX) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        int right = snapToCodePointBoundary(slice, lo);
        if (right < lo) {
            right = nextCodePointIndex(slice, right);
        }
        int left = prevCodePointIndex(slice, right);
        float leftW = lastMeasurer.measureWidth(slice.substring(0, left), FontRole.UI_REGULAR, fontSize);
        float rightW = lastMeasurer.measureWidth(slice.substring(0, right), FontRole.UI_REGULAR, fontSize);
        int chosen = (localX - leftW) < (rightW - localX) ? left : right;
        return line.start() + chosen;
    }

    private void ensureCaretVisible() {
        if (bounds().isEmpty()) {
            return;
        }
        List<VisualLine> lines = ensureVisualLines();
        float step = lineStep();
        float viewH = contentHeight();
        float totalH = Math.max(step, lines.size() * step);
        float maxScroll = Math.max(0f, totalH - viewH);
        int caretLine = lineIndexForOffset(lines, activeDisplayCaret());
        float caretTop = caretLine * step;
        float caretBot = caretTop + step;
        if (caretTop < scrollOffsetY) {
            scrollOffsetY = caretTop;
        } else if (caretBot > scrollOffsetY + viewH) {
            scrollOffsetY = caretBot - viewH;
        }
        scrollOffsetY = Math.max(0f, Math.min(maxScroll, scrollOffsetY));
    }

    private String clampToMaxLength(String value) {
        if (maxLength > 0 && value.length() > maxLength) {
            return truncateAtCodePointBoundary(value, maxLength);
        }
        return value;
    }

    private static String sanitizeMultiLine(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\r') {
                if (i + 1 < raw.length() && raw.charAt(i + 1) == '\n') {
                    i++;
                }
                sb.append('\n');
            } else if (c == '\n') {
                sb.append('\n');
            } else if (c == '\t') {
                sb.append("  ");
            } else if (c >= 32 && c != 127) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private void replaceSelection(String replacement) {
        int start = snapToCodePointBoundary(text, selectionStart());
        int end = snapToCodePointBoundary(text, selectionEnd());
        String sanitized = sanitizeMultiLine(replacement);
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
        desiredCaretX = -1f;
        caretBlinkTime = 0f;
        invalidateLineCache();
        ensureCaretVisible();
        markVisualDirty();
        if (changed && onChange != null) {
            onChange.accept(text);
        }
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
        desiredCaretX = -1f;
        caretBlinkTime = 0f;
        ensureCaretVisible();
        markVisualDirty();
    }

    private PlatformServices platform() {
        UiRoot r = root();
        return r != null ? r.platform() : PlatformServices.NOOP;
    }

    private void clearPreeditAndNotifyOs() {
        if (!preedit.isEmpty()) {
            preedit = PreeditState.EMPTY;
            invalidateLineCache();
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
        List<VisualLine> lines = ensureVisualLines();
        String display = cachedDisplayText;
        float step = lineStep();
        float left = contentLeft();
        float top = contentTop();
        float maxW = contentWidth();
        float dx = totalVisualOffsetX();
        float dy = totalVisualOffsetY();

        if (preedit.isEmpty()) {
            int lineIdx = lineIndexForOffset(lines, caretIndex);
            VisualLine line = lines.get(lineIdx);
            float cx = left + xForOffsetInLine(display, line, caretIndex);
            float cy = top + lineIdx * step - scrollOffsetY;
            float clampedX = Math.max(left, Math.min(left + maxW - 2f, cx));
            float clampedY = Math.max(top, Math.min(bounds().bottom() - step, cy));
            return new Rect(clampedX + dx, clampedY + dy, 2f, step);
        }
        int preStart = selectionStart();
        int preEnd = preStart + preedit.text().length();
        int lineIdx = lineIndexForOffset(lines, preStart);
        VisualLine line = lines.get(lineIdx);
        float x0 = left + xForOffsetInLine(display, line, preStart);
        int sameLineEnd = Math.min(preEnd, line.end());
        float x1 = left + xForOffsetInLine(display, line, sameLineEnd);
        float cy = top + lineIdx * step - scrollOffsetY;
        float clampedX0 = Math.max(left, Math.min(left + maxW - 2f, x0));
        float clampedX1 = Math.max(clampedX0 + 2f, Math.min(left + maxW, x1));
        float clampedY = Math.max(top, Math.min(bounds().bottom() - step, cy));
        return new Rect(clampedX0 + dx, clampedY + dy, Math.max(2f, clampedX1 - clampedX0), step);
    }

    @Override
    public boolean hasIntrinsicMeasure() {
        return true;
    }

    @Override
    public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
        this.lastMeasurer = measurer;
        float w = known.hasWidth() ? known.width() : 360f;
        float h = known.hasHeight() ? known.height() : 220f;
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
            invalidateLineCache();
            draggingSelection = false;
        }
        markVisualDirty();
    }

    @Override
    public boolean onPointerDown(float x, float y, int button) {
        if (!enabled || button != 0) {
            return false;
        }
        clearPreeditAndNotifyOs();
        UiRoot r = root();
        int clicks = r != null ? r.clickCount() : 1;
        if (clicks >= 3) {
            selectAll();
            draggingSelection = false;
        } else if (clicks == 2) {
            selectWordAt(offsetAtPosition(x, y));
            draggingSelection = false;
        } else {
            int idx = offsetAtPosition(x, y);
            caretIndex = idx;
            selectionAnchor = idx;
            desiredCaretX = -1f;
            draggingSelection = true;
            caretBlinkTime = 0f;
            ensureCaretVisible();
            markVisualDirty();
        }
        return true;
    }

    @Override
    public boolean onPointerDrag(float x, float y, int button) {
        if (!enabled || !draggingSelection) {
            return false;
        }
        caretIndex = offsetAtPosition(x, y);
        desiredCaretX = -1f;
        caretBlinkTime = 0f;
        ensureCaretVisible();
        markVisualDirty();
        return true;
    }

    @Override
    public boolean onPointerUp(float x, float y, int button, boolean inside) {
        draggingSelection = false;
        return enabled && button == 0;
    }

    @Override
    public boolean onScroll(float x, float y, double deltaX, double deltaY) {
        List<VisualLine> lines = ensureVisualLines();
        float totalH = lines.size() * lineStep();
        float maxScroll = Math.max(0f, totalH - contentHeight());
        if (maxScroll <= 0.5f) {
            return false;
        }
        float next = Math.max(0f, Math.min(maxScroll, scrollOffsetY - (float) (deltaY * lineStep() * 2.5)));
        if (Math.abs(next - scrollOffsetY) > 0.01f) {
            scrollOffsetY = next;
            markVisualDirty();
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
        invalidateLineCache();
        ensureCaretVisible();
        markVisualDirty();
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
                markVisualDirty();
                return true;
            }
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
                replaceSelection(platform().getClipboard());
            }
            return true;
        }

        return switch (keyCode) {
            case KeyCode.ENTER, KeyCode.KP_ENTER -> {
                if (!readOnly) {
                    replaceSelection("\n");
                }
                yield true;
            }
            case KeyCode.BACKSPACE -> {
                if (!readOnly) {
                    if (hasSelection()) {
                        replaceSelection("");
                    } else if (caretIndex > 0) {
                        selectionAnchor = primary ? previousWordBoundary(caretIndex) : prevCodePointIndex(text, caretIndex);
                        replaceSelection("");
                    }
                }
                yield true;
            }
            case KeyCode.DELETE -> {
                if (!readOnly) {
                    if (hasSelection()) {
                        replaceSelection("");
                    } else if (caretIndex < text.length()) {
                        selectionAnchor = primary ? nextWordBoundary(caretIndex) : nextCodePointIndex(text, caretIndex);
                        replaceSelection("");
                    }
                }
                yield true;
            }
            case KeyCode.LEFT -> {
                if (!shift && hasSelection()) {
                    caretIndex = selectionStart();
                    selectionAnchor = caretIndex;
                } else {
                    caretIndex = primary ? previousWordBoundary(caretIndex) : prevCodePointIndex(text, caretIndex);
                    if (!shift) {
                        selectionAnchor = caretIndex;
                    }
                }
                desiredCaretX = -1f;
                caretBlinkTime = 0f;
                ensureCaretVisible();
                markVisualDirty();
                yield true;
            }
            case KeyCode.RIGHT -> {
                if (!shift && hasSelection()) {
                    caretIndex = selectionEnd();
                    selectionAnchor = caretIndex;
                } else {
                    caretIndex = primary ? nextWordBoundary(caretIndex) : nextCodePointIndex(text, caretIndex);
                    if (!shift) {
                        selectionAnchor = caretIndex;
                    }
                }
                desiredCaretX = -1f;
                caretBlinkTime = 0f;
                ensureCaretVisible();
                markVisualDirty();
                yield true;
            }
            case KeyCode.UP -> {
                moveCaretVertically(-1, shift);
                yield true;
            }
            case KeyCode.DOWN -> {
                moveCaretVertically(1, shift);
                yield true;
            }
            case KeyCode.HOME -> {
                List<VisualLine> lines = ensureVisualLines();
                if (primary) {
                    caretIndex = 0;
                } else {
                    caretIndex = lines.get(lineIndexForOffset(lines, caretIndex)).start();
                }
                if (!shift) {
                    selectionAnchor = caretIndex;
                }
                desiredCaretX = -1f;
                caretBlinkTime = 0f;
                ensureCaretVisible();
                markVisualDirty();
                yield true;
            }
            case KeyCode.END -> {
                List<VisualLine> lines = ensureVisualLines();
                if (primary) {
                    caretIndex = text.length();
                } else {
                    caretIndex = lines.get(lineIndexForOffset(lines, caretIndex)).end();
                }
                if (!shift) {
                    selectionAnchor = caretIndex;
                }
                desiredCaretX = -1f;
                caretBlinkTime = 0f;
                ensureCaretVisible();
                markVisualDirty();
                yield true;
            }
            default -> false;
        };
    }

    private void moveCaretVertically(int deltaLines, boolean keepSelection) {
        List<VisualLine> lines = ensureVisualLines();
        int curLineIdx = lineIndexForOffset(lines, caretIndex);
        VisualLine curLine = lines.get(curLineIdx);
        if (desiredCaretX < 0f) {
            desiredCaretX = xForOffsetInLine(text, curLine, caretIndex);
        }
        int targetIdx = Math.max(0, Math.min(lines.size() - 1, curLineIdx + deltaLines));
        if (targetIdx == curLineIdx) {
            caretIndex = deltaLines < 0 ? 0 : text.length();
        } else {
            caretIndex = offsetInLineAtX(text, lines.get(targetIdx), desiredCaretX);
        }
        if (!keepSelection) {
            selectionAnchor = caretIndex;
        }
        caretBlinkTime = 0f;
        ensureCaretVisible();
        markVisualDirty();
    }

    @Override
    protected void render(SceneCanvas canvas, UiContext ctx) {
        this.lastMeasurer = ctx.textMeasurer();
        Rect b = bounds();
        if (b.isEmpty()) {
            return;
        }
        UiTheme theme = ctx.theme();
        SemanticPalette sem = theme.semantics();
        float radius = theme.cornerRadius();
        float h = hoverAnim.value();
        float f = focusAnim.value();

        if (!chromeless) {
            int fill = !enabled
                ? theme.surfaceDisabled()
                : ColorUtil.lerp(
                    ColorUtil.lerp(sem.inputSurface(), sem.inputSurfaceHover(), h),
                    sem.inputSurfaceFocus(),
                    f
                );
            int border = !enabled
                ? ColorUtil.withAlpha(sem.inputBorder(), 0.55f)
                : (isFocused() ? sem.inputBorderFocus() : (borderless && !theme.isHighContrast() ? 0 : sem.inputBorder()));
            float borderW = border == 0 ? 0f : (isFocused() || theme.isHighContrast() ? 1.5f : 1f);
            canvas.surface(b, radius, fill, fill, borderW, border, BevelStyle.FLAT, 0, 0, 0);

            if (isFocused() && enabled && !theme.isHighContrast()) {
                canvas.surface(
                    new Rect(b.x() + 1f, b.bottom() - 2f, Math.max(0f, b.width() - 2f), 2f),
                    0f,
                    theme.primary(),
                    theme.primary(),
                    0f,
                    0,
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
            }
        }

        List<VisualLine> lines = ensureVisualLines();
        String display = cachedDisplayText;
        float step = lineStep();
        float left = contentLeft();
        float top = contentTop();
        float viewW = contentWidth();
        float viewH = contentHeight();
        float lineH = lastMeasurer.lineHeight(FontRole.UI_REGULAR, fontSize);
        float maxScroll = Math.max(0f, lines.size() * step - viewH);
        if (scrollOffsetY > maxScroll) {
            scrollOffsetY = maxScroll;
        }

        canvas.pushClip(new Rect(left - 2f, top - 2f, viewW + 4f, viewH + 4f));
        try {
            if (display.isEmpty() && !placeholder.isEmpty()) {
                int phColor = enabled ? sem.inputPlaceholder() : ColorUtil.withAlpha(sem.inputPlaceholder(), 0.55f);
                canvas.text(placeholder, left, top, viewW, FontRole.UI_REGULAR, fontSize, phColor, DrawCommand.TextAlign.LEFT, false);
            }

            int selStart = selectionStart();
            int selEnd = selectionEnd();
            int preStart = preedit.isEmpty() ? -1 : selStart;
            int preEnd = preedit.isEmpty() ? -1 : selStart + preedit.text().length();
            int inkColor = enabled ? theme.ink() : ColorUtil.withAlpha(theme.ink(), 0.45f);

            int firstVis = Math.max(0, (int) Math.floor(scrollOffsetY / step) - 1);
            int lastVis = Math.min(lines.size() - 1, (int) Math.ceil((scrollOffsetY + viewH) / step) + 1);

            for (int i = firstVis; i <= lastVis; i++) {
                VisualLine line = lines.get(i);
                float lineY = top + i * step - scrollOffsetY;

                // 1. Paint selection highlight behind text.
                if (isFocused() && preedit.isEmpty() && hasSelection()) {
                    int s0 = Math.max(line.start(), selStart);
                    int s1 = Math.min(line.end(), selEnd);
                    if (s1 > s0) {
                        float sx0 = left + xForOffsetInLine(display, line, s0);
                        float sx1 = left + xForOffsetInLine(display, line, s1);
                        canvas.surface(
                            new Rect(sx0, lineY, Math.max(2f, sx1 - sx0), lineH + 2f),
                            0f,
                            sem.inputSelection(),
                            sem.inputSelection(),
                            0f,
                            0,
                            BevelStyle.FLAT,
                            0,
                            0,
                            0
                        );
                    }
                }

                // 2. Paint IME preedit background wash BEFORE text (per Section 16 IME contract).
                if (isFocused() && !preedit.isEmpty()) {
                    int p0 = Math.max(line.start(), preStart);
                    int p1 = Math.min(line.end(), preEnd);
                    if (p1 > p0) {
                        float px0 = left + xForOffsetInLine(display, line, p0);
                        float px1 = left + xForOffsetInLine(display, line, p1);
                        int preBg = theme.isHighContrast()
                            ? ColorUtil.withAlpha(theme.focus(), 0.30f)
                            : ColorUtil.withAlpha(sem.inputSelection(), 0.55f);
                        canvas.surface(
                            new Rect(px0, lineY, Math.max(2f, px1 - px0), lineH + 2f),
                            0f,
                            preBg,
                            preBg,
                            0f,
                            0,
                            BevelStyle.FLAT,
                            0,
                            0,
                            0
                        );
                    }
                }

                // 3. Paint line text.
                if (line.end() > line.start()) {
                    String slice = display.substring(line.start(), line.end());
                    canvas.text(slice, left, lineY, viewW, FontRole.UI_REGULAR, fontSize, inkColor, DrawCommand.TextAlign.LEFT, false);
                }

                // 4. Paint IME preedit underline AFTER text.
                if (isFocused() && !preedit.isEmpty()) {
                    int p0 = Math.max(line.start(), preStart);
                    int p1 = Math.min(line.end(), preEnd);
                    if (p1 > p0) {
                        float px0 = left + xForOffsetInLine(display, line, p0);
                        float px1 = left + xForOffsetInLine(display, line, p1);
                        int ulColor = theme.isHighContrast() ? theme.focus() : theme.primary();
                        canvas.surface(
                            new Rect(px0, lineY + lineH, Math.max(2f, px1 - px0), 1.5f),
                            0f,
                            ulColor,
                            ulColor,
                            0f,
                            0,
                            BevelStyle.FLAT,
                            0,
                            0,
                            0
                        );
                    }
                }
            }

            // 5. Paint blinking caret.
            boolean caretVisible = isFocused() && enabled && !readOnly
                && (caretAlwaysSolid || !preedit.isEmpty() || caretBlinkTime < CARET_BLINK_PERIOD * 0.52f);
            if (caretVisible) {
                int displayCaret = activeDisplayCaret();
                int caretLineIdx = lineIndexForOffset(lines, displayCaret);
                VisualLine caretLine = lines.get(caretLineIdx);
                float cx = left + xForOffsetInLine(display, caretLine, displayCaret);
                float cy = top + caretLineIdx * step - scrollOffsetY;
                int caretCol = theme.isHighContrast() ? theme.focus() : theme.ink();
                canvas.surface(
                    new Rect(cx, cy + 1f, 1.5f, Math.max(12f, lineH)),
                    0f,
                    caretCol,
                    caretCol,
                    0f,
                    0,
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
            }
        } finally {
            canvas.popClip();
        }

        // Subtle right-edge scrollbar thumb when overflowing.
        if (maxScroll > 1f) {
            float totalH = lines.size() * step;
            float thumbH = Math.max(24f, (viewH / totalH) * viewH);
            float thumbY = top + (scrollOffsetY / maxScroll) * Math.max(0f, viewH - thumbH);
            int thumbCol = theme.isHighContrast()
                ? theme.focus()
                : ColorUtil.withAlpha(theme.muted(), 0.55f);
            canvas.surface(
                new Rect(b.right() - SCROLLBAR_WIDTH - 4f, thumbY, SCROLLBAR_WIDTH, thumbH),
                0f,
                thumbCol,
                thumbCol,
                0f,
                0,
                BevelStyle.FLAT,
                0,
                0,
                0
            );
        }
    }
}
