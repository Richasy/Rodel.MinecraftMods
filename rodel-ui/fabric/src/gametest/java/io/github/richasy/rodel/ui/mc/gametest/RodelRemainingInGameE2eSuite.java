package io.github.richasy.rodel.ui.mc.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.richasy.rodel.ui.core.scene.Rect;
import io.github.richasy.rodel.ui.core.theme.ThemeMode;
import io.github.richasy.rodel.ui.mc.adapter.RodelCreateWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelPauseScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelSelectWorldScreen;
import io.github.richasy.rodel.ui.mc.adapter.RodelTitleScreen;
import io.github.richasy.rodel.ui.mc.api.RodelScreen;
import io.github.richasy.rodel.ui.mc.config.RodelOverhaulConfig;
import io.github.richasy.rodel.ui.mc.config.RodelUiConfig;
import io.github.richasy.rodel.ui.mc.container.RodelInventoryScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelBookEditScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelBookSignScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelBookViewScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelCommandBlockEditScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelDebugOptionsScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelGameModeSwitcherScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelHangingSignEditScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelJigsawBlockEditScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelLecternScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelMinecartCommandBlockEditScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelSignEditScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelStructureBlockEditScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelTestBlockEditScreen;
import io.github.richasy.rodel.ui.mc.ingame.RodelTestInstanceBlockEditScreen;
import io.github.richasy.rodel.ui.screens.ingame.StructureBlockState;
import io.github.richasy.rodel.ui.screens.title.TitleLayoutVariant;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.debug.DebugOptionsScreen;
import net.minecraft.client.gui.screens.debug.GameModeSwitcherScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.inventory.BookSignScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.CommandBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.HangingSignEditScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.JigsawBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.MinecartCommandBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.client.gui.screens.inventory.StructureBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.TestBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.TestInstanceBlockEditScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.FrontAndTop;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.minecart.MinecartCommandBlock;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.block.entity.HangingSignBlockEntity;
import net.minecraft.world.level.block.entity.JigsawBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.entity.TestBlockEntity;
import net.minecraft.world.level.block.entity.TestInstanceBlockEntity;
import net.minecraft.world.level.block.state.properties.StructureMode;
import net.minecraft.world.level.block.state.properties.TestBlockMode;
import net.minecraft.world.level.levelgen.Heightmap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Focused dual-backend E2E ClientGameTest covering all 14 remaining in-game vanilla screens and
 * 2 edge overlays ({@code LoadingOverlay} &amp; {@code ClientBundleTooltip}) across Dark, Light,
 * and High-Contrast themes on both Vulkan 1.4 and OpenGL 3.3.
 */
final class RodelRemainingInGameE2eSuite {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelRemainingInGameE2eSuite");

    private RodelRemainingInGameE2eSuite() {}

