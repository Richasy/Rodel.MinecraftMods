package io.github.richasy.hearthharvest.client.rodelui;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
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
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.ContainerPalette;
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
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Rodel UI {@link RodelHudHost}-backed fishing crosshair tension gauge and top-center celebratory
 * reveal banner with real-time localized progressive blur, 60Hz offscreen foreground caching,
 * Hearth &amp; Harvest handcrafted pixel-art fish / treasure / bobber sprites, automatic Boss Bar
 * clearance coordination, and deterministic shutdown cleanup.
 */
final class RodelFishingHudOverlay {
    private static final Identifier HUD_TEXTURE = HearthHarvestApi.id("textures/gui/fishing_reel_hud.png");
    private static final int HUD_TEX_SIZE = 128;
    private static final String REVEAL_ICON_ANCHOR = "hh-fishing-reveal-icon";
    private static final String REEL_WELL_ANCHOR = "hh-fishing-reel-well";
    private static final String RELAXED_BOBBER_ANCHOR = "hh-fishing-relaxed-bobber";
    private static final RodelHudHost HUD_HOST = new RodelHudHost("hearthharvest_fishing_hud");

    private static boolean mounted;
    private static SurfacePanel revealBanner;
    private static RevealIconPedestal revealIconPedestal;
    private static DynamicLabel revealHeaderLabel;
    private static DynamicLabel revealDetailLabel;

    private static SurfacePanel tensionPanel;
    private static TensionGaugeNode tensionNode;
    private static AnchorSlot reelWellAnchor;
    private static SurfacePanel relaxedPanel;
    private static DynamicLabel relaxedLabel;

    private static boolean lastRevealVisible;
    private static boolean lastTensionVisible;
    private static boolean lastRelaxedVisible;
    private static BlindBoxRarity lastRevealRarity = BlindBoxRarity.COMMON;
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

        AnchorSlot revealIconSlot = Ui.anchorSlot(REVEAL_ICON_ANCHOR)
            .id("hh-hud-reveal-icon")
            .fillSize();

        revealIconPedestal = new RevealIconPedestal()
            .id("hh-hud-reveal-pedestal")
            .size(40f, 40f)
            .shrink(0f);
        revealIconPedestal.children(revealIconSlot);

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
            .ornament(SurfaceOrnamentPayload.MOTIF_NAUTILUS_SPIRAL, SurfaceOrnamentPayload.ROLE_HERO)
            .ornamentColors(RodelFishingHudOverlay::revealAuraPrimary, RodelFishingHudOverlay::revealAuraSecondary)
            .row()
            .alignItems(FlexAlign.CENTER)
            .gap(10f)
            .absolute()
            .top(28f)
            .width(388f)
            .height(66f)
            .padding(12f, 10f, 14f, 10f)
            .visible(false)
            .children(revealIconPedestal, revealTextCol);

        tensionNode = new TensionGaugeNode()
            .id("hh-hud-tension-node")
            .size(56f, 178f);

        reelWellAnchor = Ui.anchorSlot(REEL_WELL_ANCHOR)
            .id("hh-hud-reel-well-anchor")
            .absolute()
            .left(8f)
            .top(10f)
            .width(38f)
            .height(178f);

