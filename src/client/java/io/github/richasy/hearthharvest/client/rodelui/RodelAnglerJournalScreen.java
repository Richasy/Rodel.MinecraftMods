package io.github.richasy.hearthharvest.client.rodelui;

import io.github.richasy.hearthharvest.api.fishing.FishHabitat;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalData;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalService;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import io.github.richasy.hearthharvest.core.AnglerJournalCalculator;
import io.github.richasy.hearthharvest.core.AnglerJournalCalculator.SpeciesProgress;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.TabStrip;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.mc.api.RodelScreen;
import io.github.richasy.rodel.ui.mc.render.RodelItemSlotRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Rodel UI architectural Angler's Field Guide featuring Nautilus Spiral SDF ornamentation,
 * 8-category {@link TabStrip}, 4-stamp specimen progress cards, clue-gated tooltips, and Curios showcase.
 */
public final class RodelAnglerJournalScreen extends RodelScreen {
    private static final List<String> TRACKED_CURIOS = List.of(
        "hearthharvest:white_pearl",
        "hearthharvest:black_pearl",
        "hearthharvest:neptune_pearl",
        "hearthharvest:conch_shell",
        "hearthharvest:scallop_shell",
        "hearthharvest:nautilus_shard",
        "hearthharvest:brass_compass_relic",
        "hearthharvest:rusty_anchor_charm",
        "hearthharvest:shipwreck_pottery",
        "hearthharvest:glass_fishing_float"
    );

    private enum CategoryTab {
        ALL("hearthharvest.angler_journal.tab.all", null),
        FRESHWATER("hearthharvest.angler_journal.tab.fresh", FishHabitat.FRESHWATER),
        OCEAN("hearthharvest.angler_journal.tab.ocean", FishHabitat.OCEAN),
        COLD("hearthharvest.angler_journal.tab.cold", FishHabitat.COLD_SEA),
        CAVE("hearthharvest.angler_journal.tab.cave", FishHabitat.CAVE),
        NETHER("hearthharvest.angler_journal.tab.nether", FishHabitat.NETHER_LAVA),
        END("hearthharvest.angler_journal.tab.end", FishHabitat.END_VOID),
        CURIOS("hearthharvest.angler_journal.tab.curios", null);

        final String labelKey;
        final @Nullable FishHabitat habitat;

        CategoryTab(String labelKey, @Nullable FishHabitat habitat) {
            this.labelKey = labelKey;
            this.habitat = habitat;
        }
    }

    private record SpecimenBinding(UiNode<?> node, ItemStack icon, List<Component> tooltip, boolean renderIcon) {}

    private final Player player;
    private final List<SpecimenBinding> activeBindings = new ArrayList<>();
    private AnglerJournalData data = AnglerJournalData.EMPTY;
    private AnglerJournalCalculator.JournalSummary summary;
    private CategoryTab activeTab = CategoryTab.ALL;

    public RodelAnglerJournalScreen(Player player) {
        super(Component.translatable("item.hearthharvest.angler_journal"));
        this.player = player;
        refreshSnapshot();
    }

