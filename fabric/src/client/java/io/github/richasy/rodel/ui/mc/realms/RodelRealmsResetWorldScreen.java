package io.github.richasy.rodel.ui.mc.realms;

import com.mojang.realmsclient.dto.RealmsServer;
import com.mojang.realmsclient.gui.screens.RealmsResetWorldScreen;
import com.mojang.realmsclient.gui.screens.RealmsSelectFileToUploadScreen;
import com.mojang.realmsclient.gui.screens.RealmsSelectWorldTemplateScreen;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.adapter.FullscreenFrostedScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelBackdropScreen;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.realms.RealmsModels;
import io.github.richasy.rodel.ui.screens.realms.RealmsResetWorldState;
import io.github.richasy.rodel.ui.screens.realms.RealmsResetWorldView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Rodel adapter for {@link RealmsResetWorldScreen}, extending the vanilla class so
 * {@code RealmsSelectFileToUploadScreen} and {@code RealmsUploadScreen} receive a typed parent.
 */
public final class RodelRealmsResetWorldScreen extends RealmsResetWorldScreen implements FullscreenFrostedScreen, RodelRealmsScreenMarker {
    private final RodelScreenHost host = new RodelScreenHost();
    private @Nullable RealmsResetWorldState state;
    private boolean playedEntrance;
    private boolean shortcutsRegistered;

    public RodelRealmsResetWorldScreen(RealmsResetWorldScreen vanilla) {
        super(
            vanilla.lastScreen,
            vanilla.serverData,
            vanilla.slot,
            vanilla.getTitle(),
            vanilla.subtitle,
            vanilla.resetTaskTitle,
            vanilla.realmCreationTask,
            vanilla.resetWorldRunnable
        );
        this.templates = vanilla.templates;
        this.adventuremaps = vanilla.adventuremaps;
        this.experiences = vanilla.experiences;
        this.inspirations = vanilla.inspirations;
    }

    public static RodelRealmsResetWorldScreen fromVanilla(RealmsResetWorldScreen vanilla) {
        return new RodelRealmsResetWorldScreen(vanilla);
    }

    public UiRoot uiRoot() { return host.uiRoot(); }