        tensionPanel = Ui.panel()
            .id("hh-hud-tension-panel")
            .localBlur(true)
            .elevatedShadow(true)
            .topCrownBar(true)
            .ornament(SurfaceOrnamentPayload.MOTIF_NAUTILUS_SPIRAL, SurfaceOrnamentPayload.ROLE_HERO)
            .ornamentColors(RodelHearthUi.AQUATIC_PRIMARY, RodelHearthUi.ANGLER_SECONDARY)
            .column()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER)
            .absolute()
            .width(72f)
            .height(198f)
            .padding(8f, 10f, 8f, 10f)
            .visible(false)
            .children(tensionNode, reelWellAnchor);

        AnchorSlot bobberAnchor = Ui.anchorSlot(RELAXED_BOBBER_ANCHOR)
            .id("hh-hud-relaxed-bobber")
            .size(20f, 20f)
            .shrink(0f);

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
            .ornament(SurfaceOrnamentPayload.MOTIF_NAUTILUS_SPIRAL, SurfaceOrnamentPayload.ROLE_HEADER)
            .ornamentColors(RodelHearthUi.AQUATIC_PRIMARY, RodelHearthUi.ANGLER_SECONDARY)
            .row()
            .alignItems(FlexAlign.CENTER)
            .gap(6f)
            .absolute()
            .height(36f)
            .padding(10f, 6f, 12f, 6f)
            .visible(false)
            .children(
                bobberAnchor,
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
            float gx = Math.round(logicalW * 0.5f + 36f);
            float gy = Math.round(logicalH * 0.5f - 99f);
            if (Math.abs(gx - lastGaugeLeftLogical) > 0.5f || Math.abs(gy - lastGaugeTopLogical) > 0.5f) {
                lastGaugeLeftLogical = gx;
                lastGaugeTopLogical = gy;
                tensionPanel.left(gx).top(gy);
                structuralChanged = true;
            }
            float animTime = (mc.player != null ? mc.player.tickCount : 0) + partialTick;
            tensionNode.update(activeReel, animTime);
            HUD_HOST.markVisualDirty();
        }

        if (showRelaxed != lastRelaxedVisible) {
            lastRelaxedVisible = showRelaxed;
            relaxedPanel.visible(showRelaxed);
            structuralChanged = true;
        }
        if (showRelaxed) {
            float rx = Math.round(logicalW * 0.5f + 36f);
            float ry = Math.round(logicalH * 0.5f - 18f);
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
            float bannerLeftLogical = Math.round((logicalW - 388f) * 0.5f);

            BlindBoxRarity rarity = parseRarity(activeToast.rarityName());
            if (rarity != lastRevealRarity) {
                lastRevealRarity = rarity;
                revealIconPedestal.setRarity(rarity);
                HUD_HOST.markImmediateDirty();
            }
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
            boolean emittedExtraStratum = false;
            if (showReveal && !toastIcon.isEmpty() && bannerOpacity > 0.1f) {
                Rect iconRectGui = frame.anchor(REVEAL_ICON_ANCHOR);
                if (iconRectGui != null && !iconRectGui.isEmpty()) {
                    graphics.nextStratum();
                    emittedExtraStratum = true;
                    RodelItemSlotRenderer.renderNativeItem(graphics, toastIcon, iconRectGui, false, 901);
                }
            }
            if (showTension) {
                Rect wellGui = frame.anchor(REEL_WELL_ANCHOR);
                if (wellGui != null && !wellGui.isEmpty()) {
                    if (!emittedExtraStratum) {
                        graphics.nextStratum();
                        emittedExtraStratum = true;
                    }
                    renderTensionSprites(graphics, mc, wellGui, activeReel, partialTick);
                }
            }
            if (showRelaxed) {
                Rect bobberGui = frame.anchor(RELAXED_BOBBER_ANCHOR);
                if (bobberGui != null && !bobberGui.isEmpty()) {
                    if (!emittedExtraStratum) {
                        graphics.nextStratum();
                    }
                    int bx = Math.round(bobberGui.x() + (bobberGui.width() - 10f) * 0.5f);
                    int by = Math.round(bobberGui.y() + (bobberGui.height() - 10f) * 0.5f);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, bx, by, 36.0F, 56.0F, 10, 10, HUD_TEX_SIZE, HUD_TEX_SIZE);
                }
            }
        }
    }

    /**
     * Blits Hearth &amp; Harvest's handcrafted animated pixel-art fish and sparkling treasure chest
     * directly inside the Rodel frosted water-column well so gameplay readability stays 100% crisp.
     */
    private static void renderTensionSprites(
        GuiGraphicsExtractor graphics,
        Minecraft mc,
        Rect wellGui,
        FishingNetworking.ReelStatePayload reel,
        float partialTick
    ) {
        float time = (mc.player != null ? mc.player.tickCount : 0) + partialTick;
        float innerTop = wellGui.y() + 2f;
        float innerH = Math.max(24f, wellGui.height() - 4f);
        float fishNorm = Mth.clamp(reel.fishPos(), 0.0F, 1.0F);
        float barNorm = Mth.clamp(reel.barPos(), 0.0F, 1.0F);
        float barWidthNorm = Mth.clamp(reel.barWidth(), 0.08F, 0.95F);
        boolean catching = Math.abs(fishNorm - barNorm) <= barWidthNorm * 0.5F + 0.025F;

        if (reel.hasTreasure() && !reel.treasureCaptured()) {
            float tNorm = Mth.clamp(reel.treasurePos(), 0.08F, 0.92F);
            int chestCenterY = Math.round(innerTop + innerH - tNorm * innerH);
            int chestX = Math.round(wellGui.x() + (wellGui.width() - 12f) * 0.5f);
            int chestY = Math.round(Mth.clamp(chestCenterY - 5f, innerTop + 1f, innerTop + innerH - 14f));
            float tProg = Mth.clamp(reel.treasureProgress(), 0.0F, 1.0F);
            boolean onTreasure = Math.abs(tNorm - barNorm) <= barWidthNorm * 0.5F + 0.03F || tProg > 0.01F;
            float chestU = (onTreasure && (((int) (time * 0.25F)) & 1) == 0) ? 54.0F : 36.0F;
            graphics.blit(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, chestX, chestY, chestU, 40.0F, 12, 10, HUD_TEX_SIZE, HUD_TEX_SIZE);

            if (tProg > 0.01F || onTreasure) {
                int tBarY = chestY + 11;
                graphics.fill(chestX, tBarY, chestX + 12, tBarY + 3, 0xE6151C24);
                int tFillW = Math.round(10.0F * tProg);
                if (tFillW > 0) {
                    graphics.fill(chestX + 1, tBarY + 1, chestX + 1 + tFillW, tBarY + 2, 0xFFFFD859);
                }
            }
        }

        int fishCenterY = Math.round(innerTop + innerH - Mth.clamp(fishNorm, 0.06F, 0.94F) * innerH);
        int fishX = Math.round(wellGui.x() + (wellGui.width() - 14f) * 0.5f);
        int fishY = Math.round(Mth.clamp(fishCenterY - 5f, innerTop + 1f, innerTop + innerH - 11f));
        float wagDivisor = catching ? 7.0F : 4.0F;
        float fishU = ((((int) (time / wagDivisor)) & 1) == 0) ? 36.0F : 54.0F;
        graphics.blit(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, fishX, fishY, fishU, 24.0F, 14, 10, HUD_TEX_SIZE, HUD_TEX_SIZE);
    }

    private static int revealAuraPrimary(UiTheme theme) {
        ContainerPalette p = theme.containers();
        return switch (lastRevealRarity) {
            case LEGENDARY -> p.brassGold();
            case RARE -> p.purpurViolet();
            case UNCOMMON -> p.emeraldJade();
            case COMMON -> p.oakAmber();
        };
    }

    private static int revealAuraSecondary(UiTheme theme) {
        ContainerPalette p = theme.containers();
        return switch (lastRevealRarity) {
            case LEGENDARY -> p.emberOrange();
            case RARE -> p.amethystTrim();
            case UNCOMMON -> p.cartographyTeal();
            case COMMON -> p.brassGold();
        };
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

    private static final class RevealIconPedestal extends UiNode<RevealIconPedestal> {
        private BlindBoxRarity rarity = BlindBoxRarity.COMMON;

        void setRarity(BlindBoxRarity rarity) {
            this.rarity = rarity != null ? rarity : BlindBoxRarity.COMMON;
            markVisualDirty();
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect r = bounds();
            if (r.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            int accent = revealAuraPrimary(theme);
            if (!theme.isHighContrast()) {
                canvas.shadow(r.outset(1f), theme.cornerRadius(), 8f, 0f, 0f, 1f, ColorUtil.withAlpha(accent, theme.isLight() ? 0.24f : 0.34f), false, true);
            }
            RodelHearthUi.paintCarvedCell(canvas, theme, r, true, true, false, accent);
        }
    }

    private static final class TensionGaugeNode extends UiNode<TensionGaugeNode> {
        private float fishPos = 0.5f;
        private float barPos = 0.5f;
        private float barWidth = 0.25f;
        private float progress;
        private float animTime;

        void update(FishingNetworking.ReelStatePayload reel, float animTime) {
            this.fishPos = Mth.clamp(reel.fishPos(), 0.0f, 1.0f);
            this.barPos = Mth.clamp(reel.barPos(), 0.0f, 1.0f);
            this.barWidth = Mth.clamp(reel.barWidth(), 0.08f, 0.95f);
            this.progress = Mth.clamp(reel.progress(), 0.0f, 1.0f);
            this.animTime = animTime;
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
            ContainerPalette cp = theme.containers();

            float trackW = 38f;
            Rect well = new Rect(r.x(), r.y(), trackW, r.height());
            int waterTop = theme.isHighContrast()
                ? sem.inputSurface()
                : (theme.isLight()
                    ? ColorUtil.withAlpha(ColorUtil.lerp(cp.cartographyTeal(), theme.surface(), 0.62f), 0.92f)
                    : ColorUtil.withAlpha(ColorUtil.lerp(cp.cartographyTeal(), theme.shadow(), 0.70f), 0.94f));
            int waterBot = theme.isHighContrast()
                ? sem.inputSurface()
                : (theme.isLight()
                    ? ColorUtil.withAlpha(ColorUtil.lerp(cp.cartographyTeal(), theme.ink(), 0.24f), 0.88f)
                    : ColorUtil.withAlpha(ColorUtil.lerp(cp.cartographyTeal(), theme.shadow(), 0.84f), 0.96f));
            canvas.surface(
                well, 0f, waterTop, waterBot, 1f, theme.edge(), BevelStyle.INSET,
                theme.bevelHighlight(), theme.bevelShadow(), 0
            );

            if (!theme.isHighContrast()) {
                int tickCol = ColorUtil.withAlpha(theme.isLight() ? theme.ink() : cp.beaconCyan(), theme.isLight() ? 0.20f : 0.24f);
                for (int t = 1; t <= 4; t++) {
                    float ty = Math.round(well.y() + well.height() * (t / 5f));
                    canvas.surface(new Rect(well.x() + 2f, ty, 4f, 1f), 0f, tickCol, tickCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                    canvas.surface(new Rect(well.right() - 6f, ty, 4f, 1f), 0f, tickCol, tickCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                }
            }

            boolean catching = Math.abs(fishPos - barPos) <= barWidth * 0.5f + 0.025f;
            float innerTop = well.y() + 2f;
            float innerH = Math.max(8f, well.height() - 4f);
            float barH = Math.max(16f, barWidth * innerH);
            float barCenterY = innerTop + innerH - barPos * innerH;
            float barTop = Mth.clamp(barCenterY - barH * 0.5f, innerTop, innerTop + innerH - barH);

            int zoneCol = catching ? cp.emeraldJade() : cp.copperWarm();
            int zoneBorder = catching ? sem.success() : cp.brassGold();
            int zoneFillTop = ColorUtil.withAlpha(zoneCol, theme.isHighContrast() ? 0.85f : 0.46f);
            int zoneFillBot = ColorUtil.withAlpha(zoneCol, theme.isHighContrast() ? 0.85f : 0.28f);
            Rect zoneRect = new Rect(well.x() + 2f, barTop, well.width() - 4f, barH);
            if (!theme.isHighContrast() && catching) {
                canvas.shadow(zoneRect.outset(1f), 0f, 6f, 0f, 0f, 0f, ColorUtil.withAlpha(zoneBorder, 0.36f), false, true);
            }
            canvas.surface(zoneRect, 0f, zoneFillTop, zoneFillBot, 1.5f, zoneBorder, BevelStyle.FLAT, 0, 0, 0);

            if (catching && !theme.isHighContrast() && barH >= 20f) {
                int span = Math.max(4, Math.round(barH - 10f));
                int b1 = Math.floorMod((int) (animTime * 1.4f), span);
                int b2 = Math.floorMod((int) (animTime * 1.0f) + span / 2, span);
                int glint = ColorUtil.withAlpha(theme.bevelHighlight(), 0.72f);
                canvas.surface(new Rect(zoneRect.x() + 5f, zoneRect.bottom() - 5f - b1, 2f, 2f), 0f, glint, glint, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                canvas.surface(new Rect(zoneRect.right() - 8f, zoneRect.bottom() - 5f - b2, 2f, 2f), 0f, glint, glint, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
            }

            // Right-side vertical catch progress channel
            Rect progTrack = new Rect(well.right() + 6f, r.y(), Math.max(10f, r.width() - trackW - 6f), r.height());
            canvas.surface(progTrack, 0f, sem.inputSurface(), sem.inputSurface(), 1f, theme.edge(), BevelStyle.INSET, 0, 0, 0);
            float fillH = Math.max(0f, (progTrack.height() - 4f) * progress);
            if (fillH > 0.5f) {
                float innerW = progTrack.width() - 4f;
                float fillTop = progTrack.bottom() - 2f - fillH;
                int topCol = progress >= 0.65f ? sem.success() : (progress >= 0.35f ? cp.brassGold() : cp.emberOrange());
                int botCol = cp.emberOrange();
                Rect fillRect = new Rect(progTrack.x() + 2f, fillTop, innerW, fillH);
                canvas.surface(fillRect, 0f, topCol, botCol, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                if (!theme.isHighContrast()) {
                    int sheen = ColorUtil.withAlpha(theme.bevelHighlight(), 0.34f);
                    canvas.surface(new Rect(fillRect.x(), fillTop, Math.max(1.5f, innerW * 0.28f), fillH), 0f, sheen, sheen, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                    int meniscus = ColorUtil.lerp(topCol, theme.bevelHighlight(), 0.62f);
                    canvas.surface(new Rect(fillRect.x(), fillTop, innerW, 2f), 0f, meniscus, meniscus, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                }
            }
        }
    }
}
