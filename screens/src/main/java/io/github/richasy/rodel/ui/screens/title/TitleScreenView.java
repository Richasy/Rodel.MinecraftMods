package io.github.richasy.rodel.ui.screens.title;

import dev.vfyjxf.taffy.style.AlignContent;
import dev.vfyjxf.taffy.style.AlignItems;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.MotionController;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.AtmosphereNode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.GameButton;
import io.github.richasy.rodel.ui.core.widget.SurfacePanel;
import io.github.richasy.rodel.ui.core.widget.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Three art-directed AAA game main menu layouts driven by real-time Vulkan atmospheric VFX,
 * chamfered octagonal frosted glass, device-pixel FreeType typography, and our monumental
 * procedural 3D sculpted stone {@code MINECRAFT} poster title.
 */
public final class TitleScreenView {
    public enum Density {
        WIDE,
        COMPACT,
        DENSE
    }

    private TitleScreenView() {}

    public static Density classifyDensity(float logicalWidth, float logicalHeight) {
        if (logicalHeight <= 0f) {
            return Density.WIDE;
        }
        float aspect = logicalWidth / logicalHeight;
        if (aspect < 1.5f) {
            return Density.COMPACT;
        }
        if (logicalWidth < 1040f || logicalHeight < 600f) {
            return Density.DENSE;
        }
        return Density.WIDE;
    }

    public static Box compose(TitleScreenState state, float logicalWidth, float logicalHeight) {
        Density density = classifyDensity(logicalWidth, logicalHeight);
        return switch (state.layoutVariant().get()) {
            case AETHER_CHRONICLE -> buildAetherChronicle(state, density, logicalWidth);
            case OBSIDIAN_PRISM -> buildObsidianPrism(state, density, logicalWidth);
            case GOLDEN_RELIC -> buildGoldenRelic(state, density, logicalWidth);
        };
    }

    public static void playEntrance(Box root, MotionController motion, boolean instant) {
        if (root == null || motion == null) {
            return;
        }
        UiNode<?> title = root.findById("title-poster-stage");
        UiNode<?> primary = root.findById("title-primary-surface");
        UiNode<?> util = root.findById("title-utility-bar");
        UiNode<?> meta = root.findById("title-meta-badge");
        if (instant) {
            resetVisual(title);
            resetVisual(primary);
            resetVisual(util);
            resetVisual(meta);
            return;
        }
        motion.animateEntrance(title, 0f, -18f, 0.38f, 0.0f);
        motion.animateEntrance(primary, 0f, 22f, 0.34f, 0.07f);
        motion.animateEntrance(util, 0f, 12f, 0.26f, 0.14f);
        motion.animateEntrance(meta, 0f, -8f, 0.26f, 0.10f);
    }

    private static void resetVisual(UiNode<?> node) {
        if (node != null) {
            node.visual().offsetX(0f).offsetY(0f).opacity(1f);
        }
    }

    // =========================================================================
    // PROPOSAL 1 — AETHER CHRONICLE (Frameless Floating Chamfered Fantasy RPG)
    // =========================================================================

