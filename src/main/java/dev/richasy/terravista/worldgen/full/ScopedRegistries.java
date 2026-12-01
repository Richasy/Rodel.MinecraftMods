package dev.richasy.terravista.worldgen.full;

import com.mojang.serialization.Lifecycle;
import dev.richasy.terravista.TerraVista;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;

public final class ScopedRegistries {
    private final Map<ResourceKey<?>, HolderGetter<?>> lookups = new LinkedHashMap<>();

    public <T> void include(ResourceKey<? extends Registry<T>> key, HolderGetter<T> lookup) {
        lookups.put(key, lookup);
    }

    public <T> MappedRegistry<T> create(ResourceKey<? extends Registry<T>> key) {
        MappedRegistry<T> registry = new MappedRegistry<>(key, Lifecycle.stable());
        HolderGetter<T> pending = registry.createRegistrationLookup();
        @SuppressWarnings("unchecked")
        HolderGetter<T> base = (HolderGetter<T>) lookups.get(key);
        include(key, new HolderGetter<>() {
            @Override
            public Optional<Holder.Reference<T>> get(ResourceKey<T> entry) {
                if (entry.identifier().getNamespace().equals(TerraVista.MOD_ID)) {
                    return registry.get(entry).or(() -> pending.get(entry));
                }
                return registry.get(entry).or(() -> base == null ? Optional.empty() : base.get(entry))
                        .or(() -> pending.get(entry));
            }

            @Override
            public Optional<HolderSet.Named<T>> get(TagKey<T> tag) {
                return registry.get(tag).or(() -> base == null ? Optional.empty() : base.get(tag));
            }
        });
        return registry;
    }

    @SuppressWarnings("unchecked")
    public <T> HolderGetter<T> lookup(ResourceKey<? extends Registry<? extends T>> key) {
        HolderGetter<?> getter = lookups.get(key);
        if (getter == null) throw new IllegalArgumentException("No scoped registry " + key.identifier());
        return (HolderGetter<T>) getter;
    }

    public <T> BootstrapContext<T> bootstrap(MappedRegistry<T> registry) {
        return new BootstrapContext<>() {
            @Override
            public Holder.Reference<T> register(ResourceKey<T> key, T value) {
                return registry.register(key, value, RegistrationInfo.BUILT_IN);
            }

            @Override
            public <S> HolderGetter<S> lookup(ResourceKey<? extends Registry<? extends S>> key) {
                return ScopedRegistries.this.lookup(key);
            }

            @Override
            public <S> Stream<Holder.Reference<S>> listContextElements(ResourceKey<? extends Registry<? extends S>> key) {
                HolderGetter<S> getter = lookup(key);
                return getter instanceof HolderLookup<S> elements ? elements.listElements() : Stream.empty();
            }
        };
    }
}