    private void refreshSnapshot() {
        data = AnglerJournalService.getData(player);
        summary = AnglerJournalService.summarize(player);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        activeBindings.clear();
        boolean compact = RodelHearthUi.isCompact(logicalWidth, logicalHeight);
        float panelW = Math.min(logicalWidth - 36f, compact ? 620f : 690f);
        float pad = compact ? 14f : 18f;

        Box headerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(8f)
            .children(
                Ui.icon(IconId.COMPASS).size(18f, 18f),
                Ui.label(title.getString())
                    .id("hh-angler-title")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(compact ? 17f : 19f)
                    .color(UiTheme::ink)
                    .shrink(1f)
                    .minWidth(0f),
                Ui.spacer(),
                Ui.badge(
                    RodelHearthUi.tr("hearthharvest.angler_journal.screen.milestone", summary.milestoneTier()),
                    summary.milestoneTier() >= 4 ? Badge.Tone.SUCCESS : Badge.Tone.ACCENT
                )
                    .id("hh-angler-tier-badge")
                    .icon(IconId.TROPHY),
                Ui.iconButton(IconId.CLOSE, CommonComponents.GUI_DONE.getString())
                    .id("hh-angler-close")
                    .flat(true)
                    .size(28f, 28f)
                    .onClick(this::onClose)
            );

        String statsStr = RodelHearthUi.tr(
            "hearthharvest.angler_journal.screen.stats",
            summary.speciesCaught(),
            summary.totalSpecies(),
            summary.totalStamps(),
            summary.maxStamps(),
            summary.curiosCollected(),
            summary.totalCurios()
        );
        double ratio = summary.totalSpecies() > 0
            ? Math.min(1.0, summary.speciesCaught() / (double) summary.totalSpecies())
            : 0.0;

        ProgressBar progressBar = Ui.progressBar(ratio)
            .id("hh-angler-progress")
            .widthPercent(1f)
            .barHeight(7f)
            .showPercentage(true);

        Box statsSection = Ui.column()
            .widthPercent(1f)
            .gap(5f)
            .children(
                Ui.label(statsStr).fontRole(FontRole.UI_SEMIBOLD).fontSize(12f).color(UiTheme::ink),
                progressBar
            );

        List<TabStrip.Tab<CategoryTab>> tabItems = new ArrayList<>();
        for (CategoryTab t : CategoryTab.values()) {
            tabItems.add(TabStrip.Tab.of(t, RodelHearthUi.tr(t.labelKey)));
        }
        TabStrip<CategoryTab> tabStrip = Ui.tabStrip(tabItems, activeTab)
            .id("hh-angler-tabs")
            .height(34f)
            .onSelect(selected -> {
                if (activeTab != selected) {
                    activeTab = selected;
                    RodelHearthUi.playClick(minecraft);
                    rebuildTree();
                }
            });

        Box gridSection = activeTab == CategoryTab.CURIOS
            ? buildCurioGrid(compact)
            : buildSpeciesGrid(compact);

        Box legendRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .gap(14f)
            .visible(activeTab != CategoryTab.CURIOS)
            .children(
                stampLegendItem(0, RodelHearthUi.tr("hearthharvest.angler_journal.legend.caught")),
                stampLegendItem(1, RodelHearthUi.tr("hearthharvest.angler_journal.legend.record")),
                stampLegendItem(2, RodelHearthUi.tr("hearthharvest.angler_journal.legend.variant")),
                stampLegendItem(3, RodelHearthUi.tr("hearthharvest.angler_journal.legend.bred"))
            );

        Box footerRow = Ui.row()
            .widthPercent(1f)
            .justifyContent(Justify.END)
            .children(
                Ui.accentButton(CommonComponents.GUI_DONE.getString())
                    .id("hh-angler-done")
                    .leadingIcon(IconId.CHECK)
                    .height(32f)
                    .minWidth(104f)
                    .onClick(this::onClose)
            );

        SurfacePanel panel = Ui.panel()
            .id("hh-angler-panel")
            .localBlur(true)
            .elevatedShadow(true)
            .topCrownBar(true)
            .ornament(SurfaceOrnamentPayload.MOTIF_NAUTILUS_SPIRAL, SurfaceOrnamentPayload.ROLE_HERO)
            .ornamentColors(RodelHearthUi.ANGLER_PRIMARY, RodelHearthUi.ANGLER_SECONDARY)
            .column()
            .width(panelW)
            .padding(pad, pad, pad, 14f)
            .gap(9f)
            .children(
                headerRow,
                Ui.divider().widthPercent(1f),
                statsSection,
                tabStrip,
                gridSection,
                legendRow,
                Ui.divider().widthPercent(1f),
                footerRow
            );

        return Ui.box()
            .id("hh-angler-root")
            .fillSize()
            .column()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .children(panel);
    }

