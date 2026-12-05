package io.github.richasy.rodel.ui.screens.pause;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import org.jspecify.annotations.Nullable;

/**
 * Split-centered Living Game UI Restrictions Inspector replacing vanilla {@code RestrictionsScreen}.
 * Aligns seamlessly with {@link WorldOptionsView} ({@code CONTENT_MAX_WIDTH = 860px}), replacing
 * raw centered red/green text walls with structured floating restriction cards and semantic
 * permission badges.
 */
public final class RestrictionsView {
    private static final float CONTENT_MAX_WIDTH = 860f;

    private RestrictionsView() {}

    public static Box compose(RestrictionsState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float horizPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        boolean splitHeader = EditorialHeader.supportsSplitCenteredHeader(
            logicalWidth,
            logicalHeight,
            CONTENT_MAX_WIDTH
        );
        RestrictionsStrings strings = state.strings();

        Box root = Ui.box()
            .id("restrictions-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("restrictions-backdrop");

        // --- 1. Header ---
        String summaryText = state.hasAnyRestrictions()
            ? strings.formatRestricted(state.restrictions().size())
            : strings.formatAllClear(state.allowedPermissionCount(), state.permissions().size());
        Badge headerStatusBadge = Ui.badge(
            summaryText,
            state.hasAnyRestrictions() ? Badge.Tone.WARNING : Badge.Tone.SUCCESS
        )
            .id("restrictions-status-badge")
            .shrink(0f);

        Box headerBar;
        @Nullable Box floatingBackAnchor;
        if (splitHeader) {
            headerBar = EditorialHeader.createSplitCenteredHeaderSlot(
                "restrictions-header",
                strings.eyebrow(),
                "restrictions-eyebrow",
                strings.title(),
                "restrictions-title",
                headerStatusBadge,
                CONTENT_MAX_WIDTH,
                logicalWidth,
                logicalHeight,
                10f
            );
            floatingBackAnchor = EditorialHeader.createFloatingBackAnchor(
                "restrictions-back-anchor",
                "restrictions-back",
                strings.backLabel(),
                logicalWidth,
                logicalHeight,
                state::invokeClose
            );
        } else {
            headerBar = EditorialHeader.builder(strings.title())
                .id("restrictions-header")
                .eyebrow(strings.eyebrow())
                .eyebrowId("restrictions-eyebrow")
                .titleId("restrictions-title")
                .badge(headerStatusBadge)
                .viewport(logicalWidth, logicalHeight)
                .backButton("restrictions-back", strings.backLabel(), state::invokeClose)
                .build();
            floatingBackAnchor = null;
        }

        // --- 2. Content Sections ---
        Box centeredColumn = Ui.column()
            .id("restrictions-content-column")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .gap(16f);

        if (state.hasAnyRestrictions()) {
            SettingGroupCard activeGroup = Ui.settingGroup(strings.activeSectionTitle())
                .subtitle(strings.activeSectionSubtitle())
                .id("restrictions-active-group");
            for (RestrictionsState.RestrictionEntry entry : state.restrictions()) {
                SettingRow row = Ui.settingRow(entry.description())
                    .id("restriction-row-" + entry.id())
                    .icon(IconId.WARNING);
                if (entry.hasAction()) {
                    String actionLabel = entry.actionLabel();
                    Runnable action = entry.onAction();
                    BevelButton actionBtn = Ui.button(actionLabel != null ? actionLabel : "")
                        .id("restriction-action-" + entry.id())
                        .flat(true)
                        .height(32f)
                        .fontSize(12.5f)
                        .horizontalPadding(12f)
                        .shrink(0f)
                        .onClick(action);
                    row.control(actionBtn);
                }
                activeGroup.row(row);
            }
            centeredColumn.add(activeGroup);
        } else {
            centeredColumn.add(
                Ui.infoBar(InfoBar.Tone.SUCCESS, strings.clearTitle(), strings.clearDesc())
                    .id("restrictions-clear-bar")
                    .closable(false)
            );
        }

        SettingGroupCard permsGroup = Ui.settingGroup(strings.permissionsSectionTitle())
            .subtitle(strings.permissionsSectionSubtitle())
            .id("restrictions-permissions-group");
        for (RestrictionsState.PermissionEntry perm : state.permissions()) {
            Badge statusBadge = Ui.badge(
                perm.allowed() ? strings.allowedBadge() : strings.deniedBadge(),
                perm.allowed() ? Badge.Tone.SUCCESS : Badge.Tone.CRITICAL
            )
                .id("restriction-perm-badge-" + perm.id())
                .icon(perm.allowed() ? IconId.CHECK : IconId.DISMISS_CIRCLE)
                .shrink(0f);

            SettingRow row = Ui.settingRow(perm.label())
                .id("restriction-perm-row-" + perm.id())
                .control(statusBadge);
            permsGroup.row(row);
        }
        centeredColumn.add(permsGroup);

        Box scrollContent = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 4f, horizPad, EditorialHeader.pageBottomInset(compact, ultraNarrow))
            .children(centeredColumn);

        ScrollArea scrollArea = Ui.scrollArea()
            .id("restrictions-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(scrollContent);

        Box mainStage = Ui.column()
            .id("restrictions-stage")
            .fillSize()
            .children(headerBar, scrollArea);

        if (floatingBackAnchor != null) {
            return root.children(backdrop, mainStage, floatingBackAnchor);
        }
        return root.children(backdrop, mainStage);
    }

    public static void playEntrance(
        Box root,
        MotionController motion,
        boolean instant,
        boolean preserveBackdropCurtain
    ) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("restrictions-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("restrictions-header"),
            root.findById("restrictions-content-column"),
            null,
            snap
        );
    }
}
