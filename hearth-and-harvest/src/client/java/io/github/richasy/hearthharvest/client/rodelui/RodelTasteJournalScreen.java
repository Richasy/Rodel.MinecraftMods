package io.github.richasy.hearthharvest.client.rodelui;

import io.github.richasy.hearthharvest.api.culinary.CulinaryCategory;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.content.culinary.TasteJournalData;
import io.github.richasy.hearthharvest.content.culinary.TasteJournalService;
import io.github.richasy.hearthharvest.core.TasteJournalCalculator;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ProgressBar;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.mc.api.RodelScreen;
import io.github.richasy.rodel.ui.mc.render.RodelItemSlotRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Rodel UI architectural Taste Journal screen featuring Folio Book SDF ornamentation, live
 * milestone progression, all 8 culinary category tallies, and a 3D recent-dish showcase gallery.
 */
public final class RodelTasteJournalScreen extends RodelScreen {
    private static final CulinaryCategory[] CATEGORIES = new CulinaryCategory[] {
        CulinaryCategory.SOUP_AND_STEW,
        CulinaryCategory.PLATED_MEAL,
        CulinaryCategory.HANDHELD,
        CulinaryCategory.DRINK,
        CulinaryCategory.DESSERT,
        CulinaryCategory.SNACK,
        CulinaryCategory.FEAST_PORTION,
        CulinaryCategory.OTHER
    };

    private final Player player;
    private final List<ItemStack> tastedStacks = new ArrayList<>();
    private final Map<CulinaryCategory, Integer> categoryCounts = new EnumMap<>(CulinaryCategory.class);
    private final List<DishCellBinding> recentCells = new ArrayList<>();
    private TasteJournalCalculator.TasteSummary summary;

    private record DishCellBinding(DishCellNode node, ItemStack stack) {}

    public RodelTasteJournalScreen(Player player) {
        super(Component.translatable("item.hearthharvest.taste_journal"));
        this.player = player;
        refreshSnapshot();
    }

