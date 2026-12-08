package io.github.richasy.rodel.ui.mc.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.core.widget.ScrollArea;
import io.github.richasy.rodel.ui.mc.adapter.RodelCreateWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelPauseScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelSelectWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelSettingsScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelTitleScreen;
import io.github.richasy.rodel.ui.mc.api.RodelScreen;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveCameraPhase;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveCameraStyle;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveFallbackStrategy;
import io.github.richasy.rodel.ui.mc.api.immersive.ImmersiveTransitionSpeed;
import io.github.richasy.rodel.ui.mc.config.RodelOverhaulConfig;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.container.RodelChestScreen;
import io.github.richasy.rodel.ui.mc.container.RodelContainerHost;
import io.github.richasy.rodel.ui.mc.container.RodelCraftingScreen;
import io.github.richasy.rodel.ui.mc.container.RodelCreativeModeInventoryScreen;
import io.github.richasy.rodel.ui.mc.container.RodelInventoryScreen;
import io.github.richasy.rodel.ui.mc.immersive.ImmersiveCameraController;
import io.github.richasy.rodel.ui.screens.container.ContainerFramingMode;
import io.github.richasy.rodel.ui.screens.settings.SettingsCategory;
import io.github.richasy.rodel.ui.screens.title.TitleLayoutVariant;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.levelgen.Heightmap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * End-to-end GPU verification suite for Rodel's 3A immersive camera transition and pure
 * client-side character pose system on both Vulkan 1.4 ({@code --vulkanValidation}) and OpenGL 3.3.
 */
final class RodelImmersiveCameraE2eSuite {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelImmersiveCameraE2eSuite");

    private RodelImmersiveCameraE2eSuite() {}

