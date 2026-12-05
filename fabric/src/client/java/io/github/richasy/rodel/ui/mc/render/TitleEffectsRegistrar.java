package io.github.richasy.rodel.ui.mc.render;

import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ColorUtil;
import io.github.richasy.rodel.ui.mc.render.diorama.LoadingDioramaRenderer;
import io.github.richasy.rodel.ui.mc.render.diorama.WorldDioramaBlitState;
import io.github.richasy.rodel.ui.mc.render.diorama.WorldDioramaRenderer;
import io.github.richasy.rodel.ui.mc.render.title3d.PosterTitle3DRenderer;
import io.github.richasy.rodel.ui.mc.render.title3d.PosterTitleBlitState;
import io.github.richasy.rodel.ui.screens.common.ItemIconNode;
import io.github.richasy.rodel.ui.screens.reporting.PlayerSkinPreviewNode;
import io.github.richasy.rodel.ui.screens.system.LoadingDioramaNode;
import io.github.richasy.rodel.ui.screens.system.WinCreditsView;
import io.github.richasy.rodel.ui.screens.title.ProgressiveAtmosphereNode;
import io.github.richasy.rodel.ui.screens.title.TitlePosterNode;
import io.github.richasy.rodel.ui.screens.worlds.WorldDioramaNode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Registers title-screen-specific custom GPU effects (3D carved-stone poster title and
 * 4-level progressive variable-radius atmosphere) into {@link CustomEffectRegistry}.
 */
public final class TitleEffectsRegistrar {
    private static volatile boolean registered;
    private static final Map<String, ItemStack> ITEM_STACK_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Supplier<PlayerSkin>> SKIN_PREVIEW_SUPPLIERS = new ConcurrentHashMap<>();
    private static volatile Model.Simple cachedWidePlayerModel;
    private static volatile Model.Simple cachedSlimPlayerModel;

    private TitleEffectsRegistrar() {}

    public static void registerSkinPreview(String key, Supplier<PlayerSkin> supplier) {
        if (key != null && !key.isBlank() && supplier != null) {
            SKIN_PREVIEW_SUPPLIERS.put(key, supplier);
        }
    }

    public static void unregisterSkinPreview(String key) {
        if (key != null) {
            SKIN_PREVIEW_SUPPLIERS.remove(key);
        }
    }

