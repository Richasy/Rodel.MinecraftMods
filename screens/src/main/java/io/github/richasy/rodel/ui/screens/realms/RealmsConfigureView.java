package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.Slider;
import io.github.richasy.rodel.ui.core.widget.TabStrip;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.DialogChrome;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;
import io.github.richasy.rodel.ui.screens.social.PlayerAvatarNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Unified 4-tab frosted workbench for {@code RealmsConfigureWorldScreen}.
 */
public final class RealmsConfigureView {
    private static final float CONTENT_MAX_WIDTH = 960f;

    private RealmsConfigureView() {}

    public static Box compose(RealmsConfigureState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float sideInset = EditorialHeader.pageSideInset(compact, ultraNarrow);
        float bottomInset = EditorialHeader.pageBottomInset(compact, ultraNarrow);
        float contentWidth = Math.min(CONTENT_MAX_WIDTH, Math.max(320f, logicalWidth - sideInset * 2f));
        RealmsConfigureState.Strings s = state.strings();

        Box root = Ui.box()
            .id("realms-configure-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("realms-configure-backdrop");

        Box header = EditorialHeader.builder(s.title())
            .id("realms-configure-header")
            .eyebrow(s.eyebrow())
            .viewport(logicalWidth, logicalHeight)
            .backButton("realms-configure-back", s.backTooltip(), state::back)
            .rightContent(
                Ui.editorialButton(s.backupsLabel())
                    .id("realms-configure-backups-btn")
                    .variant(Variant.MATTE_OUTLINE)
                    .icon(IconId.BACKUP)
                    .height(36f)
                    .fontSize(12.5f)
                    .onClick(state::openBackups)
            )
            .build();

        List<TabStrip.Tab<RealmsModels.ConfigureTab>> tabs = List.of(
            TabStrip.Tab.of(RealmsModels.ConfigureTab.WORLDS, s.tabWorlds(), IconId.WORLD),
            TabStrip.Tab.of(RealmsModels.ConfigureTab.PLAYERS, s.tabPlayers(), IconId.PEOPLE),
            TabStrip.Tab.of(RealmsModels.ConfigureTab.SETTINGS, s.tabSettings(), IconId.SLIDERS),
            TabStrip.Tab.of(RealmsModels.ConfigureTab.SUBSCRIPTION, s.tabSubscription(), IconId.CROWN)
        );
        TabStrip<RealmsModels.ConfigureTab> tabStrip = Ui.tabStrip(tabs, state.activeTab().get())
            .id("realms-configure-tabs")
            .flushStart(true)
            .onSelect(state::selectTab);

        Box tabBarRow = Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 8f, 20f, 0f)
            .children(tabStrip);

        Box tabBody = Ui.column()
            .id("realms-configure-body")
            .widthPercent(1f)
            .shrink(0f)
            .padding(20f, 18f, 20f, 20f)
            .gap(14f);

        ScrollArea scroll = Ui.scrollArea()
            .id("realms-configure-scroll")
            .grow(1f)
            .widthPercent(1f)
            .minHeight(0f)
            .children(tabBody);

        FrostedOrnamentSlab panel = RealmsChrome.crownSlab(ContainerOrnamentPayload.ROLE_SUPPORT)
            .id("realms-configure-panel")
            .width(contentWidth)
            .grow(1f)
            .minHeight(0f)
            .children(tabBarRow, DialogChrome.hairline(), scroll);

        Runnable sync = () -> {
            tabBody.clearChildren();
            RealmsModels.ConfigureTab tab = state.activeTab().get();
            tabStrip.select(tab);
            switch (tab) {
                case WORLDS -> buildWorldsTab(tabBody, state, compact);
                case PLAYERS -> buildPlayersTab(tabBody, state);
                case SETTINGS -> buildSettingsTab(tabBody, state);
                case SUBSCRIPTION -> buildSubscriptionTab(tabBody, state);
            }
        };
        state.setViewSyncCallback(sync);
        sync.run();

        Box shell = Ui.column()
            .fillSize()
            .children(
                header,
                Ui.column()
                    .grow(1f)
                    .widthPercent(1f)
                    .minHeight(0f)
                    .padding(sideInset, 4f, sideInset, bottomInset)
                    .alignItems(FlexAlign.CENTER)
                    .children(panel)
            );

        return root.children(backdrop, shell);
    }

