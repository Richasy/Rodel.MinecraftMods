package io.github.richasy.hearthharvest.client.screen;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.api.fishing.FishHabitat;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalData;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalService;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import io.github.richasy.hearthharvest.core.AnglerJournalCalculator;
import io.github.richasy.hearthharvest.core.AnglerJournalCalculator.SpeciesProgress;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Handcrafted leather-bound parchment Angler's Field Guide ({@code 292x236}) with
 * bespoke bookmark tabs, brass milestone gauge, vellum specimen cards, 4-stamp legend,
 * clue-gated tooltips, and curio showcase.
 */
public final class AnglerJournalScreen extends Screen {
    private static final Identifier JOURNAL_TEXTURE = HearthHarvestApi.id("textures/gui/angler_journal.png");
    private static final int TEX_WIDTH = 512;
    private static final int TEX_HEIGHT = 256;
    private static final int PANEL_WIDTH = 292;
    private static final int PANEL_HEIGHT = 236;

    private static final int TAB_Y = 63;
    private static final int TAB_H = 15;
    private static final int TAB_W = 31;
    private static final int TAB_GAP = 2;

    private static final int DONE_W = 88;
    private static final int DONE_H = 18;
    private static final int DONE_Y = 205;

    // Harmonious ink-toned 4-stamp palette matching warm parchment
    private static final int STAMP_CAUGHT_COLOR = 0xFF369463;
    private static final int STAMP_RECORD_COLOR = 0xFFD68724;
    private static final int STAMP_VARIANT_COLOR = 0xFF8F56C7;
    private static final int STAMP_BRED_COLOR = 0xFF2D9AA8;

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
        final FishHabitat habitat;

