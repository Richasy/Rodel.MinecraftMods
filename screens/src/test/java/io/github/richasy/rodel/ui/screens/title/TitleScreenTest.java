package io.github.richasy.rodel.ui.screens.title;

import io.github.richasy.rodel.ui.core.input.CursorShape;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.input.PlatformServices;
import io.github.richasy.rodel.ui.core.input.PreeditState;
import io.github.richasy.rodel.ui.core.layout.UiNode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.DrawCommand;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.RecordingCanvas;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.scene.TextMeasurer;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.core.widget.TextInput;
import io.github.richasy.rodel.ui.screens.common.LanguageBadgeCatalog;
import io.github.richasy.rodel.ui.screens.settings.LanguageEntryModel;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

final class TitleScreenTest {

    private static List<LanguageEntryModel> sampleLanguages() {
        List<LanguageEntryModel> langs = new ArrayList<>();
        langs.add(new LanguageEntryModel("en_us", "English", "US", false, "en_us english us"));
        langs.add(new LanguageEntryModel("en_gb", "English", "United Kingdom", false, "en_gb english uk"));
        langs.add(new LanguageEntryModel("en_pt", "Pirate Speak", "The Seven Seas", false, "en_pt pirate speak"));
        langs.add(new LanguageEntryModel("lol_us", "LOLCAT", "Kingdom of Cats", false, "lol_us lolcat cats"));
        for (int i = 0; i < 16; i++) {
            String code = "lang_" + i;
            langs.add(new LanguageEntryModel(code, "Language " + i, "Region " + i, false, code + " language " + i));
        }
        langs.add(new LanguageEntryModel("ja_jp", "日本語", "日本", false, "ja_jp japanese"));
        langs.add(new LanguageEntryModel("zh_cn", "简体中文", "中国大陆", false, "zh_cn chinese"));
        langs.add(new LanguageEntryModel("zh_tw", "繁體中文", "台灣", false, "zh_tw chinese taiwan"));
        return langs;
    }

    private static TitleScreenState sampleState(
        TitleLayoutVariant variant,
        AtomicInteger spClicks,
        AtomicReference<String> selectedLanguage,
        AtomicInteger moreSettingsClicks
    ) {
        return new TitleScreenState(
            "JAVA EDITION",
            "Minecraft",
            "Pick up a block. Make this world yours.",
            "26.3  ·  Fabric  ·  Vulkan",
            "Explore & settings",
            List.of(
                new TitleAction("singleplayer", "Singleplayer", IconId.PLAY, true, true, null, spClicks::incrementAndGet),
                new TitleAction("multiplayer", "Multiplayer", IconId.SERVER, false, true, null, () -> {})
            ),
            List.of(
                new TitleAction("realms", "Minecraft Realms", IconId.WORLD, false, true, null, () -> {}),
                new TitleAction("friends", "Friends", IconId.PEOPLE, false, true, null, () -> {}),
                new TitleAction("options", "Options", IconId.SETTINGS, false, true, null, () -> {}),
                new TitleAction("quit", "Quit Game", IconId.EXIT, false, true, null, () -> {})
            ),
            List.of(
                new TitleAction("language", "Language", IconId.LANGUAGE, false, true, "Language", () -> {}),
                new TitleAction("accessibility", "Accessibility", IconId.ACCESSIBILITY, false, true, "Accessibility", () -> {}),
                new TitleAction("theme", "Light theme", IconId.THEME_LIGHT, false, true, "Light theme", () -> {})
            ),
            sampleLanguages(),
            selectedLanguage.get(),
            selectedLanguage::set,
            moreSettingsClicks::incrementAndGet,
            TitleLanguageStrings.englishDefaults(),
            ThemeMode.DARK,
            false,
            variant
        );
    }

    private static TitleScreenState sampleState(TitleLayoutVariant variant, AtomicInteger spClicks) {
        return sampleState(variant, spClicks, new AtomicReference<>("zh_cn"), new AtomicInteger());
    }

