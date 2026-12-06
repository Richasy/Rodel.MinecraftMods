package io.github.richasy.rodel.ui.mc.mixin;

import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Pure read-only field accessors for Minecraft 26.3's {@link Hud} so Rodel's HUD controller can
 * project live health blink, held-item tooltip, action bar, and title/subtitle timings cleanly
 * without modifying any vanilla HUD rendering bytecode.
 */
@Mixin(Hud.class)
public interface HudAccessor {
    @Accessor("overlayMessageString")
    Component rodel$overlayMessageString();

    @Accessor("overlayMessageTime")
    int rodel$overlayMessageTime();

    @Accessor("toolHighlightTimer")
    int rodel$toolHighlightTimer();

    @Accessor("lastToolHighlight")
    ItemStack rodel$lastToolHighlight();

    @Accessor("title")
    Component rodel$title();

    @Accessor("subtitle")
    Component rodel$subtitle();

    @Accessor("titleTime")
    int rodel$titleTime();

    @Accessor("titleFadeInTime")
    int rodel$titleFadeInTime();

    @Accessor("titleStayTime")
    int rodel$titleStayTime();

    @Accessor("titleFadeOutTime")
    int rodel$titleFadeOutTime();

    @Accessor("lastHealth")
    int rodel$lastHealth();

    @Accessor("displayHealth")
    int rodel$displayHealth();

    @Accessor("healthBlinkTime")
    long rodel$healthBlinkTime();
}
