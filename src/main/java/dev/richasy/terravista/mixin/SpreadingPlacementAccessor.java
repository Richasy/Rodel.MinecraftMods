package dev.richasy.terravista.mixin;

import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractSpreadingStructurePlacement.class)
public interface SpreadingPlacementAccessor {
    @Accessor("frequencyReductionMethod")
    AbstractSpreadingStructurePlacement.FrequencyReductionMethod terravista$frequencyReduction();
    @Accessor("frequency")
    float terravista$frequency();
    @Accessor("salt")
    int terravista$salt();
    @Accessor("exclusionZone")
    Optional<AbstractSpreadingStructurePlacement.ExclusionZone> terravista$exclusion();
}
