package io.github.richasy.hearthharvest.client.rodelui;

import io.github.richasy.hearthharvest.api.fishing.BlindBoxRarity;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.client.hud.FishingReelHudOverlay;
import io.github.richasy.hearthharvest.content.fishing.FishingNetworking;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.SemanticPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.AnchorSlot;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.DynamicLabel;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.mc.api.PublishedHudFrame;
import io.github.richasy.rodel.ui.mc.api.RodelHudHost;
import io.github.richasy.rodel.ui.mc.api.RodelUiExtensions;
import io.github.richasy.rodel.ui.mc.render.RodelItemSlotRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Rodel UI {@link RodelHudHost}-backed fishing crosshair tension gauge and top-center celebratory
 * reveal banner with real-time localized progressive blur, 60Hz offscreen foreground caching,
 * automatic Boss Bar clearance coordination, and deterministic shutdown cleanup.
 */
final class RodelFishingHudOverlay {
    private static final String REVEAL_ICON_ANCHOR = "hh-fishing-reveal-icon";
    private static final RodelHudHost HUD_HOST = new RodelHudHost("hearthharvest_fishing_hud");

    private static boolean mounted;
    private static SurfacePanel revealBanner;
    private static DynamicLabel revealHeaderLabel;
    private static DynamicLabel revealDetailLabel;
    private static AnchorSlot revealIconSlot;

    private static SurfacePanel tensionPanel;
    private static TensionGaugeNode tensionNode;
    private static SurfacePanel relaxedPanel;
    private static DynamicLabel relaxedLabel;

    private static boolean lastRevealVisible;
    private static boolean lastTensionVisible;
    private static boolean lastRelaxedVisible;
    private static float lastBannerTopLogical = -1f;
    private static float lastGaugeLeftLogical = -1f;
    private static float lastGaugeTopLogical = -1f;
    private static float lastRelaxedLeftLogical = -1f;
    private static float lastRelaxedTopLogical = -1f;
    private static String lastRevealHeader = "";
    private static String lastRevealDetail = "";

    private RodelFishingHudOverlay() {}

    private static void ensureMounted() {
        if (mounted) {
            return;
        }

        revealIconSlot = Ui.anchorSlot(REVEAL_ICON_ANCHOR)
            .id("hh-hud-reveal-icon")
            .size(36f, 36f)
            .shrink(0f);

        revealHeaderLabel = Ui.dynamicLabel("")
            .id("hh-hud-reveal-header")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(13f)
            .color(UiTheme::ink)
            .widthPercent(1f);

        revealDetailLabel = Ui.dynamicLabel("")
            .id("hh-hud-reveal-detail")
            .fontRole(FontRole.UI_REGULAR)
            .fontSize(11.5f)
            .color(UiTheme::muted)
            .widthPercent(1f);

        Box revealTextCol = Ui.column()
            .grow(1f)
            .minWidth(0f)
            .gap(2f)
            .children(revealHeaderLabel, revealDetailLabel);

        revealBanner = Ui.panel()
            .id("hh-hud-reveal-banner")
            .localBlur(true)
            .elevatedShadow(true)
            .topCrownBar(true)
            .ornament(SurfaceOrnamentPayload.MOTIF_NAUTILUS_SPIRAL, SurfaceOrnamentPayload.ROLE_HEADER)
            .ornamentIntensities(0.36f, 0.24f)
            .row()
            .alignItems(FlexAlign.CENTER)
            .gap(10f)
            .absolute()
            .top(28f)
            .width(380f)
            .height(64f)
            .padding(12f, 10f, 14f, 10f)
            .visible(false)
            .children(revealIconSlot, revealTextCol);

        tensionNode = new TensionGaugeNode()
            .id("hh-hud-tension-node")
            .size(44f, 168f);

        tensionPanel = Ui.panel()
            .id("hh-hud-tension-panel")
            .localBlur(true)
            .elevatedShadow(true)
            .ornament(SurfaceOrnamentPayload.MOTIF_NAUTILUS_SPIRAL, SurfaceOrnamentPayload.ROLE_SUPPORT)
            .ornamentIntensities(0.28f, 0.18f)
            .column()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .absolute()
            .width(56f)
            .height(184f)
            .padding(6f, 8f, 6f, 8f)
            .visible(false)
            .children(tensionNode);

        relaxedLabel = Ui.dynamicLabel(RodelHearthUi.tr("hearthharvest.hud.reel_now"))
            .id("hh-hud-relaxed-label")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(12.5f)
            .color(UiTheme::ink);

        relaxedPanel = Ui.panel()
            .id("hh-hud-relaxed-panel")
            .localBlur(true)
            .elevatedShadow(true)
            .leftAccentBar(true)
            .ornament(SurfaceOrnamentPayload.MOTIF_NAUTILUS_SPIRAL, SurfaceOrnamentPayload.ROLE_SUPPORT)
            .ornamentIntensities(0.34f, 0.20f)
            .row()
            .alignItems(FlexAlign.CENTER)
            .gap(6f)
            .absolute()
            .height(34f)
            .padding(10f, 6f, 12f, 6f)
            .visible(false)
            .children(
                Ui.icon(IconId.SPARKLE).size(14f, 14f),
                relaxedLabel
            );

        Box root = Ui.box()
            .id("hh-fishing-hud-root")
            .fillSize()
            .children(revealBanner, tensionPanel, relaxedPanel);

        HUD_HOST.setRoot(root);
        mounted = true;
    }

