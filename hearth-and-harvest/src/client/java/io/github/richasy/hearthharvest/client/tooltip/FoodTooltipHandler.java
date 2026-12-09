package io.github.richasy.hearthharvest.client.tooltip;

import io.github.richasy.hearthharvest.api.culinary.CulinaryFoodMetadata;
import io.github.richasy.hearthharvest.api.culinary.CulinaryRegistry;
import io.github.richasy.hearthharvest.api.culinary.TabletopSeasoning;
import io.github.richasy.hearthharvest.api.culinary.VintageTier;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.culinary.CulinaryConsumptionService;
import io.github.richasy.hearthharvest.content.culinary.FilledCopperCupItem;
import io.github.richasy.hearthharvest.content.culinary.ScenarioEffectService;
import io.github.richasy.hearthharvest.content.culinary.TasteJournalService;
import io.github.richasy.hearthharvest.content.recipe.FoodSeasoningRecipe;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import io.github.richasy.hearthharvest.core.TasteJournalCalculator;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ClearAllStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ConsumeEffect;
import net.minecraft.world.item.consume_effects.RemoveStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.TeleportRandomlyConsumeEffect;

import java.util.List;
import java.util.Optional;

/**
 * Native client food tooltip enrichment driven by 26.3 {@link Consumable} components and
 * {@link CulinaryRegistry}: surfaces status effects, durations, special actions, 3D plating
 * hints, and Taste Journal tasted/untasted status without duplicating vanilla potion tooltips.
 */
public final class FoodTooltipHandler {
    private FoodTooltipHandler() {}

    public static void register() {
        ItemTooltipCallback.EVENT.register(FoodTooltipHandler::appendTooltip);
    }

