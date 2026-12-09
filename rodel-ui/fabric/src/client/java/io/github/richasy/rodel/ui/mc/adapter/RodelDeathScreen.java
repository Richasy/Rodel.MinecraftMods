package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.pause.DeathScreenState;
import io.github.richasy.rodel.ui.screens.pause.DeathScreenView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

import java.net.URI;

/**
 * Living-World Death Screen extending vanilla {@link DeathScreen} so
 * {@code ClientPacketListener.handleRespawn}'s {@code instanceof DeathScreen} check closes the
 * screen cleanly on respawn, while rendering our frosted crimson-veiled dossier card and inline
 * delayed Title Screen confirmation modal.
 */
public final class RodelDeathScreen extends DeathScreen implements FullscreenFrostedScreen {
    private final RodelScreenHost host = new RodelScreenHost();
    private final @Nullable Component deathCause;
    private final boolean isHardcore;
    private final LocalPlayer deadPlayer;

    private DeathScreenState state;
    private boolean playedEntrance;

    public RodelDeathScreen(@Nullable Component causeOfDeath, boolean hardcore, LocalPlayer player) {
        super(causeOfDeath, hardcore, player);
        this.deathCause = causeOfDeath;
        this.isHardcore = hardcore;
        this.deadPlayer = player;
    }

    public static RodelDeathScreen fromVanilla(DeathScreen vanilla) {
        return new RodelDeathScreen(vanilla.causeOfDeath, vanilla.hardcore, vanilla.player);
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public DeathScreenState state() {
        return state;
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
        Box tree = DeathScreenView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        if (!playedEntrance) {
            playedEntrance = true;
            DeathScreenView.playEntrance(tree, host.uiRoot().motion(), isHighContrast());
        }
    }

    @Override
    public void tick() {
        if (state != null) {
            state.tickDelay();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        if (isHighContrast()) {
            graphics.fill(0, 0, width, height, RodelThemes.HIGH_CONTRAST.surface());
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
        // When minecraft.level != null, leave background NO-OP so the live tilted 3D world breathes
        // directly beneath the full-screen frosted crimson veil.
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
            () -> "RodelDeathScreen · hardcore=" + isHardcore,
            (w, h) -> DeathScreenView.compose(state, w, h)
        );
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
        return host.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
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

    private DeathScreenState buildState() {
        String eyebrow = tr(isHardcore ? "rodel_ui.death.eyebrow.hardcore" : "rodel_ui.death.eyebrow.survival");
        String title = getTitle().getString();
        String causeText = deathCause != null ? deathCause.getString().strip() : null;
        URI causeUri = findFirstOpenUrl(deathCause);
        String scoreVal = deadPlayer != null ? Integer.toString(deadPlayer.getScore()) : "0";
        String respawnText = tr(isHardcore ? "deathScreen.spectate" : "deathScreen.respawn");
        String titleScreenText = tr("deathScreen.titleScreen");
        boolean hasDraftReport = minecraft != null && minecraft.getReportingContext().hasDraftReport();

        return new DeathScreenState(
            isHardcore,
            eyebrow,
            title,
            causeText,
            causeUri != null ? tr("rodel_ui.death.open_link") : null,
            tr("rodel_ui.death.score_label"),
            scoreVal,
            respawnText,
            titleScreenText,
            hasDraftReport,
            hasDraftReport ? tr("rodel_ui.pause.badge.draft_report") : null,
            tr("deathScreen.quit.confirm"),
            tr("rodel_ui.death.quit_confirm.message"),
            titleScreenText,
            tr("deathScreen.respawn"),
            DeathScreenState.DEFAULT_LOCKOUT_TICKS,
            this::respawnPlayer,
            this::requestExitToTitle,
            this::exitToTitleNow,
            this::respawnFromConfirm,
            causeUri != null ? () -> openCauseUri(causeUri) : null
        );
    }

    private void respawnPlayer() {
        playClickSound();
        if (deadPlayer != null) {
            deadPlayer.respawn();
        }
    }

    private void respawnFromConfirm() {
        playClickSound();
        if (deadPlayer != null) {
            deadPlayer.respawn();
        }
        if (minecraft != null) {
            minecraft.gui.setScreen(null);
        }
    }

    private void requestExitToTitle() {
        playClickSound();
        if (minecraft == null) {
            return;
        }
        minecraft.getReportingContext().draftReportHandled(
            minecraft,
            this,
            this::handleExitAfterDraftReport,
            true
        );
    }

    private void handleExitAfterDraftReport() {
        if (isHardcore) {
            exitToTitleNow();
            return;
        }
        if (state != null) {
            DeathScreenView.openQuitConfirmModal(host.uiRoot(), state, DeathScreenState.DEFAULT_LOCKOUT_TICKS);
        }
    }

    private void exitToTitleNow() {
        playClickSound();
        if (minecraft == null) {
            return;
        }
        if (minecraft.level != null) {
            minecraft.level.disconnect(ClientLevel.DEFAULT_QUIT_MESSAGE);
        }
        minecraft.disconnectWithSavingScreen();
        minecraft.gui.setScreen(new TitleScreen());
    }

    private void openCauseUri(URI uri) {
        playClickSound();
        if (minecraft != null) {
            Screen.clickUrlAction(minecraft, this, uri);
        }
    }

    private static @Nullable URI findFirstOpenUrl(@Nullable Component component) {
        if (component == null) {
            return null;
        }
        ClickEvent clickEvent = component.getStyle().getClickEvent();
        if (clickEvent instanceof ClickEvent.OpenUrl openUrl) {
            return openUrl.uri();
        }
        for (Component sibling : component.getSiblings()) {
            URI nested = findFirstOpenUrl(sibling);
            if (nested != null) {
                return nested;
            }
        }
        return null;
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        }
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }
}
