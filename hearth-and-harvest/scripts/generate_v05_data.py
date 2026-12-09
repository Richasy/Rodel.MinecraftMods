#!/usr/bin/env python3
"""
Deterministic generator for Hearth & Harvest v0.5.0 assets, data-driven recipes,
loot tables, tags, worldgen structure, villager trades, advancements, and
synchronized bilingual localization (en_us.json & zh_cn.json).
"""

from __future__ import annotations

import json
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parent.parent
RESOURCES = ROOT / "src" / "main" / "resources"
ASSETS = RESOURCES / "assets" / "hearthharvest"
DATA = RESOURCES / "data" / "hearthharvest"
DATA_C = RESOURCES / "data" / "c"
DATA_MC = RESOURCES / "data" / "minecraft"


def write_json(path: Path, obj: Any) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def read_json(path: Path) -> Any:
    return json.loads(path.read_text(encoding="utf-8"))


def append_tag_values(path: Path, new_values: list[str], replace: bool = False) -> None:
    if path.exists():
        data = read_json(path)
        values: list[str] = list(data.get("values", []))
        for v in new_values:
            if v not in values:
                values.append(v)
        data["values"] = values
        if "replace" not in data:
            data["replace"] = replace
        write_json(path, data)
    else:
        write_json(path, {"replace": replace, "values": list(dict.fromkeys(new_values))})


# ---------------------------------------------------------------------------
# 1. Blockstates, Block Models, Block Loot Tables
# ---------------------------------------------------------------------------

FACINGS = [("north", 0), ("east", 90), ("south", 180), ("west", 270)]


def facing_entry(model: str, y: int) -> dict[str, Any]:
    return {"model": model} if y == 0 else {"model": model, "y": y}


def simple_block_loot(block_id: str, copy_container: bool = False) -> dict[str, Any]:
    entry: dict[str, Any] = {"type": "minecraft:item", "name": f"hearthharvest:{block_id}"}
    if copy_container:
        entry["modifier"] = {
            "type": "minecraft:copy_components",
            "include": ["minecraft:custom_name", "minecraft:container"],
            "source": "block_entity",
        }
    return {
        "type": "minecraft:block",
        "pools": [
            {
                "rolls": 1,
                "condition": {"type": "minecraft:survives_explosion"},
                "entries": [entry],
            }
        ],
        "random_sequence": f"hearthharvest:blocks/{block_id}",
    }


def make_box_model(
    textures: dict[str, str],
    box_from: list[float],
    box_to: list[float],
    faces_map: dict[str, str] | None = None,
) -> dict[str, Any]:
    fm = faces_map or {
        "north": "#front" if "front" in textures else "#side",
        "south": "#side",
        "east": "#side",
        "west": "#side",
        "up": "#top",
        "down": "#bottom",
    }
    return {
        "parent": "minecraft:block/block",
        "textures": textures,
        "elements": [
            {
                "from": box_from,
                "to": box_to,
                "faces": {face: {"texture": tex} for face, tex in fm.items()},
            }
        ],
    }


