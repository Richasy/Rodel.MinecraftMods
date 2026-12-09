package io.github.richasy.rodel.ui.screens.ingame;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;

/**
 * Pure-Java ceremonial folio dialog for {@code BookSignScreen}.
 */
public final class BookSignView {
    private final Box root;
    private final TextInput titleInput;
    private final BevelButton signBtn;

    public BookSignView(BookSignState state) {
        this.root = Ui.box()
            .id("book-sign-root")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(24f, 20f, 24f, 20f);

        InGameFocusVeil veil = new InGameFocusVeil()
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .strength(0.75f);

        Box card = Ui.box()
            .id("book-sign-card")
            .width(492f)
            .column()
            .padding(24f, 22f, 24f, 22f)
            .gap(16f);

        FrostedOrnamentSlab slab = FrostedOrnamentSlab.localBlur()
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .motif(ContainerOrnamentPayload.MOTIF_FOLIO_BOOK, ContainerOrnamentPayload.ROLE_HERO)
            .accent(theme -> theme.inGame().folioAccent(), theme -> theme.containers().brassGold())
            .intensities(0.66f, 0.65f)
            .topCrownBar(true);

        Box headerRow = Ui.row().widthPercent(1f).alignItems(FlexAlign.CENTER).gap(10f).children(
            Ui.icon(IconId.BOOK_OPEN).iconSize(20f),
            Ui.column().gap(2f).grow(1f).minWidth(0f).children(
                Ui.label(state.strings().eyebrow()).fontRole(FontRole.UI_SEMIBOLD).fontSize(11f).muted(),
                Ui.label(state.strings().title()).fontRole(FontRole.UI_BOLD).fontSize(20f)
            ),
            Ui.badge(state.strings().pageCountLabel(), Badge.Tone.NEUTRAL)
        );

        Box fieldSection = Ui.column().widthPercent(1f).gap(6f);
        Box fieldHeader = Ui.row().widthPercent(1f).justifyContent(Justify.SPACE_BETWEEN).alignItems(FlexAlign.CENTER).children(
            Ui.label(state.strings().enterTitleLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(13f),
            Ui.dynamicLabel(state::titleCounterText)
                .id("book-sign-counter")
                .fontRole(FontRole.UI_REGULAR)
                .fontSize(12f)
                .muted()
        );

        this.signBtn = Ui.accentButton(state.strings().signAndCloseLabel())
            .id("book-sign-confirm")
            .height(36f)
            .grow(1f)
            .minWidth(0f)
            .enabled(state.canFinalize())
            .onClick(state::signAndClose);

        this.titleInput = Ui.textInput(state.bookTitle())
            .id("book-sign-title-input")
            .placeholder(state.strings().titlePlaceholder())
            .maxLength(BookSignState.MAX_TITLE_LENGTH)
            .widthPercent(1f)
            .height(38f)
            .onChange(next -> {
                state.setBookTitle(next);
                signBtn.enabled(state.canFinalize());
            })
            .onSubmit(ignored -> state.signAndClose());

        fieldSection.children(
            fieldHeader,
            titleInput,
            Ui.label(state.strings().authorLine()).fontRole(FontRole.UI_REGULAR).fontSize(12.5f).muted()
        );

        InfoBar warning = Ui.infoBar(InfoBar.Tone.WARNING, state.strings().warningTitle(), state.strings().warningMessage())
            .id("book-sign-warning")
            .widthPercent(1f)
            .closable(false);

        // Equal 2-column footer: primary Sign and Close on left, Cancel on right.
        Box footer = Ui.row().widthPercent(1f).gap(10f).children(
            signBtn,
            Ui.button(state.strings().cancelLabel())
                .id("book-sign-cancel")
                .height(36f)
                .grow(1f)
                .minWidth(0f)
                .onClick(state::cancel)
        );

        card.children(slab, headerRow, fieldSection, warning, footer);
        root.children(veil, card);
    }

    public Box root() {
        return root;
    }

    public TextInput titleInput() {
        return titleInput;
    }
}
