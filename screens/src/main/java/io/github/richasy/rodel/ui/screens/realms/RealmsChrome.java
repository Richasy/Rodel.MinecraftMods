package io.github.richasy.rodel.ui.screens.realms;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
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
import io.github.richasy.rodel.ui.core.theme.HudPalette;
import io.github.richasy.rodel.ui.core.theme.UiTheme;
import io.github.richasy.rodel.ui.core.widget.Badge;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.Ui;
import io.github.richasy.rodel.ui.screens.container.ContainerOrnamentPayload;
import io.github.richasy.rodel.ui.screens.ingame.InGameOrnamentSlab;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Shared architectural 0px frosted glass surfaces, sovereign Realms ornament slabs,
 * selectable row cards, and semantic badges reused across all Realms views.
 */
public final class RealmsChrome {
    private RealmsChrome() {}

    /**
     * Creates a frosted sovereign slab with {@link ContainerOrnamentPayload#MOTIF_REALMS_CROWN}.
     */
    public static InGameOrnamentSlab crownSlab(int panelRole) {
        return new InGameOrnamentSlab()
            .motif(ContainerOrnamentPayload.MOTIF_REALMS_CROWN, panelRole)
            .accent(UiTheme::primary, t -> t.semantics().warning())
            .intensities(0.56f, 0.54f)
            .topCrownBar(true)
            .elevatedShadow(true)
            .column();
    }

    /**
     * Returns the canonical semantic tone for a {@link RealmsModels.RealmStatus}.
     */
    public static Badge.Tone statusTone(RealmsModels.RealmStatus status) {
        return switch (status) {
            case OPEN -> Badge.Tone.SUCCESS;
            case CLOSED -> Badge.Tone.NEUTRAL;
            case EXPIRED -> Badge.Tone.CRITICAL;
            case UNINITIALIZED -> Badge.Tone.ACCENT;
        };
    }

    /**
     * Returns the canonical semantic tone for a {@link RealmsModels.RegionQuality}.
     */
    public static Badge.Tone qualityTone(RealmsModels.RegionQuality quality) {
        return switch (quality) {
            case GREAT -> Badge.Tone.SUCCESS;
            case GOOD -> Badge.Tone.INFO;
            case OKAY -> Badge.Tone.WARNING;
            case POOR -> Badge.Tone.CRITICAL;
            case UNKNOWN -> Badge.Tone.NEUTRAL;
        };
    }

    /**
     * Builds a crisp key-value architectural metadata row.
     */
    public static Box keyValueRow(String key, String value) {
        return Ui.row()
            .widthPercent(1f)
            .shrink(0f)
            .padding(12f, 9f, 12f, 9f)
            .gap(12f)
            .alignItems(FlexAlign.CENTER)
            .justifyContent(Justify.SPACE_BETWEEN)
            .children(
                Ui.label(key)
                    .fontRole(FontRole.UI_SEMIBOLD)
                    .fontSize(12.5f)
                    .muted()
                    .shrink(0f),
                Ui.label(value)
                    .fontRole(FontRole.UI_REGULAR)
                    .fontSize(13f)
                    .grow(1f)
                    .minWidth(0f)
                    .align(DrawCommand.TextAlign.RIGHT)
            );
    }

    /**
     * Arranges cards into balanced equal-width architectural rows without Taffy grid track
     * over-expansion when child cards declare {@code widthPercent(1f)}.
     */
    public static Box cardGrid(String id, int columns, float gap, List<? extends UiNode<?>> cards) {
        int cols = Math.max(1, columns);
        Box container = Ui.column()
            .id(id)
            .widthPercent(1f)
            .shrink(0f)
            .gap(gap);
        if (cols == 1) {
            for (UiNode<?> card : cards) {
                card.widthPercent(1f).shrink(0f);
                container.add(card);
            }
            return container;
        }
        for (int i = 0; i < cards.size(); i += cols) {
            Box row = Ui.row()
                .widthPercent(1f)
                .shrink(0f)
                .gap(gap)
                .alignItems(FlexAlign.STRETCH);
            for (int c = 0; c < cols; c++) {
                int idx = i + c;
                if (idx < cards.size()) {
                    UiNode<?> card = cards.get(idx);
                    card.widthPercent(1f).grow(1f).minWidth(0f);
                    row.add(Ui.column().grow(1f).flexBasisPx(0f).minWidth(0f).children(card));
                } else {
                    row.add(Ui.box().grow(1f).flexBasisPx(0f).minWidth(0f));
                }
            }
            container.add(row);
        }
        return container;
    }