    private Box buildSpeciesGrid(boolean compact) {
        List<FishSpeciesDef> filtered = new ArrayList<>();
        for (FishSpeciesDef def : FishSpeciesCatalog.all()) {
            if (activeTab == CategoryTab.ALL || def.habitat() == activeTab.habitat) {
                filtered.add(def);
            }
        }
        int cols = 8;
        float cellW = compact ? 64f : 72f;
        float cellH = compact ? 60f : 66f;
        float gap = compact ? 5f : 6f;
        int rows = Math.max(1, Math.min(3, (filtered.size() + cols - 1) / cols));

        Box grid = Ui.column().widthPercent(1f).alignItems(FlexAlign.CENTER).gap(gap);
        for (int row = 0; row < rows; row++) {
            Box r = Ui.row().gap(gap);
            for (int col = 0; col < cols; col++) {
                int idx = row * cols + col;
                if (idx >= filtered.size() || idx >= 24) {
                    r.children(Ui.box().size(cellW, cellH));
                    continue;
                }
                FishSpeciesDef def = filtered.get(idx);
                SpeciesProgress prog = data.progressFor(def.id());
                boolean clue = data.hasClue(def.id());
                SpecimenCardNode card = new SpecimenCardNode(prog, clue)
                    .id("hh-angler-sp-" + idx)
                    .size(cellW, cellH);
                ItemStack icon = prog.caught() ? FishingItemHelper.itemStack(def.itemId(), 1) : ItemStack.EMPTY;
                activeBindings.add(new SpecimenBinding(card, icon, buildSpeciesTooltip(def, prog, clue), prog.caught()));
                r.children(card);
            }
            grid.children(r);
        }
        return grid;
    }

    private Box buildCurioGrid(boolean compact) {
        int cols = 5;
        float cellW = compact ? 96f : 112f;
        float cellH = compact ? 74f : 82f;
        float gap = 8f;
        Box grid = Ui.column().widthPercent(1f).alignItems(FlexAlign.CENTER).gap(gap);
        for (int row = 0; row < 2; row++) {
            Box r = Ui.row().gap(gap);
            for (int col = 0; col < cols; col++) {
                int idx = row * cols + col;
                if (idx >= TRACKED_CURIOS.size()) {
                    continue;
                }
                String curioId = TRACKED_CURIOS.get(idx);
                boolean owned = data.hasCurio(curioId);
                ItemStack icon = FishingItemHelper.itemStack(curioId, 1);
                CurioCardNode card = new CurioCardNode(owned && !icon.isEmpty())
                    .id("hh-angler-curio-" + idx)
                    .size(cellW, cellH);
                List<Component> tip = owned && !icon.isEmpty()
                    ? List.of(
                        icon.getHoverName().copy().withStyle(ChatFormatting.GOLD),
                        Component.translatable("hearthharvest.angler_journal.curio_collected").withStyle(ChatFormatting.GREEN)
                    )
                    : List.of(
                        Component.literal("???").withStyle(ChatFormatting.GRAY),
                        Component.translatable("hearthharvest.angler_journal.curio_missing").withStyle(ChatFormatting.DARK_GRAY)
                    );
                activeBindings.add(new SpecimenBinding(card, icon, tip, owned && !icon.isEmpty()));
                r.children(card);
            }
            grid.children(r);
        }
        return grid;
    }

    private static Box stampLegendItem(int stampIndex, String label) {
        return Ui.row()
            .alignItems(FlexAlign.CENTER)
            .gap(5f)
            .children(
                new StampLegendSwatch(stampIndex).size(8f, 8f),
                Ui.label(label).fontRole(FontRole.UI_REGULAR).fontSize(11f).color(UiTheme::muted)
            );
    }

    private static int stampColor(UiTheme theme, int index) {
        SemanticPalette sem = theme.semantics();
        return switch (index) {
            case 0 -> sem.success();
            case 1 -> sem.warning();
            case 2 -> theme.primary();
            default -> sem.info();
        };
    }

