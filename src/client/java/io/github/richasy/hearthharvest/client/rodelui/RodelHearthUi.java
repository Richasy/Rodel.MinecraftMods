package io.github.richasy.hearthharvest.client.rodelui;

import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.render.RodelItemSlotRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;

/**
 * Shared Rodel UI layout, theme-token telemetry widgets, and locked-slot ghost filter renderers
 * reused across all Hearth &amp; Harvest workstations and journals.
 */
final class RodelHearthUi {
    private RodelHearthUi() {}

    static boolean isCompact(float logicalWidth, float logicalHeight) {
        return logicalWidth < 980f || logicalHeight < 580f;
    }

    static float slotSize(boolean compact) {
        return compact ? 38f : 44f;
    }

    static float slotGap(boolean compact) {
        return compact ? 5f : 6f;
    }

    static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    static Badge.Tone thermalBadgeTone(ThermalTier tier) {
        return switch (tier) {
            case FRIGID, CHILLY -> Badge.Tone.INFO;
            case AMBIENT -> Badge.Tone.NEUTRAL;
            case WARM -> Badge.Tone.WARNING;
            case SCORCHING -> Badge.Tone.CRITICAL;
        };
    }

    static ChatFormatting thermalFormatting(ThermalTier tier) {
        return switch (tier) {
            case FRIGID, CHILLY -> ChatFormatting.AQUA;
            case AMBIENT -> ChatFormatting.GRAY;
            case WARM -> ChatFormatting.GOLD;
            case SCORCHING -> ChatFormatting.RED;
        };
    }

    static IconId thermalIcon(ThermalTier tier) {
        return tier.isHeated() ? IconId.FLAME : (tier.isChilled() ? IconId.WATER_DROP : IconId.CLOCK);
    }

