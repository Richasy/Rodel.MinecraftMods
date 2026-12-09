package io.github.richasy.hearthharvest.content.sound;

import io.github.richasy.hearthharvest.api.HearthHarvestApi;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Custom sound event registrations for workstations, utensils, gates, and projectiles. */
public final class HearthSounds {
    public static SoundEvent BLOCK_STOVE_CRACKLE;
    public static SoundEvent BLOCK_COOKING_POT_BOIL;
    public static SoundEvent BLOCK_COOKING_POT_BOIL_SOUP;
    public static SoundEvent BLOCK_CUTTING_BOARD_KNIFE;
    public static SoundEvent BLOCK_CABINET_OPEN;
    public static SoundEvent BLOCK_CABINET_CLOSE;
    public static SoundEvent BLOCK_SKILLET_SIZZLE;
    public static SoundEvent BLOCK_SKILLET_ADD_FOOD;
    public static SoundEvent ITEM_SKILLET_ATTACK_STRONG;
    public static SoundEvent ITEM_SKILLET_ATTACK_WEAK;
    public static SoundEvent BLOCK_TOMATO_PICK_FROM_BUSH;
    public static SoundEvent BLOCK_ROPE_FENCE_GATE_OPEN;
    public static SoundEvent BLOCK_ROPE_FENCE_GATE_CLOSE;
    public static SoundEvent ENTITY_ROTTEN_TOMATO_THROW;
    public static SoundEvent ENTITY_ROTTEN_TOMATO_HIT;

    private HearthSounds() {}

    public static void register() {
        BLOCK_STOVE_CRACKLE = register("block.stove.crackle");
        BLOCK_COOKING_POT_BOIL = register("block.cooking_pot.boil");
        BLOCK_COOKING_POT_BOIL_SOUP = register("block.cooking_pot.boil_soup");
        BLOCK_CUTTING_BOARD_KNIFE = register("block.cutting_board.knife");
        BLOCK_CABINET_OPEN = register("block.cabinet.open");
        BLOCK_CABINET_CLOSE = register("block.cabinet.close");
        BLOCK_SKILLET_SIZZLE = register("block.skillet.sizzle");
        BLOCK_SKILLET_ADD_FOOD = register("block.skillet.add_food");
        ITEM_SKILLET_ATTACK_STRONG = register("item.skillet.attack.strong");
        ITEM_SKILLET_ATTACK_WEAK = register("item.skillet.attack.weak");
        BLOCK_TOMATO_PICK_FROM_BUSH = register("block.tomato_bush.pick_tomatoes");
        BLOCK_ROPE_FENCE_GATE_OPEN = register("block.rope_fence_gate.open");
        BLOCK_ROPE_FENCE_GATE_CLOSE = register("block.rope_fence_gate.close");
        ENTITY_ROTTEN_TOMATO_THROW = register("entity.rotten_tomato.throw");
        ENTITY_ROTTEN_TOMATO_HIT = register("entity.rotten_tomato.hit");
    }

    private static SoundEvent register(String path) {
        Identifier id = HearthHarvestApi.id(path);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }
}