        CategoryTab(String labelKey, FishHabitat habitat) {
            this.labelKey = labelKey;
            this.habitat = habitat;
        }
    }

    private final Player player;
    private AnglerJournalData data = AnglerJournalData.EMPTY;
    private AnglerJournalCalculator.JournalSummary summary;
    private CategoryTab activeTab = CategoryTab.ALL;

    public AnglerJournalScreen(Player player) {
        super(Component.translatable("item.hearthharvest.angler_journal"));
        this.player = player;
        refreshSnapshot();
    }

    private void refreshSnapshot() {
        data = AnglerJournalService.getData(player);
        summary = AnglerJournalService.summarize(player);
    }

    @Override
    protected void init() {
        super.init();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        graphics.blit(
            RenderPipelines.GUI_TEXTURED,
            JOURNAL_TEXTURE,
            left,
            top,
            0.0F,
            0.0F,
            PANEL_WIDTH,
            PANEL_HEIGHT,
            TEX_WIDTH,
            TEX_HEIGHT
        );
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;

        drawCenteredNoShadow(graphics, title, left + PANEL_WIDTH / 2, top + 14, 0xFF3A200C);

        Component stats = Component.translatable(
            "hearthharvest.angler_journal.screen.stats",
            summary.speciesCaught(),
            summary.totalSpecies(),
            summary.totalStamps(),
            summary.maxStamps(),
            summary.curiosCollected(),
            summary.totalCurios()
        );
        drawCenteredNoShadow(graphics, stats, left + PANEL_WIDTH / 2, top + 27, 0xFF6B421D);

        // Handcrafted walnut-and-brass milestone progress bar (warm burnished gold -> forest jade at 4/4)
        int barX = left + 24;
        int barY = top + 39;
        int barW = PANEL_WIDTH - 48;
        int barH = 8;
        graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF3D2614);
        graphics.outline(barX, barY, barW, barH, 0xFF8C6338);
        graphics.fill(barX + 1, barY + 1, barX + barW - 1, barY + 2, 0xFF29180B);
        float ratio = summary.totalSpecies() > 0 ? Math.min(1.0F, summary.speciesCaught() / (float) summary.totalSpecies()) : 0.0F;
        int fillW = Math.round((barW - 2) * ratio);
        if (fillW > 0) {
            boolean maxed = summary.milestoneTier() >= 4;
            int topFill = maxed ? 0xFF68CC8E : 0xFFF3C862;
            int midFill = maxed ? 0xFF3E9E6B : 0xFFD9942E;
            int botFill = maxed ? 0xFF2C7A50 : 0xFFB06D1C;
            graphics.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + 2, topFill);
            graphics.fill(barX + 1, barY + 2, barX + 1 + fillW, barY + barH - 2, midFill);
            graphics.fill(barX + 1, barY + barH - 2, barX + 1 + fillW, barY + barH - 1, botFill);
        }
        // Subtle quarter tier dividers
        for (int q = 1; q <= 3; q++) {
            int qx = barX + (barW * q) / 4;
            graphics.fill(qx, barY + 1, qx + 1, barY + barH - 1, 0x88381F0E);
        }
        drawCenteredNoShadow(
            graphics,
            Component.translatable("hearthharvest.angler_journal.screen.milestone", summary.milestoneTier()),
            left + PANEL_WIDTH / 2,
            top + 50,
            0xFF6E4B2B
        );

        // Custom parchment bookmark tabs + connecting page divider line
        renderCategoryTabs(graphics, left, top, mouseX, mouseY);

        if (activeTab == CategoryTab.CURIOS) {
            renderCurioGrid(graphics, left, top + 88, mouseX, mouseY);
        } else {
            renderSpeciesGrid(graphics, left, top + 84, mouseX, mouseY);
            renderStampLegend(graphics, left + PANEL_WIDTH / 2, top + 187);
        }

        renderDoneButton(graphics, left, top, mouseX, mouseY);
    }

    private void renderCategoryTabs(GuiGraphicsExtractor graphics, int left, int top, int mouseX, int mouseY) {
        CategoryTab[] tabs = CategoryTab.values();
        int totalW = tabs.length * TAB_W + (tabs.length - 1) * TAB_GAP;
        int startX = left + (PANEL_WIDTH - totalW) / 2;
        int baseLineY = top + TAB_Y + TAB_H;

        // Warm copper-ink rule across the page underneath the tabs
        graphics.fill(left + 14, baseLineY, left + PANEL_WIDTH - 14, baseLineY + 1, 0xFF9C7648);

        for (int i = 0; i < tabs.length; i++) {
            CategoryTab tab = tabs[i];
            int tx = startX + i * (TAB_W + TAB_GAP);
            int ty = top + TAB_Y;
            boolean active = tab == activeTab;
            boolean hovered = isInside(mouseX, mouseY, tx, ty, TAB_W, TAB_H);

            if (active) {
                // Raised warm walnut leather bookmark with burnished gold top cap
                graphics.fill(tx, ty - 1, tx + TAB_W, baseLineY + 1, 0xFF6B4121);
                graphics.fill(tx + 1, ty, tx + TAB_W - 1, ty + 2, 0xFFE8BA5A);
                graphics.fill(tx, ty - 1, tx + TAB_W, ty, 0xFF3E220E);
                graphics.fill(tx, ty - 1, tx + 1, baseLineY + 1, 0xFF3E220E);
                graphics.fill(tx + TAB_W - 1, ty - 1, tx + TAB_W, baseLineY + 1, 0xFF3E220E);
                drawCenteredNoShadow(graphics, Component.translatable(tab.labelKey), tx + TAB_W / 2, ty + 4, 0xFFFFF6E3);
            } else {
                int bg = hovered ? 0xFFEEE0C4 : 0xFFE3D0AE;
                int border = hovered ? 0xFF8C5D30 : 0xFFB08D60;
                graphics.fill(tx, ty, tx + TAB_W, baseLineY, bg);
                graphics.fill(tx, ty, tx + TAB_W, ty + 1, border);
                graphics.fill(tx, ty, tx + 1, baseLineY, border);
                graphics.fill(tx + TAB_W - 1, ty, tx + TAB_W, baseLineY, border);
                if (hovered) {
                    graphics.fill(tx + 1, ty + 1, tx + TAB_W - 1, ty + 2, 0xFFFBF3E2);
                }
                drawCenteredNoShadow(graphics, Component.translatable(tab.labelKey), tx + TAB_W / 2, ty + 4, 0xFF5A391D);
            }
        }
    }

    private void renderDoneButton(GuiGraphicsExtractor graphics, int left, int top, int mouseX, int mouseY) {
        int bx = left + (PANEL_WIDTH - DONE_W) / 2;
        int by = top + DONE_Y;
        boolean hovered = isInside(mouseX, mouseY, bx, by, DONE_W, DONE_H);
        HearthGuiTheme.drawLeatherButton(graphics, font, bx, by, DONE_W, DONE_H, CommonComponents.GUI_DONE, true, hovered);
    }

    private void renderStampLegend(GuiGraphicsExtractor graphics, int centerX, int y) {
        Component[] labels = new Component[] {
            Component.translatable("hearthharvest.angler_journal.legend.caught"),
            Component.translatable("hearthharvest.angler_journal.legend.record"),
            Component.translatable("hearthharvest.angler_journal.legend.variant"),
            Component.translatable("hearthharvest.angler_journal.legend.bred")
        };
        int[] colors = new int[] {
            STAMP_CAUGHT_COLOR,
            STAMP_RECORD_COLOR,
            STAMP_VARIANT_COLOR,
            STAMP_BRED_COLOR
        };

        int itemGap = 10;
        int totalW = 0;
        int[] widths = new int[labels.length];
        for (int i = 0; i < labels.length; i++) {
            widths[i] = 7 + font.width(labels[i]);
            totalW += widths[i];
            if (i < labels.length - 1) {
                totalW += itemGap;
            }
        }
        int x = centerX - totalW / 2;
        for (int i = 0; i < labels.length; i++) {
            graphics.fill(x, y + 1, x + 5, y + 6, 0xFF5C3D20);
            graphics.fill(x + 1, y + 2, x + 4, y + 5, colors[i]);
            graphics.text(font, labels[i], x + 7, y, 0xFF6A4A2B, false);
            x += widths[i] + itemGap;
        }
    }

    private void renderSpeciesGrid(GuiGraphicsExtractor graphics, int left, int gridTop, int mouseX, int mouseY) {
        List<FishSpeciesDef> filtered = new ArrayList<>();
        for (FishSpeciesDef def : FishSpeciesCatalog.all()) {
            if (activeTab == CategoryTab.ALL || def.habitat() == activeTab.habitat) {
                filtered.add(def);
            }
        }

        int cols = 8;
        int cellW = 30;
        int cellH = 30;
        int gap = 3;
        int gridW = cols * cellW + (cols - 1) * gap;
        int gridLeft = left + (PANEL_WIDTH - gridW) / 2;
        List<Component> hoveredTooltip = null;

        for (int i = 0; i < filtered.size() && i < 24; i++) {
            FishSpeciesDef def = filtered.get(i);
            SpeciesProgress prog = data.progressFor(def.id());
            boolean caught = prog.caught();
            boolean clue = data.hasClue(def.id());
            boolean perfected = caught && prog.bestLengthCm() > 0 && prog.rareVariantUnlocked() && prog.homeBred();

            int col = i % cols;
            int row = i / cols;
            int cx = gridLeft + col * (cellW + gap);
            int cy = gridTop + row * (cellH + gap);
            boolean hovered = isInside(mouseX, mouseY, cx, cy, cellW, cellH);

            if (caught) {
                int bg = hovered ? 0xFFFFFBF0 : 0xFFFAF2E1;
                int border = hovered ? 0xFFC9781E : (perfected ? 0xFFD4962E : 0xFFC2A378);
                graphics.fill(cx, cy, cx + cellW, cy + cellH, bg);
                graphics.fill(cx + 1, cy + cellH - 2, cx + cellW - 1, cy + cellH - 1, 0xFFE7D6B8);
                graphics.outline(cx, cy, cellW, cellH, border);
                if (perfected && !hovered) {
                    graphics.outline(cx + 1, cy + 1, cellW - 2, cellH - 2, 0x55F0C55B);
                }

                ItemStack icon = FishingItemHelper.itemStack(def.itemId(), 1);
                graphics.item(icon, cx + 7, cy + 3);

                // 4 framed stamp pips below [Caught][Record][Variant][Bred]
                drawStampDot(graphics, cx + 4, cy + 22, prog.caught(), STAMP_CAUGHT_COLOR);
                drawStampDot(graphics, cx + 10, cy + 22, prog.bestLengthCm() > 0, STAMP_RECORD_COLOR);
                drawStampDot(graphics, cx + 16, cy + 22, prog.rareVariantUnlocked(), STAMP_VARIANT_COLOR);
                drawStampDot(graphics, cx + 22, cy + 22, prog.homeBred(), STAMP_BRED_COLOR);
            } else if (clue) {
                int bg = hovered ? 0xFFFBF0D4 : 0xFFF3E2BC;
                int border = hovered ? 0xFFC9781E : 0xFFC98734;
                graphics.fill(cx, cy, cx + cellW, cy + cellH, bg);
                graphics.outline(cx, cy, cellW, cellH, border);
                graphics.fill(cx + 8, cy + 7, cx + cellW - 8, cy + cellH - 7, 0x44D68724);
                drawCenteredNoShadow(graphics, Component.literal("!"), cx + cellW / 2, cy + 11, 0xFFB04B12);
            } else {
                int bg = hovered ? 0xFFECDEC5 : 0xFFE3D3B8;
                int border = hovered ? 0xFF9C7648 : 0xFFBFA682;
                graphics.fill(cx, cy, cx + cellW, cy + cellH, bg);
                graphics.outline(cx, cy, cellW, cellH, border);
                drawCenteredNoShadow(graphics, Component.literal("?"), cx + cellW / 2, cy + 11, 0xFF785C3F);
            }

            if (hovered) {
                hoveredTooltip = buildSpeciesTooltip(def, prog, clue);
            }
        }

        if (hoveredTooltip != null) {
            graphics.setComponentTooltipForNextFrame(font, hoveredTooltip, mouseX, mouseY);
        }
    }

    private void renderCurioGrid(GuiGraphicsExtractor graphics, int left, int gridTop, int mouseX, int mouseY) {
        int cols = 5;
        int cellW = 44;
        int cellH = 42;
        int gap = 6;
        int gridW = cols * cellW + (cols - 1) * gap;
        int gridLeft = left + (PANEL_WIDTH - gridW) / 2;
        List<Component> hoveredTooltip = null;

        for (int i = 0; i < TRACKED_CURIOS.size(); i++) {
            String curioId = TRACKED_CURIOS.get(i);
            boolean owned = data.hasCurio(curioId);
            int col = i % cols;
            int row = i / cols;
            int cx = gridLeft + col * (cellW + gap);
            int cy = gridTop + row * (cellH + gap);
            boolean hovered = isInside(mouseX, mouseY, cx, cy, cellW, cellH);

            ItemStack icon = FishingItemHelper.itemStack(curioId, 1);
            if (owned && !icon.isEmpty()) {
                graphics.fill(cx, cy, cx + cellW, cy + cellH, hovered ? 0xFFFFFBF0 : 0xFFFAF2E1);
                graphics.fill(cx + 1, cy + cellH - 2, cx + cellW - 1, cy + cellH - 1, 0xFFE7D6B8);
                graphics.outline(cx, cy, cellW, cellH, hovered ? 0xFFC9781E : 0xFFD4962E);
                graphics.item(icon, cx + (cellW - 16) / 2, cy + (cellH - 16) / 2);
            } else {
                graphics.fill(cx, cy, cx + cellW, cy + cellH, hovered ? 0xFFECDEC5 : 0xFFE3D3B8);
                graphics.outline(cx, cy, cellW, cellH, hovered ? 0xFF9C7648 : 0xFFBFA682);
                drawCenteredNoShadow(graphics, Component.literal("?"), cx + cellW / 2, cy + (cellH - 8) / 2, 0xFF785C3F);
            }

            if (hovered) {
                if (owned && !icon.isEmpty()) {
                    hoveredTooltip = List.of(
                        icon.getHoverName().copy().withStyle(ChatFormatting.GOLD),
                        Component.translatable("hearthharvest.angler_journal.curio_collected").withStyle(ChatFormatting.GREEN)
                    );
                } else {
                    hoveredTooltip = List.of(
                        Component.literal("???").withStyle(ChatFormatting.GRAY),
                        Component.translatable("hearthharvest.angler_journal.curio_missing").withStyle(ChatFormatting.DARK_GRAY)
                    );
                }
            }
        }

        if (hoveredTooltip != null) {
            graphics.setComponentTooltipForNextFrame(font, hoveredTooltip, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() == 0) {
            double mx = event.x();
            double my = event.y();
            int left = (width - PANEL_WIDTH) / 2;
            int top = (height - PANEL_HEIGHT) / 2;

            CategoryTab[] tabs = CategoryTab.values();
            int totalW = tabs.length * TAB_W + (tabs.length - 1) * TAB_GAP;
            int startX = left + (PANEL_WIDTH - totalW) / 2;
            for (int i = 0; i < tabs.length; i++) {
                int tx = startX + i * (TAB_W + TAB_GAP);
                if (isInside(mx, my, tx, top + TAB_Y - 1, TAB_W, TAB_H + 2)) {
                    if (activeTab != tabs[i]) {
                        activeTab = tabs[i];
                        playClick();
                    }
                    return true;
                }
            }

            int bx = left + (PANEL_WIDTH - DONE_W) / 2;
            int by = top + DONE_Y;
            if (isInside(mx, my, bx, by, DONE_W, DONE_H)) {
                playClick();
                onClose();
                return true;
            }
        }
        return super.mouseClicked(event, isDoubleClick);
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

    private static void drawStampDot(GuiGraphicsExtractor graphics, int x, int y, boolean earned, int earnedColor) {
        if (earned) {
            graphics.fill(x, y, x + 4, y + 4, earnedColor);
            graphics.fill(x, y, x + 1, y + 1, 0x66FFFFFF);
            graphics.fill(x, y + 3, x + 4, y + 4, 0x33000000);
        } else {
            graphics.fill(x, y, x + 4, y + 4, 0xFFC8B28E);
            graphics.fill(x + 1, y + 1, x + 3, y + 3, 0xFFE9DAC0);
        }
    }

    private void drawCenteredNoShadow(GuiGraphicsExtractor graphics, Component text, int centerX, int y, int color) {
        graphics.text(font, text, centerX - font.width(text) / 2, y, color, false);
    }

    private void playClick() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private static boolean isInside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

