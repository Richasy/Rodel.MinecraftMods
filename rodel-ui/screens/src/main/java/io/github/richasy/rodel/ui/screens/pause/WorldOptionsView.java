package io.github.richasy.rodel.ui.screens.pause;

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
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EditorialButton.Variant;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.Label;
import io.github.richasy.rodel.ui.core.widget.ModalDialog;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState.DifficultyOption;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState.GameModeOption;
import io.github.richasy.rodel.ui.screens.pause.WorldOptionsState.MultiplayerScopeOption;

import java.util.ArrayList;
import java.util.List;

/**
 * Declarative Living Game UI World Options view floating frosted Vulkan Acrylic setting cards
 * over the live 3D Minecraft world with a frameless {@link EditorialHeader}, a floating frosted
 * bottom action strip with a sculpted primary Apply CTA, and an inline confirmation
 * {@link ModalDialog} for irreversible difficulty locking.
 */
public final class WorldOptionsView {
    private static final String LOCK_DIALOG_ID = "world-options-lock-dialog";
    private static final float CONTENT_MAX_WIDTH = 860f;

    private WorldOptionsView() {}

    public static Box compose(WorldOptionsState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float horizPad = EditorialHeader.pageSideInset(compact, ultraNarrow);
        boolean splitHeader = EditorialHeader.supportsSplitCenteredHeader(
            logicalWidth,
            logicalHeight,
            CONTENT_MAX_WIDTH
        );
        WorldOptionsStrings strings = state.strings();
        boolean[] syncing = {false};

        Box root = Ui.box()
            .id("world-options-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("world-options-backdrop");

        // --- 1. Frameless Floating Editorial Header ---
        String worldName = state.worldName();
        String eyebrow = worldName != null && !worldName.isBlank() ? worldName : null;
        Badge hardcoreBadge = state.isHardcore()
            ? Ui.badge(strings.hardcoreBadge(), Badge.Tone.CRITICAL)
                .id("world-options-hardcore-badge")
                .icon(IconId.SHIELD)
            : null;

        Box headerBar;
        @org.jspecify.annotations.Nullable Box floatingBackAnchor;
        if (splitHeader) {
            headerBar = EditorialHeader.createSplitCenteredHeaderSlot(
                "world-options-header",
                eyebrow,
                "world-options-world-badge",
                strings.title(),
                "world-options-title",
                hardcoreBadge,
                CONTENT_MAX_WIDTH,
                logicalWidth,
                logicalHeight,
                10f
            );
            floatingBackAnchor = EditorialHeader.createFloatingBackAnchor(
                "world-options-back-anchor",
                "world-options-back",
                strings.backLabel(),
                logicalWidth,
                logicalHeight,
                state::invokeBack
            );
        } else {
            headerBar = EditorialHeader.builder(strings.title())
                .id("world-options-header")
                .eyebrow(eyebrow)
                .eyebrowId("world-options-world-badge")
                .titleId("world-options-title")
                .badge(hardcoreBadge)
                .viewport(logicalWidth, logicalHeight)
                .backButton("world-options-back", strings.backLabel(), state::invokeBack)
                .build();
            floatingBackAnchor = null;
        }

        // --- 2. General World Card ---
        List<SegmentedControl.Item<DifficultyOption>> difficultyItems = new ArrayList<>();
        for (DifficultyOption opt : DifficultyOption.values()) {
            difficultyItems.add(SegmentedControl.Item.of(opt, strings.difficultyLabel(opt)));
        }
        SegmentedControl<DifficultyOption> difficultyControl = Ui.segmented(
            difficultyItems,
            state.wantedDifficulty()
        )
            .id("world-options-difficulty")
            .width(compact ? 268f : 312f)
            .enabled(state.canEditDifficulty())
            .onChange(val -> {
                if (!syncing[0]) {
                    state.setWantedDifficulty(val);
                }
            });

        BevelButton lockButton = Ui.button(strings.lockDifficultyLabel())
            .id("world-options-lock-difficulty")
            .leadingIcon(state.wantedDifficultyLocked() ? IconId.LOCK : IconId.UNLOCK)
            .height(34f)
            .fontSize(12.5f)
            .horizontalPadding(12f)
            .tooltip(strings.lockDifficultyTooltip())
            .enabled(state.canEditDifficulty())
            .onClick(() -> {
                if (!state.canEditDifficulty()) {
                    return;
                }
                if (state.wantedDifficultyLocked()) {
                    state.cancelPendingLockDifficulty();
                } else {
                    openLockConfirmationModal(root, state);
                }
            });

        Box difficultyControlCluster = Ui.row()
            .gap(8f)
            .alignItems(FlexAlign.CENTER)
            .children(difficultyControl, lockButton);

        String initialDiffDisabled = state.difficultyDisabledReason();
        SettingRow difficultyRow = Ui.settingRow(
            strings.difficultyTitle(),
            initialDiffDisabled != null
                ? initialDiffDisabled
                : strings.difficultyDescription()
        )
            .id("world-options-difficulty-row")
            .icon(IconId.SHIELD)
            .control(difficultyControlCluster);

        // Game modes (Singleplayer owner)
        List<SegmentedControl.Item<GameModeOption>> gameModeItems = new ArrayList<>();
        for (GameModeOption opt : GameModeOption.values()) {
            gameModeItems.add(SegmentedControl.Item.of(opt, strings.gameModeLabel(opt)));
        }

        SegmentedControl<GameModeOption> defaultModeControl = Ui.segmented(
            gameModeItems,
            state.wantedDefaultGameMode()
        )
            .id("world-options-default-gamemode")
            .width(compact ? 300f : 360f)
            .enabled(state.canEditGameModes())
            .onChange(val -> {
                if (!syncing[0]) {
                    state.setWantedDefaultGameMode(val);
                }
            });

        SettingRow defaultModeRow = Ui.settingRow(
            strings.defaultGameModeTitle(),
            state.defaultGameModeDescription()
        )
            .id("world-options-default-gamemode-row")
            .icon(IconId.GAMEPAD)
            .control(defaultModeControl);
        defaultModeRow.visible(state.isSingleplayerOwner());

        GameModeOption rawPersonal = state.wantedPersonalGameMode();
        GameModeOption initialPersonal = rawPersonal != null
            ? rawPersonal
            : GameModeOption.SURVIVAL;
        SegmentedControl<GameModeOption> personalModeControl = Ui.segmented(
            gameModeItems,
            initialPersonal
        )
            .id("world-options-personal-gamemode")
            .width(compact ? 300f : 360f)
            .enabled(state.canEditGameModes())
            .onChange(val -> {
                if (!syncing[0]) {
                    state.setWantedPersonalGameMode(val);
                }
            });

        SettingRow personalModeRow = Ui.settingRow(
            strings.personalGameModeTitle(),
            state.personalGameModeDescription()
        )
            .id("world-options-personal-gamemode-row")
            .icon(IconId.PERSON)
            .control(personalModeControl);
        personalModeRow.visible(state.hasPersonalGameMode());

        ToggleSwitch allowCommandsToggle = Ui.toggle(state.wantedAllowCommands())
            .id("world-options-allow-commands")
            .stateLabels(strings.toggleOn(), strings.toggleOff())
            .enabled(state.canEditAllowCommands())
            .tooltip(state.allowCommandsDescription())
            .onChange(val -> {
                if (!syncing[0]) {
                    state.setWantedAllowCommands(val);
                }
            });

        SettingRow allowCommandsRow = Ui.settingRow(
            strings.allowCommandsTitle(),
            state.allowCommandsDescription()
        )
            .id("world-options-allow-commands-row")
            .icon(IconId.WRENCH)
            .control(allowCommandsToggle);
        allowCommandsRow.visible(state.isSingleplayerOwner());

        String initialRulesDisabled = state.gameRulesDisabledReason();
        BevelButton gameRulesButton = Ui.button(strings.gameRulesActionLabel())
            .id("world-options-gamerules")
            .leadingIcon(IconId.SLIDERS)
            .height(34f)
            .fontSize(13f)
            .horizontalPadding(14f)
            .enabled(state.canOpenGameRules())
            .tooltip(initialRulesDisabled)
            .onClick(state::invokeOpenGameRules);

        SettingRow gameRulesRow = Ui.settingRow(
            strings.gameRulesTitle(),
            initialRulesDisabled != null
                ? initialRulesDisabled
                : strings.gameRulesDescription()
        )
            .id("world-options-gamerules-row")
            .icon(IconId.SLIDERS)
            .control(gameRulesButton);

        SettingGroupCard generalCard = Ui.settingGroup(strings.generalCardTitle())
            .id("world-options-general-card")
            .subtitle(strings.generalCardSubtitle())
            .row(difficultyRow, defaultModeRow, personalModeRow, allowCommandsRow, gameRulesRow);

        if (state.hasRestrictionsAction()) {
            BevelButton restrictionsButton = Ui.button(strings.restrictionsActionLabel())
                .id("world-options-restrictions")
                .leadingIcon(IconId.SHIELD)
                .height(34f)
                .fontSize(13f)
                .horizontalPadding(14f)
                .onClick(state::invokeOpenRestrictions);
            SettingRow restrictionsRow = Ui.settingRow(
                strings.restrictionsTitle(),
                strings.restrictionsDescription()
            )
                .id("world-options-restrictions-row")
                .icon(IconId.CHAT)
                .control(restrictionsButton);
            generalCard.row(restrictionsRow);
        }

        // --- 3. Multiplayer & LAN Sharing Card (Singleplayer IntegratedServer only) ---
        List<SegmentedControl.Item<MultiplayerScopeOption>> scopeItems = new ArrayList<>();
        for (MultiplayerScopeOption opt : MultiplayerScopeOption.values()) {
            String tip = strings.scopeTooltip(opt);
            scopeItems.add(new SegmentedControl.Item<>(
                opt,
                strings.scopeLabel(opt),
                opt == MultiplayerScopeOption.LAN ? IconId.WIFI : null,
                true,
                tip.isBlank() ? null : tip
            ));
        }

        SegmentedControl<MultiplayerScopeOption> scopeControl = Ui.segmented(
            scopeItems,
            state.wantedMultiplayerScope()
        )
            .id("world-options-scope")
            .width(compact ? 180f : 210f)
            .enabled(state.hasIntegratedServer())
            .onChange(val -> {
                if (!syncing[0]) {
                    state.setWantedMultiplayerScope(val);
                }
            });

        SettingRow scopeRow = Ui.settingRow(
            strings.multiplayerScopeTitle(),
            strings.multiplayerScopeDescription()
        )
            .id("world-options-scope-row")
            .icon(IconId.WIFI)
            .control(scopeControl);

        String initialPortErr = state.portError();
        TextInput portInput = Ui.textInput(state.portText())
            .id("world-options-port")
            .placeholder(state.portPlaceholder())
            .maxLength(5)
            .width(compact ? 160f : 188f)
            .enabled(state.isPortRequired())
            .errorMessage(initialPortErr)
            .tooltip(initialPortErr != null ? initialPortErr : strings.lanPortDescription())
            .onChange(text -> {
                if (!syncing[0]) {
                    state.setPortText(text);
                }
            });

        SettingRow portRow = Ui.settingRow(
            strings.lanPortTitle(),
            strings.lanPortDescription()
        )
            .id("world-options-port-row")
            .icon(IconId.PLUG)
            .control(portInput);

        ToggleSwitch guestCommandsToggle = Ui.toggle(state.effectiveGuestCommands())
            .id("world-options-guest-commands")
            .stateLabels(strings.toggleOn(), strings.toggleOff())
            .enabled(state.canEditGuestCommands())
            .tooltip(state.guestCommandsDescription())
            .onChange(val -> {
                if (!syncing[0]) {
                    state.setWantedGuestCommandAccess(val);
                }
            });

        SettingRow guestCommandsRow = Ui.settingRow(
            strings.guestCommandsTitle(),
            state.guestCommandsDescription()
        )
            .id("world-options-guest-commands-row")
            .icon(IconId.PEOPLE)
            .control(guestCommandsToggle);

        ToggleSwitch forceGameModeToggle = Ui.toggle(state.effectiveForceGameMode())
            .id("world-options-force-gamemode")
            .stateLabels(strings.toggleOn(), strings.toggleOff())
            .enabled(state.canEditForceGameMode())
            .tooltip(state.forceGameModeDescription())
            .onChange(val -> {
                if (!syncing[0]) {
                    state.setWantedForceGameMode(val);
                }
            });

        SettingRow forceGameModeRow = Ui.settingRow(
            strings.forceGameModeTitle(),
            state.forceGameModeDescription()
        )
            .id("world-options-force-gamemode-row")
            .icon(IconId.LOCK)
            .control(forceGameModeToggle);

        SettingGroupCard multiplayerCard = Ui.settingGroup(strings.multiplayerCardTitle())
            .id("world-options-multiplayer-card")
            .subtitle(strings.multiplayerCardSubtitle())
            .row(scopeRow, portRow, guestCommandsRow, forceGameModeRow);
        multiplayerCard.visible(state.hasIntegratedServer());

        // --- 4. Scrollable Centered Content Column (maxWidth = 860px) ---
        Box contentColumn = Ui.column()
            .id("world-options-content")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .gap(18f)
            .children(generalCard, multiplayerCard);

        Box scrollWrapper = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 6f, horizPad, 24f)
            .children(contentColumn);

        ScrollArea scrollArea = Ui.scrollArea()
            .id("world-options-scroll")
            .grow(1f)
            .widthPercent(1f)
            .minHeight(0f)
            .children(scrollWrapper);

        // --- 5. Floating Frosted Bottom Action Strip (Dirty Status + Cancel + Sculpted Primary Apply CTA) ---
        Label statusLabel = Ui.label(strings.noChangesStatus())
            .id("world-options-status")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(12.5f)
            .muted()
            .shrink(1f)
            .minWidth(0f);

        BevelButton cancelButton = Ui.button(strings.cancelLabel())
            .id("world-options-cancel")
            .height(38f)
            .horizontalPadding(18f)
            .onClick(state::invokeBack);

        EditorialButton applyButton = Ui.editorialButton(strings.applyChangesLabel())
            .id("world-options-apply")
            .variant(Variant.PRIMARY_SOLID)
            .icon(IconId.CHECK)
            .fontSize(13.5f)
            .iconSize(15.5f)
            .height(38f)
            .minWidth(compact ? 132f : 156f)
            .shrink(0f)
            .enabled(state.canApply())
            .onClick(state::invokeApply);

        FrostedActionBar footerBar = new FrostedActionBar()
            .id("world-options-footer")
            .widthPercent(1f)
            .maxWidth(CONTENT_MAX_WIDTH)
            .shrink(0f)
            .padding(20f, 12f, 18f, 12f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .children(statusLabel, Ui.spacer(), cancelButton, applyButton);

        Box footerSlot = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(horizPad, 6f, horizPad, compact ? 14f : 20f)
            .children(footerBar);

        // --- 6. Reactive State Synchronization ---
        Runnable syncControls = () -> {
            if (syncing[0]) {
                return;
            }
            syncing[0] = true;
            try {
                // Difficulty & lock button
                boolean diffEditable = state.canEditDifficulty();
                difficultyControl.select(state.wantedDifficulty()).enabled(diffEditable);
                String diffDisabled = state.difficultyDisabledReason();
                difficultyRow.description(diffDisabled != null ? diffDisabled : strings.difficultyDescription());

                boolean locked = state.wantedDifficultyLocked();
                boolean pendingLock = locked && !state.initialDifficultyLocked();
                lockButton
                    .leadingIcon(locked ? IconId.LOCK : IconId.UNLOCK)
                    .label(
                        state.initialDifficultyLocked()
                            ? strings.lockedDifficultyLabel()
                            : (pendingLock ? strings.lockPendingLabel() : strings.lockDifficultyLabel())
                    )
                    .role(pendingLock ? BevelButton.Role.CRITICAL : BevelButton.Role.STANDARD)
                    .enabled(diffEditable)
                    .tooltip(diffDisabled != null ? diffDisabled : strings.lockDifficultyTooltip());

                // Game modes & commands
                boolean modesEditable = state.canEditGameModes();
                defaultModeControl.select(state.wantedDefaultGameMode()).enabled(modesEditable);
                defaultModeRow.description(state.defaultGameModeDescription());

                if (state.hasPersonalGameMode()) {
                    GameModeOption personal = state.wantedPersonalGameMode();
                    if (personal != null) {
                        personalModeControl.select(personal);
                    }
                    personalModeControl.enabled(modesEditable);
                    personalModeRow.description(state.personalGameModeDescription());
                }

                allowCommandsToggle
                    .checked(state.wantedAllowCommands())
                    .enabled(state.canEditAllowCommands())
                    .tooltip(state.allowCommandsDescription());
                allowCommandsRow.description(state.allowCommandsDescription());

                String rulesDisabled = state.gameRulesDisabledReason();
                gameRulesButton.enabled(state.canOpenGameRules()).tooltip(rulesDisabled);
                gameRulesRow.description(rulesDisabled != null ? rulesDisabled : strings.gameRulesDescription());

                // Multiplayer & LAN
                if (state.hasIntegratedServer()) {
                    scopeControl.select(state.wantedMultiplayerScope());

                    boolean portReq = state.isPortRequired();
                    String pErr = state.portError();
                    if (!portInput.text().equals(state.portText())) {
                        portInput.text(state.portText());
                    }
                    portInput
                        .enabled(portReq)
                        .placeholder(state.portPlaceholder())
                        .errorMessage(pErr)
                        .tooltip(pErr != null ? pErr : strings.lanPortDescription());
                    portRow.description(pErr != null ? pErr : strings.lanPortDescription());

                    guestCommandsToggle
                        .checked(state.effectiveGuestCommands())
                        .enabled(state.canEditGuestCommands())
                        .tooltip(state.guestCommandsDescription());
                    guestCommandsRow.description(state.guestCommandsDescription());

                    forceGameModeToggle
                        .checked(state.effectiveForceGameMode())
                        .enabled(state.canEditForceGameMode())
                        .tooltip(state.forceGameModeDescription());
                    forceGameModeRow.description(state.forceGameModeDescription());
                }

                // Footer status & Apply button
                applyButton.enabled(state.canApply());
                String portErr = state.portError();
                if (portErr != null) {
                    statusLabel.text(portErr).color(t -> t.semantics().critical());
                } else if (state.hasSettingsChanges()) {
                    statusLabel.text(strings.unsavedChangesStatus()).color(UiTheme::primary);
                } else {
                    statusLabel.text(strings.noChangesStatus()).muted();
                }
            } finally {
                syncing[0] = false;
            }
        };
        state.setViewSyncCallback(syncControls);
        syncControls.run();

        Box layout = Ui.column()
            .id("world-options-layout")
            .fillSize()
            .children(headerBar, scrollArea, footerSlot);

        if (floatingBackAnchor != null) {
            return root.children(backdrop, layout, floatingBackAnchor);
        }
        return root.children(backdrop, layout);
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant) {
        playEntrance(root, motion, instant, false);
    }

    public static void playEntrance(
        Box root,
        MotionController motion,
        boolean instant,
        boolean preserveBackdropCurtain
    ) {
        boolean snap = instant || motion.isReducedMotion();
        ScreenMotion.playBackdropCurtain(root.findById("world-options-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("world-options-header"),
            root.findById("world-options-back-anchor"),
            root.findById("world-options-scroll"),
            snap
        );
        UiNode<?> footer = root.findById("world-options-footer");
        if (footer != null) {
            if (snap) {
                footer.visual().offsetX(0f).offsetY(0f).opacity(1f);
            } else {
                motion.animateEntrance(footer, 0f, 10f, 0.28f, 0.09f);
            }
        }
    }

    private static void openLockConfirmationModal(Box root, WorldOptionsState state) {
        UiRoot uiRoot = root.root();
        if (uiRoot == null) {
            return;
        }
        WorldOptionsStrings strings = state.strings();
        String question = strings.formatLockDifficultyQuestion(state.wantedDifficulty());

        Box body = Ui.column()
            .widthPercent(1f)
            .gap(12f)
            .children(
                new WrappedDialogText(question, 13.5f).widthPercent(1f),
                Ui.infoBar(
                    InfoBar.Tone.WARNING,
                    strings.difficultyLabel(state.wantedDifficulty()),
                    strings.lockDifficultyTooltip()
                ).closable(false)
            );

        ModalDialog dialog = Ui.modalDialog(strings.lockDifficultyDialogTitle())
            .id(LOCK_DIALOG_ID)
            .icon(IconId.LOCK)
            .body(body)
            .criticalAction(strings.lockDifficultyDialogConfirm(), state::confirmLockDifficulty)
            .secondaryAction(strings.lockDifficultyDialogCancel(), null);

        dialog.openOn(uiRoot, LOCK_DIALOG_ID, true, null);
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
                int glassTint = ColorUtil.withAlpha(theme.surface(), theme.isLight() ? 0.88f : 0.78f);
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

    private static final class WrappedDialogText extends UiNode<WrappedDialogText> {
        private final String text;
        private final float fontSize;

        private WrappedDialogText(String text, float fontSize) {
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
