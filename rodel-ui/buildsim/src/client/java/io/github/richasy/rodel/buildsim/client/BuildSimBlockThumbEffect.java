package io.github.richasy.rodel.buildsim.client;

import io.github.richasy.rodel.buildsim.core.ui.BlockThumbPayload;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.mc.render.CustomEffectRegistry;
import io.github.richasy.rodel.ui.mc.render.SurfaceSdfRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Registers RenderPearl-native Minecraft 3D block &amp; item thumbnail rendering for
 * {@link BlockThumbPayload#EFFECT_ID} across the Block Picker, Hotbar Palette, and Material rows.
 *
 * <p>Supports every vanilla and modded block: prefers the block's native 3D {@link ItemStack}
 * representation (or fluid bucket / clone stack), falls back to the block model's real atlas
 * sprite for itemless technical blocks, and culls off-screen scrolled items via scissor bounds.
 */
public final class BuildSimBlockThumbEffect {
    private static final AtomicBoolean REGISTERED = new AtomicBoolean();
    private static final Map<String, ItemStack> STACK_CACHE = new ConcurrentHashMap<>();

    private BuildSimBlockThumbEffect() {}

    public static void ensureRegistered() {
        if (!REGISTERED.compareAndSet(false, true)) {
            return;
        }
        CustomEffectRegistry.register(BlockThumbPayload.NEXT_STRATUM_EFFECT_ID, (graphics, bounds, opacity, payload) -> {
            if (graphics != null) {
                graphics.nextStratum();
            }
        });
        CustomEffectRegistry.register(BlockThumbPayload.EFFECT_ID, BuildSimBlockThumbEffect::renderThumb);
    }

    public static void clearCache() {
        STACK_CACHE.clear();
    }

    private static void renderThumb(
        GuiGraphicsExtractor graphics,
        Rect bounds,
        float opacity,
        Object payloadObj
    ) {
        if (graphics == null || bounds == null || bounds.isEmpty() || opacity <= 0.002f) {
            return;
        }
        if (!(payloadObj instanceof BlockThumbPayload payload) || payload.blockId().isBlank()) {
            return;
        }
        ScreenRectangle scissor = graphics.scissorStack.peek();
        if (scissor != null) {
            ScreenRectangle screenBounds = SurfaceSdfRenderState.computeScreenBounds(
                graphics.pose(),
                bounds.x(),
                bounds.y(),
                bounds.right(),
                bounds.bottom()
            );
            if (screenBounds.right() <= scissor.left()
                || screenBounds.left() >= scissor.right()
                || screenBounds.bottom() <= scissor.top()
                || screenBounds.top() >= scissor.bottom()) {
                return;
            }
        }

        float size = Math.max(8f, Math.min(bounds.width(), bounds.height()));
        float scale = size / 16f;
        float cx = bounds.x() + (bounds.width() - size) * 0.5f;
        float cy = bounds.y() + (bounds.height() - size) * 0.5f;

        ItemStack stack = resolveDisplayStack(payload.blockId());
        if (!stack.isEmpty()) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(cx, cy);
            graphics.pose().scale(scale, scale);
            graphics.fakeItem(stack, 0, 0);
            graphics.pose().popMatrix();
            return;
        }

        TextureAtlasSprite sprite = resolveBlockSprite(payload.blockId());
        if (sprite != null) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(cx, cy);
            graphics.pose().scale(scale, scale);
            graphics.blitSprite(GuiPipeline.TEXTURED, sprite, 0, 0, 16, 16);
            graphics.pose().popMatrix();
            return;
        }

        graphics.pose().pushMatrix();
        graphics.pose().translate(cx, cy);
        graphics.pose().scale(scale, scale);
        graphics.fill(1, 1, 15, 15, 0xFF000000 | (payload.fallbackSwatchArgb() & 0xFFFFFF));
        graphics.pose().popMatrix();
    }

    private static ItemStack resolveDisplayStack(String blockId) {
        ItemStack cached = STACK_CACHE.get(blockId);
        if (cached != null) {
            return cached;
        }
        ItemStack resolved = ItemStack.EMPTY;
        Identifier loc = Identifier.tryParse(blockId);
        if (loc != null) {
            Block block = BuiltInRegistries.BLOCK.getOptional(loc).orElse(null);
            if (block != null) {
                Item item = block.asItem();
                if (item != Items.AIR) {
                    resolved = safeStack(item);
                }
                if (resolved.isEmpty()) {
                    BlockState def = block.defaultBlockState();
                    FluidState fluid = def.getFluidState();
                    if (!fluid.isEmpty()) {
                        Item bucket = BuiltInRegistries.ITEM.getValue(fluid.getType().getBucket());
                        if (bucket != null && bucket != Items.AIR) {
                            resolved = safeStack(bucket);
                        }
                    }
                    if (resolved.isEmpty()) {
                        Minecraft mc = Minecraft.getInstance();
                        if (mc != null && mc.level != null) {
                            try {
                                ItemStack cloned = def.getCloneItemStack(mc.level, BlockPos.ZERO, false);
                                if (cloned != null && !cloned.isEmpty()) {
                                    resolved = cloned;
                                }
                            } catch (RuntimeException ignored) {
                                // Some technical or modded blocks require live BlockEntity context for clone pick.
                            }
                        }
                    }
                }
            }
            if (resolved.isEmpty()) {
                Item directItem = BuiltInRegistries.ITEM.getOptional(loc).orElse(null);
                if (directItem != null && directItem != Items.AIR) {
                    resolved = safeStack(directItem);
                }
            }
        }
        STACK_CACHE.put(blockId, resolved);
        return resolved;
    }

    private static ItemStack safeStack(Item item) {
        try {
            return new ItemStack(item);
        } catch (RuntimeException ignored) {
            return ItemStack.EMPTY;
        }
    }

    private static @Nullable TextureAtlasSprite resolveBlockSprite(String blockId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getModelManager() == null) {
            return null;
        }
        Identifier loc = Identifier.tryParse(blockId);
        if (loc == null) {
            return null;
        }
        Block block = BuiltInRegistries.BLOCK.getOptional(loc).orElse(null);
        if (block == null) {
            return null;
        }
        try {
            var modelSet = mc.getModelManager().getBlockStateModelSet();
            var model = modelSet.get(block.defaultBlockState());
            if (model == null || model == modelSet.missingModel()) {
                return null;
            }
            var mat = model.particleMaterial();
            return mat != null ? mat.sprite() : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