    public static void ensureRegistered() {
        if (registered) {
            return;
        }
        registered = true;

        CustomEffectRegistry.register(TitlePosterNode.EFFECT_ID, (graphics, bounds, opacity, payload) -> {
            if (bounds.isEmpty() || !(payload instanceof TitlePosterNode.Payload pt)) {
                return;
            }
            PosterTitle3DRenderer renderer = PosterTitle3DRenderer.get();
            renderer.requestFrame(
                pt.parallaxX(),
                pt.parallaxY(),
                pt.timeSeconds(),
                pt.entranceProgress(),
                pt.lightTheme(),
                pt.highContrast()
            );
            var view = renderer.renderedView();
            if (view == null) {
                return;
            }
            ScreenRectangle scissor = graphics.scissorStack.peek();
            int tint = opacity >= 0.999f ? 0xFFFFFFFF : ColorUtil.withAlpha(0xFFFFFFFF, opacity);
            PosterTitleBlitState state = PosterTitleBlitState.create(graphics.pose(), bounds, tint, view, scissor);
            if (state != null) {
                graphics.guiRenderState.addGuiElement(state);
            }
        });

        CustomEffectRegistry.register(WorldDioramaNode.EFFECT_ID, (graphics, bounds, opacity, payload) -> {
            if (bounds.isEmpty() || !(payload instanceof WorldDioramaNode.Payload dp)) {
                return;
            }
            ScreenRectangle scissor = graphics.scissorStack.peek();
            if (!dp.interactive() && scissor != null) {
                // Cull far off-screen scrolled grid cards before requesting GPU bakes so accounts
                // with > MAX_BAKED_CARDS (48) saves never thrash the bounded LRU texture cache.
                ScreenRectangle screenBounds = SurfaceSdfRenderState.computeScreenBounds(
                    graphics.pose(),
                    bounds.x(),
                    bounds.y(),
                    bounds.right(),
                    bounds.bottom()
                );
                int prewarmMargin = 160;
                if (screenBounds.right() < scissor.left() - prewarmMargin
                    || screenBounds.left() > scissor.right() + prewarmMargin
                    || screenBounds.bottom() < scissor.top() - prewarmMargin
                    || screenBounds.top() > scissor.bottom() + prewarmMargin) {
                    return;
                }
            }
            WorldDioramaRenderer renderer = WorldDioramaRenderer.get();
            var view = dp.interactive()
                ? renderer.requestHeroFrame(
                    dp.levelId(),
                    dp.gameModeId(),
                    dp.hardcore(),
                    dp.parallaxX(),
                    dp.parallaxY(),
                    dp.hoverProgress(),
                    dp.timeSeconds(),
                    dp.lightTheme(),
                    dp.highContrast()
                )
                : renderer.requestCardTexture(
                    dp.levelId(),
                    dp.gameModeId(),
                    dp.hardcore(),
                    dp.lightTheme(),
                    dp.highContrast()
                );
            if (view == null) {
                return;
            }
            // Preserve exact 1:1 square aspect ratio centered in bounds so the 3D figurine never distorts.
            float sq = Math.min(bounds.width(), bounds.height());
            Rect squareBounds = new Rect(
                bounds.x() + (bounds.width() - sq) * 0.5f,
                bounds.y() + (bounds.height() - sq) * 0.5f,
                sq,
                sq
            );
            int tint = opacity >= 0.999f ? 0xFFFFFFFF : ColorUtil.withAlpha(0xFFFFFFFF, opacity);
            WorldDioramaBlitState state = WorldDioramaBlitState.create(graphics.pose(), squareBounds, tint, view, scissor);
            if (state != null) {
                graphics.guiRenderState.addGuiElement(state);
            }
        });

        CustomEffectRegistry.register(LoadingDioramaNode.EFFECT_ID, (graphics, bounds, opacity, payload) -> {
            if (bounds.isEmpty() || !(payload instanceof LoadingDioramaNode.Payload lp)) {
                return;
            }
            LoadingDioramaRenderer renderer = LoadingDioramaRenderer.get();
            var view = renderer.requestFrame(
                lp.style(),
                lp.buildProgress(),
                lp.indeterminate(),
                lp.timeSeconds(),
                lp.lightTheme(),
                lp.highContrast(),
                lp.chunkGrid()
            );
            if (view == null) {
                return;
            }
            float sq = Math.min(bounds.width(), bounds.height());
            Rect squareBounds = new Rect(
                bounds.x() + (bounds.width() - sq) * 0.5f,
                bounds.y() + (bounds.height() - sq) * 0.5f,
                sq,
                sq
            );
            ScreenRectangle scissor = graphics.scissorStack.peek();
            int tint = opacity >= 0.999f ? 0xFFFFFFFF : ColorUtil.withAlpha(0xFFFFFFFF, opacity);
            WorldDioramaBlitState state = WorldDioramaBlitState.create(graphics.pose(), squareBounds, tint, view, scissor);
            if (state != null) {
                graphics.guiRenderState.addGuiElement(state);
            }
        });

        CustomEffectRegistry.register(ItemIconNode.EFFECT_ID, (graphics, bounds, opacity, payload) -> {
            if (bounds.isEmpty() || !(payload instanceof ItemIconNode.Payload ip) || ip.itemId().isBlank()) {
                return;
            }
            ItemStack stack = ITEM_STACK_CACHE.get(ip.itemId());
            if (stack == null) {
                Identifier loc = Identifier.tryParse(ip.itemId());
                if (loc == null) {
                    return;
                }
                Item item = BuiltInRegistries.ITEM.getOptional(loc).orElse(null);
                if (item == null) {
                    return;
                }
                try {
                    stack = new ItemStack(item);
                } catch (RuntimeException ignored) {
                    // Item components are not bound on the cold TitleScreen before a world/registry loads.
                    return;
                }
                ITEM_STACK_CACHE.put(ip.itemId(), stack);
            }
            if (stack.isEmpty()) {
                return;
            }
            float size = Math.max(8f, Math.min(bounds.width(), bounds.height()));
            float scale = size / 16f;
            float cx = bounds.x() + (bounds.width() - size) * 0.5f;
            float cy = bounds.y() + (bounds.height() - size) * 0.5f;
            graphics.pose().pushMatrix();
            graphics.pose().translate(cx, cy);
            graphics.pose().scale(scale, scale);
            graphics.fakeItem(stack, 0, 0);
            graphics.pose().popMatrix();
        });

        CustomEffectRegistry.register(ProgressiveAtmosphereNode.EFFECT_ID, (graphics, bounds, opacity, payload) -> {
            if (bounds.isEmpty() || !(payload instanceof ProgressiveAtmosphereNode.Payload at)) {
                return;
            }
            if (RodelPipelines.progressiveBlurAvailable()) {
                AcrylicBlurEngine.requestProgressiveVeil(
                    at.styleMode(),
                    at.curtainProgress(),
                    at.lightTheme(),
                    at.timeSeconds(),
                    at.baseTintArgb()
                );
                var veilView = AcrylicBlurEngine.progressiveVeilView();
                if (veilView != null) {
                    ProgressiveVeilRenderState veil = ProgressiveVeilRenderState.create(
                        graphics.pose(),
                        bounds,
                        veilView,
                        graphics.scissorStack.peek()
                    );
                    if (veil != null) {
                        graphics.guiRenderState.addGuiElement(veil);
                        return;
                    }
                }
            }
            AtmosphereRenderState fallback = AtmosphereRenderState.create(
                graphics.pose(),
                bounds,
                at,
                graphics.scissorStack.peek()
            );
            if (fallback != null) {
                graphics.guiRenderState.addGuiElement(fallback);
            }
        });

        CustomEffectRegistry.register(WinCreditsView.END_COSMOS_EFFECT_ID, (graphics, bounds, opacity, payload) -> {
            if (bounds.isEmpty() || !(payload instanceof WinCreditsView.EndCosmosPayload cp)) {
                return;
            }
            EndCosmosRenderState state = EndCosmosRenderState.create(
                graphics.pose(),
                bounds,
                cp,
                opacity,
                graphics.scissorStack.peek()
            );
            if (state != null) {
                graphics.guiRenderState.addGuiElement(state);
            }
        });

        CustomEffectRegistry.register(PlayerSkinPreviewNode.EFFECT_ID, (graphics, bounds, opacity, payload) -> {
            if (bounds.isEmpty() || !(payload instanceof PlayerSkinPreviewNode.Payload sp) || sp.skinKey() == null) {
                return;
            }
            Supplier<PlayerSkin> supplier = SKIN_PREVIEW_SUPPLIERS.get(sp.skinKey());
            if (supplier == null) {
                return;
            }
            PlayerSkin skin = supplier.get();
            if (skin == null || skin.body() == null) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.getEntityModels() == null) {
                return;
            }
            try {
                if (cachedWidePlayerModel == null || cachedSlimPlayerModel == null) {
                    EntityModelSet models = mc.getEntityModels();
                    cachedWidePlayerModel = new Model.Simple(
                        models.bakeLayer(ModelLayers.PLAYER),
                        RenderTypes::entityTranslucent
                    );
                    cachedSlimPlayerModel = new Model.Simple(
                        models.bakeLayer(ModelLayers.PLAYER_SLIM),
                        RenderTypes::entityTranslucent
                    );
                }
                Model.Simple model = skin.model() == PlayerModelType.SLIM
                    ? cachedSlimPlayerModel
                    : cachedWidePlayerModel;
                ScreenRectangle rect = SurfaceSdfRenderState.computeScreenBounds(
                    graphics.pose(),
                    bounds.x(),
                    bounds.y(),
                    bounds.right(),
                    bounds.bottom()
                );
                int widthPx = rect.right() - rect.left();
                int heightPx = rect.bottom() - rect.top();
                if (widthPx <= 4 || heightPx <= 4) {
                    return;
                }
                float scale = 0.97f * heightPx / 2.125f;
                graphics.skin(
                    model,
                    skin.body().texturePath(),
                    scale,
                    sp.rotationX(),
                    sp.rotationY(),
                    -1.0625f,
                    rect.left(),
                    rect.top(),
                    rect.right(),
                    rect.bottom()
                );
            } catch (RuntimeException ignored) {
                // Gracefully skip if entity model layers are not yet initialized during startup.
            }
        });
    }
}
