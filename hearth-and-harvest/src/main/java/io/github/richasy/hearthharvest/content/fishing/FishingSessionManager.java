package io.github.richasy.hearthharvest.content.fishing;

import io.github.richasy.hearthharvest.api.fishing.BlindBoxRarity;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishHabitat;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesCatalog;
import io.github.richasy.hearthharvest.api.fishing.FishSpeciesDef;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.api.fishing.FishingEvents;
import io.github.richasy.hearthharvest.api.fishing.FluidMedium;
import io.github.richasy.hearthharvest.api.fishing.RodTackleSpec;
import io.github.richasy.hearthharvest.config.HearthConfig;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.effect.HearthEffects;
import io.github.richasy.hearthharvest.core.FishingLootCalculator;
import io.github.richasy.hearthharvest.core.ItemDelivery;
import io.github.richasy.hearthharvest.core.ReelTensionCalculator;
import io.github.richasy.hearthharvest.core.ScenarioEffectCalculator;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Core interactive fishing coordinator managing active crosshair reeling sessions,
 * habitat resolution, non-fish dredge hauls, blind-box treasure bonuses, and catch completion.
 */
public final class FishingSessionManager {
    private static final String[] OVERWORLD_DREDGE_HAUL = {
        "hearthharvest:sunken_crate",
        "hearthharvest:pearl_oyster",
        "hearthharvest:drift_bottle",
        "hearthharvest:conch_shell",
        "hearthharvest:scallop_shell",
        "hearthharvest:glass_fishing_float"
    };
    private static final String[] LAVA_DREDGE_HAUL = {
        "hearthharvest:magma_lockbox",
        "hearthharvest:pearl_oyster",
        "hearthharvest:rusty_anchor_charm"
    };
    private static final String[] VOID_DREDGE_HAUL = {
        "hearthharvest:void_coffer",
        "hearthharvest:drift_bottle",
        "hearthharvest:nautilus_shard"
    };

    private static final class ActiveReelSession {
        final UUID playerId;
        final BlockPos hookPos;
        final FishingLootCalculator.CatchOutcome outcome;
        final FishSpeciesDef species;
        final RodTackleSpec tackle;
        final boolean relaxedMode;
        ReelTensionCalculator.ReelState state;
        boolean pulling;
        int nudgeTicks;

        ActiveReelSession(
            UUID playerId,
            BlockPos hookPos,
            FishingLootCalculator.CatchOutcome outcome,
            FishSpeciesDef species,
            RodTackleSpec tackle,
            boolean relaxedMode,
            ReelTensionCalculator.ReelState state
        ) {
            this.playerId = playerId;
            this.hookPos = hookPos.immutable();
            this.outcome = outcome;
            this.species = species;
            this.tackle = tackle;
            this.relaxedMode = relaxedMode;
            this.state = state;
        }
    }

    private static final Map<UUID, ActiveReelSession> ACTIVE_SESSIONS = new ConcurrentHashMap<>();
    private static boolean eventsRegistered;

    private FishingSessionManager() {}

