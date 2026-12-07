package io.github.richasy.rodel.ui.core.widget;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.SceneCanvas;
import io.github.richasy.rodel.ui.core.scene.SurfaceOrnamentPayload;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SurfacePanelOrnamentTest {
    @Test
    void plainPanelEmitsNoCustomOrnamentCommand() {
        List<DrawCommand> cmds = renderPanel(Ui.panel().size(320f, 180f), false);
        assertTrue(cmds.stream().noneMatch(DrawCommand.Custom.class::isInstance));
    }

    @Test
    void ornamentedPanelEmitsSurfaceOrnamentPayloadAndLocalBlur() {
        SurfacePanel panel = Ui.panel()
            .size(360f, 220f)
            .localBlur(true)
            .ornament(SurfaceOrnamentPayload.MOTIF_CONSTELLATION_SPARK, SurfaceOrnamentPayload.ROLE_HERO)
            .ornamentColors(t -> 0xFF8B7CF6, t -> 0xFF38BDF8)
            .motifColor(t -> 0xFFC4B5FD)
            .ornamentIntensities(0.64f, 0.58f)
            .topCrownBar(true);

        List<DrawCommand> cmds = renderPanel(panel, false);
        assertTrue(cmds.stream().anyMatch(DrawCommand.LocalBlur.class::isInstance));
        DrawCommand.Custom custom = cmds.stream()
            .filter(DrawCommand.Custom.class::isInstance)
            .map(DrawCommand.Custom.class::cast)
            .findFirst()
            .orElseThrow();
        assertEquals(SurfaceOrnamentPayload.EFFECT_ID, custom.effectId());
        SurfaceOrnamentPayload payload = assertInstanceOf(SurfaceOrnamentPayload.class, custom.payload());
        assertEquals(SurfaceOrnamentPayload.MOTIF_CONSTELLATION_SPARK, payload.motifId());
        assertEquals(0xFF8B7CF6, payload.auraPrimaryArgb());
        assertEquals(0xFF38BDF8, payload.auraSecondaryArgb());
        assertEquals(0xFFC4B5FD, payload.motifColorArgb());
        assertEquals(0.64f, payload.auraIntensity(), 0.001f);
        assertEquals(0.58f, payload.motifIntensity(), 0.001f);
    }

    @Test
    void auraOnlyUsesMotifNoneAndCustomPainterSuppressedInHighContrast() {
        AtomicBoolean customCalled = new AtomicBoolean();
        SurfacePanel panel = Ui.panel()
            .size(300f, 160f)
            .auraOnly(SurfaceOrnamentPayload.ROLE_SUPPORT)
            .customOrnament((canvas, theme, bounds) -> customCalled.set(true));

        List<DrawCommand> normal = renderPanel(panel, false);
        assertTrue(customCalled.get());
        SurfaceOrnamentPayload payload = normal.stream()
            .filter(DrawCommand.Custom.class::isInstance)
            .map(c -> (SurfaceOrnamentPayload) ((DrawCommand.Custom) c).payload())
            .findFirst()
            .orElseThrow();
        assertEquals(SurfaceOrnamentPayload.MOTIF_NONE, payload.motifId());
        assertEquals(0f, payload.motifIntensity(), 0.001f);

        customCalled.set(false);
        List<DrawCommand> hc = renderPanel(panel, true);
        assertFalse(customCalled.get());
        assertTrue(hc.stream().noneMatch(DrawCommand.Custom.class::isInstance));
    }

    private static List<DrawCommand> renderPanel(SurfacePanel panel, boolean highContrast) {
        UiRoot root = new UiRoot(Ui.column().fillSize().children(panel));
        root.setTheme(highContrast ? RodelThemes.HIGH_CONTRAST : RodelThemes.DARK);
        List<DrawCommand> cmds = new ArrayList<>();
        SceneCanvas canvas = cmds::add;
        root.render(canvas, 800f, 600f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        return cmds;
    }
}
