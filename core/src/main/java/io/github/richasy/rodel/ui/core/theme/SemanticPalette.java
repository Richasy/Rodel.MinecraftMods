package io.github.richasy.rodel.ui.core.theme;

/**
 * Semantic theme tokens for critical actions, smoked-glass tooltips, dividers,
 * and frameless editorial typography controls.
 */
public record SemanticPalette(
    int critical,
    int criticalHover,
    int tooltipTop,
    int tooltipBottom,
    int tooltipBorder,
    int tooltipInk,
    int divider,
    int editorialInk,
    int editorialInkActive,
    int editorialIcon,
    int editorialMeta,
    int editorialMetaActive,
    int editorialWash,
    int editorialBorder,
    int selectionIndicator,
    int matteTint,
    int matteTintHover,
    int matteTintPressed,
    int matteBorder,
    int matteBorderHover
) {
    public static SemanticPalette lerp(SemanticPalette a, SemanticPalette b, float t) {
        return new SemanticPalette(
            ColorUtil.lerp(a.critical, b.critical, t),
            ColorUtil.lerp(a.criticalHover, b.criticalHover, t),
            ColorUtil.lerp(a.tooltipTop, b.tooltipTop, t),
            ColorUtil.lerp(a.tooltipBottom, b.tooltipBottom, t),
            ColorUtil.lerp(a.tooltipBorder, b.tooltipBorder, t),
            ColorUtil.lerp(a.tooltipInk, b.tooltipInk, t),
            ColorUtil.lerp(a.divider, b.divider, t),
            ColorUtil.lerp(a.editorialInk, b.editorialInk, t),
            ColorUtil.lerp(a.editorialInkActive, b.editorialInkActive, t),
            ColorUtil.lerp(a.editorialIcon, b.editorialIcon, t),
            ColorUtil.lerp(a.editorialMeta, b.editorialMeta, t),
            ColorUtil.lerp(a.editorialMetaActive, b.editorialMetaActive, t),
            ColorUtil.lerp(a.editorialWash, b.editorialWash, t),
            ColorUtil.lerp(a.editorialBorder, b.editorialBorder, t),
            ColorUtil.lerp(a.selectionIndicator, b.selectionIndicator, t),
            ColorUtil.lerp(a.matteTint, b.matteTint, t),
            ColorUtil.lerp(a.matteTintHover, b.matteTintHover, t),
            ColorUtil.lerp(a.matteTintPressed, b.matteTintPressed, t),
            ColorUtil.lerp(a.matteBorder, b.matteBorder, t),
            ColorUtil.lerp(a.matteBorderHover, b.matteBorderHover, t)
        );
    }
}