    public static void registerEvents() {
        if (eventsRegistered) {
            return;
        }
        eventsRegistered = true;
        FishingNetworking.setReelInputHandler((player, pulling) -> {
            ActiveReelSession session = ACTIVE_SESSIONS.get(player.getUUID());
            if (session != null) {
                session.pulling = pulling;
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(FishingSessionManager::tickServer);
    }

    public static boolean hasActiveSession(ServerPlayer player) {
        return player != null && ACTIVE_SESSIONS.containsKey(player.getUUID());
    }

    /** Handles a rod right-click while an active reeling session is in progress. */
    public static void onRodUse(ServerPlayer player) {
        if (player == null) {
            return;
        }
        ActiveReelSession session = ACTIVE_SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }
        if (session.relaxedMode) {
            ACTIVE_SESSIONS.remove(player.getUUID());
            FishingNetworking.sendReelState(player, FishingNetworking.ReelStatePayload.INACTIVE);
            boolean perfect = ReelTensionCalculator.isRelaxedTimingHit(session.state.ticksElapsed(), 28);
            ItemStack rod = findHeldRod(player);
            completeCatch(player, session.hookPos, rod, session.outcome, perfect, session.outcome.hasTreasureBubble());
            discardHook(player);
        } else {
            session.pulling = true;
            session.nudgeTicks = 5;
        }
    }

    /** Resolves ecological habitat from dimension, altitude, sky visibility, fluid, and biome tags. */
    public static FishHabitat resolveHabitat(ServerLevel level, BlockPos pos, FluidMedium fluid) {
        if (fluid == FluidMedium.VOID || level.dimension() == Level.END) {
            return FishHabitat.END_VOID;
        }
        if (fluid == FluidMedium.LAVA || level.dimension() == Level.NETHER) {
            return FishHabitat.NETHER_LAVA;
        }
        if (pos.getY() < 48 && !level.canSeeSky(pos.above())) {
            return FishHabitat.CAVE;
        }
        Holder<Biome> biome = level.getBiome(pos);
        if (biome.is(BiomeTags.HAS_OCEAN_RUIN_COLD)
            || biome.is(BiomeTags.SPAWNS_SNOW_FOXES)
            || biome.is(BiomeTags.HAS_VILLAGE_SNOWY)) {
            return FishHabitat.COLD_SEA;
        }
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN) || biome.is(BiomeTags.IS_BEACH)) {
            return FishHabitat.OCEAN;
        }
        return FishHabitat.FRESHWATER;
    }

    /**
     * Entry point invoked when a biting hook is retrieved on the server.
     * Starts an interactive/relaxed reeling session or resolves immediately in vanilla mode / dredge hauls.
     */
    public static void startOrResolveCatch(ServerPlayer player, FishingHook hook, ItemStack rod, FluidMedium fluid) {
        if (player == null || hook == null) {
            return;
        }
        if (hasActiveSession(player)) {
            onRodUse(player);
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        BlockPos hookPos = hook.blockPosition();
        FluidMedium safeFluid = fluid == null ? FluidMedium.WATER : fluid;
        FishHabitat habitat = resolveHabitat(level, hookPos, safeFluid);
        RodTackleSpec tackle = FishingItemHelper.getRodTackle(rod);

        Optional<FishingShoalManager.ShoalEntry> shoal = FishingShoalManager.findActiveShoal(level, hookPos, 4.0);
        boolean inShoal = shoal.isPresent();
        boolean inDredgeSpot = shoal.map(FishingShoalManager.ShoalEntry::dredgeSpot).orElse(false);

        long dayTime = level.getGameTime() % 24000L;
        boolean isNight = dayTime >= 13000L && dayTime <= 23000L;
        boolean isRaining = level.isRaining();
        boolean isFullMoon = (level.getGameTime() / 24000L) % 8L == 0L;
        int luckLevel = resolveLuckOfTheSea(level, rod);

        FishingLootCalculator.CatchContext ctx = new FishingLootCalculator.CatchContext(
            habitat,
            safeFluid,
            isNight,
            isRaining,
            isFullMoon,
            inShoal,
            inDredgeSpot,
            hook.isOpenWaterFishing(),
            luckLevel,
            tackle
        );

        HearthConfig.FishingConfig cfg = HearthConfigLoader.current().fishing();
        float anglerVariantBonus = 0.0F;
        float anglerZoneBonus = 0.0F;
        if (HearthEffects.ANGLER_INSTINCT != null
            && ScenarioEffectCalculator.isEffectEnabled(HearthConfigLoader.current().scenarioEffects(), ScenarioEffectCalculator.KEY_ANGLER_INSTINCT)) {
            var inst = player.getEffect(HearthEffects.ANGLER_INSTINCT);
            if (inst != null) {
                anglerVariantBonus = ScenarioEffectCalculator.anglerInstinctRareVariantBonus(inst.getAmplifier());
                anglerZoneBonus = ScenarioEffectCalculator.anglerInstinctSweetZoneBonus(inst.getAmplifier());
            }
        }
        FishingLootCalculator.CatchOutcome outcome = FishingLootCalculator.rollCatch(
            ctx,
            AnglerJournalService.effectiveVariantChanceForPlayer(
                player,
                Math.min(0.65F, cfg.rareVariantBaseChance() + anglerVariantBonus)
            ),
            cfg.treasureBubbleChance(),
            level.getRandom().nextFloat(),
            level.getRandom().nextFloat(),
            level.getRandom().nextFloat(),
            level.getRandom().nextFloat(),
            level.getRandom().nextFloat(),
            level.getRandom().nextFloat()
        );

        if (outcome.isNonFishDredge()) {
            resolveDredgeHaul(player, level, hookPos, rod, safeFluid, inDredgeSpot);
            discardHook(player);
            return;
        }

        String mode = cfg.reelMode();
        if ("vanilla".equals(mode)) {
            completeCatch(player, hookPos, rod, outcome, false, outcome.hasTreasureBubble());
            discardHook(player);
            return;
        }

        FishSpeciesDef species = FishSpeciesCatalog.byId(outcome.speciesId())
            .orElseGet(() -> FishSpeciesCatalog.all().getFirst());
        boolean relaxed = "relaxed".equals(mode);
        ReelTensionCalculator.ReelState initial = ReelTensionCalculator.createInitial(
            species,
            tackle,
            outcome.hasTreasureBubble(),
            level.getRandom().nextFloat(),
            anglerZoneBonus
        );
        ActiveReelSession session = new ActiveReelSession(
            player.getUUID(),
            hookPos,
            outcome,
            species,
            tackle,
            relaxed,
            initial
        );
        ACTIVE_SESSIONS.put(player.getUUID(), session);
        sendStatePayload(player, session);
        level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.75F, 1.35F);
    }

