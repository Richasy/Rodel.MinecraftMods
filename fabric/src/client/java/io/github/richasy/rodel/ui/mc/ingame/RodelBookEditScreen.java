package io.github.richasy.rodel.ui.mc.ingame;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.screens.ingame.BookEditState;
import io.github.richasy.rodel.ui.screens.ingame.BookEditView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundEditBookPacket;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WritableBookContent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.ListIterator;
import java.util.Optional;

/**
 * Rodel illuminated architectural writing desk extending {@link BookEditScreen}, powered by
 * {@link io.github.richasy.rodel.ui.core.widget.TextArea} with full SDL 3.4 CJK IME &amp;
 * IMBlocker composition support.
 */
public final class RodelBookEditScreen extends BookEditScreen {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;

    private final RodelScreenHost host = new RodelScreenHost();
    private final Player localOwner;
    private final ItemStack localBook;
    private final InteractionHand localHand;
    private final List<String> localPages = new ArrayList<>();

    private @Nullable BookEditState state;
    private @Nullable BookEditView view;
    private int currentPageIndex;

    public RodelBookEditScreen(
        Player owner,
        ItemStack book,
        InteractionHand hand,
        WritableBookContent content
    ) {
        super(owner, book, hand, content);
        this.localOwner = owner;
        this.localBook = book;
        this.localHand = hand;
        content.getPages(false).forEach(localPages::add);
        if (localPages.isEmpty()) {
            localPages.add("");
        }
    }

    public static RodelBookEditScreen fromVanilla(BookEditScreen vanilla) {
        List<Filterable<String>> filterables = new ArrayList<>(vanilla.pages.size());
        for (String p : vanilla.pages) {
            filterables.add(Filterable.passThrough(p != null ? p : ""));
        }
        return new RodelBookEditScreen(
            vanilla.owner,
            vanilla.book,
            vanilla.hand,
            new WritableBookContent(filterables)
        );
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public @Nullable BookEditState state() {
        return state;
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    @Override
    protected void init() {
        host.bindMinecraft(minecraft);
        if (localPages.isEmpty()) {
            localPages.add("");
        }
        currentPageIndex = Math.max(0, Math.min(localPages.size() - 1, currentPageIndex));

        BookEditState.Strings strings = new BookEditState.Strings(
            trOrFallback("rodel_ui.book.eyebrow.edit", "Book and Quill"),
            tr("book.edit.title"),
            trOrFallback("rodel_ui.book.editor_placeholder", "Write on this page…"),
            trOrFallback("rodel_ui.book.prev_page", "Previous"),
            trOrFallback("rodel_ui.book.next_page", "Next"),
            trOrFallback("rodel_ui.book.new_page", "New Page"),
            tr("book.signButton"),
            CommonComponents.GUI_DONE.getString(),
            trOrFallback("rodel_ui.book.page_indicator", "Page %d of %d"),
            "%d / %d"
        );

        this.state = new BookEditState(
            strings,
            currentPageIndex,
            localPages.size(),
            localPages.get(currentPageIndex),
            this::handleTextChanged,
            this::handlePrevPage,
            this::handleNextPage,
            this::handleOpenSignScreen,
            this::handleDone
        );
        this.view = new BookEditView(state);
        float w = Math.max(1f, width / DESIGN_SCALE);
        float h = Math.max(1f, height / DESIGN_SCALE);
        host.attachTree(view.root(), host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        host.uiRoot().focus(view.editor());
    }

    @Override
    protected void setInitialFocus() {
        // Focus belongs to Rodel's TextArea inside UiRoot.
    }

    private void handleTextChanged(String nextText) {
        if (currentPageIndex >= 0 && currentPageIndex < localPages.size()) {
            localPages.set(currentPageIndex, nextText);
        }
    }

    private void handlePrevPage() {
        if (currentPageIndex > 0) {
            currentPageIndex--;
            playPageTurn();
            syncViewPage();
        }
    }

    private void handleNextPage() {
        if (currentPageIndex < localPages.size() - 1) {
            currentPageIndex++;
            playPageTurn();
            syncViewPage();
            return;
        }
        if (localPages.size() < BookEditState.MAX_PAGES && !localPages.get(currentPageIndex).isEmpty()) {
            localPages.add("");
            currentPageIndex = localPages.size() - 1;
            playPageTurn();
            syncViewPage();
        }
    }

    private void syncViewPage() {
        if (state == null || view == null) {
            return;
        }
        state.syncPage(currentPageIndex, localPages.size(), localPages.get(currentPageIndex));
        view.syncFromState();
        host.uiRoot().focus(view.editor());
    }

    private void handleOpenSignScreen() {
        if (minecraft == null) {
            return;
        }
        eraseTrailingEmptyPages();
        if (localPages.isEmpty()) {
            localPages.add("");
        }
        minecraft.gui.setScreen(new RodelBookSignScreen(this, localOwner, localHand, localPages));
    }

    private void handleDone() {
        saveChangesAndSend();
        if (minecraft != null) {
            minecraft.gui.setScreen(null);
        }
    }

    private void eraseTrailingEmptyPages() {
        ListIterator<String> it = localPages.listIterator(localPages.size());
        while (it.hasPrevious() && it.previous().isEmpty()) {
            it.remove();
        }
    }

    private void saveChangesAndSend() {
        eraseTrailingEmptyPages();
        List<Filterable<String>> filterables = new ArrayList<>(localPages.size());
        for (String p : localPages) {
            filterables.add(Filterable.passThrough(p));
        }
        localBook.set(DataComponents.WRITABLE_BOOK_CONTENT, new WritableBookContent(filterables));
        int slot = localHand == InteractionHand.MAIN_HAND
            ? localOwner.getInventory().getSelectedSlot()
            : 40;
        if (minecraft != null && minecraft.getConnection() != null) {
            minecraft.getConnection().send(new ServerboundEditBookPacket(slot, List.copyOf(localPages), Optional.empty()));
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
            () -> "RodelBookEditScreen · page=" + (currentPageIndex + 1) + "/" + localPages.size(),
            null
        );
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!host.isComposingText()) {
            if (event.key() == InputConstants.KEY_PAGEUP) {
                handlePrevPage();
                return true;
            }
            if (event.key() == InputConstants.KEY_PAGEDOWN) {
                handleNextPage();
                return true;
            }
        }
        if (host.keyPressed(event)) {
            return true;
        }
        if (event.isEscape()) {
            handleDone();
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
        if (minecraft != null) {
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
