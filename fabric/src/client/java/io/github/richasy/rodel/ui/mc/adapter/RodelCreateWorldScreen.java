package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.NavRail;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.common.LivingBackdropNode;
import io.github.richasy.rodel.ui.screens.worlds.CreateWorldSection;
import io.github.richasy.rodel.ui.screens.worlds.CreateWorldState;
import io.github.richasy.rodel.ui.screens.worlds.CreateWorldStrings;
import io.github.richasy.rodel.ui.screens.worlds.CreateWorldView;
import io.github.richasy.rodel.ui.screens.worlds.GameRuleEntryModel;
import io.github.richasy.rodel.ui.screens.worlds.ModOptionEntryModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractStringWidget;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldCallback;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.PresetEditor;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationGameRulesScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;

/**
 * Living Game UI Create World Workbench extending {@link CreateWorldScreen} so
 * Minecraft's {@link PresetEditor}, {@link WorldCreationGameRulesScreen}, {@code PackSelectionScreen},
 * {@code ExperimentsScreen}, {@code WorldOpenFlows.confirmWorldCreation}, and third-party mods
 * (including Mixins injecting switches/buttons into vanilla {@code GameTab}, {@code WorldTab}, or
 * {@code MoreTab}) remain 100% natively compatible without rendering vanilla's 3-tab UI.
 */