    private static void buildWorldsTab(Box body, RealmsConfigureState state, boolean compact) {
        RealmsConfigureState.Strings s = state.strings();
        List<RealmsChrome.SelectableRowCard> cards = new ArrayList<>();
        for (RealmsModels.SlotSummary slot : state.slots().get()) {
            Box badgeRow = Ui.row()
                .gap(6f)
                .alignItems(FlexAlign.CENTER);
            if (slot.active()) {
                badgeRow.add(Ui.badge(s.activeBadge(), Badge.Tone.SUCCESS));
            }
            if (slot.hardcore()) {
                badgeRow.add(Ui.badge("HC", Badge.Tone.CRITICAL));
            }
            if (!slot.version().isBlank()) {
                badgeRow.add(Ui.badge(slot.version(), Badge.Tone.NEUTRAL));
            }

            String meta = slot.empty()
                ? s.emptySlotLabel()
                : slot.gameModeLabel() + (slot.difficultyLabel().isBlank() ? "" : " · " + slot.difficultyLabel());

            Box actions = Ui.row()
                .widthPercent(1f)
                .gap(8f)
                .alignItems(FlexAlign.CENTER);
            if (slot.minigame()) {
                actions.add(
                    Ui.editorialButton(s.switchMinigameLabel())
                        .id("realms-slot-minigame")
                        .variant(slot.active() ? Variant.PRIMARY_SOLID : Variant.MATTE_OUTLINE)
                        .icon(IconId.GAMEPAD)
                        .grow(1f)
                        .height(34f)
                        .fontSize(12f)
                        .onClick(state::switchMinigame)
                );
            } else {
                if (!slot.active()) {
                    actions.add(
                        Ui.editorialButton(s.activateSlotLabel())
                            .id("realms-slot-activate-" + slot.slotId())
                            .variant(Variant.PRIMARY_SOLID)
                            .icon(IconId.PLAY)
                            .grow(1f)
                            .height(34f)
                            .fontSize(12f)
                            .onClick(() -> state.activateSlot(slot.slotId()))
                    );
                }
                actions.add(
                    Ui.button(s.slotOptionsLabel())
                        .id("realms-slot-options-" + slot.slotId())
                        .leadingIcon(IconId.SLIDERS)
                        .grow(1f)
                        .height(34f)
                        .fontSize(12f)
                        .onClick(() -> state.openSlotOptions(slot.slotId()))
                );
                actions.add(
                    Ui.button(s.resetSlotLabel())
                        .id("realms-slot-reset-" + slot.slotId())
                        .leadingIcon(IconId.RESET)
                        .height(34f)
                        .fontSize(12f)
                        .horizontalPadding(10f)
                        .onClick(() -> state.resetSlot(slot.slotId()))
                );
            }

            RealmsChrome.SelectableRowCard card = new RealmsChrome.SelectableRowCard()
                .id("realms-slot-card-" + slot.slotId())
                .selected(slot.active())
                .column()
                .padding(14f, 12f, 14f, 12f)
                .gap(10f)
                .children(
                    Ui.row()
                        .widthPercent(1f)
                        .gap(8f)
                        .alignItems(FlexAlign.CENTER)
                        .justifyContent(Justify.SPACE_BETWEEN)
                        .children(
                            Ui.label(slot.name())
                                .fontRole(FontRole.UI_BOLD)
                                .fontSize(14.5f)
                                .grow(1f)
                                .minWidth(0f),
                            badgeRow
                        ),
                    Ui.label(meta)
                        .fontRole(FontRole.UI_REGULAR)
                        .fontSize(12f)
                        .muted()
                        .widthPercent(1f),
                    actions
                );
            cards.add(card);
        }
        body.add(RealmsChrome.cardGrid("realms-slots-grid", compact ? 1 : 2, 12f, cards));
    }