    private static Box buildAetherChronicle(TitleScreenState state, Density density, float logicalWidth) {
        boolean compact = density == Density.COMPACT;
        boolean dense = density == Density.DENSE;
        float pad = compact ? 24f : 38f;
        float titleW = compact ? Math.min(580f, logicalWidth - 40f) : (dense ? 580f : 760f);
        float titleH = titleW * 0.30f;

        int emerald = 0xFF4ADE80;
        int goldRim = 0xAAEAD28A;
        int obsidianGlass = 0xB808131A;

        Box root = Ui.box().id("title-root").fillSize();
        AtmosphereNode atmos = Ui.atmosphere().absolute().left(0).right(0).top(0).bottom(0)
            .palette(0xD8050D14, 0x4ADE80, 0f);

        Box topBadge = Ui.row()
            .id("title-meta-badge")
            .absolute()
            .left(pad)
            .top(compact ? 18f : 26f)
            .alignItems(AlignItems.CENTER)
            .gap(10f)
            .children(
                Ui.box().size(8f, 8f).background(t -> emerald),
                Ui.label(state.versionLine().toUpperCase())
                    .fontRole(FontRole.UI_BOLD)
                    .fontSize(11.5f)
                    .color(t -> 0xD8E2F4EA)
            );

        Box taglineOrnament = Ui.row()
            .alignItems(AlignItems.CENTER)
            .gap(14f)
            .children(
                Ui.box().width(compact ? 36f : 68f).height(1f).background(t -> 0x77EAD28A),
                Ui.label(state.taglineText())
                    .id("title-tagline")
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(compact ? 13f : 14.5f)
                    .color(t -> 0xFFF2F6EE),
                Ui.box().width(compact ? 36f : 68f).height(1f).background(t -> 0x77EAD28A)
            );

        Box posterStage = Ui.column()
            .id("title-poster-stage")
            .alignItems(AlignItems.CENTER)
            .gap(6f)
            .children(
                Ui.posterTitle().id("title-3d-poster").preferredSize(titleW, titleH),
                taglineOrnament
            );

        Box heroRow = Ui.row().alignItems(AlignItems.CENTER).justifyContent(AlignContent.CENTER).gap(14f);
        for (int i = 0; i < state.heroActions().size(); i++) {
            TitleAction spec = state.heroActions().get(i);
            boolean isPrimary = spec.primary();
            heroRow.add(Ui.gameButton(spec.label())
                .id(spec.id())
                .buttonStyle(isPrimary ? GameButton.Style.HERO_GEM : GameButton.Style.FROSTED_GLASS)
                .palette(emerald, isPrimary ? 0xFFCCFCD9 : goldRim, obsidianGlass)
                .chamfer(isPrimary ? -11f : -9f)
                .icon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(isPrimary ? (compact ? 16f : 18f) : (compact ? 14.5f : 15.5f))
                .iconSize(isPrimary ? 20f : 18f)
                .width(isPrimary ? (compact ? 230f : 290f) : (compact ? 180f : 210f))
                .height(isPrimary ? (compact ? 50f : 58f) : (compact ? 46f : 52f))
                .onClick(spec.onInvoke()));
        }

        Box secondaryRow = Ui.row().id("title-side-actions").alignItems(AlignItems.CENTER).justifyContent(AlignContent.CENTER).gap(10f);
        for (TitleAction spec : state.sideActions()) {
            secondaryRow.add(Ui.gameButton(spec.label())
                .id(spec.id())
                .buttonStyle(GameButton.Style.FROSTED_GLASS)
                .palette(emerald, 0x66A8C5BE, obsidianGlass)
                .chamfer(-8f)
                .icon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(compact ? 12.5f : 13.5f)
                .iconSize(16f)
                .minWidth(compact ? 124f : 146f)
                .height(compact ? 38f : 42f)
                .onClick(spec.onInvoke()));
        }

        Box floatingCluster = Ui.column()
            .id("title-primary-surface")
            .alignItems(AlignItems.CENTER)
            .gap(16f)
            .children(heroRow, secondaryRow);

        Box centerLayout = Ui.column()
            .absolute()
            .left(pad)
            .right(pad)
            .top(compact ? 26f : (dense ? 30f : 44f))
            .bottom(compact ? 64f : 74f)
            .alignItems(AlignItems.CENTER)
            .justifyContent(AlignContent.SPACE_BETWEEN)
            .children(posterStage, floatingCluster);

        Box utilOrbs = Ui.row()
            .id("title-utility-bar")
            .absolute()
            .right(pad)
            .bottom(compact ? 18f : 26f)
            .gap(10f)
            .alignItems(AlignItems.CENTER);
        for (TitleAction spec : state.utilityActions()) {
            utilOrbs.add(Ui.gameButton(spec.label())
                .id(spec.id())
                .buttonStyle(GameButton.Style.ICON_ORB)
                .palette(emerald, 0x7794B5AC, obsidianGlass)
                .chamfer(-7f)
                .icon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .size(40f, 40f)
                .iconSize(18f)
                .onClick(spec.onInvoke()));
        }

        return root.children(atmos, topBadge, centerLayout, utilOrbs);
    }

    // =========================================================================
    // PROPOSAL 2 — OBSIDIAN PRISM (Sharp Cyber-Editorial Asymmetric Menu)
    // =========================================================================