    static void runRemainingInGameE2e(
        ClientGameTestContext context,
        double scaleX,
        double scaleY,
        String backendTag
    ) {
        String tag = backendTag.toLowerCase(java.util.Locale.ROOT);

        // 1. Enable all Group 1-4 feature toggles and launch a clean Creative singleplayer world.
        context.runOnClient(mc -> {
            RodelUiConfig cfg = RodelUiConfig.get();
            cfg.setThemeMode(ThemeMode.DARK);
            cfg.setStylizedBackdrop(true);
            cfg.setIngameHudEnabled(true);
            RodelOverhaulConfig ov = RodelOverhaulConfig.get();
            ov.setContainerScreensEnabled(true);
            ov.setDebugOverlaysEnabled(true);
            ov.setBooksAndSignsEnabled(true);
            ov.setTechnicalBlocksEnabled(true);
            ov.setEdgePolishEnabled(true);
            mc.options.highContrast().set(false);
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
        context.waitFor(mc -> mc.level != null && mc.gui.screen() == null && mc.gui.overlay() == null, 2400);
        context.waitTicks(18);

        final StageRefs refs = new StageRefs();

        // 2. Build an elevated daylight stone-brick platform with real lectern, signs, technical blocks, and bundles.
        runOnServer(context, sp -> {
            MinecraftServer server = sp.level().getServer();
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "time set 2400");
            server.getCommands().performPrefixedCommand(src, "weather clear 12000");
            server.getCommands().performPrefixedCommand(src, "gamerule doDaylightCycle false");
            server.getCommands().performPrefixedCommand(src, "gamerule doMobSpawning false");
            server.getCommands().performPrefixedCommand(src, "gamerule announceAdvancements false");
            sp.setGameMode(GameType.CREATIVE);

            ServerLevel lvl = sp.level();
            int bx = sp.getBlockX();
            int bz = sp.getBlockZ();
            int deckY = lvl.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) + 6;

            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    lvl.setBlockAndUpdate(new BlockPos(bx + dx, deckY, bz + dz), Blocks.STONE_BRICKS.defaultBlockState());
                    for (int dy = 1; dy <= 6; dy++) {
                        lvl.setBlockAndUpdate(new BlockPos(bx + dx, deckY + dy, bz + dz), Blocks.AIR.defaultBlockState());
                    }
                }
            }

            // Written book fixture for BookView + Lectern.
            refs.writtenBook = createSampleWrittenBook();
            refs.writableBook = createSampleWritableBook();

            // Lectern with written book.
            refs.lecternPos = new BlockPos(bx - 2, deckY + 1, bz - 2);
            lvl.setBlockAndUpdate(
                refs.lecternPos,
                Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.HAS_BOOK, true)
            );
            if (lvl.getBlockEntity(refs.lecternPos) instanceof LecternBlockEntity lectern) {
                lectern.setBook(refs.writtenBook.copy());
                lectern.setChanged();
            }
            lvl.getChunkSource().blockChanged(refs.lecternPos);

            // Cherry Standing Sign (Glowing text).
            refs.cherrySignPos = new BlockPos(bx - 1, deckY + 1, bz - 2);
            lvl.setBlockAndUpdate(refs.cherrySignPos, Blocks.CHERRY_SIGN.defaultBlockState());
            if (lvl.getBlockEntity(refs.cherrySignPos) instanceof SignBlockEntity sign) {
                SignText text = new SignText(
                    List.of(
                        Component.literal("Cherry Pavilion"),
                        Component.literal("樱花亭 · 东翼"),
                        Component.literal("Platform 02"),
                        Component.literal("Rodel UI 26.3")
                    ),
                    List.of(
                        Component.literal("Cherry Pavilion"),
                        Component.literal("樱花亭 · 东翼"),
                        Component.literal("Platform 02"),
                        Component.literal("Rodel UI 26.3")
                    ),
                    DyeColor.WHITE,
                    true
                );
                sign.setText(text, SignTextSlot.FRONT);
                sign.setAllowedPlayerEditor(sp.getUUID());
                sign.setChanged();
            }
            lvl.getChunkSource().blockChanged(refs.cherrySignPos);

            // Warped Hanging Sign.
            refs.warpedHangingPos = new BlockPos(bx, deckY + 2, bz - 2);
            lvl.setBlockAndUpdate(refs.warpedHangingPos.above(), Blocks.WARPED_PLANKS.defaultBlockState());
            lvl.setBlockAndUpdate(refs.warpedHangingPos, Blocks.WARPED_HANGING_SIGN.defaultBlockState());
            if (lvl.getBlockEntity(refs.warpedHangingPos) instanceof HangingSignBlockEntity hSign) {
                SignText text = new SignText(
                    List.of(
                        Component.literal("Nether Transit"),
                        Component.literal("诡异木廊道"),
                        Component.literal("Line B"),
                        Component.literal("")
                    ),
                    List.of(
                        Component.literal("Nether Transit"),
                        Component.literal("诡异木廊道"),
                        Component.literal("Line B"),
                        Component.literal("")
                    ),
                    DyeColor.CYAN,
                    true
                );
                hSign.setText(text, SignTextSlot.FRONT);
                hSign.setAllowedPlayerEditor(sp.getUUID());
                hSign.setChanged();
            }
            lvl.getChunkSource().blockChanged(refs.warpedHangingPos);