    public static void appendTooltip(
        ItemStack stack,
        Item.TooltipContext context,
        TooltipFlag flag,
        List<Component> lines
    ) {
        if (stack.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (stack.is(HearthItems.TASTE_JOURNAL)) {
            appendJournalItemTooltip(mc, lines);
            return;
        }
        if (HearthItems.COPPER_CUP != null && stack.is(HearthItems.COPPER_CUP)) {
            lines.add(Component.translatable("tooltip.hearthharvest.copper_cup.hint").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (FoodSeasoningRecipe.resolveSeasoning(stack) != null) {
            lines.add(Component.translatable("tooltip.hearthharvest.seasoning.hint").withStyle(ChatFormatting.GOLD));
            return;
        }

        if (!HearthConfigLoader.current().visuals().enableFoodEffectTooltips()) {
            return;
        }
        // Skip vanilla potions which already have rich vanilla effect tooltips
        if (stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION)) {
            return;
        }

        ItemStack identityStack = FilledCopperCupItem.resolveIdentityStack(stack);
        Optional<CulinaryFoodMetadata> metaOpt = CulinaryRegistry.resolve(identityStack);
        Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        if (metaOpt.isEmpty() && consumable == null) {
            return;
        }

        VintageTier vintage = CulinaryConsumptionService.readVintageTier(stack);
        if (vintage == VintageTier.AGED) {
            lines.add(Component.translatable("tooltip.hearthharvest.vintage.aged").withStyle(ChatFormatting.GOLD));
        } else if (vintage == VintageTier.RESERVE) {
            lines.add(Component.translatable("tooltip.hearthharvest.vintage.reserve").withStyle(ChatFormatting.YELLOW));
        }
        TabletopSeasoning seasoning = CulinaryConsumptionService.readSeasoning(stack);
        if (seasoning != null) {
            lines.add(Component.translatable(
                "tooltip.hearthharvest.seasoned_with",
                Component.translatable(seasoning.translationKey())
            ).withStyle(ChatFormatting.GOLD));
        }

        float tickRate = context.tickRate();
        if (consumable != null) {
            for (ConsumeEffect effect : consumable.onConsumeEffects()) {
                appendConsumeEffect(effect, tickRate, lines);
            }
        }

        if (metaOpt.isPresent()) {
            CulinaryFoodMetadata meta = metaOpt.get();
            if (meta.bonusEffect().isPresent()) {
                ScenarioEffectService.resolveBonusInstance(meta.bonusEffect().get())
                    .ifPresent(inst -> lines.add(formatStatusEffect(inst, 1.0F, tickRate)));
            }
            if (meta.specialEffect().hasTooltip()) {
                lines.add(Component.translatable(meta.specialEffect().tooltipKey()).withStyle(ChatFormatting.BLUE));
            }
            if (HearthConfigLoader.current().culinary().enableFoodTablePlating() && meta.isPlaceableOnTable()) {
                lines.add(Component.translatable("tooltip.hearthharvest.placeable_dish").withStyle(ChatFormatting.DARK_GRAY));
                if (HearthConfigLoader.current().culinary().enableTableBanquetSynergy()) {
                    lines.add(Component.translatable("tooltip.hearthharvest.banquet_hint").withStyle(ChatFormatting.DARK_GRAY));
                }
            }
            if (HearthConfigLoader.current().tasteJournal().enabled() && meta.countsForTasteJournal() && mc.player != null) {
                Identifier id = BuiltInRegistries.ITEM.getKey(identityStack.getItem());
                boolean tasted = TasteJournalService.getData(mc.player).hasTasted(id);
                if (tasted) {
                    lines.add(Component.translatable("tooltip.hearthharvest.taste_journal.tasted").withStyle(ChatFormatting.DARK_GRAY));
                } else {
                    lines.add(Component.translatable("tooltip.hearthharvest.taste_journal.untasted").withStyle(ChatFormatting.GOLD));
                }
            }
        }
    }

    private static void appendJournalItemTooltip(Minecraft mc, List<Component> lines) {
        if (mc.player == null) {
            lines.add(Component.translatable("tooltip.hearthharvest.taste_journal.open_hint").withStyle(ChatFormatting.GRAY));
            return;
        }
        TasteJournalCalculator.TasteSummary summary = TasteJournalService.summarize(mc.player);
        lines.add(Component.translatable(
            "tooltip.hearthharvest.taste_journal.progress",
            summary.uniqueDishes(),
            summary.bonusHearts()
        ).withStyle(ChatFormatting.GOLD));
        if (!summary.atMaxBonus()) {
            lines.add(Component.translatable(
                "tooltip.hearthharvest.taste_journal.next_milestone",
                summary.dishesUntilNextHeart()
            ).withStyle(ChatFormatting.GREEN));
        } else {
            lines.add(Component.translatable("tooltip.hearthharvest.taste_journal.max_reached").withStyle(ChatFormatting.AQUA));
        }
        lines.add(Component.translatable("tooltip.hearthharvest.taste_journal.open_hint").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static void appendConsumeEffect(ConsumeEffect effect, float tickRate, List<Component> lines) {
        if (effect instanceof ApplyStatusEffectsConsumeEffect apply) {
            float prob = apply.probability();
            for (MobEffectInstance inst : apply.effects()) {
                lines.add(formatStatusEffect(inst, prob, tickRate));
            }
        } else if (effect instanceof ClearAllStatusEffectsConsumeEffect) {
            lines.add(Component.translatable("tooltip.hearthharvest.effect.clear_all").withStyle(ChatFormatting.BLUE));
        } else if (effect instanceof RemoveStatusEffectsConsumeEffect) {
            lines.add(Component.translatable("tooltip.hearthharvest.effect.remove_some").withStyle(ChatFormatting.BLUE));
        } else if (effect instanceof TeleportRandomlyConsumeEffect) {
            lines.add(Component.translatable("tooltip.hearthharvest.effect.teleport").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    private static Component formatStatusEffect(MobEffectInstance inst, float probability, float tickRate) {
        MobEffect effect = inst.getEffect().value();
        MutableComponent text = Component.translatable(inst.getDescriptionId());
        if (inst.getAmplifier() > 0) {
            text = Component.translatable("potion.withAmplifier", text, Component.translatable("potion.potency." + inst.getAmplifier()));
        }
        if (!inst.endsWithin(20)) {
            text = Component.translatable("potion.withDuration", text, MobEffectUtil.formatDuration(inst, 1.0F, tickRate));
        }
        if (probability < 0.999F) {
            int pct = Math.max(1, Math.round(probability * 100.0F));
            text = Component.translatable("tooltip.hearthharvest.effect.with_chance", text, pct);
        }
        ChatFormatting color = switch (effect.getCategory()) {
            case BENEFICIAL -> ChatFormatting.BLUE;
            case HARMFUL -> ChatFormatting.RED;
            case NEUTRAL -> ChatFormatting.GRAY;
        };
        return text.withStyle(color);
    }
}