    private static Box buildObsidianPrism(TitleScreenState state, Density density, float logicalWidth) {
        boolean compact = density == Density.COMPACT;
        boolean dense = density == Density.DENSE;
        float railW = compact ? 270f : (dense ? 290f : 340f);
        float rightAvail = Math.max(320f, logicalWidth - railW - 64f);
        float titleW = Math.min(compact ? 450f : (dense ? 540f : 720f), rightAvail);
        float titleH = titleW * 0.30f;

        int neonMint = 0xFF34F5A4;
        int darkObsidian = 0xCC060C10;

        Box root = Ui.box().id("title-root").fillSize();
        AtmosphereNode atmos = Ui.atmosphere().absolute().left(0).right(0).top(0).bottom(0)
            .palette(0xEB04090E, 0x34F5A4, 1f);

        List<TitleAction> allActions = new ArrayList<>();
        allActions.addAll(state.heroActions());
        allActions.addAll(state.sideActions());

        Box bladeStack = Ui.column().id("title-side-actions").widthPercent(1f).gap(compact ? 4f : 7f);
        for (int i = 0; i < allActions.size(); i++) {
            TitleAction spec = allActions.get(i);
            String num = String.format("%02d", i + 1);
            bladeStack.add(Ui.gameButton(spec.label())
                .id(spec.id())
                .buttonStyle(GameButton.Style.CYBER_BLADE)
                .palette(neonMint, neonMint, darkObsidian)
                .indexTag(num)
                .subtitle(cyberSubtitleFor(spec.id()))
                .icon(spec.icon())
                .trailingIcon(IconId.ARROW_RIGHT)
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(i == 0 ? (compact ? 17f : 20f) : (compact ? 14f : 16f))
                .iconSize(i == 0 ? 20f : 17f)
                .height(i == 0 ? (compact ? 56f : 66f) : (compact ? 44f : 50f))
                .widthPercent(1f)
                .onClick(spec.onInvoke()));
        }

        Box utilRow = Ui.row().id("title-utility-bar").gap(8f).alignItems(AlignItems.CENTER);
        for (TitleAction spec : state.utilityActions()) {
            utilRow.add(Ui.gameButton(spec.label())
                .id(spec.id())
                .buttonStyle(GameButton.Style.ICON_ORB)
                .palette(neonMint, 0x6634F5A4, darkObsidian)
                .chamfer(-6f)
                .icon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .size(38f, 38f)
                .iconSize(17f)
                .onClick(spec.onInvoke()));
        }

        Box leftColumn = Ui.column()
            .id("title-primary-surface")
            .absolute()
            .left(compact ? 24f : 44f)
            .top(compact ? 24f : 38f)
            .bottom(compact ? 24f : 36f)
            .width(railW)
            .gap(compact ? 12f : 18f)
            .children(
                Ui.column().id("title-meta-badge").gap(5f).children(
                    Ui.row().alignItems(AlignItems.CENTER).gap(8f).children(
                        Ui.box().width(24f).height(3f).background(t -> neonMint),
                        Ui.label("RODEL ENGINE // VULKAN 1.4")
                            .fontRole(FontRole.UI_BOLD)
                            .fontSize(10.5f)
                            .color(t -> neonMint)
                    ),
                    Ui.label(state.versionLine())
                        .fontRole(FontRole.UI_SEMIBOLD)
                        .fontSize(12f)
                        .color(t -> 0xFFA2BAC2)
                ),
                Ui.spacer(),
                bladeStack,
                Ui.spacer(),
                utilRow
            );

        Box posterStage = Ui.column()
            .id("title-poster-stage")
            .absolute()
            .left(railW + (compact ? 42f : 86f))
            .right(compact ? 20f : 44f)
            .top(compact ? 24f : 40f)
            .bottom(compact ? 24f : 40f)
            .alignItems(AlignItems.CENTER)
            .justifyContent(AlignContent.CENTER)
            .gap(14f)
            .children(
                Ui.posterTitle().id("title-3d-poster").preferredSize(titleW, titleH),
                Ui.row().alignItems(AlignItems.CENTER).gap(10f).children(
                    Ui.box().width(18f).height(2f).background(t -> neonMint),
                    Ui.label(state.taglineText())
                        .id("title-tagline")
                        .fontRole(FontRole.UI_SEMIBOLD)
                        .fontSize(compact ? 13f : 15f)
                        .color(t -> 0xFFEBF7F2),
                    Ui.box().width(18f).height(2f).background(t -> neonMint)
                )
            );

        return root.children(atmos, leftColumn, posterStage);
    }

    // =========================================================================
    // PROPOSAL 3 — GOLDEN RELIC (Warm Twilight Amber & Gilded Octagonal Shrine)
    // =========================================================================

