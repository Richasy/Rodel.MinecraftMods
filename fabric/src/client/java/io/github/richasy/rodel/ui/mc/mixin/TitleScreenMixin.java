package io.github.richasy.rodel.ui.mc.mixin;

import io.github.richasy.rodel.ui.mc.adapter.TitleScreenAdapter;
import io.github.richasy.rodel.ui.mc.adapter.TitleScreenHost;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen implements TitleScreenHost {
    @Unique
    private TitleScreenAdapter rodelUi$adapter;
    @Unique
    private boolean rodelUi$pendingAttach;
    @Unique
    private List<? extends GuiEventListener> rodelUi$expectedChildren;
    @Unique
    private List<Renderable> rodelUi$expectedRenderables;

    protected TitleScreenMixin(Component title) {
        super(title);
    }

    @Override
    public TitleScreenAdapter rodelUi$adapter() {
        rodelUi$syncAttachment();
        return rodelUi$adapter;
    }

    @Inject(method = "init", at = @At("RETURN"))
    private void rodelUi$onInit(CallbackInfo ci) {
        rodelUi$adapter = null;
        rodelUi$expectedChildren = null;
        rodelUi$expectedRenderables = null;
        // Defer attachment until Fabric AFTER_INIT extensions finish adding buttons (e.g., Mod Menu).
        rodelUi$pendingAttach = getClass().equals(TitleScreen.class) && RodelUiConfig.get().titleScreenEnabled();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void rodelUi$onTick(CallbackInfo ci) {
        rodelUi$syncAttachment();
    }

    @Unique
    private void rodelUi$syncAttachment() {
        if (rodelUi$adapter != null
            && (!children().equals(rodelUi$expectedChildren) || !renderables.equals(rodelUi$expectedRenderables))) {
            rodelUi$adapter = null;
            LoggerFactory.getLogger("RodelUI").info("TitleScreen controls mutated dynamically; restoring vanilla TitleScreen");
        }
        if (!rodelUi$pendingAttach) {
            return;
        }
        rodelUi$pendingAttach = false;
        List<? extends GuiEventListener> currentChildren = List.copyOf(children());
        if (renderables.stream().anyMatch(r -> !currentChildren.contains(r))) {
            LoggerFactory.getLogger("RodelUI").info("Keeping vanilla TitleScreen due to custom third-party renderables");
            return;
        }
        TitleScreenAdapter candidate = TitleScreenAdapter.tryAttach(
            minecraft,
            currentChildren,
            TitleScreen.COPYRIGHT_TEXT,
            width,
            height
        );
        if (candidate == null) {
            LoggerFactory.getLogger("RodelUI").info("Keeping vanilla TitleScreen due to unsupported controls");
            return;
        }
        rodelUi$adapter = candidate;
        rodelUi$expectedChildren = currentChildren;
        rodelUi$expectedRenderables = List.copyOf(renderables);
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void rodelUi$extractRenderState(
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        float partialTick,
        CallbackInfo ci
    ) {
        rodelUi$syncAttachment();
        if (rodelUi$adapter == null) {
            return;
        }
        if (!rodelUi$adapter.isHighContrast() && !rodelUi$adapter.usesStylizedBackdrop()) {
            extractPanorama(graphics, partialTick);
        }
        rodelUi$adapter.render(graphics, width, height, mouseX, mouseY, partialTick);
        ci.cancel();
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void rodelUi$mouseClicked(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        rodelUi$syncAttachment();
        if (rodelUi$adapter != null) {
            cir.setReturnValue(rodelUi$adapter.mouseClicked(event.x(), event.y(), event.button()));
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        rodelUi$syncAttachment();
        if (rodelUi$adapter != null) {
            return rodelUi$adapter.mouseReleased(event.x(), event.y(), event.button());
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        rodelUi$syncAttachment();
        if (rodelUi$adapter != null && rodelUi$adapter.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        rodelUi$syncAttachment();
        if (rodelUi$adapter != null && rodelUi$adapter.keyPressed(event.key(), event.modifiers())) {
            return true;
        }
        return super.keyPressed(event);
    }
}
