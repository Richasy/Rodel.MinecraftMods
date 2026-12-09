package io.github.richasy.hearthharvest.content.culinary;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.api.event.CulinaryEvents;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.core.TasteJournalCalculator;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Server + client-safe coordinator for Taste Journal ({@code 味蕾手账}) progress, full-hunger
 * untasted tasting eligibility, and permanent gentle max-health milestone modifiers.
 */
public final class TasteJournalService {
    public static final Identifier BONUS_HEALTH_MODIFIER_ID = HearthHarvestApi.id("taste_journal_bonus_health");

    private TasteJournalService() {}

    /** Hooks player join and respawn events so max-health bonuses stay synchronized with config & attachment. */
    public static void registerEvents() {
        ServerPlayerEvents.JOIN.register(TasteJournalService::syncHealthBonus);
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> syncHealthBonus(newPlayer));
    }

    /** Returns the player's current Taste Journal snapshot (never null). */
    public static TasteJournalData getData(Player player) {
        if (player == null || TasteJournalAttachment.TASTE_JOURNAL == null) {
            return TasteJournalData.EMPTY;
        }
        return player.getAttachedOrElse(TasteJournalAttachment.TASTE_JOURNAL, TasteJournalData.EMPTY);
    }

    /** Returns true when {@code stack} is an untasted culinary dish eligible for full-hunger tasting. */
    public static boolean canTasteUntastedWhileFull(Player player, ItemStack stack) {
        var cfg = HearthConfigLoader.current().tasteJournal();
        if (!cfg.enabled() || !cfg.allowEatUntastedWhenFull() || player == null || stack.isEmpty()) {
            return false;
        }
        ItemStack identityStack = FilledCopperCupItem.resolveIdentityStack(stack);
        if (!CulinaryRegistry.isTasteJournalCandidate(identityStack)) {
            return false;
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(identityStack.getItem());
        return !getData(player).hasTasted(id);
    }

    /** Computes the live milestone summary for {@code player}. */
    public static TasteJournalCalculator.TasteSummary summarize(Player player) {
        var cfg = HearthConfigLoader.current().tasteJournal();
        return TasteJournalCalculator.summarize(
            getData(player).uniqueCount(),
            cfg.dishesPerBonusHeart(),
            cfg.maxBonusHearts()
        );
    }

    /**
     * Records consumption of {@code stack} for {@code player}, updating max-health rewards,
     * emitting {@link CulinaryEvents#FOOD_TASTED}, and sending optional milestone feedback.
     *
     * @return true if this dish was newly added to the player's Taste Journal
     */
    public static boolean recordFoodTasted(ServerPlayer player, ItemStack stack) {
        var cfg = HearthConfigLoader.current().tasteJournal();
        ItemStack identityStack = FilledCopperCupItem.resolveIdentityStack(stack);
        if (!cfg.enabled() || identityStack.isEmpty() || !CulinaryRegistry.isTasteJournalCandidate(identityStack)) {
            syncHealthBonus(player);
            return false;
        }
        Identifier foodId = BuiltInRegistries.ITEM.getKey(identityStack.getItem());
        TasteJournalData before = getData(player);
        if (before.hasTasted(foodId)) {
            return false;
        }
        TasteJournalData after = before.withTasted(foodId);
        player.setAttached(TasteJournalAttachment.TASTE_JOURNAL, after);
        boolean unlockedHeart = TasteJournalCalculator.unlockedNewHeart(
            before.uniqueCount(),
            after.uniqueCount(),
            cfg.dishesPerBonusHeart(),
            cfg.maxBonusHearts()
        );
        syncHealthBonus(player);
        if (unlockedHeart) {
            player.heal(2.0F);
            player.level().playSound(
                null,
                player.blockPosition(),
                SoundEvents.PLAYER_LEVELUP,
                SoundSource.PLAYERS,
                0.65F,
                1.2F
            );
        }
        if (cfg.announceNewDishes()) {
            TasteJournalCalculator.TasteSummary summary = summarize(player);
            Component message = unlockedHeart
                ? Component.translatable(
                    "hearthharvest.taste_journal.milestone_unlocked",
                    identityStack.getHoverName(),
                    summary.uniqueDishes(),
                    summary.bonusHearts()
                ).withStyle(ChatFormatting.GOLD)
                : Component.translatable(
                    "hearthharvest.taste_journal.dish_unlocked",
                    identityStack.getHoverName(),
                    summary.uniqueDishes(),
                    summary.nextMilestoneDishes()
                ).withStyle(ChatFormatting.GREEN);
            player.sendOverlayMessage(message);
        }
        CulinaryEvents.FOOD_TASTED.invoker().onFoodTasted(player, foodId, after.uniqueCount(), unlockedHeart);
        return true;
    }

    /** Synchronizes the permanent max-health attribute modifier with the player's Taste Journal state. */
    public static void syncHealthBonus(ServerPlayer player) {
        AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth == null) {
            return;
        }
        var cfg = HearthConfigLoader.current().tasteJournal();
        if (!cfg.enabled() || cfg.maxBonusHearts() <= 0) {
            if (maxHealth.hasModifier(BONUS_HEALTH_MODIFIER_ID)) {
                maxHealth.removeModifier(BONUS_HEALTH_MODIFIER_ID);
                if (player.getHealth() > player.getMaxHealth()) {
                    player.setHealth(player.getMaxHealth());
                }
            }
            return;
        }
        TasteJournalCalculator.TasteSummary summary = summarize(player);
        double bonusHp = summary.bonusMaxHealth();
        if (bonusHp <= 0.0) {
            maxHealth.removeModifier(BONUS_HEALTH_MODIFIER_ID);
            return;
        }
        AttributeModifier existing = maxHealth.getModifier(BONUS_HEALTH_MODIFIER_ID);
        if (existing == null || Double.compare(existing.amount(), bonusHp) != 0) {
            maxHealth.addOrReplacePermanentModifier(new AttributeModifier(
                BONUS_HEALTH_MODIFIER_ID,
                bonusHp,
                AttributeModifier.Operation.ADD_VALUE
            ));
        }
    }
}