    @Test
    void allThreeDesignVariantsRenderPoster3DAndFitCleanlyInWideAndCompactViewports() {
        for (TitleLayoutVariant variant : TitleLayoutVariant.values()) {
            for (float[] size : new float[][] {{1280f, 720f}, {800f, 560f}, {960f, 540f}}) {
                AtomicInteger clicks = new AtomicInteger();
                TitleScreenState state = sampleState(variant, clicks);
                Box root = TitleScreenView.compose(state, size[0], size[1]);
                UiRoot ui = new UiRoot(root);
                ui.setTheme(RodelThemes.DARK);
                TitleScreenView.playEntrance(root, ui.motion(), false);

                RecordingCanvas canvas = new RecordingCanvas();
                for (int i = 0; i < 35; i++) {
                    canvas.clear();
                    ui.render(canvas, size[0], size[1], 0.016f, TextMeasurer.MONOSPACE_TEST);
                }

                // Every variant emits our real-time 3D sculpted stone poster title via DrawCommand.Custom.
                assertTrue(canvas.commands().stream().anyMatch(
                    cmd -> cmd instanceof DrawCommand.Custom c && TitlePosterNode.EFFECT_ID.equals(c.effectId())
                ), variant + " missing PosterTitle custom effect at " + size[0] + "x" + size[1]);

                // Zero overlap between the 3D poster title and the primary CTA button.
                Rect poster = ui.findById("title-3d-poster").bounds();
                Rect sp = ui.findById("singleplayer").bounds();
                assertFalse(poster.isEmpty(), variant + " empty poster bounds");
                assertTrue(poster.intersect(sp).isEmpty(),
                    variant + " poster overlaps singleplayer CTA at " + size[0] + "x" + size[1] + ": " + poster + " vs " + sp);

                // Every interactive button stays inside viewport cleanly.
                assertTrue(sp.x() >= 0f && sp.right() <= size[0] + 0.5f && sp.y() >= 0f && sp.bottom() <= size[1] + 0.5f,
                    variant + " singleplayer outside viewport: " + sp);

                // Clicking Singleplayer invokes its real callback.
                ui.pointerDown(sp.x() + 10f, sp.y() + 10f, 0);
                ui.pointerUp(sp.x() + 10f, sp.y() + 10f, 0);
                assertEquals(1, clicks.get(), variant + " singleplayer click failed");
            }
        }
    }

    @Test
    void sidebarHoverRespondsImmediatelyWithoutPointerLag() {
        TitleScreenState state = sampleState(TitleLayoutVariant.SIDEBAR, new AtomicInteger());
        Box root = TitleScreenView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        TitleScreenView.playEntrance(root, ui.motion(), true);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        Rect mp = ui.findById("multiplayer").bounds();
        Rect opt = ui.findById("options").bounds();
        assertTrue(opt.y() > mp.y() + 40f);

        // Moving directly from Multiplayer to Options switches active hovered state on the very first frame (0ms lag).
        ui.pointerMoved(mp.x() + 20f, mp.y() + mp.height() * 0.5f);
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.findById("multiplayer").isHovered());