    static void playClick(@Nullable Minecraft mc) {
        if (mc != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    static Rect toGuiRect(Rect logicalBounds) {
        float s = RodelScreenHost.DESIGN_SCALE;
        return new Rect(
            logicalBounds.x() * s,
            logicalBounds.y() * s,
            logicalBounds.width() * s,
            logicalBounds.height() * s
        );
    }

    static boolean containsGui(UiNode<?> node, double mouseXGui, double mouseYGui) {
        if (node == null || !node.isVisible()) {
            return false;
        }
        Rect gui = toGuiRect(node.transformedBounds());
        return !gui.isEmpty() && gui.contains((float) mouseXGui, (float) mouseYGui);
    }

    static void renderLockedSlotGhostItems(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        List<Slot> slots,
        Map<Slot, Rect> slotRectsGui,
        int inputSlotCount,
        IntPredicate isLocked,
        IntFunction<ItemStack> filterStackProvider
    ) {
        int limit = Math.min(inputSlotCount, slots.size());
        for (int i = 0; i < limit; i++) {
            if (!isLocked.test(i)) {
                continue;
            }
            Slot slot = slots.get(i);
            if (slot.hasItem()) {
                continue;
            }
            Rect rect = slotRectsGui.get(slot);
            if (rect == null || rect.isEmpty()) {
                continue;
            }
            ItemStack filter = filterStackProvider.apply(i);
            if (!filter.isEmpty()) {
                RodelItemSlotRenderer.renderNativeItem(graphics, filter, rect, true, i + 71);
            }
        }
    }

    static void renderLockedSlotGhostVeils(
        GuiGraphicsExtractor graphics,
        UiTheme theme,
        List<Slot> slots,
        Map<Slot, Rect> slotRectsGui,
        int inputSlotCount,
        IntPredicate isLocked,
        IntFunction<ItemStack> filterStackProvider
    ) {
        int limit = Math.min(inputSlotCount, slots.size());
        for (int i = 0; i < limit; i++) {
            if (!isLocked.test(i)) {
                continue;
            }
            Slot slot = slots.get(i);
            if (slot.hasItem()) {
                continue;
            }
            Rect rect = slotRectsGui.get(slot);
            if (rect == null || rect.isEmpty()) {
                continue;
            }
            ItemStack filter = filterStackProvider.apply(i);
            if (!filter.isEmpty()) {
                RodelItemSlotRenderer.renderSpatialGhostVeil(graphics, rect, theme);
            }
        }
    }

    static @Nullable Component lockedEmptySlotTooltip(
        Slot hovered,
        int inputSlotCount,
        IntPredicate isLocked,
        IntFunction<ItemStack> filterStackProvider
    ) {
        if (hovered == null || hovered.index < 0 || hovered.index >= inputSlotCount || hovered.hasItem()) {
            return null;
        }
        if (!isLocked.test(hovered.index)) {
            return null;
        }
        ItemStack filter = filterStackProvider.apply(hovered.index);
        return filter.isEmpty()
            ? Component.translatable("hearthharvest.container.slot_lock.blocked_empty").withStyle(ChatFormatting.RED)
            : Component.translatable("hearthharvest.container.slot_lock.pinned_item", filter.getHoverName()).withStyle(ChatFormatting.GOLD);
    }

    /**
     * 5-tier bidirectional thermal indicator strip for the Fermentation Keg, resolving every color
     * strictly from {@link UiTheme} semantic tokens.
     */
    static final class ThermalStripNode extends UiNode<ThermalStripNode> {
        private ThermalTier currentTier = ThermalTier.AMBIENT;
        private int minTierIndex = -1;
        private int maxTierIndex = -1;
        private boolean stalled;

        ThermalStripNode() {
            height(20f);
            minWidth(120f);
        }

        void update(ThermalTier tier, int minIdx, int maxIdx, boolean stalled) {
            boolean changed = this.currentTier != tier
                || this.minTierIndex != minIdx
                || this.maxTierIndex != maxIdx
                || this.stalled != stalled;
            this.currentTier = tier;
            this.minTierIndex = minIdx;
            this.maxTierIndex = maxIdx;
            this.stalled = stalled;
            if (changed) {
                markVisualDirty();
            }
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            SemanticPalette sem = theme.semantics();
            float trackY = r.y() + 4f;
            float trackH = Math.max(8f, r.height() - 8f);
            float segW = r.width() / 5f;

            int[] segColors = new int[] {
                sem.info(),
                ColorUtil.lerp(sem.info(), theme.surfaceHover(), 0.35f),
                ColorUtil.lerp(theme.surfaceHover(), theme.edge(), 0.45f),
                sem.warning(),
                sem.critical()
            };

            for (int i = 0; i < 5; i++) {
                Rect seg = new Rect(r.x() + i * segW, trackY, Math.max(1f, segW - 1f), trackH);
                boolean inReq = minTierIndex >= 0 && i >= minTierIndex && i <= maxTierIndex;
                float alpha = theme.isHighContrast() ? 1f : (inReq ? 0.92f : 0.46f);
                int col = ColorUtil.withAlpha(segColors[i], alpha);
                canvas.surface(seg, 0f, col, col, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                if (inReq) {
                    int reqBar = stalled ? sem.critical() : theme.primary();
                    canvas.surface(
                        new Rect(seg.x(), trackY - 2f, seg.width(), 2f),
                        0f, reqBar, reqBar, 0f, 0, BevelStyle.FLAT, 0, 0, 0
                    );
                }
            }
            canvas.surface(
                new Rect(r.x(), trackY, r.width(), trackH),
                0f, 0, 0, 1f, theme.edge(), BevelStyle.FLAT, 0, 0, 0
            );

            int activeIdx = Math.max(0, Math.min(4, currentTier.level() + 2));
            float markerX = r.x() + activeIdx * segW + segW * 0.5f - 2.5f;
            Rect marker = new Rect(markerX, r.y() + 1f, 5f, r.height() - 2f);
            int markerFill = theme.isHighContrast() ? theme.focus() : theme.primary();
            canvas.surface(marker, 0f, markerFill, markerFill, 1f, theme.surface(), BevelStyle.FLAT, 0, 0, 0);
        }
    }

    /**
     * Vertical 3-dose sight-glass water level meter for the Copper Kettle using theme info tokens.
     */
    static final class WaterGaugeNode extends UiNode<WaterGaugeNode> {
        private int level;
        private int maxLevel = 3;

        WaterGaugeNode() {
            size(22f, 66f);
        }

        void update(int level, int maxLevel) {
            int clampedMax = Math.max(1, maxLevel);
            int clamped = Math.max(0, Math.min(clampedMax, level));
            if (this.level != clamped || this.maxLevel != clampedMax) {
                this.level = clamped;
                this.maxLevel = clampedMax;
                markVisualDirty();
            }
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            SemanticPalette sem = theme.semantics();
            canvas.surface(
                r, 0f, sem.inputSurface(), sem.inputSurface(), 1f, theme.edge(), BevelStyle.INSET,
                theme.bevelHighlight(), theme.bevelShadow(), 0
            );
            float pad = 3f;
            float innerW = Math.max(1f, r.width() - pad * 2f);
            float innerH = Math.max(1f, r.height() - pad * 2f);
            float segGap = 2f;
            float segH = (innerH - segGap * (maxLevel - 1)) / maxLevel;
            for (int i = 0; i < maxLevel; i++) {
                float sy = r.bottom() - pad - (i + 1) * segH - i * segGap;
                Rect seg = new Rect(r.x() + pad, sy, innerW, segH);
                boolean filled = i < level;
                int fillCol = filled
                    ? (theme.isHighContrast() ? theme.primary() : sem.info())
                    : ColorUtil.withAlpha(theme.edge(), 0.24f);
                canvas.surface(seg, 0f, fillCol, fillCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }
}
