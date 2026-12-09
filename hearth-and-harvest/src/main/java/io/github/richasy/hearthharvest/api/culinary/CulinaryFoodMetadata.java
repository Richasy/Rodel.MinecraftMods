package io.github.richasy.hearthharvest.api.culinary;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Single declarative source of truth describing a food or beverage's 3D table plating form,
 * consumption animation style, Taste Journal classification, special action, and optional bonus effect.
 */
public record CulinaryFoodMetadata(
    PlatingForm platingForm,
    ConsumeMotionStyle motionStyle,
    CulinaryCategory category,
    FoodSpecialEffect specialEffect,
    Optional<BonusStatusEffect> bonusEffect,
    boolean countsForTasteJournal,
    int accentColorRgb
) {
    /** Declarative bonus status effect (e.g. vanilla soups granting Nourishment when configured). */
    public record BonusStatusEffect(Holder<MobEffect> effect, int durationTicks, int amplifier) {}

    /** Builder for ergonomic declarative food metadata definitions. */
    public static Builder builder(PlatingForm platingForm, ConsumeMotionStyle motionStyle, CulinaryCategory category) {
        return new Builder(platingForm, motionStyle, category);
    }

    public boolean isPlaceableOnTable() {
        return platingForm.isPlaceable();
    }

    public static final class Builder {
        private final PlatingForm platingForm;
        private final ConsumeMotionStyle motionStyle;
        private final CulinaryCategory category;
        private FoodSpecialEffect specialEffect = FoodSpecialEffect.NONE;
        private @Nullable BonusStatusEffect bonusEffect;
        private boolean countsForTasteJournal = true;
        private int accentColorRgb = 0xD9A266;

        private Builder(PlatingForm platingForm, ConsumeMotionStyle motionStyle, CulinaryCategory category) {
            this.platingForm = platingForm;
            this.motionStyle = motionStyle;
            this.category = category;
        }

        public Builder specialEffect(FoodSpecialEffect effect) {
            this.specialEffect = effect == null ? FoodSpecialEffect.NONE : effect;
            return this;
        }

        public Builder bonusEffect(Holder<MobEffect> effect, int durationTicks, int amplifier) {
            this.bonusEffect = new BonusStatusEffect(effect, durationTicks, amplifier);
            return this;
        }

        public Builder countsForTasteJournal(boolean counts) {
            this.countsForTasteJournal = counts;
            return this;
        }

        public Builder accentColor(int rgb) {
            this.accentColorRgb = rgb & 0xFFFFFF;
            return this;
        }

        public CulinaryFoodMetadata build() {
            return new CulinaryFoodMetadata(
                platingForm,
                motionStyle,
                category,
                specialEffect,
                Optional.ofNullable(bonusEffect),
                countsForTasteJournal,
                accentColorRgb
            );
        }
    }
}