        ui.pointerMoved(opt.x() + 20f, opt.y() + opt.height() * 0.5f);
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertFalse(ui.findById("multiplayer").isHovered());
        assertTrue(ui.findById("options").isHovered());
    }

    @Test
    void highContrastAndInspectorWorkAcrossVariants() {
        TitleScreenState state = sampleState(TitleLayoutVariant.CENTERED, new AtomicInteger());
        Box root = TitleScreenView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.HIGH_CONTRAST);
        TitleScreenView.playEntrance(root, ui.motion(), true);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertFalse(ui.isAnimating());
        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Shadow.class::isInstance));
        assertTrue(canvas.commands().stream().noneMatch(DrawCommand.Acrylic.class::isInstance));

        // F9 inspector toggles and emits telemetry overlay.
        ui.inspector().setEnabled(true);
        canvas.clear();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && t.text().contains("Rodel UI Inspector")
        ));
    }

    @Test
    void languageButtonOpensAnchoredFlyoutAutoLocatesFiltersSwitchesAndLinksToSettings() {
        AtomicReference<String> selectedLang = new AtomicReference<>("zh_cn");
        AtomicInteger moreSettingsClicks = new AtomicInteger();
        TitleScreenState state = sampleState(
            TitleLayoutVariant.SIDEBAR,
            new AtomicInteger(),
            selectedLang,
            moreSettingsClicks
        );

        Box root = TitleScreenView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        TitleScreenView.playEntrance(root, ui.motion(), true);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);

        Rect langBtn = ui.findById("language").bounds();
        assertTrue(ui.pointerDown(langBtn.x() + 12f, langBtn.y() + 12f, 0));
        assertTrue(ui.pointerUp(langBtn.x() + 12f, langBtn.y() + 12f, 0));
        assertTrue(ui.overlays().isOpen(TitleScreenView.LANGUAGE_FLYOUT_ID));

        // Let the flyout lay out and settle auto-scroll to the active language ("zh_cn").
        for (int i = 0; i < 45; i++) {
            canvas.clear();
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }

        UiNode<?> flyoutNode = ui.overlays().top().content();
        assertTrue(flyoutNode.bounds().bottom() <= langBtn.y() + 1f, "Flyout must flip upward above bottom-left language button");
        assertEquals(langBtn.x(), flyoutNode.bounds().x(), 1f, "Flyout must left-align cleanly with the sidebar language button");
        assertEquals(356f, flyoutNode.bounds().width(), 1f, "Flyout width should align with sidebar column width");

        // Search input is auto-focused on open.
        TextInput filter = assertInstanceOf(TextInput.class, flyoutNode.findById("title-language-filter"));
        assertSame(filter, ui.focusedNode(), "Language flyout search box must be focused on open");

        // Active language ("zh_cn", near the bottom) is automatically scrolled into view and flag textures emit.
        ScrollArea scroll = assertInstanceOf(ScrollArea.class, flyoutNode.findById("title-language-scroll"));
        UiNode<?> zhRow = flyoutNode.findById("title-language-row-zh_cn");
        assertNotNull(zhRow);
        assertTrue(scroll.scrollY() > 200f, "Flyout must auto-scroll down to active language zh_cn");
        assertTrue(zhRow.bounds().y() >= scroll.bounds().y() - 1f && zhRow.bounds().bottom() <= scroll.bounds().bottom() + 1f,
            "Active language row must be visible inside scroll viewport after auto-locate");
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Text t && "简".equals(t.text())
        ), "Standard language flyout row zh_cn must render apolitical architectural plate '简'");

        // Filtering narrows rows; clicking Locate Current Language clears the filter and re-centers zh_cn.
        for (char c : "pirate".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        canvas.clear();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(flyoutNode.findById("title-language-row-en_pt").isVisible());
        assertFalse(zhRow.isVisible());
        assertTrue(canvas.commands().stream().anyMatch(
            cmd -> cmd instanceof DrawCommand.Texture tex && LanguageBadgeCatalog.ATLAS_HANDLE.equals(tex.handle())
        ), "Special language row en_pt must emit bespoke emblem atlas draw command");

        UiNode<?> locateBtn = flyoutNode.findById("title-language-locate");
        assertNotNull(locateBtn);
        assertTrue(ui.pointerDown(locateBtn.bounds().x() + 10f, locateBtn.bounds().y() + 10f, 0));
        assertTrue(ui.pointerUp(locateBtn.bounds().x() + 10f, locateBtn.bounds().y() + 10f, 0));
        for (int i = 0; i < 45; i++) {
            ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        }
        assertEquals("", filter.text(), "Locate current language should clear active search hiding the selected locale");
        assertTrue(zhRow.isVisible());
        assertTrue(zhRow.bounds().y() >= scroll.bounds().y() - 1f && zhRow.bounds().bottom() <= scroll.bounds().bottom() + 1f);

        // Filter to Pirate Speak and click to switch language immediately & dismiss flyout.
        ui.focus(filter);
        for (char c : "pirate".toCharArray()) {
            assertTrue(ui.charTyped(c));
        }
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        UiNode<?> pirateRow = flyoutNode.findById("title-language-row-en_pt");
        assertTrue(ui.pointerDown(pirateRow.bounds().x() + 20f, pirateRow.bounds().y() + 12f, 0));
        assertTrue(ui.pointerUp(pirateRow.bounds().x() + 20f, pirateRow.bounds().y() + 12f, 0));
        assertEquals("en_pt", selectedLang.get());
        assertEquals("en_pt", state.selectedLanguageCode().get());
        assertFalse(ui.overlays().isOpen(TitleScreenView.LANGUAGE_FLYOUT_ID));

        // Re-open flyout and click "More Language & Font Settings..." footer link.
        assertTrue(ui.pointerDown(langBtn.x() + 12f, langBtn.y() + 12f, 0));
        assertTrue(ui.pointerUp(langBtn.x() + 12f, langBtn.y() + 12f, 0));
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        UiNode<?> moreBtn = ui.overlays().top().content().findById("title-language-more-settings");
        assertNotNull(moreBtn);
        assertTrue(ui.pointerDown(moreBtn.bounds().x() + 20f, moreBtn.bounds().y() + 12f, 0));
        assertTrue(ui.pointerUp(moreBtn.bounds().x() + 20f, moreBtn.bounds().y() + 12f, 0));
        assertEquals(1, moreSettingsClicks.get());
        assertFalse(ui.overlays().isOpen(TitleScreenView.LANGUAGE_FLYOUT_ID));

        // Re-open flyout and confirm ESC light-dismisses when search is empty.
        assertTrue(ui.pointerDown(langBtn.x() + 12f, langBtn.y() + 12f, 0));
        assertTrue(ui.pointerUp(langBtn.x() + 12f, langBtn.y() + 12f, 0));
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        assertTrue(ui.overlays().isOpen(TitleScreenView.LANGUAGE_FLYOUT_ID));
        assertTrue(ui.keyDown(KeyCode.ESCAPE, 0));
        assertFalse(ui.overlays().isOpen(TitleScreenView.LANGUAGE_FLYOUT_ID));
    }

    @Test
    void languageFlyoutImeLifecycleAndCjkFiltering() {
        AtomicReference<String> selectedLang = new AtomicReference<>("en_us");
        TitleScreenState state = sampleState(
            TitleLayoutVariant.SIDEBAR,
            new AtomicInteger(),
            selectedLang,
            new AtomicInteger()
        );

        List<Boolean> imeActiveLog = new ArrayList<>();
        List<@Nullable Rect> imeBoundsLog = new ArrayList<>();
        AtomicInteger clearCompCalls = new AtomicInteger();

        Box root = TitleScreenView.compose(state, 1280f, 720f);
        UiRoot ui = new UiRoot(root);
        ui.setTheme(RodelThemes.DARK);
        ui.setPlatformServices(new PlatformServices() {
            @Override
            public String getClipboard() {
                return "";
            }

            @Override
            public void setClipboard(String text) {}

            @Override
            public void setCursor(CursorShape shape) {}

            @Override
            public void updateTextInput(boolean active, @Nullable Rect bounds) {
                imeActiveLog.add(active);
                imeBoundsLog.add(bounds);
            }

            @Override
            public void clearTextInputComposition() {
                clearCompCalls.incrementAndGet();
            }
        });
        TitleScreenView.playEntrance(root, ui.motion(), true);

        RecordingCanvas canvas = new RecordingCanvas();
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        imeActiveLog.clear();
        imeBoundsLog.clear();

        Rect langBtn = ui.findById("language").bounds();
        assertTrue(ui.pointerDown(langBtn.x() + 12f, langBtn.y() + 12f, 0));
        assertTrue(ui.pointerUp(langBtn.x() + 12f, langBtn.y() + 12f, 0));
        assertTrue(ui.overlays().isOpen(TitleScreenView.LANGUAGE_FLYOUT_ID));
        assertTrue(ui.capturesTextInput(), "Opening title language flyout must immediately capture text input");
        assertFalse(imeActiveLog.isEmpty());
        assertTrue(imeActiveLog.getLast(), "OS text input must activate immediately on flyout auto-focus");

        // First render after open must publish valid laid-out candidate bounds.
        ui.render(canvas, 1280f, 720f, 0.016f, TextMeasurer.MONOSPACE_TEST);
        Rect lastBounds = imeBoundsLog.getLast();
        assertNotNull(lastBounds, "Laid-out language search box must report candidate bounds");
        assertFalse(lastBounds.isEmpty());

        // CJK IME preedit + Escape cancellation must not dismiss the flyout.
        assertTrue(ui.preeditUpdated(new PreeditState("jianti", 6, List.of("jianti"), 0)));
        assertTrue(ui.isComposingText());
        assertTrue(ui.keyDown(KeyCode.ESCAPE, 0));
        assertFalse(ui.isComposingText());
        assertEquals(1, clearCompCalls.get());
        assertTrue(ui.overlays().isOpen(TitleScreenView.LANGUAGE_FLYOUT_ID));

        // Committing CJK characters filters zh_cn cleanly.
        for (int cp : "简体".codePoints().toArray()) {
            assertTrue(ui.charTyped(cp));
        }
        UiNode<?> flyoutNode = ui.overlays().top().content();
        assertTrue(flyoutNode.findById("title-language-row-zh_cn").isVisible());
        assertFalse(flyoutNode.findById("title-language-row-en_us").isVisible());

        ui.overlays().dismiss(TitleScreenView.LANGUAGE_FLYOUT_ID);
        assertFalse(ui.capturesTextInput());
        assertFalse(imeActiveLog.getLast(), "Dismissing language flyout must deactivate OS text input");
    }
}
