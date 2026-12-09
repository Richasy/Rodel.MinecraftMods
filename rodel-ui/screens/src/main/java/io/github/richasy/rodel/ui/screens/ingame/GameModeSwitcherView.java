package io.github.richasy.rodel.ui.screens.ingame;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.UiContext;
import io.github.richasy.rodel.ui.core.layout.FlexAlign;
import io.github.richasy.rodel.ui.core.layout.Justify;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.motion.SpringMotion;
import io.github.richasy.rodel.ui.core.motion.SpringSpec;
import io.github.richasy.rodel.ui.core.scene.BevelStyle;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.FontRole;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.core.theme.InGamePalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.AnchorSlot;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.DynamicLabel;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.common.FrostedOrnamentSlab;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;

import java.util.EnumMap;
import java.util.Map;

/**
 * Pure-Java declarative view for the {@code F3+F4} Game Mode Switcher floating HUD dock.
 * Keeps the live 3D world completely unobstructed behind a single crisp 0px frosted glass plate.
 */
public final class GameModeSwitcherView {
    public static final String ANCHOR_PREFIX = "gamemode-icon-";

    private final Box root;
    private final FrostedOrnamentSlab dockSlab;
    private final Map<GameModeSwitcherState.ModeId, AnchorSlot> iconAnchors =
        new EnumMap<>(GameModeSwitcherState.ModeId.class);

    public GameModeSwitcherView(GameModeSwitcherState state) {
        this.root = Ui.box()
            .id("gamemode-switcher-root")
            .fillSize()
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.CENTER);

        Box dockHost = Ui.box()
            .id("gamemode-switcher-dock")
            .width(528f)
            .column()
            .padding(18f, 16f, 18f, 14f)
            .gap(12f);

        this.dockSlab = FrostedOrnamentSlab.localBlur()
            .id("gamemode-switcher-slab")
            .absolute()
            .left(0f)
            .top(0f)
            .fillSize()
            .motif(ContainerOrnamentPayload.MOTIF_STUDIO_DRAFTING, ContainerOrnamentPayload.ROLE_HERO)
            .accent(
                theme -> accentForMode(theme, state.selectedMode()),
                theme -> ColorUtil.lerp(accentForMode(theme, state.selectedMode()), theme.primary(), 0.35f)
            )
            .intensities(0.65f, 0.58f)
            .topCrownBar(true);

        // Header row: F3+F4 keycap chip + active mode bold title + optional "Current" badge.
        Box headerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .gap(10f);

        KeycapChipNode shortcutChip = new KeycapChipNode(state.strings().shortcutBadge());

        DynamicLabel titleLabel = Ui.dynamicLabel(() -> {
            GameModeSwitcherState.ModeOption opt = state.selectedOption();
            return opt != null ? opt.label() : "";
        })
            .id("gamemode-active-title")
            .fontRole(FontRole.UI_BOLD)
            .fontSize(18f)
            .grow(1f);

        CurrentModeTag currentTag = new CurrentModeTag(state);

        headerRow.children(shortcutChip, titleLabel, currentTag);

        // 4 architectural mode tiles.
        Box tilesRow = Ui.row()
            .id("gamemode-tiles-row")
            .widthPercent(1f)
            .gap(10f);

        for (GameModeSwitcherState.ModeOption option : state.options()) {
            AnchorSlot iconAnchor = Ui.anchorSlot(ANCHOR_PREFIX + option.id().name().toLowerCase(java.util.Locale.ROOT))
                .width(40f)
                .height(40f);
            iconAnchors.put(option.id(), iconAnchor);
            ModeTileNode tile = new ModeTileNode(state, option, iconAnchor);
            tilesRow.add(tile);
        }

        // Footer hint strip: F4 cycle prompt + release F3 confirmation cue.
        Box footerRow = Ui.row()
            .widthPercent(1f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .padding(2f, 4f, 2f, 0f)
            .gap(10f);

        Box leftHint = Ui.row().alignItems(FlexAlign.CENTER).gap(6f).children(
            new KeycapChipNode(state.strings().cycleKeyName()),
            Ui.label(state.strings().cycleHint()).fontRole(FontRole.UI_REGULAR).fontSize(12f).muted()
        );
        footerRow.children(
            leftHint,
            Ui.label(state.strings().releaseHint()).fontRole(FontRole.UI_REGULAR).fontSize(11.5f).muted()
        );

        dockHost.children(dockSlab, headerRow, tilesRow, footerRow);
        root.add(dockHost);
    }

    public Box root() {
        return root;
    }

    public Rect iconSlotBounds(GameModeSwitcherState.ModeId id) {
        AnchorSlot slot = iconAnchors.get(id);
        return slot != null ? slot.transformedBounds() : Rect.ZERO;
    }

