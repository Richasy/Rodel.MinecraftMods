package io.github.richasy.rodel.ui.mc.adapter;

import io.github.richasy.rodel.ui.core.layout.UiRoot;
import io.github.richasy.rodel.ui.core.scene.IconId;
import io.github.richasy.rodel.ui.core.scene.TextureHandle;
import io.github.richasy.rodel.ui.core.theme.RodelThemes;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.Box;
import io.github.richasy.rodel.ui.mc.api.RodelScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.realms.RodelRealmsScreenMarker;
import io.github.richasy.rodel.ui.mc.render.StylizedBackdropRenderer;
import io.github.richasy.rodel.ui.mc.render.TextureRegistry;
import io.github.richasy.rodel.ui.mc.render.TitleEffectsRegistrar;
import io.github.richasy.rodel.ui.screens.system.PopupDialogState;
import io.github.richasy.rodel.ui.screens.system.PopupDialogState.ActionButton;
import io.github.richasy.rodel.ui.screens.system.PopupDialogState.ButtonStyle;
import io.github.richasy.rodel.ui.screens.system.PopupDialogState.Tone;
import io.github.richasy.rodel.ui.screens.system.PopupDialogView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PopupScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Architectural frosted modal extending vanilla {@link PopupScreen} directly so all caller
 * {@code Consumer<PopupScreen>} button callbacks receive {@code this} live instance (including
 * {@code PopupScreen::onClose} and {@code RealmsNotification.InfoPopup} return-to-popup flows),
 * while rendering with {@link PopupDialogView} across Dark, Light, and High-Contrast themes.
 */
public final class RodelPopupScreen extends PopupScreen implements FullscreenFrostedScreen {
    private static final int VANILLA_BORDER_WITH_SPACING = 36;
    private static final int BANNER_NATIVE_WIDTH = 130;
    private static final int BANNER_NATIVE_HEIGHT = 64;
    private static final AtomicLong BANNER_KEY_SEQ = new AtomicLong();

    private final RodelScreenHost host = new RodelScreenHost();
    private final @Nullable Screen popupBackground;
    private final @Nullable Screen curtainReference;
    private final @Nullable Identifier popupImage;
    private final List<Component> popupMessages;
    private final List<PopupScreen.ButtonOption> popupButtons;
    private final @Nullable Runnable closeCallback;
    private final int originalPopupWidth;
    private final @Nullable String registeredBannerKey;

    private @Nullable PopupDialogState state;
    private boolean shortcutsRegistered;
    private boolean playedEntrance;
    private boolean invokingButtonAction;

    private RodelPopupScreen(
        @Nullable Screen backgroundScreen,
        @Nullable Screen curtainReference,
        int originalWidth,
        @Nullable Identifier image,
        Component title,
        List<Component> messages,
        List<PopupScreen.ButtonOption> buttons,
        @Nullable Runnable onClose
    ) {
        super(
            backgroundScreen,
            originalWidth,
            image,
            title != null ? title : CommonComponents.EMPTY,
            messages,
            buttons,
            onClose
        );
        this.popupBackground = backgroundScreen;
        this.curtainReference = curtainReference;
        this.popupImage = image;
        this.popupMessages = List.copyOf(messages);
        this.popupButtons = List.copyOf(buttons);
        this.closeCallback = onClose;
        this.originalPopupWidth = originalWidth;
        this.registeredBannerKey = image != null
            ? "rodel_popup_banner_" + BANNER_KEY_SEQ.incrementAndGet()
            : null;
    }

    public static RodelPopupScreen fromVanilla(PopupScreen vanilla, @Nullable Screen currentScreen) {
        List<Component> msgs = vanilla.messages != null ? List.copyOf(vanilla.messages) : List.of();
        List<PopupScreen.ButtonOption> btns = vanilla.buttons != null ? List.copyOf(vanilla.buttons) : List.of();
        int origWidth = Math.max(120, vanilla.contentWidth + VANILLA_BORDER_WITH_SPACING);
        Screen curtainRef = vanilla.backgroundScreen != null ? vanilla.backgroundScreen : currentScreen;
        return new RodelPopupScreen(
            vanilla.backgroundScreen,
            curtainRef,
            origWidth,
            vanilla.image,
            vanilla.getTitle(),
            msgs,
            btns,
            vanilla.onClose
        );
    }