    private void refreshSnapshot() {
        tastedStacks.clear();
        categoryCounts.clear();
        TasteJournalData data = TasteJournalService.getData(player);
        summary = TasteJournalService.summarize(player);
        for (Identifier id : data.orderedTastedFoods()) {
            BuiltInRegistries.ITEM.getOptional(id).ifPresent(item -> {
                ItemStack stack = new ItemStack(item);
                tastedStacks.add(stack);
                CulinaryCategory cat = CulinaryRegistry.resolve(stack)
                    .map(meta -> meta.category())
                    .orElse(CulinaryCategory.OTHER);
                categoryCounts.merge(cat, 1, Integer::sum);
            });
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected Box compose(float logicalWidth, float logicalHeight) {
        recentCells.clear();
        boolean compact = RodelHearthUi.isCompact(logicalWidth, logicalHeight);
        float panelW = Math.min(logicalWidth - 36f, compact ? 560f : 620f);
        float pad = compact ? 14f : 18f;

        Box headerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(8f)
            .children(
                Ui.icon(IconId.BOOK_OPEN).size(18f, 18f),
                Ui.label(title.getString())
                    .id("hh-taste-title")
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(compact ? 17f : 19f)
                    .color(UiTheme::ink)
                    .shrink(1f)
                    .minWidth(0f),
                Ui.spacer(),
                Ui.badge("+" + summary.bonusHearts() + " ♥", summary.atMaxBonus() ? Badge.Tone.SUCCESS : Badge.Tone.ACCENT)
                    .id("hh-taste-hearts-badge")
                    .icon(IconId.HEART),
                Ui.iconButton(IconId.CLOSE, CommonComponents.GUI_DONE.getString())
                    .id("hh-taste-close")
                    .flat(true)
                    .size(28f, 28f)
                    .onClick(this::onClose)
            );

        double ratio = summary.atMaxBonus()
            ? 1.0
            : (summary.nextMilestoneDishes() > 0
                ? Math.min(1.0, summary.uniqueDishes() / (double) summary.nextMilestoneDishes())
                : 0.0);

        String statsStr = RodelHearthUi.tr(
            "hearthharvest.taste_journal.screen.stats",
            summary.uniqueDishes(),
            summary.bonusHearts()
        );
        String nextStr = summary.atMaxBonus()
            ? RodelHearthUi.tr("tooltip.hearthharvest.taste_journal.max_reached")
            : RodelHearthUi.tr("tooltip.hearthharvest.taste_journal.next_milestone", summary.dishesUntilNextHeart());

        ProgressBar milestoneBar = Ui.progressBar(ratio)
            .id("hh-taste-milestone-bar")
            .widthPercent(1f)
            .barHeight(7f)
            .showPercentage(true);

        Box statsSection = Ui.column()
            .widthPercent(1f)
            .gap(6f)
            .children(
                Ui.label(statsStr).fontRole(FontRole.UI_SEMIBOLD).fontSize(12.5f).color(UiTheme::ink),
                milestoneBar,
                Ui.label(nextStr).fontRole(FontRole.UI_REGULAR).fontSize(11.5f).color(UiTheme::muted)
            );

        // 2x4 culinary category breakdown
        Box catGrid = Ui.column().widthPercent(1f).gap(6f);
        for (int row = 0; row < 4; row++) {
            Box r = Ui.row().widthPercent(1f).gap(8f);
            for (int col = 0; col < 2; col++) {
                CulinaryCategory cat = CATEGORIES[row * 2 + col];
                int count = categoryCounts.getOrDefault(cat, 0);
                SurfacePanel catCard = Ui.panel()
                    .elevatedShadow(false)
                    .leftAccentBar(count > 0)
                    .auraOnly(SurfaceOrnamentPayload.ROLE_SUPPORT)
                    .ornamentColors(
                        count > 0 ? (t -> t.containers().emeraldJade()) : RodelHearthUi.FOLIO_PRIMARY,
                        RodelHearthUi.FOLIO_SECONDARY
                    )
                    .row()
                    .grow(1f)
                    .minWidth(0f)
                    .alignItems(FlexAlign.CENTER)
                    .justifyContent(Justify.SPACE_BETWEEN)
                    .padding(10f, 6f, 10f, 6f)
                    .gap(6f)
                    .children(
                        Ui.label(RodelHearthUi.tr(cat.translationKey()))
                            .fontRole(FontRole.UI_REGULAR)
                            .fontSize(11.5f)
                            .color(UiTheme::ink)
                            .shrink(1f)
                            .minWidth(0f),
                        Ui.badge(Integer.toString(count), count > 0 ? Badge.Tone.SUCCESS : Badge.Tone.NEUTRAL)
                    );
                r.children(catCard);
            }
            catGrid.children(r);
        }

        // Recent tasted dishes (up to 2 rows x 10 icons)
        float cellSize = compact ? 42f : 46f;
        float cellGap = compact ? 6f : 7f;
        int total = tastedStacks.size();
        int start = Math.max(0, total - 20);

        Box galleryCol = Ui.column().widthPercent(1f).alignItems(FlexAlign.CENTER).gap(cellGap);
        for (int row = 0; row < 2; row++) {
            Box r = Ui.row().gap(cellGap);
            for (int col = 0; col < 10; col++) {
                int rel = row * 10 + col;
                int dataIdx = start + rel;
                ItemStack stack = dataIdx < total ? tastedStacks.get(dataIdx) : ItemStack.EMPTY;
                DishCellNode cell = new DishCellNode(!stack.isEmpty())
                    .id("hh-taste-dish-" + rel)
                    .size(cellSize, cellSize);
                if (!stack.isEmpty()) {
                    recentCells.add(new DishCellBinding(cell, stack));
                }
                r.children(cell);
            }
            galleryCol.children(r);
        }

        Box footerRow = Ui.row()
            .widthPercent(1f)
            .justifyContent(Justify.END)
            .children(
                Ui.accentButton(CommonComponents.GUI_DONE.getString())
                    .id("hh-taste-done")
                    .leadingIcon(IconId.CHECK)
                    .height(32f)
                    .minWidth(104f)
                    .onClick(this::onClose)
            );

        SurfacePanel panel = Ui.panel()
            .id("hh-taste-panel")
            .localBlur(true)
            .elevatedShadow(true)
            .topCrownBar(true)
            .ornament(SurfaceOrnamentPayload.MOTIF_FOLIO_BOOK, SurfaceOrnamentPayload.ROLE_HERO)
            .ornamentColors(RodelHearthUi.FOLIO_PRIMARY, RodelHearthUi.FOLIO_SECONDARY)
            .column()
            .width(panelW)
            .padding(pad, pad, pad, 14f)
            .gap(10f)
            .children(
                headerRow,
                Ui.divider().widthPercent(1f),
                statsSection,
                Ui.divider().widthPercent(1f),
                catGrid,
                Ui.divider().widthPercent(1f),
                Ui.label(RodelHearthUi.tr("hearthharvest.taste_journal.screen.recent"))
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(12f)
                    .color(UiTheme::ink),
                galleryCol,
                Ui.divider().widthPercent(1f),
                footerRow
            );

        return Ui.box()
            .id("hh-taste-root")
            .fillSize()
            .column()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .children(panel);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (recentCells.isEmpty()) {
            return;
        }
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        graphics.nextStratum();
        ItemStack hovered = ItemStack.EMPTY;
        for (int i = 0; i < recentCells.size(); i++) {
            DishCellBinding binding = recentCells.get(i);
            Rect guiRect = RodelHearthUi.toGuiRect(binding.node().transformedBounds());
            if (!guiRect.isEmpty()) {
                RodelItemSlotRenderer.renderNativeItem(graphics, binding.stack(), guiRect, false, 600 + i);
                if (guiRect.contains(mouseX, mouseY)) {
                    hovered = binding.stack();
                }
            }
        }
        if (!hovered.isEmpty()) {
            graphics.setTooltipForNextFrame(font, hovered, mouseX, mouseY);
        }
    }

    private static final class DishCellNode extends UiNode<DishCellNode> {
        private final boolean populated;

        private DishCellNode(boolean populated) {
            this.populated = populated;
        }

        @Override
        public boolean isInteractive() {
            return populated;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            RodelHearthUi.paintCarvedCell(
                canvas,
                theme,
                r,
                populated,
                false,
                isHovered(),
                theme.containers().copperWarm()
            );
        }
    }
}
