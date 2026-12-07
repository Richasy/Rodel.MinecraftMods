package io.github.richasy.hearthharvest.client.hud;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.api.fishing.BlindBoxRarity;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.client.mixin.BossHealthOverlayAccessor;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import io.github.richasy.hearthharvest.content.fishing.FishingNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Non-blocking Minecraft 26.3 crosshair reeling tension HUD and celebratory top-center
 * blind-box / trophy reveal banner.
 */
public final class FishingReelHudOverlay {
    private static final Identifier HUD_TEXTURE = HearthHarvestApi.id("textures/gui/fishing_reel_hud.png");
    private static final int HUD_TEX_SIZE = 128;
    private static final int REVEAL_DURATION_TICKS = 90;

    private static boolean registered;
    private static @Nullable FishingNetworking.ReelStatePayload activeReel;
    private static boolean lastPulling;
    private static int syncTickCounter;

    private static @Nullable FishingNetworking.RevealToastPayload activeToast;
    private static ItemStack toastIcon = ItemStack.EMPTY;
    private static int revealToastTicks;

    private FishingReelHudOverlay() {}

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;

        ClientPlayNetworking.registerGlobalReceiver(FishingNetworking.ReelStatePayload.TYPE, (payload, context) ->
            context.client().execute(() -> {
                if (payload.active()) {
                    activeReel = payload;
                } else {
                    activeReel = null;
                    lastPulling = false;
                    syncTickCounter = 0;
                }
            })
        );

        ClientPlayNetworking.registerGlobalReceiver(FishingNetworking.RevealToastPayload.TYPE, (payload, context) ->
            context.client().execute(() -> {
                activeToast = payload;
                toastIcon = FishingItemHelper.itemStack(payload.subjectItemId(), 1);
                revealToastTicks = REVEAL_DURATION_TICKS;
            })
        );

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            activeReel = null;
            activeToast = null;
            toastIcon = ItemStack.EMPTY;
            revealToastTicks = 0;
            lastPulling = false;
            syncTickCounter = 0;
            if (FabricLoader.getInstance().isModLoaded("rodel_ui_runtime")) {
                io.github.richasy.hearthharvest.client.rodelui.RodelHearthBridge.onDisconnect();
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(FishingReelHudOverlay::onClientTick);

        HudElementRegistry.attachElementAfter(
            VanillaHudElements.OVERLAY_MESSAGE,
            HearthHarvestApi.id("fishing_reel_hud"),
            FishingReelHudOverlay::renderHud
        );
    }

    /** Returns true when a top-center catch/blind-box reveal banner is currently visible. */
    public static boolean isRevealBannerVisible() {
        return activeToast != null && revealToastTicks > 0;
    }

    /** Returns vertical clearance in GUI pixels occupied by active vanilla Boss Bars. */
    public static int vanillaBossBarOffsetGuiPx(Minecraft mc, int screenHeight) {
        if (mc == null || mc.gui == null || mc.gui.hud == null || mc.gui.hud.getBossOverlay() == null) {
            return 0;
        }
        var events = ((BossHealthOverlayAccessor) mc.gui.hud.getBossOverlay()).hearthharvest$events();
        if (events == null || events.isEmpty()) {
            return 0;
        }
        return Math.min(screenHeight / 3, 12 + events.size() * 19);
    }

    private static void onClientTick(Minecraft mc) {
        if (revealToastTicks > 0) {
            revealToastTicks--;
            if (revealToastTicks == 0) {
                activeToast = null;
                toastIcon = ItemStack.EMPTY;
            }
        }

        if (activeReel != null && activeReel.active() && mc.player != null) {
            boolean pulling = mc.options.keyUse.isDown();
            syncTickCounter++;
            if (pulling != lastPulling || syncTickCounter >= 4) {
                lastPulling = pulling;
                syncTickCounter = 0;
                if (ClientPlayNetworking.canSend(FishingNetworking.ReelInputPayload.TYPE)) {
                    ClientPlayNetworking.send(new FishingNetworking.ReelInputPayload(pulling));
                }
            }
        } else {
            lastPulling = false;
            syncTickCounter = 0;
        }
    }

