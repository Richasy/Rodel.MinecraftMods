package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.LayoutConstraint;
import io.github.richasy.rodel.ui.core.layout.Size2f;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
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
import io.github.richasy.rodel.ui.core.widget.AbstractButtonNode;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Checkbox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToIntFunction;

/**
 * Centered architectural frosted confirmation dialog matching {@code ModalDialog} craft,
 * with leading framed icon, optional eyebrow, wrapped body copy, optional secondary {@link InfoBar},
 * optional opt-in {@link Checkbox}, delay-aware buttons, and {@code Esc}/{@code Enter} shortcuts.
 */
public final class ConfirmDialogView {
    private ConfirmDialogView() {}

    public static Box compose(ConfirmDialogState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 640f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 520f;

        Box root = Ui.box()
            .id("confirm-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("confirm-backdrop");

        Box scrimStage = Ui.column()
            .id("confirm-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.55f : 0.65f));

        // --- 1. Header ---
        boolean headerCritical = state.isCritical() || state.warningTone() == ConfirmDialogState.NoticeTone.CRITICAL;
        FramedIconNode iconBadge = new FramedIconNode(state.icon(), headerCritical);
        Box titleStack = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f);
        String eyebrow = state.eyebrow();
        if (eyebrow != null && !eyebrow.isBlank()) {
            titleStack.add(
                Ui.label(eyebrow.toUpperCase(Locale.ROOT))
                    .id("confirm-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(t -> headerCritical ? t.semantics().critical() : t.muted())
                    .widthPercent(1f)
            );
        }
        titleStack.add(
            Ui.label(state.title())
                .id("confirm-title")
                .fontRole(FontRole.UI_BOLD)
                .fontSize(17f)
                .widthPercent(1f)
        );

        Box header = Ui.row()
            .id("confirm-header")
            .widthPercent(1f)
            .minHeight(eyebrow != null ? 62f : 56f)
            .shrink(0f)
            .padding(20f, 12f, 20f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconBadge, titleStack);

        // --- 2. Body ---
        Box body = Ui.column()
            .id("confirm-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 16f, 20f, 16f)
            .gap(14f)
            .children(
                new WrappedCopyNode(state.message(), 13.5f)
                    .id("confirm-message")
                    .widthPercent(1f)
                    .shrink(0f)
            );

        if (state.hasWarning()) {
            String rawWarnTitle = state.warningTitle();
            String warnMsg = state.warningMessage();
            body.add(
                new NoticeCalloutNode(state.warningTone(), rawWarnTitle, warnMsg)
                    .id("confirm-warning")
                    .widthPercent(1f)
                    .shrink(0f)
            );
        }

        if (!state.links().isEmpty()) {
            Box linkRow = Ui.row()
                .id("confirm-links")
                .widthPercent(1f)
                .shrink(0f)
                .gap(8f)
                .alignItems(FlexAlign.CENTER);
            for (ConfirmDialogState.LinkAction link : state.links()) {
                linkRow.add(
                    Ui.button(link.label())
                        .id("confirm-link-" + link.id())
                        .subtle()
                        .leadingIcon(IconId.OPEN_EXTERNAL)
                        .height(30f)
                        .fontSize(12.5f)
                        .horizontalPadding(10f)
                        .shrink(0f)
                        .onClick(link.onClick())
                );
            }
            body.add(linkRow);
        }

        String checkboxLabel = state.checkboxLabel();
        if (checkboxLabel != null) {
            Checkbox optCheckbox = Ui.checkbox(checkboxLabel, state.isCheckboxChecked())
                .id("confirm-checkbox")
                .onChange(state::setCheckboxChecked);
            body.add(optCheckbox);
        }

        // --- 3. Footer ---
        boolean initialEnabled = state.actionsEnabled().get();
        String cancelLabel = state.cancelLabel();
        BevelButton cancelButton = cancelLabel != null
            ? Ui.button(cancelLabel)
                .id("confirm-cancel")
                .grow(1f)
                .minWidth(0f)
                .height(38f)
                .fontSize(13.5f)
                .horizontalPadding(14f)
                .enabled(initialEnabled)
                .onClick(state::invokeCancel)
            : null;

        AbstractButtonNode<?> confirmButton = state.isCritical()
            ? Ui.criticalButton(state.confirmLabel())
                .id("confirm-accept")
                .grow(1f)
                .minWidth(0f)
                .height(38f)
                .fontSize(13.5f)
                .horizontalPadding(14f)
                .enabled(initialEnabled)
                .onClick(state::invokeConfirm)
            : Ui.editorialButton(state.confirmLabel())
                .id("confirm-accept")
                .variant(Variant.PRIMARY_SOLID)
                .grow(1f)
                .minWidth(0f)
                .height(38f)
                .fontSize(13.5f)
                .enabled(initialEnabled)
                .onClick(state::invokeConfirm);

        Box footer = Ui.row()
            .id("confirm-footer")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 14f, 20f, 14f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER);
        if (cancelButton == null) {
            // WinUI ContentDialog convention: a single footer button occupies the right half width.
            footer.add(Ui.box().grow(1f).minWidth(0f));
            footer.add(confirmButton);
        } else {
            footer.add(confirmButton);
            footer.add(cancelButton);
        }

        state.setViewSyncCallback(() -> {
            boolean enabled = state.actionsEnabled().get();
            if (cancelButton != null) {
                cancelButton.enabled(enabled);
            }
            confirmButton.enabled(enabled);
        });

        FrostedDialogCard panel = new FrostedDialogCard()
            .id("confirm-panel")
            .width(maxPanelW)
            .children(
                header,
                hairline(),
                body,
                hairline(),
                footer
            );

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    public static void registerShortcuts(UiRoot root, ConfirmDialogState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::invokeEscape);
        root.shortcuts().register(KeyCode.ENTER, 0, state::invokeConfirm);
        root.shortcuts().register(KeyCode.KP_ENTER, 0, state::invokeConfirm);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant) {
        playEntrance(root, motion, instant, false);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("confirm-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("confirm-panel"), snap);
    }

    private static Box hairline() {
        return Ui.box()
            .widthPercent(1f)
            .height(1f)
            .shrink(0f)
            .background(t -> t.semantics().divider());
    }

    public static final class FrostedDialogCard extends UiNode<FrostedDialogCard> {
        public FrostedDialogCard() {
            column();
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            SemanticPalette sem = theme.semantics();
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            if (theme.isHighContrast()) {
                canvas.surface(
                    r,
                    0f,
                    sem.popoverSurface(),
                    sem.popoverSurface(),
                    1.5f,
                    sem.popoverBorder(),
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
                return;
            }
            canvas.shadow(r, radius, 20f, 0f, 0f, 8f, ColorUtil.withAlpha(theme.shadow(), 0.58f), false, false);
            if (theme.acrylicBlurRadius() > 0f) {
                int glassTint = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.90f : 0.84f);
                canvas.acrylic(r, radius, glassTint, theme.acrylicBlurRadius());
                int border = ColorUtil.withAlpha(theme.edge(), 0.82f);
                canvas.surface(r, radius, 0, 0, 1f, border, BevelStyle.FLAT, 0, 0, 0);
            } else {
                int bg = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.94f : 0.90f);
                int border = ColorUtil.withAlpha(theme.edge(), 0.82f);
                canvas.surface(r, radius, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
            }
            if (r.width() > 2f && r.height() > 2f) {
                int topSpecular = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.78f : 0.38f);
                canvas.surface(
                    new Rect(r.x() + 1f, r.y() + 1f, r.width() - 2f, 1f),
                    0f,
                    topSpecular,
                    topSpecular,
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

    public static final class FramedIconNode extends UiNode<FramedIconNode> {
        private final IconId icon;
        private final ToIntFunction<UiTheme> accentProvider;

        public FramedIconNode(IconId icon, boolean critical) {
            this(icon, t -> critical ? t.semantics().critical() : t.primary());
        }

        public FramedIconNode(IconId icon, ToIntFunction<UiTheme> accentProvider) {
            this.icon = icon;
            this.accentProvider = accentProvider;
            size(36f, 36f);
            shrink(0f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            int accent = accentProvider.applyAsInt(theme);
            int bg = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(accent, 0.16f);
            int border = theme.isHighContrast()
                ? accent
                : ColorUtil.withAlpha(accent, 0.45f);
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            canvas.surface(bounds(), radius, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            float s = 18f;
            canvas.icon(
                icon,
                bounds().x() + (bounds().width() - s) * 0.5f,
                bounds().y() + (bounds().height() - s) * 0.5f,
                s,
                accent,
                false
            );
        }
    }

    /**
     * Multi-line wrapping semantic notice callout styled with a 90-degree architectural surface,
     * 3px left semantic accent rule, semantic icon, and wrapped body prose so long localized
     * notices (e.g. Xbox privacy guidance or experimental pack lists) never truncate.
     */
    public static final class NoticeCalloutNode extends UiNode<NoticeCalloutNode> {
        private final ConfirmDialogState.NoticeTone tone;

        public NoticeCalloutNode(
            ConfirmDialogState.NoticeTone tone,
            @Nullable String title,
            @Nullable String message
        ) {
            this.tone = tone != null ? tone : ConfirmDialogState.NoticeTone.INFO;
            row();
            padding(14f, 10f, 14f, 10f);
            gap(10f);
            alignItems(FlexAlign.START);

            IconId toneIcon = switch (this.tone) {
                case INFO -> IconId.INFO;
                case WARNING -> IconId.WARNING;
                case CRITICAL -> IconId.ERROR;
            };
            add(
                Ui.icon(toneIcon)
                    .iconSize(16f)
                    .shrink(0f)
                    .margin(0f, 2f, 0f, 0f)
                    .color(this::accentColor)
            );

            Box copyCol = Ui.column()
                .grow(1f)
                .minWidth(0f)
                .gap(3f);
            if (title != null && !title.isBlank()) {
                copyCol.add(
                    new WrappedCopyNode(title, 12.5f, FontRole.UI_SEMIBOLD, UiTheme::ink)
                        .widthPercent(1f)
                        .shrink(0f)
                );
            }
            if (message != null && !message.isBlank()) {
                copyCol.add(
                    new WrappedCopyNode(message, 12f, FontRole.UI_REGULAR, UiTheme::muted)
                        .widthPercent(1f)
                        .shrink(0f)
                );
            }
            add(copyCol);
        }

        private int accentColor(UiTheme theme) {
            return switch (tone) {
                case INFO -> theme.semantics().info();
                case WARNING -> theme.semantics().warning();
                case CRITICAL -> theme.semantics().critical();
            };
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            int accent = accentColor(theme);
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            int bg = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(accent, theme.isLight() ? 0.10f : 0.14f);
            int border = theme.isHighContrast()
                ? accent
                : ColorUtil.withAlpha(accent, theme.isLight() ? 0.42f : 0.48f);
            canvas.surface(r, radius, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            if (r.width() > 3f && r.height() > 2f) {
                canvas.surface(
                    new Rect(r.x(), r.y(), 3f, r.height()),
                    0f,
                    accent,
                    accent,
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

    public static final class WrappedCopyNode extends UiNode<WrappedCopyNode> {
        private final String text;
        private final float fontSize;
        private final FontRole fontRole;
        private final @Nullable ToIntFunction<UiTheme> colorProvider;

        public WrappedCopyNode(String text, float fontSize) {
            this(text, fontSize, FontRole.UI_REGULAR, null);
        }

        public WrappedCopyNode(String text, float fontSize, @Nullable ToIntFunction<UiTheme> colorProvider) {
            this(text, fontSize, FontRole.UI_REGULAR, colorProvider);
        }

        public WrappedCopyNode(
            String text,
            float fontSize,
            FontRole fontRole,
            @Nullable ToIntFunction<UiTheme> colorProvider
        ) {
            this.text = text != null ? text : "";
            this.fontSize = fontSize;
            this.fontRole = fontRole != null ? fontRole : FontRole.UI_REGULAR;
            this.colorProvider = colorProvider;
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
            float maxW = known.hasWidth()
                ? known.width()
                : (constraint.definiteWidth() ? Math.max(120f, constraint.availableWidth()) : 440f);
            List<String> lines = wrapLines(text, maxW, measurer, fontRole, fontSize);
            float lineH = measurer.lineHeight(fontRole, fontSize) + 3f;
            float h = known.hasHeight() ? known.height() : Math.max(lineH, lines.size() * lineH);
            return new Size2f(maxW, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (text.isEmpty() || bounds().isEmpty()) {
                return;
            }
            List<String> lines = wrapLines(
                text,
                Math.max(40f, bounds().width()),
                ctx.textMeasurer(),
                fontRole,
                fontSize
            );
            float lineH = ctx.textMeasurer().lineHeight(fontRole, fontSize) + 3f;
            float y = bounds().y();
            int color = colorProvider != null ? colorProvider.applyAsInt(ctx.theme()) : ctx.theme().ink();
            for (String line : lines) {
                canvas.text(
                    line,
                    bounds().x(),
                    y,
                    bounds().width(),
                    fontRole,
                    fontSize,
                    color,
                    DrawCommand.TextAlign.LEFT,
                    false
                );
                y += lineH;
            }
        }

        private static List<String> wrapLines(
            String raw,
            float maxWidth,
            TextMeasurer measurer,
            FontRole role,
            float size
        ) {
            List<String> out = new ArrayList<>();
            if (raw.isEmpty()) {
                return out;
            }
            int len = raw.length();
            int start = 0;
            while (start <= len) {
                int nl = raw.indexOf('\n', start);
                String paragraph = nl < 0 ? raw.substring(start) : raw.substring(start, nl);
                wrapParagraph(paragraph.replace("\r", ""), maxWidth, measurer, role, size, out);
                if (nl < 0) {
                    break;
                }
                start = nl + 1;
            }
            return out;
        }

        private static void wrapParagraph(
            String paragraph,
            float maxWidth,
            TextMeasurer measurer,
            FontRole role,
            float size,
            List<String> out
        ) {
            if (paragraph.isEmpty()) {
                out.add("");
                return;
            }
            if (measurer.measureWidth(paragraph, role, size) <= maxWidth) {
                out.add(paragraph);
                return;
            }
            List<String> tokens = tokenizeForWrap(paragraph);
            StringBuilder line = new StringBuilder();
            for (String rawToken : tokens) {
                String token = rawToken;
                String candidate = line + token;
                if (line.length() > 0 && measurer.measureWidth(candidate.stripTrailing(), role, size) > maxWidth) {
                    out.add(line.toString().stripTrailing());
                    line.setLength(0);
                    token = token.stripLeading();
                }
                if (measurer.measureWidth(token.stripTrailing(), role, size) > maxWidth) {
                    for (int c = 0; c < token.length(); c++) {
                        char ch = token.charAt(c);
                        if (line.length() > 0 && measurer.measureWidth(line.toString() + ch, role, size) > maxWidth) {
                            out.add(line.toString().stripTrailing());
                            line.setLength(0);
                        }
                        line.append(ch);
                    }
                } else {
                    line.append(token);
                }
            }
            if (line.length() > 0) {
                out.add(line.toString().stripTrailing());
            }
        }

        /**
         * Tokenizes mixed CJK and Latin/URL prose so CJK wraps cleanly at character boundaries
         * (never stranding closing punctuation at line start) while ASCII words and URLs remain
         * intact unless a single token exceeds {@code maxWidth}.
         */
        private static List<String> tokenizeForWrap(String text) {
            List<String> tokens = new ArrayList<>();
            int i = 0;
            int n = text.length();
            while (i < n) {
                char ch = text.charAt(i);
                if (Character.isWhitespace(ch)) {
                    int start = i;
                    while (i < n && Character.isWhitespace(text.charAt(i))) {
                        i++;
                    }
                    String ws = text.substring(start, i);
                    if (!tokens.isEmpty()) {
                        tokens.set(tokens.size() - 1, tokens.get(tokens.size() - 1) + ws);
                    } else {
                        tokens.add(ws);
                    }
                } else if (isCjkBreakable(ch)) {
                    int start = i++;
                    while (i < n && isClosingPunctuation(text.charAt(i))) {
                        i++;
                    }
                    tokens.add(text.substring(start, i));
                } else {
                    int start = i;
                    while (i < n && !Character.isWhitespace(text.charAt(i)) && !isCjkBreakable(text.charAt(i))) {
                        i++;
                    }
                    while (i < n && isClosingPunctuation(text.charAt(i))) {
                        i++;
                    }
                    tokens.add(text.substring(start, i));
                }
            }
            return tokens;
        }

        private static boolean isCjkBreakable(char ch) {
            if (isClosingPunctuation(ch)) {
                return false;
            }
            Character.UnicodeBlock block = Character.UnicodeBlock.of(ch);
            return Character.isIdeographic(ch)
                || Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION.equals(block)
                || Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS.equals(block)
                || Character.UnicodeBlock.HIRAGANA.equals(block)
                || Character.UnicodeBlock.KATAKANA.equals(block)
                || Character.UnicodeBlock.HANGUL_SYLLABLES.equals(block);
        }

        private static boolean isClosingPunctuation(char ch) {
            return ch == '。' || ch == '，' || ch == '、' || ch == '！' || ch == '？'
                || ch == '：' || ch == '；' || ch == '）' || ch == '》' || ch == '」'
                || ch == '】' || ch == '”' || ch == '’' || ch == ')' || ch == ']'
                || ch == '.' || ch == ',' || ch == ';' || ch == ':' || ch == '!' || ch == '?';
        }
    }
}
