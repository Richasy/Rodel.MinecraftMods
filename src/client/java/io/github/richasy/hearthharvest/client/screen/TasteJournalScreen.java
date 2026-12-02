package io.github.richasy.hearthharvest.client.screen;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.api.culinary.CulinaryCategory;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.content.culinary.TasteJournalData;
import io.github.richasy.hearthharvest.content.culinary.TasteJournalService;
import io.github.richasy.hearthharvest.core.TasteJournalCalculator;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Handcrafted leather-bound parchment Taste Journal ({@code 268x224}) matching {@link AnglerJournalScreen}:
 * tasted dish count, brass-framed milestone gauge, vellum category cards, and recent dish gallery.
 */
public final class TasteJournalScreen extends Screen {
    private static final Identifier JOURNAL_TEXTURE = HearthHarvestApi.id("textures/gui/taste_journal.png");
    private static final int TEX_WIDTH = 512;
    private static final int TEX_HEIGHT = 256;
    private static final int PANEL_WIDTH = 268;
    private static final int PANEL_HEIGHT = 224;
    private static final int DONE_W = 84;
    private static final int DONE_H = 18;
    private static final int DONE_Y = 194;

    private final Player player;
    private final List<ItemStack> tastedStacks = new ArrayList<>();
    private final Map<CulinaryCategory, Integer> categoryCounts = new EnumMap<>(CulinaryCategory.class);
    private TasteJournalCalculator.TasteSummary summary;

    public TasteJournalScreen(Player player) {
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

        drawCenteredNoShadow(graphics, title, left + PANEL_WIDTH / 2, top + 14, HearthGuiTheme.TITLE_INK);

        Component statsLine = Component.translatable(
            "hearthharvest.taste_journal.screen.stats",
            summary.uniqueDishes(),
            summary.bonusHearts()
        );
        drawCenteredNoShadow(graphics, statsLine, left + PANEL_WIDTH / 2, top + 27, HearthGuiTheme.SUBTITLE_INK);

        // Brass-framed walnut milestone progress bar (warm burnished gold -> jade at max)
        int barX = left + 24;
        int barY = top + 39;
        int barW = PANEL_WIDTH - 48;
        int barH = 8;
        graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF3D2614);
        graphics.outline(barX, barY, barW, barH, 0xFF8C6338);
        graphics.fill(barX + 1, barY + 1, barX + barW - 1, barY + 2, 0xFF29180B);
        float ratio = summary.atMaxBonus()
            ? 1.0F
            : (summary.nextMilestoneDishes() > 0 ? Math.min(1.0F, summary.uniqueDishes() / (float) summary.nextMilestoneDishes()) : 0.0F);
        int fillW = Math.round((barW - 2) * ratio);
        if (fillW > 0) {
            boolean maxed = summary.atMaxBonus();
            HearthGuiTheme.drawBeveledBarFill(
                graphics,
                barX + 1,
                barY + 1,
                fillW,
                barH - 2,
                maxed ? 0xFF68CC8E : 0xFFF3C862,
                maxed ? 0xFF3E9E6B : 0xFFD9942E,
                maxed ? 0xFF2C7A50 : 0xFFB06D1C
            );
        }
        for (int q = 1; q <= 3; q++) {
            int qx = barX + (barW * q) / 4;
            graphics.fill(qx, barY + 1, qx + 1, barY + barH - 1, 0x88381F0E);
        }
        Component nextText = summary.atMaxBonus()
            ? Component.translatable("tooltip.hearthharvest.taste_journal.max_reached")
            : Component.translatable("tooltip.hearthharvest.taste_journal.next_milestone", summary.dishesUntilNextHeart());
        drawCenteredNoShadow(graphics, nextText, left + PANEL_WIDTH / 2, top + 50, HearthGuiTheme.SUBTITLE_INK);

        // Subtle parchment divider above category breakdown
        graphics.fill(left + 16, top + 63, left + PANEL_WIDTH - 16, top + 64, 0xFFBE9E72);

