package io.github.richasy.rodel.ui.screens.system;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.AbstractButtonNode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.common.WrappedParagraphNode;
import io.github.richasy.rodel.ui.screens.system.PopupDialogState.ActionButton;
import io.github.richasy.rodel.ui.screens.system.PopupDialogState.Tone;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Centered architectural frosted modal replacing vanilla {@code PopupScreen}, built with
 * {@link FrostedOrnamentSlab}, tone-aware leading icon framing, optional 130:64 banner texture
 * display, multi-paragraph wrapped prose, and dynamic 1..N action footers.
 */
public final class PopupDialogView {
    private static final float BANNER_DEFAULT_W = 260f;
    private static final float BANNER_ASPECT = 64f / 130f;

    private PopupDialogView() {}

    public static Box compose(PopupDialogState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 640f;
        float desired = Math.max(440f, Math.min(580f, state.preferredWidth()));
        float maxPanelW = compact
            ? Math.max(300f, logicalWidth - 32f)
            : Math.min(desired, Math.max(320f, logicalWidth - 48f));

        Box root = Ui.box()
            .id("popup-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("popup-backdrop");

        Box scrimStage = Ui.column()
            .id("popup-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.54f : 0.65f));

        Tone tone = state.tone();
        ToIntFunction<UiTheme> accentFn = t -> toneAccent(t, tone);
        Function<UiTheme, Integer> slabAccentFn = t -> toneAccent(t, tone);

        // --- 1. Header ---
        ConfirmDialogView.FramedIconNode iconBadge = new ConfirmDialogView.FramedIconNode(state.icon(), accentFn);
        Box titleStack = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f);
        String eyebrow = state.eyebrow();
        if (eyebrow != null && !eyebrow.isBlank()) {
            titleStack.add(
                Ui.label(eyebrow.toUpperCase(Locale.ROOT))
                    .id("popup-eyebrow")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(10.5f)
                    .color(t -> tone == Tone.NEUTRAL ? t.muted() : toneAccent(t, tone))
                    .widthPercent(1f)
            );
        }
        titleStack.add(
            new WrappedParagraphNode(state.title(), 17f, FontRole.UI_BOLD, UiTheme::ink)
                .id("popup-title")
        );

        Box header = Ui.row()
            .id("popup-header")
            .widthPercent(1f)
            .minHeight(eyebrow != null ? 62f : 56f)
            .shrink(0f)
            .padding(20f, 12f, 20f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(iconBadge, titleStack);

        // --- 2. Body (Optional Banner Texture + Multi-Paragraph Prose) ---
        Box body = Ui.column()
            .id("popup-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 16f, 20f, 16f)
            .gap(12f);

        TextureHandle banner = state.bannerImage();
        if (banner != null) {
            float bannerW = Math.min(BANNER_DEFAULT_W, Math.max(130f, maxPanelW - 56f));
            float bannerH = Math.round(bannerW * BANNER_ASPECT);
            DialogChrome.FlatInsetCard bannerFrame = new DialogChrome.FlatInsetCard(true)
                .id("popup-banner-frame")
                .widthPercent(1f)
                .shrink(0f)
                .padding(10f, 10f, 10f, 10f)
                .alignItems(FlexAlign.CENTER)
                .justifyContent(Justify.CENTER)
                .children(
                    new BannerTextureNode(banner)
                        .id("popup-banner-image")
                        .size(bannerW, bannerH)
                        .shrink(0f)
                );
            body.add(bannerFrame);
        }

        List<String> messages = state.messages();
        for (int i = 0; i < messages.size(); i++) {
            body.add(
                new WrappedParagraphNode(messages.get(i), 13.5f)
                    .id("popup-message-" + i)
            );
        }

        // --- 3. Footer (WinUI 3 ContentDialog for 1..3 actions; clean 2-col rows for 4+) ---
        List<ActionButton> actions = state.actions();
        FrostedOrnamentSlab panel = FrostedOrnamentSlab.acrylic()
            .surfaceOpacity(0.90f, 0.84f)
            .borderAlpha(0.82f)
            .popoverHighContrast(true)
            .criticalHighContrastBorder(tone == Tone.CRITICAL)
            .accent(slabAccentFn, slabAccentFn)
            .topCrownBar(tone != Tone.NEUTRAL)
            .topCrownThickness(2.0f)
            .id("popup-panel")
            .width(maxPanelW)
            .children(header);

        if (banner != null || !messages.isEmpty()) {
            panel.add(DialogChrome.hairline());
            panel.add(body);
        }

        if (!actions.isEmpty()) {
            panel.add(DialogChrome.hairline());
            panel.add(buildFooter(actions));
        }

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    public static void registerShortcuts(UiRoot root, PopupDialogState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::invokeDismiss);
        root.shortcuts().register(KeyCode.ENTER, 0, state::invokePrimaryAction);
        root.shortcuts().register(KeyCode.KP_ENTER, 0, state::invokePrimaryAction);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("popup-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("popup-panel"), snap);
    }

    private static Box buildFooter(List<ActionButton> actions) {
        if (actions.size() <= 3) {
            List<UiNode<?>> buttons = new ArrayList<>(actions.size());
            for (ActionButton action : actions) {
                buttons.add(buildActionButton(action));
            }
            return DialogChrome.dialogFooter("popup-footer", buttons);
        }
        Box footer = Ui.column()
            .id("popup-footer")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 14f, 20f, 14f)
            .gap(8f);
        for (int i = 0; i < actions.size(); i += 2) {
            Box row = Ui.row()
                .widthPercent(1f)
                .shrink(0f)
                .gap(10f)
                .alignItems(FlexAlign.CENTER);
            row.add(buildActionButton(actions.get(i)));
            if (i + 1 < actions.size()) {
                row.add(buildActionButton(actions.get(i + 1)));
            } else {
                row.add(Ui.box().grow(1f).minWidth(0f));
            }
            footer.add(row);
        }
        return footer;
    }

    private static AbstractButtonNode<?> buildActionButton(ActionButton action) {
        String nodeId = "popup-action-" + action.id();
        return switch (action.style()) {
            case PRIMARY -> Ui.editorialButton(action.label())
                .id(nodeId)
                .variant(Variant.PRIMARY_SOLID)
                .grow(1f)
                .minWidth(0f)
                .height(38f)
                .fontSize(13.5f)
                .onClick(action.onClick());
            case CRITICAL -> Ui.criticalButton(action.label())
                .id(nodeId)
                .grow(1f)
                .minWidth(0f)
                .height(38f)
                .fontSize(13.5f)
                .horizontalPadding(14f)
                .onClick(action.onClick());
            case SECONDARY -> Ui.button(action.label())
                .id(nodeId)
                .grow(1f)
                .minWidth(0f)
                .height(38f)
                .fontSize(13.5f)
                .horizontalPadding(14f)
                .onClick(action.onClick());
        };
    }

    private static int toneAccent(UiTheme theme, Tone tone) {
        return switch (tone) {
            case NEUTRAL -> theme.primary();
            case INFO -> theme.semantics().info();
            case WARNING -> theme.semantics().warning();
            case CRITICAL -> theme.semantics().critical();
        };
    }

    private static final class BannerTextureNode extends UiNode<BannerTextureNode> {
        private final TextureHandle texture;

        private BannerTextureNode(TextureHandle texture) {
            this.texture = texture;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect b = bounds();
            if (b.isEmpty()) {
                return;
            }
            canvas.texture(b, texture, 0f, 0f, 1f, 1f, ColorUtil.OPAQUE_WHITE);
        }
    }
}