def generate_blocks() -> None:
    # 1. tackle_box
    write_json(
        ASSETS / "models/block/tackle_box.json",
        make_box_model(
            {
                "front": "hearthharvest:block/tackle_box_front",
                "side": "hearthharvest:block/tackle_box_side",
                "top": "hearthharvest:block/tackle_box_top",
                "bottom": "hearthharvest:block/tackle_box_bottom",
                "particle": "hearthharvest:block/tackle_box_front",
            },
            [2, 0, 3],
            [14, 9, 13],
        ),
    )
    write_json(
        ASSETS / "blockstates/tackle_box.json",
        {
            "variants": {
                f"facing={f},waterlogged={w}": facing_entry("hearthharvest:block/tackle_box", y)
                for f, y in FACINGS
                for w in ("false", "true")
            }
        },
    )
    write_json(DATA / "loot_table/blocks/tackle_box.json", simple_block_loot("tackle_box", copy_container=True))

    # 2. pond_core
    write_json(
        ASSETS / "models/block/pond_core.json",
        make_box_model(
            {
                "side": "hearthharvest:block/pond_core_side",
                "top": "hearthharvest:block/pond_core_top",
                "bottom": "hearthharvest:block/pond_core_side",
                "particle": "hearthharvest:block/pond_core_side",
            },
            [2, 0, 2],
            [14, 12, 14],
        ),
    )
    write_json(
        ASSETS / "models/block/pond_core_active.json",
        make_box_model(
            {
                "side": "hearthharvest:block/pond_core_active",
                "top": "hearthharvest:block/pond_core_top",
                "bottom": "hearthharvest:block/pond_core_side",
                "particle": "hearthharvest:block/pond_core_active",
            },
            [2, 0, 2],
            [14, 12, 14],
        ),
    )
    pond_variants: dict[str, Any] = {}
    for w in ("false", "true"):
        for lvl in range(4):
            for gift in ("false", "true"):
                active = gift == "true" or lvl == 3
                model = "hearthharvest:block/pond_core_active" if active else "hearthharvest:block/pond_core"
                pond_variants[f"ecology_level={lvl},has_gift={gift},waterlogged={w}"] = {"model": model}
    write_json(ASSETS / "blockstates/pond_core.json", {"variants": pond_variants})
    write_json(DATA / "loot_table/blocks/pond_core.json", simple_block_loot("pond_core"))

    # 3. aquaculture_cage
    write_json(
        ASSETS / "models/block/aquaculture_cage.json",
        make_box_model(
            {
                "side": "hearthharvest:block/aquaculture_cage_side",
                "top": "hearthharvest:block/aquaculture_cage_top",
                "bottom": "hearthharvest:block/aquaculture_cage_bottom",
                "particle": "hearthharvest:block/aquaculture_cage_side",
            },
            [1, 0, 1],
            [15, 14, 15],
        ),
    )
    write_json(
        ASSETS / "blockstates/aquaculture_cage.json",
        {
            "variants": {
                f"facing={f},waterlogged={w}": facing_entry("hearthharvest:block/aquaculture_cage", y)
                for f, y in FACINGS
                for w in ("false", "true")
            }
        },
    )
    write_json(DATA / "loot_table/blocks/aquaculture_cage.json", simple_block_loot("aquaculture_cage"))

    # 4. aquarium_tank (multipart for conn_north/south/east/west/up/down & glowing)
    write_json(
        ASSETS / "models/block/aquarium_tank.json",
        {
            "parent": "minecraft:block/block",
            "textures": {
                "glass": "hearthharvest:block/aquarium_tank_glass",
                "frame": "hearthharvest:block/aquarium_tank_frame",
                "particle": "hearthharvest:block/aquarium_tank_glass",
            },
            "elements": [
                {
                    "from": [0, 0, 0],
                    "to": [16, 16, 16],
                    "faces": {
                        "north": {"texture": "#glass"},
                        "south": {"texture": "#glass"},
                        "east": {"texture": "#glass"},
                        "west": {"texture": "#glass"},
                        "up": {"texture": "#frame"},
                        "down": {"texture": "#frame"},
                    },
                }
            ],
        },
    )
    write_json(
        ASSETS / "models/block/aquarium_tank_side.json",
        {
            "parent": "minecraft:block/block",
            "textures": {
                "glass": "hearthharvest:block/aquarium_tank_glass",
                "particle": "hearthharvest:block/aquarium_tank_glass",
            },
            "elements": [
                {
                    "from": [0, 0, 0],
                    "to": [16, 16, 0.5],
                    "faces": {
                        "north": {"texture": "#glass"},
                        "south": {"texture": "#glass"},
                    },
                }
            ],
        },
    )
    write_json(
        ASSETS / "models/block/aquarium_tank_cap.json",
        {
            "parent": "minecraft:block/block",
            "textures": {
                "frame": "hearthharvest:block/aquarium_tank_frame",
                "particle": "hearthharvest:block/aquarium_tank_frame",
            },
            "elements": [
                {
                    "from": [0, 0, 0],
                    "to": [16, 1, 16],
                    "faces": {
                        "north": {"texture": "#frame"},
                        "south": {"texture": "#frame"},
                        "east": {"texture": "#frame"},
                        "west": {"texture": "#frame"},
                        "up": {"texture": "#frame"},
                        "down": {"texture": "#frame"},
                    },
                }
            ],
        },
    )
    write_json(
        ASSETS / "models/block/aquarium_tank_top.json",
        {
            "parent": "minecraft:block/block",
            "textures": {
                "frame": "hearthharvest:block/aquarium_tank_frame",
                "particle": "hearthharvest:block/aquarium_tank_frame",
            },
            "elements": [
                {
                    "from": [0, 15, 0],
                    "to": [16, 16, 16],
                    "faces": {
                        "north": {"texture": "#frame"},
                        "south": {"texture": "#frame"},
                        "east": {"texture": "#frame"},
                        "west": {"texture": "#frame"},
                        "up": {"texture": "#frame"},
                        "down": {"texture": "#frame"},
                    },
                }
            ],
        },
    )
    write_json(
        ASSETS / "blockstates/aquarium_tank.json",
        {
            "multipart": [
                {"when": {"conn_north": "false"}, "apply": {"model": "hearthharvest:block/aquarium_tank_side"}},
                {"when": {"conn_east": "false"}, "apply": {"model": "hearthharvest:block/aquarium_tank_side", "y": 90}},
                {"when": {"conn_south": "false"}, "apply": {"model": "hearthharvest:block/aquarium_tank_side", "y": 180}},
                {"when": {"conn_west": "false"}, "apply": {"model": "hearthharvest:block/aquarium_tank_side", "y": 270}},
                {"when": {"conn_down": "false"}, "apply": {"model": "hearthharvest:block/aquarium_tank_cap"}},
                {"when": {"conn_up": "false"}, "apply": {"model": "hearthharvest:block/aquarium_tank_top"}},
            ]
        },
    )
    write_json(DATA / "loot_table/blocks/aquarium_tank.json", simple_block_loot("aquarium_tank"))

    # 5. fish_trophy_plaque
    for suffix, tex in [("", "hearthharvest:block/fish_trophy_plaque_wood"), ("_gilded", "hearthharvest:block/fish_trophy_plaque_gilded")]:
        write_json(
            ASSETS / f"models/block/fish_trophy_plaque{suffix}.json",
            make_box_model(
                {"side": tex, "top": tex, "bottom": tex, "particle": tex},
                [2, 0, 5],
                [14, 10, 11],
            ),
        )
        write_json(
            ASSETS / f"models/block/fish_trophy_plaque_wall{suffix}.json",
            make_box_model(
                {"side": tex, "top": tex, "bottom": tex, "particle": tex},
                [1, 3, 13],
                [15, 13, 16],
            ),
        )
    plaque_variants: dict[str, Any] = {}
    for f, y in FACINGS:
        for wall in ("false", "true"):
            for gilded in ("false", "true"):
                m = "hearthharvest:block/fish_trophy_plaque"
                if wall == "true":
                    m += "_wall"
                if gilded == "true":
                    m += "_gilded"
                plaque_variants[f"facing={f},gilded={gilded},wall={wall}"] = facing_entry(m, y)
    write_json(ASSETS / "blockstates/fish_trophy_plaque.json", {"variants": plaque_variants})
    write_json(DATA / "loot_table/blocks/fish_trophy_plaque.json", simple_block_loot("fish_trophy_plaque"))

    # 6. curio_shelf
    write_json(
        ASSETS / "models/block/curio_shelf.json",
        {
            "parent": "minecraft:block/block",
            "textures": {
                "wood": "hearthharvest:block/curio_shelf_wood",
                "trim": "hearthharvest:block/curio_shelf_trim",
                "particle": "hearthharvest:block/curio_shelf_wood",
            },
            "elements": [
                {
                    "from": [1, 0, 2],
                    "to": [15, 2, 14],
                    "faces": {d: {"texture": "#wood"} for d in ("north", "south", "east", "west", "up", "down")},
                },
                {
                    "from": [1, 7, 2],
                    "to": [15, 9, 14],
                    "faces": {d: {"texture": "#trim"} for d in ("north", "south", "east", "west", "up", "down")},
                },
                {
                    "from": [1, 2, 12],
                    "to": [15, 14, 14],
                    "faces": {d: {"texture": "#wood"} for d in ("north", "south", "east", "west", "up", "down")},
                },
            ],
        },
    )
    write_json(
        ASSETS / "blockstates/curio_shelf.json",
        {
            "variants": {
                f"facing={f},waterlogged={w}": facing_entry("hearthharvest:block/curio_shelf", y)
                for f, y in FACINGS
                for w in ("false", "true")
            }
        },
    )
    write_json(DATA / "loot_table/blocks/curio_shelf.json", simple_block_loot("curio_shelf"))

    # 7, 8, 9. sunken_crate, magma_lockbox, void_coffer
    for crate_id in ("sunken_crate", "magma_lockbox", "void_coffer"):
        write_json(
            ASSETS / f"models/block/{crate_id}.json",
            make_box_model(
                {
                    "side": f"hearthharvest:block/{crate_id}_side",
                    "top": f"hearthharvest:block/{crate_id}_top",
                    "bottom": f"hearthharvest:block/{crate_id}_bottom",
                    "particle": f"hearthharvest:block/{crate_id}_side",
                },
                [1, 0, 1],
                [15, 14, 15],
            ),
        )
        write_json(
            ASSETS / f"blockstates/{crate_id}.json",
            {
                "variants": {
                    f"facing={f},opening={o},waterlogged={w}": facing_entry(f"hearthharvest:block/{crate_id}", y)
                    for f, y in FACINGS
                    for o in ("false", "true")
                    for w in ("false", "true")
                }
            },
        )
        write_json(DATA / f"loot_table/blocks/{crate_id}.json", simple_block_loot(crate_id))

    # 10. driftwood_log
    write_json(
        ASSETS / "models/block/driftwood_log.json",
        {
            "parent": "minecraft:block/cube_column",
            "textures": {
                "end": "hearthharvest:block/driftwood_log_top",
                "side": "hearthharvest:block/driftwood_log_side",
            },
        },
    )
    write_json(
        ASSETS / "models/block/driftwood_log_horizontal.json",
        {
            "parent": "minecraft:block/cube_column_horizontal",
            "textures": {
                "end": "hearthharvest:block/driftwood_log_top",
                "side": "hearthharvest:block/driftwood_log_side",
            },
        },
    )
    write_json(
        ASSETS / "blockstates/driftwood_log.json",
        {
            "variants": {
                "axis=x": {"model": "hearthharvest:block/driftwood_log_horizontal", "x": 90, "y": 90},
                "axis=y": {"model": "hearthharvest:block/driftwood_log"},
                "axis=z": {"model": "hearthharvest:block/driftwood_log_horizontal", "x": 90},
            }
        },
    )
    write_json(DATA / "loot_table/blocks/driftwood_log.json", simple_block_loot("driftwood_log"))

    # 11. harbor_seafood_platter_block (FeastBlock: servings 4..0)
    platter_tex = {
        "top": "hearthharvest:block/harbor_seafood_platter_top",
        "side": "hearthharvest:block/harbor_seafood_platter_side",
        "bottom": "hearthharvest:block/harbor_seafood_platter_bottom",
        "particle": "hearthharvest:block/harbor_seafood_platter_top",
    }
    stage_heights = [
        ("stage0", 8),
        ("stage1", 6.5),
        ("stage2", 5),
        ("stage3", 3.5),
        ("leftovers", 2),
    ]
    for st_name, h in stage_heights:
        write_json(
            ASSETS / f"models/block/harbor_seafood_platter_block_{st_name}.json",
            make_box_model(platter_tex, [1, 0, 1], [15, h, 15]),
        )
    feast_variants: dict[str, Any] = {}
    for servings, st_name in [(4, "stage0"), (3, "stage1"), (2, "stage2"), (1, "stage3"), (0, "leftovers")]:
        for f, y in FACINGS:
            feast_variants[f"facing={f},servings={servings}"] = facing_entry(
                f"hearthharvest:block/harbor_seafood_platter_block_{st_name}", y
            )
    write_json(ASSETS / "blockstates/harbor_seafood_platter_block.json", {"variants": feast_variants})
    write_json(
        DATA / "loot_table/blocks/harbor_seafood_platter_block.json",
        {
            "type": "minecraft:block",
            "pools": [
                {
                    "rolls": 1,
                    "condition": {"type": "minecraft:survives_explosion"},
                    "entries": [
                        {
                            "type": "minecraft:alternatives",
                            "children": [
                                {
                                    "type": "minecraft:item",
                                    "condition": {
                                        "type": "minecraft:match_block",
                                        "blocks": "hearthharvest:harbor_seafood_platter_block",
                                        "state": {"servings": "4"},
                                    },
                                    "name": "hearthharvest:harbor_seafood_platter_block",
                                },
                                {"type": "minecraft:item", "name": "minecraft:bowl"},
                            ],
                        }
                    ],
                }
            ],
            "random_sequence": "hearthharvest:blocks/harbor_seafood_platter_block",
        },
    )

    # 12. golden_roe_quiche (PieBlock: bites 0..3)
    write_json(
        ASSETS / "models/block/golden_roe_quiche.json",
        {
            "parent": "hearthharvest:block/template_pie",
            "textures": {
                "bottom": "hearthharvest:block/golden_roe_quiche_bottom",
                "side": "hearthharvest:block/golden_roe_quiche_side",
                "top": "hearthharvest:block/golden_roe_quiche_top",
            },
        },
    )
    for b in (1, 2, 3):
        write_json(
            ASSETS / f"models/block/golden_roe_quiche_slice{b}.json",
            {
                "parent": f"hearthharvest:block/template_pie_slice{b}",
                "textures": {
                    "bottom": "hearthharvest:block/golden_roe_quiche_bottom",
                    "inner": "hearthharvest:block/golden_roe_quiche_inner",
                    "side": "hearthharvest:block/golden_roe_quiche_side",
                    "top": "hearthharvest:block/golden_roe_quiche_top",
                },
            },
        )
    quiche_variants: dict[str, Any] = {}
    for b in range(4):
        model = "hearthharvest:block/golden_roe_quiche" if b == 0 else f"hearthharvest:block/golden_roe_quiche_slice{b}"
        for f, y in FACINGS:
            quiche_variants[f"bites={b},facing={f}"] = facing_entry(model, y)
    write_json(ASSETS / "blockstates/golden_roe_quiche.json", {"variants": quiche_variants})
    write_json(
        DATA / "loot_table/blocks/golden_roe_quiche.json",
        {
            "type": "minecraft:block",
            "pools": [
                {
                    "rolls": 1,
                    "condition": {
                        "type": "minecraft:all_of",
                        "terms": [
                            {"type": "minecraft:survives_explosion"},
                            {
                                "type": "minecraft:match_block",
                                "blocks": "hearthharvest:golden_roe_quiche",
                                "state": {"bites": "0"},
                            },
                        ],
                    },
                    "entries": [{"type": "minecraft:item", "name": "hearthharvest:golden_roe_quiche"}],
                }
            ],
            "random_sequence": "hearthharvest:blocks/golden_roe_quiche",
        },
    )


