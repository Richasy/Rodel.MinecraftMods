package io.github.richasy.rodel.ui.mc.ingame;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.ingame.BookViewState;
import io.github.richasy.rodel.ui.screens.ingame.BookViewView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Rodel illuminated architectural folio extending {@link BookViewScreen}.
 */
public final class RodelBookViewScreen extends BookViewScreen {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;

    private final RodelScreenHost host = new RodelScreenHost();
    private @Nullable BookViewState state;
    private @Nullable BookViewView view;
    private List<ClickEvent> activeClickEvents = List.of();
    private int localPage;

    public RodelBookViewScreen(BookAccess bookAccess) {
        super(bookAccess);
    }

    public static RodelBookViewScreen fromVanilla(BookViewScreen vanilla) {
        RodelBookViewScreen replacement = new RodelBookViewScreen(vanilla.bookAccess);
        replacement.localPage = Math.max(0, vanilla.currentPage);
        return replacement;
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public @Nullable BookViewState state() {
        return state;
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    @Override
    protected void init() {
        host.bindMinecraft(minecraft);
        RodelBookPageSupport.ConvertedPage converted = RodelBookPageSupport.convertPage(font, this.bookAccess, localPage);
        this.activeClickEvents = converted.clickEvents();
        int count = Math.max(1, this.bookAccess.getPageCount());
        localPage = Math.max(0, Math.min(count - 1, localPage));

        BookViewState.Strings strings = new BookViewState.Strings(
            trOrFallback("rodel_ui.book.eyebrow.written", "Written Book"),
            this.getTitle().getString(),
            trOrFallback("rodel_ui.book.prev_page", "Previous"),
            trOrFallback("rodel_ui.book.next_page", "Next"),
            CommonComponents.GUI_DONE.getString(),
            tr("lectern.take_book"),
            trOrFallback("rodel_ui.book.empty_page", "This page is blank."),
            trOrFallback("rodel_ui.book.page_indicator", "Page %d of %d")
        );

        this.state = new BookViewState(
            strings,
            false,
            false,
            localPage,
            count,
            converted.lines(),
            this::pageBack,
            this::pageForward,
            this::handleSpanClick,
            () -> {},
            this::onClose
        );
        this.view = new BookViewView(state);
        float w = Math.max(1f, width / DESIGN_SCALE);
        float h = Math.max(1f, height / DESIGN_SCALE);
        host.attachTree(view.root(), host.resolveTheme(minecraft, preferredThemeMode()), w, h);
    }

    @Override
    public void setBookAccess(BookAccess bookAccess) {
        super.setBookAccess(bookAccess);
        this.localPage = 0;
        refreshPage();
    }

    @Override
    public boolean setPage(int page) {
        int count = Math.max(1, this.bookAccess.getPageCount());
        int clamped = Math.max(0, Math.min(count - 1, page));
        if (clamped != localPage) {
            localPage = clamped;
            this.currentPage = clamped;
            refreshPage();
            return true;
        }
        return false;
    }

    @Override
    protected boolean forcePage(int page) {
        return setPage(page);
    }

    @Override
    protected void pageBack() {
        if (localPage > 0) {
            localPage--;
            this.currentPage = localPage;
            playPageTurn();
            refreshPage();
        }
    }

    @Override
    protected void pageForward() {
        if (localPage < Math.max(1, this.bookAccess.getPageCount()) - 1) {
            localPage++;
            this.currentPage = localPage;
            playPageTurn();
            refreshPage();
        }
    }

    private void refreshPage() {
        if (state == null || view == null || font == null) {
            return;
        }
        int count = Math.max(1, this.bookAccess.getPageCount());
        localPage = Math.max(0, Math.min(count - 1, localPage));
        RodelBookPageSupport.ConvertedPage converted = RodelBookPageSupport.convertPage(font, this.bookAccess, localPage);
        this.activeClickEvents = converted.clickEvents();
        state.updatePage(localPage, count, converted.lines());
        view.syncFromState();
    }

    private void handleSpanClick(int actionId) {
        if (actionId >= 0 && actionId < activeClickEvents.size()) {
            handleClickEvent(activeClickEvents.get(actionId));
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
            () -> "RodelBookViewScreen · page=" + (localPage + 1),
            null
        );
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_PAGEUP || event.key() == InputConstants.KEY_LEFT) {
            pageBack();
            return true;
        }
        if (event.key() == InputConstants.KEY_PAGEDOWN || event.key() == InputConstants.KEY_RIGHT) {
            pageForward();
            return true;
        }
        if (host.keyPressed(event)) {
            return true;
        }
        if (event.isEscape()) {
            onClose();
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
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return host.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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

    private void playPageTurn() {
        if (minecraft != null && this.playTurnSound) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
        }
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static String trOrFallback(String key, String fallback) {
        return net.minecraft.locale.Language.getInstance().has(key) ? tr(key) : fallback;
    }
}
