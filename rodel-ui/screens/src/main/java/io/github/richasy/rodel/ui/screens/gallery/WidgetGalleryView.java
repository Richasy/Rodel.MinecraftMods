package io.github.richasy.rodel.ui.screens.gallery;

import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.BevelButton;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Checkbox;
import io.github.richasy.rodel.ui.core.widget.ComboBox;
import io.github.richasy.rodel.ui.core.widget.EditorialButton;
import io.github.richasy.rodel.ui.core.widget.EmptyState;
import io.github.richasy.rodel.ui.core.widget.Flyout;
import io.github.richasy.rodel.ui.core.widget.ImageView;
import io.github.richasy.rodel.ui.core.widget.InfoBar;
import io.github.richasy.rodel.ui.core.widget.KeybindRecorder;
import io.github.richasy.rodel.ui.core.widget.ModalDialog;
import io.github.richasy.rodel.ui.core.widget.NavRail;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.SegmentedControl;
import io.github.richasy.rodel.ui.core.widget.SettingGroupCard;
import io.github.richasy.rodel.ui.core.widget.SettingRow;
import io.github.richasy.rodel.ui.core.widget.Slider;
import io.github.richasy.rodel.ui.core.widget.TabStrip;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.core.widget.ToggleSwitch;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.EditorialHeader;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.common.ScreenMotion;
import io.github.richasy.rodel.ui.screens.gallery.WidgetGalleryState.Section;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Declarative Desktop Widget Gallery screen showcasing every reusable Rodel UI v0.2 control
 * live with reactive filtering, theme toggling, anchored flyouts, searchable dropdowns, and modals.
 */
public final class WidgetGalleryView {
    private WidgetGalleryView() {}