    private static Box buildGoldenRelic(TitleScreenState state, Density density, float logicalWidth) {
        boolean compact = density == Density.COMPACT;
        boolean dense = density == Density.DENSE;
        float pad = compact ? 22f : 36f;
        float titleW = compact ? Math.min(560f, logicalWidth - 40f) : (dense ? 560f : 720f);
        float titleH = titleW * 0.30f;
        float altarW = compact ? Math.min(640f, logicalWidth - 44f) : (dense ? 580f : 680f);

        int antiqueGold = 0xFFF0C266;
        int goldRim = 0xAAECC67A;
        int emeraldGold = 0xFF62C854;
        int relicGlass = 0xCC14100D;

        Box root = Ui.box().id("title-root").fillSize();
        AtmosphereNode atmos = Ui.atmosphere().absolute().left(0).right(0).top(0).bottom(0)
            .palette(0xDC110B07, 0xF0B856, 2f);

        Box posterStage = Ui.column()
            .id("title-poster-stage")
            .alignItems(AlignItems.CENTER)
            .gap(8f)
            .children(
                Ui.posterTitle().id("title-3d-poster").preferredSize(titleW, titleH),
                Ui.row().alignItems(AlignItems.CENTER).gap(12f).children(
                    Ui.box().width(48f).height(1f).background(t -> 0x88F0C266),
                    Ui.box().size(6f, 6f).background(t -> antiqueGold),
                    Ui.label(state.taglineText())
                        .id("title-tagline")
                        .fontRole(FontRole.UI_SEMIBOLD)
                        .fontSize(compact ? 13f : 14f)
                        .color(t -> 0xFFFFF3D6),
                    Ui.box().size(6f, 6f).background(t -> antiqueGold),
                    Ui.box().width(48f).height(1f).background(t -> 0x88F0C266)
                )
            );

        Box heroRow = Ui.row().widthPercent(1f).gap(12f);
        for (int i = 0; i < state.heroActions().size(); i++) {
            TitleAction spec = state.heroActions().get(i);
            boolean primary = spec.primary();
            heroRow.add(Ui.gameButton(spec.label())
                .id(spec.id())
                .buttonStyle(primary ? GameButton.Style.HERO_GEM : GameButton.Style.RELIC_CARD)
                .palette(primary ? emeraldGold : antiqueGold, primary ? 0xFFE9F8C2 : goldRim, relicGlass)
                .chamfer(-9f)
                .icon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(primary ? 16.5f : 15f)
                .iconSize(19f)
                .height(compact ? 48f : 54f)
                .grow(primary ? 1.45f : 1f)
                .onClick(spec.onInvoke()));
        }

        Box relicRow = Ui.row().id("title-side-actions").widthPercent(1f).gap(10f);
        for (TitleAction spec : state.sideActions()) {
            relicRow.add(Ui.gameButton(spec.label())
                .id(spec.id())
                .buttonStyle(GameButton.Style.RELIC_CARD)
                .palette(antiqueGold, 0x77C9A462, relicGlass)
                .chamfer(-7f)
                .icon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .fontSize(compact ? 12.5f : 13.5f)
                .iconSize(16f)
                .height(compact ? 40f : 44f)
                .grow(1f)
                .onClick(spec.onInvoke()));
        }

        SurfacePanel altar = Ui.panel()
            .id("title-primary-surface")
            .cornerRadius(-14f)
            .surfaceAlpha(0.88f)
            .width(altarW)
            .padding(compact ? 16f : 20f)
            .gap(12f)
            .children(
                heroRow,
                Ui.box().widthPercent(1f).height(1f).background(t -> 0x66E6BD72),
                relicRow
            );

        Box centerLayout = Ui.column()
            .absolute()
            .left(pad)
            .right(pad)
            .top(compact ? 22f : (dense ? 28f : 42f))
            .bottom(compact ? 64f : 72f)
            .alignItems(AlignItems.CENTER)
            .justifyContent(AlignContent.SPACE_BETWEEN)
            .children(posterStage, altar);

        Box meta = Ui.row()
            .id("title-meta-badge")
            .absolute()
            .left(pad)
            .bottom(compact ? 18f : 24f)
            .alignItems(AlignItems.CENTER)
            .gap(8f)
            .children(
                Ui.box().size(7f, 7f).background(t -> antiqueGold),
                Ui.label(state.versionLine())
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(12f)
                    .color(t -> 0xFFE9D5AE)
            );

        Box utilOrbs = Ui.row()
            .id("title-utility-bar")
            .absolute()
            .right(pad)
            .bottom(compact ? 16f : 22f)
            .gap(8f);
        for (TitleAction spec : state.utilityActions()) {
            utilOrbs.add(Ui.gameButton(spec.label())
                .id(spec.id())
                .buttonStyle(GameButton.Style.ICON_ORB)
                .palette(antiqueGold, goldRim, relicGlass)
                .chamfer(-7f)
                .icon(spec.icon())
                .enabled(spec.enabled())
                .tooltip(spec.tooltip())
                .size(40f, 40f)
                .iconSize(18f)
                .onClick(spec.onInvoke()));
        }

        return root.children(atmos, centerLayout, meta, utilOrbs);
    }

    private static String cyberSubtitleFor(String id) {
        return switch (id) {
            case "singleplayer" -> "LAUNCH WORLD // SURVIVAL & CREATIVE";
            case "multiplayer" -> "ONLINE SERVERS & LAN";
            case "realms" -> "HOSTED CLOUD REALMS";
            case "options" -> "VIDEO · VULKAN · CONTROLS";
            case "quit" -> "EXIT TO DESKTOP";
            case "mods" -> "INSTALLED MODS";
            default -> "SOCIAL & FRIENDS";
        };
    }
}