    /**
     * Reusable 0px frosted glass pane matching MultiplayerHub and SettingsWorkbench surfaces.
     */
    public static final class FrostedPane extends UiNode<FrostedPane> {
        private boolean elevatedShadow = true;

        public FrostedPane() {
            column();
        }

        public FrostedPane elevatedShadow(boolean elevatedShadow) {
            this.elevatedShadow = elevatedShadow;
            return this;
        }

        @Override
        protected void render(SceneCanvas canvas, UiContext ctx) {
            Rect b = bounds();
            if (b.isEmpty()) {
                return;
            }
            UiTheme theme = ctx.theme();
            float radius = theme.cornerRadius();
            if (theme.isHighContrast()) {
                canvas.surface(b, 0f, theme.surface(), theme.surface(), 1.5f, theme.edge(), BevelStyle.FLAT, 0, 0, 0);
                return;
            }
            if (elevatedShadow) {
                int shadowCol = ColorUtil.withAlpha(theme.shadow(), theme.isLight() ? 0.24f : 0.56f);
                canvas.emit(new DrawCommand.Shadow(b, radius, 14f, 0f, 0f, 5f, shadowCol, false, true));
            }
            Rect blurRect = new Rect(
                b.x() + 2f,
                b.y() + 2f,
                Math.max(1f, b.width() - 4f),
                Math.max(1f, b.height() - 4f)
            );
            HudPalette hud = theme.hud();
            canvas.localBlur(blurRect, 1f, 0.90f, hud.blurTint(), theme.isLight() ? 0.84f : 0.72f, theme.isLight());
            int fillTop = ColorUtil.withAlpha(theme.surfaceTopSheen(), theme.isLight() ? 0.86f : 0.78f);
            int fillBot = ColorUtil.withAlpha(theme.surfaceBottomSheen(), theme.isLight() ? 0.90f : 0.84f);
            int border = ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.74f : 0.64f);
            canvas.surface(
                b,
                radius,
                fillTop,
                fillBot,
                1f,
                border,
                BevelStyle.RAISED,
                ColorUtil.withAlpha(theme.bevelHighlight(), theme.isLight() ? 0.50f : 0.22f),
                ColorUtil.withAlpha(theme.bevelShadow(), theme.isLight() ? 0.14f : 0.38f),
                0
            );
        }
    }

    /**
     * Sharp architectural clickable card with optional 3px left accent selection bar,
     * spring hover wash, keyboard activation, and strict 0px geometry.
     */
    public static final class SelectableRowCard extends UiNode<SelectableRowCard> {
        private boolean selected;
        private boolean enabled = true;
        private boolean accentStripe;
        private @Nullable Runnable onClick;
        private @Nullable Runnable onDoubleClick;
        private final SpringMotion hoverAnim = new SpringMotion(0f, SpringSpec.STIFF);

        public SelectableRowCard() {
            row();
            widthPercent(1f);
            shrink(0f);
        }

        public SelectableRowCard selected(boolean selected) {
            this.selected = selected;
            markVisualDirty();
            return this;
        }

        public SelectableRowCard enabled(boolean enabled) {
            this.enabled = enabled;
            markVisualDirty();
            return this;
        }

        public SelectableRowCard accentStripe(boolean accentStripe) {
            this.accentStripe = accentStripe;
            markVisualDirty();
            return this;
        }

        public SelectableRowCard onClick(@Nullable Runnable onClick) {
            this.onClick = onClick;
            return this;
        }

        public SelectableRowCard onDoubleClick(@Nullable Runnable onDoubleClick) {
            this.onDoubleClick = onDoubleClick;
            return this;
        }

        @Override
        public boolean isInteractive() {
            return enabled && (onClick != null || onDoubleClick != null);
        }

        @Override
        public boolean isFocusable() {
            return isInteractive();
        }

        @Override
        public CursorShape preferredCursor() {
            return isInteractive() ? CursorShape.POINTER : CursorShape.DEFAULT;
        }

        @Override
        public void tick(float deltaSeconds, boolean instant) {
            hoverAnim.setTarget(isHovered() && isInteractive() ? 1f : 0f);
            hoverAnim.advance(deltaSeconds, instant);
        }

        @Override
        public boolean onPointerClick(float x, float y, int button, int clickCount) {
            if (!isInteractive() || button != 0) {
                return false;
            }
            if (clickCount >= 2 && onDoubleClick != null) {
                onDoubleClick.run();
                return true;
            }
            if (onClick != null) {
                onClick.run();
                return true;
            }
            return false;
        }

        @Override
        public boolean onKeyDown(int keyCode, int modifiers) {
            if (!isInteractive()) {
                return false;
            }
            if (keyCode == KeyCode.ENTER || keyCode == KeyCode.SPACE) {
                if (onClick != null) {
                    onClick.run();
                    return true;
                }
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
            float radius = theme.cornerRadius();
            float hT = hoverAnim.value();

            if (theme.isHighContrast()) {
                int border = (selected || isFocused()) ? theme.focus() : theme.edge();
                float strokeW = (selected || isFocused()) ? 2f : 1f;
                canvas.surface(b, 0f, theme.surface(), theme.surface(), strokeW, border, BevelStyle.FLAT, 0, 0, 0);
                if (selected || accentStripe) {
                    canvas.surface(
                        new Rect(b.x() + 1f, b.y() + 1f, 3f, Math.max(0f, b.height() - 2f)),
                        0f,
                        theme.focus(),
                        theme.focus(),
                        0f,
                        0,
                        BevelStyle.FLAT,
                        0,
                        0,
                        0
                    );
                }
                return;
            }

            int baseFill = selected
                ? ColorUtil.lerp(theme.surfaceTopSheen(), theme.primary(), theme.isLight() ? 0.10f : 0.15f)
                : ColorUtil.withAlpha(theme.surfaceTopSheen(), theme.isLight() ? 0.62f : 0.56f);
            int hoverFill = ColorUtil.lerp(baseFill, theme.ink(), theme.isLight() ? 0.04f : 0.06f);
            int fill = ColorUtil.lerp(baseFill, hoverFill, hT);

            int border = selected
                ? ColorUtil.withAlpha(theme.primary(), theme.isLight() ? 0.62f : 0.72f)
                : ColorUtil.withAlpha(theme.edge(), theme.isLight() ? 0.45f + 0.25f * hT : 0.42f + 0.26f * hT);

            canvas.surface(b, radius, fill, fill, 1f, border, BevelStyle.FLAT, 0, 0, 0);

            if ((selected || accentStripe) && b.width() > 4f && b.height() > 2f) {
                canvas.surface(
                    new Rect(b.x() + 1f, b.y() + 1f, 3f, b.height() - 2f),
                    0f,
                    theme.primary(),
                    theme.primary(),
                    0f,
                    0,
                    BevelStyle.FLAT,
                    0,
                    0,
                    0
                );
            }

            if (isFocused()) {
                canvas.surface(b, 0f, 0, 0, 1.5f, theme.focus(), BevelStyle.FLAT, 0, 0, 0);
            }
        }
    }
}
