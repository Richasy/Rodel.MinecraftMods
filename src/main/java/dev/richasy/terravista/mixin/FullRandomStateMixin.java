package dev.richasy.terravista.mixin;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import dev.richasy.terravista.upstream.data.worldgen.preset.PresetNoiseData;
import dev.richasy.terravista.upstream.data.worldgen.preset.settings.Preset;
import dev.richasy.terravista.upstream.world.worldgen.FTFRandomState;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.worldgen.full.UpstreamField;
import dev.richasy.terravista.worldgen.full.WorldSeedContext;
import dev.richasy.terravista.upstream.world.worldgen.biome.FTFClimateSampler;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RandomState.class)
public abstract class FullRandomStateMixin implements FTFRandomState {
    @Shadow @Final private long seed;
    @Shadow @Final private NoiseRouter router;
    @Unique private final Map<JsonElement, GeneratorContext> terravista$contexts = new ConcurrentHashMap<>();
    @Unique private final Map<Holder<Preset>, GeneratorContext> terravista$holders = new ConcurrentHashMap<>();

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/densityfunction/DensityFunctionCompiler;<init>(Lnet/minecraft/world/level/levelgen/densityfunction/DensityFunction$CompileContext;)V"), index = 0)
    private DensityFunction.CompileContext terravista$seedContext(DensityFunction.CompileContext context) {
        return UpstreamField.findPreset(router.continents()) == null ? context : new WorldSeedContext(context, this);
    }

    @Inject(method = "createClimateSampler", at = @At("RETURN"))
    private void terravista$bindClimate(CallbackInfoReturnable<Climate.Sampler> callback) {
        GeneratorContext context = generatorContext();
        if (context != null) {
            FTFClimateSampler sampler = (FTFClimateSampler)(Object) callback.getReturnValue();
            sampler.setUndergroundBiomeBandingPreset(context.preset, seed);
            sampler.setUndergroundBiomeSurfaceContext(context);
            sampler.setSpawnSearchCenter(context.preset.world().properties.spawnType
                    .getSearchCenter(context, context.preset.world().properties));
        }
    }

    @Override
    @Nullable
    public Preset preset() {
        Holder<Preset> preset = UpstreamField.findPreset(router.continents());
        return preset == null ? null : preset.value();
    }

    @Override
    @Nullable
    public GeneratorContext generatorContext() {
        Holder<Preset> preset = UpstreamField.findPreset(router.continents());
        return preset == null ? null : contextFor(preset);
    }

    @Override
    public GeneratorContext contextFor(Holder<Preset> holder) {
        return terravista$holders.computeIfAbsent(holder, value -> {
            Preset snapshot = value.value().copy();
            JsonElement key = Preset.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, snapshot).getOrThrow();
            return terravista$contexts.computeIfAbsent(key, ignored ->
                    GeneratorContext.makeCached(snapshot, PresetNoiseData.createLookup(snapshot), seed, 3, 2, false));
        });
    }
}