            // Repeating Command Block.
            refs.commandBlockPos = new BlockPos(bx + 1, deckY + 1, bz - 2);
            lvl.setBlockAndUpdate(refs.commandBlockPos, Blocks.REPEATING_COMMAND_BLOCK.defaultBlockState());
            if (lvl.getBlockEntity(refs.commandBlockPos) instanceof CommandBlockEntity cb) {
                cb.getCommandBlock().setCommand("/gamemode ");
                cb.getCommandBlock().setTrackOutput(true);
                cb.getCommandBlock().setLastOutput(Component.literal("[12:04:18] Set own game mode to Creative Mode"));
                cb.setAutomatic(true);
                cb.setChanged();
            }
            lvl.getChunkSource().blockChanged(refs.commandBlockPos);

            // Command Block Minecart.
            MinecartCommandBlock minecart = EntityTypes.COMMAND_BLOCK_MINECART.create(lvl, EntitySpawnReason.COMMAND);
            if (minecart != null) {
                minecart.setPos(bx + 2.5, deckY + 1.0, bz - 1.5);
                minecart.getCommandBlock().setCommand("/say Rodel Express arriving at Central Station");
                minecart.getCommandBlock().setTrackOutput(true);
                minecart.getCommandBlock().setLastOutput(Component.literal("[Rodel] Express ready"));
                minecart.getCommandBlock().onUpdated(lvl);
                lvl.addFreshEntity(minecart);
                refs.minecartId = minecart.getId();
            }

            // Structure Block.
            refs.structureBlockPos = new BlockPos(bx - 2, deckY + 1, bz);
            lvl.setBlockAndUpdate(refs.structureBlockPos, Blocks.STRUCTURE_BLOCK.defaultBlockState());
            if (lvl.getBlockEntity(refs.structureBlockPos) instanceof StructureBlockEntity sb) {
                sb.setMode(StructureMode.SAVE);
                sb.setStructureName("rodel:citadel_gate");
                sb.setStructurePos(new BlockPos(0, 1, 0));
                sb.setStructureSize(new Vec3i(16, 12, 16));
                sb.setRotation(Rotation.CLOCKWISE_90);
                sb.setShowBoundingBox(true);
                sb.setChanged();
            }
            lvl.getChunkSource().blockChanged(refs.structureBlockPos);

            // Jigsaw Block (vertical orientation so Joint Type segmented control shows).
            refs.jigsawBlockPos = new BlockPos(bx - 1, deckY + 1, bz);
            lvl.setBlockAndUpdate(
                refs.jigsawBlockPos,
                Blocks.JIGSAW.defaultBlockState().setValue(JigsawBlock.ORIENTATION, FrontAndTop.UP_NORTH)
            );
            if (lvl.getBlockEntity(refs.jigsawBlockPos) instanceof JigsawBlockEntity jb) {
                jb.setPool(ResourceKey.create(Registries.TEMPLATE_POOL, Identifier.withDefaultNamespace("village/plains/houses")));
                jb.setName(Identifier.withDefaultNamespace("building_entrance"));
                jb.setTarget(Identifier.withDefaultNamespace("street_connector"));
                jb.setFinalState("minecraft:stone_bricks");
                jb.setSelectionPriority(2);
                jb.setPlacementPriority(1);
                jb.setChanged();
            }
            lvl.getChunkSource().blockChanged(refs.jigsawBlockPos);

            // Test Block (FAIL mode showing message field).
            refs.testBlockPos = new BlockPos(bx, deckY + 1, bz);
            lvl.setBlockAndUpdate(refs.testBlockPos, Blocks.TEST_BLOCK.defaultBlockState());
            if (lvl.getBlockEntity(refs.testBlockPos) instanceof TestBlockEntity tb) {
                tb.setMode(TestBlockMode.FAIL);
                tb.setMessage("Expected comparator output power >= 8");
                tb.setChanged();
            }
            lvl.getChunkSource().blockChanged(refs.testBlockPos);

            // Test Instance Block.
            refs.testInstancePos = new BlockPos(bx + 1, deckY + 1, bz);
            lvl.setBlockAndUpdate(refs.testInstancePos, Blocks.TEST_INSTANCE_BLOCK.defaultBlockState());
            if (lvl.getBlockEntity(refs.testInstancePos) instanceof TestInstanceBlockEntity tib) {
                tib.set(new TestInstanceBlockEntity.Data(
                    Optional.of(ResourceKey.create(Registries.TEST_INSTANCE, Identifier.withDefaultNamespace("always_pass"))),
                    new Vec3i(5, 5, 5),
                    Rotation.NONE,
                    false,
                    TestInstanceBlockEntity.Status.CLEARED,
                    Optional.empty()
                ));
                tib.setChanged();
            }
            lvl.getChunkSource().blockChanged(refs.testInstancePos);

