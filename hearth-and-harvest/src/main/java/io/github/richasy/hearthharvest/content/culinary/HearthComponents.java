package io.github.richasy.hearthharvest.content.culinary;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import io.github.richasy.hearthharvest.api.fishing.FishGrade;
import io.github.richasy.hearthharvest.api.fishing.FishRecord;
import io.github.richasy.hearthharvest.api.fishing.FishVariant;
import io.github.richasy.hearthharvest.api.fishing.RodTackleSpec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * Custom Minecraft 26.3 DataComponent registrations for Hearth & Harvest.
 */
public final class HearthComponents {
    public static final Codec<FishRecord> FISH_RECORD_CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.STRING.fieldOf("species").forGetter(FishRecord::speciesId),
        Codec.INT.optionalFieldOf("length_cm", 30).forGetter(FishRecord::lengthCm),
        Codec.STRING.optionalFieldOf("grade", FishGrade.STANDARD.serializedName()).xmap(FishGrade::fromName, FishGrade::serializedName).forGetter(FishRecord::grade),
        Codec.STRING.optionalFieldOf("variant", FishVariant.NORMAL.serializedName()).xmap(FishVariant::fromName, FishVariant::serializedName).forGetter(FishRecord::variant),
        Codec.STRING.optionalFieldOf("dimension", "minecraft:overworld").forGetter(FishRecord::dimensionId),
        Codec.LONG.optionalFieldOf("caught_day", 0L).forGetter(FishRecord::caughtDay),
        Codec.STRING.optionalFieldOf("catcher", "").forGetter(FishRecord::catcherName)
    ).apply(instance, FishRecord::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, FishRecord> FISH_RECORD_STREAM_CODEC = new StreamCodec<>() {
        @Override
        public FishRecord decode(RegistryFriendlyByteBuf buf) {
            String species = buf.readUtf(128);
            int lengthCm = buf.readVarInt();
            FishGrade grade = FishGrade.fromName(buf.readUtf(32));
            FishVariant variant = FishVariant.fromName(buf.readUtf(32));
            String dim = buf.readUtf(128);
            long day = buf.readVarLong();
            String catcher = buf.readUtf(64);
            return new FishRecord(species, lengthCm, grade, variant, dim, day, catcher);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, FishRecord rec) {
            buf.writeUtf(rec.speciesId(), 128);
            buf.writeVarInt(rec.lengthCm());
            buf.writeUtf(rec.grade().serializedName(), 32);
            buf.writeUtf(rec.variant().serializedName(), 32);
            buf.writeUtf(rec.dimensionId(), 128);
            buf.writeVarLong(rec.caughtDay());
            buf.writeUtf(rec.catcherName(), 64);
        }
    };

    public static final Codec<RodTackleSpec> ROD_TACKLE_CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.STRING.optionalFieldOf("hook", "").forGetter(RodTackleSpec::hookId),
        Codec.STRING.optionalFieldOf("bobber", "").forGetter(RodTackleSpec::bobberId),
        Codec.STRING.optionalFieldOf("bait", "").forGetter(RodTackleSpec::baitId)
    ).apply(instance, RodTackleSpec::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, RodTackleSpec> ROD_TACKLE_STREAM_CODEC = new StreamCodec<>() {
        @Override
        public RodTackleSpec decode(RegistryFriendlyByteBuf buf) {
            return new RodTackleSpec(buf.readUtf(128), buf.readUtf(128), buf.readUtf(128));
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, RodTackleSpec spec) {
            buf.writeUtf(spec.hookId(), 128);
            buf.writeUtf(spec.bobberId(), 128);
            buf.writeUtf(spec.baitId(), 128);
        }
    };

    /** Stores the underlying soup/stew item identifier inside a portable filled Copper Cup. */
    public static DataComponentType<Identifier> CUP_SOUP;
    /** Stores remaining watering charges (0..32) inside a Copper Watering Can. */
    public static DataComponentType<Integer> WATER_CHARGES;
    /** Optional culinary grade ("plump" or "trophy"; absent means standard so regular fish stack). */
    public static DataComponentType<String> FISH_GRADE;
    /** Full live/trophy specimen record carried by Live Fish Buckets, plaques, and keepnets. */
    public static DataComponentType<FishRecord> FISH_RECORD;
    /** Modular hook/bobber/bait customization attached to any fishing rod. */
    public static DataComponentType<RodTackleSpec> ROD_TACKLE;
    /** Live fish specimens stored inside a portable Woven Keepnet (up to 8). */
    public static DataComponentType<List<FishRecord>> KEEPNET_FISH;
    /** Target species and minimum grade encoded on a Seasonal Catch Order slip ("species|grade"). */
    public static DataComponentType<String> ORDER_TARGET;
    /** Optional cellar aging maturity tier ("aged" or "reserve"; absent means fresh). */
    public static DataComponentType<String> VINTAGE_TIER;
    /** Optional tabletop seasoning drizzle attached to plated or crafted dishes. */
    public static DataComponentType<String> SEASONING;

    private HearthComponents() {}

    public static void register() {
        CUP_SOUP = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            HearthHarvestApi.id("cup_soup"),
            DataComponentType.<Identifier>builder()
                .persistent(Identifier.CODEC)
                .networkSynchronized(Identifier.STREAM_CODEC)
                .build()
        );
        WATER_CHARGES = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            HearthHarvestApi.id("water_charges"),
            DataComponentType.<Integer>builder()
                .persistent(Codec.INT)
                .networkSynchronized(ByteBufCodecs.VAR_INT)
                .build()
        );
        FISH_GRADE = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            HearthHarvestApi.id("fish_grade"),
            DataComponentType.<String>builder()
                .persistent(Codec.STRING)
                .networkSynchronized(ByteBufCodecs.STRING_UTF8)
                .build()
        );
        FISH_RECORD = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            HearthHarvestApi.id("fish_record"),
            DataComponentType.<FishRecord>builder()
                .persistent(FISH_RECORD_CODEC)
                .networkSynchronized(FISH_RECORD_STREAM_CODEC)
                .build()
        );
        ROD_TACKLE = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            HearthHarvestApi.id("rod_tackle"),
            DataComponentType.<RodTackleSpec>builder()
                .persistent(ROD_TACKLE_CODEC)
                .networkSynchronized(ROD_TACKLE_STREAM_CODEC)
                .build()
        );
        KEEPNET_FISH = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            HearthHarvestApi.id("keepnet_fish"),
            DataComponentType.<List<FishRecord>>builder()
                .persistent(FISH_RECORD_CODEC.listOf())
                .networkSynchronized(FISH_RECORD_STREAM_CODEC.apply(ByteBufCodecs.list()))
                .build()
        );
        ORDER_TARGET = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            HearthHarvestApi.id("order_target"),
            DataComponentType.<String>builder()
                .persistent(Codec.STRING)
                .networkSynchronized(ByteBufCodecs.STRING_UTF8)
                .build()
        );
        VINTAGE_TIER = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            HearthHarvestApi.id("vintage_tier"),
            DataComponentType.<String>builder()
                .persistent(Codec.STRING)
                .networkSynchronized(ByteBufCodecs.STRING_UTF8)
                .build()
        );
        SEASONING = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            HearthHarvestApi.id("seasoning"),
            DataComponentType.<String>builder()
                .persistent(Codec.STRING)
                .networkSynchronized(ByteBufCodecs.STRING_UTF8)
                .build()
        );
    }
}
