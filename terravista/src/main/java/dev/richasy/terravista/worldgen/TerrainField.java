package dev.richasy.terravista.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.richasy.terravista.TerraVista;
import dev.richasy.terravista.terrain.TerrainKernel;
import dev.richasy.terravista.terrain.TerrainProfile;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

public record TerrainField(TerrainProfile profile, Field field) implements DensityFunction {
    public static final Codec<TerrainProfile> PROFILE_CODEC = Codec.STRING.comapFlatMap(id -> {
        try {
            return DataResult.success(TerrainProfile.fromId(id));
        } catch (IllegalArgumentException error) {
            return DataResult.error(error::getMessage);
        }
    }, profile -> profile.id);
    private static final Codec<Field> FIELD_CODEC = Codec.STRING.comapFlatMap(id -> {
        try {
            return DataResult.success(Field.valueOf(id.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException error) {
            return DataResult.error(() -> "Unknown TerraVista field: " + id);
        }
    }, field -> field.name().toLowerCase(Locale.ROOT));
    public static final MapCodec<TerrainField> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            PROFILE_CODEC.fieldOf("profile").forGetter(TerrainField::profile),
            FIELD_CODEC.fieldOf("field").forGetter(TerrainField::field)
    ).apply(instance, TerrainField::new));

    // Values contain only seeded numerical data, never the context/world used as a weak key.
    private static final Map<CompileContext, EnumMap<TerrainProfile, TerrainKernel>> KERNELS = new WeakHashMap<>();

    public enum Field {
        HEIGHT(TerrainKernel.Channel.HEIGHT),
        SURFACE(TerrainKernel.Channel.HEIGHT),
        CONTINENTS(TerrainKernel.Channel.CONTINENT),
        EROSION(TerrainKernel.Channel.EROSION),
        RIDGES(TerrainKernel.Channel.RIDGES),
        DEPTH(TerrainKernel.Channel.HEIGHT),
        RIVER(TerrainKernel.Channel.RIVER),
        LANDFORM(TerrainKernel.Channel.LANDFORM);

        private final TerrainKernel.Channel channel;

        Field(TerrainKernel.Channel channel) {
            this.channel = channel;
        }
    }

    @Override
    public DensitySampler compileSampler(CompileContext context) {
        TerrainKernel kernel;
        synchronized (KERNELS) {
            EnumMap<TerrainProfile, TerrainKernel> profiles =
                    KERNELS.computeIfAbsent(context, ignored -> new EnumMap<>(TerrainProfile.class));
            kernel = profiles.computeIfAbsent(profile, selected ->
                    new TerrainKernel(context.createRandom(TerraVista.id("terrain_seed")).nextLong(), selected));
        }
        return new DensitySampler() {
            @Override
            public float sampleValue(SamplerContext context, int x, int y, int z) {
                return value(column(kernel.cursor(), x, z), y);
            }

            @Override
            public void sampleVolume(SamplerContext context, DensityBuffer output, DensityVolume volume) {
                TerrainKernel.Cursor cursor = kernel.cursor();
                for (int z = 0; z < volume.sizeZ(); z++) {
                    for (int x = 0; x < volume.sizeX(); x++) {
                        float column = column(cursor, volume.blockX(x), volume.blockZ(z));
                        for (int y = 0; y < volume.sizeY(); y++) {
                            output.set(volume.indexUnchecked(x, y, z), value(column, volume.blockY(y)));
                        }
                    }
                }
            }

            private float column(TerrainKernel.Cursor cursor, int x, int z) {
                // Climate/spawn queries must not generate four erosion tiles just
                // to inspect a distant point. Only solid terrain needs filtered height.
                return field == Field.HEIGHT ? cursor.sample(field.channel, x, z)
                        : cursor.estimate(field.channel, x, z);
            }

            private float value(float column, int y) {
                return field == Field.DEPTH ? (column - y) / 128.0f : column;
            }
        };
    }

    @Override
    public DensityFunction rewriteChildren(DfRewriteRule rule) {
        return this;
    }

    @Override
    public Interval range() {
        return switch (field) {
            case HEIGHT, SURFACE -> Interval.of(8, 304);
            case CONTINENTS -> Interval.of(-1.1f, 1);
            case EROSION, RIDGES -> Interval.of(-1, 1);
            case DEPTH -> Interval.INFINITE;
            case RIVER, LANDFORM -> Interval.of(0, 1);
        };
    }

    @Override
    public int domainAxes() {
        return field == Field.DEPTH ? ALL_AXES : AXIS_X | AXIS_Z;
    }

    @Override
    public MapCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
