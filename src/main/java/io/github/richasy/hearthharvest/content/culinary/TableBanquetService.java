package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.api.culinary.CulinaryCategory;
import io.github.richasy.hearthharvest.api.culinary.CulinaryFoodMetadata;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.api.event.CulinaryEvents;
import io.github.richasy.hearthharvest.config.HearthConfig;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.effect.HearthEffects;
import io.github.richasy.hearthharvest.core.ScenarioEffectCalculator;
import io.github.richasy.hearthharvest.core.TableBanquetCalculator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * In-world Table Banquet Synergy coordinator ("一桌成席").
 * Scans the 5x5 tabletop around a dined {@link PlatedDishBlock} or {@link PieBlock}, recognizing
 * plated dishes, multi-serving {@link FeastBlock} centerpieces, pies, and third-party placeable
 * foods tagged {@code #c:foods/edible_when_placed}, then awards Homestead Banquet resonance and
 * shares cozy warmth with nearby companions.
 */
public final class TableBanquetService {
    public static final int TABLE_SCAN_RADIUS = 2;
    private static final TagKey<Item> CONVENTIONAL_EDIBLE_WHEN_PLACED = TagKey.create(
        net.minecraft.core.registries.Registries.ITEM,
        Identifier.fromNamespaceAndPath("c", "foods/edible_when_placed")
    );

    private TableBanquetService() {}

    /** Scans the 5x5 horizontal tabletop around {@code originPos}, including {@code eatenDish}. */
    public static TableBanquetCalculator.SpreadSummary scanTableSpread(
        Level level,
        BlockPos originPos,
        @Nullable ItemStack eatenDish
    ) {
        if (level == null || originPos == null) {
            return TableBanquetCalculator.SpreadSummary.EMPTY;
        }
        Set<Identifier> distinctDishIds = new HashSet<>();
        EnumSet<CulinaryCategory> categories = EnumSet.noneOf(CulinaryCategory.class);
        boolean hasCenterpiece = false;

        if (eatenDish != null && !eatenDish.isEmpty()) {
            recordFoodItem(eatenDish, distinctDishIds, categories);
        }

        for (int dx = -TABLE_SCAN_RADIUS; dx <= TABLE_SCAN_RADIUS; dx++) {
            for (int dz = -TABLE_SCAN_RADIUS; dz <= TABLE_SCAN_RADIUS; dz++) {
                BlockPos scanPos = originPos.offset(dx, 0, dz);
                BlockState state = level.getBlockState(scanPos);
                Block block = state.getBlock();

                if (level.getBlockEntity(scanPos) instanceof PlatedDishBlockEntity dishBe && !dishBe.isEmpty()) {
                    recordFoodItem(dishBe.getStoredFood(), distinctDishIds, categories);
                    continue;
                }
                if (block instanceof FeastBlock feast) {
                    int servings = state.getValue(feast.getServingsProperty());
                    if (servings > 0) {
                        hasCenterpiece = true;
                        distinctDishIds.add(BuiltInRegistries.BLOCK.getKey(block));
                        categories.add(CulinaryCategory.FEAST_PORTION);
                    }
                    continue;
                }
                if (block instanceof PieBlock) {
                    hasCenterpiece = true;
                    distinctDishIds.add(BuiltInRegistries.BLOCK.getKey(block));
                    categories.add(CulinaryCategory.DESSERT);
                    continue;
                }

                // Cross-mod support for external placeable foods (e.g. Kaleidoscope Cookery / Tavern dishes)
                Item blockItem = block.asItem();
                if (blockItem != Items.AIR) {
                    ItemStack probe = new ItemStack(blockItem);
                    if (probe.is(CONVENTIONAL_EDIBLE_WHEN_PLACED)) {
                        distinctDishIds.add(BuiltInRegistries.ITEM.getKey(blockItem));
                        CulinaryCategory cat = CulinaryRegistry.resolve(probe)
                            .map(CulinaryFoodMetadata::category)
                            .orElse(CulinaryCategory.PLATED_MEAL);
                        categories.add(cat);
                    }
                }
            }
        }

        int minCategories = HearthConfigLoader.current().culinary().banquetMinCategories();
        return TableBanquetCalculator.evaluateSpread(
            distinctDishIds.size(),
            categories.size(),
            hasCenterpiece,
            minCategories
        );
    }

    /**
     * Evaluates and applies Table Banquet Synergy when {@code diner} eats directly from a table
     * block at {@code tablePos}. Returns the evaluated {@link TableBanquetCalculator.SpreadSummary}.
     */
    public static TableBanquetCalculator.SpreadSummary triggerBanquetOnTableEat(
        ServerLevel level,
        BlockPos tablePos,
        ServerPlayer diner,
        ItemStack eatenDish
    ) {
        HearthConfig cfg = HearthConfigLoader.current();
        if (!cfg.culinary().enableTableBanquetSynergy() || HearthEffects.HOMESTEAD_BANQUET == null) {
            return TableBanquetCalculator.SpreadSummary.EMPTY;
        }
        TableBanquetCalculator.SpreadSummary summary = scanTableSpread(level, tablePos, eatenDish);
        if (!summary.triggersBanquet()) {
            return summary;
        }

        float mult = cfg.scenarioEffects().enabled() ? cfg.scenarioEffects().durationMultiplier() : 1.0F;
        int dinerDuration = ScenarioEffectCalculator.scaleDurationTicks(summary.banquetDurationTicks(), mult);
        int amplifier = summary.banquetAmplifier();

        applyBanquetToPlayer(diner, dinerDuration, amplifier, summary.comfortExtensionTicks());

        int shareRadius = cfg.culinary().banquetShareRadius();
        int sharedCount = 0;
        if (shareRadius > 0) {
            int companionDuration = TableBanquetCalculator.companionShareDuration(dinerDuration);
            AABB area = new AABB(tablePos).inflate(shareRadius, 3.0, shareRadius);
            List<ServerPlayer> companions = level.getEntitiesOfClass(
                ServerPlayer.class,
                area,
                p -> p != diner && p.isAlive() && !p.isSpectator()
            );
            for (ServerPlayer companion : companions) {
                applyBanquetToPlayer(companion, companionDuration, 0, summary.comfortExtensionTicks() / 2);
                companion.sendOverlayMessage(Component.translatable(
                    "hearthharvest.banquet.shared_with_you",
                    diner.getDisplayName()
                ).withStyle(ChatFormatting.GOLD));
                sharedCount++;
            }
        }

        spawnBanquetAtmosphere(level, tablePos, summary.tier());
        String key = "hearthharvest.banquet.tier." + summary.tier().key();
        if (sharedCount > 0) {
            diner.sendOverlayMessage(Component.translatable(
                "hearthharvest.banquet.triggered_shared",
                Component.translatable(key),
                summary.distinctDishes(),
                summary.distinctCategories(),
                sharedCount
            ).withStyle(ChatFormatting.GOLD));
        } else {
            diner.sendOverlayMessage(Component.translatable(
                "hearthharvest.banquet.triggered",
                Component.translatable(key),
                summary.distinctDishes(),
                summary.distinctCategories()
            ).withStyle(ChatFormatting.GOLD));
        }

        CulinaryEvents.BANQUET_SHARED.invoker().onBanquetShared(
            level,
            tablePos,
            diner,
            summary.distinctDishes(),
            summary.distinctCategories(),
            sharedCount
        );
        return summary;
    }

    private static void applyBanquetToPlayer(ServerPlayer player, int durationTicks, int amplifier, int comfortExt) {
        if (durationTicks > 0 && HearthEffects.HOMESTEAD_BANQUET != null) {
            player.addEffect(new MobEffectInstance(HearthEffects.HOMESTEAD_BANQUET, durationTicks, amplifier, false, true));
        }
        extendEffect(player, HearthEffects.COMFORT, comfortExt);
        extendEffect(player, HearthEffects.NOURISHMENT, comfortExt);
    }

    private static void extendEffect(ServerPlayer player, @Nullable Holder<MobEffect> effect, int extensionTicks) {
        if (effect == null || extensionTicks <= 0) {
            return;
        }
        MobEffectInstance current = player.getEffect(effect);
        if (current == null) {
            return;
        }
        int nextDuration = TableBanquetCalculator.extendExistingBuffDuration(current.getDuration(), extensionTicks);
        if (nextDuration > current.getDuration()) {
            player.addEffect(new MobEffectInstance(
                effect,
                nextDuration,
                current.getAmplifier(),
                current.isAmbient(),
                current.isVisible(),
                current.showIcon()
            ));
        }
    }

    private static void spawnBanquetAtmosphere(ServerLevel level, BlockPos pos, TableBanquetCalculator.BanquetTier tier) {
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.45;
        double cz = pos.getZ() + 0.5;
        int sparkles = switch (tier) {
            case GRAND_FEAST -> 16;
            case HOMESTEAD_BANQUET -> 10;
            default -> 6;
        };
        level.sendParticles(ParticleTypes.WAX_ON, cx, cy, cz, sparkles, 0.75, 0.25, 0.75, 0.02);
        level.sendParticles(ParticleTypes.HEART, cx, cy + 0.2, cz, Math.max(2, sparkles / 4), 0.55, 0.2, 0.55, 0.01);
        float pitch = tier == TableBanquetCalculator.BanquetTier.GRAND_FEAST ? 1.25F : 1.05F;
        level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.55F, pitch);
    }

    private static void recordFoodItem(ItemStack rawStack, Set<Identifier> distinctIds, EnumSet<CulinaryCategory> categories) {
        ItemStack effective = FilledCopperCupItem.resolveIdentityStack(rawStack);
        if (effective.isEmpty()) {
            return;
        }
        distinctIds.add(BuiltInRegistries.ITEM.getKey(effective.getItem()));
        Optional<CulinaryFoodMetadata> meta = CulinaryRegistry.resolve(effective);
        categories.add(meta.map(CulinaryFoodMetadata::category).orElse(CulinaryCategory.OTHER));
    }
}
