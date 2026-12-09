package io.github.richasy.rodel.ui.screens.settings;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.common.WrappedParagraphNode;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pure-Java declarative workbench replacing vanilla {@code TelemetryInfoScreen}.
 */
public final class TelemetryInfoView {
    public static final float CONTENT_MAX_WIDTH = 860f;

    private TelemetryInfoView() {}

    public static Box compose(TelemetryInfoState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float horizPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        boolean splitHeader = EditorialHeader.supportsSplitCenteredHeader(
            logicalWidth,
            logicalHeight,
            CONTENT_MAX_WIDTH
        );
        TelemetryInfoState.Strings strings = state.strings();
        boolean[] syncing = {false};

        Box root = Ui.box()
            .id("telemetry-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("telemetry-backdrop");

        Box headerBar;
        @Nullable Box floatingBackAnchor;
        if (splitHeader) {
            headerBar = EditorialHeader.createSplitCenteredHeaderSlot(
                "telemetry-header",
                strings.eyebrow(),
                "telemetry-eyebrow",
                strings.title(),
                "telemetry-title",
                null,
                CONTENT_MAX_WIDTH,
                logicalWidth,
                logicalHeight,
                10f
            );
            floatingBackAnchor = EditorialHeader.createFloatingBackAnchor(
                "telemetry-back-anchor",
                "telemetry-back",
                strings.backLabel(),
                logicalWidth,
                logicalHeight,
                state::invokeClose
            );
        } else {
            headerBar = EditorialHeader.builder(strings.title())
                .id("telemetry-header")
                .eyebrow(strings.eyebrow())
                .eyebrowId("telemetry-eyebrow")
                .titleId("telemetry-title")
                .viewport(logicalWidth, logicalHeight)
                .backButton("telemetry-back", strings.backLabel(), state::invokeClose)
                .build();
            floatingBackAnchor = null;
        }

        // --- 1. Preferences Card ---
        SettingGroupCard prefsCard = Ui.settingGroup(strings.prefsTitle())
            .id("telemetry-prefs-group")
            .subtitle(strings.prefsSubtitle());

        if (!strings.description().isBlank()) {
            Box descWrap = Ui.column()
                .id("telemetry-description-wrap")
                .widthPercent(1f)
                .shrink(0f)
                .padding(18f, 12f, 18f, 12f)
                .children(new WrappedParagraphNode(strings.description(), 12.5f, FontRole.UI_REGULAR, UiTheme::muted));
            prefsCard.row(descWrap);
        }

        ToggleSwitch optInToggle = Ui.toggle(Boolean.TRUE.equals(state.optInExtra().get()))
            .id("telemetry-opt-in-toggle")
            .enabled(state.extraTelemetryAvailable())
            .onChange(val -> {
                if (!syncing[0]) {
                    state.toggleOptInExtra(val);
                }
            });

        SettingRow optInRow = Ui.settingRow(
            strings.optInLabel(),
            state.extraTelemetryAvailable() ? null : strings.unavailableNote()
        )
            .id("telemetry-opt-in-row")
            .icon(IconId.SHIELD)
            .control(optInToggle);
        prefsCard.row(optInRow);

        // Inline quick actions directly inside Preferences card (immediately accessible above the fold)
        BevelButton openDataBtn = Ui.button(strings.openDataFolderLabel())
            .id("telemetry-open-data")
            .leadingIcon(IconId.FOLDER_OPEN)
            .flat(true)
            .frosted(true)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .shrink(0f)
            .onClick(state::invokeOpenDataFolder);

        BevelButton privacyBtn = Ui.button(strings.privacyStatementLabel())
            .id("telemetry-privacy")
            .leadingIcon(IconId.OPEN_EXTERNAL)
            .flat(true)
            .frosted(true)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .shrink(0f)
            .onClick(state::invokeOpenPrivacyStatement);

        BevelButton feedbackBtn = Ui.button(strings.giveFeedbackLabel())
            .id("telemetry-feedback")
            .leadingIcon(IconId.CHAT)
            .flat(true)
            .frosted(true)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .shrink(0f)
            .onClick(state::invokeGiveFeedback);

        Box quickActionsRow = Ui.row()
            .id("telemetry-quick-actions")
            .widthPercent(1f)
            .shrink(0f)
            .padding(18f, 12f, 18f, 12f)
            .alignItems(FlexAlign.CENTER)
            .gap(8f)
            .children(openDataBtn, privacyBtn, feedbackBtn);
        prefsCard.row(quickActionsRow);

        // --- 2. Collected Events Card ---
        SettingGroupCard eventsCard = Ui.settingGroup(strings.eventsTitle())
            .id("telemetry-events-group")
            .subtitle(strings.eventsSubtitle());

        Map<TelemetryInfoState.EventEntry, Badge> optionalBadges = new LinkedHashMap<>();
        for (TelemetryInfoState.EventEntry event : state.events()) {
            boolean active = !event.optional() || Boolean.TRUE.equals(state.optInExtra().get());
            Badge statusBadge = Ui.badge(
                resolveEventBadgeText(event, active, strings),
                resolveEventBadgeTone(event, active)
            )
                .id("telemetry-event-badge-" + sanitizeId(event.id()))
                .shrink(0f);
            if (event.optional()) {
                optionalBadges.put(event, statusBadge);
            }

            Label titleLbl = Ui.label(event.title())
                .fontRole(FontRole.UI_SEMIBOLD)
                .fontSize(13.5f)
                .grow(1f)
                .minWidth(0f);

            Box topLine = Ui.row()
                .widthPercent(1f)
                .alignItems(FlexAlign.CENTER)
                .gap(10f)
                .children(titleLbl, statusBadge);

            Box eventRow = Ui.column()
                .id("telemetry-event-" + sanitizeId(event.id()))
                .widthPercent(1f)
                .shrink(0f)
                .padding(18f, 12f, 18f, 12f)
                .gap(5f)
                .children(topLine);

            if (!event.description().isBlank()) {
                eventRow.add(
                    new WrappedParagraphNode(event.description(), 12f, FontRole.UI_REGULAR, UiTheme::muted)
                );
            }
            if (!event.properties().isEmpty()) {
                String propLine = strings.propertiesPrefix() + String.join(", ", event.properties());
                eventRow.add(
                    new WrappedParagraphNode(propLine, 11.5f, FontRole.UI_REGULAR, UiTheme::quiet)
                );
            }
            eventsCard.row(eventRow);
        }

        Box contentColumn = Ui.column()
            .id("telemetry-content-column")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .gap(16f)
            .children(prefsCard, eventsCard);

        Box scrollContent = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 4f, horizPad, EditorialHeader.pageBottomInset(compact, ultraNarrow))
            .children(contentColumn);

        ScrollArea scrollArea = Ui.scrollArea()
            .id("telemetry-scroll")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .children(scrollContent);

        Box mainStage = Ui.column()
            .id("telemetry-stage")
            .fillSize()
            .children(headerBar, scrollArea);

        state.setViewSyncHook(() -> {
            syncing[0] = true;
            try {
                boolean on = Boolean.TRUE.equals(state.optInExtra().get());
                optInToggle.checked(on);
                optionalBadges.forEach((entry, badge) -> {
                    badge.text(resolveEventBadgeText(entry, on, strings));
                    badge.tone(resolveEventBadgeTone(entry, on));
                });
            } finally {
                syncing[0] = false;
            }
        });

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
        ScreenMotion.playBackdropCurtain(root.findById("telemetry-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("telemetry-header"),
            root.findById("telemetry-content-column"),
            null,
            snap
        );
    }

    private static String resolveEventBadgeText(
        TelemetryInfoState.EventEntry event,
        boolean optInActive,
        TelemetryInfoState.Strings strings
    ) {
        if (!event.optional()) {
            return strings.badgeRequired();
        }
        return optInActive ? strings.badgeOptionalOn() : strings.badgeOptionalOff();
    }

    private static Badge.Tone resolveEventBadgeTone(TelemetryInfoState.EventEntry event, boolean optInActive) {
        if (!event.optional()) {
            return Badge.Tone.INFO;
        }
        return optInActive ? Badge.Tone.SUCCESS : Badge.Tone.NEUTRAL;
    }

    private static String sanitizeId(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            sb.append(Character.isLetterOrDigit(c) ? Character.toLowerCase(c) : '-');
        }
        return sb.toString();
    }
}
