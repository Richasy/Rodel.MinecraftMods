package io.github.richasy.hearthharvest.integration;

import io.github.richasy.hearthharvest.api.tag.HearthTags;
import io.github.richasy.hearthharvest.config.HearthConfigLoader;
import io.github.richasy.hearthharvest.content.registry.HearthBlocks;
import io.github.richasy.hearthharvest.content.registry.HearthItems;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.advancements.predicates.ItemPredicate;
import net.minecraft.advancements.predicates.entity.EntityEquipmentPredicate;
import net.minecraft.advancements.predicates.entity.EntityFlagsPredicate;
import net.minecraft.advancements.predicates.entity.EntityPredicate;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.EnchantRandomlyFunction;
import net.minecraft.world.level.storage.loot.functions.EnchantWithLevelsFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemDamageFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemEntityPropertyCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.predicates.MatchTool;
import net.minecraft.world.level.storage.loot.providers.number.floats.ContextFloatProviders;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

import java.util.Optional;
import java.util.Set;

/**
 * Injects knife-gated straw harvesting, mob scavenging (raw/smoked ham, leather, feathers, string,
 * rabbit hide, shulker shells), illager/zombie onion drops, and all 14 vanilla structure chest loot
 * pools via Fabric Loot API v3.
 */
public final class LootTableIntegration {
    private static final ResourceKey<LootTable> PIG_LOOT = entityLoot("pig");
    private static final ResourceKey<LootTable> HOGLIN_LOOT = entityLoot("hoglin");
    private static final ResourceKey<LootTable> STRIDER_LOOT = entityLoot("strider");
    private static final ResourceKey<LootTable> SILVERFISH_LOOT = entityLoot("silverfish");
    private static final ResourceKey<LootTable> CHICKEN_LOOT = entityLoot("chicken");
    private static final ResourceKey<LootTable> RABBIT_LOOT = entityLoot("rabbit");
    private static final ResourceKey<LootTable> SHULKER_LOOT = entityLoot("shulker");
    private static final Set<ResourceKey<LootTable>> LEATHER_MOBS = Set.of(
        entityLoot("cow"), entityLoot("mooshroom"), entityLoot("horse"),
        entityLoot("donkey"), entityLoot("mule"), entityLoot("llama"), entityLoot("trader_llama")
    );
    private static final Set<ResourceKey<LootTable>> SPIDER_MOBS = Set.of(
        entityLoot("spider"), entityLoot("cave_spider")
    );
    private static final Set<ResourceKey<LootTable>> ONION_MOBS = Set.of(
        entityLoot("pillager"), entityLoot("evoker"), entityLoot("vindicator"),
        entityLoot("zombie"), entityLoot("husk"), entityLoot("zombie_villager")
    );

    private LootTableIntegration() {}