    static void render(
        GuiGraphicsExtractor graphics,
        Minecraft mc,
        FishingNetworking.@Nullable ReelStatePayload activeReel,
        FishingNetworking.@Nullable RevealToastPayload activeToast,
        ItemStack toastIcon,
        int revealToastTicks,
        int revealDurationTicks,
        float partialTick
    ) {
        if (mc.gui != null && mc.gui.screen() != null) {
            return;
        }
        boolean showReel = activeReel != null && activeReel.active();
        boolean showReveal = activeToast != null && revealToastTicks > 0;
        if (!showReel && !showReveal) {
            return;
        }
        ensureMounted();

        int guiW = graphics.guiWidth();
        int guiH = graphics.guiHeight();
        float logicalW = guiW / RodelHudHost.DESIGN_SCALE;
        float logicalH = guiH / RodelHudHost.DESIGN_SCALE;
        boolean structuralChanged = false;

        // 1. Crosshair Tension Gauge or Relaxed Cue
        boolean showTension = showReel && !activeReel.relaxedMode();
        boolean showRelaxed = showReel && activeReel.relaxedMode();

        if (showTension != lastTensionVisible) {
            lastTensionVisible = showTension;
            tensionPanel.visible(showTension);
            structuralChanged = true;
        }
        if (showTension) {
            float gx = Math.round(logicalW * 0.5f + 34f);
            float gy = Math.round(logicalH * 0.5f - 92f);
            if (Math.abs(gx - lastGaugeLeftLogical) > 0.5f || Math.abs(gy - lastGaugeTopLogical) > 0.5f) {
                lastGaugeLeftLogical = gx;
                lastGaugeTopLogical = gy;
                tensionPanel.left(gx).top(gy);
                structuralChanged = true;
            }
            tensionNode.update(activeReel);
            HUD_HOST.markVisualDirty();
        }

        if (showRelaxed != lastRelaxedVisible) {
            lastRelaxedVisible = showRelaxed;
            relaxedPanel.visible(showRelaxed);
            structuralChanged = true;
        }
        if (showRelaxed) {
            float rx = Math.round(logicalW * 0.5f + 34f);
            float ry = Math.round(logicalH * 0.5f - 17f);
            if (Math.abs(rx - lastRelaxedLeftLogical) > 0.5f || Math.abs(ry - lastRelaxedTopLogical) > 0.5f) {
                lastRelaxedLeftLogical = rx;
                lastRelaxedTopLogical = ry;
                relaxedPanel.left(rx).top(ry);
                structuralChanged = true;
            }
        }

        // 2. Top-Center Celebratory Reveal Banner with Boss-Bar Clearance Coordination
        float bannerOpacity = 1f;
        if (showReveal) {
            float elapsed = (revealDurationTicks - revealToastTicks) + partialTick;
            float slideIn = Mth.clamp(elapsed / 8.0F, 0.0F, 1.0F);
            float fadeOut = Mth.clamp((revealToastTicks - partialTick) / 12.0F, 0.0F, 1.0F);
            float eased = 1.0F - (1.0F - slideIn) * (1.0F - slideIn);
            bannerOpacity = fadeOut;

            int bossClearanceGuiPx = RodelUiExtensions.isRodelHudActive()
                ? RodelUiExtensions.activeBossBarHeightGuiPx()
                : FishingReelHudOverlay.vanillaBossBarOffsetGuiPx(mc, guiH);
            float targetTopGui = 14.0F + bossClearanceGuiPx + (bossClearanceGuiPx > 0 ? 6.0F : 0.0F);
            float targetTopLogical = targetTopGui / RodelHudHost.DESIGN_SCALE;
            float curTopLogical = Math.round(Mth.lerp(eased, -70.0F, targetTopLogical));
            float bannerLeftLogical = Math.round((logicalW - 380f) * 0.5f);

            if (!lastRevealVisible) {
                lastRevealVisible = true;
                revealBanner.visible(true);
                structuralChanged = true;
            }
            if (Math.abs(curTopLogical - lastBannerTopLogical) > 0.5f) {
                lastBannerTopLogical = curTopLogical;
                revealBanner.left(bannerLeftLogical).top(curTopLogical);
                structuralChanged = true;
            }

            String header = formatRevealHeader(activeToast);
            String detail = formatRevealDetail(activeToast, toastIcon);
            if (!header.equals(lastRevealHeader) || !detail.equals(lastRevealDetail)) {
                lastRevealHeader = header;
                lastRevealDetail = detail;
                revealHeaderLabel.setDynamicText(header);
                revealDetailLabel.setDynamicText(detail);
                HUD_HOST.markImmediateDirty();
            }
        } else if (lastRevealVisible) {
            lastRevealVisible = false;
            revealBanner.visible(false);
            structuralChanged = true;
        }

        if (structuralChanged) {
            HUD_HOST.markStructuralDirty();
        }

        PublishedHudFrame frame = HUD_HOST.prepareAndEmitBackdropBlur(mc, graphics);
        if (frame != null && frame.hasForeground()) {
            graphics.nextStratum();
            HUD_HOST.emitForeground(graphics, frame, showReel ? 1.0f : bannerOpacity);
            if (showReveal && !toastIcon.isEmpty() && bannerOpacity > 0.1f) {
                Rect iconRectGui = frame.anchor(REVEAL_ICON_ANCHOR);
                if (iconRectGui != null && !iconRectGui.isEmpty()) {
                    graphics.nextStratum();
                    RodelItemSlotRenderer.renderNativeItem(graphics, toastIcon, iconRectGui, false, 901);
                }
            }
        }
    }