# ---------------------------------------------------------------------------
# 2. Item Models & 26.3 Client Item Definitions
# ---------------------------------------------------------------------------

BLOCK_ITEMS_WITH_BLOCK_PARENT = [
    "tackle_box",
    "pond_core",
    "aquaculture_cage",
    "aquarium_tank",
    "fish_trophy_plaque",
    "curio_shelf",
    "sunken_crate",
    "magma_lockbox",
    "void_coffer",
    "driftwood_log",
]

FLAT_ITEMS = [
    # 18 fish
    "koi", "river_trout", "swamp_catfish",
    "bluefin_tuna", "red_snapper", "coral_butterflyfish",
    "frost_salmon", "glacial_lanternfish", "sea_urchin",
    "crystal_cavefish", "moss_eel", "abyssal_flounder",
    "magma_carp", "basalt_eel", "soul_lanternfish",
    "chorus_koi", "void_jelly", "starlight_ray",
    # Rod, containers, journal, chum
    "live_fish_bucket", "woven_keepnet", "angler_journal", "chum_ball",
    # Hooks (5)
    "barbed_steady_hook", "live_catch_hook", "dredge_claw_hook", "obsidian_lava_hook", "void_resonance_hook",
    # Bobbers (4)
    "cork_wide_bobber", "copper_bell_bobber", "luminous_jelly_bobber", "trophy_lure_bobber",
    # Baits (5) & Feeds (3)
    "garden_worm", "grain_bait", "shrimp_bait", "spicy_lava_bait", "chorus_void_bait",
    "grain_fish_feed", "shrimp_fish_feed", "mystic_fish_feed",
    # Pearls, shells, curios, drift bottle, order
    "pearl_oyster", "white_pearl", "black_pearl", "neptune_pearl",
    "conch_shell", "scallop_shell", "nautilus_shard",
    "brass_compass_relic", "rusty_anchor_charm", "shipwreck_pottery", "glass_fishing_float",
    "drift_bottle", "seasonal_catch_order",
    # Byproducts & fillets
    "fish_roe", "golden_roe", "koi_scale", "frost_gel", "ember_fish_oil", "void_gel", "sea_salt",
    "white_fish_fillet", "cooked_white_fish_fillet",
    "fatty_fish_fillet", "cooked_fatty_fish_fillet",
    "eel_cut", "grilled_eel",
    "magma_fish_cut", "seared_magma_fish",
    "void_fish_fillet", "chilled_void_sashimi",
    "aged_caviar", "fish_sauce",
    # 15 Culinary creations + platter/quiche block items (which have item textures!)
    "lemon_butter_snapper", "unagi_don", "sea_urchin_pasta", "garlic_butter_shrimp",
    "swamp_catfish_chowder", "spicy_magma_fish_soup", "fish_ochazuke", "chorus_sashimi_plate",
    "caviar_toast", "grilled_seafood_skewer", "glacial_berry_fizz", "void_jelly_parfait",
    "tuna_sashimi_bowl", "harbor_seafood_platter_block", "harbor_seafood_platter",
    "golden_roe_quiche", "golden_roe_quiche_slice",
]


def generate_items() -> None:
    for bid in BLOCK_ITEMS_WITH_BLOCK_PARENT:
        write_json(ASSETS / f"models/item/{bid}.json", {"parent": f"hearthharvest:block/{bid}"})
        write_json(ASSETS / f"items/{bid}.json", {"model": {"type": "minecraft:model", "model": f"hearthharvest:item/{bid}"}})

    # bamboo_copper_rod uses handheld_rod
    write_json(
        ASSETS / "models/item/bamboo_copper_rod.json",
        {"parent": "minecraft:item/handheld_rod", "textures": {"layer0": "hearthharvest:item/bamboo_copper_rod"}},
    )
    write_json(
        ASSETS / "items/bamboo_copper_rod.json",
        {"model": {"type": "minecraft:model", "model": "hearthharvest:item/bamboo_copper_rod"}},
    )

    for iid in FLAT_ITEMS:
        write_json(
            ASSETS / f"models/item/{iid}.json",
            {"parent": "minecraft:item/generated", "textures": {"layer0": f"hearthharvest:item/{iid}"}},
        )
        write_json(
            ASSETS / f"items/{iid}.json",
            {"model": {"type": "minecraft:model", "model": f"hearthharvest:item/{iid}"}},
        )


# ---------------------------------------------------------------------------
# 3. Recipes
# ---------------------------------------------------------------------------

def shaped(name: str, category: str, pattern: list[str], key: dict[str, str], result_id: str, count: int = 1) -> None:
    res: dict[str, Any] = {"id": result_id}
    if count != 1:
        res["count"] = count
    write_json(
        DATA / f"recipe/{name}.json",
        {"type": "minecraft:crafting_shaped", "category": category, "pattern": pattern, "key": key, "result": res},
    )


def shapeless(name: str, category: str, ingredients: list[str], result_id: str, count: int = 1) -> None:
    res: dict[str, Any] = {"id": result_id}
    if count != 1:
        res["count"] = count
    write_json(
        DATA / f"recipe/{name}.json",
        {"type": "minecraft:crafting_shapeless", "category": category, "ingredients": ingredients, "result": res},
    )


def cutting(name: str, ingredient: str, tool: str, results: list[tuple[str, int]], sound: str = "hearthharvest:block.cutting_board.knife") -> None:
    res_list = []
    for item_id, count in results:
        entry: dict[str, Any] = {"item": {"id": item_id}}
        if count != 1:
            entry["item"]["count"] = count
        res_list.append(entry)
    write_json(
        DATA / f"recipe/cutting/{name}.json",
        {"type": "hearthharvest:cutting", "ingredient": ingredient, "tool": tool, "result": res_list, "sound": sound},
    )


def cooking(name: str, ingredients: list[str], result_id: str, container: str | None = "minecraft:bowl", xp: float = 1.0, time: int = 200) -> None:
    obj: dict[str, Any] = {
        "type": "hearthharvest:cooking",
        "ingredients": ingredients,
        "result": {"id": result_id},
        "experience": xp,
        "cookingtime": time,
    }
    if container:
        obj["container"] = {"id": container}
    write_json(DATA / f"recipe/cooking/{name}.json", obj)


def fermenting(name: str, ingredients: list[str], result_id: str, min_t: str, max_t: str, container: str = "minecraft:glass_bottle") -> None:
    write_json(
        DATA / f"recipe/fermenting/{name}.json",
        {
            "type": "hearthharvest:fermenting",
            "ingredients": ingredients,
            "fluid_base": "minecraft:water_bucket",
            "result": {"id": result_id},
            "min_temperature": min_t,
            "max_temperature": max_t,
            "experience": 0.6,
            "fermenting_time": 400,
            "container": {"id": container},
        },
    )


def kettle(name: str, ingredients: list[str], result_id: str, container: str = "minecraft:glass_bottle") -> None:
    write_json(
        DATA / f"recipe/kettle/{name}.json",
        {
            "type": "hearthharvest:kettle_brewing",
            "ingredients": ingredients,
            "need_water": True,
            "result": {"id": result_id},
            "container": {"id": container},
            "experience": 0.5,
            "brewing_time": 180,
        },
    )


def cook_trio(raw_id: str, cooked_id: str) -> None:
    write_json(
        DATA / f"recipe/{cooked_id}.json",
        {"type": "minecraft:smelting", "category": "food", "ingredient": f"hearthharvest:{raw_id}", "result": {"id": f"hearthharvest:{cooked_id}"}, "experience": 0.35, "cookingtime": 200},
    )
    write_json(
        DATA / f"recipe/{cooked_id}_from_smoking.json",
        {"type": "minecraft:smoking", "category": "food", "ingredient": f"hearthharvest:{raw_id}", "result": {"id": f"hearthharvest:{cooked_id}"}, "experience": 0.35, "cookingtime": 100},
    )
    write_json(
        DATA / f"recipe/{cooked_id}_from_campfire_cooking.json",
        {"type": "minecraft:campfire_cooking", "category": "food", "ingredient": f"hearthharvest:{raw_id}", "result": {"id": f"hearthharvest:{cooked_id}"}, "experience": 0.35, "cookingtime": 600},
    )