    public static void register() {
        LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
            if (!source.isBuiltin()) {
                return;
            }
            HolderGetter<Item> items = registries.lookupOrThrow(Registries.ITEM);

            if (HearthConfigLoader.current().world().enableKnifeStrawDrops()) {
                if (matchesKey(key, Blocks.SHORT_GRASS.getLootTable())
                    || matchesKey(key, Blocks.TALL_GRASS.getLootTable())) {
                    tableBuilder.withPool(knifeStrawPool(items, 0.2F));
                } else if (matchesKey(key, HearthBlocks.SANDY_SHRUB.getLootTable())) {
                    tableBuilder.withPool(knifeStrawPool(items, 0.3F));
                } else if (matchesKey(key, Blocks.WHEAT.getLootTable())) {
                    tableBuilder.withPool(knifeStrawPool(items, 0.5F));
                } else if (matchesKey(key, HearthBlocks.RICE_CROP_PANICLES.getLootTable())) {
                    tableBuilder.withPool(knifeStrawPool(items, 1.0F));
                }
            }

            if (HearthConfigLoader.current().world().enableKnifeMobDrops()) {
                if (PIG_LOOT.equals(key)) {
                    tableBuilder.withPool(knifeMobDropPool(items, HearthItems.HAM, 0.5F, false));
                    tableBuilder.withPool(knifeMobDropPool(items, HearthItems.SMOKED_HAM, 0.5F, true));
                } else if (HOGLIN_LOOT.equals(key)) {
                    tableBuilder.withPool(knifeMobDropPool(items, HearthItems.HAM, 1.0F, false));
                    tableBuilder.withPool(knifeMobDropPool(items, HearthItems.SMOKED_HAM, 1.0F, true));
                    tableBuilder.withPool(knifeMobDropPool(items, HearthItems.HOGLIN_LOIN, 0.85F, false));
                    tableBuilder.withPool(knifeMobDropPool(items, HearthItems.COOKED_HOGLIN_LOIN, 0.85F, true));
                } else if (STRIDER_LOOT.equals(key)) {
                    tableBuilder.withPool(knifeMobDropPool(items, HearthItems.STRIDER_SLICE, 1.0F, null));
                } else if (SILVERFISH_LOOT.equals(key)) {
                    tableBuilder.withPool(knifeMobDropPool(items, HearthItems.SILVERFISH_EGGS, 0.65F, null));
                } else if (CHICKEN_LOOT.equals(key)) {
                    tableBuilder.withPool(knifeMobDropPool(items, Items.FEATHER, 1.0F, null));
                } else if (LEATHER_MOBS.contains(key)) {
                    tableBuilder.withPool(knifeMobDropPool(items, Items.LEATHER, 1.0F, null));
                } else if (RABBIT_LOOT.equals(key)) {
                    tableBuilder.withPool(knifeMobDropPool(items, Items.RABBIT_HIDE, 1.0F, null));
                } else if (SHULKER_LOOT.equals(key)) {
                    tableBuilder.withPool(knifeMobDropPool(items, Items.SHULKER_SHELL, 1.0F, null));
                    tableBuilder.withPool(knifeMobDropPool(items, HearthItems.SHULKER_MEAT, 0.75F, null));
                } else if (SPIDER_MOBS.contains(key)) {
                    tableBuilder.withPool(knifeMobDropPool(items, Items.STRING, 1.0F, null));
                }
            }

            if (matchesKey(key, Blocks.COCOA.getLootTable())) {
                tableBuilder.withPool(LootPool.lootPool()
                    .add(LootItem.lootTableItem(HearthItems.COFFEE_BEANS))
                    .when(LootItemRandomChanceCondition.randomChance(0.35F)));
            }

            if (matchesKey(key, HearthBlocks.RICH_SOIL.getLootTable())
                || matchesKey(key, HearthBlocks.ORGANIC_COMPOST.getLootTable())) {
                tableBuilder.withPool(LootPool.lootPool()
                    .add(LootItem.lootTableItem(HearthItems.GARDEN_WORM).apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 2))))
                    .when(LootItemRandomChanceCondition.randomChance(0.22F)));
            }

            if (ONION_MOBS.contains(key)) {
                tableBuilder.withPool(LootPool.lootPool()
                    .add(LootItem.lootTableItem(HearthItems.ONION))
                    .when(LootItemKilledByPlayerCondition.killedByPlayer())
                    .when(LootItemRandomChanceCondition.randomChance(0.02F)));
            }

            if (HearthConfigLoader.current().world().enableChestLootInjection()) {
                injectChestLoot(key, tableBuilder, registries);
            }
        });
    }

    private static ResourceKey<LootTable> entityLoot(String entityId) {
        return ResourceKey.create(Registries.LOOT_TABLE, Identifier.withDefaultNamespace("entities/" + entityId));
    }

    private static boolean matchesKey(ResourceKey<LootTable> actual, Optional<ResourceKey<LootTable>> expected) {
        return expected.isPresent() && expected.get().equals(actual);
    }

    private static LootPool.Builder knifeStrawPool(HolderGetter<Item> items, float chance) {
        LootPool.Builder pool = LootPool.lootPool()
            .add(LootItem.lootTableItem(HearthItems.STRAW))
            .when(MatchTool.toolMatches(ItemPredicate.Builder.item().of(items, HearthTags.Items.STRAW_HARVESTERS)));
        if (chance < 1.0F) {
            pool.when(LootItemRandomChanceCondition.randomChance(chance));
        }
        return pool;
    }

    private static LootPool.Builder knifeMobDropPool(HolderGetter<Item> items, Item drop, float chance, Boolean onFire) {
        EntityPredicate.Builder killerWithKnife = EntityPredicate.Builder.entity()
            .equipment(EntityEquipmentPredicate.Builder.equipment()
                .mainhand(ItemPredicate.Builder.item().of(items, HearthTags.Items.KNIVES)));
        LootPool.Builder pool = LootPool.lootPool()
            .add(LootItem.lootTableItem(drop))
            .when(LootItemEntityPropertyCondition.hasProperties(LootContext.EntityTarget.ATTACKER, killerWithKnife));
        if (onFire != null) {
            pool.when(LootItemEntityPropertyCondition.hasProperties(
                LootContext.EntityTarget.THIS,
                EntityPredicate.Builder.entity().flags(EntityFlagsPredicate.Builder.flags().setOnFire(onFire))
            ));
        }
        if (chance < 1.0F) {
            pool.when(LootItemRandomChanceCondition.randomChance(chance));
        }
        return pool;
    }

    private static void injectChestLoot(ResourceKey<LootTable> key, LootTable.Builder table, HolderLookup.Provider registries) {
        HolderGetter<Enchantment> enchants = registries.lookupOrThrow(Registries.ENCHANTMENT);

        if (BuiltInLootTables.ABANDONED_MINESHAFT.equals(key)) {
            table.withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(HearthItems.COOKING_POT))
                .add(LootItem.lootTableItem(HearthItems.COPPER_CUP).apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 3))))
                .add(LootItem.lootTableItem(HearthItems.SKILLET)
                    .apply(SetItemDamageFunction.setDamage(ContextFloatProviders.between(0.15F, 0.8F))))
                .add(EmptyLootItem.emptyItem().setWeight(6)));
            table.withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.between(1, 4))
                .add(LootItem.lootTableItem(HearthItems.TOMATO_SEEDS).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 4))))
                .add(LootItem.lootTableItem(HearthItems.CABBAGE_SEEDS).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 4))))
                .add(LootItem.lootTableItem(HearthItems.RICE).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 4))))
                .add(LootItem.lootTableItem(HearthItems.CAVE_CARROT).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 5))))
                .add(EmptyLootItem.emptyItem().setWeight(2)));
            table.withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(3))
                .add(LootItem.lootTableItem(HearthItems.ROPE).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 12))))
                .add(EmptyLootItem.emptyItem().setWeight(2)));
        } else if (BuiltInLootTables.BASTION_HOGLIN_STABLE.equals(key)) {
            table.withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(HearthItems.DIAMOND_KNIFE)
                    .apply(SetItemDamageFunction.setDamage(ContextFloatProviders.between(0.15F, 0.8F)))
                    .apply(EnchantRandomlyFunction.randomApplicableEnchantment(enchants)))
                .add(LootItem.lootTableItem(HearthItems.GOLDEN_KNIFE).setWeight(2)
                    .apply(EnchantRandomlyFunction.randomApplicableEnchantment(enchants)))
                .add(EmptyLootItem.emptyItem().setWeight(2)));
            table.withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.between(1, 2))
                .add(LootItem.lootTableItem(HearthItems.HAM).setWeight(4).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 5))))
                .add(LootItem.lootTableItem(HearthItems.SMOKED_HAM).setWeight(2).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 5))))
                .add(LootItem.lootTableItem(HearthItems.CHILI_SEEDS).setWeight(3).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 4))))
                .add(EmptyLootItem.emptyItem().setWeight(2)));
        } else if (BuiltInLootTables.BASTION_TREASURE.equals(key)) {
            table.withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(HearthItems.DIAMOND_KNIFE)
                    .apply(SetItemDamageFunction.setDamage(ContextFloatProviders.between(0.8F, 1.0F)))
                    .apply(EnchantRandomlyFunction.randomApplicableEnchantment(enchants)))
                .add(LootItem.lootTableItem(HearthItems.DIAMOND_KNIFE))
                .add(EmptyLootItem.emptyItem().setWeight(6)));
        } else if (BuiltInLootTables.END_CITY_TREASURE.equals(key)) {
            table.withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(HearthItems.DIAMOND_KNIFE)
                    .apply(EnchantWithLevelsFunction.enchantWithLevels(enchants, ContextIntProviders.between(20, 39))))
                .add(LootItem.lootTableItem(HearthItems.IRON_KNIFE)
                    .apply(EnchantWithLevelsFunction.enchantWithLevels(enchants, ContextIntProviders.between(20, 39))))
                .add(LootItem.lootTableItem(HearthItems.CHORUS_FRUIT_WINE).setWeight(2))
                .add(EmptyLootItem.emptyItem().setWeight(6)));
        } else if (BuiltInLootTables.PILLAGER_OUTPOST.equals(key)) {
            table.withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.between(1, 2))
                .add(LootItem.lootTableItem(HearthItems.ONION).setWeight(5).apply(SetItemCountFunction.setCount(ContextIntProviders.between(4, 12))))
                .add(LootItem.lootTableItem(HearthItems.ONION_CRATE).setWeight(2).apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 3))))
                .add(EmptyLootItem.emptyItem().setWeight(2)));
        } else if (BuiltInLootTables.RUINED_PORTAL.equals(key)) {
            table.withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(HearthItems.GOLDEN_KNIFE)
                    .apply(EnchantRandomlyFunction.randomApplicableEnchantment(enchants)))
                .add(EmptyLootItem.emptyItem().setWeight(3)));
        } else if (BuiltInLootTables.SHIPWRECK_SUPPLY.equals(key)) {
            table.withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.between(1, 2))
                .add(LootItem.lootTableItem(HearthItems.TOMATO_SEEDS).setWeight(6).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 4))))
                .add(LootItem.lootTableItem(HearthItems.CABBAGE_SEEDS).setWeight(6).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 4))))
                .add(LootItem.lootTableItem(HearthItems.ONION).setWeight(6).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 4))))
                .add(LootItem.lootTableItem(HearthItems.RICE).setWeight(6).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 4)))));
            table.withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.between(1, 3))
                .add(LootItem.lootTableItem(HearthItems.ROPE).setWeight(2).apply(SetItemCountFunction.setCount(ContextIntProviders.between(4, 12))))
                .add(LootItem.lootTableItem(HearthItems.DRIFT_BOTTLE).setWeight(2))
                .add(LootItem.lootTableItem(HearthItems.PEARL_OYSTER).setWeight(2))
                .add(LootItem.lootTableItem(HearthItems.BARBED_STEADY_HOOK).setWeight(1))
                .add(EmptyLootItem.emptyItem().setWeight(1)));
        } else if (BuiltInLootTables.SIMPLE_DUNGEON.equals(key)) {
            table.withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.between(1, 4))
                .add(LootItem.lootTableItem(HearthItems.TOMATO_SEEDS).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 4))))
                .add(LootItem.lootTableItem(HearthItems.CABBAGE_SEEDS).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 4))))
                .add(EmptyLootItem.emptyItem().setWeight(2)));
            table.withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(3))
                .add(LootItem.lootTableItem(HearthItems.ROPE).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 12))))
                .add(EmptyLootItem.emptyItem().setWeight(2)));
        } else if (BuiltInLootTables.VILLAGE_BUTCHER.equals(key)) {
            table.withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(HearthItems.FLINT_KNIFE))
                .add(LootItem.lootTableItem(HearthItems.IRON_KNIFE))
                .add(EmptyLootItem.emptyItem()));
            table.withPool(LootPool.lootPool()
                .setRolls(ContextIntProviders.between(1, 2))
                .add(LootItem.lootTableItem(HearthItems.HAM))
                .add(LootItem.lootTableItem(HearthItems.MINCED_BEEF).setWeight(3).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 6))))
                .add(LootItem.lootTableItem(HearthItems.BACON).setWeight(3).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 6))))
                .add(LootItem.lootTableItem(HearthItems.MUTTON_CHOPS).setWeight(3).apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 6))))
                .add(EmptyLootItem.emptyItem()));
        } else if (BuiltInLootTables.VILLAGE_DESERT_HOUSE.equals(key)) {
            table.withPool(villageCropPool(HearthItems.TOMATO_SEEDS, HearthItems.RICE));
        } else if (BuiltInLootTables.VILLAGE_PLAINS_HOUSE.equals(key)) {
            table.withPool(villageCropPool(HearthItems.ONION, HearthItems.TOMATO_SEEDS));
        } else if (BuiltInLootTables.VILLAGE_SAVANNA_HOUSE.equals(key)) {
            table.withPool(villageCropPool(HearthItems.TOMATO_SEEDS, HearthItems.CABBAGE_SEEDS));
        } else if (BuiltInLootTables.VILLAGE_SNOWY_HOUSE.equals(key)) {
            table.withPool(villageCropPool(HearthItems.ONION, HearthItems.CABBAGE_SEEDS));
        } else if (BuiltInLootTables.VILLAGE_TAIGA_HOUSE.equals(key)) {
            table.withPool(villageCropPool(HearthItems.CABBAGE_SEEDS, HearthItems.RICE));
        }
    }

    private static LootPool.Builder villageCropPool(Item first, Item second) {
        return LootPool.lootPool()
            .setRolls(ContextIntProviders.between(1, 3))
            .add(LootItem.lootTableItem(first).apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 3))))
            .add(LootItem.lootTableItem(second).apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 3))));
    }
}
