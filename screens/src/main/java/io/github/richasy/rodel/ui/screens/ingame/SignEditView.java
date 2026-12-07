package io.github.richasy.rodel.ui.screens.ingame;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.InGamePalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;

/**
 * Pure-Java architectural sign workshop shared by {@code SignEditScreen} and
 * {@code HangingSignEditScreen}. Adapts wood-grain SDF ornamentation and live sign plaque
 * preview to all 13 Minecraft 26.3 wood types while pairing 4 full-IME line inputs with
 * real-time width meters.
 */
public final class SignEditView {
    private final SignEditState state;
    private final Box root;
    private final TextInput[] lineInputs = new TextInput[SignEditState.LINE_COUNT];
    private final SignPlaquePreviewNode previewNode;
    private boolean syncing;

    public SignEditView(SignEditState state) {
        this.state = state;
        this.root = Ui.box()
            .id("sign-edit-root")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(24f, 20f, 24f, 20f);

        InGameFocusVeil veil = new InGameFocusVeil()
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .strength(0.68f);

        Box card = Ui.box()
            .id("sign-edit-card")
            .width(560f)
            .column()
            .padding(24f, 20f, 24f, 20f)
            .gap(16f);

        FrostedOrnamentSlab slab = FrostedOrnamentSlab.localBlur()
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .motif(ContainerOrnamentPayload.MOTIF_TIMBER_GRAIN, ContainerOrnamentPayload.ROLE_HERO)
            .accent(
                theme -> theme.inGame().woodTone(state.woodTypeName()).grainAccent(),
                theme -> theme.inGame().woodTone(state.woodTypeName()).borderTrim()
            )
            .intensities(0.62f, 0.64f)
            .topCrownBar(true);

        // Header bar.
        Box headerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .gap(10f);

        Box titleCluster = Ui.row().alignItems(FlexAlign.CENTER).gap(10f).grow(1f).minWidth(0f).children(
            Ui.icon(IconId.EDIT).iconSize(19f),
            Ui.column().gap(2f).grow(1f).minWidth(0f).children(
                Ui.label(state.strings().eyebrow()).fontRole(FontRole.UI_SEMIBOLD).fontSize(11f).muted(),
                Ui.label(state.strings().title()).fontRole(FontRole.UI_BOLD).fontSize(19f)
            )
        );

        Box chips = Ui.row().alignItems(FlexAlign.CENTER).gap(6f).shrink(0f);
        chips.add(Ui.badge(state.strings().woodLabel(), Badge.Tone.NEUTRAL));
        chips.add(Ui.badge(state.strings().sideLabel(), Badge.Tone.INFO));
        if (state.isGlowingText()) {
            chips.add(Ui.badge(state.strings().glowingLabel(), Badge.Tone.WARNING));
        }
        headerRow.children(titleCluster, chips);

        // Live real-time sign plaque preview.
        this.previewNode = new SignPlaquePreviewNode(state);
        previewNode.id("sign-live-preview")
            .widthPercent(1f)
            .height(state.isHanging() ? 168f : 148f);

        // 4 line editors with real-time width meters.
        Box linesCol = Ui.column().widthPercent(1f).gap(8f);
        for (int i = 0; i < SignEditState.LINE_COUNT; i++) {
            final int lineIdx = i;
            TextInput input = Ui.textInput(state.line(i))
                .id("sign-line-input-" + i)
                .placeholder(state.strings().linePlaceholder())
                .grow(1f)
                .height(34f)
                .onChange(val -> {
                    if (!syncing) {
                        state.setActiveLine(lineIdx);
                        state.setLine(lineIdx, val);
                        FrostedOrnamentSlab.requestRepaint(root);
                    }
                });
            lineInputs[i] = input;

            Box lineRow = Ui.row().widthPercent(1f).alignItems(FlexAlign.CENTER).gap(10f).children(
                Ui.label(String.format(java.util.Locale.ROOT, state.strings().linePrefixFormat(), i + 1))
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(12f)
                    .muted()
                    .width(44f)
                    .shrink(0f),
                input,
                new LineFillMeterNode(state, lineIdx).width(46f).height(6f).shrink(0f)
            );
            linesCol.add(lineRow);
        }

        // Single-button right-half WinUI 3 footer.
        Box footer = Ui.row().widthPercent(1f).gap(10f).children(
            Ui.box().grow(1f).minWidth(0f),
            Ui.accentButton(state.strings().doneLabel())
                .id("sign-edit-done")
                .height(36f)
                .grow(1f)
                .minWidth(0f)
                .onClick(state::done)
        );

        card.children(slab, headerRow, previewNode, linesCol, footer);
        root.children(veil, card);
    }

    public Box root() {
        return root;
    }