def generate_recipes() -> None:
    # Crafting
    shaped("tackle_box", "misc", ["ICI", "PBP", "PPP"], {"I": "minecraft:copper_ingot", "C": "minecraft:chest", "P": "#minecraft:planks", "B": "hearthharvest:rope"}, "hearthharvest:tackle_box")
    shaped("pond_core", "misc", ["PCP", "SHS", "PSP"], {"P": "minecraft:prismarine_bricks", "C": "minecraft:copper_ingot", "S": "hearthharvest:sea_salt", "H": "minecraft:heart_of_the_sea"}, "hearthharvest:pond_core")
    shaped("aquaculture_cage", "misc", ["BMB", "MRM", "BMB"], {"B": "minecraft:bamboo", "M": "hearthharvest:rope", "R": "minecraft:copper_ingot"}, "hearthharvest:aquaculture_cage")
    shaped("aquarium_tank", "building", ["CGC", "G G", "CGC"], {"C": "minecraft:copper_ingot", "G": "minecraft:glass"}, "hearthharvest:aquarium_tank", 4)
    shaped("fish_trophy_plaque", "building", ["PPP", "PCP", "PPP"], {"P": "#minecraft:planks", "C": "minecraft:copper_ingot"}, "hearthharvest:fish_trophy_plaque")
    shaped("curio_shelf", "building", ["PPP", "S S", "PPP"], {"P": "#minecraft:planks", "S": "minecraft:stick"}, "hearthharvest:curio_shelf")
    shaped("bamboo_copper_rod", "equipment", ["  B", " BC", "BS "], {"B": "minecraft:bamboo", "C": "minecraft:copper_ingot", "S": "minecraft:string"}, "hearthharvest:bamboo_copper_rod")
    shaped("woven_keepnet", "equipment", ["RSR", "S S", "RSR"], {"R": "hearthharvest:rope", "S": "minecraft:string"}, "hearthharvest:woven_keepnet")
    shapeless("angler_journal", "misc", ["minecraft:book", "minecraft:fishing_rod", "hearthharvest:fish_roe"], "hearthharvest:angler_journal")

    # 5 Hooks
    shaped("barbed_steady_hook", "equipment", ["  I", "I I", " I "], {"I": "minecraft:iron_nugget"}, "hearthharvest:barbed_steady_hook")
    shaped("live_catch_hook", "equipment", ["  C", "C C", " S "], {"C": "minecraft:copper_ingot", "S": "minecraft:slime_ball"}, "hearthharvest:live_catch_hook")
    shaped("dredge_claw_hook", "equipment", ["I I", " I ", " C "], {"I": "minecraft:iron_ingot", "C": "minecraft:copper_ingot"}, "hearthharvest:dredge_claw_hook")
    shaped("obsidian_lava_hook", "equipment", ["  O", "O O", " B "], {"O": "minecraft:obsidian", "B": "minecraft:blaze_powder"}, "hearthharvest:obsidian_lava_hook")
    shaped("void_resonance_hook", "equipment", ["  E", "E E", " A "], {"E": "minecraft:ender_pearl", "A": "minecraft:amethyst_shard"}, "hearthharvest:void_resonance_hook")

    # 4 Bobbers
    shaped("cork_wide_bobber", "equipment", [" P ", "PBP", " P "], {"P": "#minecraft:planks", "B": "hearthharvest:tree_bark"}, "hearthharvest:cork_wide_bobber")
    shaped("copper_bell_bobber", "equipment", [" C ", "CNC", " C "], {"C": "minecraft:copper_ingot", "N": "minecraft:gold_nugget"}, "hearthharvest:copper_bell_bobber")
    shaped("luminous_jelly_bobber", "equipment", [" G ", "GIG", " G "], {"G": "minecraft:glow_ink_sac", "I": "minecraft:glass"}, "hearthharvest:luminous_jelly_bobber")
    shaped("trophy_lure_bobber", "equipment", [" G ", "GPG", " F "], {"G": "minecraft:gold_ingot", "P": "hearthharvest:white_pearl", "F": "minecraft:feather"}, "hearthharvest:trophy_lure_bobber")

    # Crafted Baits (4), Feeds (3), Chum Ball
    shapeless("grain_bait", "misc", ["minecraft:wheat", "hearthharvest:rice", "hearthharvest:corn_kernels"], "hearthharvest:grain_bait", 4)
    shapeless("shrimp_bait", "misc", ["hearthharvest:shrimp", "hearthharvest:sea_salt"], "hearthharvest:shrimp_bait", 4)
    shapeless("spicy_lava_bait", "misc", ["hearthharvest:chili_pepper", "minecraft:magma_cream", "hearthharvest:ember_fish_oil"], "hearthharvest:spicy_lava_bait", 4)
    shapeless("chorus_void_bait", "misc", ["minecraft:chorus_fruit", "hearthharvest:void_gel"], "hearthharvest:chorus_void_bait", 4)
    shapeless("grain_fish_feed", "misc", ["minecraft:wheat", "hearthharvest:rice", "minecraft:kelp"], "hearthharvest:grain_fish_feed", 4)
    shapeless("shrimp_fish_feed", "misc", ["hearthharvest:shrimp", "hearthharvest:clam_meat", "minecraft:kelp"], "hearthharvest:shrimp_fish_feed", 4)
    shapeless("mystic_fish_feed", "misc", ["hearthharvest:fish_roe", "minecraft:glow_berries", "hearthharvest:sea_salt"], "hearthharvest:mystic_fish_feed", 4)
    shapeless("chum_ball", "misc", ["#hearthharvest:foods/raw_fishes", "hearthharvest:grain_bait", "minecraft:kelp"], "hearthharvest:chum_ball", 2)

    # Crafted Foods & Wood
    shapeless("caviar_toast", "misc", ["minecraft:bread", "hearthharvest:aged_caviar", "hearthharvest:lemon"], "hearthharvest:caviar_toast", 2)
    shapeless("grilled_seafood_skewer", "misc", ["minecraft:stick", "hearthharvest:cooked_shrimp", "hearthharvest:cooked_white_fish_fillet", "hearthharvest:bell_pepper"], "hearthharvest:grilled_seafood_skewer", 2)
    shaped("golden_roe_quiche", "misc", ["GRG", "ECE", " P "], {"G": "hearthharvest:golden_roe", "R": "hearthharvest:fish_roe", "E": "minecraft:egg", "C": "#hearthharvest:foods/cheese", "P": "hearthharvest:pie_crust"}, "hearthharvest:golden_roe_quiche")
    shapeless("driftwood_planks", "building", ["hearthharvest:driftwood_log"], "minecraft:oak_planks", 4)

    # Cutting Board: 18 fish (matching FishSpeciesCatalog filletKind)
    fish_cuts = [
        ("koi", "hearthharvest:white_fish_fillet"),
        ("river_trout", "hearthharvest:white_fish_fillet"),
        ("swamp_catfish", "hearthharvest:white_fish_fillet"),
        ("bluefin_tuna", "hearthharvest:fatty_fish_fillet"),
        ("red_snapper", "hearthharvest:white_fish_fillet"),
        ("coral_butterflyfish", "hearthharvest:white_fish_fillet"),
        ("frost_salmon", "hearthharvest:fatty_fish_fillet"),
        ("glacial_lanternfish", "hearthharvest:white_fish_fillet"),
        ("sea_urchin", "hearthharvest:golden_roe"),
        ("crystal_cavefish", "hearthharvest:white_fish_fillet"),
        ("moss_eel", "hearthharvest:eel_cut"),
        ("abyssal_flounder", "hearthharvest:white_fish_fillet"),
        ("magma_carp", "hearthharvest:magma_fish_cut"),
        ("basalt_eel", "hearthharvest:eel_cut"),
        ("soul_lanternfish", "hearthharvest:magma_fish_cut"),
        ("chorus_koi", "hearthharvest:void_fish_fillet"),
        ("void_jelly", "hearthharvest:void_fish_fillet"),
        ("starlight_ray", "hearthharvest:void_fish_fillet"),
    ]
    for fish_id, cut_out in fish_cuts:
        cutting(fish_id, f"hearthharvest:{fish_id}", "#hearthharvest:tools/knives", [(cut_out, 2), ("minecraft:bone_meal", 1)])

    cutting("pearl_oyster", "hearthharvest:pearl_oyster", "#hearthharvest:tools/knives", [("hearthharvest:clam_meat", 1)])
    cutting("driftwood_log", "hearthharvest:driftwood_log", "#minecraft:axes", [("minecraft:oak_planks", 4), ("hearthharvest:tree_bark", 1)], "minecraft:item.axe.strip")
    cutting("golden_roe_quiche", "hearthharvest:golden_roe_quiche", "#hearthharvest:tools/knives", [("hearthharvest:golden_roe_quiche_slice", 4)])
    for shell in ("conch_shell", "scallop_shell", "nautilus_shard"):
        cutting(shell, f"hearthharvest:{shell}", "#hearthharvest:tools/knives", [("minecraft:bone_meal", 2)])

    # Cooking Pot
    cooking("lemon_butter_snapper", ["hearthharvest:red_snapper", "hearthharvest:lemon", "hearthharvest:garlic", "#hearthharvest:drinks/milk"], "hearthharvest:lemon_butter_snapper")
    cooking("unagi_don", ["hearthharvest:grilled_eel", "hearthharvest:rice", "hearthharvest:fish_sauce"], "hearthharvest:unagi_don")
    cooking("sea_urchin_pasta", ["hearthharvest:golden_roe", "#hearthharvest:foods/pasta", "hearthharvest:garlic", "#hearthharvest:drinks/milk"], "hearthharvest:sea_urchin_pasta")
    cooking("garlic_butter_shrimp", ["hearthharvest:shrimp", "hearthharvest:garlic", "hearthharvest:lemon"], "hearthharvest:garlic_butter_shrimp")
    cooking("swamp_catfish_chowder", ["hearthharvest:swamp_catfish", "minecraft:potato", "hearthharvest:onion", "#hearthharvest:drinks/milk"], "hearthharvest:swamp_catfish_chowder")
    cooking("spicy_magma_fish_soup", ["hearthharvest:magma_fish_cut", "hearthharvest:chili_pepper", "hearthharvest:garlic", "hearthharvest:ember_fish_oil"], "hearthharvest:spicy_magma_fish_soup")
    cooking("fish_ochazuke", ["hearthharvest:cooked_white_fish_fillet", "hearthharvest:rice", "hearthharvest:green_tea_leaves"], "hearthharvest:fish_ochazuke")
    cooking("chorus_sashimi_plate", ["hearthharvest:chilled_void_sashimi", "minecraft:chorus_fruit", "hearthharvest:fish_sauce"], "hearthharvest:chorus_sashimi_plate")
    cooking("tuna_sashimi_bowl", ["hearthharvest:fatty_fish_fillet", "hearthharvest:rice", "hearthharvest:fish_sauce", "hearthharvest:fish_roe"], "hearthharvest:tuna_sashimi_bowl")
    cooking("harbor_seafood_platter_block", ["hearthharvest:bluefin_tuna", "hearthharvest:red_snapper", "hearthharvest:shrimp", "hearthharvest:clam", "hearthharvest:lemon", "hearthharvest:sea_salt"], "hearthharvest:harbor_seafood_platter_block", container="minecraft:bowl", xp=2.0, time=300)

    # Fermenting
    fermenting("aged_caviar", ["hearthharvest:golden_roe", "hearthharvest:sea_salt", "hearthharvest:fish_roe"], "hearthharvest:aged_caviar", "chilly", "chilly")
    fermenting("fish_sauce", ["#hearthharvest:foods/raw_fishes", "hearthharvest:sea_salt", "hearthharvest:sea_salt"], "hearthharvest:fish_sauce", "ambient", "warm")

    # Kettle (1-2 ingredients!)
    kettle("glacial_berry_fizz", ["hearthharvest:frost_gel", "minecraft:sweet_berries"], "hearthharvest:glacial_berry_fizz")
    kettle("void_jelly_parfait", ["hearthharvest:void_gel", "minecraft:chorus_fruit"], "hearthharvest:void_jelly_parfait")

    # Smelting / Smoking / Campfire for 5 fillets
    cook_trio("white_fish_fillet", "cooked_white_fish_fillet")
    cook_trio("fatty_fish_fillet", "cooked_fatty_fish_fillet")
    cook_trio("eel_cut", "grilled_eel")
    cook_trio("magma_fish_cut", "seared_magma_fish")
    cook_trio("void_fish_fillet", "chilled_void_sashimi")


