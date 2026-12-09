package io.github.richasy.hearthharvest.client.tooltip;

import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.RodTackleSpec;
import io.github.richasy.hearthharvest.content.culinary.HearthComponents;
import io.github.richasy.hearthharvest.content.fishing.AnglerJournalService;
import io.github.richasy.hearthharvest.content.fishing.FishingItemHelper;
import io.github.richasy.hearthharvest.content.fishing.SeasonalOrderItem;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Native client tooltip enrichment for v0.5.0 fishing, tackle, live fish containers,
 * seasonal catch orders, and tactile blind-box items.
 */
public final class FishTooltipHandler {
    private FishTooltipHandler() {}

    public static void register() {
        ItemTooltipCallback.EVENT.register(FishTooltipHandler::appendTooltip);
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
        String itemId = FishingItemHelper.itemId(stack);

        // 1. Live Fish Bucket
        if (FishingItemHelper.LIVE_FISH_BUCKET_ID.equals(itemId)) {
            FishRecord rec = stack.get(HearthComponents.FISH_RECORD);
            if (rec != null) {
                appendFishRecordLines(rec, lines);
            } else {
                lines.add(Component.translatable("tooltip.hearthharvest.live_fish_bucket.empty").withStyle(ChatFormatting.GRAY));
            }
            return;
        }

        // 2. Woven Keepnet
        if (FishingItemHelper.WOVEN_KEEPNET_ID.equals(itemId)) {
            List<FishRecord> fishList = FishingItemHelper.getKeepnetFish(stack);
            lines.add(Component.translatable(
                "tooltip.hearthharvest.keepnet.capacity",
                fishList.size(),
                FishingItemHelper.MAX_KEEPNET_CAPACITY
            ).withStyle(ChatFormatting.AQUA));
            int shown = Math.min(4, fishList.size());
            for (int i = 0; i < shown; i++) {
                FishRecord rec = fishList.get(i);
                MutableComponent entry = Component.literal("• ")
                    .append(AnglerJournalService.speciesDisplayName(rec.speciesId()))
                    .append(Component.literal(" (" + rec.lengthCm() + "cm)"))
                    .withStyle(gradeColor(rec.grade()));
                lines.add(entry);
            }
            if (fishList.size() > shown) {
                lines.add(Component.literal("… +" + (fishList.size() - shown)).withStyle(ChatFormatting.DARK_GRAY));
            }
            return;
        }

        // 3. Seasonal Catch Order
        if (stack.getItem() instanceof SeasonalOrderItem) {
            String raw = stack.get(HearthComponents.ORDER_TARGET);
            if (raw == null || raw.isBlank()) {
                raw = SeasonalOrderItem.DEFAULT_TARGET;
            }
            String[] parts = raw.split("\\|", 2);
            String targetSpecies = parts[0].trim();
            FishGrade minGrade = parts.length > 1 ? FishGrade.fromName(parts[1]) : FishGrade.PLUMP;
            lines.add(Component.translatable(
                "tooltip.hearthharvest.seasonal_order.target",
                AnglerJournalService.speciesDisplayName(targetSpecies),
                Component.translatable(minGrade.translationKey())
            ).withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("tooltip.hearthharvest.seasonal_order.hint").withStyle(ChatFormatting.GRAY));
            return;
        }

        // 4. Blind-box items
        if (appendBlindBoxHint(itemId, lines)) {
            return;
        }

        // 5. Fishing Rod with attached modular tackle
        RodTackleSpec tackle = stack.get(HearthComponents.ROD_TACKLE);
        if (tackle != null && !tackle.isEmpty()) {
            if (!tackle.hookId().isEmpty()) {
                lines.add(Component.translatable("tooltip.hearthharvest.tackle.hook", itemDisplayName(tackle.hookId()))
                    .withStyle(ChatFormatting.AQUA));
            }
            if (!tackle.bobberId().isEmpty()) {
                lines.add(Component.translatable("tooltip.hearthharvest.tackle.bobber", itemDisplayName(tackle.bobberId()))
                    .withStyle(ChatFormatting.YELLOW));
            }
            if (!tackle.baitId().isEmpty()) {
                lines.add(Component.translatable("tooltip.hearthharvest.tackle.bait", itemDisplayName(tackle.baitId()))
                    .withStyle(ChatFormatting.GREEN));
            }
            return;
        }

        // 6. Fish items with FISH_RECORD or FISH_GRADE
        FishRecord record = stack.get(HearthComponents.FISH_RECORD);
        if (record != null) {
            appendFishRecordLines(record, lines);
            return;
        }
        String rawGrade = stack.get(HearthComponents.FISH_GRADE);
        if (rawGrade != null && !rawGrade.isBlank()) {
            FishGrade grade = FishGrade.fromName(rawGrade);
            if (grade != FishGrade.STANDARD) {
                lines.add(Component.translatable(grade.translationKey()).withStyle(gradeColor(grade)));
            }
        }
    }

    private static void appendFishRecordLines(FishRecord rec, List<Component> lines) {
        MutableComponent main = AnglerJournalService.speciesDisplayName(rec.speciesId()).copy()
            .append(Component.literal(" · " + rec.lengthCm() + "cm").withStyle(ChatFormatting.AQUA));
        if (rec.grade() != FishGrade.STANDARD) {
            main.append(Component.literal(" ["))
                .append(Component.translatable(rec.grade().translationKey()).withStyle(gradeColor(rec.grade())))
                .append(Component.literal("]"));
        }
        lines.add(main);

        if (rec.variant().isRare()) {
            lines.add(Component.translatable(rec.variant().translationKey()).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        if (!rec.catcherName().isBlank() || rec.caughtDay() > 0L) {
            String catcher = rec.catcherName().isBlank() ? "?" : rec.catcherName();
            lines.add(Component.translatable("tooltip.hearthharvest.fish.provenance", catcher, rec.caughtDay())
                .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static boolean appendBlindBoxHint(String itemId, List<Component> lines) {
        String key = switch (itemId) {
            case "hearthharvest:pearl_oyster" -> "tooltip.hearthharvest.blind_box.pearl_oyster";
            case "hearthharvest:drift_bottle" -> "tooltip.hearthharvest.blind_box.drift_bottle";
            case "hearthharvest:sunken_crate",
                 "hearthharvest:magma_lockbox",
                 "hearthharvest:void_coffer" -> "tooltip.hearthharvest.blind_box.crate";
            default -> null;
        };
        if (key != null) {
            lines.add(Component.translatable(key).withStyle(ChatFormatting.GOLD));
            return true;
        }
        return false;
    }

    private static Component itemDisplayName(String itemId) {
        ItemStack stack = FishingItemHelper.itemStack(itemId, 1);
        return stack.isEmpty() ? Component.literal(itemId) : stack.getHoverName();
    }

    private static ChatFormatting gradeColor(FishGrade grade) {
        return switch (grade) {
            case TROPHY -> ChatFormatting.GOLD;
            case PLUMP -> ChatFormatting.GREEN;
            case STANDARD -> ChatFormatting.GRAY;
        };
    }
}