    public TextInput lineInput(int index) {
        return lineInputs[Math.max(0, Math.min(SignEditState.LINE_COUNT - 1, index))];
    }

    public void syncLineFromAdapter(int index, String value) {
        if (index < 0 || index >= SignEditState.LINE_COUNT) {
            return;
        }
        syncing = true;
        try {
            if (!lineInputs[index].text().equals(value)) {
                lineInputs[index].text(value);
            }
        } finally {
            syncing = false;
        }
        FrostedOrnamentSlab.requestRepaint(previewNode);
    }

    public void notifyActiveLineChanged(int index) {
        state.setActiveLine(index);
        FrostedOrnamentSlab.requestRepaint(previewNode);
    }

    private static final class LineFillMeterNode extends UiNode<LineFillMeterNode> {
        private final SignEditState state;
        private final int lineIndex;

        LineFillMeterNode(SignEditState state, int lineIndex) {
            this.state = state;
            this.lineIndex = lineIndex;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect b = bounds();
            if (b.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            double ratio = state.lineWidthRatio(lineIndex);
            int track = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(theme.edge(), 0.28f);
            int border = theme.isHighContrast() ? theme.edge() : 0;
            canvas.surface(b, 0f, track, track, border == 0 ? 0f : 1f, border, BevelStyle.FLAT, 0, 0, 0);
            if (ratio > 0.005) {
                float fillW = Math.max(2f, (float) (b.width() * ratio));
                int fill = theme.isHighContrast()
                    ? theme.focus()
                    : (ratio >= 0.92 ? theme.semantics().warning() : theme.inGame().woodTone(state.woodTypeName()).grainAccent());
                canvas.surface(new Rect(b.x(), b.y(), fillW, b.height()), 0f, fill, fill, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }

    private static final class SignPlaquePreviewNode extends UiNode<SignPlaquePreviewNode> {
        private final SignEditState state;

        SignPlaquePreviewNode(SignEditState state) {
            this.state = state;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect b = bounds();
            if (b.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            InGamePalette.SignWoodTone tone = theme.inGame().woodTone(state.woodTypeName());

            // Subtle architectural showcase alcove behind the sign plaque.
            int alcoveFill = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(theme.isLight() ? theme.ink() : theme.hud().barTrack(), theme.isLight() ? 0.05f : 0.42f);
            int alcoveBorder = theme.isHighContrast()
                ? theme.edge()
                : ColorUtil.withAlpha(theme.edge(), 0.45f);
            canvas.surface(b, 0f, alcoveFill, alcoveFill, 1f, alcoveBorder, BevelStyle.FLAT, 0, 0, 0);

            float plaqueW = state.isHanging() ? Math.min(286f, b.width() - 60f) : Math.min(368f, b.width() - 40f);
            float plaqueH = 108f;
            float plaqueX = b.x() + (b.width() - plaqueW) * 0.5f;
            float plaqueY = state.isHanging()
                ? b.y() + 42f
                : b.y() + (b.height() - plaqueH) * 0.5f - 4f;
            Rect plaque = new Rect(plaqueX, plaqueY, plaqueW, plaqueH);

            // Hanging Sign twin metallic suspension chains + top rail.
            if (state.isHanging()) {
                int chainCol = tone.hangingChain();
                float railW = plaqueW + 32f;
                float railX = b.x() + (b.width() - railW) * 0.5f;
                canvas.surface(new Rect(railX, b.y() + 10f, railW, 5f), 0f, chainCol, chainCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                float leftChainX = plaque.x() + 34f;
                float rightChainX = plaque.right() - 37f;
                for (float cx : new float[] {leftChainX, rightChainX}) {
                    for (float cy = b.y() + 15f; cy < plaque.y() - 1f; cy += 7f) {
                        float segH = Math.min(5f, plaque.y() - cy);
                        canvas.surface(new Rect(cx, cy, 3f, segH), 0f, chainCol, chainCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                    }
                    // Anchor ring mount on top edge of hanging plaque.
                    canvas.surface(new Rect(cx - 2f, plaque.y() - 3f, 7f, 4f), 0f, chainCol, chainCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                }
            } else {
                // Standing Sign subtle wooden post base below the plaque.
                float postW = 18f;
                float postX = b.x() + (b.width() - postW) * 0.5f;
                float postH = Math.max(0f, b.bottom() - plaque.bottom() - 2f);
                if (postH > 2f) {
                    canvas.surface(
                        new Rect(postX, plaque.bottom(), postW, postH),
                        0f,
                        tone.plaqueBottom(),
                        tone.plaqueBottom(),
                        1f,
                        tone.borderTrim(),
                        BevelStyle.FLAT,
                        0,
                        0,
                        0
                    );
                }
            }

            // Grounded shadow behind the timber plaque (disabled in HC).
            if (!theme.isHighContrast()) {
                canvas.emit(new DrawCommand.Shadow(plaque, 0f, 8f, 0f, 0f, 3f, ColorUtil.withAlpha(theme.shadow(), 0.45f), false, true));
            }

            // Timber sign board face.
            canvas.surface(
                plaque,
                0f,
                tone.plaqueTop(),
                tone.plaqueBottom(),
                state.isHanging() ? 2f : 1.5f,
                tone.borderTrim(),
                theme.isHighContrast() ? BevelStyle.FLAT : BevelStyle.RAISED,
                theme.isHighContrast() ? 0 : ColorUtil.withAlpha(theme.bevelHighlight(), 0.25f),
                theme.isHighContrast() ? 0 : ColorUtil.withAlpha(theme.bevelShadow(), 0.35f),
                0
            );

            // Horizontal plank seams + corner joinery pins (disabled in HC).
            if (!theme.isHighContrast()) {
                int seamCol = ColorUtil.withAlpha(tone.borderTrim(), 0.30f);
                for (int plank = 1; plank <= 3; plank++) {
                    float py = plaque.y() + plaque.height() * (plank / 4f);
                    canvas.surface(new Rect(plaque.x() + 2f, py, Math.max(0f, plaque.width() - 4f), 1f), 0f, seamCol, seamCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                }
            }

            // Render live 4-line text preview centered on the plaque.
            float fontSize = 15f;
            float rowH = plaque.height() / 4f;
            int inkCol = resolvePreviewInk(theme, tone);
            int glowCol = resolveGlowOutline(theme, inkCol);

            for (int i = 0; i < SignEditState.LINE_COUNT; i++) {
                float rowTop = plaque.y() + i * rowH;
                if (i == state.activeLine()) {
                    int activeBar = theme.isHighContrast() ? theme.focus() : tone.grainAccent();
                    canvas.surface(new Rect(plaque.x() + 3f, rowTop + 5f, 2.5f, Math.max(4f, rowH - 10f)), 0f, activeBar, activeBar, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                    canvas.surface(new Rect(plaque.right() - 5.5f, rowTop + 5f, 2.5f, Math.max(4f, rowH - 10f)), 0f, activeBar, activeBar, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                }
                String txt = state.line(i);
                if (txt.isEmpty()) {
                    continue;
                }
                float lh = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, fontSize);
                float ty = rowTop + (rowH - lh) * 0.5f;
                if (state.isGlowingText() && !theme.isHighContrast()) {
                    canvas.text(txt, plaque.x() + 9f, ty, plaque.width() - 18f, FontRole.UI_SEMIBOLD, fontSize, glowCol, DrawCommand.TextAlign.CENTER, true);
                    canvas.text(txt, plaque.x() + 11f, ty, plaque.width() - 18f, FontRole.UI_SEMIBOLD, fontSize, glowCol, DrawCommand.TextAlign.CENTER, true);
                    canvas.text(txt, plaque.x() + 10f, ty - 1f, plaque.width() - 18f, FontRole.UI_SEMIBOLD, fontSize, glowCol, DrawCommand.TextAlign.CENTER, true);
                    canvas.text(txt, plaque.x() + 10f, ty + 1f, plaque.width() - 18f, FontRole.UI_SEMIBOLD, fontSize, glowCol, DrawCommand.TextAlign.CENTER, true);
                }
                canvas.text(txt, plaque.x() + 10f, ty, plaque.width() - 20f, FontRole.UI_SEMIBOLD, fontSize, inkCol, DrawCommand.TextAlign.CENTER, true);
            }
        }

        private int resolvePreviewInk(UiTheme theme, InGamePalette.SignWoodTone tone) {
            if (theme.isHighContrast()) {
                return theme.ink();
            }
            int rgb = state.dyeTextColorArgb() & 0x00FFFFFF;
            // Default black ink on dark woods (Dark Oak, Spruce, Crimson, Warped, Mangrove) needs crisp legibility.
            int bg = tone.plaqueTop();
            int bgLum = ((((bg >>> 16) & 0xFF) * 299) + (((bg >>> 8) & 0xFF) * 587) + ((bg & 0xFF) * 114)) / 1000;
            if (rgb == 0x000000 && bgLum < 105) {
                return theme.isLight() ? theme.primaryInk() : theme.ink();
            }
            return 0xFF000000 | rgb;
        }

        private static int resolveGlowOutline(UiTheme theme, int ink) {
            int lum = ((((ink >>> 16) & 0xFF) * 299) + (((ink >>> 8) & 0xFF) * 587) + ((ink & 0xFF) * 114)) / 1000;
            return lum < 80 ? theme.bevelHighlight() : ColorUtil.withAlpha(theme.shadow(), 0.85f);
        }
    }
}