    private static void buildPlayersTab(Box body, RealmsConfigureState state) {
        RealmsConfigureState.Strings s = state.strings();
        Box toolbar = Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .gap(10f)
            .alignItems(FlexAlign.CENTER)
            .children(
                Ui.searchBox(s.playerSearchPlaceholder())
                    .id("realms-players-search")
                    .text(state.playerSearch().get())
                    .frosted(true)
                    .grow(1f)
                    .minWidth(160f)
                    .height(36f)
                    .onChange(state::updatePlayerSearch),
                Ui.editorialButton(s.invitePlayerLabel())
                    .id("realms-players-invite")
                    .variant(Variant.PRIMARY_SOLID)
                    .icon(IconId.ADD)
                    .height(36f)
                    .fontSize(12.5f)
                    .onClick(state::invitePlayer),
                Ui.button(s.inviteCodesLabel())
                    .id("realms-players-codes")
                    .leadingIcon(IconId.LINK)
                    .height(36f)
                    .fontSize(12.5f)
                    .horizontalPadding(12f)
                    .onClick(state::openInviteCodes)
            );
        body.add(toolbar);

        List<RealmsModels.PlayerSummary> visible = state.filteredPlayers();
        if (visible.isEmpty()) {
            body.add(Ui.emptyState(IconId.PEOPLE, s.noPlayersLabel(), null).framed(false));
            return;
        }

        for (RealmsModels.PlayerSummary p : visible) {
            Box badges = Ui.row().gap(6f).alignItems(FlexAlign.CENTER);
            badges.add(Ui.badge(p.online() ? s.onlineBadge() : s.offlineBadge(), p.online() ? Badge.Tone.SUCCESS : Badge.Tone.NEUTRAL));
            if (p.operator()) {
                badges.add(Ui.badge(s.operatorBadge(), Badge.Tone.ACCENT));
            }

            DialogChrome.FlatInsetCard row = new DialogChrome.FlatInsetCard(false)
                .id("realms-player-" + p.uuid())
                .row()
                .widthPercent(1f)
                .shrink(0f)
                .padding(12f, 10f, 12f, 10f)
                .gap(10f)
                .alignItems(FlexAlign.CENTER)
                .children(
                    new PlayerAvatarNode(
                        p.name(),
                        32f,
                        p.online() ? PlayerAvatarNode.StatusDot.ONLINE : PlayerAvatarNode.StatusDot.OFFLINE
                    ),
                    Ui.label(p.name())
                        .fontRole(FontRole.UI_SEMIBOLD)
                        .fontSize(13.5f)
                        .grow(1f)
                        .minWidth(0f),
                    badges,
                    Ui.button(s.toggleOpLabel())
                        .id("realms-player-op-" + p.uuid())
                        .leadingIcon(IconId.SHIELD)
                        .height(32f)
                        .fontSize(12f)
                        .horizontalPadding(10f)
                        .onClick(() -> state.toggleOp(p.uuid())),
                    Ui.criticalButton(s.removePlayerLabel())
                        .id("realms-player-remove-" + p.uuid())
                        .leadingIcon(IconId.DELETE)
                        .height(32f)
                        .fontSize(12f)
                        .horizontalPadding(10f)
                        .onClick(() -> state.removePlayer(p.uuid()))
                );
            body.add(row);
        }
    }

    private static void buildSettingsTab(Box body, RealmsConfigureState state) {
        RealmsConfigureState.Strings s = state.strings();
        TextInput nameInput = Ui.textInput(state.realmName().get())
            .id("realms-settings-name")
            .frosted(true)
            .maxLength(32)
            .widthPercent(1f)
            .height(36f)
            .onChange(state::editRealmName);

        TextInput descInput = Ui.textInput(state.realmDescription().get())
            .id("realms-settings-desc")
            .frosted(true)
            .maxLength(32)
            .widthPercent(1f)
            .height(36f)
            .onChange(state::editRealmDescription);

        body.add(
            Ui.column().widthPercent(1f).shrink(0f).gap(6f).children(
                Ui.label(s.realmNameLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f),
                nameInput
            )
        );
        body.add(
            Ui.column().widthPercent(1f).shrink(0f).gap(6f).children(
                Ui.label(s.realmDescriptionLabel()).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f),
                descInput
            )
        );

        boolean open = state.realmOpen().get();
        SettingRow openRow = Ui.settingRow(s.realmStateLabel())
            .icon(open ? IconId.UNLOCK : IconId.LOCK)
            .control(
                Ui.button(open ? s.closeRealmLabel() : s.openRealmLabel())
                    .id("realms-settings-toggle-open")
                    .height(34f)
                    .horizontalPadding(14f)
                    .enabled(!state.realmExpired().get())
                    .onClick(state::toggleOpenClose)
            );