# ---------------------------------------------------------------------------
# 4. Tags
# ---------------------------------------------------------------------------

NEW_FISH_IDS = [
    "hearthharvest:koi", "hearthharvest:river_trout", "hearthharvest:swamp_catfish",
    "hearthharvest:bluefin_tuna", "hearthharvest:red_snapper", "hearthharvest:coral_butterflyfish",
    "hearthharvest:frost_salmon", "hearthharvest:glacial_lanternfish", "hearthharvest:sea_urchin",
    "hearthharvest:crystal_cavefish", "hearthharvest:moss_eel", "hearthharvest:abyssal_flounder",
    "hearthharvest:magma_carp", "hearthharvest:basalt_eel", "hearthharvest:soul_lanternfish",
    "hearthharvest:chorus_koi", "hearthharvest:void_jelly", "hearthharvest:starlight_ray",
]


def generate_tags() -> None:
    # Block tags
    write_json(DATA / "tags/block/pond_substrate/vegetation.json", {"replace": False, "values": ["minecraft:lily_pad", "minecraft:kelp", "minecraft:kelp_plant", "minecraft:seagrass", "minecraft:tall_seagrass", "minecraft:moss_block", "minecraft:moss_carpet"]})
    write_json(DATA / "tags/block/pond_substrate/coral.json", {"replace": False, "values": ["minecraft:tube_coral_block", "minecraft:brain_coral_block", "minecraft:bubble_coral_block", "minecraft:fire_coral_block", "minecraft:horn_coral_block", "minecraft:sea_pickle"]})
    write_json(DATA / "tags/block/pond_substrate/crystal.json", {"replace": False, "values": ["minecraft:amethyst_block", "minecraft:budding_amethyst", "minecraft:amethyst_cluster", "minecraft:prismarine", "minecraft:sea_lantern"]})
    write_json(DATA / "tags/block/pond_substrate/volcanic.json", {"replace": False, "values": ["minecraft:magma_block", "minecraft:basalt", "minecraft:blackstone", "minecraft:obsidian", "minecraft:crying_obsidian"]})
    write_json(DATA / "tags/block/pond_substrate/end.json", {"replace": False, "values": ["minecraft:end_stone", "minecraft:end_stone_bricks", "minecraft:purpur_block", "minecraft:chorus_plant", "minecraft:chorus_flower"]})
    write_json(DATA / "tags/block/aquarium_tanks.json", {"replace": False, "values": ["hearthharvest:aquarium_tank"]})

    # New item tags
    write_json(DATA / "tags/item/tools/fishing_rods.json", {"replace": False, "values": ["minecraft:fishing_rod", "hearthharvest:bamboo_copper_rod"]})
    write_json(DATA / "tags/item/fishing/hooks.json", {"replace": False, "values": ["hearthharvest:barbed_steady_hook", "hearthharvest:live_catch_hook", "hearthharvest:dredge_claw_hook", "hearthharvest:obsidian_lava_hook", "hearthharvest:void_resonance_hook"]})
    write_json(DATA / "tags/item/fishing/bobbers.json", {"replace": False, "values": ["hearthharvest:cork_wide_bobber", "hearthharvest:copper_bell_bobber", "hearthharvest:luminous_jelly_bobber", "hearthharvest:trophy_lure_bobber"]})
    write_json(DATA / "tags/item/fishing/baits.json", {"replace": False, "values": ["hearthharvest:garden_worm", "hearthharvest:grain_bait", "hearthharvest:shrimp_bait", "hearthharvest:spicy_lava_bait", "hearthharvest:chorus_void_bait"]})
    write_json(DATA / "tags/item/fishing/feeds.json", {"replace": False, "values": ["hearthharvest:grain_fish_feed", "hearthharvest:shrimp_fish_feed", "hearthharvest:mystic_fish_feed"]})
    write_json(DATA / "tags/item/fishing/pearls.json", {"replace": False, "values": ["hearthharvest:white_pearl", "hearthharvest:black_pearl", "hearthharvest:neptune_pearl"]})
    write_json(DATA / "tags/item/fishing/curios.json", {"replace": False, "values": ["hearthharvest:white_pearl", "hearthharvest:black_pearl", "hearthharvest:neptune_pearl", "hearthharvest:conch_shell", "hearthharvest:scallop_shell", "hearthharvest:nautilus_shard", "hearthharvest:brass_compass_relic", "hearthharvest:rusty_anchor_charm", "hearthharvest:shipwreck_pottery", "hearthharvest:glass_fishing_float"]})
    write_json(DATA / "tags/item/fishing/sunken_crates.json", {"replace": False, "values": ["hearthharvest:sunken_crate", "hearthharvest:magma_lockbox", "hearthharvest:void_coffer"]})
    write_json(DATA / "tags/item/foods/fish_fillets.json", {"replace": False, "values": ["hearthharvest:white_fish_fillet", "hearthharvest:fatty_fish_fillet", "hearthharvest:eel_cut", "hearthharvest:magma_fish_cut", "hearthharvest:void_fish_fillet"]})
    write_json(DATA / "tags/item/foods/fish_roe.json", {"replace": False, "values": ["hearthharvest:fish_roe", "hearthharvest:golden_roe", "hearthharvest:aged_caviar"]})

    # Update existing tags cleanly
    raw_fillets = ["hearthharvest:white_fish_fillet", "hearthharvest:fatty_fish_fillet", "hearthharvest:eel_cut", "hearthharvest:magma_fish_cut", "hearthharvest:void_fish_fillet"]
    cooked_fillets = ["hearthharvest:cooked_white_fish_fillet", "hearthharvest:cooked_fatty_fish_fillet", "hearthharvest:grilled_eel", "hearthharvest:seared_magma_fish", "hearthharvest:chilled_void_sashimi"]
    append_tag_values(DATA / "tags/item/foods/raw_fishes.json", NEW_FISH_IDS + raw_fillets)
    append_tag_values(DATA / "tags/item/foods/raw_seafood.json", NEW_FISH_IDS + raw_fillets + ["hearthharvest:pearl_oyster"])
    append_tag_values(DATA / "tags/item/foods/cooked_seafood.json", cooked_fillets)
    append_tag_values(DATA / "tags/item/foods/cup_compatible_soups.json", ["hearthharvest:swamp_catfish_chowder", "hearthharvest:spicy_magma_fish_soup", "hearthharvest:fish_ochazuke"])
    append_tag_values(DATA / "tags/item/meals.json", [
        "hearthharvest:lemon_butter_snapper", "hearthharvest:unagi_don", "hearthharvest:sea_urchin_pasta",
        "hearthharvest:garlic_butter_shrimp", "hearthharvest:swamp_catfish_chowder", "hearthharvest:spicy_magma_fish_soup",
        "hearthharvest:fish_ochazuke", "hearthharvest:chorus_sashimi_plate", "hearthharvest:tuna_sashimi_bowl",
        "hearthharvest:harbor_seafood_platter",
    ])
    append_tag_values(DATA / "tags/item/drinks.json", ["hearthharvest:glacial_berry_fizz", "hearthharvest:void_jelly_parfait"])
    append_tag_values(DATA / "tags/item/crab_trap_bait.json", ["hearthharvest:garden_worm", "hearthharvest:grain_bait", "hearthharvest:shrimp_bait"])
    append_tag_values(DATA_C / "tags/item/foods/raw_fish.json", NEW_FISH_IDS + raw_fillets)
    append_tag_values(DATA_C / "tags/item/foods/cooked_fish.json", cooked_fillets)
    append_tag_values(DATA_MC / "tags/block/mineable/axe.json", [
        "hearthharvest:tackle_box", "hearthharvest:aquaculture_cage", "hearthharvest:fish_trophy_plaque",
        "hearthharvest:curio_shelf", "hearthharvest:sunken_crate", "hearthharvest:driftwood_log",
    ])
    append_tag_values(DATA_MC / "tags/block/mineable/pickaxe.json", [
        "hearthharvest:pond_core", "hearthharvest:aquarium_tank", "hearthharvest:magma_lockbox", "hearthharvest:void_coffer",
    ])