    public void markDirty() {
        FrostedOrnamentSlab.requestRepaint(root);
    }

    static int accentForMode(UiTheme theme, GameModeSwitcherState.ModeId id) {
        if (theme.isHighContrast()) {
            return theme.focus();
        }
        InGamePalette ig = theme.inGame();
        return switch (id) {
            case CREATIVE -> ig.modeCreative();
            case SURVIVAL -> ig.modeSurvival();
            case ADVENTURE -> ig.modeAdventure();
            case SPECTATOR -> ig.modeSpectator();
        };
    }

    private static final class KeycapChipNode extends UiNode<KeycapChipNode> {
        private final String text;

        KeycapChipNode(String text) {
            this.text = text;
            height(22f);
            shrink(0f);
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public io.github.richasy.rodel.ui.core.layout.Size2f measureIntrinsic(
            io.github.richasy.rodel.ui.core.layout.Size2f known,
            io.github.richasy.rodel.ui.core.layout.LayoutConstraint constraint,
            io.github.richasy.rodel.ui.core.scene.TextMeasurer measurer
        ) {
            float w = measurer.measureWidth(text, FontRole.UI_SEMIBOLD, 11f) + 14f;
            return new io.github.richasy.rodel.ui.core.layout.Size2f(Math.max(26f, w), 22f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect b = bounds();
            if (b.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            int fill = theme.isHighContrast()
                ? theme.surface()
                : ColorUtil.withAlpha(theme.isLight() ? theme.primary() : theme.surfacePressed(), theme.isLight() ? 0.10f : 0.72f);
            int border = theme.isHighContrast()
                ? theme.edge()
                : ColorUtil.withAlpha(theme.edge(), 0.75f);
            canvas.surface(b, 0f, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);
            float lh = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, 11f);
            float ty = b.y() + (b.height() - lh) * 0.5f;
            canvas.text(text, b.x(), ty, b.width(), FontRole.UI_SEMIBOLD, 11f, theme.ink(), DrawCommand.TextAlign.CENTER, false);
        }
    }

    private static final class CurrentModeTag extends UiNode<CurrentModeTag> {
        private final GameModeSwitcherState state;

        CurrentModeTag(GameModeSwitcherState state) {
            this.state = state;
            height(22f);
            shrink(0f);
        }

        @Override
        public boolean hasIntrinsicMeasure() {
            return true;
        }

        @Override
        public io.github.richasy.rodel.ui.core.layout.Size2f measureIntrinsic(
            io.github.richasy.rodel.ui.core.layout.Size2f known,
            io.github.richasy.rodel.ui.core.layout.LayoutConstraint constraint,
            io.github.richasy.rodel.ui.core.scene.TextMeasurer measurer
        ) {
            float w = measurer.measureWidth(state.strings().currentBadge(), FontRole.UI_SEMIBOLD, 11f) + 16f;
            return new io.github.richasy.rodel.ui.core.layout.Size2f(Math.max(48f, w), 22f);
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            GameModeSwitcherState.ModeOption selected = state.selectedOption();
            if (selected == null || !selected.currentPlayerMode()) {
                return;
            }
            Rect b = bounds();
            if (b.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            int accent = accentForMode(theme, selected.id());
            int fill = theme.isHighContrast() ? theme.surface() : ColorUtil.withAlpha(accent, 0.16f);
            int border = theme.isHighContrast() ? theme.focus() : ColorUtil.withAlpha(accent, 0.65f);
            int ink = theme.isHighContrast() ? theme.focus() : (theme.isLight() ? ColorUtil.lerp(accent, theme.ink(), 0.25f) : accent);
            canvas.surface(b, 0f, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);
            float lh = ctx.textMeasurer().lineHeight(FontRole.UI_SEMIBOLD, 11f);
            canvas.text(
                state.strings().currentBadge(),
                b.x(),
                b.y() + (b.height() - lh) * 0.5f,
                b.width(),
                FontRole.UI_SEMIBOLD,
                11f,
                ink,
                DrawCommand.TextAlign.CENTER,
                false
            );
        }
    }

    private static final class ModeTileNode extends UiNode<ModeTileNode> {
        private final GameModeSwitcherState state;
        private final GameModeSwitcherState.ModeOption option;
        private final AnchorSlot iconAnchor;
        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);

        ModeTileNode(
            GameModeSwitcherState state,
            GameModeSwitcherState.ModeOption option,
            AnchorSlot iconAnchor
        ) {
            this.state = state;
            this.option = option;
            this.iconAnchor = iconAnchor;
            id("gamemode-tile-" + option.id().name().toLowerCase(java.util.Locale.ROOT));
            grow(1f).minWidth(0f).height(98f).column().alignItems(FlexAlign.CENTER).justifyContent(Justify.CENTER).gap(8f).padding(8f, 12f, 8f, 10f);
            add(iconAnchor);
            add(
                Ui.label(option.label())
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(12.5f)
                    .maxWidth(104f)
            );
        }

        @Override
        public boolean isInteractive() {
            return true;
        }

        @Override
        public boolean isFocusable() {
            return true;
        }

        @Override
        public CursorShape preferredCursor() {
            return CursorShape.POINTER;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            hoverAnim.setTarget(isHovered() ? 1f : 0f);
            if (hoverAnim.advance(deltaSeconds, instant)) {
                markVisualDirty();
            }
        }

        @Override
        protected void onHoverChanged(boolean hovered) {
            if (hovered) {
                state.notifyHoverSelect(option.id());
            }
            markVisualDirty();
        }

        @Override
        public boolean onPointerClick(float x, float y, int button, int clickCount) {
            if (button == 0) {
                state.notifyCommit(option.id());
                return true;
            }
            return false;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect b = bounds();
            if (b.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            boolean selected = state.selectedMode() == option.id();
            int accent = accentForMode(theme, option.id());
            float h = hoverAnim.value();

            if (theme.isHighContrast()) {
                int fill = selected ? theme.surfaceHover() : theme.surface();
                int border = selected ? theme.focus() : theme.edge();
                canvas.surface(b, 0f, fill, fill, selected ? 2f : 1f, border, BevelStyle.FLAT, 0, 0, 0);
                if (selected) {
                    canvas.surface(new Rect(b.x() + 2f, b.y() + 2f, Math.max(0f, b.width() - 4f), 3f), 0f, theme.focus(), theme.focus(), 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                }
            } else {
                int baseFill = selected
                    ? ColorUtil.withAlpha(accent, theme.isLight() ? 0.14f : 0.20f)
                    : ColorUtil.withAlpha(theme.hud().slotFill(), theme.isLight() ? 0.72f : 0.56f);
                int hoverFill = ColorUtil.withAlpha(accent, theme.isLight() ? 0.18f : 0.24f);
                int fill = ColorUtil.lerp(baseFill, hoverFill, h * 0.5f);
                int border = selected
                    ? ColorUtil.withAlpha(accent, 0.90f)
                    : ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.55f : 0.45f);
                canvas.surface(
                    b,
                    0f,
                    fill,
                    ColorUtil.withAlpha(fill, 0.92f),
                    selected ? 1.5f : 1f,
                    border,
                    selected ? BevelStyle.RAISED : BevelStyle.FLAT,
                    selected ? ColorUtil.withAlpha(theme.bevelHighlight(), 0.35f) : 0,
                    selected ? ColorUtil.withAlpha(theme.bevelShadow(), 0.35f) : 0,
                    0
                );
                if (selected) {
                    canvas.surface(new Rect(b.x() + 1f, b.y() + 1f, Math.max(0f, b.width() - 2f), 3f), 0f, accent, accent, 0f, 0, BevelStyle.FLAT, 0, 0, 0);
                }
                if ((!ctx.theme().isHighContrast() && ctx.hasPointer())) {
                    int revealCol = ColorUtil.withAlpha(accent, theme.isLight() ? 0.48f : 0.58f);
                    int revealFill = ColorUtil.withAlpha(accent, theme.isLight() ? 0.08f : 0.12f);
                    canvas.reveal(b, 0f, ctx.pointerX(), ctx.pointerY(), 66f, 110f, 1.25f, revealCol, revealFill, 0f);
                }
            }

            // Recessed 0px socket behind the 3D item icon.
            Rect iconBox = iconAnchor.bounds();
            if (!iconBox.isEmpty()) {
                int wellFill = theme.isHighContrast()
                    ? theme.surface()
                    : ColorUtil.withAlpha(theme.isLight() ? theme.ink() : theme.hud().barTrack(), theme.isLight() ? 0.06f : 0.55f);
                int wellBorder = theme.isHighContrast()
                    ? theme.edge()
                    : ColorUtil.withAlpha(theme.edge(), 0.42f);
                canvas.surface(iconBox, 0f, wellFill, wellFill, 1f, wellBorder, BevelStyle.FLAT, 0, 0, 0);
            }

            // Corner shortcut numeral (1..4).
            canvas.text(
                option.shortcutNumber(),
                b.x() + 6f,
                b.y() + 6f,
                16f,
                FontRole.UI_SEMIBOLD,
                10f,
                selected ? (theme.isHighContrast() ? theme.focus() : accent) : theme.quiet(),
                DrawCommand.TextAlign.LEFT,
                false
            );
        }
    }
}