public final class RodelCreateWorldScreen extends CreateWorldScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");
    private static boolean pendingPreserveFullscreenBlur;

    private final RodelScreenHost host = new RodelScreenHost();
    private final Map<String, WorldCreationUiState.WorldTypeEntry> worldTypesById = new LinkedHashMap<>();
    private final List<ModOptionEntryModel> harvestedModOptions = new ArrayList<>();

    private final Screen originScreen;
    private final boolean preserveBackdropCurtain;
    private CreateWorldState state;
    private boolean shadowTabsHarvested;
    private boolean syncingFromUiState;
    private boolean playedEntrance;

    private RodelCreateWorldScreen(
        Minecraft minecraft,
        Runnable onClose,
        WorldCreationContext settings,
        Optional<ResourceKey<WorldPreset>> preset,
        OptionalLong seed,
        CreateWorldCallback createWorldCallback,
        Screen originScreen,
        boolean preserveBackdropCurtain
    ) {
        super(minecraft, onClose, settings, preset, seed, createWorldCallback);
        this.originScreen = originScreen;
        this.preserveBackdropCurtain = preserveBackdropCurtain;
    }

    /**
     * Marks the upcoming Create World open as originating from an already full-screen blurred
     * workbench (such as {@link RodelSelectWorldScreen}) so the progressive blur curtain stays
     * continuously expanded with zero unblur-reblur flash.
     */
    public static void preserveFullscreenBlurOnNextOpen() {
        pendingPreserveFullscreenBlur = true;
    }

    /**
     * Opens a fresh Create World flow using Minecraft's native {@link CreateWorldScreen#openFresh}
     * bootstrap, which routes through {@code GuiMixin} into {@link #fromVanilla}.
     */
    public static void openFresh(Minecraft minecraft, Runnable onClose) {
        CreateWorldScreen.openFresh(minecraft, onClose);
    }

    /**
     * Wraps a freshly constructed vanilla {@link CreateWorldScreen} (from {@code openFresh} or
     * {@code createFromExisting}) while preserving its complete {@link WorldCreationContext},
     * recreated flags, temp datapack directory, callback, and {@link WorldCreationUiState}.
     */
    public static RodelCreateWorldScreen fromVanilla(Minecraft minecraft, CreateWorldScreen vanilla) {
        WorldCreationUiState src = vanilla.getUiState();
        WorldCreationUiState.WorldTypeEntry srcType = src.getWorldType();
        Optional<ResourceKey<WorldPreset>> presetKey = (srcType != null && srcType.preset() != null)
            ? srcType.preset().unwrapKey()
            : Optional.empty();
        OptionalLong initialSeed = src.getSeed().isEmpty()
            ? OptionalLong.empty()
            : WorldOptions.parseSeed(src.getSeed());

        Screen previousScreen = minecraft != null ? minecraft.gui.screen() : null;
        boolean preserveBlur = pendingPreserveFullscreenBlur || previousScreen instanceof RodelSelectWorldScreen;
        pendingPreserveFullscreenBlur = false;

        RodelCreateWorldScreen screen = new RodelCreateWorldScreen(
            minecraft,
            vanilla.onClose,
            src.getSettings(),
            presetKey,
            initialSeed,
            vanilla.createWorldCallback,
            previousScreen,
            preserveBlur
        );
        screen.recreated = vanilla.recreated;
        screen.tempDataPackDir = vanilla.tempDataPackDir;

        WorldCreationUiState dst = screen.getUiState();
        dst.setName(src.getName());
        dst.setGameMode(src.getGameMode());
        dst.setDifficulty(src.getDifficulty());
        if (vanilla.recreated || src.isAllowCommands() != dst.isAllowCommands()) {
            dst.setAllowCommands(src.isAllowCommands());
        }
        if (!src.getSeed().equals(dst.getSeed())) {
            dst.setSeed(src.getSeed());
        }
        dst.setGenerateStructures(src.isGenerateStructures());
        dst.setBonusChest(src.isBonusChest());
        dst.setGameRules(src.getGameRules());
        return screen;
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public CreateWorldState state() {
        return state;
    }

    public void setThemeMode(ThemeMode mode) {
        if (mode != ThemeMode.LIGHT && mode != ThemeMode.DARK) {
            return;
        }
        RodelUiConfig cfg = RodelUiConfig.get();
        cfg.setThemeMode(mode);
        saveConfigQuietly(cfg);
        if (state != null) {
            state.themeMode().set(mode);
        }
        host.transitionTheme(host.resolveTheme(minecraft, mode));
        if (state != null) {
            state.syncView();
        }
    }

    public void toggleTheme() {
        ThemeMode cur = state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();
        setThemeMode(cur == ThemeMode.DARK ? ThemeMode.LIGHT : ThemeMode.DARK);
    }

    public void selectSection(CreateWorldSection section) {
        if (state == null || section == null) {
            return;
        }
        state.activeSection().set(section);
        if (uiRoot().findById("create-world-nav") instanceof NavRail<?> rawNav) {
            @SuppressWarnings("unchecked")
            NavRail<CreateWorldSection> nav = (NavRail<CreateWorldSection>) rawNav;
            nav.select(section);
        }
        if (uiRoot().findById("create-world-scroll") instanceof ScrollArea scroll) {
            scroll.setScrollY(0f);
        }
        state.syncView();
    }

    private ThemeMode preferredThemeMode() {
        return state != null ? state.themeMode().get() : RodelUiConfig.get().preferredThemeMode();
    }

    private boolean isHighContrast() {
        return RodelScreenHost.isHighContrast(minecraft);
    }

    @Override
    protected void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        harvestShadowTabModOptionsOnce();

        ThemeMode currentTheme = preferredThemeMode();
        CreateWorldSection preservedSection = state != null ? state.activeSection().get() : CreateWorldSection.GENERAL;
        String preservedRuleCat = state != null ? state.ruleCategoryFilter().get() : CreateWorldState.RULE_CATEGORY_ALL;
        String preservedRuleQuery = state != null ? state.ruleFilterQuery().get() : "";

        // Rebuild state on init so returning from Experiments or Data Packs picks up newly available GameRules.
        state = buildState(currentTheme);
        state.activeSection().set(preservedSection);
        state.ruleCategoryFilter().set(preservedRuleCat);
        state.ruleFilterQuery().set(preservedRuleQuery);

        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = CreateWorldView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, currentTheme), w, h);
        if (!playedEntrance) {
            playedEntrance = true;
            CreateWorldView.playEntrance(tree, host.uiRoot().motion(), isHighContrast(), preserveBackdropCurtain);
        }
    }

    /**
     * Headlessly instantiates Minecraft's vanilla {@code GameTab}, {@code WorldTab}, and
     * {@code MoreTab} once per screen lifecycle so third-party Fabric Mixins injecting switches,
     * cycle buttons, or action buttons (e.g. WorldReroll's "Spawn near a village") execute
     * natively against {@link #getUiState()} and project seamlessly as Rodel UI floating cards.
     */
    private void harvestShadowTabModOptionsOnce() {
        if (shadowTabsHarvested) {
            return;
        }
        shadowTabsHarvested = true;
        harvestedModOptions.clear();

        Set<String> gameTabVanilla = Set.of(
            tr("selectWorld.gameMode"),
            tr("options.difficulty"),
            tr("selectWorld.allowCommands"),
            tr("selectWorld.experiments")
        );
        Set<String> worldTabVanilla = Set.of(
            tr("selectWorld.mapType"),
            tr("selectWorld.customizeType"),
            tr("selectWorld.mapFeatures"),
            tr("selectWorld.bonusItems")
        );
        Set<String> moreTabVanilla = Set.of(
            tr("selectWorld.gameRules"),
            tr("selectWorld.experiments"),
            tr("selectWorld.dataPacks")
        );

        harvestFromShadowTab(CreateWorldSection.GENERAL, "game", gameTabVanilla, () -> this.new GameTab());
        harvestFromShadowTab(CreateWorldSection.WORLD, "world", worldTabVanilla, () -> this.new WorldTab());
        harvestFromShadowTab(CreateWorldSection.MORE, "more", moreTabVanilla, () -> this.new MoreTab());

        // Register our ViewModel sync listener STRICTLY AFTER shadow tabs so vanilla/mod
        // SwitchGrid.refreshStates() listeners update button.active/value BEFORE we sync the UI.
        getUiState().addListener(this::syncFromUiState);
        getUiState().onChanged();

        if (!harvestedModOptions.isEmpty()) {
            LOGGER.info("Projected {} mod-injected CreateWorld options into Rodel UI", harvestedModOptions.size());
        }
    }

    private void harvestFromShadowTab(
        CreateWorldSection section,
        String idPrefix,
        Set<String> vanillaLabels,
        java.util.function.Supplier<Tab> tabFactory
    ) {
        Tab tab;
        try {
            tab = tabFactory.get();
        } catch (Throwable t) {
            LOGGER.warn("Failed to probe shadow CreateWorldScreen {} tab for mod options", idPrefix, t);
            return;
        }
        List<AbstractWidget> widgets = new ArrayList<>();
        tab.visitChildren(widgets::add);

        int modIndex = 0;
        for (int i = 0; i < widgets.size(); i++) {
            AbstractWidget widget = widgets.get(i);
            if (widget instanceof EditBox || widget instanceof AbstractStringWidget) {
                continue;
            }
            if (widget instanceof CycleButton<?> rawCycle) {
                String title = resolveCycleTitle(rawCycle, widgets, i);
                if (title.isBlank() || vanillaLabels.contains(title)) {
                    continue;
                }
                String desc = resolveWidgetDescription(rawCycle, widgets, i);
                String optId = "mod_" + idPrefix + "_" + (modIndex++);
                ModOptionEntryModel projected = projectCycleButton(optId, section, title, desc, rawCycle);
                if (projected != null) {
                    harvestedModOptions.add(projected);
                }
            } else if (widget instanceof Button rawButton) {
                String title = rawButton.getMessage() != null ? rawButton.getMessage().getString().strip() : "";
                if (title.isBlank() || vanillaLabels.contains(title)) {
                    continue;
                }
                String desc = resolveWidgetDescription(rawButton, widgets, i);
                String optId = "mod_" + idPrefix + "_" + (modIndex++);
                harvestedModOptions.add(ModOptionEntryModel.action(
                    optId,
                    section,
                    RodelBackdropScreen.cleanCaption(title),
                    desc,
                    () -> rawButton.active,
                    () -> {
                        String msg = rawButton.getMessage() != null ? rawButton.getMessage().getString().strip() : "";
                        return msg.isEmpty() ? tr("rodel_ui.create_world.advanced.configure") : RodelBackdropScreen.cleanCaption(msg);
                    },
                    () -> {
                        if (rawButton.active && rawButton.onPress != null) {
                            rawButton.onPress.onPress(rawButton);
                        }
                    }
                ));
            }
        }
    }

    private static String resolveCycleTitle(CycleButton<?> cycle, List<AbstractWidget> widgets, int index) {
        String ownName = cycle.name != null ? cycle.name.getString().strip() : "";
        if (!ownName.isBlank()) {
            return ownName;
        }
        if (index > 0 && widgets.get(index - 1) instanceof StringWidget labelWidget) {
            String prev = labelWidget.getMessage() != null ? labelWidget.getMessage().getString().strip() : "";
            if (!prev.isBlank()) {
                return prev;
            }
        }
        return cycle.getMessage() != null ? cycle.getMessage().getString().strip() : "";
    }

    private static String resolveWidgetDescription(AbstractWidget widget, List<AbstractWidget> widgets, int index) {
        if (index + 1 < widgets.size() && widgets.get(index + 1) instanceof MultiLineTextWidget infoWidget) {
            String info = infoWidget.getMessage() != null ? infoWidget.getMessage().getString().strip() : "";
            if (!info.isBlank()) {
                return info;
            }
        }
        Tooltip holderTip = widget.tooltip != null ? widget.tooltip.get() : null;
        if (holderTip != null && holderTip.message != null) {
            String tipText = holderTip.message.getString().strip();
            if (!tipText.isBlank()) {
                return tipText;
            }
        }
        if (widget instanceof CycleButton<?> cycle) {
            String supplied = queryCycleTooltip(cycle);
            if (supplied != null && !supplied.isBlank()) {
                return supplied;
            }
        }
        return null;
    }

    private static <T> String queryCycleTooltip(CycleButton<T> cycle) {
        if (cycle.tooltipSupplier == null) {
            return null;
        }
        try {
            Tooltip tip = cycle.tooltipSupplier.apply(cycle.getValue());
            if (tip != null && tip.message != null) {
                return tip.message.getString().strip();
            }
        } catch (Throwable ignored) {
            // Ignore optional tooltip supplier failures.
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static <T> ModOptionEntryModel projectCycleButton(
        String id,
        CreateWorldSection section,
        String title,
        String description,
        CycleButton<T> cycle
    ) {
        T current = cycle.getValue();
        if (current instanceof Boolean) {
            CycleButton<Boolean> boolBtn = (CycleButton<Boolean>) cycle;
            return ModOptionEntryModel.toggle(
                id,
                section,
                title,
                description,
                () -> boolBtn.active,
                () -> Boolean.TRUE.equals(boolBtn.getValue()),
                val -> {
                    if (!boolBtn.active) {
                        return;
                    }
                    boolBtn.setValue(val);
                    if (boolBtn.onValueChange != null) {
                        boolBtn.onValueChange.onValueChange(boolBtn, val);
                    }
                }
            );
        }

        List<T> allValues = cycle.values != null ? cycle.values.getSelectedList() : List.of();
        if (allValues.isEmpty()) {
            return null;
        }
        List<String> optionLabels = new ArrayList<>(allValues.size());
        for (T val : allValues) {
            Component comp = cycle.valueStringifier != null ? cycle.valueStringifier.apply(val) : null;
            optionLabels.add(comp != null ? comp.getString() : String.valueOf(val));
        }
        return ModOptionEntryModel.cycle(
            id,
            section,
            title,
            description,
            () -> cycle.active,
            optionLabels,
            () -> {
                int idx = allValues.indexOf(cycle.getValue());
                return Math.max(0, idx);
            },
            idx -> {
                if (!cycle.active || idx < 0 || idx >= allValues.size()) {
                    return;
                }
                T chosen = allValues.get(idx);
                cycle.setValue(chosen);
                if (cycle.onValueChange != null) {
                    cycle.onValueChange.onValueChange(cycle, chosen);
                }
            }
        );
    }

    @Override
    public void repositionElements() {
        // Resize recalculation is handled automatically inside RodelScreenHost.render(...).
    }

    @Override
    protected void extractMenuBackground(GuiGraphicsExtractor graphics) {
        if (isHighContrast()) {
            graphics.fill(0, 0, width, height, RodelThemes.HIGH_CONTRAST.surface());
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (isHighContrast()) {
            graphics.fill(0, 0, width, height, RodelThemes.HIGH_CONTRAST.surface());
            return;
        }
        if (minecraft != null && minecraft.level == null) {
            if (RodelUiConfig.get().useStylizedBackdrop() && StylizedBackdropRenderer.isAvailable()) {
                RodelBackdropScreen.requestLivingStylizedBackdrop(
                    host,
                    mouseX,
                    mouseY,
                    width,
                    height,
                    preferredThemeMode() == ThemeMode.LIGHT
                );
            } else {
                extractPanorama(graphics, partialTick);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredThemeMode(),
            this::inspectorTelemetry,
            (w, h) -> CreateWorldView.compose(state, w, h)
        );
    }

    @Override
    public void clearFocus() {
        host.clearFocus();
        super.clearFocus();
    }

    @Override
    public void removed() {
        host.onRemoved(minecraft);
        super.removed();
    }

    @Override
    public void onClose() {
        float curtain = host.uiRoot().findById("create-world-backdrop") instanceof LivingBackdropNode backdrop
            ? backdrop.curtainProgress()
            : 1f;
        if (originScreen instanceof RodelTitleScreen titleScreen) {
            titleScreen.prepareReturnFromFullscreenBlur(curtain);
        } else if (originScreen instanceof RodelPauseScreen pauseScreen) {
            pauseScreen.prepareReturnFromFullscreenBlur(curtain);
        }
        super.onClose();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return host.mouseClicked(event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return host.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return host.mouseDragged(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return host.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (host.keyPressed(event)) {
            return true;
        }
        if (event.isEscape() && shouldCloseOnEsc()) {
            onClose();
            return true;
        }
        if (!host.capturesTextInput() && event.isConfirmation() && state != null && state.canCreateWorld()) {
            onCreate();
            return true;
        }
        return false;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        return host.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return host.charTyped(event);
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        return host.preeditUpdated(event);
    }

    @Override
    public boolean capturesInput() {
        return host.capturesTextInput();
    }

    @Override
    public boolean isInputCaptured() {
        return host.capturesTextInput() || super.isInputCaptured();
    }

    private String inspectorTelemetry() {
        WorldCreationUiState ui = getUiState();
        return "RodelCreateWorldScreen · Mode: " + ui.getGameMode()
            + " · Folder: " + ui.getTargetFolder()
            + " · Theme: " + preferredThemeMode();
    }

    private CreateWorldState buildState(ThemeMode themeMode) {
        WorldCreationUiState ui = getUiState();
        List<CreateWorldState.WorldTypeOption> worldTypes = collectWorldTypes(ui);
        String activeTypeId = resolveWorldTypeId(ui.getWorldType());
        int packCount = countActiveDataPacks(ui);
        CreateWorldStrings strings = buildLocalizedStrings();
        List<GameRuleEntryModel> gameRules = buildGameRuleEntries(ui, strings.rulesInvalidInteger());

        return new CreateWorldState(
            ui.getName(),
            ui.getTargetFolder(),
            toModeId(ui.getGameMode()),
            toDifficultyId(ui.getDifficulty()),
            ui.isAllowCommands(),
            ui.getSeed(),
            activeTypeId,
            worldTypes,
            ui.getPresetEditor() != null,
            ui.isGenerateStructures(),
            ui.isBonusChest(),
            ui.isHardcore(),
            ui.isDebug(),
            packCount,
            true,
            gameRules,
            harvestedModOptions,
            themeMode,
            this::applyWorldName,
            this::applyGameMode,
            this::applyDifficulty,
            this::applyAllowCommands,
            this::applySeed,
            this::applyWorldType,
            this::applyGenerateStructures,
            this::applyBonusChest,
            this::onClose,
            this::toggleTheme,
            this::openPresetCustomizer,
            this::openGameRules,
            this::resetAllGameRules,
            this::openDataPacks,
            this::openExperiments,
            this::createWorldNow,
            strings
        );
    }

    private List<GameRuleEntryModel> buildGameRuleEntries(WorldCreationUiState ui, String invalidIntMessage) {
        GameRules rules = ui.getGameRules();
        List<GameRule<?>> rawRules = rules.availableRules().toList();
        List<GameRuleCategory> categoryOrder = List.of(
            GameRuleCategory.PLAYER,
            GameRuleCategory.MOBS,
            GameRuleCategory.SPAWNING,
            GameRuleCategory.DROPS,
            GameRuleCategory.UPDATES,
            GameRuleCategory.CHAT,
            GameRuleCategory.MISC
        );

        List<GameRule<?>> sorted = new ArrayList<>(rawRules);
        sorted.sort(Comparator
            .<GameRule<?>>comparingInt(r -> {
                int idx = categoryOrder.indexOf(r.category());
                return idx >= 0 ? idx : categoryOrder.size();
            })
            .thenComparing(r -> r.category().id().toString())
            .thenComparing(r -> tr(r.getDescriptionId()))
        );

        List<GameRuleEntryModel> entries = new ArrayList<>(sorted.size());
        for (GameRule<?> raw : sorted) {
            String id = raw.id();
            String catId = raw.category().id().toString();
            String catLabel = raw.category().label().getString();
            String descKey = raw.getDescriptionId();
            String title = tr(descKey);
            String descTextKey = descKey + ".description";
            String desc = Language.getInstance().has(descTextKey) ? tr(descTextKey) : null;
            boolean featured = raw == GameRules.KEEP_INVENTORY
                || raw == GameRules.MOB_GRIEFING
                || raw == GameRules.ADVANCE_TIME;
            String keywords = id + " " + descKey + " " + catLabel + " " + title + (desc != null ? (" " + desc) : "");

            if (raw.gameRuleType() == GameRuleType.BOOL) {
                @SuppressWarnings("unchecked")
                GameRule<Boolean> boolRule = (GameRule<Boolean>) raw;
                boolean defVal = Boolean.TRUE.equals(boolRule.defaultValue());
                entries.add(GameRuleEntryModel.boolRule(
                    id,
                    catId,
                    catLabel,
                    title,
                    desc,
                    featured,
                    defVal,
                    () -> Boolean.TRUE.equals(getUiState().getGameRules().get(boolRule)),
                    val -> {
                        getUiState().getGameRules().set(boolRule, val, null);
                        getUiState().onChanged();
                    },
                    () -> Objects.equals(getUiState().getGameRules().get(boolRule), boolRule.defaultValue()),
                    () -> {
                        getUiState().getGameRules().set(boolRule, boolRule.defaultValue(), null);
                        getUiState().onChanged();
                    },
                    keywords
                ));
            } else if (raw.gameRuleType() == GameRuleType.INT) {
                @SuppressWarnings("unchecked")
                GameRule<Integer> intRule = (GameRule<Integer>) raw;
                int defVal = intRule.defaultValue() != null ? intRule.defaultValue() : 0;
                entries.add(GameRuleEntryModel.intRule(
                    id,
                    catId,
                    catLabel,
                    title,
                    desc,
                    featured,
                    defVal,
                    () -> String.valueOf(getUiState().getGameRules().get(intRule)),
                    text -> {
                        if (text == null || text.isBlank()) {
                            return invalidIntMessage;
                        }
                        return intRule.deserialize(text.trim()).isSuccess() ? null : invalidIntMessage;
                    },
                    text -> intRule.deserialize(text.trim()).result().ifPresent(parsed -> {
                        getUiState().getGameRules().set(intRule, parsed, null);
                        getUiState().onChanged();
                    }),
                    () -> Objects.equals(getUiState().getGameRules().get(intRule), intRule.defaultValue()),
                    () -> {
                        getUiState().getGameRules().set(intRule, intRule.defaultValue(), null);
                        getUiState().onChanged();
                    },
                    keywords
                ));
            }
        }
        return List.copyOf(entries);
    }

    private void resetAllGameRules() {
        GameRules rules = getUiState().getGameRules();
        for (GameRule<?> raw : rules.availableRules().toList()) {
            resetSingleRule(rules, raw);
        }
        getUiState().onChanged();
    }

    private static <T> void resetSingleRule(GameRules rules, GameRule<T> rule) {
        rules.set(rule, rule.defaultValue(), null);
    }

    private void syncFromUiState(WorldCreationUiState ui) {
        if (state == null || syncingFromUiState) {
            return;
        }
        syncingFromUiState = true;
        try {
            List<CreateWorldState.WorldTypeOption> options = collectWorldTypes(ui);
            state.worldName().set(ui.getName());
            state.targetFolder().set(ui.getTargetFolder());
            state.gameMode().set(toModeId(ui.getGameMode()));
            state.difficulty().set(toDifficultyId(ui.getDifficulty()));
            state.allowCommands().set(ui.isAllowCommands());
            state.seed().set(ui.getSeed());
            state.worldTypes().set(options);
            state.worldTypeId().set(resolveWorldTypeId(ui.getWorldType()));
            state.hasPresetCustomizer().set(ui.getPresetEditor() != null);
            state.generateStructures().set(ui.isGenerateStructures());
            state.bonusChest().set(ui.isBonusChest());
            state.hardcoreLocked().set(ui.isHardcore());
            state.debugMode().set(ui.isDebug());
            state.dataPackCount().set(countActiveDataPacks(ui));
            state.syncView();
        } finally {
            syncingFromUiState = false;
        }
    }

    private void applyWorldName(String name) {
        if (syncingFromUiState) {
            return;
        }
        getUiState().setName(name);
    }

    private void applyGameMode(String modeId) {
        if (syncingFromUiState) {
            return;
        }
        WorldCreationUiState.SelectedGameMode mode = switch (modeId) {
            case CreateWorldState.MODE_HARDCORE -> WorldCreationUiState.SelectedGameMode.HARDCORE;
            case CreateWorldState.MODE_CREATIVE -> WorldCreationUiState.SelectedGameMode.CREATIVE;
            default -> WorldCreationUiState.SelectedGameMode.SURVIVAL;
        };
        getUiState().setGameMode(mode);
    }

    private void applyDifficulty(String difficultyId) {
        if (syncingFromUiState) {
            return;
        }
        Difficulty diff = switch (difficultyId) {
            case CreateWorldState.DIFFICULTY_PEACEFUL -> Difficulty.PEACEFUL;
            case CreateWorldState.DIFFICULTY_EASY -> Difficulty.EASY;
            case CreateWorldState.DIFFICULTY_HARD -> Difficulty.HARD;
            default -> Difficulty.NORMAL;
        };
        getUiState().setDifficulty(diff);
    }

    private void applyAllowCommands(boolean allowed) {
        if (syncingFromUiState) {
            return;
        }
        getUiState().setAllowCommands(allowed);
    }

    private void applySeed(String seed) {
        if (syncingFromUiState) {
            return;
        }
        getUiState().setSeed(seed);
    }

    private void applyWorldType(String typeId) {
        if (syncingFromUiState) {
            return;
        }
        WorldCreationUiState.WorldTypeEntry entry = worldTypesById.get(typeId);
        if (entry != null) {
            getUiState().setWorldType(entry);
        }
    }

    private void applyGenerateStructures(boolean generate) {
        if (syncingFromUiState) {
            return;
        }
        getUiState().setGenerateStructures(generate);
    }

    private void applyBonusChest(boolean bonus) {
        if (syncingFromUiState) {
            return;
        }
        getUiState().setBonusChest(bonus);
    }

    private void openPresetCustomizer() {
        if (minecraft == null) {
            return;
        }
        WorldCreationUiState ui = getUiState();
        PresetEditor editor = ui.getPresetEditor();
        if (editor != null) {
            minecraft.gui.setScreen(editor.createEditScreen(this, ui.getSettings()));
        }
    }

    private void openGameRules() {
        if (minecraft == null) {
            return;
        }
        WorldCreationUiState ui = getUiState();
        minecraft.gui.setScreen(new WorldCreationGameRulesScreen(
            ui.getGameRules().copy(ui.getSettings().dataConfiguration().enabledFeatures()),
            opt -> {
                minecraft.gui.setScreen(this);
                opt.ifPresent(ui::setGameRules);
            }
        ));
    }

    private void openDataPacks() {
        WorldDataConfiguration dataConfig = getUiState().getSettings().dataConfiguration();
        openDataPackSelectionScreen(dataConfig);
    }

    private void openExperiments() {
        WorldDataConfiguration dataConfig = getUiState().getSettings().dataConfiguration();
        openExperimentsScreen(dataConfig);
    }

    private void createWorldNow() {
        if (state != null && state.canCreateWorld()) {
            onCreate();
        }
    }

    private List<CreateWorldState.WorldTypeOption> collectWorldTypes(WorldCreationUiState ui) {
        worldTypesById.clear();
        List<CreateWorldState.WorldTypeOption> options = new ArrayList<>();
        List<WorldCreationUiState.WorldTypeEntry> rawList = ui.getNormalPresetList();
        if (rawList.isEmpty()) {
            rawList = ui.getAltPresetList();
        }
        for (WorldCreationUiState.WorldTypeEntry entry : rawList) {
            addWorldTypeOption(ui, entry, options);
        }
        WorldCreationUiState.WorldTypeEntry active = ui.getWorldType();
        if (active != null && !worldTypesById.containsKey(resolveWorldTypeId(active))) {
            addWorldTypeOption(ui, active, options);
        }
        return List.copyOf(options);
    }

    private void addWorldTypeOption(
        WorldCreationUiState ui,
        WorldCreationUiState.WorldTypeEntry entry,
        List<CreateWorldState.WorldTypeOption> out
    ) {
        String id = resolveWorldTypeId(entry);
        if (worldTypesById.containsKey(id)) {
            return;
        }
        worldTypesById.put(id, entry);
        boolean isCurrent = Objects.equals(entry, ui.getWorldType());
        boolean hasCustomizer = (entry.preset() != null
            && (PresetEditor.EDITORS.containsKey(entry.preset().unwrapKey())
                || RodelUiExtensions.hasCustomPresetEditor(entry.preset())))
            || (isCurrent && ui.getPresetEditor() != null);
        out.add(new CreateWorldState.WorldTypeOption(
            id,
            entry.describePreset().getString(),
            hasCustomizer,
            entry.isAmplified()
        ));
    }

    private static String resolveWorldTypeId(WorldCreationUiState.WorldTypeEntry entry) {
        if (entry == null || entry.preset() == null) {
            return "custom";
        }
        return entry.preset()
            .unwrapKey()
            .map(key -> key.identifier().toString())
            .orElse("custom");
    }

    private static int countActiveDataPacks(WorldCreationUiState ui) {
        WorldDataConfiguration cfg = ui.getSettings().dataConfiguration();
        return cfg.dataPacks().getEnabled().size();
    }

    private static String toModeId(WorldCreationUiState.SelectedGameMode mode) {
        if (mode == null) {
            return CreateWorldState.MODE_SURVIVAL;
        }
        return switch (mode) {
            case HARDCORE -> CreateWorldState.MODE_HARDCORE;
            case CREATIVE -> CreateWorldState.MODE_CREATIVE;
            case DEBUG -> CreateWorldState.MODE_DEBUG;
            case SURVIVAL -> CreateWorldState.MODE_SURVIVAL;
        };
    }

    private static String toDifficultyId(Difficulty difficulty) {
        if (difficulty == null) {
            return CreateWorldState.DIFFICULTY_NORMAL;
        }
        return switch (difficulty) {
            case PEACEFUL -> CreateWorldState.DIFFICULTY_PEACEFUL;
            case EASY -> CreateWorldState.DIFFICULTY_EASY;
            case HARD -> CreateWorldState.DIFFICULTY_HARD;
            case NORMAL -> CreateWorldState.DIFFICULTY_NORMAL;
        };
    }

    private static CreateWorldStrings buildLocalizedStrings() {
        EnumMap<CreateWorldSection, String> sectionLabels = new EnumMap<>(CreateWorldSection.class);
        sectionLabels.put(CreateWorldSection.GENERAL, tr("rodel_ui.create_world.section.general"));
        sectionLabels.put(CreateWorldSection.WORLD, tr("rodel_ui.create_world.section.world"));
        sectionLabels.put(CreateWorldSection.RULES, tr("rodel_ui.create_world.section.rules"));
        sectionLabels.put(CreateWorldSection.MORE, tr("rodel_ui.create_world.section.more"));

        EnumMap<CreateWorldSection, String> sectionSubtitles = new EnumMap<>(CreateWorldSection.class);
        sectionSubtitles.put(CreateWorldSection.GENERAL, tr("rodel_ui.create_world.section.general.subtitle"));
        sectionSubtitles.put(CreateWorldSection.WORLD, tr("rodel_ui.create_world.section.world.subtitle"));
        sectionSubtitles.put(CreateWorldSection.RULES, tr("rodel_ui.create_world.section.rules.subtitle"));
        sectionSubtitles.put(CreateWorldSection.MORE, tr("rodel_ui.create_world.section.more.subtitle"));

        return new CreateWorldStrings(
            RodelBackdropScreen.cleanCaption(tr("selectWorld.create")),
            CommonComponents.GUI_BACK.getString(),
            tr("rodel_ui.worlds.folder_path"),
            tr("rodel_ui.theme.light"),
            tr("rodel_ui.theme.dark"),
            CommonComponents.OPTION_ON.getString(),
            CommonComponents.OPTION_OFF.getString(),
            tr("rodel_ui.create_world.group.identity"),
            tr("rodel_ui.create_world.group.gameplay_rules"),
            tr("rodel_ui.create_world.group.quick_rules"),
            tr("rodel_ui.create_world.quick_rules.view_all"),
            tr("selectWorld.enterName"),
            tr("selectWorld.newWorld"),
            tr("rodel_ui.worlds.rename.empty_error"),
            tr("selectWorld.gameMode"),
            tr("selectWorld.gameMode.survival"),
            tr("selectWorld.gameMode.hardcore"),
            tr("selectWorld.gameMode.creative"),
            tr("selectWorld.gameMode.debug"),
            tr("selectWorld.gameMode.survival.info"),
            tr("selectWorld.gameMode.hardcore.info"),
            tr("selectWorld.gameMode.creative.info"),
            tr("selectWorld.gameMode.debug.info"),
            tr("rodel_ui.create_world.debug_notice.title"),
            tr("options.difficulty"),
            tr("rodel_ui.create_world.difficulty.desc"),
            tr("rodel_ui.create_world.difficulty.hardcore_locked"),
            tr("options.difficulty.peaceful"),
            tr("options.difficulty.easy"),
            tr("options.difficulty.normal"),
            tr("options.difficulty.hard"),
            tr("selectWorld.allowCommands"),
            tr("selectWorld.allowCommands.info"),
            tr("rodel_ui.create_world.commands.hardcore_locked"),
            tr("rodel_ui.create_world.group.terrain_seed"),
            tr("rodel_ui.create_world.group.features"),
            tr("selectWorld.enterSeed"),
            tr("rodel_ui.create_world.seed.desc"),
            tr("selectWorld.seedInfo"),
            tr("rodel_ui.create_world.seed.random"),
            tr("rodel_ui.create_world.seed.generate_tooltip"),
            tr("rodel_ui.create_world.seed.copy_tooltip"),
            tr("rodel_ui.create_world.seed.copied_tooltip"),
            tr("selectWorld.mapType"),
            tr("rodel_ui.create_world.world_type.desc"),
            tr("selectWorld.customizeType"),
            tr("selectWorld.mapFeatures"),
            tr("selectWorld.mapFeatures.info"),
            tr("selectWorld.bonusItems"),
            tr("rodel_ui.create_world.bonus_chest.desc"),
            tr("rodel_ui.create_world.bonus_chest.hardcore_locked"),
            tr("rodel_ui.create_world.rules.all_categories"),
            tr("rodel_ui.create_world.rules.filter_placeholder"),
            tr("rodel_ui.create_world.rules.reset_all"),
            tr("rodel_ui.create_world.rules.reset_tooltip"),
            tr("rodel_ui.create_world.rules.modified"),
            tr("rodel_ui.create_world.rules.default_format"),
            tr("rodel_ui.create_world.rules.invalid_integer"),
            tr("rodel_ui.create_world.rules.no_results.title"),
            tr("rodel_ui.create_world.rules.no_results.desc"),
            tr("rodel_ui.create_world.rules.clear_filter"),
            tr("selectWorld.gameRules"),
            tr("rodel_ui.create_world.rules.legacy_desc"),
            tr("rodel_ui.create_world.group.extensions"),
            tr("selectWorld.dataPacks"),
            tr("rodel_ui.create_world.advanced.datapacks.desc"),
            tr("rodel_ui.create_world.summary.datapacks_count"),
            tr("selectWorld.experiments"),
            tr("rodel_ui.create_world.advanced.experiments.desc"),
            tr("rodel_ui.create_world.advanced.configure"),
            RodelBackdropScreen.cleanCaption(tr("selectWorld.create")),
            tr("rodel_ui.settings.combo.filter_placeholder"),
            sectionLabels,
            sectionSubtitles
        );
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static void saveConfigQuietly(RodelUiConfig cfg) {
        try {
            cfg.save();
        } catch (IOException e) {
            LOGGER.warn("Failed to persist Rodel UI config", e);
        }
    }
}