# ---------------------------------------------------------------------------
# 5. Worldgen Structure (angler_wharf) & Chest Loot
# ---------------------------------------------------------------------------

def generate_worldgen() -> None:
    write_json(
        DATA / "worldgen/structure/angler_wharf.json",
        {
            "type": "hearthharvest:culinary_structure",
            "variant": "angler_wharf",
            "biomes": "#minecraft:is_river",
            "spawn_overrides": {},
            "step": "surface_structures",
        },
    )
    ss_path = DATA / "worldgen/structure_set/hearth_structures.json"
    ss = read_json(ss_path)
    if not any(s.get("structure") == "hearthharvest:angler_wharf" for s in ss.get("structures", [])):
        ss["structures"].append({"structure": "hearthharvest:angler_wharf", "weight": 2})
        write_json(ss_path, ss)

    write_json(
        DATA / "loot_table/chests/angler_wharf.json",
        {
            "type": "minecraft:chest",
            "pools": [
                {
                    "rolls": {"type": "minecraft:uniform", "min": 4, "max": 7},
                    "entries": [
                        {"type": "minecraft:item", "name": "hearthharvest:bamboo_copper_rod", "weight": 4},
                        {"type": "minecraft:item", "name": "hearthharvest:angler_journal", "weight": 3},
                        {"type": "minecraft:item", "name": "hearthharvest:grain_bait", "weight": 8, "modifier": {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 3, "max": 8}}},
                        {"type": "minecraft:item", "name": "hearthharvest:shrimp_bait", "weight": 6, "modifier": {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 2, "max": 6}}},
                        {"type": "minecraft:item", "name": "hearthharvest:barbed_steady_hook", "weight": 5},
                        {"type": "minecraft:item", "name": "hearthharvest:cork_wide_bobber", "weight": 5},
                        {"type": "minecraft:item", "name": "hearthharvest:drift_bottle", "weight": 4},
                        {"type": "minecraft:item", "name": "hearthharvest:pearl_oyster", "weight": 5, "modifier": {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 3}}},
                        {"type": "minecraft:item", "name": "hearthharvest:chum_ball", "weight": 6, "modifier": {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 2, "max": 4}}},
                    ],
                }
            ],
            "random_sequence": "hearthharvest:chests/angler_wharf",
        },
    )


# ---------------------------------------------------------------------------
# 6. Villager Trades
# ---------------------------------------------------------------------------

def generate_trades() -> None:
    write_json(DATA / "villager_trade/chef/level_3_golden_roe.json", {"wants": {"id": "hearthharvest:golden_roe", "count": 4}, "gives": {"id": "minecraft:emerald", "count": 3}, "max_uses": 10, "xp": 10, "reputation_discount": 0.05})
    write_json(DATA / "villager_trade/chef/level_4_harbor_platter.json", {"wants": {"id": "minecraft:emerald", "count": 9}, "gives": {"id": "hearthharvest:harbor_seafood_platter_block", "count": 1}, "max_uses": 6, "xp": 15, "reputation_discount": 0.05})
    write_json(DATA / "villager_trade/fisherman/level_1_baits.json", {"wants": {"id": "minecraft:emerald", "count": 1}, "gives": {"id": "hearthharvest:grain_bait", "count": 6}, "max_uses": 16, "xp": 2, "reputation_discount": 0.05})
    write_json(DATA / "villager_trade/fisherman/level_2_tackle.json", {"wants": {"id": "minecraft:emerald", "count": 4}, "gives": {"id": "hearthharvest:barbed_steady_hook", "count": 1}, "max_uses": 8, "xp": 5, "reputation_discount": 0.05})

    append_tag_values(DATA / "tags/villager_trade/chef/level_3.json", ["hearthharvest:chef/level_3_golden_roe"])
    append_tag_values(DATA / "tags/villager_trade/chef/level_4.json", ["hearthharvest:chef/level_4_harbor_platter"])
    append_tag_values(DATA_MC / "tags/villager_trade/fisherman/level_1.json", ["hearthharvest:fisherman/level_1_baits"])
    append_tag_values(DATA_MC / "tags/villager_trade/fisherman/level_2.json", ["hearthharvest:fisherman/level_2_tackle"])


# ---------------------------------------------------------------------------
# 7. 10 New Survival Advancements (30 -> 40)
# ---------------------------------------------------------------------------

def make_adv(adv_id: str, parent: str, icon: str, frame: str, trigger_item: str) -> None:
    write_json(
        DATA / f"advancement/main/{adv_id}.json",
        {
            "parent": parent,
            "criteria": {
                "has_item": {
                    "trigger": "minecraft:inventory_changed",
                    "conditions": {"items": [{"items": trigger_item}]},
                }
            },
            "display": {
                "title": {"translate": f"advancements.hearthharvest.{adv_id}.title"},
                "description": {"translate": f"advancements.hearthharvest.{adv_id}.description"},
                "icon": {"id": icon},
                "frame": frame,
            },
            "requirements": [["has_item"]],
            "sends_telemetry_event": True,
        },
    )


def generate_advancements() -> None:
    make_adv("cast_custom_rod", "hearthharvest:main/root", "hearthharvest:bamboo_copper_rod", "task", "hearthharvest:bamboo_copper_rod")
    make_adv("open_sunken_crate", "hearthharvest:main/cast_custom_rod", "hearthharvest:sunken_crate", "task", "#hearthharvest:fishing/sunken_crates")
    make_adv("crack_pearl_oyster", "hearthharvest:main/cast_custom_rod", "hearthharvest:white_pearl", "task", "#hearthharvest:fishing/pearls")
    make_adv("read_drift_bottle", "hearthharvest:main/cast_custom_rod", "hearthharvest:drift_bottle", "task", "hearthharvest:drift_bottle")
    make_adv("stock_ecology_pond", "hearthharvest:main/cast_custom_rod", "hearthharvest:pond_core", "goal", "hearthharvest:pond_core")
    make_adv("build_aquarium", "hearthharvest:main/stock_ecology_pond", "hearthharvest:aquarium_tank", "task", "hearthharvest:aquarium_tank")
    make_adv("mount_trophy_fish", "hearthharvest:main/cast_custom_rod", "hearthharvest:fish_trophy_plaque", "goal", "hearthharvest:fish_trophy_plaque")
    make_adv("collect_curio_shelf", "hearthharvest:main/open_sunken_crate", "hearthharvest:curio_shelf", "goal", "hearthharvest:curio_shelf")
    make_adv("taste_harbor_platter", "hearthharvest:main/cast_custom_rod", "hearthharvest:harbor_seafood_platter", "challenge", "hearthharvest:harbor_seafood_platter")
    make_adv("master_angler_journal", "hearthharvest:main/cast_custom_rod", "hearthharvest:angler_journal", "challenge", "hearthharvest:angler_journal")


# ---------------------------------------------------------------------------
# 8. Synchronized Bilingual Localization (en_us.json & zh_cn.json)
# ---------------------------------------------------------------------------