            // Populate hotbar slot 0 with a richly packed Bundle (13 entries -> surplus +N & full bar)
            // and hotbar slot 1 with an empty Bundle for ClientBundleTooltip verification.
            ItemStack populatedBundle = new ItemStack(Items.BUNDLE);
            List<ItemStackTemplate> bundleItems = List.of(
                ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.DIAMOND_SWORD, 1)),
                ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.GOLDEN_APPLE, 4)),
                ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.ENDER_PEARL, 4)),
                ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.EMERALD, 8)),
                ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.AMETHYST_SHARD, 6)),
                ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.COMPASS, 1)),
                ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.CLOCK, 1)),
                ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.SPYGLASS, 1)),
                ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.TORCH, 8)),
                ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.BOOK, 2)),
                ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.IRON_INGOT, 4)),
                ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.REDSTONE, 6)),
                ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.LAPIS_LAZULI, 6))
            );
            BundleContents.Mutable mutable = new BundleContents(bundleItems).asMutable();
            mutable.toggleSelectedItem(0);
            populatedBundle.set(DataComponents.BUNDLE_CONTENTS, mutable.toImmutable());

            ItemStack emptyBundle = new ItemStack(Items.BUNDLE);
            emptyBundle.set(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY);

            sp.getInventory().setItem(0, populatedBundle);
            sp.getInventory().setItem(1, emptyBundle);
            sp.getInventory().setItem(2, refs.writableBook.copy());
            sp.getInventory().setSelectedSlot(2);
            sp.containerMenu.broadcastChanges();

            sp.teleportTo(bx + 0.5, deckY + 1.0, bz + 2.5);
            sp.setYRot(180f);
            sp.setXRot(12f);
        });
        context.waitTicks(20);

        // =========================================================================
        // GROUP 1: F3 QUICK OVERLAYS (GameModeSwitcher + DebugOptions)
        // =========================================================================
        parkMouse(context, curScaleX, curScaleY);
        context.runOnClient(mc -> mc.gui.setScreen(new GameModeSwitcherScreen()));
        context.waitForScreen(RodelGameModeSwitcherScreen.class);
        context.waitTicks(8);
        capture(context, "rem_" + tag + "_01_gamemode_dark");

        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "rem_" + tag + "_02_gamemode_light");

        setTheme(context, ThemeMode.HIGH_CONTRAST, true);
        capture(context, "rem_" + tag + "_03_gamemode_hc");

        setTheme(context, ThemeMode.DARK, false);
        context.runOnClient(mc -> mc.gui.setScreen(null));
        context.waitTicks(5);

        context.runOnClient(mc -> mc.gui.setScreen(new DebugOptionsScreen()));
        context.waitForScreen(RodelDebugOptionsScreen.class);
        context.waitTicks(10);
        capture(context, "rem_" + tag + "_04_debug_options_dark");

        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "rem_" + tag + "_05_debug_options_light");

        setTheme(context, ThemeMode.HIGH_CONTRAST, true);
        capture(context, "rem_" + tag + "_06_debug_options_hc");

        setTheme(context, ThemeMode.DARK, false);
        closeScreen(context);

        // =========================================================================
        // GROUP 2: BOOKS, LECTERN & SIGNS
        // =========================================================================
        // 2a. BookViewScreen
        context.runOnClient(mc -> mc.gui.setScreen(new BookViewScreen(BookViewScreen.BookAccess.fromItem(refs.writtenBook))));
        context.waitForScreen(RodelBookViewScreen.class);
        context.waitTicks(8);
        capture(context, "rem_" + tag + "_07_book_view_dark");

        context.runOnClient(mc -> {
            if (mc.gui.screen() instanceof RodelBookViewScreen bv) {
                bv.setPage(1);
            }
        });
        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "rem_" + tag + "_08_book_view_light");

        setTheme(context, ThemeMode.HIGH_CONTRAST, true);
        capture(context, "rem_" + tag + "_09_book_view_hc");

        setTheme(context, ThemeMode.DARK, false);
        closeScreen(context);

        // 2b. LecternScreen (opened via real server block entity menu!)
        runOnServer(context, sp -> {
            MenuProvider mp = sp.level().getBlockState(refs.lecternPos).getMenuProvider(sp.level(), refs.lecternPos);
            if (mp != null) {
                sp.openMenu(mp);
            }
        });
        context.waitForScreen(RodelLecternScreen.class);
        context.waitTicks(10);
        capture(context, "rem_" + tag + "_10_lectern_dark");

        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "rem_" + tag + "_11_lectern_light");

        setTheme(context, ThemeMode.DARK, false);
        closeScreen(context);

        // 2c. BookEditScreen -> BookSignScreen
        context.runOnClient(mc -> {
            WritableBookContent content = refs.writableBook.getOrDefault(DataComponents.WRITABLE_BOOK_CONTENT, WritableBookContent.EMPTY);
            mc.gui.setScreen(new BookEditScreen(mc.player, refs.writableBook.copy(), InteractionHand.MAIN_HAND, content));
        });
        context.waitForScreen(RodelBookEditScreen.class);
        context.waitTicks(8);
        capture(context, "rem_" + tag + "_12_book_edit_dark");

        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "rem_" + tag + "_13_book_edit_light");

        setTheme(context, ThemeMode.DARK, false);
        context.runOnClient(mc -> {
            if (mc.gui.screen() instanceof RodelBookEditScreen edit) {
                mc.gui.setScreen(new BookSignScreen(edit, mc.player, InteractionHand.MAIN_HAND, List.of("Page one content.", "Page two notes.")));
            }
        });
        context.waitForScreen(RodelBookSignScreen.class);
        context.waitTicks(8);
        context.runOnClient(mc -> {
            if (mc.gui.screen() instanceof RodelBookSignScreen sign) {
                for (char ch : "Rodel Codex".toCharArray()) {
                    sign.charTyped(new net.minecraft.client.input.CharacterEvent(ch));
                }
            }
        });
        context.waitTicks(4);
        capture(context, "rem_" + tag + "_14_book_sign_dark");

        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "rem_" + tag + "_15_book_sign_light");

        setTheme(context, ThemeMode.DARK, false);
        // Pressing Escape on BookSignScreen returns cleanly to BookEditScreen (exact vanilla Cancel flow).
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelBookEditScreen.class);
        context.waitTicks(4);
        closeScreen(context);

        // 2d. SignEditScreen (Cherry glowing) & HangingSignEditScreen (Warped)
        context.runOnClient(mc -> {
            if (mc.level != null && mc.level.getBlockEntity(refs.cherrySignPos) instanceof SignBlockEntity sbe) {
                mc.gui.setScreen(new SignEditScreen(sbe, SignTextSlot.FRONT, false));
            }
        });
        context.waitForScreen(RodelSignEditScreen.class);
        context.waitTicks(8);
        capture(context, "rem_" + tag + "_16_sign_cherry_dark");

        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "rem_" + tag + "_17_sign_cherry_light");

        setTheme(context, ThemeMode.DARK, false);
        closeScreen(context);

        context.runOnClient(mc -> {
            if (mc.level != null && mc.level.getBlockEntity(refs.warpedHangingPos) instanceof SignBlockEntity sbe) {
                mc.gui.setScreen(new HangingSignEditScreen(sbe, SignTextSlot.FRONT, false));
            }
        });
        context.waitForScreen(RodelHangingSignEditScreen.class);
        context.waitTicks(8);
        capture(context, "rem_" + tag + "_18_hanging_sign_warped_dark");

        setTheme(context, ThemeMode.HIGH_CONTRAST, true);
        capture(context, "rem_" + tag + "_19_hanging_sign_hc");

        setTheme(context, ThemeMode.DARK, false);
        closeScreen(context);

        // =========================================================================
        // GROUP 3: CREATIVE & MAPMAKER TECHNICAL BLOCKS
        // =========================================================================
        // 3a. CommandBlockEditScreen (with live Brigadier suggestions!)
        context.runOnClient(mc -> {
            if (mc.level != null && mc.level.getBlockEntity(refs.commandBlockPos) instanceof CommandBlockEntity cbe) {
                mc.gui.setScreen(new CommandBlockEditScreen(cbe));
            }
        });
        context.waitForScreen(RodelCommandBlockEditScreen.class);
        // Trigger real server-to-client CommandBlockEntity NBT sync -> RodelCommandBlockEditScreen.updateGui().
        runOnServer(context, sp -> {
            if (sp.level().getBlockEntity(refs.commandBlockPos) instanceof CommandBlockEntity cb) {
                sp.openCommandBlock(cb);
            }
        });
        context.waitTicks(10);
        capture(context, "rem_" + tag + "_20_command_block_dark");

        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "rem_" + tag + "_21_command_block_light");

        setTheme(context, ThemeMode.HIGH_CONTRAST, true);
        capture(context, "rem_" + tag + "_22_command_block_hc");

        setTheme(context, ThemeMode.DARK, false);
        closeScreen(context);

        // 3b. MinecartCommandBlockEditScreen
        context.runOnClient(mc -> {
            if (mc.level != null && mc.level.getEntity(refs.minecartId) instanceof MinecartCommandBlock mcb) {
                mc.gui.setScreen(new MinecartCommandBlockEditScreen(mcb));
            }
        });
        context.waitForScreen(RodelMinecartCommandBlockEditScreen.class);
        context.waitTicks(8);
        capture(context, "rem_" + tag + "_23_minecart_cmd_dark");
        closeScreen(context);

        // 3c. StructureBlockEditScreen (Save + Load)
        context.runOnClient(mc -> {
            if (mc.level != null && mc.level.getBlockEntity(refs.structureBlockPos) instanceof StructureBlockEntity sbe) {
                mc.gui.setScreen(new StructureBlockEditScreen(sbe));
            }
        });
        context.waitForScreen(RodelStructureBlockEditScreen.class);
        context.waitTicks(8);
        capture(context, "rem_" + tag + "_24_structure_save_dark");

        context.runOnClient(mc -> {
            if (mc.gui.screen() instanceof RodelStructureBlockEditScreen ss && ss.state() != null) {
                ss.state().setMode(StructureBlockState.Mode.LOAD);
                ss.resize(ss.width, ss.height);
            }
        });
        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "rem_" + tag + "_25_structure_load_light");

        setTheme(context, ThemeMode.DARK, false);
        closeScreen(context);

        // 3d. JigsawBlockEditScreen
        context.runOnClient(mc -> {
            if (mc.level != null && mc.level.getBlockEntity(refs.jigsawBlockPos) instanceof JigsawBlockEntity jbe) {
                mc.gui.setScreen(new JigsawBlockEditScreen(jbe));
            }
        });
        context.waitForScreen(RodelJigsawBlockEditScreen.class);
        context.waitTicks(8);
        capture(context, "rem_" + tag + "_26_jigsaw_dark");

        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "rem_" + tag + "_27_jigsaw_light");

        setTheme(context, ThemeMode.DARK, false);
        closeScreen(context);

        // 3e. TestBlockEditScreen
        context.runOnClient(mc -> {
            if (mc.level != null && mc.level.getBlockEntity(refs.testBlockPos) instanceof TestBlockEntity tbe) {
                mc.gui.setScreen(new TestBlockEditScreen(tbe));
            }
        });
        context.waitForScreen(RodelTestBlockEditScreen.class);
        context.waitTicks(8);
        capture(context, "rem_" + tag + "_28_test_block_dark");

        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "rem_" + tag + "_29_test_block_light");

        setTheme(context, ThemeMode.DARK, false);
        closeScreen(context);

        // 3f. TestInstanceBlockEditScreen
        context.runOnClient(mc -> {
            if (mc.level != null && mc.level.getBlockEntity(refs.testInstancePos) instanceof TestInstanceBlockEntity tibe) {
                mc.gui.setScreen(new TestInstanceBlockEditScreen(tibe));
            }
        });
        context.waitForScreen(RodelTestInstanceBlockEditScreen.class);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            if (mc.gui.screen() instanceof RodelTestInstanceBlockEditScreen screen) {
                screen.setStatus(
                    Component.literal("Structure minecraft:always_pass ready (5x5x5)\nAll assertions registered."),
                    Optional.of(new Vec3i(5, 5, 5))
                );
            }
        });
        context.waitTicks(4);
        capture(context, "rem_" + tag + "_30_test_instance_dark");

        setTheme(context, ThemeMode.HIGH_CONTRAST, true);
        capture(context, "rem_" + tag + "_31_test_instance_hc");

        setTheme(context, ThemeMode.DARK, false);
        closeScreen(context);

        // =========================================================================
        // GROUP 4: EDGE POLISH FINALE (ClientBundleTooltip + LoadingOverlay)
        // =========================================================================
        // 4a. ClientBundleTooltip inside RodelInventoryScreen (populated + empty bundle)
        runOnServer(context, sp -> sp.setGameMode(GameType.SURVIVAL));
        context.waitTicks(6);
        context.runOnClient(mc -> mc.gui.setScreen(new InventoryScreen(mc.player)));
        context.waitForScreen(RodelInventoryScreen.class);
        context.waitTicks(10);

        // Hotbar slot 0 is InventoryMenu slot 36 (populated bundle).
        // BundleContents.selectedItem is client-transient, so select index 0 on the client stack
        // to exercise both the highlighted 0px socket crown bar and the floating selected-item tooltip.
        context.runOnClient(mc -> {
            if (mc.player != null) {
                ItemStack clientBundle = mc.player.inventoryMenu.getSlot(36).getItem();
                if (!clientBundle.isEmpty()) {
                    BundleItem.toggleSelectedItem(clientBundle, 0);
                }
            }
        });
        Rect bundleSlot0 = context.computeOnClient(mc -> ((RodelInventoryScreen) mc.gui.screen()).spatialSlotRectGui(36));
        if (bundleSlot0 != null && !bundleSlot0.isEmpty()) {
            context.getInput().setCursorPos(
                (bundleSlot0.x() + bundleSlot0.width() * 0.5) * curScaleX,
                (bundleSlot0.y() + bundleSlot0.height() * 0.5) * curScaleY
            );
            context.waitTicks(8);
            capture(context, "rem_" + tag + "_32_bundle_populated_dark");

            setTheme(context, ThemeMode.LIGHT, false);
            capture(context, "rem_" + tag + "_33_bundle_populated_light");

            setTheme(context, ThemeMode.HIGH_CONTRAST, true);
            capture(context, "rem_" + tag + "_34_bundle_populated_hc");
        }

        // Hotbar slot 1 is InventoryMenu slot 37 (empty bundle).
        setTheme(context, ThemeMode.DARK, false);
        Rect bundleSlot1 = context.computeOnClient(mc -> ((RodelInventoryScreen) mc.gui.screen()).spatialSlotRectGui(37));
        if (bundleSlot1 != null && !bundleSlot1.isEmpty()) {
            context.getInput().setCursorPos(
                (bundleSlot1.x() + bundleSlot1.width() * 0.5) * curScaleX,
                (bundleSlot1.y() + bundleSlot1.height() * 0.5) * curScaleY
            );
            context.waitTicks(8);
            capture(context, "rem_" + tag + "_35_bundle_empty_dark");
        }
        closeScreen(context);

        // 4b. LoadingOverlay across Dark, Light, and High-Contrast themes (deterministic progress 68%).
        ReloadInstance heldReload = new ReloadInstance() {
            private final CompletableFuture<Void> pending = new CompletableFuture<>();

            @Override
            public CompletableFuture<?> done() {
                return pending;
            }

            @Override
            public float getActualProgress() {
                return 0.68F;
            }

            @Override
            public boolean isDone() {
                return false;
            }

            @Override
            public void checkExceptions() {}
        };
        context.runOnClient(mc -> mc.gui.setOverlay(new LoadingOverlay(mc, heldReload, err -> {}, false)));
        context.waitTicks(18);
        capture(context, "rem_" + tag + "_36_loading_overlay_dark");

        setTheme(context, ThemeMode.LIGHT, false);
        context.waitTicks(10);
        capture(context, "rem_" + tag + "_37_loading_overlay_light");

        context.runOnClient(mc -> mc.gui.setOverlay(null));
        setTheme(context, ThemeMode.HIGH_CONTRAST, true);
        context.runOnClient(mc -> mc.gui.setOverlay(new LoadingOverlay(mc, heldReload, err -> {}, false)));
        context.waitTicks(10);
        capture(context, "rem_" + tag + "_38_loading_overlay_hc");

        context.runOnClient(mc -> mc.gui.setOverlay(null));
        setTheme(context, ThemeMode.DARK, false);

        // Clean disconnect back to TitleScreen so Vulkan destroys all world/UI resources with 0 leaks.
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(RodelPauseScreen.class);
        context.waitTicks(8);
        Rect discBtn = context.computeOnClient(mc ->
            ((RodelPauseScreen) mc.gui.screen()).uiRoot().findById("pause-disconnect").transformedBounds()
        );
        context.getInput().setCursorPos(
            (discBtn.x() + discBtn.width() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleX,
            (discBtn.y() + discBtn.height() * 0.5) * RodelTitleScreen.DESIGN_SCALE * curScaleY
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
        LOGGER.info("REMAINING 14 IN-GAME SCREENS + 2 EDGE OVERLAYS E2E ({}) PASSED!", backendTag);
    }

    private static ItemStack createSampleWrittenBook() {
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        Component page1 = Component.empty()
            .append(Component.literal("Rodel Architectural Folio\n\n").withStyle(ChatFormatting.BOLD, ChatFormatting.DARK_AQUA))
            .append(Component.literal("Every in-game sheet pairs neutral porcelain clarity with 0px sharp bevels.\n\n"))
            .append(Component.literal("→ Jump to Page 2")
                .withStyle(Style.EMPTY
                    .withColor(ChatFormatting.BLUE)
                    .withUnderlined(true)
                    .withClickEvent(new ClickEvent.ChangePage(2))));
        Component page2 = Component.empty()
            .append(Component.literal("Chapter II · 工艺记录\n\n").withStyle(ChatFormatting.BOLD, ChatFormatting.GOLD))
            .append(Component.literal("FreeType 2 MiSans glyphs stay crisp at every DPI across Vulkan 1.4 and OpenGL 3.3."));
        WrittenBookContent content = new WrittenBookContent(
            Filterable.passThrough("Rodel Field Manual"),
            "Architect",
            0,
            List.of(Filterable.passThrough(page1), Filterable.passThrough(page2)),
            true
        );
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT, content);
        return stack;
    }

    private static ItemStack createSampleWritableBook() {
        ItemStack stack = new ItemStack(Items.WRITABLE_BOOK);
        WritableBookContent content = new WritableBookContent(List.of(
            Filterable.passThrough("Field Notes — Day 14\n\nConstructed the north bridge arch using deep slate and oak timber.\n中文排版与多行折行测试正常。"),
            Filterable.passThrough("Materials needed:\n- Stone Bricks x128\n- Cherry Planks x64")
        ));
        stack.set(DataComponents.WRITABLE_BOOK_CONTENT, content);
        return stack;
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

    private static void parkMouse(ClientGameTestContext context, double sx, double sy) {
        context.getInput().setCursorPos(14.0 * sx, 14.0 * sy);
        context.waitTicks(4);
    }

    private static void closeScreen(ClientGameTestContext context) {
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
        // Command block screens consume the first Escape to dismiss an open Brigadier suggestions popup.
        boolean stillOpen = context.computeOnClient(mc -> mc.gui.screen() != null);
        if (stillOpen) {
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        }
        context.waitFor(mc -> mc.gui.screen() == null, 200);
        context.waitTicks(5);
    }

    private static void capture(ClientGameTestContext context, String name) {
        LOGGER.info("Captured: {}", context.takeScreenshot(name));
    }

    private static final class StageRefs {
        ItemStack writtenBook = ItemStack.EMPTY;
        ItemStack writableBook = ItemStack.EMPTY;
        BlockPos lecternPos;
        BlockPos cherrySignPos;
        BlockPos warpedHangingPos;
        BlockPos commandBlockPos;
        int minecartId;
        BlockPos structureBlockPos;
        BlockPos jigsawBlockPos;
        BlockPos testBlockPos;
        BlockPos testInstancePos;
    }
}