    public static void tickServer(MinecraftServer server) {
        if (ACTIVE_SESSIONS.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, ActiveReelSession>> it = ACTIVE_SESSIONS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ActiveReelSession> entry = it.next();
            ActiveReelSession session = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(session.playerId);
            if (player == null || !player.isAlive() || player.fishing == null || findHeldRod(player).isEmpty()) {
                it.remove();
                if (player != null) {
                    FishingNetworking.sendReelState(player, FishingNetworking.ReelStatePayload.INACTIVE);
                }
                continue;
            }

            if (session.nudgeTicks > 0) {
                session.nudgeTicks--;
                if (session.nudgeTicks == 0) {
                    session.pulling = false;
                }
            }

            ServerLevel level = (ServerLevel) player.level();
            ReelTensionCalculator.StepResult step = ReelTensionCalculator.step(
                session.state,
                session.species,
                session.tackle,
                session.relaxedMode || session.pulling,
                level.getRandom().nextFloat()
            );
            session.state = step.nextState();

            if (step.status() == ReelTensionCalculator.ReelStatus.CAUGHT) {
                it.remove();
                FishingNetworking.sendReelState(player, FishingNetworking.ReelStatePayload.INACTIVE);
                ItemStack rod = findHeldRod(player);
                completeCatch(player, session.hookPos, rod, session.outcome, session.state.perfectSoFar(), session.state.treasureCaptured());
                discardHook(player);
            } else if (step.status() == ReelTensionCalculator.ReelStatus.ESCAPED) {
                it.remove();
                FishingNetworking.sendReelState(player, FishingNetworking.ReelStatePayload.INACTIVE);
                level.playSound(null, session.hookPos, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.PLAYERS, 0.85F, 0.75F);
                player.sendOverlayMessage(Component.translatable("hearthharvest.fishing.escaped").withStyle(ChatFormatting.RED));
                discardHook(player);
            } else if (session.state.ticksElapsed() % 2 == 0) {
                sendStatePayload(player, session);
            }
        }
    }