    public static Box compose(WidgetGalleryState state, float logicalWidth, float logicalHeight) {
        boolean ultraNarrow = EditorialHeader.isUltraNarrow(logicalWidth);
        boolean compact = EditorialHeader.isCompact(logicalWidth, logicalHeight);
        float outerH = EditorialHeader.pageSideInset(compact, ultraNarrow);

        Box root = Ui.box()
            .id("gallery-root")
            .fillSize();

        LivingBackdropNode backdrop = LivingBackdropNode.fullscreenExpand()
            .id("gallery-backdrop");

        List<IndexedRow> searchableRows = new ArrayList<>();

        // --- Card 1: Text & Keyboard Input ---
        Badge profileEchoBadge = Ui.badge(state.profileName().get(), Badge.Tone.NEUTRAL).id("gallery-profile-echo");
        TextInput profileInput = Ui.textInput(state.profileName().get())
            .id("gallery-text-input")
            .placeholder("Enter profile name…")
            .clearable(true)
            .width(compact ? 190f : 240f)
            .validator(val -> val.trim().length() < 3 ? "Profile name must be at least 3 characters" : null)
            .onChange(val -> {
                state.profileName().set(val);
                profileEchoBadge.text(val.isEmpty() ? "(empty)" : val);
                profileEchoBadge.tone(val.trim().length() < 3 ? Badge.Tone.CRITICAL : Badge.Tone.ACCENT);
            });

        KeybindRecorder sprintRecorder = Ui.keybindRecorder(state.sprintKeybind().get())
            .id("gallery-keybind")
            .defaultLabel("L-Ctrl")
            .width(176f)
            .onKeyCapture((code, mods) -> state.sprintKeybind().set(KeybindRecorder.formatKey(code, mods)))
            .onMouseCapture(btn -> state.sprintKeybind().set(KeybindRecorder.formatMouseButton(btn)))
            .onUnbind(() -> state.sprintKeybind().set("Unbound"))
            .onReset(() -> state.sprintKeybind().set("L-Ctrl"));

        KeybindRecorder conflictRecorder = Ui.keybindRecorder("W")
            .id("gallery-keybind-conflict")
            .conflict(true, "Conflicts with Walk Forward (W)")
            .width(142f);

        SettingRow rowProfile = Ui.settingRow("World Profile Name", "Live validated text input with caret, selection, clipboard, and CJK IME support.")
            .id("row-profile")
            .icon(IconId.EDIT)
            .badge(profileEchoBadge)
            .control(profileInput);

        SettingRow rowKeybind = Ui.settingRow("Sprint Keybind", "Click to capture any keyboard key or mouse button; press Esc to unbind.")
            .id("row-keybind")
            .icon(IconId.KEYBOARD)
            .control(sprintRecorder);

        SettingRow rowConflict = Ui.settingRow("Conflict Diagnostic", "Displays critical warning tint and conflict tooltip.")
            .id("row-conflict")
            .icon(IconId.WARNING)
            .badge("Conflict", Badge.Tone.CRITICAL)
            .control(conflictRecorder);

        SettingGroupCard inputsCard = Ui.settingGroup("Text & Keyboard Input")
            .id("gallery-card-inputs")
            .subtitle("Desktop text editing, validation, and keybind recording")
            .row(rowProfile, rowKeybind, rowConflict);

        searchableRows.add(new IndexedRow(Section.INPUTS, rowProfile, inputsCard, "world profile name text input validation ime"));
        searchableRows.add(new IndexedRow(Section.INPUTS, rowKeybind, inputsCard, "sprint keybind recorder keyboard mouse shortcut"));
        searchableRows.add(new IndexedRow(Section.INPUTS, rowConflict, inputsCard, "conflict keybind critical warning"));

        // --- Card 2: Selection & Numeric Controls ---
        SegmentedControl<String> graphicsSegmented = Ui.segmented(
            List.of(
                SegmentedControl.Item.of("fast", "Fast", IconId.FLASH),
                SegmentedControl.Item.of("fancy", "Fancy", IconId.SPARKLE),
                SegmentedControl.Item.of("fabulous", "Fabulous", IconId.DISPLAY)
            ),
            state.graphicsQuality().get()
        )
            .id("gallery-segmented")
            .onChange(val -> state.graphicsQuality().set(val));

        ComboBox<String> languageCombo = Ui.comboBox(
            List.of(
                ComboBox.Item.of("en_us", "English (US)", "United States · Default", IconId.LANGUAGE),
                ComboBox.Item.of("zh_cn", "简体中文", "中国大陆 · CJK FreeType", IconId.LANGUAGE),
                ComboBox.Item.of("zh_tw", "繁體中文", "台灣 · Traditional", IconId.LANGUAGE),
                ComboBox.Item.of("ja_jp", "日本語", "日本 · Japanese", IconId.LANGUAGE),
                ComboBox.Item.of("ko_kr", "한국어", "대한민국 · Korean", IconId.LANGUAGE),
                ComboBox.Item.of("de_de", "Deutsch", "Deutschland · German", IconId.LANGUAGE),
                ComboBox.Item.of("fr_fr", "Français", "France · French", IconId.LANGUAGE),
                ComboBox.Item.of("es_es", "Español", "España · Spanish", IconId.LANGUAGE),
                ComboBox.Item.of("pt_br", "Português (Brasil)", "Brasil · Portuguese", IconId.LANGUAGE),
                ComboBox.Item.of("ru_ru", "Русский", "Россия · Russian", IconId.LANGUAGE)
            ),
            state.selectedLanguage().get()
        )
            .id("gallery-combobox")
            .width(compact ? 190f : 240f)
            .onChange(val -> state.selectedLanguage().set(val));

        Slider distanceSlider = Ui.slider(state.renderDistance().get())
            .id("gallery-slider-distance")
            .range(2.0, 32.0)
            .step(1.0)
            .snapToStep(true)
            .defaultValue(16.0)
            .width(compact ? 200f : 250f)
            .valueFormatter(v -> Math.round(v) + " chunks")
            .onChange(val -> state.renderDistance().set(val));

        Slider volumeSlider = Ui.slider(state.masterVolume().get())
            .id("gallery-slider-volume")
            .range(0.0, 1.0)
            .step(0.05)
            .defaultValue(0.8)
            .width(compact ? 200f : 250f)
            .valueFormatter(v -> Math.round(v * 100.0) + "%")
            .onChange(val -> state.masterVolume().set(val));

        ToggleSwitch vsyncToggle = Ui.toggle(state.vsyncEnabled().get())
            .id("gallery-toggle-vsync")
            .stateLabels("On", "Off")
            .onChange(val -> state.vsyncEnabled().set(val));

        Checkbox rawMouseCheck = Ui.checkbox("Raw Mouse Input", state.rawMouseInput().get())
            .id("gallery-checkbox-raw")
            .onChange(val -> state.rawMouseInput().set(val));
        Checkbox partialCheck = Ui.checkbox("Partial Sync", false)
            .id("gallery-checkbox-indet")
            .indeterminate(state.indeterminateDemo().get())
            .onChange(val -> state.indeterminateDemo().set(false));

        SettingRow rowGraphics = Ui.settingRow("Graphics Quality", "Segmented strip for 2–4 mutually exclusive choices.")
            .id("row-graphics")
            .icon(IconId.DISPLAY)
            .control(graphicsSegmented);

        SettingRow rowLanguage = Ui.settingRow("Display Language", "Searchable dropdown popup with Selection Indicator and checkmarks.")
            .id("row-language")
            .icon(IconId.LANGUAGE)
            .control(languageCombo);

        SettingRow rowDistance = Ui.settingRow("Render Distance", "Double-click or right-click slider to reset to 16 chunks.")
            .id("row-distance")
            .icon(IconId.WORLD)
            .badge("Default 16", Badge.Tone.INFO)
            .control(distanceSlider);

        SettingRow rowVolume = Ui.settingRow("Master Volume", "Supports Shift+Left/Right fine stepping and live percentage readout.")
            .id("row-volume")
            .icon(IconId.VOLUME)
            .control(volumeSlider);

        SettingRow rowVsync = Ui.settingRow("Vertical Sync (VSync)", "Square architectural toggle switch with explicit On/Off readout.")
            .id("row-vsync")
            .icon(IconId.FLASH)
            .control(vsyncToggle);

        SettingRow rowChecks = Ui.settingRow("Checkboxes", "Standard and indeterminate selection controls.")
            .id("row-checkboxes")
            .icon(IconId.CHECK)
            .control(Ui.row().gap(16f).alignItems(FlexAlign.CENTER).children(rawMouseCheck, partialCheck));

        SettingGroupCard selectionCard = Ui.settingGroup("Selection & Numeric Controls")
            .id("gallery-card-selection")
            .subtitle("Desktop-native controls replacing legacy click-to-cycle buttons")
            .row(rowGraphics, rowLanguage, rowDistance, rowVolume, rowVsync, rowChecks);

        searchableRows.add(new IndexedRow(Section.SELECTION, rowGraphics, selectionCard, "graphics quality segmented fast fancy fabulous"));
        searchableRows.add(new IndexedRow(Section.SELECTION, rowLanguage, selectionCard, "display language combobox dropdown filter search"));
        searchableRows.add(new IndexedRow(Section.SELECTION, rowDistance, selectionCard, "render distance slider chunks default reset"));
        searchableRows.add(new IndexedRow(Section.SELECTION, rowVolume, selectionCard, "master volume slider audio percentage"));
        searchableRows.add(new IndexedRow(Section.SELECTION, rowVsync, selectionCard, "vsync vertical sync toggle switch"));
        searchableRows.add(new IndexedRow(Section.SELECTION, rowChecks, selectionCard, "checkbox raw mouse input indeterminate"));

        // --- Card 3: Status, Progress & Media ---
        ProgressBar determinateBar = Ui.progressBar(state.progressValue().get())
            .id("gallery-progress-det")
            .showPercentage(true)
            .width(compact ? 190f : 240f);

        ProgressBar indeterminateBar = Ui.indeterminateProgressBar()
            .id("gallery-progress-indet")
            .width(compact ? 190f : 240f);

        Box badgeRow = Ui.row().gap(6f).alignItems(FlexAlign.CENTER).wrap().children(
            Ui.badge("Neutral", Badge.Tone.NEUTRAL),
            Ui.badge("Accent", Badge.Tone.ACCENT).icon(IconId.SPARKLE),
            Ui.badge("Ready", Badge.Tone.SUCCESS).icon(IconId.SUCCESS),
            Ui.badge("Restart", Badge.Tone.WARNING).icon(IconId.WARNING),
            Ui.badge("Error", Badge.Tone.CRITICAL).icon(IconId.ERROR),
            Ui.badge("Vulkan 1.4", Badge.Tone.INFO).icon(IconId.INFO)
        );

        ImageView previewImage = Ui.image(null)
            .id("gallery-image")
            .fallbackIcon(IconId.WORLD)
            .size(56f, 56f);

        SettingRow rowBadges = Ui.settingRow("Semantic Badges", "All six theme-resolved tones with optional Fluent icons.")
            .id("row-badges")
            .icon(IconId.SPARKLE)
            .control(badgeRow);

        SettingRow rowProgressDet = Ui.settingRow("Resource Synchronization", "Determinate progress bar with percentage readout.")
            .id("row-progress-det")
            .icon(IconId.SYNC)
            .control(determinateBar);

        SettingRow rowProgressIndet = Ui.settingRow("Shader Warmup", "Indeterminate sweep bar (snaps cleanly in High Contrast).")
            .id("row-progress-indet")
            .icon(IconId.CLOUD)
            .control(indeterminateBar);

        SettingRow rowImage = Ui.settingRow("World Thumbnail", "Bordered ImageView with themed placeholder fallback.")
            .id("row-image")
            .icon(IconId.WORLD)
            .control(previewImage);

        SettingGroupCard feedbackCard = Ui.settingGroup("Status, Progress & Media")
            .id("gallery-card-feedback")
            .subtitle("Badges, linear progress indicators, and framed image previews")
            .row(rowBadges, rowProgressDet, rowProgressIndet, rowImage);

        searchableRows.add(new IndexedRow(Section.FEEDBACK, rowBadges, feedbackCard, "semantic badges tones neutral accent success warning critical info"));
        searchableRows.add(new IndexedRow(Section.FEEDBACK, rowProgressDet, feedbackCard, "progress bar determinate synchronization percentage"));
        searchableRows.add(new IndexedRow(Section.FEEDBACK, rowProgressIndet, feedbackCard, "shader warmup indeterminate progress bar"));
        searchableRows.add(new IndexedRow(Section.FEEDBACK, rowImage, feedbackCard, "world thumbnail image view placeholder"));

        // --- Card 4: Overlays & Popovers ---
        Badge flyoutCounterBadge = Ui.badge("Actions: " + state.flyoutActionCount().get(), Badge.Tone.NEUTRAL)
            .id("gallery-flyout-counter");
        Badge modalCounterBadge = Ui.badge("Confirmed: " + state.modalConfirmedCount().get(), Badge.Tone.NEUTRAL)
            .id("gallery-modal-counter");

        BevelButton openFlyoutBtn = Ui.button("Open Flyout")
            .id("gallery-open-flyout")
            .leadingIcon(IconId.MORE)
            .height(34f);
        openFlyoutBtn.onClick(() -> {
            UiRoot uiRoot = openFlyoutBtn.root();
            if (uiRoot == null) {
                return;
            }
            Box flyoutBody = Ui.column().gap(8f).children(
                Ui.label("Quick anchored actions with automatic light-dismiss.")
                    .fontSize(12.5f)
                    .muted(),
                Ui.accentButton("Run Quick Action")
                    .id("gallery-flyout-action")
                    .height(32f)
                    .widthPercent(1f)
                    .onClick(() -> {
                        int next = state.flyoutActionCount().get() + 1;
                        state.flyoutActionCount().set(next);
                        flyoutCounterBadge.text("Actions: " + next).tone(Badge.Tone.SUCCESS);
                        uiRoot.overlays().dismiss("gallery-flyout");
                    })
            );
            Flyout flyout = Ui.flyout()
                .id("gallery-flyout-card")
                .title("Quick Actions")
                .subtitle("Anchored popover card")
                .icon(IconId.SPARKLE)
                .width(260f)
                .body(flyoutBody);
            flyout.showAnchored(uiRoot, "gallery-flyout", openFlyoutBtn.bounds(), false, null);
        });

        BevelButton openModalBtn = Ui.accentButton("Open Modal Dialog")
            .id("gallery-open-modal")
            .leadingIcon(IconId.SHIELD)
            .height(34f);
        openModalBtn.onClick(() -> {
            UiRoot uiRoot = openModalBtn.root();
            if (uiRoot == null) {
                return;
            }
            Box modalBody = Ui.column().gap(10f).children(
                Ui.label("Modal dialogs render on a dedicated top stratum with a theme-resolved scrim, strict Tab focus trapping, and clean focus restoration on dismiss.")
                    .fontSize(13f)
                    .muted(),
                Ui.infoBar(InfoBar.Tone.SUCCESS, "Zero Vulkan Leaks", "All overlay primitives share the unified RenderPearl SDF surface pipeline.")
                    .closable(false)
            );
            ModalDialog dialog = Ui.modalDialog("Confirm Configuration Changes")
                .id("gallery-modal-card")
                .subtitle("Rodel UI Architectural Modal")
                .icon(IconId.SHIELD)
                .width(460f)
                .body(modalBody)
                .primaryAction("Apply Changes", () -> {
                    int next = state.modalConfirmedCount().get() + 1;
                    state.modalConfirmedCount().set(next);
                    modalCounterBadge.text("Confirmed: " + next).tone(Badge.Tone.ACCENT);
                })
                .secondaryAction("Cancel", null);
            dialog.openOn(uiRoot, "gallery-modal", true, null);
        });

        SettingRow rowFlyout = Ui.settingRow("Anchored Flyout", "Light-dismiss popover card positioned beneath its anchor control.")
            .id("row-flyout")
            .icon(IconId.MORE)
            .badge(flyoutCounterBadge)
            .control(openFlyoutBtn);

        SettingRow rowModal = Ui.settingRow("Modal Dialog", "Centered overlay dialog with scrim, focus trap, and footer actions.")
            .id("row-modal")
            .icon(IconId.SHIELD)
            .badge(modalCounterBadge)
            .control(openModalBtn);

        SettingGroupCard overlaysCard = Ui.settingGroup("Overlays & Popovers")
            .id("gallery-card-overlays")
            .subtitle("Hosted cleanly on UiRoot's OverlayHost strata")
            .row(rowFlyout, rowModal);

        searchableRows.add(new IndexedRow(Section.OVERLAYS, rowFlyout, overlaysCard, "anchored flyout popover card menu"));
        searchableRows.add(new IndexedRow(Section.OVERLAYS, rowModal, overlaysCard, "modal dialog scrim focus trap confirm"));

        // --- Top InfoBar ---
        InfoBar infoBar = Ui.infoBar(
            InfoBar.Tone.INFO,
            "Desktop Widget Library V1",
            "Every control resolves 100% of colors from UiTheme tokens — toggle Light/Dark or High Contrast live."
        )
            .id("gallery-infobar")
            .action("Boost Progress", () -> {
                double next = state.progressValue().get() + 0.12;
                if (next > 1.0) {
                    next = 0.16;
                }
                state.progressValue().set(next);
                determinateBar.progress(next);
            })
            .onClose(() -> state.infoBarVisible().set(false));
        infoBar.visible(state.infoBarVisible().get());

        // --- Empty state views ---
        Box cardsContainer = Ui.column()
            .id("gallery-cards-container")
            .widthPercent(1f)
            .shrink(0f)
            .gap(18f)
            .children(inputsCard, selectionCard, feedbackCard, overlaysCard);

        Runnable[] syncVisibilityRef = new Runnable[1];
        Box tabEmptyPreview = Ui.column()
            .id("gallery-tab-empty")
            .widthPercent(1f)
            .shrink(0f)
            .children(
                Ui.settingGroup("Empty State Component")
                    .row(
                        Ui.emptyState(
                            IconId.FOLDER_OPEN,
                            "No Saved Presets Yet",
                            "Create a preset to reuse your favorite graphics, audio, and keybind profiles."
                        ).framed(false).action("Return to Controls", () -> {
                            state.activeTab().set("overview");
                            UiRoot r = root.root();
                            if (r != null && r.findById("gallery-tabs") instanceof TabStrip<?> rawTabs) {
                                @SuppressWarnings("unchecked")
                                TabStrip<String> tabs = (TabStrip<String>) rawTabs;
                                tabs.select("overview");
                            }
                            if (syncVisibilityRef[0] != null) {
                                syncVisibilityRef[0].run();
                            }
                        })
                    )
            );
        tabEmptyPreview.visible("empty".equals(state.activeTab().get()));

        EmptyState searchEmpty = Ui.emptyState(
            IconId.SEARCH,
            "No Matching Controls",
            "Try searching for slider, combobox, keybind, toggle, modal, or flyout."
        ).id("gallery-search-empty");
        searchEmpty.visible(false);

        // --- Filter / Section visibility coordinator ---
        Runnable syncVisibility = () -> {
            String query = state.filterQuery().get().trim().toLowerCase(Locale.ROOT);
            Section section = state.activeSection().get();
            boolean showEmptyTab = "empty".equals(state.activeTab().get());

            tabEmptyPreview.visible(showEmptyTab);
            if (showEmptyTab) {
                cardsContainer.visible(false);
                searchEmpty.visible(false);
                return;
            }

            cardsContainer.visible(true);
            int totalMatches = 0;
            List<SettingGroupCard> cards = List.of(inputsCard, selectionCard, feedbackCard, overlaysCard);
            for (SettingGroupCard card : cards) {
                int cardMatches = 0;
                for (IndexedRow entry : searchableRows) {
                    if (entry.card != card) {
                        continue;
                    }
                    boolean sectionOk = section == Section.ALL || section == entry.section;
                    boolean queryOk = query.isEmpty() || entry.keywords.contains(query);
                    boolean visible = sectionOk && queryOk;
                    entry.row.visible(visible);
                    entry.row.highlighted(!query.isEmpty() && visible);
                    if (visible) {
                        cardMatches++;
                        totalMatches++;
                    }
                }
                card.visible(cardMatches > 0);
            }
            searchEmpty.visible(totalMatches == 0);
        };
        syncVisibilityRef[0] = syncVisibility;

        TextInput globalSearch = Ui.searchBox("Search widgets…")
            .id("gallery-search")
            .frosted(true)
            .text(state.filterQuery().get())
            .shortcutHint("Ctrl+F")
            .width(compact ? 210f : 280f)
            .onChange(q -> {
                state.filterQuery().set(q);
                syncVisibility.run();
            });

        searchEmpty.action("Clear Search", () -> {
            globalSearch.clear();
            state.filterQuery().set("");
            syncVisibility.run();
        });

        TabStrip<String> tabStrip = Ui.tabStrip(
            List.of(
                TabStrip.Tab.of("overview", "All Components", IconId.SLIDERS),
                TabStrip.Tab.of("empty", "Empty State Preview", IconId.FOLDER_OPEN)
            ),
            state.activeTab().get()
        )
            .id("gallery-tabs")
            .onSelect(tab -> {
                state.activeTab().set(tab);
                syncVisibility.run();
            });

        NavRail<Section> navRail = Ui.navRail(
            List.of(
                NavRail.Item.of(Section.ALL, "All Controls", IconId.GRID, "15", Badge.Tone.ACCENT),
                NavRail.Item.of(Section.INPUTS, "Text & Input", IconId.EDIT, "3", Badge.Tone.NEUTRAL),
                NavRail.Item.of(Section.SELECTION, "Selection & Range", IconId.SLIDERS, "6", Badge.Tone.NEUTRAL),
                NavRail.Item.of(Section.FEEDBACK, "Status & Media", IconId.INFO, "4", Badge.Tone.INFO),
                NavRail.Item.of(Section.OVERLAYS, "Overlays & Popups", IconId.LAYOUT, "2", Badge.Tone.NEUTRAL)
            ),
            state.activeSection().get()
        )
            .id("gallery-nav")
            .frameless(true)
            .width(compact ? 196f : 232f)
            .padding(4f, 12f, 4f, 16f)
            .heightPercent(1f)
            .onSelect(sec -> {
                state.activeSection().set(sec);
                state.activeTab().set("overview");
                tabStrip.select("overview");
                syncVisibility.run();
            });

        // --- Frameless Floating Editorial Header ---
        boolean dark = state.themeMode().get() == ThemeMode.DARK;
        EditorialButton themeButton = EditorialHeader.createThemeToggle(
            "gallery-theme-toggle",
            dark,
            dark ? "Switch to Light theme" : "Switch to Dark theme",
            state::invokeToggleTheme
        );

        Box headerBar = EditorialHeader.builder("Desktop Widget Gallery")
            .id("gallery-header")
            .titleId("gallery-title")
            .eyebrow("RODEL UI · DESIGN SYSTEM")
            .badge(Ui.badge("v0.2 SDK", Badge.Tone.ACCENT))
            .viewport(logicalWidth, logicalHeight)
            .backButton("gallery-back", "Back", state::invokeBack)
            .rightContent(globalSearch, themeButton)
            .build();

        Box scrollContent = Ui.column()
            .widthPercent(1f)
            .maxWidth(960f)
            .shrink(0f)
            .gap(18f)
            .children(infoBar, tabStrip, cardsContainer, tabEmptyPreview, searchEmpty);

        Box scrollWrapper = Ui.column()
            .widthPercent(1f)
            .shrink(0f)
            .alignItems(FlexAlign.CENTER)
            .padding(0f, 12f, compact ? 4f : 12f, 28f)
            .children(scrollContent);

        ScrollArea contentScroll = Ui.scrollArea()
            .id("gallery-scroll")
            .grow(1f)
            .minWidth(0f)
            .heightPercent(1f)
            .children(scrollWrapper);

        Box bodyRow = Ui.row()
            .id("gallery-body")
            .widthPercent(1f)
            .grow(1f)
            .minHeight(0f)
            .padding(outerH, 0f, outerH, 0f)
            .gap(compact ? 16f : 28f)
            .children(navRail, contentScroll);

        Box layout = Ui.column()
            .id("gallery-layout")
            .fillSize()
            .children(headerBar, bodyRow);

        syncVisibility.run();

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
        ScreenMotion.playBackdropCurtain(root.findById("gallery-backdrop"), snap || preserveBackdropCurtain);
        ScreenMotion.playWorkbenchEntrance(
            motion,
            root.findById("gallery-header"),
            root.findById("gallery-nav"),
            root.findById("gallery-scroll"),
            snap
        );
    }

    private record IndexedRow(Section section, SettingRow row, SettingGroupCard card, String keywords) {}
}
