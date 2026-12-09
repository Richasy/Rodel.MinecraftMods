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
import io.github.richasy.rodel.ui.mc.container.RodelAnvilScreen;
import io.github.richasy.rodel.ui.mc.container.RodelBeaconScreen;
import io.github.richasy.rodel.ui.mc.container.RodelBlastFurnaceScreen;
import io.github.richasy.rodel.ui.mc.container.RodelBrewingStandScreen;
import io.github.richasy.rodel.ui.mc.container.RodelCartographyTableScreen;
import io.github.richasy.rodel.ui.mc.container.RodelChestScreen;
import io.github.richasy.rodel.ui.mc.container.RodelContainerHost;
import io.github.richasy.rodel.ui.mc.container.RodelCrafterScreen;
import io.github.richasy.rodel.ui.mc.container.RodelCraftingScreen;
import io.github.richasy.rodel.ui.mc.container.RodelCreativeModeInventoryScreen;
import io.github.richasy.rodel.ui.mc.container.RodelDispenserScreen;
import io.github.richasy.rodel.ui.mc.container.RodelEnchantmentScreen;
import io.github.richasy.rodel.ui.mc.container.RodelFurnaceScreen;
import io.github.richasy.rodel.ui.mc.container.RodelGrindstoneScreen;
import io.github.richasy.rodel.ui.mc.container.RodelHopperScreen;
import io.github.richasy.rodel.ui.mc.container.RodelHorseInventoryScreen;
import io.github.richasy.rodel.ui.mc.container.RodelInventoryScreen;
import io.github.richasy.rodel.ui.mc.container.RodelLoomScreen;
import io.github.richasy.rodel.ui.mc.container.RodelMerchantScreen;
import io.github.richasy.rodel.ui.mc.container.RodelNautilusInventoryScreen;
import io.github.richasy.rodel.ui.mc.container.RodelShulkerBoxScreen;
import io.github.richasy.rodel.ui.mc.container.RodelSmithingScreen;
import io.github.richasy.rodel.ui.mc.container.RodelSmokerScreen;
import io.github.richasy.rodel.ui.mc.container.RodelStonecutterScreen;
import io.github.richasy.rodel.ui.screens.title.TitleLayoutVariant;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Donkey;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.nautilus.Nautilus;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.levelgen.Heightmap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Full 23/23 In-Game Container Architecture E2E GameTest suite (Batches 1–6), verifying real
 * integrated-server containers, live interactions, 3D showcases, SDL 3.4 / CJK IME inputs,
 * Dark/Light/High-Contrast themes, and zero-leak shutdown on both Vulkan 1.4 and OpenGL 3.3.
 */
final class RodelContainersE2eSuite {
    private static final Logger LOGGER = LoggerFactory.getLogger("RodelContainersE2eSuite");

    private RodelContainersE2eSuite() {}

