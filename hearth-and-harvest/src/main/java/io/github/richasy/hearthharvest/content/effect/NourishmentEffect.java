package io.github.richasy.hearthharvest.content.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Prevents non-healing activity exhaustion while active so hearty meals last through exploration and work. */
public final class NourishmentEffect extends MobEffect {
    public NourishmentEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xD49A42);
    }
}