    static void onDisconnect() {
        lastRevealVisible = false;
        lastTensionVisible = false;
        lastRelaxedVisible = false;
        lastBannerTopLogical = -1f;
        lastRevealHeader = "";
        lastRevealDetail = "";
        HUD_HOST.resetClock();
    }

    static void close() {
        HUD_HOST.close();
        mounted = false;
        lastRevealVisible = false;
        lastTensionVisible = false;
        lastRelaxedVisible = false;
        lastBannerTopLogical = -1f;
        lastRevealHeader = "";
        lastRevealDetail = "";
    }

    private static String formatRevealHeader(FishingNetworking.RevealToastPayload toast) {
        BlindBoxRarity rarity = parseRarity(toast.rarityName());
        Component header = toast.titleKey().isBlank()
            ? Component.translatable(rarity.translationKey())
            : Component.translatable(toast.titleKey());
        return header.getString();
    }

    private static String formatRevealDetail(FishingNetworking.RevealToastPayload toast, ItemStack icon) {
        StringBuilder sb = new StringBuilder();
        sb.append(icon.isEmpty() ? toast.subjectItemId() : icon.getHoverName().getString());
        if (toast.lengthCm() > 0) {
            sb.append(" · ").append(toast.lengthCm()).append("cm");
        }
        FishGrade grade = FishGrade.fromName(toast.gradeName());
        if (grade != FishGrade.STANDARD) {
            sb.append(" · ").append(Component.translatable(grade.translationKey()).getString());
        }
        FishVariant variant = FishVariant.fromName(toast.variantName());
        if (variant.isRare()) {
            sb.append(" · ").append(Component.translatable(variant.translationKey()).getString());
        }
        if (toast.newRecord()) {
            sb.append(" ★");
        }
        return sb.toString();
    }

    private static BlindBoxRarity parseRarity(String name) {
        if (name != null) {
            for (BlindBoxRarity r : BlindBoxRarity.values()) {
                if (r.serializedName().equalsIgnoreCase(name)) {
                    return r;
                }
            }
        }
        return BlindBoxRarity.COMMON;
    }

