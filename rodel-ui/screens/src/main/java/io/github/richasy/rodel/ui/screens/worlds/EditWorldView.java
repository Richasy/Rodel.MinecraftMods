package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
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
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Checkbox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ModalDialog;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Living Game UI World Edit &amp; Maintenance workbench replacing vanilla {@code EditWorldScreen}.
 * Floats frosted architectural setting cards over the continuous 4K blurred backdrop with inline
 * rename, icon reset, in-place backup, local folder actions, and an in-place optimize confirmation
 * modal (no top-right close button).
 */
public final class EditWorldView {
    public static final String OPTIMIZE_MODAL_ID = "edit-world-optimize-modal";
    private static final float CONTENT_MAX_WIDTH = 840f;

    private EditWorldView() {}

    public static Box compose(EditWorldState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float horizPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        boolean splitHeader = EditorialHeader.supportsSplitCenteredHeader(
            logicalWidth,
            logicalHeight,
            CONTENT_MAX_WIDTH
        );
        EditWorldStrings strings = state.strings();
        boolean[] syncing = {false};

        Box root = Ui.box()
            .id("edit-world-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("edit-world-backdrop");

        // --- 1. Editorial Header ---
        String eyebrow = state.subtitleLine().isBlank()
            ? strings.formatFolderPath(state.levelId())
            : strings.formatFolderPath(state.levelId()) + " · " + state.subtitleLine();

        Box headerBar;
        @Nullable Box floatingBackAnchor;
        if (splitHeader) {
            headerBar = EditorialHeader.createSplitCenteredHeaderSlot(
                "edit-world-header",
                eyebrow,
                "edit-world-eyebrow",
                strings.title(),
                "edit-world-title",
                null,
                CONTENT_MAX_WIDTH,
                logicalWidth,
                logicalHeight,
                8f
            );
            floatingBackAnchor = EditorialHeader.createFloatingBackAnchor(
                "edit-world-back-anchor",
                "edit-world-back",
                strings.backLabel(),
                logicalWidth,
                logicalHeight,
                state::invokeBack
            );
        } else {
            headerBar = EditorialHeader.builder(strings.title())
                .id("edit-world-header")
                .eyebrow(eyebrow)
                .eyebrowId("edit-world-eyebrow")
                .titleId("edit-world-title")
                .viewport(logicalWidth, logicalHeight)
                .backButton("edit-world-back", strings.backLabel(), state::invokeBack)
                .build();
            floatingBackAnchor = null;
        }

        // --- 2. Optional Live Status Banner ---
        InfoBar statusBar = Ui.infoBar(InfoBar.Tone.INFO, "", "")
            .id("edit-world-status-bar")
            .closable(false);
        statusBar.visible(false);

        // --- 3. Card Group 1: World Identity ---
        TextInput nameInput = Ui.textInput(state.draftWorldName().get())
            .id("edit-world-name-input")
            .placeholder(strings.worldNamePlaceholder())
            .width(compact ? 190f : 240f)
            .height(34f)
            .onChange(text -> {
                if (!syncing[0]) {
                    state.setDraftWorldName(text);
                }
            })
            .onSubmit(text -> state.invokeSaveName());

        BevelButton saveNameBtn = Ui.accentButton(strings.saveNameLabel())
            .id("edit-world-save-name")
            .leadingIcon(IconId.SAVE)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .enabled(state.canSaveName())
            .onClick(state::invokeSaveName);

        Box nameControlCluster = Ui.row()
            .gap(8f)
            .alignItems(FlexAlign.CENTER)
            .children(nameInput, saveNameBtn);

        SettingRow nameRow = Ui.settingRow(strings.worldNameLabel(), strings.worldNameDescription())
            .id("edit-world-name-row")
            .icon(IconId.EDIT)
            .control(nameControlCluster);

        BevelButton resetIconBtn = Ui.button(strings.resetIconAction())
            .id("edit-world-reset-icon")
            .leadingIcon(IconId.RESET)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .enabled(state.hasIcon().get())
            .onClick(state::invokeResetIcon);

        SettingRow resetIconRow = Ui.settingRow(
            strings.resetIconTitle(),
            state.hasIcon().get() ? strings.resetIconDescription() : strings.resetIconMissingDescription()
        )
            .id("edit-world-reset-icon-row")
            .icon(IconId.WORLD)
            .control(resetIconBtn);

        SettingGroupCard identityCard = Ui.settingGroup(strings.identityGroupTitle())
            .id("edit-world-identity-card")
            .subtitle(strings.identityGroupSubtitle())
            .row(nameRow, resetIconRow);

        // --- 4. Card Group 2: Backups & Files ---
        BevelButton backupBtn = Ui.button(strings.backupAction())
            .id("edit-world-backup")
            .leadingIcon(IconId.BACKUP)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .onClick(state::invokeBackup);

        SettingRow backupRow = Ui.settingRow(strings.backupTitle(), strings.backupDescription())
            .id("edit-world-backup-row")
            .icon(IconId.BACKUP)
            .control(backupBtn);

        BevelButton openFolderBtn = Ui.button(strings.openFolderAction())
            .id("edit-world-open-folder")
            .leadingIcon(IconId.FOLDER_OPEN)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .onClick(state::invokeOpenWorldFolder);

        SettingRow openFolderRow = Ui.settingRow(strings.openFolderTitle(), strings.openFolderDescription())
            .id("edit-world-open-folder-row")
            .icon(IconId.FOLDER_OPEN)
            .control(openFolderBtn);

        BevelButton openBackupsBtn = Ui.button(strings.openBackupsFolderAction())
            .id("edit-world-open-backups")
            .leadingIcon(IconId.OPEN_EXTERNAL)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .onClick(state::invokeOpenBackupsFolder);

        SettingRow openBackupsRow = Ui.settingRow(strings.openBackupsFolderTitle(), strings.openBackupsFolderDescription())
            .id("edit-world-open-backups-row")
            .icon(IconId.FOLDER)
            .control(openBackupsBtn);

        SettingGroupCard storageCard = Ui.settingGroup(strings.storageGroupTitle())
            .id("edit-world-storage-card")
            .subtitle(strings.storageGroupSubtitle())
            .row(backupRow, openFolderRow, openBackupsRow);

        // --- 5. Card Group 3: Maintenance & Optimization ---
        BevelButton optimizeBtn = Ui.button(strings.optimizeAction())
            .id("edit-world-optimize")
            .leadingIcon(IconId.WRENCH)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .onClick(() -> openOptimizeConfirmModal(root, state));

        SettingRow optimizeRow = Ui.settingRow(strings.optimizeTitle(), strings.optimizeDescription())
            .id("edit-world-optimize-row")
            .icon(IconId.WRENCH)
            .control(optimizeBtn);

        SettingGroupCard maintenanceCard = Ui.settingGroup(strings.maintenanceGroupTitle())
            .id("edit-world-maintenance-card")
            .subtitle(strings.maintenanceGroupSubtitle())
            .row(optimizeRow);

        // --- 6. Scrollable Content Column ---
        Box contentColumn = Ui.column()
            .id("edit-world-content")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .gap(10f)
            .children(statusBar, identityCard, storageCard, maintenanceCard);

        Box scrollWrapper = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 4f, horizPad, 8f)
            .children(contentColumn);

        ScrollArea scrollArea = Ui.scrollArea()
            .id("edit-world-scroll")
            .grow(1f)
            .widthPercent(1f)
            .minHeight(0f)
            .children(scrollWrapper);

        // --- 7. Floating Frosted Bottom Action Strip ---
        Label footerStatus = Ui.label(strings.statusClean())
            .id("edit-world-footer-status")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12.5f)
            .muted()
            .shrink(1f)
            .minWidth(0f);

