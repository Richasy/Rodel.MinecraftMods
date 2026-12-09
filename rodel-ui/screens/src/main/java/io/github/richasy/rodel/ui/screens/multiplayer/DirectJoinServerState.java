package io.github.richasy.rodel.ui.screens.multiplayer;

import io.github.richasy.rodel.ui.core.state.Signal;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Pure-Java presentation model for standalone {@code DirectJoinServerScreen} routes.
 */
public final class DirectJoinServerState {
    private final String eyebrow;
    private final String title;
    private final String subtitle;
    private final String addressLabel;
    private final String addressPlaceholder;
    private final String invalidAddressMessage;
    private final String joinLabel;
    private final String cancelLabel;
    private final Signal<String> address;
    private final Signal<Boolean> validAddress;
    private final Predicate<String> addressValidator;
    private final Consumer<String> onJoin;
    private final Runnable onCancel;
    private final Runnable onEscape;

    private @Nullable Runnable viewSyncCallback;

    public DirectJoinServerState(
        String eyebrow,
        String title,
        String subtitle,
        String addressLabel,
        String addressPlaceholder,
        String invalidAddressMessage,
        String joinLabel,
        String cancelLabel,
        String initialAddress,
        Predicate<String> addressValidator,
        Consumer<String> onJoin,
        Runnable onCancel,
        Runnable onEscape
    ) {
        this.eyebrow = eyebrow != null ? eyebrow : "";
        this.title = title != null ? title : "";
        this.subtitle = subtitle != null ? subtitle : "";
        this.addressLabel = addressLabel != null ? addressLabel : "";
        this.addressPlaceholder = addressPlaceholder != null ? addressPlaceholder : "";
        this.invalidAddressMessage = invalidAddressMessage != null ? invalidAddressMessage : "";
        this.joinLabel = joinLabel != null ? joinLabel : "";
        this.cancelLabel = cancelLabel != null ? cancelLabel : "";
        this.addressValidator = Objects.requireNonNull(addressValidator, "addressValidator");
        this.onJoin = onJoin != null ? onJoin : s -> {};
        this.onCancel = onCancel != null ? onCancel : () -> {};
        this.onEscape = onEscape != null ? onEscape : this.onCancel;

        String init = initialAddress != null ? initialAddress : "";
        this.address = new Signal<>(init);
        this.validAddress = new Signal<>(validate(init));
    }

    public String eyebrow() {
        return eyebrow;
    }

    public String title() {
        return title;
    }

    public String subtitle() {
        return subtitle;
    }

    public String addressLabel() {
        return addressLabel;
    }

    public String addressPlaceholder() {
        return addressPlaceholder;
    }

    public String invalidAddressMessage() {
        return invalidAddressMessage;
    }

    public String joinLabel() {
        return joinLabel;
    }

    public String cancelLabel() {
        return cancelLabel;
    }

    public Signal<String> address() {
        return address;
    }

    public Signal<Boolean> validAddress() {
        return validAddress;
    }

    public void updateAddress(String next) {
        String value = next != null ? next : "";
        address.set(value);
        validAddress.set(validate(value));
        syncView();
    }

    public void submit() {
        String cur = address.get().trim();
        if (!validate(cur)) {
            validAddress.set(false);
            syncView();
            return;
        }
        onJoin.accept(cur);
    }

    public void cancel() {
        onCancel.run();
    }

    public void escape() {
        onEscape.run();
    }

    public void setViewSyncCallback(@Nullable Runnable callback) {
        this.viewSyncCallback = callback;
    }

    public void syncView() {
        Runnable cb = viewSyncCallback;
        if (cb != null) {
            cb.run();
        }
    }

    private boolean validate(String raw) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        return addressValidator.test(raw.trim());
    }
}