    private static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(true);

        if (FabricLoader.getInstance().isModLoaded("rodel_ui_runtime")) {
            io.github.richasy.hearthharvest.client.rodelui.RodelHearthBridge.renderFishingHud(
                graphics,
                mc,
                activeReel,
                activeToast,
                toastIcon,
                revealToastTicks,
                REVEAL_DURATION_TICKS,
                partialTick
            );
            return;
        }

        if (activeReel != null && activeReel.active()) {
            renderCrosshairTensionGauge(graphics, mc, width / 2, height / 2, activeReel, partialTick);
        }
        if (activeToast != null && revealToastTicks > 0) {
            renderRevealBanner(graphics, mc, width, height, activeToast, partialTick);
        }
    }

    private static void renderCrosshairTensionGauge(
        GuiGraphicsExtractor graphics,
        Minecraft mc,
        int cx,
        int cy,
        FishingNetworking.ReelStatePayload reel,
        float partialTick
    ) {
        float time = (mc.player != null ? mc.player.tickCount : 0) + partialTick;
        if (reel.relaxedMode()) {
            Component cue = Component.translatable("hearthharvest.hud.reel_now");
            int textW = mc.font.width(cue);
            int bx = cx + 18;
            int by = cy - 9;
            int cardW = textW + 22;
            int cardH = 18;
            float pulse = 0.5F + 0.5F * Mth.sin(time * 0.45F);
            int border = lerpRgb(0xB87333, 0xF5D26B, pulse) | 0xFF000000;
            graphics.fill(bx, by, bx + cardW, by + cardH, 0xEA2B1B10);
            graphics.outline(bx, by, cardW, cardH, border);
            graphics.outline(bx + 1, by + 1, cardW - 2, cardH - 2, 0x55E8C27A);
            graphics.blit(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, bx + 4, by + 4, 36.0F, 56.0F, 10, 10, HUD_TEX_SIZE, HUD_TEX_SIZE);
            graphics.text(mc.font, cue, bx + 17, by + 5, 0xFFFFEB99, true);
            return;
        }

        // Unified 30x96 handcrafted Bamboo-Copper gauge right of crosshair
        int frameX = cx + 18;
        int frameY = cy - 48;
        graphics.blit(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, frameX, frameY, 0.0F, 0.0F, 30, 96, HUD_TEX_SIZE, HUD_TEX_SIZE);

        int wellX = frameX + 3;
        int wellY = frameY + 8;
        int wellH = 80;

        float fishNorm = Mth.clamp(reel.fishPos(), 0.0F, 1.0F);
        float barNorm = Mth.clamp(reel.barPos(), 0.0F, 1.0F);
        float barWidthNorm = Mth.clamp(reel.barWidth(), 0.08F, 0.95F);
        boolean catching = Math.abs(fishNorm - barNorm) <= barWidthNorm * 0.5F + 0.025F;

        // 3-slice translucent catch zone bar (jade-emerald + gold brackets when locked, muted amber-terracotta when missed)
        int barPxH = Math.max(10, Math.round(barWidthNorm * (wellH - 2)));
        float barCenterY = wellY + wellH - barNorm * wellH;
        int barTop = Mth.clamp(Math.round(barCenterY - barPxH * 0.5F), wellY + 1, wellY + wellH - barPxH - 1);
        int barBot = barTop + barPxH;
        float barU = catching ? 36.0F : 54.0F;

        graphics.blit(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, wellX + 1, barTop, barU, 0.0F, 14, 3, HUD_TEX_SIZE, HUD_TEX_SIZE);
        for (int my = barTop + 3; my < barBot - 3; my += 10) {
            int segH = Math.min(10, (barBot - 3) - my);
            graphics.blit(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, wellX + 1, my, barU, 3.0F, 14, segH, HUD_TEX_SIZE, HUD_TEX_SIZE);
        }
        graphics.blit(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, wellX + 1, barBot - 3, barU, 13.0F, 14, 3, HUD_TEX_SIZE, HUD_TEX_SIZE);

        // Subtle rising sparkle glints inside the catch zone while catching
        if (catching && barPxH >= 12) {
            int span = Math.max(1, barPxH - 6);
            int bubbleY = barBot - 4 - Math.floorMod((int) (time * 0.85F), span);
            graphics.fill(wellX + 4, bubbleY, wellX + 5, bubbleY + 1, 0x99FFF8CC);
            int bubbleY2 = barBot - 4 - Math.floorMod((int) (time * 0.65F) + span / 2, span);
            graphics.fill(wellX + 11, bubbleY2, wellX + 12, bubbleY2 + 1, 0x88D2FFE0);
        }

        // Crisp pixel-art Treasure Chest + live capture progress bar
        if (reel.hasTreasure() && !reel.treasureCaptured()) {
            float tNorm = Mth.clamp(reel.treasurePos(), 0.08F, 0.92F);
            int chestCenterY = wellY + wellH - Math.round(tNorm * wellH);
            int chestX = wellX + 2;
            int chestY = Mth.clamp(chestCenterY - 5, wellY + 1, wellY + wellH - 13);
            float tProg = Mth.clamp(reel.treasureProgress(), 0.0F, 1.0F);
            boolean onTreasure = Math.abs(tNorm - barNorm) <= barWidthNorm * 0.5F + 0.03F || tProg > 0.01F;
            float chestU = (onTreasure && (((int) (time * 0.25F)) & 1) == 0) ? 54.0F : 36.0F;
            graphics.blit(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, chestX, chestY, chestU, 40.0F, 12, 10, HUD_TEX_SIZE, HUD_TEX_SIZE);

            if (tProg > 0.01F || onTreasure) {
                int tBarY = chestY + 10;
                graphics.fill(chestX, tBarY, chestX + 12, tBarY + 3, 0xE61C1108);
                int tFillW = Math.round(10.0F * tProg);
                if (tFillW > 0) {
                    graphics.fill(chestX + 1, tBarY + 1, chestX + 1 + tFillW, tBarY + 2, 0xFFFFD859);
                }
            }
        }

        // Crisp high-contrast golden-coral pixel fish with animated tail wag
        int fishCenterY = wellY + wellH - Math.round(Mth.clamp(fishNorm, 0.06F, 0.94F) * wellH);
        int fishY = Mth.clamp(fishCenterY - 5, wellY + 1, wellY + wellH - 11);
        float wagDivisor = catching ? 7.0F : 4.0F;
        float fishU = ((((int) (time / wagDivisor)) & 1) == 0) ? 36.0F : 54.0F;
        graphics.blit(RenderPipelines.GUI_TEXTURED, HUD_TEXTURE, wellX + 1, fishY, fishU, 24.0F, 14, 10, HUD_TEX_SIZE, HUD_TEX_SIZE);

        // Integrated vertical progress meter inside the right channel (x=22..26, y=8..87)
        int progX = frameX + 23;
        int progW = 3;
        int progTop = frameY + 9;
        int progInnerH = wellH - 2;
        float progress = Mth.clamp(reel.progress(), 0.0F, 1.0F);
        int fillH = Math.round(progress * progInnerH);
        if (fillH > 0) {
            int fillBottom = progTop + progInnerH;
            int fillTop = fillBottom - fillH;
            for (int py = fillTop; py < fillBottom; py++) {
                float rowFrac = 1.0F - ((py - progTop) / (float) Math.max(1, progInnerH - 1));
                int rgb;
                if (rowFrac < 0.45F) {
                    rgb = lerpRgb(0xD96534, 0xEBB938, rowFrac / 0.45F);
                } else {
                    rgb = lerpRgb(0xEBB938, 0x4FD172, (rowFrac - 0.45F) / 0.55F);
                }
                int litRgb = lerpRgb(rgb, 0xFFF7D6, 0.32F);
                graphics.fill(progX, py, progX + 1, py + 1, 0xFF000000 | litRgb);
                graphics.fill(progX + 1, py, progX + progW, py + 1, 0xFF000000 | rgb);
            }
            // Crisp cream-gold meniscus shimmer at top of progress bar
            graphics.fill(progX, fillTop, progX + progW, Math.min(fillBottom, fillTop + 1), 0xFFFFF4C2);
        }
    }

    private static void renderRevealBanner(
        GuiGraphicsExtractor graphics,
        Minecraft mc,
        int screenWidth,
        int screenHeight,
        FishingNetworking.RevealToastPayload toast,
        float partialTick
    ) {
        Font font = mc.font;
        int cardW = 196;
        int cardH = 34;
        int x = (screenWidth - cardW) / 2;

        float elapsed = (REVEAL_DURATION_TICKS - revealToastTicks) + partialTick;
        float slideIn = Mth.clamp(elapsed / 8.0F, 0.0F, 1.0F);
        float fadeOut = Mth.clamp((revealToastTicks - partialTick) / 12.0F, 0.0F, 1.0F);
        float eased = 1.0F - (1.0F - slideIn) * (1.0F - slideIn);
        int bossOffset = vanillaBossBarOffsetGuiPx(mc, screenHeight);
        float targetY = 14.0F + bossOffset + (bossOffset > 0 ? 4.0F : 0.0F);
        int y = Math.round(Mth.lerp(eased, -cardH - 4.0F, targetY));
        int alpha = Math.max(0, Math.min(255, Math.round(fadeOut * 255.0F)));
        if (alpha <= 8) {
            return;
        }

        BlindBoxRarity rarity = parseRarity(toast.rarityName());
        int borderRgb = rarity.colorRgb() & 0x00FFFFFF;
        int bgColor = (Math.round(alpha * 0.92F) << 24) | 0x261B14;
        int borderColor = (alpha << 24) | borderRgb;
        int innerBorder = (Math.round(alpha * 0.55F) << 24) | 0xC5A87D;

        graphics.fill(x, y, x + cardW, y + cardH, bgColor);
        graphics.outline(x, y, cardW, cardH, borderColor);
        graphics.outline(x + 2, y + 2, cardW - 4, cardH - 4, innerBorder);

        if (!toastIcon.isEmpty()) {
            graphics.fill(x + 7, y + 7, x + 27, y + 27, (Math.round(alpha * 0.45F) << 24) | borderRgb);
            graphics.item(toastIcon, x + 9, y + 9);
        }

        Component header = toast.titleKey().isBlank()
            ? Component.translatable(rarity.translationKey())
            : Component.translatable(toast.titleKey());
        int titleColor = (alpha << 24) | borderRgb;
        graphics.text(font, header, x + 32, y + 6, titleColor, true);

        MutableComponent detail = toastIcon.isEmpty()
            ? Component.literal(toast.subjectItemId())
            : toastIcon.getHoverName().copy();

        if (toast.lengthCm() > 0) {
            detail.append(Component.literal(" · " + toast.lengthCm() + "cm").withStyle(ChatFormatting.AQUA));
        }
        FishGrade grade = FishGrade.fromName(toast.gradeName());
        if (grade != FishGrade.STANDARD) {
            detail.append(Component.literal(" "))
                .append(Component.translatable(grade.translationKey())
                    .withStyle(grade == FishGrade.TROPHY ? ChatFormatting.GOLD : ChatFormatting.GREEN));
        }
        FishVariant variant = FishVariant.fromName(toast.variantName());
        if (variant.isRare()) {
            detail.append(Component.literal(" "))
                .append(Component.translatable(variant.translationKey()).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        if (toast.newRecord()) {
            detail.append(Component.literal(" ★").withStyle(ChatFormatting.YELLOW));
        }
        int detailColor = (alpha << 24) | 0xF5EAD6;
        graphics.text(font, detail, x + 32, y + 19, detailColor, false);
    }

    private static BlindBoxRarity parseRarity(String name) {
        if (name != null) {
            for (BlindBoxRarity r : BlindBoxRarity.values()) {
                if (r.serializedName().equalsIgnoreCase(name)) {
                    return r;
                }
            }
        }
        return BlindBoxRarity.COMMON;
    }

    private static int lerpRgb(int a, int b, float t) {
        float clamped = Mth.clamp(t, 0.0F, 1.0F);
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * clamped);
        int g = Math.round(ag + (bg - ag) * clamped);
        int bl = Math.round(ab + (bb - ab) * clamped);
        return (r << 16) | (g << 8) | bl;
    }
}