    public UiRoot uiRoot() {
        return host.uiRoot();
    }

    public @Nullable PopupDialogState state() {
        return state;
    }

    private ThemeMode preferredThemeMode() {
        return RodelUiConfig.get().preferredThemeMode();
    }

    private boolean isHighContrast() {
        return RodelScreenHost.isHighContrast(minecraft);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    protected void init() {
        TitleEffectsRegistrar.ensureRegistered();
        host.bindMinecraft(minecraft);
        if (popupImage != null && registeredBannerKey != null) {
            TextureRegistry.register(registeredBannerKey, popupImage);
        }
        if (state == null) {
            state = buildState();
        }
        float w = Math.max(1f, width / RodelScreenHost.DESIGN_SCALE);
        float h = Math.max(1f, height / RodelScreenHost.DESIGN_SCALE);
        Box tree = PopupDialogView.compose(state, w, h);
        host.attachTree(tree, host.resolveTheme(minecraft, preferredThemeMode()), w, h);
        if (!shortcutsRegistered) {
            shortcutsRegistered = true;
            PopupDialogView.registerShortcuts(host.uiRoot(), state);
        }
        if (!playedEntrance) {
            playedEntrance = true;
            PopupDialogView.playEntrance(
                tree,
                host.uiRoot().motion(),
                isHighContrast(),
                RodelBackdropScreen.shouldPreserveBackdropCurtain(curtainReference)
            );
        }
    }

    @Override
    protected void repositionElements() {
        // Handled dynamically inside RodelScreenHost.render(...).
    }

    @Override
    public void onClose() {
        if (!invokingButtonAction) {
            playClickSound();
            RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), popupBackground, "popup-backdrop");
        }
        if (closeCallback != null) {
            closeCallback.run();
        }
        if (minecraft != null) {
            minecraft.gui.setScreen(popupBackground);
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
        // When minecraft.level != null, leave background NO-OP so the live 3D world breathes
        // directly behind LivingBackdropNode's progressive blur and translucent scrim.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        if (state == null) {
            init();
        }
        PopupDialogState current = state;
        host.render(
            minecraft,
            font,
            graphics,
            width,
            height,
            mouseX,
            mouseY,
            preferredThemeMode(),
            () -> "RodelPopupScreen · buttons=" + popupButtons.size(),
            (w, h) -> PopupDialogView.compose(current, w, h)
        );
    }

    @Override
    public void clearFocus() {
        host.clearFocus();
        super.clearFocus();
    }

    @Override
    public void removed() {
        if (registeredBannerKey != null) {
            TextureRegistry.unregister(registeredBannerKey);
        }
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
    public boolean capturesInput() {
        return host.capturesTextInput();
    }

    @Override
    public boolean isInputCaptured() {
        return host.capturesTextInput() || super.isInputCaptured();
    }

    private PopupDialogState buildState() {
        Component titleComponent = getTitle();
        String titleKey = translationKey(titleComponent);
        boolean realmsContext = isRealmsContext(titleKey);
        boolean friendsContext = isFriendsContext(titleKey);
        boolean difficultyLock = "difficulty.lock.title".equals(titleKey);
        boolean hasDestructiveButton = popupButtons.stream().anyMatch(b -> isDestructiveLabel(b.message()));

        Tone tone = classifyTone(titleComponent, titleKey, difficultyLock, hasDestructiveButton);
        IconId icon = classifyIcon(tone, difficultyLock, friendsContext);
        String eyebrow = resolveEyebrow(tone, realmsContext, friendsContext, difficultyLock);

        List<String> messageLines = new ArrayList<>(popupMessages.size());
        for (Component msg : popupMessages) {
            if (msg != null) {
                String text = msg.getString();
                if (!text.isBlank()) {
                    messageLines.add(text);
                }
            }
        }

        List<ActionButton> actions = buildActionButtons(tone);
        TextureHandle bannerHandle = (popupImage != null && registeredBannerKey != null)
            ? new TextureHandle(registeredBannerKey, BANNER_NATIVE_WIDTH, BANNER_NATIVE_HEIGHT)
            : null;

        float baseWidth = popupImage != null ? 500f : 480f;
        float preferredWidth = originalPopupWidth > 260
            ? Math.min(580f, Math.max(baseWidth, originalPopupWidth * 1.6f))
            : baseWidth;

        return new PopupDialogState(
            tone,
            icon,
            eyebrow,
            RodelBackdropScreen.cleanCaption(titleComponent.getString()),
            bannerHandle,
            messageLines,
            actions,
            preferredWidth,
            this::onClose
        );
    }

    private List<ActionButton> buildActionButtons(Tone tone) {
        int count = popupButtons.size();
        List<ActionButton> out = new ArrayList<>(count);
        if (count == 0) {
            return out;
        }
        boolean assignedEmphasized = false;
        ButtonStyle[] styles = new ButtonStyle[count];
        for (int i = 0; i < count; i++) {
            Component label = popupButtons.get(i).message();
            if (count == 1) {
                styles[i] = tone == Tone.CRITICAL ? ButtonStyle.CRITICAL : ButtonStyle.PRIMARY;
                assignedEmphasized = true;
            } else if (isSecondaryDismissLabel(label)) {
                styles[i] = ButtonStyle.SECONDARY;
            } else if (isDestructiveLabel(label) || (tone == Tone.CRITICAL && !assignedEmphasized)) {
                styles[i] = ButtonStyle.CRITICAL;
                assignedEmphasized = true;
            } else if (tone == Tone.WARNING && !assignedEmphasized && hasSecondaryButton()) {
                styles[i] = ButtonStyle.CRITICAL;
                assignedEmphasized = true;
            } else if (!assignedEmphasized) {
                styles[i] = ButtonStyle.PRIMARY;
                assignedEmphasized = true;
            } else {
                styles[i] = ButtonStyle.SECONDARY;
            }
        }
        if (!assignedEmphasized) {
            styles[0] = ButtonStyle.PRIMARY;
        }

        for (int i = 0; i < count; i++) {
            PopupScreen.ButtonOption option = popupButtons.get(i);
            String labelText = option.message() != null
                ? RodelBackdropScreen.cleanCaption(option.message().getString())
                : CommonComponents.GUI_OK.getString();
            Consumer<PopupScreen> action = option.action();
            out.add(new ActionButton(
                Integer.toString(i),
                labelText,
                styles[i],
                () -> invokeButton(action)
            ));
        }
        return out;
    }

    private void invokeButton(@Nullable Consumer<PopupScreen> action) {
        playClickSound();
        RodelBackdropScreen.handoffFullscreenBlurReturn(host.uiRoot(), popupBackground, "popup-backdrop");
        if (action == null) {
            return;
        }
        invokingButtonAction = true;
        try {
            action.accept(this);
        } finally {
            invokingButtonAction = false;
        }
    }

    private boolean hasSecondaryButton() {
        for (PopupScreen.ButtonOption option : popupButtons) {
            if (isSecondaryDismissLabel(option.message())) {
                return true;
            }
        }
        return false;
    }

    private boolean isRealmsContext(@Nullable String titleKey) {
        if (titleKey != null && titleKey.startsWith("mco.")) {
            return true;
        }
        for (Component msg : popupMessages) {
            String key = translationKey(msg);
            if (key != null && key.startsWith("mco.")) {
                return true;
            }
        }
        if (popupBackground instanceof RodelRealmsScreenMarker) {
            return true;
        }
        if (popupBackground != null) {
            String pkg = popupBackground.getClass().getName();
            return pkg.startsWith("com.mojang.realmsclient.");
        }
        return false;
    }

    private boolean isFriendsContext(@Nullable String titleKey) {
        if (titleKey != null && (titleKey.contains("friend") || titleKey.contains("social"))) {
            return true;
        }
        for (Component msg : popupMessages) {
            String key = translationKey(msg);
            if (key != null && key.contains("friend")) {
                return true;
            }
        }
        return popupBackground instanceof RodelFriendsOverlayScreen;
    }

    private static Tone classifyTone(
        Component title,
        @Nullable String titleKey,
        boolean difficultyLock,
        boolean hasDestructiveButton
    ) {
        if (hasDestructiveButton) {
            return Tone.CRITICAL;
        }
        if ("mco.warning".equals(titleKey) || isRedTinted(title)) {
            return Tone.WARNING;
        }
        if (difficultyLock) {
            return Tone.WARNING;
        }
        if ("mco.info".equals(titleKey) || isBlueTinted(title)) {
            return Tone.INFO;
        }
        if (titleKey != null) {
            String lower = titleKey.toLowerCase(Locale.ROOT);
            if (lower.contains("error") || lower.contains("delete") || lower.contains("remove")) {
                return Tone.CRITICAL;
            }
            if (lower.contains("warning") || lower.contains("caution")) {
                return Tone.WARNING;
            }
            if (lower.contains("info") || lower.contains("notice")) {
                return Tone.INFO;
            }
        }
        return Tone.NEUTRAL;
    }

    private static IconId classifyIcon(Tone tone, boolean difficultyLock, boolean friendsContext) {
        if (difficultyLock) {
            return IconId.LOCK;
        }
        if (friendsContext) {
            return IconId.PEOPLE;
        }
        return switch (tone) {
            case CRITICAL -> IconId.ERROR;
            case WARNING -> IconId.WARNING;
            case INFO, NEUTRAL -> IconId.INFO;
        };
    }

    private static String resolveEyebrow(
        Tone tone,
        boolean realmsContext,
        boolean friendsContext,
        boolean difficultyLock
    ) {
        if (realmsContext) {
            return Component.translatable("rodel_ui.realms.eyebrow").getString();
        }
        if (friendsContext) {
            return Component.translatable("rodel_ui.friends.eyebrow").getString();
        }
        if (difficultyLock) {
            return Component.translatable("rodel_ui.popup.eyebrow.world").getString();
        }
        if (tone == Tone.WARNING || tone == Tone.CRITICAL) {
            return Component.translatable("rodel_ui.popup.eyebrow.warning").getString();
        }
        return Component.translatable("rodel_ui.popup.eyebrow").getString();
    }

    private static boolean isSecondaryDismissLabel(@Nullable Component label) {
        String key = translationKey(label);
        if (key == null) {
            return false;
        }
        return "gui.cancel".equals(key)
            || "gui.no".equals(key)
            || "gui.back".equals(key)
            || "gui.done".equals(key);
    }

    private static boolean isDestructiveLabel(@Nullable Component label) {
        String key = translationKey(label);
        if (key == null) {
            return false;
        }
        String lower = key.toLowerCase(Locale.ROOT);
        return "gui.remove".equals(lower)
            || lower.contains("delete")
            || lower.contains("remove")
            || lower.contains("discard")
            || lower.contains("disconnect");
    }

    private static @Nullable String translationKey(@Nullable Component component) {
        if (component != null && component.getContents() instanceof TranslatableContents tc) {
            return tc.getKey();
        }
        return null;
    }

    private static boolean isRedTinted(@Nullable Component component) {
        TextColor color = component != null ? component.getStyle().getColor() : null;
        if (color == null) {
            return false;
        }
        int rgb = color.getValue();
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        return r >= 180 && g <= 90 && b <= 90;
    }

    private static boolean isBlueTinted(@Nullable Component component) {
        TextColor color = component != null ? component.getStyle().getColor() : null;
        if (color == null) {
            return false;
        }
        int rgb = color.getValue();
        int r = (rgb >> 16) & 0xFF;
        int b = rgb & 0xFF;
        return b >= 160 && r <= 160;
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        }
    }
}
