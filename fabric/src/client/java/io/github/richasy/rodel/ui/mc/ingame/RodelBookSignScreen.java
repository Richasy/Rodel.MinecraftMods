package io.github.richasy.rodel.ui.mc.ingame;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.ingame.BookSignState;
import io.github.richasy.rodel.ui.screens.ingame.BookSignView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.inventory.BookSignScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundEditBookPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Rodel ceremonial folio signing dialog extending {@link BookSignScreen}.
 */
public final class RodelBookSignScreen extends BookSignScreen {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;

    private final RodelScreenHost host = new RodelScreenHost();
    private final BookEditScreen parentEditScreen;
    private final Player localOwner;
    private final InteractionHand localHand;
    private final List<String> localPages;

    private @Nullable BookSignState state;
    private @Nullable BookSignView view;

    public RodelBookSignScreen(
        BookEditScreen bookEditScreen,
        Player owner,
        InteractionHand hand,
        List<String> pages
    ) {
        super(bookEditScreen, owner, hand, pages);
        this.parentEditScreen = bookEditScreen;
        this.localOwner = owner;
        this.localHand = hand;
        this.localPages = List.copyOf(pages);
    }

    public static RodelBookSignScreen fromVanilla(BookSignScreen vanilla) {
        return new RodelBookSignScreen(vanilla.bookEditScreen, vanilla.owner, vanilla.hand, vanilla.pages);
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public @Nullable BookSignState state() {
        return state;
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    @Override
    protected void init() {
        host.bindMinecraft(minecraft);
        String author = Component.translatable("book.byAuthor", localOwner.getName().getString()).getString();
        String pageCountLabel = String.format(
            java.util.Locale.ROOT,
            trOrFallback("rodel_ui.book.page_count", "%d pages"),
            Math.max(1, localPages.size())
        );

        BookSignState.Strings strings = new BookSignState.Strings(
            trOrFallback("rodel_ui.book.eyebrow.sign", "Finalize Book"),
            tr("book.sign.title"),
            tr("book.editTitle"),
            tr("book.sign.titlebox"),
            author,
            pageCountLabel,
            trOrFallback("rodel_ui.book.sign_warning_title", "Permanent Action"),
            tr("book.finalizeWarning"),
            tr("book.finalizeButton"),
            CommonComponents.GUI_CANCEL.getString()
        );

        this.state = new BookSignState(
            strings,
            "",
            this::handleSignAndClose,
            this::handleCancel
        );
        this.view = new BookSignView(state);
        float w = Math.max(1f, width / DESIGN_SCALE);
        float h = Math.max(1f, height / DESIGN_SCALE);
        host.attachTree(view.root(), host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        host.uiRoot().focus(view.titleInput());
    }

    @Override
    protected void setInitialFocus() {
        // Focus belongs to Rodel's TextInput inside UiRoot.
    }

    private void handleSignAndClose(String title) {
        int slot = localHand == InteractionHand.MAIN_HAND
            ? localOwner.getInventory().getSelectedSlot()
            : 40;
        if (minecraft != null && minecraft.getConnection() != null) {
            minecraft.getConnection().send(new ServerboundEditBookPacket(slot, localPages, Optional.of(title)));
        }
        if (minecraft != null) {
            minecraft.gui.setScreen(null);
        }
    }

    private void handleCancel() {
        if (minecraft != null) {
            minecraft.gui.setScreen(parentEditScreen);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Rendered cleanly via InGameFocusVeil + InGameOrnamentSlab.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredThemeMode(),
            () -> "RodelBookSignScreen",
            null
        );
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (host.keyPressed(event)) {
            return true;
        }
        if (event.isEscape()) {
            handleCancel();
            return true;
        }
        return false;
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
    public boolean capturesInput() {
        return host.capturesTextInput();
    }

    @Override
    public boolean isInputCaptured() {
        return host.capturesTextInput() || super.isInputCaptured();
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

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static String trOrFallback(String key, String fallback) {
        return net.minecraft.locale.Language.getInstance().has(key) ? tr(key) : fallback;
    }
}
