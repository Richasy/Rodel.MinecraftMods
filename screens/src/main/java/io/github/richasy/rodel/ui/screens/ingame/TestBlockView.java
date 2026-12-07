package io.github.richasy.rodel.ui.screens.ingame;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.InGamePalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java frosted architectural console for MC 26.3's {@code TestBlockEditScreen}.
 */
public final class TestBlockView {
    private final TestBlockState state;
    private final Box root;
    private final FrostedOrnamentSlab slab;
    private final Box messageSection;
    private final TextInput messageInput;
    private final Box descriptionHost;

    public TestBlockView(TestBlockState state) {
        this.state = state;
        this.root = Ui.box()
            .id("test-block-root")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(24f, 20f, 24f, 20f);

        InGameFocusVeil veil = new InGameFocusVeil()
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .strength(0.72f);

        Box card = Ui.box()
            .id("test-block-card")
            .width(560f)
            .column()
            .padding(24f, 22f, 24f, 22f)
            .gap(16f);

        this.slab = FrostedOrnamentSlab.localBlur()
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .motif(ContainerOrnamentPayload.MOTIF_STRUCTURAL_WIREFRAME, ContainerOrnamentPayload.ROLE_HERO)
            .accent(theme -> accentForMode(theme, state.mode()), theme -> accentForMode(theme, state.mode()))
            .intensities(0.66f, 0.64f)
            .topCrownBar(true);

        TestBlockState.Strings s = state.strings();
        Box header = Ui.row().widthPercent(1f).alignItems(FlexAlign.CENTER).gap(10f).children(
            Ui.icon(IconId.WRENCH).iconSize(19f),
            Ui.column().gap(2f).grow(1f).minWidth(0f).children(
                Ui.label(s.eyebrow()).fontRole(FontRole.UI_SEMIBOLD).fontSize(11f).muted(),
                Ui.label(s.title()).fontRole(FontRole.UI_BOLD).fontSize(20f)
            )
        );

        List<SegmentedControl.Item<TestBlockState.Mode>> items = new ArrayList<>();
        for (TestBlockState.ModeOption opt : state.modeOptions()) {
            items.add(SegmentedControl.Item.of(opt.mode(), opt.label()));
        }
        SegmentedControl<TestBlockState.Mode> modeSeg = Ui.segmented(items, state.mode())
            .id("test-block-mode")
            .widthPercent(1f)
            .height(34f)
            .onChange(next -> {
                state.setMode(next);
                refreshModeVisibility();
            });

        Box modeGroup = Ui.column().widthPercent(1f).gap(6f).children(
            Ui.label(s.modeLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
            modeSeg
        );

        this.descriptionHost = Ui.column().widthPercent(1f);

        this.messageInput = Ui.textInput(state.message())
            .id("test-block-message")
            .placeholder(s.messagePlaceholder())
            .maxLength(128)
            .widthPercent(1f)
            .height(36f)
            .onChange(state::setMessage)
            .onSubmit(ignored -> state.done());

        this.messageSection = Ui.column().widthPercent(1f).gap(6f).children(
            Ui.label(s.messageLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
            messageInput
        );

        Box footer = Ui.row().widthPercent(1f).gap(10f).children(
            Ui.accentButton(s.doneLabel())
                .id("test-block-done")
                .height(36f)
                .grow(1f)
                .minWidth(0f)
                .onClick(state::done),
            Ui.button(s.cancelLabel())
                .id("test-block-cancel")
                .height(36f)
                .grow(1f)
                .minWidth(0f)
                .onClick(state::cancel)
        );

        card.children(slab, header, modeGroup, descriptionHost, messageSection, footer);
        root.children(veil, card);
        refreshModeVisibility();
    }

    public Box root() {
        return root;
    }

    public TextInput messageInput() {
        return messageInput;
    }

    private void refreshModeVisibility() {
        messageSection.visible(state.showsMessageField());
        descriptionHost.clearChildren();
        InfoBar.Tone tone = switch (state.mode()) {
            case START -> InfoBar.Tone.INFO;
            case LOG -> InfoBar.Tone.WARNING;
            case FAIL -> InfoBar.Tone.CRITICAL;
            case ACCEPT -> InfoBar.Tone.SUCCESS;
        };
        descriptionHost.add(
            Ui.infoBar(tone, state.currentModeLabel(), state.currentModeDescription())
                .widthPercent(1f)
                .closable(false)
        );
        FrostedOrnamentSlab.requestRepaint(slab);
    }

    static int accentForMode(UiTheme theme, TestBlockState.Mode mode) {
        if (theme.isHighContrast()) {
            return theme.focus();
        }
        InGamePalette ig = theme.inGame();
        return switch (mode) {
            case START -> ig.testStart();
            case LOG -> ig.testLog();
            case FAIL -> ig.testFail();
            case ACCEPT -> ig.testAccept();
        };
    }
}