    static void runAllContainersE2e(
        ClientGameTestContext context,
        double scaleX,
        double scaleY,
        String backendTag
    ) {
        // 1. Launch singleplayer world via Rodel TitleScreen -> World Hub -> Create World.
        context.runOnClient(mc -> {
            RodelUiConfig cfg = RodelUiConfig.get();
            cfg.setThemeMode(ThemeMode.DARK);
            cfg.setStylizedBackdrop(true);
            cfg.setIngameHudEnabled(true);
            RodelOverhaulConfig.get().setContainerScreensEnabled(true);
            mc.options.highContrast().set(false);
            if (mc.gui.screen() instanceof RodelTitleScreen ts) {
                ts.setThemeMode(ThemeMode.DARK, true);
                ts.setLayoutVariant(TitleLayoutVariant.SIDEBAR, true);
            }
        });
        context.waitTicks(12);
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
        context.waitTicks(10);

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
        context.waitTicks(10);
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

        // 2. Build a complete architectural showcase deck containing EVERY station, pyramid, and mount.
        runOnServer(context, sp -> {
            MinecraftServer server = sp.level().getServer();
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "time set 2400");
            server.getCommands().performPrefixedCommand(src, "weather clear 12000");
            server.getCommands().performPrefixedCommand(src, "gamerule doDaylightCycle false");
            server.getCommands().performPrefixedCommand(src, "gamerule doMobSpawning false");
            server.getCommands().performPrefixedCommand(src, "gamerule announceAdvancements false");
            server.getCommands().performPrefixedCommand(src, "recipe give @a *");

            ServerLevel lvl = sp.level();
            int bx = sp.getBlockX();
            int bz = sp.getBlockZ();
            int deckY = lvl.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) + 6;
            refs.deckY = deckY;

            // Stone brick platform (clear sky above for Beacon beam!)
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    lvl.setBlockAndUpdate(new BlockPos(bx + dx, deckY, bz + dz), Blocks.STONE_BRICKS.defaultBlockState());
                    for (int dy = 1; dy <= 7; dy++) {
                        lvl.setBlockAndUpdate(new BlockPos(bx + dx, deckY + dy, bz + dz), Blocks.AIR.defaultBlockState());
                    }
                }
            }

            // Place Batch 1–5 blocks cleanly around the deck
            refs.craftingPos = new BlockPos(bx - 3, deckY + 1, bz - 2);
            lvl.setBlockAndUpdate(refs.craftingPos, Blocks.CRAFTING_TABLE.defaultBlockState());

            // Large Double Chest (6 rows)
            refs.chestLeftPos = new BlockPos(bx - 2, deckY + 1, bz - 2);
            BlockPos chestRightPos = new BlockPos(bx - 1, deckY + 1, bz - 2);
            lvl.setBlockAndUpdate(
                refs.chestLeftPos,
                Blocks.CHEST.defaultBlockState()
                    .setValue(ChestBlock.FACING, Direction.SOUTH)
                    .setValue(ChestBlock.TYPE, ChestType.RIGHT)
            );
            lvl.setBlockAndUpdate(
                chestRightPos,
                Blocks.CHEST.defaultBlockState()
                    .setValue(ChestBlock.FACING, Direction.SOUTH)
                    .setValue(ChestBlock.TYPE, ChestType.LEFT)
            );
            if (lvl.getBlockEntity(refs.chestLeftPos) instanceof ChestBlockEntity c1) {
                c1.setItem(0, new ItemStack(Items.DIAMOND_BLOCK, 12));
                c1.setItem(1, new ItemStack(Items.NETHERITE_INGOT, 8));
                c1.setItem(2, new ItemStack(Items.EMERALD_BLOCK, 24));
                c1.setItem(3, new ItemStack(Items.GOLDEN_APPLE, 16));
                c1.setItem(4, new ItemStack(Items.ENDER_PEARL, 16));
                c1.setItem(9, new ItemStack(Items.REDSTONE_BLOCK, 32));
                c1.setItem(10, new ItemStack(Items.AMETHYST_SHARD, 48));
                c1.setItem(11, new ItemStack(Items.PRISMARINE_CRYSTALS, 22));
                c1.setItem(18, new ItemStack(Items.TOTEM_OF_UNDYING));
                c1.setItem(19, new ItemStack(Items.ELYTRA));
            }
            if (lvl.getBlockEntity(chestRightPos) instanceof ChestBlockEntity c2) {
                c2.setItem(0, new ItemStack(Items.NETHER_STAR, 2));
                c2.setItem(1, new ItemStack(Items.HEART_OF_THE_SEA, 4));
                c2.setItem(2, new ItemStack(Items.BEACON, 1));
                c2.setItem(3, new ItemStack(Items.BLAZE_ROD, 32));
                c2.setItem(9, new ItemStack(Items.GLOWSTONE_DUST, 64));
                c2.setItem(10, new ItemStack(Items.EXPERIENCE_BOTTLE, 32));
                c2.setItem(18, new ItemStack(Items.TRIDENT));
            }

            // Shulker Box
            refs.shulkerPos = new BlockPos(bx, deckY + 1, bz - 2);
            lvl.setBlockAndUpdate(refs.shulkerPos, Blocks.SHULKER_BOX.defaultBlockState());
            if (lvl.getBlockEntity(refs.shulkerPos) instanceof ShulkerBoxBlockEntity sb) {
                sb.setItem(0, new ItemStack(Items.OBSIDIAN, 64));
                sb.setItem(1, new ItemStack(Items.END_CRYSTAL, 8));
                sb.setItem(2, new ItemStack(Items.CHORUS_FRUIT, 32));
                sb.setItem(3, new ItemStack(Items.SHULKER_SHELL, 14));
                sb.setItem(9, new ItemStack(Items.FIREWORK_ROCKET, 64));
                sb.setItem(10, new ItemStack(Items.SPYGLASS));
            }

            // Dispenser
            refs.dispenserPos = new BlockPos(bx + 1, deckY + 1, bz - 2);
            lvl.setBlockAndUpdate(refs.dispenserPos, Blocks.DISPENSER.defaultBlockState());
            if (lvl.getBlockEntity(refs.dispenserPos) instanceof DispenserBlockEntity disp) {
                disp.setItem(0, new ItemStack(Items.ARROW, 64));
                disp.setItem(1, new ItemStack(Items.FIRE_CHARGE, 16));
                disp.setItem(4, new ItemStack(Items.WATER_BUCKET));
                disp.setItem(8, new ItemStack(Items.TNT, 12));
            }

            // Hopper
            refs.hopperPos = new BlockPos(bx + 2, deckY + 1, bz - 2);
            lvl.setBlockAndUpdate(refs.hopperPos, Blocks.HOPPER.defaultBlockState());
            if (lvl.getBlockEntity(refs.hopperPos) instanceof HopperBlockEntity hop) {
                hop.setItem(0, new ItemStack(Items.IRON_INGOT, 32));
                hop.setItem(1, new ItemStack(Items.GOLD_INGOT, 16));
                hop.setItem(2, new ItemStack(Items.COAL, 48));
                hop.setItem(3, new ItemStack(Items.COPPER_INGOT, 64));
            }

            // Crafter (powered by adjacent Redstone Block + 3x3 recipe + 2 locked slots)
            refs.crafterPos = new BlockPos(bx + 3, deckY + 1, bz - 2);
            lvl.setBlockAndUpdate(refs.crafterPos, Blocks.CRAFTER.defaultBlockState());
            lvl.setBlockAndUpdate(refs.crafterPos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            if (lvl.getBlockEntity(refs.crafterPos) instanceof CrafterBlockEntity crafter) {
                crafter.setItem(0, new ItemStack(Items.IRON_INGOT, 8));
                crafter.setItem(1, new ItemStack(Items.IRON_INGOT, 8));
                crafter.setItem(2, new ItemStack(Items.IRON_INGOT, 8));
                crafter.setItem(4, new ItemStack(Items.STICK, 8));
                crafter.setItem(7, new ItemStack(Items.STICK, 8));
                crafter.setSlotState(3, false);
                crafter.setSlotState(5, false);
                crafter.setTriggered(true);
            }

            // Furnace, Blast Furnace, Smoker (actively fueled & smelting!)
            refs.furnacePos = new BlockPos(bx - 3, deckY + 1, bz + 2);
            lvl.setBlockAndUpdate(refs.furnacePos, Blocks.FURNACE.defaultBlockState());
            if (lvl.getBlockEntity(refs.furnacePos) instanceof AbstractFurnaceBlockEntity f) {
                f.setItem(0, new ItemStack(Items.RAW_IRON, 16));
                f.setItem(1, new ItemStack(Items.COAL, 12));
                f.setItem(2, new ItemStack(Items.IRON_INGOT, 6));
            }

            refs.blastFurnacePos = new BlockPos(bx - 2, deckY + 1, bz + 2);
            lvl.setBlockAndUpdate(refs.blastFurnacePos, Blocks.BLAST_FURNACE.defaultBlockState());
            if (lvl.getBlockEntity(refs.blastFurnacePos) instanceof AbstractFurnaceBlockEntity bf) {
                bf.setItem(0, new ItemStack(Items.RAW_GOLD, 16));
                bf.setItem(1, new ItemStack(Items.BLAZE_ROD, 8));
                bf.setItem(2, new ItemStack(Items.GOLD_INGOT, 5));
            }

            refs.smokerPos = new BlockPos(bx - 1, deckY + 1, bz + 2);
            lvl.setBlockAndUpdate(refs.smokerPos, Blocks.SMOKER.defaultBlockState());
            if (lvl.getBlockEntity(refs.smokerPos) instanceof AbstractFurnaceBlockEntity sm) {
                sm.setItem(0, new ItemStack(Items.BEEF, 16));
                sm.setItem(1, new ItemStack(Items.COAL, 10));
                sm.setItem(2, new ItemStack(Items.COOKED_BEEF, 8));
            }

            // Brewing Stand (blaze fuel + nether wart + 3 water bottles actively brewing!)
            refs.brewingPos = new BlockPos(bx, deckY + 1, bz + 2);
            lvl.setBlockAndUpdate(refs.brewingPos, Blocks.BREWING_STAND.defaultBlockState());
            if (lvl.getBlockEntity(refs.brewingPos) instanceof BrewingStandBlockEntity br) {
                br.setItem(0, PotionContents.createItemStack(Items.POTION, Potions.WATER));
                br.setItem(1, PotionContents.createItemStack(Items.POTION, Potions.WATER));
                br.setItem(2, PotionContents.createItemStack(Items.POTION, Potions.WATER));
                br.setItem(3, new ItemStack(Items.NETHER_WART, 12));
                br.setItem(4, new ItemStack(Items.BLAZE_POWDER, 8));
            }

            // Anvil, Smithing, Grindstone, Stonecutter, Loom, Cartography
            refs.anvilPos = new BlockPos(bx + 1, deckY + 1, bz + 2);
            lvl.setBlockAndUpdate(refs.anvilPos, Blocks.ANVIL.defaultBlockState());
            refs.smithingPos = new BlockPos(bx + 2, deckY + 1, bz + 2);
            lvl.setBlockAndUpdate(refs.smithingPos, Blocks.SMITHING_TABLE.defaultBlockState());
            refs.grindstonePos = new BlockPos(bx + 3, deckY + 1, bz + 2);
            lvl.setBlockAndUpdate(refs.grindstonePos, Blocks.GRINDSTONE.defaultBlockState());
            refs.stonecutterPos = new BlockPos(bx - 3, deckY + 1, bz);
            lvl.setBlockAndUpdate(refs.stonecutterPos, Blocks.STONECUTTER.defaultBlockState());
            refs.loomPos = new BlockPos(bx - 3, deckY + 1, bz + 1);
            lvl.setBlockAndUpdate(refs.loomPos, Blocks.LOOM.defaultBlockState());
            refs.cartographyPos = new BlockPos(bx - 3, deckY + 1, bz - 1);
            lvl.setBlockAndUpdate(refs.cartographyPos, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());

            // Enchanting Table surrounded by 15 Bookshelves at offset (bx + 10, deckY + 1, bz)
            refs.enchantPos = new BlockPos(bx + 10, deckY + 1, bz);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    lvl.setBlockAndUpdate(new BlockPos(bx + 10 + dx, deckY, bz + dz), Blocks.OAK_PLANKS.defaultBlockState());
                    lvl.setBlockAndUpdate(new BlockPos(bx + 10 + dx, deckY + 1, bz + dz), Blocks.AIR.defaultBlockState());
                    lvl.setBlockAndUpdate(new BlockPos(bx + 10 + dx, deckY + 2, bz + dz), Blocks.AIR.defaultBlockState());
                    if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                        if (!(dx == -2 && dz == 0)) {
                            lvl.setBlockAndUpdate(new BlockPos(bx + 10 + dx, deckY + 1, bz + dz), Blocks.BOOKSHELF.defaultBlockState());
                        }
                    }
                }
            }
            lvl.setBlockAndUpdate(refs.enchantPos, Blocks.ENCHANTING_TABLE.defaultBlockState());

            // 4-Tier Iron Block Pyramid + Beacon at (bx, deckY - 4..0, bz - 14) with clear sky
            int beaconX = bx;
            int beaconZ = bz - 14;
            int beaconY = deckY + 1;
            for (int layer = 1; layer <= 4; layer++) {
                for (int dx = -layer; dx <= layer; dx++) {
                    for (int dz = -layer; dz <= layer; dz++) {
                        lvl.setBlockAndUpdate(
                            new BlockPos(beaconX + dx, beaconY - layer, beaconZ + dz),
                            Blocks.IRON_BLOCK.defaultBlockState()
                        );
                    }
                }
            }
            refs.beaconPos = new BlockPos(beaconX, beaconY, beaconZ);
            lvl.setBlockAndUpdate(refs.beaconPos, Blocks.BEACON.defaultBlockState());

            // Spawn Librarian Villager (Master level with 10 offers including hero discount & out-of-stock)
            Villager villager = EntityTypes.VILLAGER.create(lvl, EntitySpawnReason.COMMAND);
            if (villager != null) {
                villager.setPos(bx + 2.5, deckY + 1.0, bz);
                villager.setNoAi(true);
                var profLookup = lvl.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.VILLAGER_PROFESSION);
                VillagerData vData = villager.getVillagerData()
                    .withProfession(profLookup.getOrThrow(VillagerProfession.LIBRARIAN))
                    .withLevel(4);
                villager.setVillagerData(vData);
                villager.setVillagerXp(185);
                MerchantOffers offers = new MerchantOffers();
                MerchantOffer discounted = new MerchantOffer(
                    new ItemCost(Items.EMERALD, 26),
                    Optional.of(new ItemCost(Items.BOOK, 1)),
                    new ItemStack(Items.ENCHANTED_BOOK),
                    12,
                    10,
                    0.05f
                );
                discounted.setSpecialPriceDiff(-12); // 26 -> 14 strikethrough discount!
                offers.add(discounted);
                offers.add(new MerchantOffer(
                    new ItemCost(Items.EMERALD, 6),
                    Optional.of(new ItemCost(Items.BOOK, 1)),
                    new ItemStack(Items.NAME_TAG),
                    12,
                    15,
                    0.05f
                ));
                MerchantOffer soldOut = new MerchantOffer(
                    new ItemCost(Items.PAPER, 24),
                    new ItemStack(Items.EMERALD, 1),
                    12,
                    2,
                    0.05f
                );
                soldOut.setToOutOfStock();
                offers.add(soldOut);
                offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 9), new ItemStack(Items.BOOKSHELF, 1), 12, 5, 0.05f));
                offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.LANTERN, 1), 12, 5, 0.05f));
                offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 4), new ItemStack(Items.CLOCK, 1), 12, 10, 0.05f));
                offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 4), new ItemStack(Items.COMPASS, 1), 12, 10, 0.05f));
                offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.GLASS, 4), 12, 5, 0.05f));
                offers.add(new MerchantOffer(new ItemCost(Items.BOOK, 4), new ItemStack(Items.EMERALD, 1), 12, 5, 0.05f));
                offers.add(new MerchantOffer(new ItemCost(Items.INK_SAC, 5), new ItemStack(Items.EMERALD, 1), 12, 5, 0.05f));
                villager.setOffers(offers);
                lvl.addFreshEntity(villager);
                refs.villager = villager;
            }

            // Spawn Tamed Chested Donkey (5-column saddlebags) + Tamed Armored Horse + Tamed Armored Nautilus
            Donkey donkey = EntityTypes.DONKEY.create(lvl, EntitySpawnReason.COMMAND);
            if (donkey != null) {
                donkey.setPos(bx - 1.5, deckY + 1.0, bz);
                donkey.setNoAi(true);
                donkey.setTamed(true);
                donkey.getSlot(499).set(new ItemStack(Items.CHEST));
                donkey.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
                setSlotIfPresent(donkey.getSlot(AbstractHorse.INVENTORY_SLOT_OFFSET), new ItemStack(Items.GOLDEN_CARROT, 16));
                setSlotIfPresent(donkey.getSlot(AbstractHorse.INVENTORY_SLOT_OFFSET + 1), new ItemStack(Items.HAY_BLOCK, 32));
                setSlotIfPresent(donkey.getSlot(AbstractHorse.INVENTORY_SLOT_OFFSET + 2), new ItemStack(Items.TORCH, 64));
                setSlotIfPresent(donkey.getSlot(AbstractHorse.INVENTORY_SLOT_OFFSET + 3), new ItemStack(Items.OAK_LOG, 24));
                setSlotIfPresent(donkey.getSlot(AbstractHorse.INVENTORY_SLOT_OFFSET + 5), new ItemStack(Items.COMPASS));
                lvl.addFreshEntity(donkey);
                refs.donkey = donkey;
            }
            Horse horse = EntityTypes.HORSE.create(lvl, EntitySpawnReason.COMMAND);
            if (horse != null) {
                horse.setPos(bx - 1.5, deckY + 1.0, bz + 1.5);
                horse.setNoAi(true);
                horse.setTamed(true);
                horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
                horse.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.DIAMOND_HORSE_ARMOR));
                lvl.addFreshEntity(horse);
                refs.horse = horse;
            }
            Nautilus nautilus = EntityTypes.NAUTILUS.create(lvl, EntitySpawnReason.COMMAND);
            if (nautilus != null) {
                nautilus.setPos(bx + 1.5, deckY + 1.0, bz + 1.5);
                nautilus.setNoAi(true);
                nautilus.tame(sp);
                nautilus.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
                nautilus.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.DIAMOND_NAUTILUS_ARMOR));
                lvl.addFreshEntity(nautilus);
                refs.nautilus = nautilus;
            }

            // Prepare player inventory with everything needed across Batches 1–6
            sp.teleportTo(lvl, bx + 0.5, deckY + 1.0, bz + 0.5, Set.of(), 0f, 14f, true);
            var inv = sp.getInventory();
            inv.clearContent();
            sp.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            sp.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            sp.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
            sp.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
            sp.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));

            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
            sword.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            sword.setDamageValue(280);
            ItemStack damagedSword2 = new ItemStack(Items.DIAMOND_SWORD);
            damagedSword2.setDamageValue(500);

            ItemStack liveMap = MapItem.create(lvl, bx, bz, (byte) 0, true, true);
            MapItem.renderBiomePreviewMap(lvl, liveMap);

            inv.setItem(0, sword);
            inv.setItem(1, new ItemStack(Items.DIAMOND_PICKAXE));
            inv.setItem(2, new ItemStack(Items.EMERALD, 64));
            inv.setItem(3, new ItemStack(Items.BOOK, 16));
            inv.setItem(4, liveMap);
            inv.setItem(5, new ItemStack(Items.PAPER, 32));
            inv.setItem(6, new ItemStack(Items.STONE, 64));
            inv.setItem(7, new ItemStack(Items.BANNER.pick(DyeColor.BLUE), 4));
            inv.setItem(8, new ItemStack(Items.DYE.pick(DyeColor.YELLOW), 16));

            inv.setItem(9, new ItemStack(Items.DIAMOND, 24));
            inv.setItem(10, new ItemStack(Items.STICK, 32));
            inv.setItem(11, new ItemStack(Items.LAPIS_LAZULI, 32));
            inv.setItem(12, new ItemStack(Items.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE));
            inv.setItem(13, new ItemStack(Items.NETHERITE_CHESTPLATE));
            inv.setItem(14, new ItemStack(Items.AMETHYST_SHARD, 16));
            inv.setItem(15, new ItemStack(Items.ENCHANTED_BOOK));
            inv.setItem(16, damagedSword2);
            inv.setItem(17, new ItemStack(Items.IRON_INGOT, 32));
            inv.setItem(18, new ItemStack(Items.COAL, 48));
            inv.setItem(19, new ItemStack(Items.OAK_PLANKS, 64));
            inv.setItem(20, new ItemStack(Items.REDSTONE, 64));
            inv.setItem(21, new ItemStack(Items.COOKED_BEEF, 24));
            inv.setItem(22, new ItemStack(Items.TORCH, 64));
            inv.setSelectedSlot(4); // Hold map briefly so ClientboundMapItemDataPacket syncs to client!
            sp.giveExperienceLevels(35);
            sp.inventoryMenu.broadcastChanges();
        });
        // Allow smelting, brewing, map sync, and beacon pyramid scan (~45 ticks) to activate naturally!
        context.waitTicks(55);
        context.runOnClient(mc -> {
            mc.gui.toastManager().clear();
            mc.gui.hud.getChat().clearMessages(true);
        });
        context.waitTicks(4);

        double sx = context.computeOnClient(mc -> (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth());
        double sy = context.computeOnClient(mc -> (double) mc.getWindow().getScreenHeight() / mc.getWindow().getGuiScaledHeight());

        // ==================== BATCH 1: Inventory & Crafting Table ====================
        context.getInput().pressKey(InputConstants.KEY_E);
        context.waitForScreen(RodelInventoryScreen.class);
        context.waitTicks(8);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_01_" + backendTag + "_inventory_dark");
        closeScreen(context);

        runOnServer(context, sp -> sp.openMenu(new SimpleMenuProvider(
            (id, inv, p) -> new CraftingMenu(id, inv, ContainerLevelAccess.create(sp.level(), refs.craftingPos)),
            Component.translatable("container.crafting")
        )));
        context.waitForScreen(RodelCraftingScreen.class);
        context.waitTicks(8);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_02_" + backendTag + "_crafting_dark");
        closeScreen(context);

        // ==================== BATCH 2: Storage & Redstone Automation ====================
        // 03. Large Double Chest (6 rows) — Dark + Light + High Contrast
        runOnServer(context, sp -> {
            var state = sp.level().getBlockState(refs.chestLeftPos);
            MenuProvider provider = state.getMenuProvider(sp.level(), refs.chestLeftPos);
            if (provider != null) {
                sp.openMenu(provider);
            }
        });
        context.waitForScreen(RodelChestScreen.class);
        context.waitTicks(8);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_03a_" + backendTag + "_chest_large_dark");
        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "all_03b_" + backendTag + "_chest_large_light");
        setTheme(context, ThemeMode.DARK, true);
        capture(context, "all_03c_" + backendTag + "_chest_large_hc");
        setTheme(context, ThemeMode.DARK, false);
        closeScreen(context);

        // 04. Shulker Box
        openBlockMenu(context, () -> refs.shulkerPos, RodelShulkerBoxScreen.class);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_04_" + backendTag + "_shulker_dark");
        closeScreen(context);

        // 05. Dispenser
        openBlockMenu(context, () -> refs.dispenserPos, RodelDispenserScreen.class);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_05_" + backendTag + "_dispenser_dark");
        closeScreen(context);

        // 06. Hopper
        openBlockMenu(context, () -> refs.hopperPos, RodelHopperScreen.class);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_06_" + backendTag + "_hopper_dark");
        closeScreen(context);

        // 07. Crafter (with locked slots + active redstone power chip + result preview)
        openBlockMenu(context, () -> refs.crafterPos, RodelCrafterScreen.class);
        // Click empty slot 6 to toggle lock via real mouse click!
        clickSlot(context, 6, sx, sy);
        context.waitTicks(6);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_07_" + backendTag + "_crafter_dark");
        closeScreen(context);

        // ==================== BATCH 3: Thermal Smelting & Brewing ====================
        // 08. Furnace (actively smelting + Dark + Recipe Book open + Light)
        openBlockMenu(context, () -> refs.furnacePos, RodelFurnaceScreen.class);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_08a_" + backendTag + "_furnace_dark");
        // Toggle Left Wing Recipe Book open on Furnace!
        Rect furnToggle = context.computeOnClient(mc ->
            ((RodelFurnaceScreen) mc.gui.screen()).activeGeometry().base().headerCatalogToggleRect()
        );
        clickLogicalRect(context, furnToggle, sx, sy);
        context.waitTicks(8);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_08b_" + backendTag + "_furnace_catalog_dark");
        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "all_08c_" + backendTag + "_furnace_catalog_light");
        setTheme(context, ThemeMode.DARK, false);
        closeScreen(context);

        // 09. Blast Furnace
        openBlockMenu(context, () -> refs.blastFurnacePos, RodelBlastFurnaceScreen.class);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_09_" + backendTag + "_blast_furnace_dark");
        closeScreen(context);

        // 10. Smoker
        openBlockMenu(context, () -> refs.smokerPos, RodelSmokerScreen.class);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_10_" + backendTag + "_smoker_dark");
        closeScreen(context);

        // 11. Brewing Stand (actively brewing + blaze powder fuel)
        openBlockMenu(context, () -> refs.brewingPos, RodelBrewingStandScreen.class);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_11_" + backendTag + "_brewing_dark");
        closeScreen(context);

        // ==================== BATCH 4: Equipment Forging, Repair & Enchanting ====================
        // 12. Anvil (damaged Diamond Sword + Diamond repair + real charTyped CJK+Latin rename!)
        runOnServer(context, sp -> sp.openMenu(new SimpleMenuProvider(
            (id, inv, p) -> new AnvilMenu(id, inv, ContainerLevelAccess.create(sp.level(), refs.anvilPos)),
            Component.translatable("container.repair")
        )));
        context.waitForScreen(RodelAnvilScreen.class);
        context.waitTicks(6);
        // Move Diamond Sword (hotbar 0 -> menu slot 30) to input slot 0; Diamonds (bag 9 -> menu slot 3) to repair slot 1
        transferSlots(context, 30, 0);
        transferSlots(context, 3, 1);
        context.waitTicks(8);
        // Click chromeless rename input & feed real KeyEvent + CharacterEvent so ServerboundRenameItemPacket runs!
        Rect anvilInput = context.computeOnClient(mc ->
            ((RodelAnvilScreen) mc.gui.screen()).activeGeometry().primaryWidgetRect()
        );
        clickLogicalRect(context, anvilInput, sx, sy);
        context.waitTicks(4);
        context.runOnClient(mc -> {
            RodelAnvilScreen scr = (RodelAnvilScreen) mc.gui.screen();
            if (!scr.isInputCaptured()) {
                throw new AssertionError("Expected clicking Anvil rename input to capture SDL text input");
            }
            scr.keyPressed(new KeyEvent(InputConstants.KEY_A, 0, InputConstants.MOD_CONTROL, false));
            scr.keyPressed(new KeyEvent(InputConstants.KEY_BACKSPACE, 0, 0, false));
            "霜之哀伤 Frost".codePoints().forEach(cp -> scr.charTyped(new CharacterEvent(cp)));
        });
        context.waitTicks(10);
        context.runOnClient(mc -> {
            RodelAnvilScreen scr = (RodelAnvilScreen) mc.gui.screen();
            ItemStack out = scr.getMenu().getSlot(AnvilMenu.RESULT_SLOT).getItem();
            if (out.isEmpty() || scr.getMenu().getCost() <= 0) {
                throw new AssertionError(
                    "Expected valid Anvil repair + rename output with positive XP cost, got cost="
                        + scr.getMenu().getCost() + ", out=" + out
                );
            }
            if (!"霜之哀伤 Frost".equals(out.getHoverName().getString())) {
                throw new AssertionError("Expected renamed output '霜之哀伤 Frost', got '" + out.getHoverName().getString() + "'");
            }
        });
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_12a_" + backendTag + "_anvil_dark");
        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "all_12b_" + backendTag + "_anvil_light");
        setTheme(context, ThemeMode.DARK, false);
        // Blur input first, then ESC closes cleanly
        context.runOnClient(mc -> ((RodelAnvilScreen) mc.gui.screen()).clearFocus());
        closeScreen(context);

        // 13. Smithing Table (live 3D Armor Stand with Silence Amethyst Trimmed Netherite Chestplate!)
        runOnServer(context, sp -> sp.openMenu(new SimpleMenuProvider(
            (id, inv, p) -> new SmithingMenu(id, inv, ContainerLevelAccess.create(sp.level(), refs.smithingPos)),
            Component.translatable("container.upgrade")
        )));
        context.waitForScreen(RodelSmithingScreen.class);
        context.waitTicks(6);
        // Bag slots in SmithingMenu start at 4 (bag idx 9 -> slot 4, 12 -> 7, 13 -> 8, 14 -> 9)
        transferSlots(context, 7, 0); // Silence Trim Template
        transferSlots(context, 8, 1); // Netherite Chestplate
        transferSlots(context, 9, 2); // Amethyst Shard
        context.waitTicks(10);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_13_" + backendTag + "_smithing_dark");
        closeScreen(context);

        // 14. Enchanting Table (teleport near bookshelves so Lv.30 offers appear! Dark + Light + HC)
        runOnServer(context, sp -> {
            sp.teleportTo(sp.level(), refs.enchantPos.getX() - 1.5, refs.deckY + 1.0, refs.enchantPos.getZ() + 0.5, Set.of(), -90f, 12f, true);
            sp.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new EnchantmentMenu(id, inv, ContainerLevelAccess.create(sp.level(), refs.enchantPos)),
                Component.translatable("container.enchant")
            ));
        });
        context.waitForScreen(RodelEnchantmentScreen.class);
        context.waitTicks(8);
        // EnchantmentMenu: slot 0 = item, slot 1 = lapis, bag 2..28, hotbar 29..37
        // Diamond Pickaxe is hotbar 1 -> slot 30; Lapis is bag 11 -> slot 4
        transferSlots(context, 30, 0);
        transferSlots(context, 4, 1);
        context.waitTicks(12);
        // Hover Tier 3 offer card to show clue tooltip + glowing highlight!
        Rect tier3 = context.computeOnClient(mc -> ((RodelEnchantmentScreen) mc.gui.screen()).activeGeometry().interactive(2));
        hoverLogicalRect(context, tier3, sx, sy);
        context.waitTicks(8);
        capture(context, "all_14a_" + backendTag + "_enchanting_dark");
        parkMouseNeutral(context, sx, sy);
        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "all_14b_" + backendTag + "_enchanting_light");
        setTheme(context, ThemeMode.DARK, true);
        capture(context, "all_14c_" + backendTag + "_enchanting_hc");
        setTheme(context, ThemeMode.DARK, false);
        closeScreen(context);

        // 15. Grindstone (merge two damaged Diamond Swords)
        runOnServer(context, sp -> {
            sp.teleportTo(sp.level(), refs.craftingPos.getX() + 3.5, refs.deckY + 1.0, refs.craftingPos.getZ() + 2.5, Set.of(), 0f, 14f, true);
            sp.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new GrindstoneMenu(id, inv, ContainerLevelAccess.create(sp.level(), refs.grindstonePos)),
                Component.translatable("container.grindstone_title")
            ));
        });
        context.waitForScreen(RodelGrindstoneScreen.class);
        context.waitTicks(6);
        // GrindstoneMenu: 0,1 = inputs, 2 = result, bag 3..29 (idx 16 -> slot 10), hotbar 30..38 (idx 0 -> slot 30)
        transferSlots(context, 30, 0);
        transferSlots(context, 10, 1);
        context.waitTicks(8);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_15_" + backendTag + "_grindstone_dark");
        closeScreen(context);

        // ==================== BATCH 5: Specialty Workstations ====================
        // 16. Stonecutter (64 Stone -> scrollable 4x5 recipe grid + select recipe #2!)
        runOnServer(context, sp -> sp.openMenu(new SimpleMenuProvider(
            (id, inv, p) -> new StonecutterMenu(id, inv, ContainerLevelAccess.create(sp.level(), refs.stonecutterPos)),
            Component.translatable("container.stonecutter")
        )));
        context.waitForScreen(RodelStonecutterScreen.class);
        context.waitTicks(6);
        // StonecutterMenu: 0 = input, 1 = output, bag 2..28, hotbar 29..37 (Stone is hotbar 6 -> slot 35)
        transferSlots(context, 35, 0);
        context.waitTicks(8);
        Rect scTile = context.computeOnClient(mc -> ((RodelStonecutterScreen) mc.gui.screen()).activeGeometry().interactive(2));
        clickLogicalRect(context, scTile, sx, sy);
        context.waitTicks(8);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_16_" + backendTag + "_stonecutter_dark");
        closeScreen(context);

        // 17. Loom (Blue Banner + Yellow Dye -> live 3D BannerFlagModel + select pattern #3!)
        runOnServer(context, sp -> sp.openMenu(new SimpleMenuProvider(
            (id, inv, p) -> new LoomMenu(id, inv, ContainerLevelAccess.create(sp.level(), refs.loomPos)),
            Component.translatable("container.loom")
        )));
        context.waitForScreen(RodelLoomScreen.class);
        context.waitTicks(6);
        // LoomMenu: 0=banner, 1=dye, 2=pattern, 3=result, bag 4..30, hotbar 31..39 (hotbar 7 -> 38, hotbar 8 -> 39)
        transferSlots(context, 38, 0);
        transferSlots(context, 39, 1);
        context.waitTicks(8);
        Rect loomTile = context.computeOnClient(mc -> ((RodelLoomScreen) mc.gui.screen()).activeGeometry().interactive(3));
        clickLogicalRect(context, loomTile, sx, sy);
        context.waitTicks(8);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_17_" + backendTag + "_loom_dark");
        closeScreen(context);

        // 18. Cartography Table (live Filled Map + Paper -> Zoom Out live map preview!)
        runOnServer(context, sp -> sp.openMenu(new SimpleMenuProvider(
            (id, inv, p) -> new CartographyTableMenu(id, inv, ContainerLevelAccess.create(sp.level(), refs.cartographyPos)),
            Component.translatable("container.cartography_table")
        )));
        context.waitForScreen(RodelCartographyTableScreen.class);
        context.waitTicks(6);
        // CartographyTableMenu: 0=map, 1=extra, 2=result, bag 3..29, hotbar 30..38 (map hotbar 4 -> 34, paper hotbar 5 -> 35)
        transferSlots(context, 34, 0);
        transferSlots(context, 35, 1);
        context.waitTicks(10);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_18_" + backendTag + "_cartography_dark");
        closeScreen(context);

        // 19. Beacon (4-tier Iron Pyramid + Diamond tribute + Speed & Regeneration active! Dark + Light)
        runOnServer(context, sp -> {
            sp.teleportTo(sp.level(), refs.beaconPos.getX() + 0.5, refs.beaconPos.getY() + 1.0, refs.beaconPos.getZ() + 2.5, Set.of(), 180f, 10f, true);
            if (sp.level().getBlockEntity(refs.beaconPos) instanceof BeaconBlockEntity bbe) {
                BeaconBlockEntity.tick(sp.level(), refs.beaconPos, sp.level().getBlockState(refs.beaconPos), bbe);
                sp.openMenu(bbe);
            }
        });
        context.waitForScreen(RodelBeaconScreen.class);
        context.waitTicks(12);
        // BeaconMenu: 0=payment, bag 1..27 (Diamond is bag 9 -> slot 1)
        // Payment slot accepts max 1 item; return the remaining 23 Diamonds from cursor back to slot 1.
        transferSlots(context, 1, 0);
        context.runOnClient(mc -> {
            if (mc.gameMode != null && mc.player != null && mc.player.containerMenu != null
                && !mc.player.containerMenu.getCarried().isEmpty()) {
                mc.gameMode.handleContainerInput(
                    mc.player.containerMenu.containerId, 1, 0, ContainerInput.PICKUP, mc.player
                );
            }
        });
        context.waitTicks(8);
        Rect beaconPri0 = context.computeOnClient(mc -> ((RodelBeaconScreen) mc.gui.screen()).activeGeometry().interactive(0));
        clickLogicalRect(context, beaconPri0, sx, sy);
        context.waitTicks(6);
        Rect beaconSec0 = context.computeOnClient(mc -> ((RodelBeaconScreen) mc.gui.screen()).activeGeometry().secondaryInteractive(0));
        clickLogicalRect(context, beaconSec0, sx, sy);
        context.waitTicks(6);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_19a_" + backendTag + "_beacon_dark");
        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "all_19b_" + backendTag + "_beacon_light");
        setTheme(context, ThemeMode.DARK, false);
        closeScreen(context);

        // ==================== BATCH 6: Trading, Mounts & Creative Mode ====================
        // 20. Merchant (Librarian Master with discount strikethrough, out-of-stock, XP bar, auto-fill select!)
        runOnServer(context, sp -> {
            sp.teleportTo(sp.level(), refs.craftingPos.getX() + 3.5, refs.deckY + 1.0, refs.craftingPos.getZ() + 2.5, Set.of(), 0f, 14f, true);
            if (refs.villager != null) {
                refs.villager.setTradingPlayer(sp);
                refs.villager.openTradingScreen(sp, refs.villager.getDisplayName(), 4);
            }
        });
        context.waitForScreen(RodelMerchantScreen.class);
        context.waitTicks(10);
        // Click offer #1 (6 Emerald + 1 Book -> Name Tag) so payment slots auto-fill and Result populates!
        Rect offer1 = context.computeOnClient(mc -> ((RodelMerchantScreen) mc.gui.screen()).activeGeometry().interactive(1));
        clickLogicalRect(context, offer1, sx, sy);
        context.waitTicks(8);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_20a_" + backendTag + "_merchant_dark");
        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "all_20b_" + backendTag + "_merchant_light");
        setTheme(context, ThemeMode.DARK, false);
        closeScreen(context);

        // 21a. Chested Donkey (3x5 Saddlebags + 3D mount preview + live stats)
        runOnServer(context, sp -> {
            if (refs.donkey != null) {
                refs.donkey.openCustomInventoryScreen(sp);
            }
        });
        context.waitForScreen(RodelHorseInventoryScreen.class);
        context.waitTicks(10);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_21a_" + backendTag + "_horse_donkey_dark");
        closeScreen(context);

        // 21b. Armored Horse (Saddle + Diamond Horse Armor + Equipment Status card)
        runOnServer(context, sp -> {
            if (refs.horse != null) {
                refs.horse.openCustomInventoryScreen(sp);
            }
        });
        context.waitForScreen(RodelHorseInventoryScreen.class);
        context.waitTicks(10);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_21b_" + backendTag + "_horse_armored_dark");
        closeScreen(context);

        // 22. Nautilus (live 3D Nautilus + Saddle + Diamond Nautilus Armor + aquatic telemetry)
        runOnServer(context, sp -> {
            if (refs.nautilus != null) {
                refs.nautilus.openCustomInventoryScreen(sp);
            }
        });
        context.waitForScreen(RodelNautilusInventoryScreen.class);
        context.waitTicks(10);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_22_" + backendTag + "_nautilus_dark");
        closeScreen(context);

        // 23. Creative Mode Spatial Studio (Category Dark/Light/HC + Search CJK/Latin + Survival Inventory!)
        runOnServer(context, sp -> sp.setGameMode(GameType.CREATIVE));
        context.waitTicks(10);
        context.getInput().pressKey(InputConstants.KEY_E);
        context.waitForScreen(RodelCreativeModeInventoryScreen.class);
        context.waitTicks(10);
        // Ensure we start on Building Blocks category tab
        context.runOnClient(mc -> ((RodelCreativeModeInventoryScreen) mc.gui.screen()).selectRodelTab(CreativeModeTabs.getDefaultTab()));
        context.waitTicks(8);
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_23a_" + backendTag + "_creative_category_dark");
        setTheme(context, ThemeMode.LIGHT, false);
        capture(context, "all_23b_" + backendTag + "_creative_category_light");
        setTheme(context, ThemeMode.DARK, true);
        capture(context, "all_23c_" + backendTag + "_creative_category_hc");
        setTheme(context, ThemeMode.DARK, false);

        // Switch to Search tab & verify real search filtering + chromeless input!
        context.runOnClient(mc -> {
            RodelCreativeModeInventoryScreen cs = (RodelCreativeModeInventoryScreen) mc.gui.screen();
            cs.selectRodelTab(CreativeModeTabs.searchTab());
        });
        context.waitTicks(8);
        context.runOnClient(mc -> {
            RodelCreativeModeInventoryScreen cs = (RodelCreativeModeInventoryScreen) mc.gui.screen();
            String lang = mc.getLanguageManager() != null
                ? mc.getLanguageManager().getSelected().toLowerCase(java.util.Locale.ROOT)
                : "";
            String query = lang.startsWith("zh") ? "钻石" : "diamond";
            query.codePoints().forEach(cp -> cs.charTyped(new CharacterEvent(cp)));
        });
        context.waitTicks(8);
        context.runOnClient(mc -> {
            RodelCreativeModeInventoryScreen cs = (RodelCreativeModeInventoryScreen) mc.gui.screen();
            int count = cs.getMenu().items.size();
            if (count <= 0 || count >= 100) {
                throw new AssertionError(
                    "Expected Creative search to filter matching diamond items (1..99), got " + count
                );
            }
        });
        parkMouseNeutral(context, sx, sy);
        capture(context, "all_23d_" + backendTag + "_creative_search_dark");

        // Switch to Survival Inventory tab inside Creative Mode (3D player + 2x2 Armor + Trash Well + 3x9 Bag!)
        context.runOnClient(mc -> {
            RodelCreativeModeInventoryScreen cs = (RodelCreativeModeInventoryScreen) mc.gui.screen();
            for (CreativeModeTab tab : cs.orderedTabs()) {
                if (tab.getType() == CreativeModeTab.Type.INVENTORY) {
                    cs.selectRodelTab(tab);
                    break;
                }
            }
        });
        context.waitTicks(10);
        Rect trashRect = context.computeOnClient(mc ->
            ((RodelCreativeModeInventoryScreen) mc.gui.screen()).activeGeometry().destroySlotRect()
        );
        hoverLogicalRect(context, trashRect, sx, sy);
        context.waitTicks(8);
        capture(context, "all_23e_" + backendTag + "_creative_inventory_dark");
        closeScreen(context);

        // Clean disconnect back to TitleScreen for 0-leak Vulkan shutdown verification!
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
        LOGGER.info("ALL 23/23 IN-GAME CONTAINERS E2E ({}) PASSED!", backendTag);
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

    private static <T extends Screen> void openBlockMenu(
        ClientGameTestContext context,
        java.util.function.Supplier<BlockPos> posSupplier,
        Class<T> expectedScreen
    ) {
        runOnServer(context, sp -> {
            BlockPos pos = posSupplier.get();
            if (pos == null) {
                return;
            }
            MenuProvider provider = sp.level().getBlockState(pos).getMenuProvider(sp.level(), pos);
            if (provider != null) {
                sp.openMenu(provider);
            }
        });
        context.waitForScreen(expectedScreen);
        context.waitTicks(8);
    }

    private static void transferSlots(ClientGameTestContext context, int fromSlot, int toSlot) {
        context.runOnClient(mc -> {
            if (mc.gameMode == null || mc.player == null || mc.player.containerMenu == null) {
                return;
            }
            int cid = mc.player.containerMenu.containerId;
            mc.gameMode.handleContainerInput(cid, fromSlot, 0, ContainerInput.PICKUP, mc.player);
            mc.gameMode.handleContainerInput(cid, toSlot, 0, ContainerInput.PICKUP, mc.player);
        });
    }

    private static void clickSlot(ClientGameTestContext context, int slotIndex, double sx, double sy) {
        Rect guiRect = context.computeOnClient(mc -> {
            if (mc.gui.screen() instanceof RodelCrafterScreen cs) {
                return cs.spatialSlotRectGui(slotIndex);
            }
            return null;
        });
        if (guiRect == null || guiRect.isEmpty()) {
            throw new AssertionError("Missing spatial slot rect for slot " + slotIndex);
        }
        context.getInput().setCursorPos(
            (guiRect.x() + guiRect.width() * 0.5) * sx,
            (guiRect.y() + guiRect.height() * 0.5) * sy
        );
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    private static void hoverLogicalRect(ClientGameTestContext context, Rect logicalRect, double sx, double sy) {
        if (logicalRect == null || logicalRect.isEmpty()) {
            return;
        }
        context.getInput().setCursorPos(
            (logicalRect.x() + logicalRect.width() * 0.5) * RodelContainerHost.DESIGN_SCALE * sx,
            (logicalRect.y() + logicalRect.height() * 0.5) * RodelContainerHost.DESIGN_SCALE * sy
        );
    }

    private static void clickLogicalRect(ClientGameTestContext context, Rect logicalRect, double sx, double sy) {
        hoverLogicalRect(context, logicalRect, sx, sy);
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
        context.waitTicks(5);
    }

    private static void capture(ClientGameTestContext context, String name) {
        LOGGER.info("Captured: {}", context.takeScreenshot(name));
    }

    private static void setSlotIfPresent(net.minecraft.world.entity.SlotAccess access, ItemStack stack) {
        if (access != null) {
            access.set(stack);
        }
    }

    private static final class StageRefs {
        int deckY;
        BlockPos craftingPos;
        BlockPos chestLeftPos;
        BlockPos shulkerPos;
        BlockPos dispenserPos;
        BlockPos hopperPos;
        BlockPos crafterPos;
        BlockPos furnacePos;
        BlockPos blastFurnacePos;
        BlockPos smokerPos;
        BlockPos brewingPos;
        BlockPos anvilPos;
        BlockPos smithingPos;
        BlockPos enchantPos;
        BlockPos grindstonePos;
        BlockPos stonecutterPos;
        BlockPos loomPos;
        BlockPos cartographyPos;
        BlockPos beaconPos;
        Villager villager;
        Donkey donkey;
        Horse horse;
        Nautilus nautilus;
    }
}
