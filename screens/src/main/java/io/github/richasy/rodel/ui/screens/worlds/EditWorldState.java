package io.github.richasy.rodel.ui.screens.worlds;

import io.github.richasy.rodel.ui.core.state.Signal;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Pure-Java presentation state for the World Edit &amp; Maintenance workbench.
 * Decoupled from widgets and layout nodes (enforced by ArchUnit).
 */
public final class EditWorldState {
    public enum StatusTone {
        NONE,
        INFO,
        SUCCESS,
        WARNING,
        CRITICAL
    }

    private final String levelId;
    private final String subtitleLine;
    private final Signal<String> savedWorldName;
    private final Signal<String> draftWorldName;
    private final Signal<Boolean> hasIcon;
    private final Signal<Boolean> busy = new Signal<>(false);
    private final Signal<StatusTone> bannerTone = new Signal<>(StatusTone.NONE);
    private final Signal<String> bannerTitle = new Signal<>("");
    private final Signal<String> bannerMessage = new Signal<>("");
    private final Signal<Boolean> bannerOffersBackupsFolder = new Signal<>(false);
    private final Signal<ThemeMode> themeMode;

    private final @Nullable Runnable onBack;
    private final @Nullable Consumer<String> onSaveName;
    private final @Nullable Runnable onResetIcon;
    private final @Nullable Runnable onBackup;
    private final @Nullable Runnable onOpenWorldFolder;
    private final @Nullable Runnable onOpenBackupsFolder;
    private final @Nullable BiConsumer<Boolean, Boolean> onOptimize;
    private final EditWorldStrings strings;

    private @Nullable Runnable viewSyncCallback;

    public EditWorldState(
        String levelId,
        String initialWorldName,
        @Nullable String subtitleLine,
        boolean initialHasIcon,
        ThemeMode initialTheme,
        @Nullable Runnable onBack,
        @Nullable Consumer<String> onSaveName,
        @Nullable Runnable onResetIcon,
        @Nullable Runnable onBackup,
        @Nullable Runnable onOpenWorldFolder,
        @Nullable Runnable onOpenBackupsFolder,
        @Nullable BiConsumer<Boolean, Boolean> onOptimize,
        EditWorldStrings strings
    ) {
        this.levelId = levelId != null ? levelId : "";
        String safeName = initialWorldName != null ? initialWorldName : "";
        this.subtitleLine = subtitleLine != null ? subtitleLine : "";
        this.savedWorldName = new Signal<>(safeName);
        this.draftWorldName = new Signal<>(safeName);
        this.hasIcon = new Signal<>(initialHasIcon);
        this.themeMode = new Signal<>(initialTheme != null ? initialTheme : ThemeMode.DARK);
        this.onBack = onBack;
        this.onSaveName = onSaveName;
        this.onResetIcon = onResetIcon;
        this.onBackup = onBackup;
        this.onOpenWorldFolder = onOpenWorldFolder;
        this.onOpenBackupsFolder = onOpenBackupsFolder;
        this.onOptimize = onOptimize;
        this.strings = Objects.requireNonNull(strings, "strings");
    }

    public String levelId() {
        return levelId;
    }

    public String subtitleLine() {
        return subtitleLine;
    }

    public Signal<String> savedWorldName() {
        return savedWorldName;
    }

    public Signal<String> draftWorldName() {
        return draftWorldName;
    }

    public Signal<Boolean> hasIcon() {
        return hasIcon;
    }

    public Signal<Boolean> busy() {
        return busy;
    }

    public Signal<StatusTone> bannerTone() {
        return bannerTone;
    }

    public Signal<String> bannerTitle() {
        return bannerTitle;
    }

    public Signal<String> bannerMessage() {
        return bannerMessage;
    }

    public Signal<Boolean> bannerOffersBackupsFolder() {
        return bannerOffersBackupsFolder;
    }

    public Signal<ThemeMode> themeMode() {
        return themeMode;
    }

    public EditWorldStrings strings() {
        return strings;
    }

    public boolean hasUnsavedNameChange() {
        return !draftWorldName.get().trim().equals(savedWorldName.get().trim());
    }

    public boolean isDraftNameValid() {
        return !draftWorldName.get().trim().isEmpty();
    }

    public boolean canSaveName() {
        return !busy.get() && isDraftNameValid() && hasUnsavedNameChange();
    }

    public void setDraftWorldName(String name) {
        draftWorldName.set(name != null ? name : "");
        syncView();
    }

    public void markNameSaved(String persistedName) {
        String clean = persistedName != null ? persistedName.trim() : "";
        savedWorldName.set(clean);
        draftWorldName.set(clean);
        setBanner(StatusTone.SUCCESS, strings.statusSavedName(), clean, false);
    }

    public void markIconReset() {
        hasIcon.set(false);
        setBanner(StatusTone.SUCCESS, strings.statusIconReset(), strings.resetIconMissingDescription(), false);
    }

    public void setBusy(boolean value) {
        busy.set(value);
        syncView();
    }

    public void setBanner(StatusTone tone, String title, @Nullable String message, boolean offerBackupsFolder) {
        bannerTone.set(tone != null ? tone : StatusTone.NONE);
        bannerTitle.set(title != null ? title : "");
        bannerMessage.set(message != null ? message : "");
        bannerOffersBackupsFolder.set(offerBackupsFolder);
        syncView();
    }

    public void clearBanner() {
        setBanner(StatusTone.NONE, "", "", false);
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

    public void invokeBack() {
        if (!busy.get() && onBack != null) {
            onBack.run();
        }
    }

    public void invokeSaveName() {
        if (!canSaveName()) {
            return;
        }
        String trimmed = draftWorldName.get().trim();
        if (onSaveName != null) {
            onSaveName.accept(trimmed);
        }
    }

    public void invokeSaveAndBack() {
        if (busy.get()) {
            return;
        }
        if (hasUnsavedNameChange() && isDraftNameValid() && onSaveName != null) {
            onSaveName.accept(draftWorldName.get().trim());
        }
        if (onBack != null) {
            onBack.run();
        }
    }

    public void invokeResetIcon() {
        if (!busy.get() && hasIcon.get() && onResetIcon != null) {
            onResetIcon.run();
        }
    }

    public void invokeBackup() {
        if (!busy.get() && onBackup != null) {
            onBackup.run();
        }
    }

    public void invokeOpenWorldFolder() {
        if (onOpenWorldFolder != null) {
            onOpenWorldFolder.run();
        }
    }

    public void invokeOpenBackupsFolder() {
        if (onOpenBackupsFolder != null) {
            onOpenBackupsFolder.run();
        }
    }

    /**
     * Triggers world optimization with optional pre-backup and cache erasure flags.
     */
    public void invokeOptimize(boolean makeBackup, boolean eraseCache) {
        if (!busy.get() && onOptimize != null) {
            onOptimize.accept(makeBackup, eraseCache);
        }
    }
}