        BevelButton cancelButton = Ui.button(strings.cancelLabel())
            .id("edit-world-cancel")
            .height(38f)
            .horizontalPadding(18f)
            .onClick(state::invokeBack);

        EditorialButton doneButton = Ui.editorialButton(strings.doneLabel())
            .id("edit-world-done")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.CHECK)
            .fontSize(13.5f)
            .iconSize(15.5f)
            .height(38f)
            .minWidth(compact ? 124f : 148f)
            .shrink(0f)
            .onClick(state::invokeSaveAndBack);

        FrostedActionBar footerBar = new FrostedActionBar()
            .id("edit-world-footer")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .padding(20f, 12f, 18f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(footerStatus, Ui.spacer(), cancelButton, doneButton);

        Box footerSlot = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 6f, horizPad, compact ? 14f : 16f)
            .children(footerBar);

        // --- 8. Reactive Sync ---
        Runnable syncAll = () -> {
            if (syncing[0]) {
                return;
            }
            syncing[0] = true;
            try {
                boolean isBusy = state.busy().get();
                String draft = state.draftWorldName().get();
                if (!nameInput.text().equals(draft)) {
                    nameInput.text(draft);
                }
                boolean validName = state.isDraftNameValid();
                nameInput.enabled(!isBusy).errorMessage(validName ? null : strings.worldNameEmptyError());
                saveNameBtn.enabled(state.canSaveName());

                boolean hasIcon = state.hasIcon().get();
                resetIconBtn.enabled(!isBusy && hasIcon);
                resetIconRow.description(hasIcon ? strings.resetIconDescription() : strings.resetIconMissingDescription());

                backupBtn.enabled(!isBusy);
                optimizeBtn.enabled(!isBusy);
                cancelButton.enabled(!isBusy);

                boolean dirtyName = state.hasUnsavedNameChange();
                doneButton
                    .label(dirtyName ? strings.saveAndCloseLabel() : strings.doneLabel())
                    .enabled(!isBusy && (!dirtyName || validName));

                if (!validName) {
                    footerStatus.text(strings.worldNameEmptyError()).color(t -> t.semantics().critical());
                } else if (dirtyName) {
                    footerStatus.text(strings.statusUnsavedName()).color(UiTheme::primary);
                } else {
                    footerStatus.text(strings.statusClean()).muted();
                }

                EditWorldState.StatusTone tone = state.bannerTone().get();
                if (tone == EditWorldState.StatusTone.NONE) {
                    statusBar.visible(false);
                } else {
                    InfoBar.Tone barTone = switch (tone) {
                        case SUCCESS -> InfoBar.Tone.SUCCESS;
                        case WARNING -> InfoBar.Tone.WARNING;
                        case CRITICAL -> InfoBar.Tone.CRITICAL;
                        default -> InfoBar.Tone.INFO;
                    };
                    statusBar
                        .tone(barTone)
                        .title(state.bannerTitle().get())
                        .message(state.bannerMessage().get());
                    if (state.bannerOffersBackupsFolder().get()) {
                        statusBar.action(strings.openBackupsFolderAction(), state::invokeOpenBackupsFolder);
                    } else {
                        statusBar.action(null, null);
                    }
                    statusBar.visible(true);
                }
            } finally {
                syncing[0] = false;
            }
        };
        state.setViewSyncCallback(syncAll);
        syncAll.run();

        Box layout = Ui.column()
            .id("edit-world-layout")
            .fillSize()
            .children(headerBar, scrollArea, footerSlot);

        if (floatingBackAnchor != null) {
            return root.children(backdrop, layout, floatingBackAnchor);
        }
        return root.children(backdrop, layout);
    }

    public static void playEntrance(
        Box root,
        MotionController motion,
        boolean instant,
        boolean preserveBackdropCurtain
    ) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("edit-world-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("edit-world-header"),
            root.findById("edit-world-back-anchor"),
            root.findById("edit-world-scroll"),
            snap
        );
        UiNode<?> footer = root.findById("edit-world-footer");
        if (footer != null) {
            if (snap) {
                footer.visual().offsetX(0f).offsetY(0f).opacity(1f);
            } else {
                motion.animateEntrance(footer, 0f, 10f, 0.28f, 0.08f);
            }
        }
    }

    public static void openOptimizeConfirmModal(Box root, EditWorldState state) {
        UiRoot uiRoot = root.root();
        if (uiRoot == null || state.busy().get()) {
            return;
        }
        EditWorldStrings strings = state.strings();
        boolean[] eraseCache = {false};

        Checkbox eraseCacheCheckbox = Ui.checkbox(strings.optimizeEraseCacheLabel(), false)
            .id("edit-world-erase-cache")
            .onChange(checked -> eraseCache[0] = checked);

        Box body = Ui.column()
            .widthPercent(1f)
            .gap(12f)
            .children(
                new WrappedCopyNode(strings.optimizeModalDescription(), 13f).widthPercent(1f),
                eraseCacheCheckbox
            );

        ModalDialog modal = Ui.modalDialog(strings.optimizeModalTitle())
            .id(OPTIMIZE_MODAL_ID)
            .icon(IconId.WRENCH)
            .subtitle(state.savedWorldName().get())
            .minWidth(456f)
            .body(body)
            .primaryAction(strings.optimizeBackupAndProceedLabel(), () -> state.invokeOptimize(true, eraseCache[0]))
            .secondaryAction(strings.optimizeSkipBackupLabel(), () -> state.invokeOptimize(false, eraseCache[0]))
            .secondaryAction(strings.cancelLabel(), null);

        modal.openOn(uiRoot, OPTIMIZE_MODAL_ID, true, null);
    }

    private static final class FrostedActionBar extends UiNode<FrostedActionBar> {
        private FrostedActionBar() {
            row();
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            UiTheme theme = ctx.theme();
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            float radius = theme.isHighContrast() ? 0f : theme.cornerRadius();
            if (theme.isHighContrast()) {
                canvas.surface(r, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
                return;
            }
            if (theme.acrylicBlurRadius() > 0f) {
                canvas.shadow(r, radius, 14f, 0f, 0f, 5f, ColorUtil.withAlpha(theme.shadow(), 0.45f), false, false);
                int glassTint = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.84f : 0.78f);
                canvas.acrylic(r, radius, glassTint, theme.acrylicBlurRadius());
                int border = ColorUtil.withAlpha(theme.edge(), 0.78f);
                canvas.surface(r, radius, 0, 0, 1f, border, BevelStyle.FLAT, 0, 0, 0);
            } else {
                int bg = ColorUtil.withAlpha(theme.surface(), 0.90f);
                int border = ColorUtil.withAlpha(theme.edge(), 0.78f);
                canvas.surface(r, radius, bg, bg, 1f, border, BevelStyle.FLAT, 0, 0, 0);
            }
            if (r.width() > 2f && r.height() > 2f) {
                int topSpecular = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.72f : 0.34f);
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

    private static final class WrappedCopyNode extends UiNode<WrappedCopyNode> {
        private final String text;
        private final float fontSize;

        private WrappedCopyNode(String text, float fontSize) {
            this.text = text != null ? text : "";
            this.fontSize = fontSize;
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public Size2f measureIntrinsic(Size2f known, LayoutConstraint constraint, TextMeasurer measurer) {
            float maxW = known.hasWidth()
                ? known.width()
                : (constraint.definiteWidth() ? Math.max(120f, constraint.availableWidth()) : 420f);
            List<String> lines = wrapLines(text, maxW, measurer, FontRole.UI_REGULAR, fontSize);
            float lineH = measurer.lineHeight(FontRole.UI_REGULAR, fontSize) + 3f;
            float h = known.hasHeight() ? known.height() : Math.max(lineH, lines.size() * lineH);
            return new Size2f(maxW, h);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            if (text.isEmpty() || bounds().isEmpty()) {
                return;
            }
            List<String> lines = wrapLines(text, Math.max(40f, bounds().width()), ctx.textMeasurer(), FontRole.UI_REGULAR, fontSize);
            float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_REGULAR, fontSize) + 3f;
            float y = bounds().y();
            int color = ctx.theme().ink();
            for (String line : lines) {
                canvas.text(
                    line,
                    bounds().x(),
                    y,
                    bounds().width(),
                    FontRole.UI_REGULAR,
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
            StringBuilder line = new StringBuilder();
            int i = 0;
            int n = paragraph.length();
            while (i < n) {
                int nextSpace = paragraph.indexOf(' ', i);
                String token = nextSpace < 0 ? paragraph.substring(i) : paragraph.substring(i, nextSpace + 1);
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
                if (nextSpace < 0) {
                    break;
                }
                i = nextSpace + 1;
            }
            if (line.length() > 0) {
                out.add(line.toString().stripTrailing());
            }
        }
    }
}
