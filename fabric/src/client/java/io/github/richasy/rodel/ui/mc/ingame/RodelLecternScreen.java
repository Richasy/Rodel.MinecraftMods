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
import net.minecraft.client.gui.screens.inventory.LecternScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.inventory.LecternMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Rodel illuminated architectural lectern viewer extending {@link LecternScreen} so
 * {@code MenuAccess<LecternMenu>} and server-synchronized page/take-book packets operate natively.
 */
public final class RodelLecternScreen extends LecternScreen {
    private static final float DESIGN_SCALE = RodelScreenHost.DESIGN_SCALE;

    private final RodelScreenHost host = new RodelScreenHost();
    private final ContainerListener syncListener = new ContainerListener() {
        @Override
        public void slotChanged(AbstractContainerMenu container, int slotIndex, ItemStack itemStack) {
            refreshFromMenu();
        }

        @Override
        public void dataChanged(AbstractContainerMenu container, int dataId, int value) {
            if (dataId == 0) {
                refreshFromMenu();
            }
        }
    };

    private @Nullable BookViewState state;
    private @Nullable BookViewView view;
    private List<ClickEvent> activeClickEvents = List.of();
    private BookAccess activeAccess = BookViewScreen.EMPTY_ACCESS;
    private boolean listenerRegistered;

    public RodelLecternScreen(LecternMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static RodelLecternScreen fromVanilla(LecternScreen vanilla, Inventory inventory) {
        return new RodelLecternScreen(vanilla.getMenu(), inventory, vanilla.getTitle());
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
        if (!listenerRegistered) {
            getMenu().addSlotListener(syncListener);
            listenerRegistered = true;
        }
        activeAccess = resolveBookAccess();
        int page = Math.max(0, getMenu().getPage());
        int count = Math.max(1, activeAccess.getPageCount());
        RodelBookPageSupport.ConvertedPage converted = RodelBookPageSupport.convertPage(font, activeAccess, page);
        this.activeClickEvents = converted.clickEvents();

        boolean canTake = minecraft != null && minecraft.player != null && minecraft.player.mayBuild();
        BookViewState.Strings strings = new BookViewState.Strings(
            trOrFallback("rodel_ui.book.eyebrow.lectern", "Lectern"),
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
            true,
            canTake,
            page,
            count,
            converted.lines(),
            this::pageBack,
            this::pageForward,
            this::handleSpanClick,
            this::takeBook,
            this::onClose
        );
        this.view = new BookViewView(state);
        float w = Math.max(1f, width / DESIGN_SCALE);
        float h = Math.max(1f, height / DESIGN_SCALE);
        host.attachTree(view.root(), host.resolveTheme(minecraft, preferredThemeMode()), w, h);
    }

    private BookAccess resolveBookAccess() {
        ItemStack stack = getMenu().getBook();
        return Objects.requireNonNullElse(BookAccess.fromItem(stack), BookViewScreen.EMPTY_ACCESS);
    }

    private void refreshFromMenu() {
        this.activeAccess = resolveBookAccess();
        if (state == null || view == null || font == null) {
            return;
        }
        int page = Math.max(0, getMenu().getPage());
        int count = Math.max(1, activeAccess.getPageCount());
        RodelBookPageSupport.ConvertedPage converted = RodelBookPageSupport.convertPage(font, activeAccess, page);
        this.activeClickEvents = converted.clickEvents();
        state.updatePage(page, count, converted.lines());
        view.syncFromState();
    }

    private void takeBook() {
        sendLecternButton(LecternMenu.BUTTON_TAKE_BOOK);
    }

    private void sendLecternButton(int buttonId) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(getMenu().containerId, buttonId);
        }
    }

    @Override
    protected void pageBack() {
        playPageTurn();
        sendLecternButton(LecternMenu.BUTTON_PREV_PAGE);
    }

    @Override
    protected void pageForward() {
        playPageTurn();
        sendLecternButton(LecternMenu.BUTTON_NEXT_PAGE);
    }

    @Override
    protected boolean forcePage(int page) {
        if (page != getMenu().getPage()) {
            sendLecternButton(LecternMenu.BUTTON_PAGE_JUMP_RANGE_START + page);
            return true;
        }
        return false;
    }

    private void handleSpanClick(int actionId) {
        if (actionId >= 0 && actionId < activeClickEvents.size()) {
            handleClickEvent(activeClickEvents.get(actionId));
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Rendered via InGameFocusVeil + InGameOrnamentSlab.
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
            () -> "RodelLecternScreen · page=" + (getMenu().getPage() + 1),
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
        if (listenerRegistered) {
            getMenu().removeSlotListener(syncListener);
            listenerRegistered = false;
        }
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
