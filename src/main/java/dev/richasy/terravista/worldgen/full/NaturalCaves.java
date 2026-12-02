package dev.richasy.terravista.worldgen.full;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.Cell;
import dev.richasy.terravista.upstream.world.worldgen.densityfunction.tile.Tile;
import net.minecraft.core.Holder;
import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

public record NaturalCaves(DensityFunction input, Holder<Preset> preset) implements DensityFunction {
    public static final MapCodec<NaturalCaves> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            DensityFunction.CODEC.fieldOf("input").forGetter(NaturalCaves::input),
            Preset.CODEC.fieldOf("preset").forGetter(NaturalCaves::preset)
    ).apply(instance, NaturalCaves::new));

    @Override
    public DensitySampler compileSampler(CompileContext context) {
        if (!(context instanceof WorldSeedContext seeded)) {
            throw new IllegalStateException("Natural caves require the world-seeded terrain compiler");
        }
        GeneratorContext generator = seeded.owner().contextFor(preset);
        DensitySampler original = input.compileSampler(context);
        return new DensitySampler() {
            private final ThreadLocal<Column> columns = ThreadLocal.withInitial(Column::new);

            private Cell cell(int x, int z) {
                Column column = columns.get();
                if (column.cell == null || column.x != x || column.z != z) {
                    column.cell = generator.cache.provideAtChunk(x >> 4, z >> 4).lookup(x, z);
                    column.x = x;
                    column.z = z;
                }
                return column.cell;
            }

            @Override
            public float sampleValue(SamplerContext context, int x, int y, int z) {
                return seal(original.sampleValue(context, x, y, z), cell(x, z), generator, x, y, z);
            }

            @Override
            public void sampleVolume(SamplerContext context, DensityBuffer buffer, DensityVolume volume) {
                original.sampleVolume(context, buffer, volume);
                Tile tile = null;
                int lastX = Integer.MIN_VALUE, lastZ = Integer.MIN_VALUE;
                for (int z = 0; z < volume.sizeZ(); z++) {
                    int bz = volume.blockZ(z);
                    for (int x = 0; x < volume.sizeX(); x++) {
                        int bx = volume.blockX(x);
                        int tx = generator.cache.chunkToTile(bx >> 4), tz = generator.cache.chunkToTile(bz >> 4);
                        if (tile == null || tx != lastX || tz != lastZ) {
                            tile = generator.cache.provide(tx, tz);
                            lastX = tx;
                            lastZ = tz;
                        }
                        Cell cell = tile.lookup(bx, bz);
                        for (int y = 0; y < volume.sizeY(); y++) {
                            int i = volume.indexUnchecked(x, y, z);
                            buffer.set(i, seal(buffer.get(i), cell, generator, bx, volume.blockY(y), bz));
                        }
                    }
                }
            }
        };
    }

    private static float seal(float density, Cell cell, GeneratorContext generator, int x, int y, int z) {
        if (cell.natural == null) return density;
        int minY = -generator.preset.world().properties.worldDepth;
        return cell.natural.seal(density, x, y, z, generator.levels.scale(cell.height),
                generator.levels.waterY, minY, true);
    }

    private static final class Column {
        private int x, z;
        private Cell cell;
    }

    @Override
    public DensityFunction rewriteChildren(DfRewriteRule rule) {
        return new NaturalCaves(rule.rewrite(input), preset);
    }

    @Override
    public Interval range() { return Interval.INFINITE; }

    @Override
    public int domainAxes() { return ALL_AXES; }

    @Override
    public MapCodec<? extends DensityFunction> codec() { return CODEC; }
}