LANG_ENTRIES: dict[str, tuple[str, str]] = {
    # Blocks (12)
    "block.hearthharvest.tackle_box": ("Tackle Box", "渔具箱"),
    "block.hearthharvest.pond_core": ("Pond Ecology Core", "生态鱼塘核心"),
    "block.hearthharvest.aquaculture_cage": ("Aquaculture Cage", "竹编养鱼网箱"),
    "block.hearthharvest.aquarium_tank": ("Aquarium Tank", "生态水族箱"),
    "block.hearthharvest.fish_trophy_plaque": ("Fish Trophy Plaque", "鱼类战利品挂牌"),
    "block.hearthharvest.curio_shelf": ("Curio Display Shelf", "海味珍品陈列架"),
    "block.hearthharvest.sunken_crate": ("Sunken Crate", "沉船盲盒箱"),
    "block.hearthharvest.magma_lockbox": ("Magma Lockbox", "熔岩秘匣"),
    "block.hearthharvest.void_coffer": ("Void Coffer", "虚空宝匣"),
    "block.hearthharvest.driftwood_log": ("Driftwood Log", "浮木原木"),
    "block.hearthharvest.harbor_seafood_platter_block": ("Harbor Seafood Platter", "海港海鲜大拼盘"),
    "block.hearthharvest.golden_roe_quiche": ("Golden Roe Quiche", "黄金鱼籽咸派"),

    # 18 Fish
    "item.hearthharvest.koi": ("Koi", "锦鲤"),
    "item.hearthharvest.river_trout": ("River Trout", "溪流鳟鱼"),
    "item.hearthharvest.swamp_catfish": ("Swamp Catfish", "沼泽鲶鱼"),
    "item.hearthharvest.bluefin_tuna": ("Bluefin Tuna", "蓝鳍金枪鱼"),
    "item.hearthharvest.red_snapper": ("Red Snapper", "红鲷鱼"),
    "item.hearthharvest.coral_butterflyfish": ("Coral Butterflyfish", "珊瑚蝶鱼"),
    "item.hearthharvest.frost_salmon": ("Frost Salmon", "霜海三文鱼"),
    "item.hearthharvest.glacial_lanternfish": ("Glacial Lanternfish", "冰川灯笼鱼"),
    "item.hearthharvest.sea_urchin": ("Sea Urchin", "海胆"),
    "item.hearthharvest.crystal_cavefish": ("Crystal Cavefish", "晶洞盲鱼"),
    "item.hearthharvest.moss_eel": ("Moss Eel", "苔藓鳗鱼"),
    "item.hearthharvest.abyssal_flounder": ("Abyssal Flounder", "深渊比目鱼"),
    "item.hearthharvest.magma_carp": ("Magma Carp", "熔岩锦鲤"),
    "item.hearthharvest.basalt_eel": ("Basalt Eel", "玄武岩鳗"),
    "item.hearthharvest.soul_lanternfish": ("Soul Lanternfish", "灵魂灯笼鱼"),
    "item.hearthharvest.chorus_koi": ("Chorus Koi", "紫颂锦鲤"),
    "item.hearthharvest.void_jelly": ("Void Jelly", "虚空水母"),
    "item.hearthharvest.starlight_ray": ("Starlight Ray", "星光鳐鱼"),

    # Rod, containers, journal, chum
    "item.hearthharvest.bamboo_copper_rod": ("Bamboo-Copper Fishing Rod", "竹铜钓鱼竿"),
    "item.hearthharvest.live_fish_bucket": ("Live Fish Bucket", "活鱼桶"),
    "item.hearthharvest.live_fish_bucket.named": ("Live Fish Bucket (%s)", "活鱼桶（%s）"),
    "item.hearthharvest.woven_keepnet": ("Woven Keepnet", "编织鱼护"),
    "item.hearthharvest.angler_journal": ("Angler's Journal", "垂钓手记"),
    "item.hearthharvest.chum_ball": ("Chum Ball", "打窝饵球"),

    # Hooks, Bobbers, Baits, Feeds
    "item.hearthharvest.barbed_steady_hook": ("Barbed Steady Hook", "倒刺稳钩"),
    "item.hearthharvest.live_catch_hook": ("Live-Catch Hook", "无伤活鱼钩"),
    "item.hearthharvest.dredge_claw_hook": ("Dredge Claw Hook", "捞宝抓钩"),
    "item.hearthharvest.obsidian_lava_hook": ("Obsidian Lava Hook", "黑曜石熔岩钩"),
    "item.hearthharvest.void_resonance_hook": ("Void Resonance Hook", "虚空共鸣钩"),
    "item.hearthharvest.cork_wide_bobber": ("Cork Wide Bobber", "软木宽浮漂"),
    "item.hearthharvest.copper_bell_bobber": ("Copper Bell Bobber", "铜铃浮漂"),
    "item.hearthharvest.luminous_jelly_bobber": ("Luminous Jelly Bobber", "夜光水母漂"),
    "item.hearthharvest.trophy_lure_bobber": ("Trophy Lure Bobber", "巨物诱饵漂"),
    "item.hearthharvest.garden_worm": ("Garden Worm", "菜园蚯蚓"),
    "item.hearthharvest.grain_bait": ("Grain Bait", "五谷素饵"),
    "item.hearthharvest.shrimp_bait": ("Shrimp Bait", "鲜虾海饵"),
    "item.hearthharvest.spicy_lava_bait": ("Spicy Lava Bait", "辛辣熔岩饵"),
    "item.hearthharvest.chorus_void_bait": ("Chorus Void Bait", "紫颂虚空饵"),
    "item.hearthharvest.grain_fish_feed": ("Grain Fish Feed", "谷物鱼粮"),
    "item.hearthharvest.shrimp_fish_feed": ("Shrimp Fish Feed", "鲜虾鱼粮"),
    "item.hearthharvest.mystic_fish_feed": ("Mystic Fish Feed", "秘制鱼粮"),

    # Pearls, Shells, Curios, Bottle, Order
    "item.hearthharvest.pearl_oyster": ("Pearl Oyster", "珍珠牡蛎"),
    "item.hearthharvest.white_pearl": ("White Pearl", "白珍珠"),
    "item.hearthharvest.black_pearl": ("Black Pearl", "黑珍珠"),
    "item.hearthharvest.neptune_pearl": ("Neptune Pearl", "海神宝珠"),
    "item.hearthharvest.conch_shell": ("Conch Shell", "海螺壳"),
    "item.hearthharvest.scallop_shell": ("Scallop Shell", "扇贝壳"),
    "item.hearthharvest.nautilus_shard": ("Nautilus Shard", "鹦鹉螺碎片"),
    "item.hearthharvest.brass_compass_relic": ("Brass Compass Relic", "黄铜古罗盘"),
    "item.hearthharvest.rusty_anchor_charm": ("Rusty Anchor Charm", "锈铁船锚挂饰"),
    "item.hearthharvest.shipwreck_pottery": ("Shipwreck Pottery", "沉船古陶"),
    "item.hearthharvest.glass_fishing_float": ("Glass Fishing Float", "玻璃浮球"),
    "item.hearthharvest.drift_bottle": ("Drift Bottle", "漂流瓶"),
    "item.hearthharvest.seasonal_catch_order": ("Seasonal Catch Order", "渔获收购令"),

    # Byproducts & Fillets
    "item.hearthharvest.fish_roe": ("Fish Roe", "鱼籽"),
    "item.hearthharvest.golden_roe": ("Golden Roe", "黄金鱼籽"),
    "item.hearthharvest.koi_scale": ("Koi Scale", "锦鲤鳞片"),
    "item.hearthharvest.frost_gel": ("Frost Gel", "寒霜凝胶"),
    "item.hearthharvest.ember_fish_oil": ("Ember Fish Oil", "余烬鱼油"),
    "item.hearthharvest.void_gel": ("Void Gel", "虚空凝胶"),
    "item.hearthharvest.sea_salt": ("Sea Salt", "海盐"),
    "item.hearthharvest.white_fish_fillet": ("Raw White Fish Fillet", "生白肉鱼片"),
    "item.hearthharvest.cooked_white_fish_fillet": ("Cooked White Fish Fillet", "煎白肉鱼片"),
    "item.hearthharvest.fatty_fish_fillet": ("Raw Fatty Fish Fillet", "生肥美鱼腩"),
    "item.hearthharvest.cooked_fatty_fish_fillet": ("Cooked Fatty Fish Fillet", "炙烤肥美鱼腩"),
    "item.hearthharvest.eel_cut": ("Raw Eel Cut", "生鳗鱼段"),
    "item.hearthharvest.grilled_eel": ("Grilled Eel", "蒲烧鳗鱼"),
    "item.hearthharvest.magma_fish_cut": ("Raw Magma Fish Cut", "生熔岩鱼排"),
    "item.hearthharvest.seared_magma_fish": ("Seared Magma Fish", "炙烤熔岩鱼排"),
    "item.hearthharvest.void_fish_fillet": ("Raw Void Fish Fillet", "生虚空鱼片"),
    "item.hearthharvest.chilled_void_sashimi": ("Chilled Void Sashimi", "冰镇虚空刺身"),
    "item.hearthharvest.aged_caviar": ("Aged Caviar", "陈酿鱼子酱"),
    "item.hearthharvest.fish_sauce": ("Fish Sauce", "鱼露"),

    # Culinary Dishes
    "item.hearthharvest.lemon_butter_snapper": ("Lemon Butter Snapper", "柠檬黄油煎红鲷"),
    "item.hearthharvest.unagi_don": ("Unagi Don", "蒲烧鳗鱼饭"),
    "item.hearthharvest.sea_urchin_pasta": ("Sea Urchin Pasta", "海胆奶油意面"),
    "item.hearthharvest.garlic_butter_shrimp": ("Garlic Butter Shrimp", "蒜蓉黄油鲜虾"),
    "item.hearthharvest.swamp_catfish_chowder": ("Swamp Catfish Chowder", "沼泽鲶鱼浓汤"),
    "item.hearthharvest.spicy_magma_fish_soup": ("Spicy Magma Fish Soup", "香辣熔岩鱼汤"),
    "item.hearthharvest.fish_ochazuke": ("Fish Ochazuke", "鲜鱼茶泡饭"),
    "item.hearthharvest.chorus_sashimi_plate": ("Chorus Sashimi Plate", "紫颂刺身拼盘"),
    "item.hearthharvest.caviar_toast": ("Caviar Toast", "鱼子酱吐司"),
    "item.hearthharvest.grilled_seafood_skewer": ("Grilled Seafood Skewer", "炭烤海鲜串"),
    "item.hearthharvest.glacial_berry_fizz": ("Glacial Berry Fizz", "冰川浆果气泡饮"),
    "item.hearthharvest.void_jelly_parfait": ("Void Jelly Parfait", "虚空果冻芭菲"),
    "item.hearthharvest.tuna_sashimi_bowl": ("Tuna Sashimi Bowl", "金枪鱼刺身盖饭"),
    "item.hearthharvest.harbor_seafood_platter": ("Plate of Harbor Seafood Platter", "海港海鲜拼盘"),
    "item.hearthharvest.golden_roe_quiche_slice": ("Slice of Golden Roe Quiche", "黄金鱼籽咸派切片"),

    # Tags (block + item)
    "tag.block.hearthharvest.pond_substrate.vegetation": ("Pond Vegetation Substrates", "鱼塘水草基质"),
    "tag.block.hearthharvest.pond_substrate.coral": ("Pond Coral Substrates", "鱼塘珊瑚基质"),
    "tag.block.hearthharvest.pond_substrate.crystal": ("Pond Crystal Substrates", "鱼塘晶洞基质"),
    "tag.block.hearthharvest.pond_substrate.volcanic": ("Pond Volcanic Substrates", "鱼塘火山基质"),
    "tag.block.hearthharvest.pond_substrate.end": ("Pond End Substrates", "鱼塘末地基质"),
    "tag.block.hearthharvest.aquarium_tanks": ("Aquarium Tanks", "水族箱"),
    "tag.item.hearthharvest.tools.fishing_rods": ("Fishing Rods", "钓鱼竿"),
    "tag.item.hearthharvest.fishing.hooks": ("Fishing Hooks", "鱼钩"),
    "tag.item.hearthharvest.fishing.bobbers": ("Fishing Bobbers", "浮漂"),
    "tag.item.hearthharvest.fishing.baits": ("Fishing Baits", "鱼饵"),
    "tag.item.hearthharvest.fishing.feeds": ("Fish Feeds", "鱼粮"),
    "tag.item.hearthharvest.fishing.pearls": ("Pearls", "珍珠"),
    "tag.item.hearthharvest.fishing.curios": ("Displayable Curios", "可陈列海味珍品"),
    "tag.item.hearthharvest.fishing.sunken_crates": ("Sunken Crates", "沉船盲盒箱"),
    "tag.item.hearthharvest.foods.fish_fillets": ("Fish Fillets", "鱼片"),
    "tag.item.hearthharvest.foods.fish_roe": ("Fish Roe", "鱼籽"),

    # Runtime gameplay messages
    "hearthharvest.reveal.crate_unboxed": ("Blind-Box Unboxed!", "盲盒开箱大吉！"),
    "hearthharvest.angler_journal.summary_bar": ("Angler's Journal: %s/%s species caught", "垂钓手记：已收录 %s/%s 种鱼类"),
    "hearthharvest.angler_journal.home_bred": ("Home-Bred: %s", "自家繁育成功：%s"),
    "hearthharvest.angler_journal.tab.all": ("All", "全部"),
    "hearthharvest.angler_journal.tab.fresh": ("Fresh", "淡水"),
    "hearthharvest.angler_journal.tab.ocean": ("Ocean", "海洋"),
    "hearthharvest.angler_journal.tab.cold": ("Cold", "寒海"),
    "hearthharvest.angler_journal.tab.cave": ("Cave", "洞穴"),
    "hearthharvest.angler_journal.tab.nether": ("Nether", "下界"),
    "hearthharvest.angler_journal.tab.end": ("End", "末地"),
    "hearthharvest.angler_journal.tab.curios": ("Curios", "珍品"),
    "hearthharvest.angler_journal.screen.stats": ("Species %s/%s · Stamps %s/%s · Curios %s/%s", "鱼种 %s/%s · 印章 %s/%s · 珍品 %s/%s"),
    "hearthharvest.angler_journal.screen.milestone": ("Angler Milestone Tier %s/4", "垂钓里程碑 %s/4 阶"),
    "hearthharvest.angler_journal.best_length": ("Record Length: %s cm", "纪录体长：%s 厘米"),
    "hearthharvest.angler_journal.stamp_rare_done": ("★ Rare Variant", "★ 稀有变异"),
    "hearthharvest.angler_journal.stamp_rare_missing": ("○ Rare Variant", "○ 稀有变异"),
    "hearthharvest.angler_journal.stamp_bred_done": ("★ Home-Bred", "★ 自家繁育"),
    "hearthharvest.angler_journal.stamp_bred_missing": ("○ Home-Bred", "○ 自家繁育"),
    "hearthharvest.angler_journal.legend.caught": ("Caught", "已钓"),
    "hearthharvest.angler_journal.legend.record": ("Record", "纪录"),
    "hearthharvest.angler_journal.legend.variant": ("Variant", "变异"),
    "hearthharvest.angler_journal.legend.bred": ("Bred", "繁育"),
    "hearthharvest.fishing.chum_deployed": ("Chum ball deployed! Fish are gathering nearby.", "已投放打窝饵球！附近的鱼群正在聚集。"),
    "hearthharvest.fishing.drift_bottle_clue": ("Drift Bottle Note: %s", "漂流瓶纸条：%s"),
    "hearthharvest.fishing.reveal.drift_bottle": ("Opened a Drift Bottle!", "打开了漂流瓶！"),
    "hearthharvest.fishing.escaped": ("The fish slipped off the hook!", "鱼儿挣脱逃走了！"),
    "hearthharvest.fishing.reveal.dredge": ("Sunken Salvage Hauled!", "海底打捞收获！"),
    "hearthharvest.fishing.reveal.new_record": ("New Length Record!", "刷新体长纪录！"),
    "hearthharvest.fishing.reveal.trophy": ("Trophy Catch Landed!", "捕获巨物鱼王！"),
    "hearthharvest.fishing.oyster_shucked": ("Shucked Pearl Oyster and found %s!", "撬开珍珠牡蛎，发现了 %s！"),
    "hearthharvest.fishing.reveal.pearl_oyster": ("Pearl Oyster Revealed!", "珍珠牡蛎开盒！"),
    "hearthharvest.fishing.order_completed": ("Seasonal Catch Order fulfilled!", "已完成渔获收购令！"),
    "hearthharvest.fishing.order_missing": ("You still need %s to fulfill this order.", "还需要 %s 才能完成收购令。"),
    "hearthharvest.fishing.tackle_attached": ("Attached %s to your fishing rod.", "已为钓竿装备 %s。"),
    "hearthharvest.fishing.keepnet_empty": ("Your Woven Keepnet is empty.", "编织鱼护是空的。"),
    "hearthharvest.fishing.keepnet_extracted": ("Retrieved %s from your Woven Keepnet.", "从编织鱼护中取出了 %s。"),
    "hearthharvest.fishing.keepnet_summary": ("Woven Keepnet (%s live fish)", "编织鱼护（%s 条活鱼）"),
    "hearthharvest.fishing.keepnet_summary_empty": ("Woven Keepnet (Empty)", "编织鱼护（空）"),

    # 10 Advancements
    "advancements.hearthharvest.cast_custom_rod.title": ("Bamboo & Copper", "竹铜初钓"),
    "advancements.hearthharvest.cast_custom_rod.description": ("Craft a Bamboo-Copper Fishing Rod and begin your angling journey.", "制作一根竹铜钓鱼竿，开启你的垂钓之旅。"),
    "advancements.hearthharvest.open_sunken_crate.title": ("Deep Sea Mystery", "深海盲盒"),
    "advancements.hearthharvest.open_sunken_crate.description": ("Dredge up a Sunken Crate, Magma Lockbox, or Void Coffer.", "钓起一个沉船盲盒箱、熔岩秘匣或虚空宝匣。"),
    "advancements.hearthharvest.crack_pearl_oyster.title": ("Nacre & Luster", "珠光宝气"),
    "advancements.hearthharvest.crack_pearl_oyster.description": ("Shuck a Pearl Oyster to reveal a shimmering pearl.", "撬开珍珠牡蛎，收获一颗璀璨珍珠。"),
    "advancements.hearthharvest.read_drift_bottle.title": ("Message in a Bottle", "海角来信"),
    "advancements.hearthharvest.read_drift_bottle.description": ("Fish up a Drift Bottle carrying a secret from distant waters.", "钓起一只来自远方海域的漂流瓶。"),
    "advancements.hearthharvest.stock_ecology_pond.title": ("Living Waters", "生态私塘"),
    "advancements.hearthharvest.stock_ecology_pond.description": ("Craft a Pond Ecology Core to cultivate your own private fishery.", "制作生态鱼塘核心，打造属于你的私家鱼塘。"),
    "advancements.hearthharvest.build_aquarium.title": ("Window to the Reef", "水下画卷"),
    "advancements.hearthharvest.build_aquarium.description": ("Craft an Aquarium Tank to display your prized catches.", "制作生态水族箱，展示你的珍稀渔获。"),
    "advancements.hearthharvest.mount_trophy_fish.title": ("Angler's Pride", "巨物勋章"),
    "advancements.hearthharvest.mount_trophy_fish.description": ("Craft a Fish Trophy Plaque to immortalize a record catch.", "制作鱼类战利品挂牌，铭记你的巨物纪录。"),
    "advancements.hearthharvest.collect_curio_shelf.title": ("Cabinet of Curiosities", "海味珍藏"),
    "advancements.hearthharvest.collect_curio_shelf.description": ("Craft a Curio Display Shelf to showcase shells, pearls, and relics.", "制作海味珍品陈列架，陈列贝壳、珍珠与古物。"),
    "advancements.hearthharvest.taste_harbor_platter.title": ("Harbor Feast", "海港盛宴"),
    "advancements.hearthharvest.taste_harbor_platter.description": ("Serve and savor a plate of Harbor Seafood Platter.", "品尝一份丰盛的海港海鲜拼盘。"),
    "advancements.hearthharvest.master_angler_journal.title": ("Chronicler of the Tides", "潮汐博物志"),
    "advancements.hearthharvest.master_angler_journal.description": ("Craft an Angler's Journal to record every species across the three realms.", "制作垂钓手记，记录三界水域的每一种鱼类。"),
}


def update_lang() -> None:
    en_path = ASSETS / "lang/en_us.json"
    zh_path = ASSETS / "lang/zh_cn.json"
    en = read_json(en_path)
    zh = read_json(zh_path)
    for k, (en_v, zh_v) in LANG_ENTRIES.items():
        en[k] = en_v
        zh[k] = zh_v
    write_json(en_path, en)
    write_json(zh_path, zh)


def main() -> None:
    generate_blocks()
    generate_items()
    generate_recipes()
    generate_tags()
    generate_worldgen()
    generate_trades()
    generate_advancements()
    update_lang()
    print("v0.5.0 data and assets generated successfully.")


if __name__ == "__main__":
    main()

