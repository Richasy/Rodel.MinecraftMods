package io.github.richasy.hearthharvest.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.richasy.hearthharvest.HearthAndHarvest;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Loads and persists {@link HearthConfig} from {@code config/hearthharvest-common.json}
 * with section-aware default completion, seamless v0.1 flat-file migration, value clamping,
 * and automatic recovery to defaults on corrupt JSON.
 */
public final class HearthConfigLoader {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "hearthharvest-common.json";
    private static volatile HearthConfig current = HearthConfig.DEFAULTS;

    private HearthConfigLoader() {}

    /** Returns the active immutable configuration snapshot. */
    public static HearthConfig current() {
        return current;
    }

    /** Overrides the active configuration in-memory (intended for tests). */
    public static void overrideForTest(HearthConfig config) {
        current = config == null ? HearthConfig.DEFAULTS : config.validated();
    }

    /** Loads from the standard Fabric config directory, writing defaults if absent. */
    public static HearthConfig loadDefault() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
        current = loadFrom(path);
        return current;
    }

    /** Loads and validates configuration from an explicit file path. */
    public static HearthConfig loadFrom(Path path) {
        if (!Files.exists(path)) {
            saveTo(path, HearthConfig.DEFAULTS);
            return HearthConfig.DEFAULTS;
        }
        try {
            String raw = Files.readString(path, StandardCharsets.UTF_8);
            JsonElement rootElement = JsonParser.parseString(raw);
            if (!rootElement.isJsonObject()) {
                saveTo(path, HearthConfig.DEFAULTS);
                return HearthConfig.DEFAULTS;
            }
            JsonObject root = rootElement.getAsJsonObject();
            HearthConfig parsed = isLegacyFlatLayout(root)
                ? parseLegacyFlat(root)
                : parseGrouped(root);
            return parsed.validated();
        } catch (IOException | JsonParseException | IllegalStateException ex) {
            HearthAndHarvest.LOGGER.warn("Failed to read {}, falling back to defaults: {}", path, ex.getMessage());
            return HearthConfig.DEFAULTS;
        }
    }

    /** Persists a configuration snapshot via UTF-8 JSON. */
    public static void saveTo(Path path, HearthConfig config) {
        try {
            Path parent = path.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(path, GSON.toJson(config.validated()) + "\n", StandardCharsets.UTF_8);
        } catch (IOException ex) {
            HearthAndHarvest.LOGGER.warn("Failed to save {}: {}", path, ex.getMessage());
        }
    }

    private static boolean isLegacyFlatLayout(JsonObject root) {
        return !root.has("world")
            && !root.has("farming")
            && !root.has("cooking")
            && !root.has("brewing")
            && !root.has("culinary")
            && !root.has("tasteJournal")
            && !root.has("visuals")
            && !root.has("fishing")
            && !root.has("scenarioEffects")
            && (root.has("cookingSpeedMultiplier")
                || root.has("enableKnifeStrawDrops")
                || root.has("richSoilBonusGrowthChance")
                || root.has("enableVanillaSoupEffects"));
    }

    private static HearthConfig parseLegacyFlat(JsonObject flat) {
        HearthConfig.WorldConfig dw = HearthConfig.WorldConfig.DEFAULTS;
        HearthConfig.FarmingConfig df = HearthConfig.FarmingConfig.DEFAULTS;
        HearthConfig.CookingConfig dc = HearthConfig.CookingConfig.DEFAULTS;
        HearthConfig.CulinaryConfig du = HearthConfig.CulinaryConfig.DEFAULTS;

        return new HearthConfig(
            new HearthConfig.WorldConfig(
                boolOr(flat, "enableWildCropWorldGen", dw.enableWildCropWorldGen()),
                boolOr(flat, "enableFarmerVillagerTrades", dw.enableFarmerVillagerTrades()),
                boolOr(flat, "enableChestLootInjection", dw.enableChestLootInjection()),
                boolOr(flat, "enableKnifeStrawDrops", dw.enableKnifeStrawDrops()),
                boolOr(flat, "enableKnifeMobDrops", dw.enableKnifeMobDrops()),
                dw.enableCulinaryStructures(),
                dw.enableChefVillager(),
                dw.crabTrapBaseCatchTicks()
            ),
            new HearthConfig.FarmingConfig(
                floatOr(flat, "richSoilBonusGrowthChance", df.richSoilBonusGrowthChance()),
                floatOr(flat, "richSoilFarmlandBonusGrowthChance", df.richSoilFarmlandBonusGrowthChance()),
                floatOr(flat, "organicCompostBaseChance", df.organicCompostBaseChance()),
                df.enableRightClickHarvest(),
                df.sprinklerRadius(),
                df.sprinklerGrowthIntervalTicks(),
                df.sprinklerGrowthChance(),
                df.scarecrowRadius(),
                df.scarecrowGrowthChance(),
                df.wateringCanGrowthChance()
            ),
            new HearthConfig.CookingConfig(
                floatOr(flat, "cookingSpeedMultiplier", dc.cookingSpeedMultiplier()),
                boolOr(flat, "enableDispenserCuttingBoard", dc.enableDispenserCuttingBoard()),
                dc.enableInWorldWorkstationInteractions(),
                dc.cuttingBoardChopsRequired(),
                dc.potStirProgressBoostRatio(),
                dc.potStirCooldownTicks(),
                dc.skilletFlipSpeedBonusMultiplier(),
                dc.enableWorkstationSlotLocking()
            ),
            HearthConfig.BrewingConfig.DEFAULTS,
            new HearthConfig.CulinaryConfig(
                boolOr(flat, "enableVanillaSoupEffects", du.enableVanillaSoupEffects()),
                boolOr(flat, "enablePumpkinPieSneakPlace", du.enablePumpkinPieSneakPlace()),
                du.enableFoodTablePlating(),
                du.enableDirectEatFromTable()
            ),
            HearthConfig.TasteJournalConfig.DEFAULTS,
            HearthConfig.ClientVisualConfig.DEFAULTS,
            HearthConfig.FishingConfig.DEFAULTS,
            HearthConfig.ScenarioEffectsConfig.DEFAULTS
        );
    }

    private static HearthConfig parseGrouped(JsonObject root) {
        JsonObject w = objOrEmpty(root, "world");
        JsonObject f = objOrEmpty(root, "farming");
        JsonObject c = objOrEmpty(root, "cooking");
        JsonObject b = objOrEmpty(root, "brewing");
        JsonObject u = objOrEmpty(root, "culinary");
        JsonObject t = objOrEmpty(root, "tasteJournal");
        JsonObject v = objOrEmpty(root, "visuals");
        JsonObject fi = objOrEmpty(root, "fishing");
        JsonObject se = objOrEmpty(root, "scenarioEffects");

        HearthConfig.WorldConfig dw = HearthConfig.WorldConfig.DEFAULTS;
        HearthConfig.FarmingConfig df = HearthConfig.FarmingConfig.DEFAULTS;
        HearthConfig.CookingConfig dc = HearthConfig.CookingConfig.DEFAULTS;
        HearthConfig.BrewingConfig db = HearthConfig.BrewingConfig.DEFAULTS;
        HearthConfig.CulinaryConfig du = HearthConfig.CulinaryConfig.DEFAULTS;
        HearthConfig.TasteJournalConfig dt = HearthConfig.TasteJournalConfig.DEFAULTS;
        HearthConfig.ClientVisualConfig dv = HearthConfig.ClientVisualConfig.DEFAULTS;
        HearthConfig.FishingConfig dfi = HearthConfig.FishingConfig.DEFAULTS;
        HearthConfig.ScenarioEffectsConfig dse = HearthConfig.ScenarioEffectsConfig.DEFAULTS;

        return new HearthConfig(
            new HearthConfig.WorldConfig(
                boolOr(w, "enableWildCropWorldGen", dw.enableWildCropWorldGen()),
                boolOr(w, "enableFarmerVillagerTrades", dw.enableFarmerVillagerTrades()),
                boolOr(w, "enableChestLootInjection", dw.enableChestLootInjection()),
                boolOr(w, "enableKnifeStrawDrops", dw.enableKnifeStrawDrops()),
                boolOr(w, "enableKnifeMobDrops", dw.enableKnifeMobDrops()),
                boolOr(w, "enableCulinaryStructures", dw.enableCulinaryStructures()),
                boolOr(w, "enableChefVillager", dw.enableChefVillager()),
                intOr(w, "crabTrapBaseCatchTicks", dw.crabTrapBaseCatchTicks())
            ),
            new HearthConfig.FarmingConfig(
                floatOr(f, "richSoilBonusGrowthChance", df.richSoilBonusGrowthChance()),
                floatOr(f, "richSoilFarmlandBonusGrowthChance", df.richSoilFarmlandBonusGrowthChance()),
                floatOr(f, "organicCompostBaseChance", df.organicCompostBaseChance()),
                boolOr(f, "enableRightClickHarvest", df.enableRightClickHarvest()),
                intOr(f, "sprinklerRadius", df.sprinklerRadius()),
                intOr(f, "sprinklerGrowthIntervalTicks", df.sprinklerGrowthIntervalTicks()),
                floatOr(f, "sprinklerGrowthChance", df.sprinklerGrowthChance()),
                intOr(f, "scarecrowRadius", df.scarecrowRadius()),
                floatOr(f, "scarecrowGrowthChance", df.scarecrowGrowthChance()),
                floatOr(f, "wateringCanGrowthChance", df.wateringCanGrowthChance())
            ),
            new HearthConfig.CookingConfig(
                floatOr(c, "cookingSpeedMultiplier", dc.cookingSpeedMultiplier()),
                boolOr(c, "enableDispenserCuttingBoard", dc.enableDispenserCuttingBoard()),
                boolOr(c, "enableInWorldWorkstationInteractions", dc.enableInWorldWorkstationInteractions()),
                intOr(c, "cuttingBoardChopsRequired", dc.cuttingBoardChopsRequired()),
                floatOr(c, "potStirProgressBoostRatio", dc.potStirProgressBoostRatio()),
                intOr(c, "potStirCooldownTicks", dc.potStirCooldownTicks()),
                floatOr(c, "skilletFlipSpeedBonusMultiplier", dc.skilletFlipSpeedBonusMultiplier()),
                boolOr(c, "enableWorkstationSlotLocking", dc.enableWorkstationSlotLocking())
            ),
            new HearthConfig.BrewingConfig(
                floatOr(b, "kegFermentSpeedMultiplier", db.kegFermentSpeedMultiplier()),
                floatOr(b, "cheeseAgingChance", db.cheeseAgingChance()),
                boolOr(b, "enableTipsyEffect", db.enableTipsyEffect()),
                floatOr(b, "kettleBrewSpeedMultiplier", db.kettleBrewSpeedMultiplier()),
                boolOr(b, "enableCopperCupPouring", db.enableCopperCupPouring()),
                boolOr(b, "enableCellarVintageAging", db.enableCellarVintageAging()),
                floatOr(b, "cellarAgingSpeedMultiplier", db.cellarAgingSpeedMultiplier())
            ),
            new HearthConfig.CulinaryConfig(
                boolOr(u, "enableVanillaSoupEffects", du.enableVanillaSoupEffects()),
                boolOr(u, "enablePumpkinPieSneakPlace", du.enablePumpkinPieSneakPlace()),
                boolOr(u, "enableFoodTablePlating", du.enableFoodTablePlating()),
                boolOr(u, "enableDirectEatFromTable", du.enableDirectEatFromTable()),
                boolOr(u, "enableTableBanquetSynergy", du.enableTableBanquetSynergy()),
                intOr(u, "banquetMinCategories", du.banquetMinCategories()),
                intOr(u, "banquetShareRadius", du.banquetShareRadius())
            ),
            new HearthConfig.TasteJournalConfig(
                boolOr(t, "enabled", dt.enabled()),
                boolOr(t, "allowEatUntastedWhenFull", dt.allowEatUntastedWhenFull()),
                intOr(t, "dishesPerBonusHeart", dt.dishesPerBonusHeart()),
                intOr(t, "maxBonusHearts", dt.maxBonusHearts()),
                boolOr(t, "announceNewDishes", dt.announceNewDishes())
            ),
            new HearthConfig.ClientVisualConfig(
                boolOr(v, "enableFoodEffectTooltips", dv.enableFoodEffectTooltips()),
                boolOr(v, "enableEatingAnimations", dv.enableEatingAnimations()),
                floatOr(v, "eatingAnimationIntensity", dv.eatingAnimationIntensity()),
                boolOr(v, "enableDynamicPotBroth", dv.enableDynamicPotBroth())
            ),
            new HearthConfig.FishingConfig(
                stringOr(fi, "reelMode", dfi.reelMode()),
                boolOr(fi, "enableWaterShoals", dfi.enableWaterShoals()),
                floatOr(fi, "shoalSpawnChance", dfi.shoalSpawnChance()),
                floatOr(fi, "rareVariantBaseChance", dfi.rareVariantBaseChance()),
                floatOr(fi, "treasureBubbleChance", dfi.treasureBubbleChance()),
                intOr(fi, "pondScanMaxBlocks", dfi.pondScanMaxBlocks()),
                intOr(fi, "pondCycleTicks", dfi.pondCycleTicks()),
                intOr(fi, "aquariumMaxVisualFish", dfi.aquariumMaxVisualFish()),
                boolOr(fi, "enableCrateUnboxingRitual", dfi.enableCrateUnboxingRitual()),
                boolOr(fi, "enableBlindBoxPity", dfi.enableBlindBoxPity()),
                intOr(fi, "blindBoxPityThreshold", dfi.blindBoxPityThreshold())
            ),
            new HearthConfig.ScenarioEffectsConfig(
                boolOr(se, "enabled", dse.enabled()),
                floatOr(se, "durationMultiplier", dse.durationMultiplier()),
                boolOr(se, "enableSeaStride", dse.enableSeaStride()),
                boolOr(se, "enableAnglerInstinct", dse.enableAnglerInstinct()),
                boolOr(se, "enableHearthWarmth", dse.enableHearthWarmth()),
                boolOr(se, "enableVoidGrace", dse.enableVoidGrace()),
                boolOr(se, "enableArtisanReach", dse.enableArtisanReach())
            )
        );
    }

    private static JsonObject objOrEmpty(JsonObject parent, String key) {
        JsonElement el = parent.get(key);
        return el != null && el.isJsonObject() ? el.getAsJsonObject() : new JsonObject();
    }

    private static boolean boolOr(JsonObject obj, String key, boolean fallback) {
        JsonElement el = obj.get(key);
        if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isBoolean()) {
            return el.getAsBoolean();
        }
        return fallback;
    }

    private static float floatOr(JsonObject obj, String key, float fallback) {
        JsonElement el = obj.get(key);
        if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
            return el.getAsFloat();
        }
        return fallback;
    }

    private static int intOr(JsonObject obj, String key, int fallback) {
        JsonElement el = obj.get(key);
        if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
            return el.getAsInt();
        }
        return fallback;
    }

    private static String stringOr(JsonObject obj, String key, String fallback) {
        JsonElement el = obj.get(key);
        if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
            return el.getAsString();
        }
        return fallback;
    }
}
