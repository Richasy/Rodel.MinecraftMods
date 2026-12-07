package io.github.richasy.rodel.ui.screens.ingame;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.TextArea;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;

/**
 * Pure-Java architectural writing desk view for {@code BookEditScreen}, composing the multi-line
 * {@link TextArea} widget with full SDL 3.4 CJK IME support inside a {@code MOTIF_FOLIO_BOOK}
 * frosted folio slab.
 */
public final class BookEditView {
    private final BookEditState state;
    private final Box root;
    private final TextArea editor;
    private final BevelButton prevBtn;
    private final BevelButton nextBtn;
    private boolean syncingText;

    public BookEditView(BookEditState state) {
        this.state = state;
        this.root = Ui.box()
            .id("book-edit-root")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(24f, 20f, 24f, 20f);

        InGameFocusVeil veil = new InGameFocusVeil()
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .strength(0.70f);

        Box folioCard = Ui.box()
            .id("book-edit-card")
            .width(580f)
            .maxWidth(620f)
            .heightPercent(0.86f)
            .maxHeight(700f)
            .column()
            .padding(24f, 20f, 24f, 20f)
            .gap(14f);

        FrostedOrnamentSlab slab = FrostedOrnamentSlab.localBlur()
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .motif(ContainerOrnamentPayload.MOTIF_FOLIO_BOOK, ContainerOrnamentPayload.ROLE_HERO)
            .accent(theme -> theme.inGame().folioAccent(), theme -> theme.containers().oakAmber())
            .intensities(0.62f, 0.68f)
            .topCrownBar(true);

        // Header strip.
        Box headerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .gap(12f);

        Box titleCluster = Ui.row().alignItems(FlexAlign.CENTER).gap(10f).grow(1f).minWidth(0f).children(
            Ui.icon(IconId.EDIT).iconSize(19f),
            Ui.column().gap(2f).grow(1f).minWidth(0f).children(
                Ui.label(state.strings().eyebrow()).fontRole(FontRole.UI_SEMIBOLD).fontSize(11f).muted(),
                Ui.label(state.strings().title()).fontRole(FontRole.UI_BOLD).fontSize(19f)
            )
        );

        Box metaCluster = Ui.column().alignItems(FlexAlign.END).gap(2f).shrink(0f).children(
            Ui.dynamicLabel(state::pageIndicatorText)
                .id("book-edit-page-indicator")
                .fontRole(FontRole.UI_SEMIBOLD)
                .fontSize(12.5f),
            Ui.dynamicLabel(state::charBudgetText)
                .id("book-edit-char-budget")
                .fontRole(FontRole.UI_REGULAR)
                .fontSize(11.5f)
                .muted()
        );

        headerRow.children(titleCluster, metaCluster);

        // Multi-line page editor.
        this.editor = Ui.textArea(state.currentText())
            .id("book-edit-textarea")
            .placeholder(state.strings().editorPlaceholder())
            .maxLength(BookEditState.MAX_PAGE_CHARS)
            .fontSize(15.5f)
            .lineGap(6f)
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .onChange(text -> {
                if (!syncingText) {
                    state.updateText(text);
                    updateNavButtons();
                }
            });

        // Page navigation strip.
        Box navRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .gap(12f);

        this.prevBtn = Ui.button(state.strings().prevPage())
            .id("book-edit-prev")
            .leadingIcon(IconId.CHEVRON_LEFT)
            .height(34f)
            .minWidth(124f)
            .onClick(state::prevPage);

        this.nextBtn = Ui.button(state.strings().nextPage())
            .id("book-edit-next")
            .trailingIcon(IconId.CHEVRON_RIGHT)
            .height(34f)
            .minWidth(124f)
            .onClick(state::nextPage);

        navRow.children(
            prevBtn,
            Ui.dynamicLabel(state::pageIndicatorText).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).muted(),
            nextBtn
        );

        // Equal 2-column footer: Sign on left, Done primary on right.
        Box footerRow = Ui.row()
            .widthPercent(1f)
            .gap(10f)
            .children(
                Ui.button(state.strings().signLabel())
                    .id("book-edit-sign")
                    .leadingIcon(IconId.EDIT)
                    .height(36f)
                    .grow(1f)
                    .minWidth(0f)
                    .onClick(state::sign),
                Ui.accentButton(state.strings().doneLabel())
                    .id("book-edit-done")
                    .height(36f)
                    .grow(1f)
                    .minWidth(0f)
                    .onClick(state::done)
            );

        folioCard.children(slab, headerRow, editor, navRow, footerRow);
        root.children(veil, folioCard);
        updateNavButtons();
    }

    public Box root() {
        return root;
    }

    public TextArea editor() {
        return editor;
    }

    public void syncFromState() {
        syncingText = true;
        try {
            editor.text(state.currentText());
        } finally {
            syncingText = false;
        }
        updateNavButtons();
        FrostedOrnamentSlab.requestRepaint(root);
    }

    private void updateNavButtons() {
        prevBtn.enabled(state.hasPrevPage());
        nextBtn.enabled(state.canAdvancePage());
        nextBtn.label(state.willAppendNewPage() ? state.strings().newPageLabel() : state.strings().nextPage());
    }
}