    private static final class TensionGaugeNode extends UiNode<TensionGaugeNode> {
        private float fishPos = 0.5f;
        private float barPos = 0.5f;
        private float barWidth = 0.25f;
        private float progress;
        private boolean hasTreasure;
        private float treasurePos = 0.5f;
        private float treasureProgress;
        private boolean treasureCaptured;

        void update(FishingNetworking.ReelStatePayload reel) {
            this.fishPos = Mth.clamp(reel.fishPos(), 0.0f, 1.0f);
            this.barPos = Mth.clamp(reel.barPos(), 0.0f, 1.0f);
            this.barWidth = Mth.clamp(reel.barWidth(), 0.08f, 0.95f);
            this.progress = Mth.clamp(reel.progress(), 0.0f, 1.0f);
            this.hasTreasure = reel.hasTreasure();
            this.treasurePos = Mth.clamp(reel.treasurePos(), 0.08f, 0.92f);
            this.treasureProgress = Mth.clamp(reel.treasureProgress(), 0.0f, 1.0f);
            this.treasureCaptured = reel.treasureCaptured();
            markVisualDirty();
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            SemanticPalette sem = theme.semantics();

            float trackW = Math.max(18f, r.width() - 14f);
            Rect well = new Rect(r.x(), r.y(), trackW, r.height());
            canvas.surface(
                well, 0f, sem.inputSurface(), sem.inputSurface(), 1f, theme.edge(), BevelStyle.INSET,
                theme.bevelHighlight(), theme.bevelShadow(), 0
            );

            boolean catching = Math.abs(fishPos - barPos) <= barWidth * 0.5f + 0.025f;
            float innerTop = well.y() + 2f;
            float innerH = Math.max(8f, well.height() - 4f);
            float barH = Math.max(16f, barWidth * innerH);
            float barCenterY = innerTop + innerH - barPos * innerH;
            float barTop = Mth.clamp(barCenterY - barH * 0.5f, innerTop, innerTop + innerH - barH);

            int zoneCol = catching ? sem.success() : sem.warning();
            int zoneFill = ColorUtil.withAlpha(zoneCol, theme.isHighContrast() ? 0.85f : 0.48f);
            Rect zoneRect = new Rect(well.x() + 2f, barTop, well.width() - 4f, barH);
            canvas.surface(zoneRect, 0f, zoneFill, zoneFill, 1f, zoneCol, BevelStyle.FLAT, 0, 0, 0);

            if (hasTreasure && !treasureCaptured) {
                float ty = Mth.clamp(innerTop + innerH - treasurePos * innerH - 6f, innerTop + 2f, innerTop + innerH - 14f);
                Rect chestRect = new Rect(well.x() + 4f, ty, well.width() - 8f, 10f);
                canvas.surface(chestRect, 0f, sem.warning(), sem.warning(), 1f, theme.surface(), BevelStyle.FLAT, 0, 0, 0);
                if (treasureProgress > 0.01f) {
                    float tw = (well.width() - 8f) * treasureProgress;
                    canvas.surface(new Rect(well.x() + 4f, ty + 11f, tw, 2f), 0f, theme.primary(), theme.primary(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                }
            }

            float fishY = Mth.clamp(innerTop + innerH - fishPos * innerH - 5f, innerTop + 2f, innerTop + innerH - 12f);
            Rect fishRect = new Rect(well.x() + 3f, fishY, well.width() - 6f, 10f);
            int fishFill = theme.isHighContrast() ? theme.focus() : theme.primary();
            canvas.surface(fishRect, 0f, fishFill, fishFill, 1f, theme.surface(), BevelStyle.FLAT, 0, 0, 0);

            // Right-side vertical catch progress channel
            Rect progTrack = new Rect(well.right() + 5f, r.y(), Math.max(6f, r.width() - trackW - 5f), r.height());
            canvas.surface(progTrack, 0f, sem.inputSurface(), sem.inputSurface(), 1f, theme.edge(), BevelStyle.INSET, 0, 0, 0);
            float fillH = Math.max(0f, (progTrack.height() - 4f) * progress);
            if (fillH > 0.5f) {
                int progCol = progress >= 0.7f ? sem.success() : (progress >= 0.35f ? sem.warning() : sem.critical());
                Rect fillRect = new Rect(progTrack.x() + 2f, progTrack.bottom() - 2f - fillH, progTrack.width() - 4f, fillH);
                canvas.surface(fillRect, 0f, progCol, progCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }
}