        // Complete 2x4 category breakdown covering all 8 CulinaryCategory buckets
        int catY = top + 69;
        CulinaryCategory[] shownCategories = new CulinaryCategory[] {
            CulinaryCategory.SOUP_AND_STEW,
            CulinaryCategory.PLATED_MEAL,
            CulinaryCategory.HANDHELD,
            CulinaryCategory.DRINK,
            CulinaryCategory.DESSERT,
            CulinaryCategory.SNACK,
            CulinaryCategory.FEAST_PORTION,
            CulinaryCategory.OTHER
        };
        for (int i = 0; i < shownCategories.length; i++) {
            CulinaryCategory cat = shownCategories[i];
            int col = i % 2;
            int row = i / 2;
            int cx = left + 18 + col * 118;
            int cy = catY + row * 13;
            int cw = 114;
            int ch = 11;
            int count = categoryCounts.getOrDefault(cat, 0);
            graphics.fill(cx, cy, cx + cw, cy + ch, count > 0 ? 0xFFFAF2E1 : 0xFFE9DAC0);
            graphics.outline(cx, cy, cw, ch, count > 0 ? 0xFFC2A378 : 0xFFCDB898);
            graphics.text(font, Component.translatable(cat.translationKey()), cx + 4, cy + 2, HearthGuiTheme.LABEL_INK, false);
            String countStr = String.valueOf(count);
            graphics.text(
                font,
                Component.literal(countStr),
                cx + cw - font.width(countStr) - 4,
                cy + 2,
                count > 0 ? 0xFF2D7D4E : HearthGuiTheme.MUTED_INK,
                false
            );
        }

        // Subtle parchment divider above recent tasted gallery
        graphics.fill(left + 16, top + 124, left + PANEL_WIDTH - 16, top + 125, 0xFFBE9E72);

        // Recent tasted dishes icon gallery (up to 2 rows x 10 icons = 20 recent dishes)
        int gridLeft = left + (PANEL_WIDTH - 216) / 2;
        int gridTop = top + 141;
        graphics.text(font, Component.translatable("hearthharvest.taste_journal.screen.recent"), gridLeft, top + 129, HearthGuiTheme.LABEL_INK, false);
        int total = tastedStacks.size();
        int start = Math.max(0, total - 20);
        ItemStack hovered = ItemStack.EMPTY;
        for (int idx = start; idx < total; idx++) {
            int rel = idx - start;
            int col = rel % 10;
            int row = rel / 10;
            int ix = gridLeft + col * 22;
            int iy = gridTop + row * 22;
            boolean isHov = mouseX >= ix - 2 && mouseX < ix + 18 && mouseY >= iy - 2 && mouseY < iy + 18;
            graphics.fill(ix - 2, iy - 2, ix + 18, iy + 18, isHov ? 0xFFFFFBF0 : 0xFFFAF2E1);
            graphics.outline(ix - 2, iy - 2, 20, 20, isHov ? 0xFFC9781E : 0xFFC2A378);
            ItemStack dish = tastedStacks.get(idx);
            graphics.item(dish, ix, iy);
            if (isHov) {
                hovered = dish;
            }
        }

        int bx = left + (PANEL_WIDTH - DONE_W) / 2;
        int by = top + DONE_Y;
        boolean doneHovered = mouseX >= bx && mouseX < bx + DONE_W && mouseY >= by && mouseY < by + DONE_H;
        HearthGuiTheme.drawLeatherButton(graphics, font, bx, by, DONE_W, DONE_H, CommonComponents.GUI_DONE, true, doneHovered);

        if (!hovered.isEmpty()) {
            graphics.setTooltipForNextFrame(font, hovered, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() == 0) {
            int left = (width - PANEL_WIDTH) / 2;
            int top = (height - PANEL_HEIGHT) / 2;
            int bx = left + (PANEL_WIDTH - DONE_W) / 2;
            int by = top + DONE_Y;
            if (event.x() >= bx && event.x() < bx + DONE_W && event.y() >= by && event.y() < by + DONE_H) {
                if (minecraft != null) {
                    minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                }
                onClose();
                return true;
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    private void drawCenteredNoShadow(GuiGraphicsExtractor graphics, Component text, int centerX, int y, int color) {
        graphics.text(font, text, centerX - font.width(text) / 2, y, color, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