    /** Completes a landed catch, updating journal, keepnet/bucket/item delivery, particles, and events. */
    public static void completeCatch(
        ServerPlayer player,
        BlockPos hookPos,
        ItemStack rod,
        FishingLootCalculator.CatchOutcome outcome,
        boolean perfectReel,
        boolean bonusTreasure
    ) {
        if (player == null || outcome == null) {
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        FishGrade finalGrade = ReelTensionCalculator.applyReelGradeBonus(outcome.grade(), perfectReel);
        long day = level.getGameTime() / 24000L;
        String dimId = level.dimension().identifier().toString();
        FishRecord record = new FishRecord(
            outcome.speciesId(),
            outcome.lengthCm(),
            finalGrade,
            outcome.variant(),
            dimId,
            day,
            player.getName().getString()
        );

        RodTackleSpec tackle = FishingItemHelper.getRodTackle(rod);
        if (tackle.hasBait() && !rod.isEmpty()) {
            FishingItemHelper.setRodTackle(rod, tackle.withBait(""));
        }

        ItemStack delivered;
        boolean stowedInKeepnet = false;
        if (tackle.isLiveCatch()) {
            stowedInKeepnet = tryStowInInventoryKeepnet(player.getInventory(), record);
            delivered = stowedInKeepnet
                ? FishingItemHelper.createLiveFishBucket(record)
                : FishingItemHelper.createLiveFishBucket(record);
            if (!stowedInKeepnet && !delivered.isEmpty()) {
                launchRewardTowardPlayer(level, hookPos, player, delivered.copy());
            }
        } else {
            delivered = FishingItemHelper.createCulinaryFish(record);
            if (!delivered.isEmpty()) {
                launchRewardTowardPlayer(level, hookPos, player, delivered.copy());
            }
        }

        if (bonusTreasure) {
            String bonusId = level.getRandom().nextFloat() < 0.5F ? "hearthharvest:pearl_oyster" : "hearthharvest:drift_bottle";
            ItemStack bonusStack = FishingItemHelper.itemStack(bonusId, 1);
            if (!bonusStack.isEmpty()) {
                launchRewardTowardPlayer(level, hookPos, player, bonusStack);
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, 1.45F);
            }
        }

        boolean newRecordOrSpecies = AnglerJournalService.recordCatch(player, record);
        AnglerJournalService.recordCatchVariantPity(player, record.variant());
        if (finalGrade == FishGrade.TROPHY || record.variant().isRare() || newRecordOrSpecies) {
            BlindBoxRarity toastRarity = record.variant().isRare()
                ? BlindBoxRarity.LEGENDARY
                : (finalGrade == FishGrade.TROPHY ? BlindBoxRarity.RARE : BlindBoxRarity.UNCOMMON);
            FishingNetworking.sendRevealToast(
                player,
                newRecordOrSpecies ? "hearthharvest.fishing.reveal.new_record" : "hearthharvest.fishing.reveal.trophy",
                delivered.isEmpty() ? outcome.speciesId() : FishingItemHelper.itemId(delivered),
                record.lengthCm(),
                finalGrade,
                record.variant(),
                toastRarity,
                newRecordOrSpecies
            );
        }

        level.sendParticles(ParticleTypes.SPLASH, hookPos.getX() + 0.5, hookPos.getY() + 0.8, hookPos.getZ() + 0.5, 16, 0.35, 0.25, 0.35, 0.05);
        level.playSound(null, player.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 0.9F, 1.1F);

        FishingEvents.FISH_CAUGHT.invoker().onFishCaught(player, record, delivered, perfectReel, bonusTreasure);
    }

    /** Deterministic GameTest helper to complete a known catch without RNG flakiness. */
    public static void completeDeterministicCatchForTest(
        ServerPlayer player,
        BlockPos hookPos,
        ItemStack rod,
        String speciesId,
        FishGrade grade,
        FishVariant variant,
        boolean perfectReel,
        boolean bonusTreasure
    ) {
        FishSpeciesDef def = FishSpeciesCatalog.byId(speciesId).orElseGet(() -> FishSpeciesCatalog.all().getFirst());
        FishingLootCalculator.CatchOutcome outcome = new FishingLootCalculator.CatchOutcome(
            false,
            def.id(),
            grade == null ? FishGrade.STANDARD : grade,
            Math.max(1, (def.minLengthCm() + def.maxLengthCm()) / 2),
            variant == null ? FishVariant.NORMAL : variant,
            bonusTreasure
        );
        completeCatch(player, hookPos, rod, outcome, perfectReel, bonusTreasure);
    }

