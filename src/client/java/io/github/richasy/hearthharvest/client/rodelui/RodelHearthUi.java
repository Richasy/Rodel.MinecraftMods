package io.github.richasy.hearthharvest.client.rodelui;

import io.github.richasy.hearthharvest.api.thermal.ThermalTier;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.ContainerPalette;
import io.github.richasy.rodel.ui.core.theme.EditorialCtaPalette;
import io.github.richasy.rodel.ui.core.theme.HudPalette;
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
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;

/**
 * Shared Rodel UI layout, theme-token telemetry widgets, and locked-slot ghost filter renderers
 * reused across all Hearth &amp; Harvest workstations and journals.
 */
final class RodelHearthUi {
    static final Function<UiTheme, Integer> HEARTH_PRIMARY = t -> t.containers().emberOrange();
    static final Function<UiTheme, Integer> HEARTH_SECONDARY = t -> t.containers().brassGold();
    static final Function<UiTheme, Integer> KEG_PRIMARY = t -> t.containers().oakAmber();
    static final Function<UiTheme, Integer> KEG_SECONDARY = t -> t.containers().brassGold();
    static final Function<UiTheme, Integer> KETTLE_PRIMARY = t -> t.containers().copperWarm();
    static final Function<UiTheme, Integer> KETTLE_SECONDARY = t -> t.containers().beaconCyan();
    static final Function<UiTheme, Integer> AQUATIC_PRIMARY = t -> t.containers().cartographyTeal();
    static final Function<UiTheme, Integer> AQUATIC_SECONDARY = t -> t.containers().beaconCyan();
    static final Function<UiTheme, Integer> POND_PRIMARY = t -> t.containers().cartographyTeal();
    static final Function<UiTheme, Integer> POND_SECONDARY = t -> t.containers().emeraldJade();
    static final Function<UiTheme, Integer> TACKLE_PRIMARY = t -> t.containers().oakAmber();
    static final Function<UiTheme, Integer> TACKLE_SECONDARY = t -> t.containers().cartographyTeal();
    static final Function<UiTheme, Integer> CAGE_PRIMARY = t -> t.containers().emeraldJade();
    static final Function<UiTheme, Integer> CAGE_SECONDARY = t -> t.containers().beaconCyan();
    static final Function<UiTheme, Integer> FOLIO_PRIMARY = t -> t.containers().copperWarm();
    static final Function<UiTheme, Integer> FOLIO_SECONDARY = t -> t.containers().brassGold();
    static final Function<UiTheme, Integer> ANGLER_PRIMARY = t -> t.containers().cartographyTeal();
    static final Function<UiTheme, Integer> ANGLER_SECONDARY = t -> t.containers().brassGold();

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
     * Paints an architectural carved recessed cell matching {@code SlotWellNode}'s shadow walls,
     * catchlight ledge, and luminous selection / hover accent framing across Dark, Light, and HC.
     */
    static void paintCarvedCell(
        SceneCanvas canvas,
        UiTheme theme,
        Rect r,
        boolean populated,
        boolean selected,
        boolean hovered,
        int accent
    ) {
        if (r.isEmpty()) {
            return;
        }
        float radius = theme.cornerRadius();
        HudPalette hud = theme.hud();
        if (theme.isHighContrast()) {
            int border = (selected || hovered) ? theme.focus() : theme.edge();
            canvas.surface(r, 0f, hud.slotFill(), hud.slotFill(), selected || hovered ? 2f : 1f, border, BevelStyle.FLAT, 0, 0, 0);
            return;
        }

        int resolvedAccent = accent != 0 ? accent : (theme.isLight() ? theme.primary() : theme.editorialCta().fillTop());
        float alphaScale = populated ? 1.0f : 0.45f;
        int fillTop;
        int fillBot;
        if (theme.isLight()) {
            fillTop = ColorUtil.withAlpha(ColorUtil.lerp(hud.slotFill(), theme.ink(), populated ? 0.11f : 0.05f), 0.84f * alphaScale);
            fillBot = ColorUtil.withAlpha(ColorUtil.lerp(hud.slotFill(), theme.ink(), populated ? 0.06f : 0.02f), 0.76f * alphaScale);
        } else {
            int shadow = ColorUtil.withAlpha(theme.shadow(), 0.72f);
            fillTop = ColorUtil.withAlpha(ColorUtil.lerp(hud.slotFill(), shadow, populated ? 0.34f : 0.18f), 0.84f * alphaScale);
            fillBot = ColorUtil.withAlpha(hud.slotFill(), 0.74f * alphaScale);
        }
        canvas.surface(r, radius, fillTop, fillBot, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

        int insetShadow = theme.isLight()
            ? ColorUtil.withAlpha(theme.ink(), 0.22f * alphaScale)
            : ColorUtil.withAlpha(theme.shadow(), 0.76f * alphaScale);
        int insetRim = theme.isLight()
            ? ColorUtil.withAlpha(theme.bevelHighlight(), 0.88f * alphaScale)
            : ColorUtil.withAlpha(theme.bevelHighlight(), 0.14f * alphaScale);
        canvas.surface(new Rect(r.x(), r.y(), r.width(), 1.5f), radius, insetShadow, insetShadow, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        canvas.surface(new Rect(r.x(), r.y(), 1.5f, r.height()), radius, insetShadow, insetShadow, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        canvas.surface(new Rect(r.x() + 1f, r.bottom() - 1f, Math.max(0f, r.width() - 1f), 1f), radius, insetRim, insetRim, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        canvas.surface(new Rect(r.right() - 1f, r.y() + 1f, 1f, Math.max(0f, r.height() - 1f)), radius, insetRim, insetRim, 0f, 0, BevelStyle.FLAT, 0, 0, 0);

        int outerBorder = ColorUtil.withAlpha(theme.edge(), (theme.isLight() ? 0.56f : 0.44f) * (populated ? 1f : 0.65f));
        canvas.surface(r, radius, 0, 0, 1.0f, outerBorder, BevelStyle.FLAT, 0, 0, 0);

        if (selected) {
            canvas.shadow(r.outset(1f), radius, 7f, 0f, 0f, 1f, ColorUtil.withAlpha(resolvedAccent, theme.isLight() ? 0.22f : 0.30f), false, true);
            int wash = ColorUtil.withAlpha(resolvedAccent, theme.isLight() ? 0.14f : 0.18f);
            canvas.surface(r, radius, wash, wash, 1.5f, resolvedAccent, BevelStyle.FLAT, 0, 0, 0);
        } else if (hovered && populated) {
            EditorialCtaPalette cta = theme.editorialCta();
            int wash = ColorUtil.withAlpha(resolvedAccent, theme.isLight() ? 0.12f : 0.15f);
            canvas.surface(r, radius, wash, wash, 1.5f, resolvedAccent, BevelStyle.FLAT, 0, 0, 0);
            int glint = ColorUtil.withAlpha(cta.glint(), theme.isLight() ? 0.72f : 0.90f);
            canvas.surface(new Rect(r.x() + 1.5f, r.y() + 1.5f, 6f, 1.25f), radius, glint, glint, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(r.x() + 1.5f, r.y() + 1.5f, 1.25f, 6f), radius, glint, glint, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    /** Paints precision Rodel corner drafting brackets inside a telemetry or station region. */
    static void paintDraftingBrackets(SceneCanvas canvas, UiTheme theme, Rect r, int color, float len) {
        if (r.isEmpty() || theme.isHighContrast()) {
            return;
        }
        float t = 1.25f;
        canvas.surface(new Rect(r.x(), r.y(), len, t), 0f, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        canvas.surface(new Rect(r.x(), r.y(), t, len), 0f, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        canvas.surface(new Rect(r.right() - len, r.y(), len, t), 0f, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        canvas.surface(new Rect(r.right() - t, r.y(), t, len), 0f, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        canvas.surface(new Rect(r.x(), r.bottom() - t, len, t), 0f, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        canvas.surface(new Rect(r.x(), r.bottom() - len, t, len), 0f, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        canvas.surface(new Rect(r.right() - len, r.bottom() - t, len, t), 0f, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        canvas.surface(new Rect(r.right() - t, r.bottom() - len, t, len), 0f, color, color, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
    }

    /** Paints Rodel's stepped architectural progress flow arrow matching vanilla smelting &amp; brewing studios. */
    static void paintFlowArrow(SceneCanvas canvas, UiTheme theme, Rect arrowRect, float progress, boolean lit, int accent) {
        if (arrowRect.isEmpty()) {
            return;
        }
        float clamped = Math.max(0f, Math.min(1f, progress));
        int trackColor = theme.isHighContrast()
            ? ColorUtil.withAlpha(theme.edge(), 0.70f)
            : ColorUtil.withAlpha(theme.ink(), theme.isLight() ? 0.18f : 0.22f);
        int activeColor = theme.isHighContrast() ? theme.focus() : accent;

        float shaftH = Math.max(4f, Math.round(arrowRect.height() * 0.28f));
        float headW = Math.max(10f, Math.round(arrowRect.width() * 0.34f));
        float shaftW = Math.max(6f, arrowRect.width() - headW);
        float midY = arrowRect.y() + arrowRect.height() * 0.5f;

        if (lit && !theme.isHighContrast()) {
            canvas.shadow(
                new Rect(arrowRect.x(), midY - shaftH * 0.5f, shaftW + headW * 0.6f, shaftH),
                0f, 6f, 0f, 0f, 0f, ColorUtil.withAlpha(activeColor, 0.30f), false, true
            );
        }

        int baseCol = lit && clamped >= 0.99f ? activeColor : trackColor;
        canvas.surface(new Rect(arrowRect.x(), midY - shaftH * 0.5f, shaftW, shaftH), 0f, baseCol, baseCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        int steps = Math.max(5, Math.round(headW * 0.5f));
        float stepW = headW / steps;
        for (int i = 0; i < steps; i++) {
            float t = 1f - (float) i / steps;
            float sliceH = Math.max(2f, arrowRect.height() * t);
            float sx = arrowRect.x() + shaftW + i * stepW;
            float fillEnd = arrowRect.x() + arrowRect.width() * clamped;
            int sliceCol = (lit && clamped >= 0.99f) || sx < fillEnd ? activeColor : trackColor;
            canvas.surface(new Rect(sx, midY - sliceH * 0.5f, stepW + 0.5f, sliceH), 0f, sliceCol, sliceCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
        if (clamped > 0.01f && clamped < 0.99f) {
            float fillW = Math.min(shaftW, arrowRect.width() * clamped);
            canvas.surface(new Rect(arrowRect.x(), midY - shaftH * 0.5f, fillW, shaftH), 0f, activeColor, activeColor, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
    }

    /**
     * Standalone architectural progress flow arrow widget replacing flat generic progress bars
     * in workstations like Keg, Crab Trap, and Aquaculture Cage.
     */
    static final class FlowArrowNode extends UiNode<FlowArrowNode> {
        private final Function<UiTheme, Integer> accentResolver;
        private float progress;
        private boolean lit;

        FlowArrowNode(Function<UiTheme, Integer> accentResolver) {
            this.accentResolver = accentResolver;
            size(68f, 18f);
        }

        void update(float progress, boolean lit) {
            float c = Math.max(0f, Math.min(1f, progress));
            if (Math.abs(this.progress - c) > 0.002f || this.lit != lit) {
                this.progress = c;
                this.lit = lit;
                markVisualDirty();
            }
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (!r.isEmpty()) {
                UiTheme theme = ctx.theme();
                paintFlowArrow(canvas, theme, r, progress, lit, accentResolver.apply(theme));
            }
        }
    }

    /**
     * Signature thermal studio core for Cooking Pot &amp; Copper Kettle combining a glowing thermal
     * hearth emblem, architectural flow arrow, drafting brackets, and live heat status readout.
     */
    static final class HearthThermalCoreNode extends UiNode<HearthThermalCoreNode> {
        private final Function<UiTheme, Integer> accentResolver;
        private float progress;
        private ThermalTier tier = ThermalTier.AMBIENT;
        private String statusText = "";

        HearthThermalCoreNode(Function<UiTheme, Integer> accentResolver) {
            this.accentResolver = accentResolver;
            size(96f, 76f);
        }

        void update(float progress, ThermalTier tier, String statusText) {
            float c = Math.max(0f, Math.min(1f, progress));
            String safe = statusText != null ? statusText : "";
            if (Math.abs(this.progress - c) > 0.002f || this.tier != tier || !this.statusText.equals(safe)) {
                this.progress = c;
                this.tier = tier;
                this.statusText = safe;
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
            ContainerPalette cp = theme.containers();
            boolean heated = tier.isHeated();
            int thermalCol = theme.isHighContrast()
                ? theme.focus()
                : switch (tier) {
                    case SCORCHING -> cp.redstoneCrimson();
                    case WARM -> cp.emberOrange();
                    case CHILLY, FRIGID -> cp.beaconCyan();
                    case AMBIENT -> accentResolver.apply(theme);
                };

            if (!theme.isHighContrast()) {
                int plateFill = theme.isLight()
                    ? ColorUtil.withAlpha(ColorUtil.lerp(theme.surface(), thermalCol, heated ? 0.08f : 0.02f), 0.56f)
                    : ColorUtil.withAlpha(ColorUtil.lerp(theme.shadow(), thermalCol, heated ? 0.14f : 0.04f), 0.36f);
                int plateBorder = ColorUtil.withAlpha(heated ? thermalCol : theme.edge(), heated ? 0.32f : 0.24f);
                canvas.surface(r, theme.cornerRadius(), plateFill, plateFill, 1f, plateBorder, BevelStyle.FLAT, 0, 0, 0);
            }

            paintDraftingBrackets(
                canvas,
                theme,
                new Rect(r.x() + 2f, r.y() + 2f, Math.max(8f, r.width() - 4f), Math.max(8f, r.height() - 4f)),
                ColorUtil.withAlpha(heated ? thermalCol : theme.edge(), heated ? 0.52f : 0.30f),
                7f
            );

            float arrowW = Math.min(72f, Math.max(40f, r.width() - 18f));
            Rect arrowRect = new Rect(r.x() + (r.width() - arrowW) * 0.5f, r.y() + 10f, arrowW, 18f);
            paintFlowArrow(canvas, theme, arrowRect, progress, heated || progress > 0.01f, thermalCol);

            float iconSz = 16f;
            float ix = r.x() + (r.width() - iconSz) * 0.5f;
            float iy = arrowRect.bottom() + 8f;
            if (heated && !theme.isHighContrast()) {
                Rect halo = new Rect(ix - 4f, iy - 3f, iconSz + 8f, iconSz + 6f);
                canvas.shadow(halo, 0f, 10f, 0f, 0f, 0f, ColorUtil.withAlpha(thermalCol, theme.isLight() ? 0.28f : 0.44f), false, true);
            }
            int iconCol = heated
                ? thermalCol
                : (tier.isChilled() ? cp.beaconCyan() : ColorUtil.withAlpha(theme.muted(), 0.55f));
            canvas.icon(thermalIcon(tier), ix, iy, iconSz, iconCol, false);

            if (!statusText.isEmpty()) {
                int textCol = heated
                    ? (theme.isHighContrast() ? theme.focus() : ColorUtil.lerp(thermalCol, theme.ink(), theme.isLight() ? 0.25f : 0.22f))
                    : theme.muted();
                canvas.text(
                    statusText,
                    r.x() + 4f,
                    iy + iconSz + 4f,
                    Math.max(0f, r.width() - 8f),
                    FontRole.UI_SEMIBOLD,
                    10.5f,
                    textCol,
                    DrawCommand.TextAlign.CENTER,
                    true
                );
            }
        }
    }

    /**
     * Brass architectural schematic connector linking the Tackle Box's hero Fishing Rod pedestal
     * to the vertical Hook / Bobber / Bait accessory wells.
     */
    static final class RigConnectorNode extends UiNode<RigConnectorNode> {
        RigConnectorNode() {
            size(18f, 128f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            int lineCol = theme.isHighContrast()
                ? theme.edge()
                : ColorUtil.withAlpha(theme.containers().brassGold(), theme.isLight() ? 0.62f : 0.56f);
            float midX = Math.round(r.x() + r.width() * 0.5f);
            float midY = Math.round(r.y() + r.height() * 0.5f);
            float topY = Math.round(r.y() + r.height() * 0.16f);
            float botY = Math.round(r.y() + r.height() * 0.84f);
            canvas.surface(new Rect(r.x(), midY, midX - r.x(), 1.5f), 0f, lineCol, lineCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(midX, topY, 1.5f, Math.max(2f, botY - topY)), 0f, lineCol, lineCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(midX, topY, r.right() - midX, 1.5f), 0f, lineCol, lineCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(midX, midY, r.right() - midX, 1.5f), 0f, lineCol, lineCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            canvas.surface(new Rect(midX, botY, r.right() - midX, 1.5f), 0f, lineCol, lineCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
        }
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
            height(22f);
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
            ContainerPalette cp = theme.containers();
            float iconSz = 11f;
            float barX = r.x() + iconSz + 4f;
            float barW = Math.max(40f, r.width() - (iconSz + 4f) * 2f);
            float trackY = r.y() + 5f;
            float trackH = Math.max(8f, r.height() - 10f);
            float segW = barW / 5f;

            canvas.icon(IconId.WATER_DROP, r.x(), r.y() + (r.height() - iconSz) * 0.5f, iconSz, cp.beaconCyan(), false);
            canvas.icon(IconId.FLAME, r.right() - iconSz, r.y() + (r.height() - iconSz) * 0.5f, iconSz, cp.emberOrange(), false);

            int[] segColors = new int[] {
                cp.beaconCyan(),
                cp.cartographyTeal(),
                ColorUtil.lerp(theme.surfaceHover(), theme.edge(), 0.45f),
                cp.emberOrange(),
                cp.redstoneCrimson()
            };

            for (int i = 0; i < 5; i++) {
                Rect seg = new Rect(barX + i * segW, trackY, Math.max(1f, segW - 1f), trackH);
                boolean inReq = minTierIndex >= 0 && i >= minTierIndex && i <= maxTierIndex;
                float alpha = theme.isHighContrast() ? 1f : (inReq ? 0.94f : 0.52f);
                int col = ColorUtil.withAlpha(segColors[i], alpha);
                canvas.surface(seg, 0f, col, col, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                if (inReq) {
                    int reqBar = stalled ? sem.critical() : cp.brassGold();
                    canvas.surface(
                        new Rect(seg.x(), trackY - 3f, seg.width(), 2.5f),
                        0f, reqBar, reqBar, 0f, 0, BevelStyle.FLAT, 0, 0, 0
                    );
                }
            }
            canvas.surface(
                new Rect(barX, trackY, barW, trackH),
                0f, 0, 0, 1f, theme.edge(), BevelStyle.FLAT, 0, 0, 0
            );

            int activeIdx = Math.max(0, Math.min(4, currentTier.level() + 2));
            float markerX = barX + activeIdx * segW + segW * 0.5f - 2.5f;
            Rect marker = new Rect(markerX, r.y() + 1f, 5f, r.height() - 2f);
            int markerFill = theme.isHighContrast() ? theme.focus() : segColors[activeIdx];
            if (!theme.isHighContrast()) {
                canvas.shadow(marker.outset(1f), 0f, 6f, 0f, 0f, 0f, ColorUtil.withAlpha(markerFill, 0.48f), false, true);
            }
            canvas.surface(marker, 0f, markerFill, markerFill, 1f, theme.surface(), BevelStyle.FLAT, 0, 0, 0);
        }
    }

    /**
     * Vertical 3-dose sight-glass water level meter for the Copper Kettle with luminous cyan depth
     * gradient, glass specular reflection strip, and copper/brass meniscus markings.
     */
    static final class WaterGaugeNode extends UiNode<WaterGaugeNode> {
        private int level;
        private int maxLevel = 3;

        WaterGaugeNode() {
            size(26f, 76f);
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
            ContainerPalette cp = theme.containers();
            int bezelBorder = theme.isHighContrast()
                ? theme.edge()
                : ColorUtil.withAlpha(cp.copperWarm(), theme.isLight() ? 0.65f : 0.72f);
            canvas.surface(
                r, 0f, sem.inputSurface(), sem.inputSurface(), 1.25f, bezelBorder, BevelStyle.INSET,
                theme.bevelHighlight(), theme.bevelShadow(), 0
            );
            float pad = 3.5f;
            float innerW = Math.max(1f, r.width() - pad * 2f);
            float innerH = Math.max(1f, r.height() - pad * 2f);
            float segGap = 2.5f;
            float segH = (innerH - segGap * (maxLevel - 1)) / maxLevel;
            for (int i = 0; i < maxLevel; i++) {
                float sy = r.bottom() - pad - (i + 1) * segH - i * segGap;
                Rect seg = new Rect(r.x() + pad, sy, innerW, segH);
                boolean filled = i < level;
                if (filled) {
                    int topCol = theme.isHighContrast() ? theme.primary() : cp.beaconCyan();
                    int botCol = theme.isHighContrast() ? theme.primary() : cp.cartographyTeal();
                    if (!theme.isHighContrast()) {
                        canvas.shadow(seg, 0f, 5f, 0f, 0f, 0f, ColorUtil.withAlpha(topCol, 0.28f), false, true);
                    }
                    canvas.surface(seg, 0f, topCol, botCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                    if (!theme.isHighContrast() && i == level - 1) {
                        int meniscus = ColorUtil.lerp(topCol, theme.bevelHighlight(), 0.65f);
                        canvas.surface(new Rect(seg.x(), seg.y(), seg.width(), 1.5f), 0f, meniscus, meniscus, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                    }
                } else {
                    int emptyCol = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.20f : 0.22f);
                    canvas.surface(seg, 0f, emptyCol, emptyCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                }
            }
            if (!theme.isHighContrast()) {
                int sheen = ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.42f : 0.20f);
                canvas.surface(new Rect(r.x() + pad + 1.5f, r.y() + pad, 2.5f, innerH), 0f, sheen, sheen, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }
}
