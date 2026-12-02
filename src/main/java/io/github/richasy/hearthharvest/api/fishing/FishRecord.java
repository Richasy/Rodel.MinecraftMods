package io.github.richasy.hearthharvest.api.fishing;

/**
 * Rich per-specimen provenance record carried only by live containers (Live Fish Bucket, Woven Keepnet),
 * Aquariums, Ecology Ponds, and mounted Trophy Plaques — keeping everyday culinary fish cleanly stackable.
 */
public record FishRecord(
    String speciesId,
    int lengthCm,
    FishGrade grade,
    FishVariant variant,
    String dimensionId,
    long caughtDay,
    String catcherName
) {
    public FishRecord {
        speciesId = speciesId == null || speciesId.isBlank() ? "minecraft:cod" : speciesId;
        lengthCm = Math.max(1, lengthCm);
        grade = grade == null ? FishGrade.STANDARD : grade;
        variant = variant == null ? FishVariant.NORMAL : variant;
        dimensionId = dimensionId == null || dimensionId.isBlank() ? "minecraft:overworld" : dimensionId;
        caughtDay = Math.max(0L, caughtDay);
        catcherName = catcherName == null ? "" : catcherName;
    }

    /** Creates a clean default specimen for a species (e.g. bred in a pond or quick-bucketed). */
    public static FishRecord createDefault(String speciesId, FishGrade grade, FishVariant variant, long day, String catcher) {
        FishSpeciesDef def = FishSpeciesCatalog.byId(speciesId).orElseGet(() -> FishSpeciesCatalog.all().getFirst());
        float factor = switch (grade == null ? FishGrade.STANDARD : grade) {
            case STANDARD -> 0.45F;
            case PLUMP -> 0.75F;
            case TROPHY -> 0.96F;
        };
        int len = Math.max(1, Math.round(def.minLengthCm() + (def.maxLengthCm() - def.minLengthCm()) * factor));
        return new FishRecord(def.id(), len, grade == null ? FishGrade.STANDARD : grade, variant == null ? FishVariant.NORMAL : variant, "minecraft:overworld", day, catcher);
    }
}
