package dev.richasy.terravista.worldgen.full;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetStrataNoise;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.tags.FTFBlockTags;
import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.upstream.world.worldgen.noise.module.Noise;
import dev.richasy.terravista.upstream.world.worldgen.surface.rule.StrataRule;
import dev.richasy.terravista.terrain.landscape.LandscapeMosaic;
import dev.richasy.terravista.terrain.landscape.SurfaceEcology;
import dev.richasy.terravista.terrain.landscape.SurfaceMaterials;
import dev.richasy.terravista.worldgen.nature.NaturalBlocks;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;

public record UpstreamSurfaceRule(MaterialRule input, Holder<Preset> preset) implements MaterialRule {
    public static final MapCodec<UpstreamSurfaceRule> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            MaterialRule.CODEC.fieldOf("input").forGetter(UpstreamSurfaceRule::input),
            Preset.CODEC.fieldOf("preset").forGetter(UpstreamSurfaceRule::preset)
    ).apply(instance, UpstreamSurfaceRule::new));

    @Override
    public RuleEvaluator compile(MaterialRuleContext context) {
        RuleEvaluator vanilla = input.compile(context);
        var defaultStone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        boolean natural = preset.value().terrain().general.ecosystemVersion == 1;
        if (!preset.value().miscellaneous().strataDecorator && !natural) {
            return (x, y, z) -> {
                var state = vanilla.tryApply(x, y, z);
                return state != null ? state : defaultStone;
            };
        }
        var owner = (FTFRandomState)(Object)((FullMaterialContext)(Object) context).terravista$randomState();
        var generator = owner.contextFor(preset);
        Holder<Noise> depth = generator.noiseLookup.getOrThrow(PresetStrataNoise.STRATA_DEPTH);
        StrataRule strata = new StrataRule(Identifier.parse("freeterraforged:overworld_strata"),
                generator.noiseLookup.getOrThrow(PresetStrataNoise.STRATA_SELECTOR), List.of(
                new StrataRule.Strata(FTFBlockTags.SOIL, depth, 3, 0, 1, 0.1f, 0.25f),
                new StrataRule.Strata(FTFBlockTags.SEDIMENT, depth, 3, 0, 2, 0.05f, 0.15f),
                new StrataRule.Strata(FTFBlockTags.CLAY, depth, 3, 0, 2, 0.05f, 0.1f),
                new StrataRule.Strata(FTFBlockTags.ROCK, depth, 3, 10, 30, 0.1f, 1.5f)), 100);
        RuleEvaluator geology = preset.value().miscellaneous().strataDecorator ? strata.compile(context) : (x, y, z) -> null;
        long habitatSeed = generator.worldSeed;
        boolean paintBiomes = preset.value().climate().ecotoneVersion >= 2;
        ThreadLocal<Column> columns = ThreadLocal.withInitial(Column::new);
        return (x, y, z) -> {
            var vanillaSurface = vanilla.tryApply(x, y, z);
            if (natural) {
                Column column = columns.get();
                if (column.cell == null || column.x != x || column.z != z) {
                    column.cell = generator.cache.provideAtChunk(x >> 4, z >> 4).lookup(x, z);
                    column.x = x;
                    column.z = z;
                    column.habitat = null;
                    if (paintBiomes && column.cell.natural != null && !UpstreamHydrology.isWater(column.cell)
                            && !column.cell.terrain.isDeepOcean() && !column.cell.terrain.isShallowOcean()
                            && column.cell.islandSkin == dev.richasy.terravista.terrain.landscape.IslandRelief.Skin.ORDINARY) {
                        column.habitat = LandscapeMosaic.selectLandHabitat(null, column.cell.natural,
                                column.cell.temperature, column.cell.moisture, generator.levels.waterY,
                                habitatSeed, x, z, column.cell.livingRegion, column.cell.regionWeight);
                    }
                }
                var cell = column.cell;
                int depthY = generator.levels.scale(cell.height) - y;
                int landformVer = preset.value().world().properties.islandLandformVersion;
                boolean keepSed = preset.value().climate().ecotoneVersion >= 2;
                var vanillaBase = NaturalBlocks.surfaceBase(vanillaSurface, keepSed);
                boolean snowCover = vanillaSurface != null && (vanillaSurface.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK)
                        || vanillaSurface.is(net.minecraft.world.level.block.Blocks.POWDER_SNOW));
                boolean wonderCliffBare = preset.value().terrain().general.wonderVersion >= 1
                        && cell.natural != null && cell.natural.wonderCliff() && snowCover;
                // For v6 rocky island cliffs and macro-wonders, apply world-Y non-periodic geological strata
                // across the full exposed cliff elevation BEFORE upstream depth-from-surface StrataRule runs,
                // preventing onion-skin chevrons from cutting up steep pillars, mesas, gorges and sea arches.
                if (depthY >= -1 && (vanillaBase != SurfaceMaterials.Base.OTHER || wonderCliffBare) && !UpstreamHydrology.isWater(cell)) {
                    boolean v6RockCliff = landformVer >= 6
                            && cell.islandSkin != dev.richasy.terravista.terrain.landscape.IslandRelief.Skin.ORDINARY
                            && cell.islandSkin != dev.richasy.terravista.terrain.landscape.IslandRelief.Skin.SAND;
                    if ((v6RockCliff && y >= generator.levels.waterY - 14)
                            || (landformVer >= 6 && cell.islandSkin == dev.richasy.terravista.terrain.landscape.IslandRelief.Skin.SAND && depthY <= 4)) {
                        var strataState = GeologicalStrata.islandV6(cell.islandSkin, cell.islandKind, cell.islandExposure,
                                x, y, z, depthY, generator.levels.waterY);
                        if (strataState != null) return strataState;
                    }
                    if (preset.value().terrain().general.wonderVersion >= 1 && cell.natural != null) {
                        boolean inWonder = cell.natural.wonderKind() != dev.richasy.terravista.terrain.landscape.GeologicalWonders.Kind.NONE
                                && cell.natural.wonderIntensity() > 0.14f;
                        boolean steepMountain = cell.natural.mountainExposure() > 0.44f && !cell.natural.volcanic();
                        boolean macroCliff = (cell.natural.tablelandCliff() > 0.22f
                                || cell.natural.coastalCliff() > 0.30f
                                || cell.natural.gorgeWall() > 0.28f) && !cell.natural.volcanic();
                        if ((inWonder && y >= generator.levels.waterY - 18)
                                || ((steepMountain || macroCliff) && depthY <= 12 && y >= generator.levels.waterY - 6)) {
                            var contState = GeologicalStrata.continental(cell.natural, x, y, z, depthY,
                                    generator.levels.waterY, cell.temperature, cell.moisture);
                            if (contState != null) return contState;
                        }
                    }
                }
                // Extend v6 island shingle/gravel and sand coastal facies seamlessly into the shallow nearshore seabed.
                if (landformVer >= 6 && cell.islandKind != dev.richasy.terravista.terrain.landscape.IslandRelief.Kind.LEGACY
                        && UpstreamHydrology.isWater(cell) && cell.terrain.isShallowOcean()
                        && depthY >= 0 && depthY <= 2 && y >= generator.levels.waterY - 6 && y <= generator.levels.waterY
                        && (vanillaBase == SurfaceMaterials.Base.SAND
                                || vanillaBase == SurfaceMaterials.Base.SOIL
                                || vanillaBase == SurfaceMaterials.Base.GRAVEL
                                || (vanillaSurface != null && vanillaSurface.is(net.minecraft.world.level.block.Blocks.GRAVEL)))) {
                    var shoreBed = GeologicalStrata.islandV6(dev.richasy.terravista.terrain.landscape.IslandRelief.Skin.SAND,
                            cell.islandKind, cell.islandExposure, x, y, z, depthY, generator.levels.waterY);
                    if (shoreBed != null) return shoreBed;
                }
                var surface = vanillaSurface != null ? vanillaSurface : geology.tryApply(x, y, z);
                var base = NaturalBlocks.surfaceBase(surface, keepSed);
                if (landformVer < 6 && depthY >= -1 && depthY <= 3 && base != SurfaceMaterials.Base.OTHER && !UpstreamHydrology.isWater(cell)) {
                    if (landformVer >= 5) {
                        var strataState = islandStrata(cell.islandSkin, x, y, z, depthY, generator.levels.waterY);
                        if (strataState != null) return strataState;
                    } else {
                        switch(cell.islandSkin) {
                            case SAND -> { return net.minecraft.world.level.block.Blocks.SAND.defaultBlockState(); }
                            case CLIFF -> { return net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(); }
                            case KARST_WALL -> { return (depthY>0 ? NaturalBlocks.LIMESTONE : NaturalBlocks.WEATHERED_LIMESTONE).defaultBlockState(); }
                            case VOLCANIC_ROCK -> { return (depthY>1 ? net.minecraft.world.level.block.Blocks.TUFF :
                                    net.minecraft.world.level.block.Blocks.ANDESITE).defaultBlockState(); }
                            default -> {}
                        }
                    }
                }
                var material = SurfaceMaterials.select(cell.natural, base,
                        cell.temperature, cell.moisture, depthY, y,
                        UpstreamHydrology.waterHeight(generator, cell), cell.terrain.isDeepOcean() || cell.terrain.isShallowOcean(),
                        cell.riverWaterLevel > 0);
                var replacement = NaturalBlocks.material(material);
                if (replacement != null) return replacement.defaultBlockState();
                if (column.habitat != null && depthY >= 0 && depthY <= 2 && !UpstreamHydrology.isWater(cell)) {
                    var painted = SurfaceMaterials.paintBiomeSurface(column.habitat, cell.natural, base,
                            habitatSeed, x, y, z, depthY, UpstreamHydrology.waterHeight(generator, cell),
                            cell.temperature, cell.moisture, cell.riverWaterLevel > 0);
                    var paintBlock = NaturalBlocks.material(painted);
                    if (paintBlock != null) return paintBlock.defaultBlockState();
                }
                return surface != null ? surface : defaultStone;
            }
            var fallback = vanillaSurface != null ? vanillaSurface : geology.tryApply(x, y, z);
            return fallback != null ? fallback : defaultStone;
        };
    }

    private static final class Column {
        private int x, z;
        private dev.richasy.terravista.upstream.world.worldgen.cell.Cell cell;
        private SurfaceEcology.Habitat habitat;
    }

    private static net.minecraft.world.level.block.state.BlockState islandStrata(
            dev.richasy.terravista.terrain.landscape.IslandRelief.Skin skin, int x, int y, int z, int depthY, int waterY) {
        if (skin == dev.richasy.terravista.terrain.landscape.IslandRelief.Skin.ORDINARY) return null;
        float wave = (float) (Math.sin(x * 0.045 + z * 0.032) * 2.2 + Math.cos(x * 0.021 - z * 0.051) * 1.5);
        float band = y + x * 0.13f - z * 0.10f + wave;
        int phase = Math.floorMod(Math.round(band), 16);
        return switch (skin) {
            case SAND -> (depthY >= 2 ? net.minecraft.world.level.block.Blocks.SANDSTONE
                    : net.minecraft.world.level.block.Blocks.SAND).defaultBlockState();
            case CLIFF -> {
                if (y <= waterY + 2 && depthY <= 1 && (phase == 0 || phase == 5 || phase == 11)) {
                    yield (phase == 5 ? net.minecraft.world.level.block.Blocks.GRAVEL
                            : net.minecraft.world.level.block.Blocks.COBBLESTONE).defaultBlockState();
                }
                if (phase == 7) yield net.minecraft.world.level.block.Blocks.CALCITE.defaultBlockState();
                if (phase == 6 || phase == 8) yield NaturalBlocks.WEATHERED_LIMESTONE.defaultBlockState();
                if (phase >= 11 && phase <= 13) yield net.minecraft.world.level.block.Blocks.ANDESITE.defaultBlockState();
                if (phase == 2) yield net.minecraft.world.level.block.Blocks.DIORITE.defaultBlockState();
                yield net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
            }
            case KARST_WALL -> {
                if (phase == 4 && depthY <= 1) yield net.minecraft.world.level.block.Blocks.CALCITE.defaultBlockState();
                if (phase == 12 && y <= waterY + 14 && depthY == 0) yield net.minecraft.world.level.block.Blocks.MOSSY_COBBLESTONE.defaultBlockState();
                yield (depthY > 0 ? NaturalBlocks.LIMESTONE : NaturalBlocks.WEATHERED_LIMESTONE).defaultBlockState();
            }
            case VOLCANIC_ROCK -> {
                if (phase == 1 || phase == 9) yield net.minecraft.world.level.block.Blocks.SMOOTH_BASALT.defaultBlockState();
                if (phase == 14 && depthY <= 1) yield net.minecraft.world.level.block.Blocks.BASALT.defaultBlockState();
                if (phase >= 5 && phase <= 6 && depthY >= 1) yield net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState();
                yield (depthY > 1 ? net.minecraft.world.level.block.Blocks.TUFF
                        : net.minecraft.world.level.block.Blocks.ANDESITE).defaultBlockState();
            }
            default -> null;
        };
    }

    @Override
    public MapCodec<? extends MaterialRule> codec() {
        return CODEC;
    }
}