        SettingRow regionRow = Ui.settingRow(s.preferredRegionLabel(), state.regionSummary().get())
            .icon(IconId.GLOBE)
            .control(
                Ui.button(s.changeRegionLabel())
                    .id("realms-settings-region")
                    .height(34f)
                    .horizontalPadding(14f)
                    .onClick(state::openRegionSelection)
            );

        DialogChrome.FlatInsetCard card = new DialogChrome.FlatInsetCard(false)
            .widthPercent(1f)
            .column()
            .children(openRow, DialogChrome.hairline(), regionRow);

        if (state.tierDistanceConfigurable().get()) {
            Slider renderSlider = Ui.slider(state.renderDistance().get(), 4, 32)
                .id("realms-settings-render-dist")
                .step(1)
                .snapToStep(true)
                .width(220f)
                .valueFormatter(v -> Math.round(v) + " ch")
                .onChange(v -> state.editRenderDistance(Math.toIntExact(Math.round(v))));
            Slider simSlider = Ui.slider(state.simulationDistance().get(), 4, 32)
                .id("realms-settings-sim-dist")
                .step(1)
                .snapToStep(true)
                .width(220f)
                .valueFormatter(v -> Math.round(v) + " ch")
                .onChange(v -> state.editSimulationDistance(Math.toIntExact(Math.round(v))));
            card.add(DialogChrome.hairline());
            card.add(Ui.settingRow(s.renderDistanceLabel()).icon(IconId.EYE).control(renderSlider));
            card.add(DialogChrome.hairline());
            card.add(Ui.settingRow(s.simulationDistanceLabel()).icon(IconId.FLASH).control(simSlider));
        }
        body.add(card);

        Box saveRow = Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .children(
                Ui.badge(
                    state.settingsDirty().get() ? s.unsavedStatusLabel() : s.savedStatusLabel(),
                    state.settingsDirty().get() ? Badge.Tone.WARNING : Badge.Tone.SUCCESS
                ),
                Ui.editorialButton(s.saveChangesLabel())
                    .id("realms-settings-save")
                    .variant(Variant.PRIMARY_SOLID)
                    .icon(IconId.SAVE)
                    .height(36f)
                    .enabled(state.settingsDirty().get())
                    .onClick(state::saveSettings)
            );
        body.add(saveRow);
    }

    private static void buildSubscriptionTab(Box body, RealmsConfigureState state) {
        RealmsConfigureState.Strings s = state.strings();
        DialogChrome.FlatInsetCard infoCard = new DialogChrome.FlatInsetCard(false)
            .widthPercent(1f)
            .column()
            .children(
                RealmsChrome.keyValueRow(s.subscriptionStartLabel(), state.subscriptionStart().get()),
                DialogChrome.hairline(),
                RealmsChrome.keyValueRow(s.subscriptionDaysLeftLabel(), state.subscriptionDaysLeft().get()),
                DialogChrome.hairline(),
                RealmsChrome.keyValueRow(s.subscriptionTypeLabel(), state.subscriptionType().get())
            );
        body.add(infoCard);

        Box actionRow = Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(
                Ui.editorialButton(s.extendSubscriptionLabel())
                    .id("realms-sub-extend")
                    .variant(Variant.PRIMARY_SOLID)
                    .icon(IconId.CROWN)
                    .height(38f)
                    .onClick(state::extendSubscription)
            );
        body.add(actionRow);

        if (state.canDeleteRealm().get()) {
            body.add(DialogChrome.hairline());
            body.add(
                Ui.settingRow(s.dangerZoneLabel())
                    .icon(IconId.WARNING)
                    .control(
                        Ui.criticalButton(s.deleteRealmLabel())
                            .id("realms-sub-delete")
                            .leadingIcon(IconId.DELETE)
                            .height(36f)
                            .horizontalPadding(14f)
                            .onClick(state::deleteRealm)
                    )
            );
        }
    }

    public static void registerShortcuts(UiRoot root, RealmsConfigureState state) {
        root.shortcuts().register(KeyCode.ESCAPE, 0, state::back);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant, boolean preserveBackdropCurtain) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("realms-configure-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(motion, root.findById("realms-configure-header"), null, root.findById("realms-configure-panel"), snap);
    }
}
