package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.system.ConfirmDialogView;

import java.util.List;
import java.util.Locale;

/**
 * Centered frosted architectural activity summary for standalone {@code RealmsNotificationsScreen}.
 */
public final class RealmsNotificationsView {
    private RealmsNotificationsView() {}

    public static Box compose(RealmsNotificationsState state, float logicalWidth, float logicalHeight) {
        boolean compact = logicalWidth < 640f;
        float maxPanelW = compact ? Math.max(300f, logicalWidth - 32f) : 520f;

        Box root = Ui.box()
            .id("realms-notifications-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("realms-notifications-backdrop");

        Box scrimStage = Ui.column()
            .id("realms-notifications-stage")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .padding(compact ? 16f : 24f)
            .background(t -> t.isHighContrast()
                ? t.surface()
                : ColorUtil.withAlpha(t.semantics().overlayScrim(), t.isLight() ? 0.50f : 0.62f));

        Box header = Ui.row()
            .widthPercent(1f)
            .minHeight(60f)
            .shrink(0f)
            .padding(20f, 12f, 20f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(
                new ConfirmDialogView.FramedIconNode(IconId.CROWN, false),
                Ui.column()
                    .grow(1f)
                    .minWidth(0f)
                    .gap(2f)
                    .children(
                        Ui.label(state.eyebrow().toUpperCase(Locale.ROOT))
                            .fontRole(FontRole.UI_SEMIBOLD)
                            .fontSize(10.5f)
                            .color(UiTheme::muted)
                            .widthPercent(1f),
                        Ui.label(state.title())
                            .id("realms-notifications-title")
                            .fontRole(FontRole.UI_BOLD)
                            .fontSize(17.5f)
                            .widthPercent(1f)
                    )
            );

        Box rowsContainer = Ui.column()
            .id("realms-notifications-rows")
            .widthPercent(1f)
            .shrink(0f)
            .padding(16f, 12f, 16f, 14f)
            .gap(8f);

        Runnable sync = () -> {
            rowsContainer.clearChildren();
            int invites = state.pendingInvites().get();
            boolean news = state.unreadNews().get();
            boolean unseen = state.unseenNotifications().get();
            boolean trial = state.trialAvailable().get();

            rowsContainer.add(
                statusRow(IconId.PEOPLE, state.invitesLabel(), invites > 0 ? String.valueOf(invites) : "0", invites > 0 ? Badge.Tone.ACCENT : Badge.Tone.NEUTRAL)
            );
            rowsContainer.add(
                statusRow(IconId.BOOK_OPEN, state.newsLabel(), news ? "!" : "0", news ? Badge.Tone.INFO : Badge.Tone.NEUTRAL)
            );
            rowsContainer.add(
                statusRow(IconId.INFO, state.unseenLabel(), unseen ? "!" : "0", unseen ? Badge.Tone.WARNING : Badge.Tone.NEUTRAL)
            );
            rowsContainer.add(
                statusRow(IconId.SPARKLE, state.trialLabel(), trial ? "✓" : "-", trial ? Badge.Tone.SUCCESS : Badge.Tone.NEUTRAL)
            );
            if (invites == 0 && !news && !unseen && !trial) {
                rowsContainer.add(
                    Ui.label(state.allCaughtUpLabel())
                        .fontRole(FontRole.UI_REGULAR)
                        .fontSize(12.5f)
                        .muted()
                        .padding(12f, 6f, 12f, 2f)
                );
            }
        };
        state.setViewSyncCallback(sync);
        sync.run();

        BevelButton backBtn = Ui.button(state.backLabel())
            .id("realms-notifications-back")
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .onClick(state::back);

        EditorialButton openBtn = Ui.editorialButton(state.openRealmsLabel())
            .id("realms-notifications-open")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.CROWN)
            .grow(1f)
            .minWidth(0f)
            .height(38f)
            .fontSize(13.5f)
            .onClick(state::openRealms);

        ConfirmDialogView.FrostedDialogCard panel = new ConfirmDialogView.FrostedDialogCard()
            .id("realms-notifications-panel")
            .width(maxPanelW)
            .children(
                header,
                DialogChrome.hairline(),
                rowsContainer,
                DialogChrome.hairline(),
                DialogChrome.dialogFooter("realms-notifications-footer", List.of(openBtn, backBtn))
            );

        scrimStage.children(panel);
        return root.children(backdrop, scrimStage);
    }

    private static SettingRow statusRow(IconId icon, String label, String badgeText, Badge.Tone tone) {
        return Ui.settingRow(label)
            .icon(icon)
            .control(Ui.badge(badgeText, tone));
    }

    public static void registerShortcuts(UiRoot root, RealmsNotificationsState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::back);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("realms-notifications-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, null, null, root.findById("realms-notifications-panel"), snap);
    }
}