    private static void resolveDredgeHaul(
        ServerPlayer player,
        ServerLevel level,
        BlockPos hookPos,
        ItemStack rod,
        FluidMedium fluid,
        boolean inDredgeSpot
    ) {
        if (inDredgeSpot) {
            FishingShoalManager.consumeDredgeCharge(level, hookPos);
        }
        String[] pool = switch (fluid) {
            case LAVA -> LAVA_DREDGE_HAUL;
            case VOID -> VOID_DREDGE_HAUL;
            case WATER -> OVERWORLD_DREDGE_HAUL;
        };
        String haulId = AnglerJournalService.pickDredgeHaulForPlayer(player, List.of(pool), level.getRandom().nextFloat());
        ItemStack haul = FishingItemHelper.itemStack(haulId, 1);
        if (!haul.isEmpty()) {
            launchRewardTowardPlayer(level, hookPos, player, haul.copy());
            AnglerJournalService.recordCurio(player, haulId);
            BlindBoxRarity rarity = haulId.endsWith("_crate") || haulId.endsWith("_lockbox") || haulId.endsWith("_coffer")
                ? BlindBoxRarity.RARE
                : BlindBoxRarity.UNCOMMON;
            FishingNetworking.sendRevealToast(
                player,
                "hearthharvest.fishing.reveal.dredge",
                haulId,
                0,
                FishGrade.STANDARD,
                FishVariant.NORMAL,
                rarity,
                false
            );
            FishingEvents.BLIND_BOX_OPENED.invoker().onBlindBoxOpened(
                level,
                hookPos,
                player,
                "hearthharvest:dredge",
                rarity,
                List.of(haul)
            );
        }
        level.playSound(null, hookPos, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.PLAYERS, 1.0F, 0.9F);
        level.sendParticles(ParticleTypes.BUBBLE_POP, hookPos.getX() + 0.5, hookPos.getY() + 0.8, hookPos.getZ() + 0.5, 20, 0.4, 0.25, 0.4, 0.06);
    }

    private static void sendStatePayload(ServerPlayer player, ActiveReelSession session) {
        ReelTensionCalculator.ReelState s = session.state;
        FishingNetworking.sendReelState(player, new FishingNetworking.ReelStatePayload(
            true,
            session.species.id(),
            s.fishPos(),
            s.barPos(),
            s.barWidth(),
            s.progress(),
            s.hasTreasure(),
            s.treasurePos(),
            s.treasureProgress(),
            s.treasureCaptured(),
            session.relaxedMode,
            session.species.accentRgb()
        ));
    }

    private static boolean tryStowInInventoryKeepnet(Inventory inv, FishRecord record) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && FishingItemHelper.WOVEN_KEEPNET_ID.equals(FishingItemHelper.itemId(stack))) {
                if (FishingItemHelper.tryAddToKeepnet(stack, record)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void launchRewardTowardPlayer(ServerLevel level, BlockPos from, ServerPlayer player, ItemStack stack) {
        ItemEntity itemEntity = new ItemEntity(level, from.getX() + 0.5, from.getY() + 0.7, from.getZ() + 0.5, stack);
        double dx = player.getX() - itemEntity.getX();
        double dy = player.getY() - itemEntity.getY();
        double dz = player.getZ() - itemEntity.getZ();
        itemEntity.setDeltaMovement(dx * 0.1, dy * 0.1 + Math.sqrt(Math.sqrt(dx * dx + dy * dy + dz * dz)) * 0.08, dz * 0.1);
        if (!level.addFreshEntity(itemEntity)) {
            ItemDelivery.giveOrDrop(player, stack);
        }
    }

    private static ItemStack findHeldRod(ServerPlayer player) {
        if (player.getMainHandItem().getItem() instanceof FishingRodItem) {
            return player.getMainHandItem();
        }
        if (player.getOffhandItem().getItem() instanceof FishingRodItem) {
            return player.getOffhandItem();
        }
        return ItemStack.EMPTY;
    }

    private static void discardHook(ServerPlayer player) {
        if (player.fishing != null) {
            player.fishing.discard();
        }
    }

    private static int resolveLuckOfTheSea(ServerLevel level, ItemStack rod) {
        if (rod == null || rod.isEmpty()) {
            return 0;
        }
        return level.registryAccess()
            .lookup(Registries.ENCHANTMENT)
            .flatMap(reg -> reg.get(Enchantments.LUCK_OF_THE_SEA))
            .map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, rod))
            .orElse(0);
    }
}