    @Override
    public void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        if (state == null) {
            List<RealmsModels.ActionTile> tiles = List.of(
                new RealmsModels.ActionTile("new_world", IconId.WORLD, RodelRealmsHostHelper.tr("mco.reset.world.generate"), RodelRealmsHostHelper.tr("rodel_ui.realms.reset.new_world.desc"), true, true),
                new RealmsModels.ActionTile("upload", IconId.CLOUD, RodelRealmsHostHelper.tr("mco.upload.select.world.title"), RodelRealmsHostHelper.tr("rodel_ui.realms.reset.upload.desc"), true, false),
                new RealmsModels.ActionTile("templates", IconId.LAYOUT, RodelRealmsHostHelper.tr("mco.reset.world.template"), RodelRealmsHostHelper.tr("rodel_ui.realms.reset.templates.desc"), true, false),
                new RealmsModels.ActionTile("adventures", IconId.COMPASS, RodelRealmsHostHelper.tr("mco.reset.world.adventure"), RodelRealmsHostHelper.tr("rodel_ui.realms.reset.adventures.desc"), true, false),
                new RealmsModels.ActionTile("experiences", IconId.SPARKLE, RodelRealmsHostHelper.tr("mco.reset.world.experience"), RodelRealmsHostHelper.tr("rodel_ui.realms.reset.experiences.desc"), true, false),
                new RealmsModels.ActionTile("inspiration", IconId.MOUNTAIN, RodelRealmsHostHelper.tr("mco.reset.world.inspiration"), RodelRealmsHostHelper.tr("rodel_ui.realms.reset.inspiration.desc"), true, false)
            );
            state = new RealmsResetWorldState(
                RodelRealmsHostHelper.tr("rodel_ui.realms.reset.eyebrow"),
                getTitle().getString(),
                subtitle != null ? subtitle.getString() : "",
                CommonComponents.GUI_BACK.getString(),
                tiles
            );
            state.setOnBack(this::onClose);
            state.setOnSelectTile(this::handleTile);
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = RealmsResetWorldView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, RodelRealmsHostHelper.preferredThemeMode()), w, h);
        if (!shortcutsRegistered) {
            shortcutsRegistered = true;
            RealmsResetWorldView.registerShortcuts(host.uiRoot(), state);
        }
        if (!playedEntrance) {
            playedEntrance = true;
            RealmsResetWorldView.playEntrance(
                tree,
                host.uiRoot().motion(),
                RodelRealmsHostHelper.isHighContrast(minecraft),
                RodelBackdropScreen.shouldPreserveBackdropCurtain(lastScreen)
            );
        }
    }

    @Override
    protected void repositionElements() {}
    @Override
    protected void setInitialFocus() {}

    @Override
    public Component getNarrationMessage() {
        return getTitle();
    }

    @Override
    public void onClose() {
        RodelRealmsHostHelper.playClickSound(minecraft);
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), lastScreen, "realms-reset-backdrop");
        if (minecraft != null) {
            minecraft.gui.setScreen(lastScreen);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        RodelRealmsHostHelper.extractLivingBackdrop(
            minecraft, host, graphics, width, height, mouseX, mouseY, () -> extractPanorama(graphics)
        );
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        if (state == null) init();
        RealmsResetWorldState cur = state;
        host.render(minecraft, font, graphics, width, height, mouseX, mouseY,
            RodelRealmsHostHelper.preferredThemeMode(),
            () -> "RodelRealmsResetWorldScreen",
            (w, h) -> RealmsResetWorldView.compose(cur, w, h));
    }

    @Override
    public void clearFocus() { host.clearFocus(); super.clearFocus(); }
    @Override
    public void removed() { host.onRemoved(minecraft); super.removed(); }
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) { return host.mouseClicked(event); }
    @Override
    public boolean mouseReleased(MouseButtonEvent event) { return host.mouseReleased(event); }
    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) { return host.mouseDragged(event); }
    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) { return host.mouseScrolled(mx, my, sx, sy); }
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (host.keyPressed(event)) return true;
        if (event.isEscape()) { onClose(); return true; }
        return false;
    }
    @Override
    public boolean keyReleased(KeyEvent event) { return host.keyReleased(event) || super.keyReleased(event); }
    @Override
    public boolean charTyped(CharacterEvent event) { return host.charTyped(event) || super.charTyped(event); }
    @Override
    public boolean preeditUpdated(PreeditEvent event) { return host.preeditUpdated(event) || super.preeditUpdated(event); }

    private void handleTile(String id) {
        if (minecraft == null) return;
        RodelRealmsHostHelper.playClickSound(minecraft);
        switch (id) {
            case "new_world" -> CreateWorldScreen.openFresh(minecraft, () -> minecraft.gui.setScreen(this));
            case "upload" -> minecraft.gui.setScreen(new RealmsSelectFileToUploadScreen(realmCreationTask, serverData.id, slot, this));
            case "templates" -> minecraft.gui.setScreen(new RealmsSelectWorldTemplateScreen(Component.translatable("mco.reset.world.template"), this::templateSelectionCallback, RealmsServer.WorldType.NORMAL, templates));
            case "adventures" -> minecraft.gui.setScreen(new RealmsSelectWorldTemplateScreen(Component.translatable("mco.reset.world.adventure"), this::templateSelectionCallback, RealmsServer.WorldType.ADVENTUREMAP, adventuremaps));
            case "experiences" -> minecraft.gui.setScreen(new RealmsSelectWorldTemplateScreen(Component.translatable("mco.reset.world.experience"), this::templateSelectionCallback, RealmsServer.WorldType.EXPERIENCE, experiences));
            case "inspiration" -> minecraft.gui.setScreen(new RealmsSelectWorldTemplateScreen(Component.translatable("mco.reset.world.inspiration"), this::templateSelectionCallback, RealmsServer.WorldType.INSPIRATION, inspirations));
            default -> {}
        }
    }
}