    private List<Component> buildSpeciesTooltip(FishSpeciesDef def, SpeciesProgress prog, boolean clue) {
        List<Component> lines = new ArrayList<>();
        if (!prog.caught() && !clue) {
            lines.add(Component.literal("???").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("hearthharvest.angler_journal.undiscovered").withStyle(ChatFormatting.DARK_GRAY));
            return lines;
        }
        lines.add(AnglerJournalService.speciesDisplayName(def.id()).copy()
            .withStyle(prog.caught() ? ChatFormatting.GOLD : ChatFormatting.YELLOW));
        lines.add(Component.translatable(def.habitat().translationKey())
            .append(Component.literal(" · "))
            .append(Component.translatable(def.fluid().translationKey()))
            .withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(def.minThermal().translationKey())
            .append(Component.literal(" ~ "))
            .append(Component.translatable(def.maxThermal().translationKey()))
            .append(Component.literal(" · "))
            .append(Component.translatable(def.preferredSubstrate().translationKey()))
            .withStyle(ChatFormatting.GRAY));
        if (prog.caught()) {
            lines.add(Component.translatable("hearthharvest.angler_journal.best_length", prog.bestLengthCm()).withStyle(ChatFormatting.GREEN));
            lines.add(Component.translatable(
                prog.rareVariantUnlocked()
                    ? "hearthharvest.angler_journal.stamp_rare_done"
                    : "hearthharvest.angler_journal.stamp_rare_missing"
            ).append(Component.literal(" · ")).append(Component.translatable(
                prog.homeBred()
                    ? "hearthharvest.angler_journal.stamp_bred_done"
                    : "hearthharvest.angler_journal.stamp_bred_missing"
            )).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        return lines;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (activeBindings.isEmpty()) {
            return;
        }
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        graphics.nextStratum();
        List<Component> hoveredTip = null;
        for (int i = 0; i < activeBindings.size(); i++) {
            SpecimenBinding b = activeBindings.get(i);
            Rect guiRect = RodelHearthUi.toGuiRect(b.node().transformedBounds());
            if (guiRect.isEmpty()) {
                continue;
            }
            if (b.renderIcon() && !b.icon().isEmpty()) {
                // Shift icon slightly upward on species cards to clear the 4-stamp bar at bottom.
                Rect iconZone = activeTab == CategoryTab.CURIOS
                    ? guiRect
                    : new Rect(guiRect.x(), guiRect.y() + 1f, guiRect.width(), Math.max(16f, guiRect.height() - 8f));
                RodelItemSlotRenderer.renderNativeItem(graphics, b.icon(), iconZone, false, 700 + i);
            }
            if (guiRect.contains(mouseX, mouseY)) {
                hoveredTip = b.tooltip();
            }
        }
        if (hoveredTip != null) {
            graphics.setComponentTooltipForNextFrame(font, hoveredTip, mouseX, mouseY);
        }
    }

    private static final class StampLegendSwatch extends UiNode<StampLegendSwatch> {
        private final int stampIndex;

        private StampLegendSwatch(int stampIndex) {
            this.stampIndex = stampIndex;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (!r.isEmpty()) {
                int col = stampColor(ctx.theme(), stampIndex);
                canvas.surface(r, 0f, col, col, 1f, ctx.theme().edge(), BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }

    private static final class SpecimenCardNode extends UiNode<SpecimenCardNode> {
        private final SpeciesProgress progress;
        private final boolean clue;

        private SpecimenCardNode(SpeciesProgress progress, boolean clue) {
            this.progress = progress;
            this.clue = clue;
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            SemanticPalette sem = theme.semantics();
            boolean caught = progress.caught();
            boolean perfected = caught && progress.bestLengthCm() > 0 && progress.rareVariantUnlocked() && progress.homeBred();

            int goldAccent = theme.containers().brassGold();
            int tealAccent = theme.containers().cartographyTeal();
            if (!theme.isHighContrast()) {
                if (perfected) {
                    canvas.shadow(r.outset(1f), theme.cornerRadius(), 9f, 0f, 0f, 1f, ColorUtil.withAlpha(goldAccent, theme.isLight() ? 0.26f : 0.36f), false, true);
                } else if (clue && !caught) {
                    canvas.shadow(r.outset(0.5f), theme.cornerRadius(), 6f, 0f, 0f, 0f, ColorUtil.withAlpha(sem.warning(), theme.isLight() ? 0.18f : 0.26f), false, true);
                }
            }

            RodelHearthUi.paintCarvedCell(
                canvas,
                theme,
                r,
                caught || clue,
                perfected,
                isHovered(),
                perfected ? goldAccent : (clue && !caught ? sem.warning() : tealAccent)
            );

            if (clue && !caught && !theme.isHighContrast()) {
                int amberWash = ColorUtil.withAlpha(sem.warning(), isHovered() ? 0.20f : 0.12f);
                canvas.surface(r, theme.cornerRadius(), amberWash, amberWash, 1.25f, ColorUtil.withAlpha(sem.warning(), 0.72f), BevelStyle.FLAT, 0, 0, 0);
            }

            if (caught) {
                boolean[] stamps = new boolean[] {
                    progress.caught(),
                    progress.bestLengthCm() > 0,
                    progress.rareVariantUnlocked(),
                    progress.homeBred()
                };
                float pipW = 8f;
                float pipH = 5f;
                float pipGap = 4f;
                float totalW = 4f * pipW + 3f * pipGap;
                float startX = r.x() + (r.width() - totalW) * 0.5f;
                float pipY = r.bottom() - pipH - 5f;
                for (int s = 0; s < 4; s++) {
                    int col = stamps[s]
                        ? stampColor(theme, s)
                        : ColorUtil.withAlpha(theme.edge(), 0.35f);
                    Rect pip = new Rect(startX + s * (pipW + pipGap), pipY, pipW, pipH);
                    canvas.surface(pip, 0f, col, col, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                    if (stamps[s] && !theme.isHighContrast()) {
                        int hl = ColorUtil.lerp(col, theme.bevelHighlight(), 0.48f);
                        canvas.surface(new Rect(pip.x(), pip.y(), pip.width(), 1f), 0f, hl, hl, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                    }
                }
            } else {
                String glyph = clue ? "!" : "?";
                int glyphCol = clue ? sem.warning() : theme.muted();
                float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_BOLD, 16f);
                canvas.text(
                    glyph,
                    r.x(),
                    r.y() + (r.height() - lineH) * 0.5f,
                    r.width(),
                    FontRole.UI_BOLD,
                    16f,
                    glyphCol,
                    DrawCommand.TextAlign.CENTER,
                    false
                );
            }
        }
    }

    private static final class CurioCardNode extends UiNode<CurioCardNode> {
        private final boolean owned;

        private CurioCardNode(boolean owned) {
            this.owned = owned;
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            int goldAccent = theme.containers().brassGold();
            if (owned && !theme.isHighContrast()) {
                canvas.shadow(r.outset(1f), theme.cornerRadius(), 9f, 0f, 0f, 1f, ColorUtil.withAlpha(goldAccent, theme.isLight() ? 0.24f : 0.34f), false, true);
            }
            RodelHearthUi.paintCarvedCell(
                canvas,
                theme,
                r,
                owned,
                owned,
                isHovered(),
                goldAccent
            );
            if (!owned) {
                float lineH = ctx.textMeasurer().lineHeight(FontRole.UI_BOLD, 16f);
                canvas.text(
                    "?",
                    r.x(),
                    r.y() + (r.height() - lineH) * 0.5f,
                    r.width(),
                    FontRole.UI_BOLD,
                    16f,
                    theme.muted(),
                    DrawCommand.TextAlign.CENTER,
                    false
                );
            }
        }
    }
}
