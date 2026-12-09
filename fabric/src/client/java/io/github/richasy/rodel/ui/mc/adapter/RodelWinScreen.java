package io.github.richasy.rodel.ui.mc.adapter;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.input.KeyCode;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.system.WinCreditsState;
import io.github.richasy.rodel.ui.screens.system.WinCreditsState.CreditLine;
import io.github.richasy.rodel.ui.screens.system.WinCreditsState.LineKind;
import io.github.richasy.rodel.ui.screens.system.WinCreditsView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Editorial cinema screen extending vanilla {@link WinScreen} so {@code instanceof WinScreen},
 * {@link #isPauseScreen()}, {@link #isAllowedInPortal()}, and {@link #getBackgroundMusic()}
 * preserve exact vanilla runtime contracts while rendering crisp typography, sculpted 3D title
 * crest, wheel scrubbing, and quiet playback controls.
 */
public final class RodelWinScreen extends WinScreen implements FullscreenFrostedScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelUI");
    private static final Identifier END_POEM_LOCATION = Identifier.withDefaultNamespace("texts/end.txt");
    private static final Identifier CREDITS_LOCATION = Identifier.withDefaultNamespace("texts/credits.json");
    private static final Identifier POSTCREDITS_LOCATION = Identifier.withDefaultNamespace("texts/postcredits.txt");

    private final RodelScreenHost host = new RodelScreenHost();
    private final boolean poemMode;
    private final Runnable finishCallback;
    private final @Nullable Screen previousScreen;

    private @Nullable WinCreditsState state;
    private boolean shortcutsRegistered;
    private boolean playedEntrance;

    private RodelWinScreen(boolean poemMode, Runnable finishCallback, @Nullable Screen previousScreen) {
        super(poemMode, finishCallback);
        this.poemMode = poemMode;
        this.finishCallback = finishCallback != null ? finishCallback : () -> {};
        this.previousScreen = previousScreen;
    }

    public static RodelWinScreen fromVanilla(WinScreen vanilla, @Nullable Screen previousScreen) {
        return new RodelWinScreen(vanilla.poem, vanilla.onFinished, previousScreen);
    }

    public @Nullable WinCreditsState state() {
        return state;
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    private boolean isHighContrast() {
        return RodelScreenHost.isHighContrast(minecraft);
    }

    @Override
    protected void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        if (state == null) {
            state = buildState();
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = WinCreditsView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        if (!shortcutsRegistered) {
            shortcutsRegistered = true;
            WinCreditsView.registerShortcuts(host.uiRoot(), state);
        }
        if (!playedEntrance) {
            playedEntrance = true;
            WinCreditsView.playEntrance(
                tree,
                host.uiRoot().motion(),
                isHighContrast(),
                RodelBackdropScreen.shouldPreserveBackdropCurtain(previousScreen)
            );
        }
    }

    @Override
    public void tick() {
        if (minecraft != null) {
            minecraft.getMusicManager().tick();
            minecraft.getSoundManager().tick(false);
        }
        // Scroll timing advances smoothly inside WinCreditsView's delta-time tick.
    }

    @Override
    public Component getNarrationMessage() {
        return Component.translatable(poemMode ? "rodel_ui.win.eyebrow.poem" : "rodel_ui.win.eyebrow.credits");
    }

    @Override
    public void onClose() {
        if (state != null) {
            state.invokeFinish();
        } else {
            finishCallback.run();
        }
    }

    @Override
    public void clearFocus() {
        host.clearFocus();
        super.clearFocus();
    }

    @Override
    public void removed() {
        host.onRemoved(minecraft);
        super.removed();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        if (isHighContrast()) {
            graphics.fill(0, 0, width, height, RodelThemes.HIGH_CONTRAST.surface());
            return;
        }
        if (poemMode) {
            // Base deep obsidian fill underneath WinCreditsView's procedural End Cosmos GPU shader
            // (replaces vanilla's low-resolution tiled END_PORTAL pixel static with crisp high-DPI starlight).
            graphics.fill(0, 0, width, height, 0xFF05080F);
            return;
        }
        if (minecraft != null && minecraft.level == null) {
            if (RodelUiConfig.get().useStylizedBackdrop() && StylizedBackdropRenderer.isAvailable()) {
                RodelBackdropScreen.requestLivingStylizedBackdrop(
                    host,
                    mouseX,
                    mouseY,
                    width,
                    height,
                    preferredThemeMode() == ThemeMode.LIGHT
                );
            } else {
                extractPanorama(graphics);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredThemeMode(),
            () -> poemMode ? "RodelWinScreen[EndPoem]" : "RodelWinScreen[Credits]",
            (w, h) -> WinCreditsView.compose(state, w, h)
        );
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return host.mouseClicked(event);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return host.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return host.mouseDragged(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return host.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (state != null) {
            int key = event.key();
            if (key == KeyCode.SPACE) {
                state.setSpaceHeld(true);
                return true;
            }
            if (key == InputConstants.KEY_LCONTROL || key == InputConstants.KEY_RCONTROL) {
                state.setCtrlHeld(true);
                return true;
            }
            if (key == KeyCode.UP) {
                state.setReverseHeld(true);
                return true;
            }
        }
        return host.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (state != null) {
            int key = event.key();
            if (key == KeyCode.SPACE) {
                state.setSpaceHeld(false);
                return true;
            }
            if (key == InputConstants.KEY_LCONTROL || key == InputConstants.KEY_RCONTROL) {
                state.setCtrlHeld(false);
                return true;
            }
            if (key == KeyCode.UP) {
                state.setReverseHeld(false);
                return true;
            }
        }
        return host.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return host.charTyped(event);
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        return host.preeditUpdated(event);
    }

    @Override
    public boolean capturesInput() {
        return host.capturesTextInput();
    }

    @Override
    public boolean isInputCaptured() {
        return host.capturesTextInput() || super.isInputCaptured();
    }

    private WinCreditsState buildState() {
        WinCreditsState.Strings strings = new WinCreditsState.Strings(
            Component.translatable(poemMode ? "rodel_ui.win.eyebrow.poem" : "rodel_ui.win.eyebrow.credits").getString(),
            Component.translatable("rodel_ui.win.eyebrow.credits").getString(),
            Component.translatable("rodel_ui.win.skip").getString(),
            Component.translatable("rodel_ui.win.pause").getString(),
            Component.translatable("rodel_ui.win.resume").getString(),
            Component.translatable("rodel_ui.win.speed").getString(),
            Component.translatable("rodel_ui.win.hint").getString(),
            Component.translatable("rodel_ui.win.chapter.opening").getString(),
            Component.translatable("rodel_ui.win.chapter.story").getString(),
            Component.translatable("rodel_ui.win.chapter.starlight").getString(),
            Component.translatable("rodel_ui.win.chapter.chorus").getString(),
            Component.translatable("rodel_ui.win.chapter.finale").getString(),
            Component.translatable("rodel_ui.win.chapter.credits").getString(),
            Component.translatable("rodel_ui.win.chapter.epilogue").getString()
        );
        List<CreditLine> lines = loadLines(strings);
        return new WinCreditsState(
            poemMode,
            strings,
            lines,
            () -> {
                if (!poemMode) {
                    RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), previousScreen, "win-credits-backdrop");
                }
                finishCallback.run();
            }
        );
    }

    private List<CreditLine> loadLines(WinCreditsState.Strings strings) {
        List<CreditLine> out = new ArrayList<>();
        if (minecraft == null) {
            return out;
        }
        ResourceManager rm = minecraft.getResourceManager();
        String playerName = minecraft.getUser() != null ? minecraft.getUser().getName() : "Player";
        if (poemMode) {
            readPoemFile(rm, END_POEM_LOCATION, playerName, strings, out);
            out.add(new CreditLine(LineKind.POEM_STANZA_BREAK, strings.chapterCredits(), true));
            out.add(new CreditLine(LineKind.BLANK, "", true));
        }
        readCreditsJson(rm, CREDITS_LOCATION, out);
        if (poemMode) {
            out.add(new CreditLine(LineKind.BLANK, "", true));
            out.add(new CreditLine(LineKind.POEM_STANZA_BREAK, strings.chapterEpilogue(), true));
            readPostCreditsFile(rm, POSTCREDITS_LOCATION, playerName, out);
        }
        return out;
    }

    private record RawStanza(LineKind voice, String text) {}

    private static void readPoemFile(
        ResourceManager rm,
        Identifier id,
        String playerName,
        WinCreditsState.Strings strings,
        List<CreditLine> out
    ) {
        List<RawStanza> stanzas = new ArrayList<>();
        try (BufferedReader reader = rm.openAsReader(id)) {
            String raw;
            while ((raw = reader.readLine()) != null) {
                String line = raw.replace("PLAYERNAME", playerName)
                    .replace("§f§k§a§b", "✦✦✦✦");
                if (line.isBlank()) {
                    continue;
                }
                LineKind kind = LineKind.POEM_NARRATION;
                if (line.startsWith("§3")) {
                    kind = LineKind.POEM_VOICE_A;
                } else if (line.startsWith("§2")) {
                    kind = LineKind.POEM_VOICE_B;
                }
                String clean = stripSectionFormatting(line).strip();
                if (!clean.isEmpty()) {
                    stanzas.add(new RawStanza(kind, clean));
                }
            }
        } catch (IOException e) {
            LOGGER.warn("Failed to read poem resource {}", id, e);
            return;
        }
        if (stanzas.isEmpty()) {
            return;
        }

        int count = stanzas.size();
        boolean[] isChorus = new boolean[count];
        boolean matchedEnglishChorus = false;
        for (int i = 0; i < count; i++) {
            if (stanzas.get(i).text().toLowerCase(Locale.ROOT).startsWith("and the universe said")) {
                isChorus[i] = true;
                matchedEnglishChorus = true;
            }
        }
        if (!matchedEnglishChorus && count >= 10) {
            detectLocalizedChorusRun(stanzas, isChorus);
        }

        boolean prevWasBreak = false;
        for (int i = 0; i < count; i++) {
            RawStanza stanza = stanzas.get(i);
            String lower = stanza.text().toLowerCase(Locale.ROOT);
            boolean startsChorus = isChorus[i] && (i == 0 || !isChorus[i - 1]);
            boolean endsChorus = !isChorus[i] && i > 0 && isChorus[i - 1];
            boolean movementTurn = i > 0 && (
                lower.startsWith("once upon a time")
                    || lower.startsWith("let's go back")
                    || lower.startsWith("let's go further back")
                    || startsChorus
                    || endsChorus
                    || lower.startsWith("and the game was over")
            );
            if (movementTurn && !prevWasBreak) {
                String chapterTag = "";
                if (lower.startsWith("once upon a time")) {
                    chapterTag = strings.chapterStory();
                } else if (lower.startsWith("let's go back") || lower.startsWith("let's go further back")) {
                    chapterTag = strings.chapterStarlight();
                } else if (startsChorus) {
                    chapterTag = strings.chapterChorus();
                } else if (endsChorus || lower.startsWith("and the game was over")) {
                    chapterTag = strings.chapterFinale();
                }
                out.add(new CreditLine(LineKind.POEM_STANZA_BREAK, chapterTag, true));
                prevWasBreak = true;
            }

            boolean isFinale = count >= 6 && i >= count - 2 && stanza.text().length() <= 48;
            if (isFinale) {
                out.add(new CreditLine(LineKind.POEM_FINALE, stanza.text(), true));
            } else if (isChorus[i]) {
                LineKind chorusKind = stanza.voice() == LineKind.POEM_VOICE_B
                    ? LineKind.POEM_CHORUS_B
                    : LineKind.POEM_CHORUS_A;
                out.add(new CreditLine(chorusKind, stanza.text(), true));
            } else if (endsChorus || lower.startsWith("and the game was over")) {
                out.add(new CreditLine(LineKind.POEM_NARRATION, stanza.text(), true));
            } else {
                out.add(new CreditLine(stanza.voice(), stanza.text(), stanza.voice() == LineKind.POEM_NARRATION));
            }
            prevWasBreak = false;
        }
    }

    private static void detectLocalizedChorusRun(List<RawStanza> stanzas, boolean[] isChorus) {
        int limit = Math.max(0, stanzas.size() - 3);
        int i = 0;
        while (i < limit) {
            String first = stanzas.get(i).text();
            if (first.length() < 4) {
                i++;
                continue;
            }
            String prefix = first.substring(0, Math.min(4, first.length()));
            int j = i + 1;
            while (j < limit
                && stanzas.get(j).text().startsWith(prefix)
                && stanzas.get(j).voice() != stanzas.get(j - 1).voice()) {
                j++;
            }
            if (j - i >= 6) {
                for (int k = i; k < j; k++) {
                    isChorus[k] = true;
                }
                return;
            }
            i = Math.max(i + 1, j);
        }
    }

    private static void readPostCreditsFile(
        ResourceManager rm,
        Identifier id,
        String playerName,
        List<CreditLine> out
    ) {
        try (BufferedReader reader = rm.openAsReader(id)) {
            String raw;
            while ((raw = reader.readLine()) != null) {
                String line = raw.replace("PLAYERNAME", playerName);
                if (line.isBlank()) {
                    continue;
                }
                int attribIdx = line.indexOf("§7");
                if (attribIdx > 0) {
                    String quote = stripSectionFormatting(line.substring(0, attribIdx)).strip();
                    String attrib = stripSectionFormatting(line.substring(attribIdx + 2)).strip();
                    if (!quote.isEmpty()) {
                        out.add(new CreditLine(LineKind.POEM_EPIGRAPH, quote, true));
                    }
                    if (!attrib.isEmpty()) {
                        if (attrib.startsWith("- ")) {
                            attrib = "— " + attrib.substring(2).strip();
                        }
                        out.add(new CreditLine(LineKind.POEM_EPIGRAPH, attrib, true));
                    }
                } else {
                    String clean = stripSectionFormatting(line).strip();
                    if (!clean.isEmpty()) {
                        out.add(new CreditLine(LineKind.POEM_EPIGRAPH, clean, true));
                    }
                }
            }
        } catch (IOException e) {
            LOGGER.warn("Failed to read post-credits epigraph resource {}", id, e);
        }
    }

    private static void readCreditsJson(ResourceManager rm, Identifier id, List<CreditLine> out) {
        try (BufferedReader reader = rm.openAsReader(id)) {
            JsonElement parsed = JsonParser.parseReader(reader);
            if (!parsed.isJsonArray()) {
                return;
            }
            for (JsonElement secElem : parsed.getAsJsonArray()) {
                if (!secElem.isJsonObject()) {
                    continue;
                }
                JsonObject secObj = secElem.getAsJsonObject();
                String section = secObj.has("section") ? secObj.get("section").getAsString() : "";
                if (!section.isBlank()) {
                    out.add(new CreditLine(LineKind.SECTION_HEADING, section, true));
                }
                JsonArray disciplines = secObj.has("disciplines") ? secObj.getAsJsonArray("disciplines") : null;
                if (disciplines == null) {
                    continue;
                }
                for (JsonElement discElem : disciplines) {
                    if (!discElem.isJsonObject()) {
                        continue;
                    }
                    JsonObject discObj = discElem.getAsJsonObject();
                    String discipline = discObj.has("discipline") ? discObj.get("discipline").getAsString() : "";
                    if (!discipline.isBlank()) {
                        out.add(new CreditLine(LineKind.DISCIPLINE, discipline, true));
                    }
                    JsonArray titles = discObj.has("titles") ? discObj.getAsJsonArray("titles") : null;
                    if (titles == null) {
                        continue;
                    }
                    for (JsonElement titleElem : titles) {
                        if (!titleElem.isJsonObject()) {
                            continue;
                        }
                        JsonObject titleObj = titleElem.getAsJsonObject();
                        String title = titleObj.has("title") ? titleObj.get("title").getAsString() : "";
                        if (!title.isBlank()) {
                            out.add(new CreditLine(LineKind.DISCIPLINE, title, true));
                        }
                        JsonArray names = titleObj.has("names") ? titleObj.getAsJsonArray("names") : null;
                        if (names != null) {
                            for (JsonElement nameElem : names) {
                                String name = nameElem.getAsString();
                                if (!name.isBlank()) {
                                    out.add(new CreditLine(LineKind.CREDIT_NAME, name, true));
                                }
                            }
                        }
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Failed to read credits resource {}", id, e);
        }
    }

    private static String stripSectionFormatting(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '§' && i + 1 < text.length()) {
                i++;
                continue;
            }
            sb.append(ch);
        }
        return sb.toString();
    }
}