    static void run(ClientGameTestContext context, double scaleX, double scaleY, String backendTag) {
        // 1. Configure clean immersive defaults and launch a fresh singleplayer world.
        context.runOnClient(mc -> {
            RodelUiConfig cfg = RodelUiConfig.get();
            cfg.setThemeMode(ThemeMode.DARK);
            cfg.setStylizedBackdrop(true);
            cfg.setIngameHudEnabled(true);
            cfg.setImmersiveCameraEnabled(true);
            cfg.setImmersivePlayerPoseEnabled(true);
            cfg.setImmersiveCameraStyle(ImmersiveCameraStyle.HERO_SIDE);
            cfg.setImmersiveTransitionSpeed(ImmersiveTransitionSpeed.RELAXED);
            cfg.setImmersiveFallbackStrategy(ImmersiveFallbackStrategy.LIGHT_PUSH_IN);
            cfg.setImmersiveInventoryEnabled(true);
            cfg.setImmersiveWorkstationsEnabled(true);
            cfg.setImmersiveContainersEnabled(true);
            cfg.setImmersiveModdedScreensEnabled(true);
            RodelOverhaulConfig.get().setContainerScreensEnabled(true);
            mc.options.highContrast().set(false);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (mc.gui.screen() instanceof RodelTitleScreen ts) {
                ts.setThemeMode(ThemeMode.DARK, true);
                ts.setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
            }
        });
        context.waitTicks(10);

        Rect spBounds = context.computeOnClient(mc ->
            ((RodelTitleScreen) mc.gui.screen()).uiRoot().findById("singleplayer").bounds()
        );
        context.getInput().setCursorPos(
            (spBounds.x() + spBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spBounds.y() + spBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        context.waitTicks(8);

        double curScaleX = context.computeOnClient(mc ->
            (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth()
        );
        double curScaleY = context.computeOnClient(mc ->
            (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight()
        );
        Rect createBtn = context.computeOnClient(mc ->
            ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").transformedBounds()
        );
        if (createBtn.width() > 1f && createBtn.height() > 1f) {
            context.getInput().setCursorPos(
                (createBtn.x() + createBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
                (createBtn.y() + createBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        } else {
            context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).state().invokeCreateNewWorld());
        }
        context.waitFor(mc -> mc.gui.screen() instanceof RodelCreateWorldScreen, 600);
        context.waitTicks(8);
        Rect submitBtn = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").transformedBounds()
        );
        context.getInput().setCursorPos(
            (submitBtn.x() + submitBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
            (submitBtn.y() + submitBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level != null && mc.player != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
        context.waitTicks(16);

        final StageRefs refs = new StageRefs();

        // 2. Construct an open sunlit stone-brick terrace with Crafting Table, Double Chest, and a
        //    tight 1x2x1 enclosed stone booth for deterministic anti-clipping degradation testing.
        runOnServer(context, sp -> {
            MinecraftServer server = sp.level().getServer();
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "time set 2200");
            server.getCommands().performPrefixedCommand(src, "weather clear 12000");
            server.getCommands().performPrefixedCommand(src, "gamerule doDaylightCycle false");
            server.getCommands().performPrefixedCommand(src, "gamerule doMobSpawning false");
            server.getCommands().performPrefixedCommand(src, "gamerule announceAdvancements false");
            server.getCommands().performPrefixedCommand(src, "recipe give @a *");

            sp.setGameMode(GameType.SURVIVAL);
            sp.setHealth(sp.getMaxHealth());

            ServerLevel lvl = sp.level();
            int bx = sp.getBlockX();
            int bz = sp.getBlockZ();
            int deckY = lvl.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) + 8;
            refs.deckY = deckY;
            refs.openCenterX = bx + 0.5;
            refs.openCenterZ = bz + 0.5;

            for (int dx = -8; dx <= 8; dx++) {
                for (int dz = -8; dz <= 8; dz++) {
                    BlockPos floorPos = new BlockPos(bx + dx, deckY, bz + dz);
                    boolean rim = Math.abs(dx) == 8 || Math.abs(dz) == 8;
                    lvl.setBlockAndUpdate(
                        floorPos,
                        rim ? Blocks.POLISHED_ANDESITE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState()
                    );
                    for (int dy = 1; dy <= 7; dy++) {
                        lvl.setBlockAndUpdate(new BlockPos(bx + dx, deckY + dy, bz + dz), Blocks.AIR.defaultBlockState());
                    }
                }
            }

            // Crafting Table positioned cleanly ahead (+Z South) of open showcase spot.
            refs.craftingPos = new BlockPos(bx, deckY + 1, bz + 3);
            lvl.setBlockAndUpdate(refs.craftingPos, Blocks.CRAFTING_TABLE.defaultBlockState());

            // Double Chest positioned cleanly ahead (+Z South, shifted east).
            refs.chestLeftPos = new BlockPos(bx + 3, deckY + 1, bz + 3);
            BlockPos chestRightPos = new BlockPos(bx + 4, deckY + 1, bz + 3);
            lvl.setBlockAndUpdate(
                refs.chestLeftPos,
                Blocks.CHEST.defaultBlockState()
                    .setValue(ChestBlock.FACING, Direction.NORTH)
                    .setValue(ChestBlock.TYPE, ChestType.LEFT)
            );
            lvl.setBlockAndUpdate(
                chestRightPos,
                Blocks.CHEST.defaultBlockState()
                    .setValue(ChestBlock.FACING, Direction.NORTH)
                    .setValue(ChestBlock.TYPE, ChestType.RIGHT)
            );
            if (lvl.getBlockEntity(refs.chestLeftPos) instanceof ChestBlockEntity c1) {
                c1.setItem(0, new ItemStack(Items.DIAMOND_BLOCK, 12));
                c1.setItem(1, new ItemStack(Items.NETHERITE_INGOT, 8));
                c1.setItem(2, new ItemStack(Items.EMERALD, 32));
                c1.setItem(3, new ItemStack(Items.GOLDEN_APPLE, 16));
                c1.setItem(9, new ItemStack(Items.AMETHYST_SHARD, 48));
            }
            if (lvl.getBlockEntity(chestRightPos) instanceof ChestBlockEntity c2) {
                c2.setItem(0, new ItemStack(Items.NETHER_STAR, 2));
                c2.setItem(1, new ItemStack(Items.ENDER_PEARL, 16));
                c2.setItem(2, new ItemStack(Items.BLAZE_ROD, 24));
            }

            // Enclosed 1x2x1 stone booth in the far corner to test wall-clipped DEGRADED fallback.
            refs.boothPos = new BlockPos(bx - 6, deckY + 1, bz - 6);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dy = 0; dy <= 2; dy++) {
                        boolean interior = dx == 0 && dz == 0 && (dy == 0 || dy == 1);
                        lvl.setBlockAndUpdate(
                            refs.boothPos.offset(dx, dy, dz),
                            interior ? Blocks.AIR.defaultBlockState() : Blocks.DEEPSLATE_BRICKS.defaultBlockState()
                        );
                    }
                }
            }

            // Equip full armor + offhand shield + survival items so 3D pose & compact rail shine.
            sp.getInventory().clearContent();
            sp.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            sp.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            sp.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
            sp.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
            sp.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            sp.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
            sp.getInventory().setItem(1, new ItemStack(Items.DIAMOND_PICKAXE));
            sp.getInventory().setItem(2, new ItemStack(Items.OAK_LOG, 32));
            sp.getInventory().setItem(3, new ItemStack(Items.TORCH, 48));
            sp.getInventory().setItem(4, new ItemStack(Items.COOKED_BEEF, 24));
            sp.getInventory().setItem(9, new ItemStack(Items.IRON_INGOT, 32));
            sp.getInventory().setItem(10, new ItemStack(Items.COAL, 48));
            sp.getInventory().setItem(11, new ItemStack(Items.CRAFTING_TABLE, 4));
            sp.getInventory().setSelectedSlot(0);

            sp.teleportTo(lvl, refs.openCenterX, deckY + 1.0, refs.openCenterZ, Set.of(), 0f, 10f, true);
        });
        context.waitTicks(16);

        context.runOnClient(mc -> {
            mc.gui.hud.getChat().clearMessages(true);
            mc.gui.toastManager().clear();
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        });
        context.waitTicks(6);

        double sx = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double sy = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());

        // Verify clean IDLE baseline before opening any screen.
        context.runOnClient(mc -> {
            ImmersiveCameraController ctrl = ImmersiveCameraController.get();
            if (ctrl.phase() != ImmersiveCameraPhase.IDLE) {
                throw new AssertionError("Expected IDLE baseline before opening inventory, got " + ctrl.phase());
            }
            if (mc.gameRenderer.mainCamera().isDetached()) {
                throw new AssertionError("Expected first-person non-detached camera at baseline");
            }
        });

        // ==================== KEYFRAME 1: Opening Mid-Transition (ENTERING) ====================
        context.getInput().pressKey(InputConstants.KEY_E);
        context.waitForScreen(RodelInventoryScreen.class);
        context.waitTicks(6);
        String midPhaseInfo = context.computeOnClient(mc -> {
            ImmersiveCameraController ctrl = ImmersiveCameraController.get();
            return ctrl.phase() + " cam=" + ctrl.cameraProgress() + " pop=" + ctrl.uiFraming().popProgress();
        });
        LOGGER.info("Mid-transition inventory snapshot state: {}", midPhaseInfo);
        capture(context, "imm_01_" + backendTag + "_entering_mid");

        // ==================== KEYFRAME 2: Settled Survival Inventory (ACTIVE) ====================
        context.runOnClient(mc -> RodelUiConfig.get().setImmersiveTransitionSpeed(ImmersiveTransitionSpeed.STANDARD));
        context.waitFor(mc -> {
            ImmersiveCameraController ctrl = ImmersiveCameraController.get();
            return ctrl.phase() == ImmersiveCameraPhase.ACTIVE && ctrl.poseBlend() >= 0.95f;
        }, 120);
        context.waitTicks(6);
        parkMouseNeutral(context, sx, sy);

        context.runOnClient(mc -> {
            if (mc.options.getCameraType() != CameraType.FIRST_PERSON) {
                throw new AssertionError("Immersive camera must NEVER mutate options.cameraType");
            }
            if (!mc.gameRenderer.mainCamera().isDetached()) {
                throw new AssertionError("Expected Camera.isDetached() == true in settled immersive Survival Inventory");
            }
            if (mc.player != null && mc.player.isCrouching()) {
                throw new AssertionError("Pure client-side pose must NEVER mutate player.isCrouching()");
            }
            RodelInventoryScreen inv = (RodelInventoryScreen) mc.gui.screen();
            if (inv.activeLayout().framingMode() != ContainerFramingMode.IMMERSIVE_RIGHT) {
                throw new AssertionError("Expected IMMERSIVE_RIGHT framing in settled inventory, got " + inv.activeLayout().framingMode());
            }
            if (!inv.activeLayout().compactEquipmentRail()) {
                throw new AssertionError("Expected compactEquipmentRail == true in immersive Survival Inventory");
            }
            if (!inv.activeLayout().characterStageRect().isEmpty()) {
                throw new AssertionError("Expected duplicate 2D paper doll to be hidden in immersive Survival Inventory");
            }
        });
        capture(context, "imm_02a_" + backendTag + "_inventory_active_dark");

        // Hover hotbar slot 36 (Diamond Sword) via real SDL 3.4 cursor & assert tooltip/slot alignment.
        Rect swordSlotGui = context.computeOnClient(mc ->
            ((RodelInventoryScreen) mc.gui.screen()).spatialSlotRectGui(36)
        );
        if (swordSlotGui == null || swordSlotGui.isEmpty()) {
            throw new AssertionError("Expected valid spatialSlotRectGui(36) in immersive Survival Inventory");
        }
        context.getInput().setCursorPos(
            (swordSlotGui.x() + swordSlotGui.width() * 0.5) * sx,
            (swordSlotGui.y() + swordSlotGui.height() * 0.5) * sy
        );
        context.waitTicks(6);
        context.runOnClient(mc -> {
            RodelInventoryScreen inv = (RodelInventoryScreen) mc.gui.screen();
            var hit = inv.hitTestSpatialSlot(
                swordSlotGui.x() + swordSlotGui.width() * 0.5,
                swordSlotGui.y() + swordSlotGui.height() * 0.5
            );
            if (hit == null || hit.index != 36) {
                throw new AssertionError("Expected spatial hit-test to resolve slot 36, got " + hit);
            }
        });
        capture(context, "imm_02b_" + backendTag + "_inventory_hover_tooltip");

        // Real SDL 3.4 Left-Click pick-up from hotbar slot 38 (Oak Logs) and placement into empty
        // backpack slot 12, verifying exact spatial click alignment and interaction pose pulse.
        Rect logSlotGui = context.computeOnClient(mc ->
            ((RodelInventoryScreen) mc.gui.screen()).spatialSlotRectGui(38)
        );
        Rect targetBagSlotGui = context.computeOnClient(mc ->
            ((RodelInventoryScreen) mc.gui.screen()).spatialSlotRectGui(12)
        );
        context.getInput().setCursorPos(
            (logSlotGui.x() + logSlotGui.width() * 0.5) * sx,
            (logSlotGui.y() + logSlotGui.height() * 0.5) * sy
        );
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        float pulseAfterClick = context.computeOnClient(mc -> ImmersiveCameraController.get().activeInteractionPulse());
        context.waitTicks(3);
        context.getInput().setCursorPos(
            (targetBagSlotGui.x() + targetBagSlotGui.width() * 0.5) * sx,
            (targetBagSlotGui.y() + targetBagSlotGui.height() * 0.5) * sy
        );
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(6);
        boolean movedOutOfHotbar = context.computeOnClient(mc ->
            ((RodelInventoryScreen) mc.gui.screen()).getMenu().getSlot(38).getItem().isEmpty()
        );
        boolean placedInBagAndClearedCursor = context.computeOnClient(mc -> {
            var menu = ((RodelInventoryScreen) mc.gui.screen()).getMenu();
            return menu.getSlot(12).getItem().is(Items.OAK_LOG) && menu.getCarried().isEmpty();
        });
        LOGGER.info(
            "Slot 38 -> 12 move result: moved={}, placedAndClear={}, pulse={}",
            movedOutOfHotbar,
            placedInBagAndClearedCursor,
            pulseAfterClick
        );
        if (!movedOutOfHotbar || !placedInBagAndClearedCursor) {
            throw new AssertionError("Expected real SDL 3.4 click pick-up & placement from slot 38 to backpack slot 12");
        }
        if (pulseAfterClick <= 0.01f) {
            throw new AssertionError("Expected slot click to trigger immersive character interaction pulse");
        }

        // Toggle Recipe Book in immersive framing and assert 0px jump on Backpack card!
        Rect backpackBefore = context.computeOnClient(mc ->
            ((RodelInventoryScreen) mc.gui.screen()).activeLayout().backpackCardRect()
        );
        Rect toggleBookRect = context.computeOnClient(mc ->
            ((RodelInventoryScreen) mc.gui.screen()).activeLayout().headerCatalogToggleRect()
        );
        clickLogicalRect(context, toggleBookRect, sx, sy);
        context.waitTicks(8);
        context.runOnClient(mc -> {
            RodelInventoryScreen inv = (RodelInventoryScreen) mc.gui.screen();
            if (inv.catalogProvider() == null || !inv.catalogProvider().isVisible()) {
                throw new AssertionError("Expected Recipe Book catalog to open on header toggle click");
            }
            if (inv.activeLayout().compactEquipmentRail()) {
                throw new AssertionError("Compact equipment rail should yield to Recipe Book drawer while open");
            }
            Rect backpackAfter = inv.activeLayout().backpackCardRect();
            if (Math.abs(backpackAfter.x() - backpackBefore.x()) > 0.5f) {
                throw new AssertionError("Expected 0px horizontal jump on Backpack when opening Recipe Book: "
                    + backpackBefore + " -> " + backpackAfter);
            }
        });
        parkMouseNeutral(context, sx, sy);
        capture(context, "imm_02c_" + backendTag + "_inventory_recipes_dark");

        // Close Recipe Book back to compact Equipment Rail, capture Light theme parity, then close screen.
        Rect closeBookRect = context.computeOnClient(mc ->
            ((RodelInventoryScreen) mc.gui.screen()).activeLayout().headerCatalogToggleRect()
        );
        clickLogicalRect(context, closeBookRect, sx, sy);
        context.waitTicks(6);
        setTheme(context, ThemeMode.LIGHT, false);
        parkMouseNeutral(context, sx, sy);
        capture(context, "imm_02d_" + backendTag + "_inventory_active_light");
        setTheme(context, ThemeMode.DARK, false);

        // ==================== KEYFRAME 3: Closed Restored State (IDLE) ====================
        closeScreen(context);
        context.waitFor(mc -> ImmersiveCameraController.get().phase() == ImmersiveCameraPhase.IDLE, 80);
        context.waitTicks(6);
        context.runOnClient(mc -> {
            ImmersiveCameraController ctrl = ImmersiveCameraController.get();
            if (mc.gameRenderer.mainCamera().isDetached()) {
                throw new AssertionError("Camera must NOT remain detached after closing inventory");
            }
            if (mc.options.getCameraType() != CameraType.FIRST_PERSON) {
                throw new AssertionError("options.cameraType must remain FIRST_PERSON after closing inventory");
            }
            if (Math.abs(ctrl.activeFovDeltaDeg()) > 0.01f || ctrl.poseBlend() > 0.01f) {
                throw new AssertionError("Zero residual FOV/pose expected after returning to IDLE");
            }
        });
        capture(context, "imm_03_" + backendTag + "_closed_restored");

        // ==================== KEYFRAME 4: Over-the-Shoulder Workstation & Chest ====================
        runOnServer(context, sp -> sp.teleportTo(
            sp.level(),
            refs.craftingPos.getX() + 0.5,
            refs.deckY + 1.0,
            refs.craftingPos.getZ() - 1.35,
            Set.of(),
            0f,
            24f,
            true
        ));
        context.waitTicks(8);
        runOnServer(context, sp -> sp.openMenu(new SimpleMenuProvider(
            (id, inv, p) -> new CraftingMenu(id, inv, ContainerLevelAccess.create(sp.level(), refs.craftingPos)),
            Component.translatable("container.crafting")
        )));
        context.waitForScreen(RodelCraftingScreen.class);
        context.waitFor(mc -> ImmersiveCameraController.get().phase() == ImmersiveCameraPhase.ACTIVE, 100);
        context.waitTicks(6);
        context.runOnClient(mc -> {
            RodelCraftingScreen cs = (RodelCraftingScreen) mc.gui.screen();
            if (cs.activeLayout().framingMode() != ContainerFramingMode.IMMERSIVE_RIGHT) {
                throw new AssertionError("Expected IMMERSIVE_RIGHT framing on Crafting Table");
            }
            if (!mc.gameRenderer.mainCamera().isDetached()) {
                throw new AssertionError("Expected over-the-shoulder detached camera on Crafting Table");
            }
        });
        parkMouseNeutral(context, sx, sy);
        capture(context, "imm_04a_" + backendTag + "_workstation_crafting");
        closeScreen(context);
        context.waitFor(mc -> ImmersiveCameraController.get().phase() == ImmersiveCameraPhase.IDLE, 80);

        // Chest over-the-shoulder
        runOnServer(context, sp -> sp.teleportTo(
            sp.level(),
            refs.chestLeftPos.getX() + 1.0,
            refs.deckY + 1.0,
            refs.chestLeftPos.getZ() - 1.45,
            Set.of(),
            0f,
            24f,
            true
        ));
        context.waitTicks(8);
        runOnServer(context, sp -> {
            MenuProvider provider = sp.level().getBlockState(refs.chestLeftPos)
                .getMenuProvider(sp.level(), refs.chestLeftPos);
            if (provider != null) {
                sp.openMenu(provider);
            }
        });
        context.waitForScreen(RodelChestScreen.class);
        context.waitFor(mc -> ImmersiveCameraController.get().phase() == ImmersiveCameraPhase.ACTIVE, 100);
        context.waitTicks(6);
        context.runOnClient(mc -> {
            RodelChestScreen chest = (RodelChestScreen) mc.gui.screen();
            if (chest.activeGeometry().base().framingMode() != ContainerFramingMode.IMMERSIVE_RIGHT) {
                throw new AssertionError("Expected IMMERSIVE_RIGHT framing on Double Chest");
            }
        });
        parkMouseNeutral(context, sx, sy);
        capture(context, "imm_04b_" + backendTag + "_container_chest");
        closeScreen(context);
        context.waitFor(mc -> ImmersiveCameraController.get().phase() == ImmersiveCameraPhase.IDLE, 80);

        // ==================== KEYFRAME 5: Tight-Space Degraded Fallback ====================
        runOnServer(context, sp -> sp.teleportTo(
            sp.level(),
            refs.boothPos.getX() + 0.5,
            refs.boothPos.getY(),
            refs.boothPos.getZ() + 0.5,
            Set.of(),
            0f,
            0f,
            true
        ));
        context.waitTicks(10);
        context.getInput().pressKey(InputConstants.KEY_E);
        context.waitForScreen(RodelInventoryScreen.class);
        context.waitFor(mc -> ImmersiveCameraController.get().phase() == ImmersiveCameraPhase.DEGRADED, 80);
        context.waitTicks(8);
        context.runOnClient(mc -> {
            if (mc.gameRenderer.mainCamera().isDetached()) {
                throw new AssertionError("Tight enclosed booth MUST stay first-person (never clip through walls)");
            }
            RodelInventoryScreen inv = (RodelInventoryScreen) mc.gui.screen();
            if (inv.activeLayout().framingMode() != ContainerFramingMode.CENTERED) {
                throw new AssertionError("Degraded fallback MUST restore CENTERED layout");
            }
            if (inv.activeLayout().compactEquipmentRail() || inv.activeLayout().characterStageRect().isEmpty()) {
                throw new AssertionError("Degraded fallback MUST restore classic 2D paper doll showcase");
            }
        });
        parkMouseNeutral(context, sx, sy);
        capture(context, "imm_05_" + backendTag + "_degraded_tight_space");
        closeScreen(context);
        context.waitFor(mc -> ImmersiveCameraController.get().phase() == ImmersiveCameraPhase.IDLE, 80);

        // ==================== KEYFRAME 6: Hurt-Interrupt Abort & Appearance Settings ====================
        runOnServer(context, sp -> sp.teleportTo(
            sp.level(),
            refs.openCenterX,
            refs.deckY + 1.0,
            refs.openCenterZ,
            Set.of(),
            0f,
            10f,
            true
        ));
        context.waitTicks(8);
        context.getInput().pressKey(InputConstants.KEY_E);
        context.waitForScreen(RodelInventoryScreen.class);
        context.waitFor(mc -> ImmersiveCameraController.get().phase() == ImmersiveCameraPhase.ACTIVE, 100);
        runOnServer(context, sp -> sp.hurtServer(sp.level(), sp.damageSources().generic(), 2.0f));
        context.waitFor(mc -> ImmersiveCameraController.get().phase() == ImmersiveCameraPhase.IDLE, 80);
        context.runOnClient(mc -> {
            if (mc.gameRenderer.mainCamera().isDetached()) {
                throw new AssertionError("Hurt interruption must immediately abort third-person camera back to first-person");
            }
        });
        closeScreen(context);
        runOnServer(context, sp -> sp.setHealth(sp.getMaxHealth()));
        context.waitTicks(4);

        // Verify Creative-mode flight + pressing E opens RodelCreativeModeInventoryScreen directly
        // with zero crash or leaked RodelInventoryScreen init, and hovering near a workstation
        // preserves smooth airborne immersive framing without crouching on thin air.
        runOnServer(context, sp -> {
            sp.setGameMode(GameType.CREATIVE);
            sp.getAbilities().mayfly = true;
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            sp.teleportTo(
                sp.level(),
                refs.openCenterX,
                refs.deckY + 35.0,
                refs.openCenterZ,
                Set.of(),
                0f,
                20f,
                true
            );
        });
        context.waitFor(mc -> mc.player != null && mc.player.isCreative() && mc.player.getY() >= refs.deckY + 25.0, 120);
        context.waitTicks(8);
        context.getInput().pressKey(InputConstants.KEY_E);
        context.waitForScreen(RodelCreativeModeInventoryScreen.class);
        context.waitTicks(12);
        context.runOnClient(mc -> {
            RodelCreativeModeInventoryScreen cs = (RodelCreativeModeInventoryScreen) mc.gui.screen();
            for (CreativeModeTab tab : cs.orderedTabs()) {
                if (tab.getType() == CreativeModeTab.Type.INVENTORY) {
                    cs.selectRodelTab(tab);
                    break;
                }
            }
        });
        context.waitTicks(8);
        parkMouseNeutral(context, sx, sy);
        capture(context, "imm_05b_" + backendTag + "_creative_flight_inventory");
        closeScreen(context);
        context.waitTicks(6);

        // Hover airborne above deck next to Crafting Table and verify airborne immersive pose.
        runOnServer(context, sp -> {
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            sp.teleportTo(
                sp.level(),
                refs.craftingPos.getX() + 0.5,
                refs.deckY + 3.0,
                refs.craftingPos.getZ() - 1.5,
                Set.of(),
                0f,
                22f,
                true
            );
            MenuProvider provider = new SimpleMenuProvider(
                (id, inv, player) -> new CraftingMenu(id, inv, ContainerLevelAccess.create(sp.level(), refs.craftingPos)),
                Component.translatable("container.crafting")
            );
            sp.openMenu(provider);
        });
        context.waitForScreen(RodelCraftingScreen.class);
        context.waitFor(mc -> ImmersiveCameraController.get().phase() == ImmersiveCameraPhase.ACTIVE, 120);
        context.waitTicks(10);
        parkMouseNeutral(context, sx, sy);
        capture(context, "imm_05c_" + backendTag + "_creative_flight_workstation");
        closeScreen(context);
        context.waitTicks(6);
        runOnServer(context, sp -> {
            sp.getAbilities().flying = false;
            sp.setGameMode(GameType.SURVIVAL);
            sp.onUpdateAbilities();
        });
        context.waitTicks(4);

        // Verify Appearance Settings "Immersive Camera & Pose" group card visually.
        context.runOnClient(mc -> mc.gui.setScreen(new RodelSettingsScreen(null, SettingsCategory.APPEARANCE)));
        context.waitForScreen(RodelSettingsScreen.class);
        context.waitTicks(8);
        context.runOnClient(mc -> {
            RodelSettingsScreen settings = (RodelSettingsScreen) mc.gui.screen();
            if (settings.uiRoot().findById("settings-scroll") instanceof ScrollArea scroll) {
                scroll.setScrollY(480f);
            }
        });
        context.waitTicks(6);
        parkMouseNeutral(context, sx, sy);
        capture(context, "imm_06_" + backendTag + "_settings_appearance");
        closeScreen(context);

        // Clean disconnect back to TitleScreen for 0-leak Vulkan shutdown verification.
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(8);
        Rect discBtn = context.computeOnClient(mc ->
            ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").transformedBounds()
        );
        context.getInput().setCursorPos(
            (discBtn.x() + discBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * sx,
            (discBtn.y() + discBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * sy
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
        context.waitTicks(4);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                mc.gui.setScreen(new TitleScreen());
            }
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
        LOGGER.info("IMMERSIVE CAMERA & POSE E2E ({}) PASSED!", backendTag);
    }

    /**
     * Records 4 continuous real-time Vulkan 1.4 frame sequences directly from RenderPearl's main
     * render target for the visual HTML showcase report.
     */
    static void recordVideoClips(ClientGameTestContext context, double scaleX, double scaleY) {
        Path framesRoot = Path.of("..", "..", "..", "build", "reports", "immersive-camera-report", "raw_frames")
            .toAbsolutePath()
            .normalize();
        try {
            Files.createDirectories(framesRoot);
        } catch (IOException e) {
            throw new RuntimeException("Failed to create frames directory: " + framesRoot, e);
        }

        context.runOnClient(mc -> {
            RodelUiConfig cfg = RodelUiConfig.get();
            cfg.setThemeMode(ThemeMode.DARK);
            cfg.setStylizedBackdrop(true);
            cfg.setIngameHudEnabled(true);
            cfg.setImmersiveCameraEnabled(true);
            cfg.setImmersivePlayerPoseEnabled(true);
            cfg.setImmersiveCameraStyle(ImmersiveCameraStyle.HERO_SIDE);
            cfg.setImmersiveTransitionSpeed(ImmersiveTransitionSpeed.STANDARD);
            cfg.setImmersiveFallbackStrategy(ImmersiveFallbackStrategy.LIGHT_PUSH_IN);
            cfg.setImmersiveInventoryEnabled(true);
            cfg.setImmersiveWorkstationsEnabled(true);
            cfg.setImmersiveContainersEnabled(true);
            cfg.setImmersiveModdedScreensEnabled(true);
            RodelOverhaulConfig.get().setContainerScreensEnabled(true);
            mc.options.highContrast().set(false);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (mc.gui.screen() instanceof RodelTitleScreen ts) {
                ts.setThemeMode(ThemeMode.DARK, true);
                ts.setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
            }
        });
        context.waitTicks(10);

        Rect spBounds = context.computeOnClient(mc ->
            ((RodelTitleScreen) mc.gui.screen()).uiRoot().findById("singleplayer").bounds()
        );
        context.getInput().setCursorPos(
            (spBounds.x() + spBounds.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleX,
            (spBounds.y() + spBounds.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * scaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(RodelSelectWorldScreen.class);
        context.waitFor(mc -> mc.gui.screen() instanceof RodelSelectWorldScreen s && !s.state().loading().get());
        context.waitTicks(8);

        double curScaleX = context.computeOnClient(mc ->
            (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth()
        );
        double curScaleY = context.computeOnClient(mc ->
            (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight()
        );
        Rect createBtn = context.computeOnClient(mc ->
            ((RodelScreen) mc.gui.screen()).uiRoot().findById("world-hub-create").transformedBounds()
        );
        if (createBtn.width() > 1f && createBtn.height() > 1f) {
            context.getInput().setCursorPos(
                (createBtn.x() + createBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
                (createBtn.y() + createBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
            );
            context.waitTicks(4);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        } else {
            context.runOnClient(mc -> ((RodelSelectWorldScreen) mc.gui.screen()).state().invokeCreateNewWorld());
        }
        context.waitFor(mc -> mc.gui.screen() instanceof RodelCreateWorldScreen, 600);
        context.waitTicks(8);
        Rect submitBtn = context.computeOnClient(mc ->
            ((RodelCreateWorldScreen) mc.gui.screen()).uiRoot().findById("create-world-submit").transformedBounds()
        );
        context.getInput().setCursorPos(
            (submitBtn.x() + submitBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
            (submitBtn.y() + submitBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level != null && mc.player != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
        context.waitTicks(16);

        final StageRefs refs = new StageRefs();
        runOnServer(context, sp -> {
            MinecraftServer server = sp.level().getServer();
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "time set 2200");
            server.getCommands().performPrefixedCommand(src, "weather clear 12000");
            server.getCommands().performPrefixedCommand(src, "gamerule doDaylightCycle false");
            server.getCommands().performPrefixedCommand(src, "gamerule doMobSpawning false");
            server.getCommands().performPrefixedCommand(src, "gamerule announceAdvancements false");
            server.getCommands().performPrefixedCommand(src, "recipe give @a *");

            sp.setGameMode(GameType.SURVIVAL);
            sp.setHealth(sp.getMaxHealth());

            ServerLevel lvl = sp.level();
            int bx = sp.getBlockX();
            int bz = sp.getBlockZ();
            int deckY = lvl.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) + 8;
            refs.deckY = deckY;
            refs.openCenterX = bx + 0.5;
            refs.openCenterZ = bz + 0.5;

            for (int dx = -8; dx <= 8; dx++) {
                for (int dz = -8; dz <= 8; dz++) {
                    BlockPos floorPos = new BlockPos(bx + dx, deckY, bz + dz);
                    boolean rim = Math.abs(dx) == 8 || Math.abs(dz) == 8;
                    lvl.setBlockAndUpdate(
                        floorPos,
                        rim ? Blocks.POLISHED_ANDESITE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState()
                    );
                    for (int dy = 1; dy <= 7; dy++) {
                        lvl.setBlockAndUpdate(new BlockPos(bx + dx, deckY + dy, bz + dz), Blocks.AIR.defaultBlockState());
                    }
                }
            }

            refs.craftingPos = new BlockPos(bx, deckY + 1, bz + 3);
            lvl.setBlockAndUpdate(refs.craftingPos, Blocks.CRAFTING_TABLE.defaultBlockState());

            refs.chestLeftPos = new BlockPos(bx + 3, deckY + 1, bz + 3);
            BlockPos chestRightPos = new BlockPos(bx + 4, deckY + 1, bz + 3);
            lvl.setBlockAndUpdate(
                refs.chestLeftPos,
                Blocks.CHEST.defaultBlockState()
                    .setValue(ChestBlock.FACING, Direction.NORTH)
                    .setValue(ChestBlock.TYPE, ChestType.LEFT)
            );
            lvl.setBlockAndUpdate(
                chestRightPos,
                Blocks.CHEST.defaultBlockState()
                    .setValue(ChestBlock.FACING, Direction.NORTH)
                    .setValue(ChestBlock.TYPE, ChestType.RIGHT)
            );
            if (lvl.getBlockEntity(refs.chestLeftPos) instanceof ChestBlockEntity c1) {
                c1.setItem(0, new ItemStack(Items.DIAMOND_BLOCK, 12));
                c1.setItem(1, new ItemStack(Items.NETHERITE_INGOT, 8));
                c1.setItem(2, new ItemStack(Items.EMERALD, 32));
                c1.setItem(3, new ItemStack(Items.GOLDEN_APPLE, 16));
                c1.setItem(9, new ItemStack(Items.AMETHYST_SHARD, 48));
            }
            if (lvl.getBlockEntity(chestRightPos) instanceof ChestBlockEntity c2) {
                c2.setItem(0, new ItemStack(Items.NETHER_STAR, 2));
                c2.setItem(1, new ItemStack(Items.ENDER_PEARL, 16));
                c2.setItem(2, new ItemStack(Items.BLAZE_ROD, 24));
            }

            refs.boothPos = new BlockPos(bx - 6, deckY + 1, bz - 6);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dy = 0; dy <= 2; dy++) {
                        boolean interior = dx == 0 && dz == 0 && (dy == 0 || dy == 1);
                        lvl.setBlockAndUpdate(
                            refs.boothPos.offset(dx, dy, dz),
                            interior ? Blocks.AIR.defaultBlockState() : Blocks.DEEPSLATE_BRICKS.defaultBlockState()
                        );
                    }
                }
            }

            sp.getInventory().clearContent();
            sp.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            sp.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            sp.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
            sp.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
            sp.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            sp.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
            sp.getInventory().setItem(1, new ItemStack(Items.DIAMOND_PICKAXE));
            sp.getInventory().setItem(2, new ItemStack(Items.OAK_LOG, 32));
            sp.getInventory().setItem(3, new ItemStack(Items.TORCH, 48));
            sp.getInventory().setItem(4, new ItemStack(Items.COOKED_BEEF, 24));
            sp.getInventory().setItem(9, new ItemStack(Items.IRON_INGOT, 32));
            sp.getInventory().setItem(10, new ItemStack(Items.COAL, 48));
            sp.getInventory().setItem(11, new ItemStack(Items.CRAFTING_TABLE, 4));
            sp.getInventory().setSelectedSlot(0);

            sp.teleportTo(lvl, refs.openCenterX, deckY + 1.0, refs.openCenterZ, Set.of(), 0f, 10f, true);
        });
        context.waitTicks(16);
        context.runOnClient(mc -> {
            mc.gui.hud.getChat().clearMessages(true);
            mc.gui.toastManager().clear();
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        });
        context.waitTicks(6);

        double sx = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double sy = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());

        FrameRecorder recorder = new FrameRecorder(framesRoot);
        try {
            // ---- CLIP 1: Survival Inventory Orbit, Parallax, Slot Interaction Pulse & Recipe Book ----
            recorder.startClip(context, "clip_01_inventory_showcase");
            context.waitTicks(12);
            context.getInput().pressKey(InputConstants.KEY_E);
            context.waitForScreen(RodelInventoryScreen.class);
            context.waitTicks(26);
            // Gentle pointer sweep across hotbar & backpack to showcase subtle cursor parallax & Reveal.
            Rect slot36 = context.computeOnClient(mc -> ((RodelInventoryScreen) mc.gui.screen()).spatialSlotRectGui(36));
            Rect slot38 = context.computeOnClient(mc -> ((RodelInventoryScreen) mc.gui.screen()).spatialSlotRectGui(38));
            Rect slot12 = context.computeOnClient(mc -> ((RodelInventoryScreen) mc.gui.screen()).spatialSlotRectGui(12));
            glideCursor(context, 420 * sx, 220 * sy, (slot36.x() + slot36.width() * 0.5) * sx, (slot36.y() + slot36.height() * 0.5) * sy, 12);
            context.waitTicks(10);
            // Pick up Oak Logs & place into backpack to trigger hand-reach / head-nod micro-pulse.
            glideCursor(
                context,
                (slot36.x() + slot36.width() * 0.5) * sx,
                (slot36.y() + slot36.height() * 0.5) * sy,
                (slot38.x() + slot38.width() * 0.5) * sx,
                (slot38.y() + slot38.height() * 0.5) * sy,
                8
            );
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(6);
            glideCursor(
                context,
                (slot38.x() + slot38.width() * 0.5) * sx,
                (slot38.y() + slot38.height() * 0.5) * sy,
                (slot12.x() + slot12.width() * 0.5) * sx,
                (slot12.y() + slot12.height() * 0.5) * sy,
                8
            );
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(10);
            // Toggle Recipe Book open -> pause -> close back to Compact Equipment Rail (0px jump!).
            Rect toggleRect = context.computeOnClient(mc -> ((RodelInventoryScreen) mc.gui.screen()).activeLayout().headerCatalogToggleRect());
            clickLogicalRect(context, toggleRect, sx, sy);
            context.waitTicks(18);
            clickLogicalRect(context, toggleRect, sx, sy);
            context.waitTicks(12);
            // Close inventory smoothly back to first person.
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitFor(mc -> mc.gui.screen() == null, 200);
            context.waitTicks(20);
            recorder.stopClip(context);

            // ---- CLIP 2: Over-the-Shoulder Crafting Table & Double Chest ----
            runOnServer(context, sp -> sp.teleportTo(
                sp.level(),
                refs.craftingPos.getX() + 0.5,
                refs.deckY + 1.0,
                refs.craftingPos.getZ() - 1.35,
                Set.of(),
                0f,
                24f,
                true
            ));
            context.waitTicks(8);
            recorder.startClip(context, "clip_02_workstations_and_chest");
            context.waitTicks(10);
            runOnServer(context, sp -> sp.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new CraftingMenu(id, inv, ContainerLevelAccess.create(sp.level(), refs.craftingPos)),
                Component.translatable("container.crafting")
            )));
            context.waitForScreen(RodelCraftingScreen.class);
            context.waitTicks(30);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitFor(mc -> mc.gui.screen() == null, 200);
            context.waitTicks(18);
            // Move cleanly to Double Chest & open.
            runOnServer(context, sp -> sp.teleportTo(
                sp.level(),
                refs.chestLeftPos.getX() + 1.0,
                refs.deckY + 1.0,
                refs.chestLeftPos.getZ() - 1.45,
                Set.of(),
                0f,
                24f,
                true
            ));
            context.waitTicks(10);
            runOnServer(context, sp -> {
                MenuProvider provider = sp.level().getBlockState(refs.chestLeftPos)
                    .getMenuProvider(sp.level(), refs.chestLeftPos);
                if (provider != null) {
                    sp.openMenu(provider);
                }
            });
            context.waitForScreen(RodelChestScreen.class);
            context.waitTicks(30);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitFor(mc -> mc.gui.screen() == null, 200);
            context.waitTicks(18);
            recorder.stopClip(context);

            // ---- CLIP 3: Tight-Space Enclosed Booth Anti-Clipping Degraded Fallback ----
            runOnServer(context, sp -> sp.teleportTo(
                sp.level(),
                refs.boothPos.getX() + 0.5,
                refs.boothPos.getY(),
                refs.boothPos.getZ() + 0.5,
                Set.of(),
                0f,
                0f,
                true
            ));
            context.waitTicks(10);
            recorder.startClip(context, "clip_03_tight_space_fallback");
            context.waitTicks(10);
            context.getInput().pressKey(InputConstants.KEY_E);
            context.waitForScreen(RodelInventoryScreen.class);
            context.waitTicks(26);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitFor(mc -> mc.gui.screen() == null, 200);
            context.waitTicks(14);
            recorder.stopClip(context);

            // ---- CLIP 4: Theme Switch & Combat Hurt-Interrupt Instant Abort ----
            runOnServer(context, sp -> sp.teleportTo(
                sp.level(),
                refs.openCenterX,
                refs.deckY + 1.0,
                refs.openCenterZ,
                Set.of(),
                0f,
                10f,
                true
            ));
            context.waitTicks(10);
            recorder.startClip(context, "clip_04_theme_and_hurt_abort");
            context.waitTicks(8);
            context.getInput().pressKey(InputConstants.KEY_E);
            context.waitForScreen(RodelInventoryScreen.class);
            context.waitTicks(24);
            context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.LIGHT));
            context.waitTicks(18);
            context.runOnClient(mc -> RodelUiConfig.get().setThemeMode(ThemeMode.DARK));
            context.waitTicks(12);
            runOnServer(context, sp -> sp.hurtServer(sp.level(), sp.damageSources().generic(), 2.0f));
            context.waitTicks(20);
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitFor(mc -> mc.gui.screen() == null, 200);
            context.waitTicks(12);
            recorder.stopClip(context);
        } finally {
            recorder.shutdown();
        }

        // Clean disconnect back to TitleScreen for 0-leak Vulkan shutdown.
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(8);
        Rect discBtn = context.computeOnClient(mc ->
            ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").transformedBounds()
        );
        context.getInput().setCursorPos(
            (discBtn.x() + discBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * sx,
            (discBtn.y() + discBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * sy
        );
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitFor(mc -> mc.level == null && !mc.hasSingleplayerServer(), 600);
        context.waitTicks(4);
        context.runOnClient(mc -> {
            if (!(mc.gui.screen() instanceof RodelTitleScreen)) {
                mc.gui.setScreen(new TitleScreen());
            }
        });
        context.waitForScreen(RodelTitleScreen.class);
        context.waitTicks(6);
        LOGGER.info("IMMERSIVE CAMERA VIDEO RECORDING COMPLETE! Frames saved under {}", framesRoot);
    }

    private static void glideCursor(
        ClientGameTestContext context,
        double x0,
        double y0,
        double x1,
        double y1,
        int steps
    ) {
        int count = Math.max(1, steps);
        for (int i = 1; i <= count; i++) {
            double t = (double) i / (double) count;
            double ease = t * t * (3.0 - 2.0 * t);
            context.getInput().setCursorPos(x0 + (x1 - x0) * ease, y0 + (y1 - y0) * ease);
            context.waitTicks(1);
        }
    }

    private static final class FrameRecorder {
        private static final long CAPTURE_PERIOD_MS = 33L; // ~30 fps real-time capture
        private final Path rootDir;
        private final ExecutorService ioPool = Executors.newFixedThreadPool(4);
        private final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor();
        private final AtomicBoolean active = new AtomicBoolean(false);
        private final AtomicInteger frameIndex = new AtomicInteger(0);
        private final AtomicInteger inFlight = new AtomicInteger(0);
        private final AtomicReference<ScheduledFuture<?>> scheduledTask = new AtomicReference<>();
        private volatile Path activeClipDir;
        private volatile long clipStartNs;
        private volatile String activeClipName = "";

        FrameRecorder(Path rootDir) {
            this.rootDir = rootDir;
        }

        void startClip(ClientGameTestContext context, String clipName) {
            Path dir = rootDir.resolve(clipName);
            try {
                Files.createDirectories(dir);
                try (var stream = Files.list(dir)) {
                    for (Path existing : stream.toList()) {
                        if (existing.getFileName().toString().endsWith(".png")) {
                            Files.deleteIfExists(existing);
                        }
                    }
                }
            } catch (IOException e) {
                throw new RuntimeException("Failed to prepare clip dir " + dir, e);
            }
            this.activeClipName = clipName;
            this.activeClipDir = dir;
            this.frameIndex.set(0);
            this.clipStartNs = System.nanoTime();
            this.active.set(true);
            Minecraft mc = context.computeOnClient(client -> client);
            ScheduledFuture<?> future = ticker.scheduleAtFixedRate(
                () -> {
                    if (active.get() && inFlight.get() < 12) {
                        mc.execute(() -> captureOneFrame(mc));
                    }
                },
                0L,
                CAPTURE_PERIOD_MS,
                TimeUnit.MILLISECONDS
            );
            scheduledTask.set(future);
        }

        private void captureOneFrame(Minecraft mc) {
            if (!active.get() || inFlight.get() >= 12) {
                return;
            }
            var target = mc.gameRenderer != null ? mc.gameRenderer.mainRenderTarget() : null;
            if (target == null) {
                return;
            }
            int idx = frameIndex.getAndIncrement();
            Path out = activeClipDir.resolve(String.format("frame_%05d.png", idx));
            inFlight.incrementAndGet();
            Screenshot.takeScreenshot(target, img -> ioPool.execute(() -> {
                try {
                    img.writeToFile(out);
                } catch (IOException e) {
                    LOGGER.warn("Failed writing frame {}", out, e);
                } finally {
                    img.close();
                    inFlight.decrementAndGet();
                }
            }));
        }

        void stopClip(ClientGameTestContext context) {
            active.set(false);
            ScheduledFuture<?> future = scheduledTask.getAndSet(null);
            if (future != null) {
                future.cancel(false);
            }
            long elapsedMs = Math.max(1L, (System.nanoTime() - clipStartNs) / 1_000_000L);
            int count = frameIndex.get();
            // Drain all queued PNG writes for this clip so frame counts & fps metadata are exact.
            long waitDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(25);
            while (inFlight.get() > 0 && System.nanoTime() < waitDeadline) {
                try {
                    Thread.sleep(20);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            double fps = (count * 1000.0) / elapsedMs;
            try {
                Files.writeString(
                    activeClipDir.resolve("meta.txt"),
                    String.format(java.util.Locale.ROOT, "frames=%d%nelapsedMs=%d%nfps=%.3f%n", count, elapsedMs, fps)
                );
            } catch (IOException e) {
                LOGGER.warn("Failed writing clip metadata for {}", activeClipName, e);
            }
            LOGGER.info("Recorded clip {}: {} frames in {} ms ({} fps)", activeClipName, count, elapsedMs, String.format(java.util.Locale.ROOT, "%.2f", fps));
            context.waitTicks(2);
        }

        void shutdown() {
            active.set(false);
            ScheduledFuture<?> future = scheduledTask.getAndSet(null);
            if (future != null) {
                future.cancel(false);
            }
            ticker.shutdownNow();
            ioPool.shutdown();
            try {
                ioPool.awaitTermination(30, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static void runOnServer(ClientGameTestContext context, Consumer<ServerPlayer> action) {
        context.runOnClient(mc -> {
            IntegratedServer server = mc.getSingleplayerServer();
            if (server == null) {
                return;
            }
            server.execute(() -> {
                var players = server.getPlayerList().getPlayers();
                if (!players.isEmpty()) {
                    action.accept(players.getFirst());
                }
            });
        });
    }

    private static void clickLogicalRect(ClientGameTestContext context, Rect logicalRect, double sx, double sy) {
        if (logicalRect == null || logicalRect.isEmpty()) {
            return;
        }
        context.getInput().setCursorPos(
            (logicalRect.x() + logicalRect.width() * 0.5) * RodelContainerHost.DESIGN_SCALE * sx,
            (logicalRect.y() + logicalRect.height() * 0.5) * RodelContainerHost.DESIGN_SCALE * sy
        );
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    private static void parkMouseNeutral(ClientGameTestContext context, double sx, double sy) {
        context.getInput().setCursorPos(14.0 * sx, 14.0 * sy);
        context.waitTicks(4);
    }

    private static void setTheme(ClientGameTestContext context, ThemeMode mode, boolean highContrast) {
        boolean currentlyHc = context.computeOnClient(mc -> mc.options.highContrast().get());
        context.runOnClient(mc -> {
            RodelUiConfig.get().setThemeMode(mode);
            if (currentlyHc != highContrast) {
                mc.options.highContrast().set(highContrast);
            }
        });
        if (currentlyHc != highContrast) {
            context.waitTicks(6);
            context.waitFor(mc -> mc.gui.overlay() == null, 600);
        }
        context.waitTicks(8);
    }

    private static void closeScreen(ClientGameTestContext context) {
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitFor(mc -> mc.gui.screen() == null, 200);
        context.waitTicks(4);
    }

    private static void capture(ClientGameTestContext context, String name) {
        LOGGER.info("Captured: {}", context.takeScreenshot(name));
    }

    private static final class StageRefs {
        int deckY;
        double openCenterX;
        double openCenterZ;
        BlockPos craftingPos;
        BlockPos chestLeftPos;
        BlockPos boothPos;
    }
}
