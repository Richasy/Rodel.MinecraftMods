package io.github.richasy.hearthharvest.content.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * Data-driven culinary exploration structure supporting four vanilla-style overworld variants:
 * Farmstead Kitchen Cottage, Garden Waystation, Coastal Crab Shack, and Angler Wharf.
 */
public final class HearthStructure extends Structure {
    /** Culinary worldgen structure archetype. */
    public enum Variant implements StringRepresentable {
        FARMSTEAD_KITCHEN("farmstead_kitchen"),
        GARDEN_WAYSTATION("garden_waystation"),
        COASTAL_CRAB_SHACK("coastal_crab_shack"),
        ANGLER_WHARF("angler_wharf");

        public static final Codec<Variant> CODEC = StringRepresentable.fromEnum(Variant::values);
        private final String serializedName;

        Variant(String serializedName) {
            this.serializedName = serializedName;
        }

        @Override
        public String getSerializedName() {
            return serializedName;
        }

        public static Variant byName(String name) {
            for (Variant v : values()) {
                if (v.serializedName.equals(name)) {
                    return v;
                }
            }
            return FARMSTEAD_KITCHEN;
        }
    }

    public static final MapCodec<HearthStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        settingsCodec(instance),
        Variant.CODEC.fieldOf("variant").forGetter(HearthStructure::variant)
    ).apply(instance, HearthStructure::new));

    private final Variant variant;

    public HearthStructure(StructureSettings settings, Variant variant) {
        super(settings);
        this.variant = variant;
    }

    public Variant variant() {
        return variant;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!HearthConfigLoader.current().world().enableCulinaryStructures()) {
            return Optional.empty();
        }
        return onTopOfChunkCenter(context, Heightmap.Types.WORLD_SURFACE_WG, builder -> {
            int x = context.chunkPos().getMinBlockX();
            int z = context.chunkPos().getMinBlockZ();
            builder.addPiece(new HearthStructurePiece(context.random(), x, z, variant));
        });
    }

    @Override
    public StructureType<?> type() {
        return HearthStructures.CULINARY_STRUCTURE_TYPE;
    }
}
