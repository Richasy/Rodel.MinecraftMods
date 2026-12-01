package dev.richasy.terravista.worldgen.nature;

import dev.richasy.terravista.TerraVista;
import dev.richasy.terravista.terrain.landscape.GeologicalWonders;
import dev.richasy.terravista.terrain.landscape.IslandRelief;
import dev.richasy.terravista.terrain.landscape.NaturalColumn;
import dev.richasy.terravista.terrain.landscape.SurfaceEcology;
import dev.richasy.terravista.upstream.world.worldgen.GeneratorContext;
import dev.richasy.terravista.upstream.world.worldgen.cell.Cell;
import dev.richasy.terravista.upstream.world.worldgen.cell.heightmap.CoupledLandscape;
import dev.richasy.terravista.upstream.world.worldgen.densityfunction.tile.Tile;
import dev.richasy.terravista.worldgen.full.UpstreamHydrology;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Living surface micro-ecology for ecotoneVersion >= 3: mossy fallen logs, geologically matched
 * boulders, hanging cliff/cenote vines, shoreline driftwood and sparse wind-sculpted accent trees.
 * Complements vanilla forest canopies without replacing them or obstructing cave walkways/structures.
 */
final class OrganicScenery {
    private OrganicScenery() {}

    static int decorateChunk(WorldGenLevel level, GeneratorContext generator, Tile tile,
                             int minX, int minZ, RandomSource random) {
        int placed = 0;
        long seed = level.getSeed();
        var coupled = generator.generator.getHeightmap().terrain() instanceof CoupledLandscape cl ? cl : null;
        int chunkHash = mix(minX >> 4, minZ >> 4, (int) (seed ^ (seed >>> 32)));

        // 1. Sparse mossy fallen log & stump in woodland pockets (~24% of eligible chunks).
        if ((chunkHash & 15) < 4) {
            int lx = minX + 3 + random.nextInt(10);
            int lz = minZ + 3 + random.nextInt(10);
            placed += tryFallenLog(level, generator, coupled, tile.lookup(lx, lz), lx, lz, random);
        }

        // 2. Weathered boulders & geological outcrops (~30% of rocky/upland/shore/wonder chunks).
        if (((chunkHash >>> 4) & 15) < 5) {
            int bx = minX + 3 + random.nextInt(10);
            int bz = minZ + 3 + random.nextInt(10);
            placed += tryBoulder(level, generator, coupled, tile.lookup(bx, bz), bx, bz, random);
        }

        // 3. Dry shoreline driftwood on sandy coasts (~18% of beach chunks).
        if (((chunkHash >>> 8) & 15) < 3) {
            int dx = minX + 3 + random.nextInt(10);
            int dz = minZ + 3 + random.nextInt(10);
            placed += tryDriftwood(level, generator, coupled, tile.lookup(dx, dz), dx, dz, random);
        }

        // 4. Sparse signature accent tree (wind-bent coastal/treeline pine, gnarled riparian oak/willow, or spire fir).
        if (((chunkHash >>> 12) & 31) < 5) {
            int tx = minX + 4 + random.nextInt(8);
            int tz = minZ + 4 + random.nextInt(8);
            placed += trySignatureTree(level, generator, coupled, tile.lookup(tx, tz), tx, tz, random);
        }

        // 5. Cliff hanging vines, moss lips & cenote glow-berry curtains.
        placed += placeCliffAndCenoteVines(level, generator, tile, minX, minZ, random);

        // 6. Richer native understory accents (berries, large ferns, cenote azaleas).
        placed += placeHabitatAccents(level, generator, tile, minX, minZ, random);

        return placed;
    }

    private static int tryFallenLog(WorldGenLevel level, GeneratorContext generator, CoupledLandscape coupled,
                                    Cell cell, int x, int z, RandomSource random) {
        if (!isDryLand(generator, cell)) return 0;
        String biome = biomePath(level, x, z);
        if (biome == null) return 0;
        Block log = switch (biome) {
            case "mixed_woodland", "floodplain_woodland", "dappled_forest" ->
                    random.nextInt(4) == 0 ? Blocks.BIRCH_LOG : Blocks.OAK_LOG;
            case "birch_uplands" -> Blocks.BIRCH_LOG;
            case "pine_foothills", "misty_woodland", "snowy_pine_woods" -> Blocks.SPRUCE_LOG;
            case "tropical_woodland", "monsoon_forest" -> Blocks.JUNGLE_LOG;
            default -> null;
        };
        if (log == null) return 0;
        int y = surfaceGroundY(level, x, z);
        if (y <= level.getMinY() + 2 || y >= level.getMaxY() - 6) return 0;
        if (nearWalkwayOrStructure(level, coupled, x, y, z, 5)) return 0;

        boolean alongX = random.nextBoolean();
        int dx = alongX ? 1 : 0, dz = alongX ? 0 : 1;
        int len = 3 + random.nextInt(3);
        var pos = new BlockPos.MutableBlockPos();
        // Verify continuous level solid soil underneath and clear space above every trunk block.
        for (int i = 0; i < len; i++) {
            int px = x + dx * i, pz = z + dz * i;
            if (surfaceGroundY(level, px, pz) != y) return 0;
            pos.set(px, y, pz);
            BlockState below = level.getBlockState(pos);
            if (!isNaturalSoil(below) || !below.isFaceSturdy(level, pos, Direction.UP)) return 0;
            pos.set(px, y + 1, pz);
            if (!isClearPlantSpace(level, pos)) return 0;
            if (!level.getFluidState(pos).isEmpty() || !level.getFluidState(pos.above()).isEmpty()) return 0;
        }
        int placed = 0;
        BlockState logState = log.defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, alongX ? Direction.Axis.X : Direction.Axis.Z);
        boolean snowy = biome.startsWith("snowy_");
        boolean damp = cell.moisture > 0.05f || cell.natural.wetness() > 0.45f;
        for (int i = 0; i < len; i++) {
            int px = x + dx * i, pz = z + dz * i;
            pos.set(px, y + 1, pz);
            if (level.setBlock(pos, logState, 2)) placed++;
            pos.set(px, y + 2, pz);
            if (level.getBlockState(pos).isAir()) {
                if (snowy && random.nextInt(2) == 0) {
                    if (level.setBlock(pos, Blocks.SNOW.defaultBlockState(), 2)) placed++;
                } else if (!snowy && damp && random.nextInt(3) == 0) {
                    BlockState top = random.nextInt(3) == 0 ? Blocks.BROWN_MUSHROOM.defaultBlockState()
                            : Blocks.MOSS_CARPET.defaultBlockState();
                    if (top.canSurvive(level, pos) && level.setBlock(pos, top, 2)) placed++;
                }
            }
        }
        // Optional weathered stump one block before the fallen trunk.
        int sx = x - dx * 2, sz = z - dz * 2;
        if (random.nextInt(2) == 0 && surfaceGroundY(level, sx, sz) == y) {
            pos.set(sx, y, sz);
            if (isNaturalSoil(level.getBlockState(pos)) && isClearPlantSpace(level, pos.set(sx, y + 1, sz))) {
                if (level.setBlock(pos, log.defaultBlockState(), 2)) placed++;
                if (!snowy && damp && level.getBlockState(pos.set(sx, y + 2, sz)).isAir()) {
                    if (level.setBlock(pos, Blocks.MOSS_CARPET.defaultBlockState(), 2)) placed++;
                }
            }
        }
        return placed;
    }

    private static int tryBoulder(WorldGenLevel level, GeneratorContext generator, CoupledLandscape coupled,
                                  Cell cell, int x, int z, RandomSource random) {
        if (!isDryLand(generator, cell)) return 0;
        var col = cell.natural;
        String biome = biomePath(level, x, z);
        if (biome == null) return 0;
        boolean wonderTalus = col.wonderKind() == GeologicalWonders.Kind.TEPUI_MESA
                || col.wonderKind() == GeologicalWonders.Kind.ALPINE_CIRQUE
                || col.wonderKind() == GeologicalWonders.Kind.SANDSTONE_PILLARS
                || col.wonderKind() == GeologicalWonders.Kind.INCISED_GORGE;
        boolean rockyHabitat = biome.equals("rocky_uplands") || biome.equals("alpine_meadow")
                || biome.equals("limestone_hills") || biome.equals("coastal_heath")
                || biome.equals("pine_foothills") || biome.equals("stony_shore")
                || (biome.equals("wildflower_meadow") && col.groundSlope() > 0.14f)
                || wonderTalus;
        if (!rockyHabitat) return 0;
        int y = surfaceGroundY(level, x, z);
        if (y <= level.getMinY() + 2 || y >= level.getMaxY() - 6) return 0;
        if (nearWalkwayOrStructure(level, coupled, x, y, z, 6)) return 0;

        var pos = new BlockPos.MutableBlockPos();
        BlockState ground = level.getBlockState(pos.set(x, y, z));
        if (!isNaturalSoil(ground) && !isNaturalStone(ground) && !ground.is(Blocks.GRAVEL)) return 0;
        if (!level.getFluidState(pos.set(x, y + 1, z)).isEmpty()) return 0;

        boolean volcanic = col.volcanic() || cell.islandSkin == IslandRelief.Skin.VOLCANIC_ROCK;
        boolean karst = col.carbonate() > 0.62f || biome.equals("limestone_hills")
                || col.wonderKind() == GeologicalWonders.Kind.KARST_CENOTE;
        boolean sandstone = col.wonderKind() == GeologicalWonders.Kind.SANDSTONE_PILLARS;
        boolean damp = cell.moisture > 0.10f && cell.temperature > -0.25f;
        int rx = 1 + random.nextInt(2);
        int rz = 1 + random.nextInt(2);
        int height = 1 + random.nextInt(2);
        int placed = 0;

        for (int oz = -rz; oz <= rz; oz++) {
            for (int ox = -rx; ox <= rx; ox++) {
                float d = (ox * ox) / (float) (rx * rx + 0.35f) + (oz * oz) / (float) (rz * rz + 0.35f);
                if (d > 1.05f + (random.nextFloat() - 0.5f) * 0.45f) continue;
                int px = x + ox, pz = z + oz;
                int localGround = surfaceGroundY(level, px, pz);
                if (Math.abs(localGround - y) > 2) continue;
                if (!level.getFluidState(pos.set(px, localGround + 1, pz)).isEmpty()) continue;
                int topY = y + Math.max(0, Math.round(height * (1f - 0.65f * d)));
                // Root 1 block down into the slope so boulders never hover.
                for (int py = Math.min(localGround, y); py <= topY; py++) {
                    pos.set(px, py, pz);
                    BlockState existing = level.getBlockState(pos);
                    if (!existing.getFluidState().isEmpty()) break;
                    if (py > localGround && !isClearPlantSpace(level, pos)) continue;
                    BlockState rock = pickBoulderBlock(volcanic, karst, sandstone, damp, random);
                    if (level.setBlock(pos, rock, 2)) placed++;
                }
                if (damp && random.nextInt(3) == 0) {
                    pos.set(px, topY + 1, pz);
                    if (level.getBlockState(pos).isAir() && level.setBlock(pos, Blocks.MOSS_CARPET.defaultBlockState(), 2)) {
                        placed++;
                    }
                }
            }
        }
        return placed;
    }

    private static int tryDriftwood(WorldGenLevel level, GeneratorContext generator, CoupledLandscape coupled,
                                    Cell cell, int x, int z, RandomSource random) {
        if (!isDryLand(generator, cell)) return 0;
        int y = surfaceGroundY(level, x, z);
        if (y < generator.levels.waterY + 1 || y > generator.levels.waterY + 4) return 0;
        var pos = new BlockPos.MutableBlockPos();
        if (!level.getBlockState(pos.set(x, y, z)).is(Blocks.SAND)) return 0;
        if (nearWalkwayOrStructure(level, coupled, x, y, z, 5)) return 0;

        boolean alongX = random.nextBoolean();
        int dx = alongX ? 1 : 0, dz = alongX ? 0 : 1;
        int len = 3 + random.nextInt(2);
        for (int i = 0; i < len; i++) {
            int px = x + dx * i, pz = z + dz * i;
            if (surfaceGroundY(level, px, pz) != y) return 0;
            if (!level.getBlockState(pos.set(px, y, pz)).is(Blocks.SAND)) return 0;
            if (!level.getBlockState(pos.set(px, y + 1, pz)).isAir()) return 0;
        }
        BlockState log = (cell.temperature < 0.0f ? Blocks.SPRUCE_LOG : Blocks.OAK_LOG).defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, alongX ? Direction.Axis.X : Direction.Axis.Z);
        int placed = 0;
        for (int i = 0; i < len; i++) {
            pos.set(x + dx * i, y + 1, z + dz * i);
            if (level.setBlock(pos, log, 2)) placed++;
        }
        return placed;
    }

    private static int trySignatureTree(WorldGenLevel level, GeneratorContext generator, CoupledLandscape coupled,
                                        Cell cell, int x, int z, RandomSource random) {
        if (!isDryLand(generator, cell)) return 0;
        String biome = biomePath(level, x, z);
        if (biome == null) return 0;
        var col = cell.natural;
        int y = surfaceGroundY(level, x, z);
        if (y <= generator.levels.waterY + 1 || y >= level.getMaxY() - 24) return 0;
        var pos = new BlockPos.MutableBlockPos();
        BlockState base = level.getBlockState(pos.set(x, y, z));
        if (!isNaturalSoil(base)) return 0;
        if (nearWalkwayOrStructure(level, coupled, x, y, z, 8)) return 0;
        // Require clear open sky directly above the trunk.
        for (int h = 1; h <= 8; h++) {
            if (!isClearPlantSpace(level, pos.set(x, y + h, z))) return 0;
        }

        // Choose a habitat-authentic signature tree form.
        if (col.wonderKind() == GeologicalWonders.Kind.SANDSTONE_PILLARS && !col.wonderCliff()
                || biome.equals("coastal_heath") || biome.equals("alpine_meadow")
                || (biome.equals("rocky_uplands") && col.groundSlope() < 0.30f)) {
            return buildWindsweptPine(level, x, y, z, random);
        }
        if (biome.equals("misty_woodland") || (biome.equals("pine_foothills") && random.nextBoolean())) {
            return buildSpireFir(level, x, y, z, random);
        }
        if (biome.equals("floodplain_woodland") || (biome.equals("mixed_woodland") && random.nextInt(2) == 0)) {
            boolean weeping = biome.equals("floodplain_woodland") || col.waterDistance() < 26;
            return buildGnarledOak(level, x, y, z, weeping, random);
        }
        return 0;
    }

    private static int buildWindsweptPine(WorldGenLevel level, int x, int y, int z, RandomSource random) {
        int placed = 0;
        int height = 6 + random.nextInt(4);
        int leanX = random.nextBoolean() ? (random.nextBoolean() ? 1 : -1) : 0;
        int leanZ = leanX == 0 ? (random.nextBoolean() ? 1 : -1) : 0;
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState();
        BlockState leaves = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        var pos = new BlockPos.MutableBlockPos();

        int cx = x, cz = z;
        for (int h = 1; h <= height; h++) {
            if (h == 3 || h == 6) {
                cx += leanX;
                cz += leanZ;
            }
            if (setIfReplaceable(level, pos.set(cx, y + h, cz), log)) placed++;
            if (h >= height - 3) {
                // Asymmetric windswept foliage pad stretched toward the leeward lean direction.
                int rad = h == height ? 1 : 2;
                for (int oz = -rad; oz <= rad; oz++) {
                    for (int ox = -rad; ox <= rad; ox++) {
                        int lx = cx + ox + leanX, lz = cz + oz + leanZ;
                        if (Math.abs(ox) + Math.abs(oz) > rad + 1) continue;
                        if (Math.abs(lx - x) > 4 || Math.abs(lz - z) > 4) continue;
                        if (setIfAirOrPlant(level, pos.set(lx, y + h, lz), leaves)) placed++;
                    }
                }
            }
        }
        if (setIfAirOrPlant(level, pos.set(cx + leanX, y + height + 1, cz + leanZ), leaves)) placed++;
        return placed;
    }

    private static int buildSpireFir(WorldGenLevel level, int x, int y, int z, RandomSource random) {
        int placed = 0;
        int height = 13 + random.nextInt(5);
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState();
        BlockState leaves = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        var pos = new BlockPos.MutableBlockPos();

        // Root buttresses at the base of the spire.
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (random.nextInt(3) == 0) {
                int rx = x + dir.getStepX(), rz = z + dir.getStepZ();
                int ry = surfaceGroundY(level, rx, rz);
                if (Math.abs(ry - y) <= 1 && isNaturalSoil(level.getBlockState(pos.set(rx, ry, rz)))) {
                    if (setIfAirOrPlant(level, pos.set(rx, ry + 1, rz), log)) placed++;
                }
            }
        }
        for (int h = 1; h <= height; h++) {
            if (setIfReplaceable(level, pos.set(x, y + h, z), log)) placed++;
            if (h >= 4 && h <= height) {
                int tier = height - h;
                int rad = tier <= 1 ? 1 : (tier % 3 == 0 ? 1 : Math.min(3, 1 + tier / 4));
                for (int oz = -rad; oz <= rad; oz++) {
                    for (int ox = -rad; ox <= rad; ox++) {
                        if (ox == 0 && oz == 0) continue;
                        if (Math.abs(ox) + Math.abs(oz) > rad + (rad >= 2 ? 1 : 0)) continue;
                        if (setIfAirOrPlant(level, pos.set(x + ox, y + h, z + oz), leaves)) placed++;
                    }
                }
            }
        }
        if (setIfAirOrPlant(level, pos.set(x, y + height + 1, z), leaves)) placed++;
        if (setIfAirOrPlant(level, pos.set(x, y + height + 2, z), leaves)) placed++;
        return placed;
    }

    private static int buildGnarledOak(WorldGenLevel level, int x, int y, int z, boolean weeping, RandomSource random) {
        int placed = 0;
        int height = 6 + random.nextInt(3);
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        BlockState wood = Blocks.OAK_WOOD.defaultBlockState();
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        var pos = new BlockPos.MutableBlockPos();

        // Flared root buttresses anchored firmly on ground.
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (random.nextInt(2) == 0) {
                int rx = x + dir.getStepX(), rz = z + dir.getStepZ();
                int ry = surfaceGroundY(level, rx, rz);
                if (Math.abs(ry - y) <= 1 && isNaturalSoil(level.getBlockState(pos.set(rx, ry, rz)))) {
                    if (setIfAirOrPlant(level, pos.set(rx, ry + 1, rz), wood)) placed++;
                }
            }
        }
        int topX = x, topZ = z;
        for (int h = 1; h <= height; h++) {
            if (h == height - 1 && random.nextInt(2) == 0) {
                topX += random.nextBoolean() ? 1 : -1;
            }
            if (setIfReplaceable(level, pos.set(topX, y + h, topZ), log)) placed++;
        }
        // 3 crooked spreading boughs + layered airy leaf clusters.
        for (int b = 0; b < 3; b++) {
            double ang = b * (Math.PI * 2 / 3.0) + random.nextDouble() * 0.8;
            int bx = topX + (int) Math.round(Math.cos(ang) * 2);
            int bz = topZ + (int) Math.round(Math.sin(ang) * 2);
            int by = y + height - 1 + (b & 1);
            if (setIfAirOrPlant(level, pos.set((topX + bx) / 2, by, (topZ + bz) / 2), wood)) placed++;
            if (setIfAirOrPlant(level, pos.set(bx, by + 1, bz), wood)) placed++;
            for (int dy = 0; dy <= 2; dy++) {
                int r = dy == 1 ? 2 : 1;
                for (int oz = -r; oz <= r; oz++) {
                    for (int ox = -r; ox <= r; ox++) {
                        if (Math.abs(ox) == r && Math.abs(oz) == r && random.nextBoolean()) continue;
                        int lx = bx + ox, lz = bz + oz;
                        if (Math.abs(lx - x) > 4 || Math.abs(lz - z) > 4) continue;
                        if (setIfAirOrPlant(level, pos.set(lx, by + dy, lz), leaves)) {
                            placed++;
                            if (weeping && dy == 0 && (Math.abs(ox) == r || Math.abs(oz) == r) && random.nextInt(3) == 0) {
                                placed += drapeLeafVine(level, lx, by - 1, lz, 2 + random.nextInt(3));
                            }
                        }
                    }
                }
            }
        }
        // Central upper crown cap.
        for (int oz = -2; oz <= 2; oz++) {
            for (int ox = -2; ox <= 2; ox++) {
                if (Math.abs(ox) + Math.abs(oz) > 3) continue;
                if (setIfAirOrPlant(level, pos.set(topX + ox, y + height + 1, topZ + oz), leaves)) placed++;
                if (Math.abs(ox) + Math.abs(oz) <= 1) {
                    if (setIfAirOrPlant(level, pos.set(topX + ox, y + height + 2, topZ + oz), leaves)) placed++;
                }
            }
        }
        return placed;
    }

    private static int drapeLeafVine(WorldGenLevel level, int x, int startY, int z, int maxLen) {
        int placed = 0;
        var pos = new BlockPos.MutableBlockPos();
        // Find an adjacent leaf/wood block to attach the vine cleanly.
        Direction attach = null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.set(x + d.getStepX(), startY + 1, z + d.getStepZ())).is(BlockTags.LEAVES)) {
                attach = d;
                break;
            }
        }
        if (attach == null) return 0;
        BlockState vine = Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(attach), true);
        for (int i = 0; i < maxLen; i++) {
            pos.set(x, startY - i, z);
            if (!level.getBlockState(pos).isAir()) break;
            if (level.setBlock(pos, vine, 2)) placed++;
        }
        return placed;
    }

    private static int placeCliffAndCenoteVines(WorldGenLevel level, GeneratorContext generator, Tile tile,
                                                int minX, int minZ, RandomSource random) {
        int placed = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (int dz = 1; dz < 15; dz += 2) {
            for (int dx = 1; dx < 15; dx += 2) {
                int x = minX + dx, z = minZ + dz;
                Cell cell = tile.lookup(x, z);
                NaturalColumn col = cell.natural;
                if (col == null || cell.terrain.isDeepOcean() || cell.terrain.isShallowOcean()) continue;

                // Cenote rim & cavern overhang glow-berry curtains!
                if (col.wonderKind() == GeologicalWonders.Kind.KARST_CENOTE && col.wonderCenoteRim() && random.nextInt(3) == 0) {
                    int rimY = surfaceGroundY(level, x, z);
                    // Look down along overhanging rock ceiling to hang glowing cave vines into open daylight cavern.
                    for (int y = rimY; y >= rimY - 12 && y > generator.levels.waterY + 4; y--) {
                        pos.set(x, y, z);
                        if (level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isFaceSturdy(level, pos.above(), Direction.DOWN)) {
                            int len = 3 + random.nextInt(7);
                            for (int k = 0; k < len; k++) {
                                pos.set(x, y - k, z);
                                if (!level.getBlockState(pos).isAir() || y - k <= generator.levels.waterY + 2) break;
                                boolean tip = k == len - 1 || !level.getBlockState(pos.below()).isAir();
                                boolean berries = random.nextInt(3) == 0;
                                BlockState vine = (tip ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState()
                                        .setValue(CaveVines.BERRIES, berries);
                                if (level.setBlock(pos, vine, 2)) placed++;
                            }
                            break;
                        }
                    }
                }

                // Hanging cliff vines on steep humid rock faces (island cliffs, pillars, tepui, gorges, karst walls).
                boolean lushCliff = (cell.temperature > -0.22f && cell.moisture > -0.18f)
                        || col.wonderKind() == GeologicalWonders.Kind.SANDSTONE_PILLARS
                        || col.wonderKind() == GeologicalWonders.Kind.TEPUI_MESA
                        || col.wonderKind() == GeologicalWonders.Kind.KARST_CENOTE;
                if (!lushCliff || random.nextInt(3) != 0) continue;
                int y = surfaceGroundY(level, x, z);
                if (y <= generator.levels.waterY + 4 || y >= level.getMaxY() - 4) continue;
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    int nx = x + dir.getStepX(), nz = z + dir.getStepZ();
                    int ny = surfaceGroundY(level, nx, nz);
                    if (y - ny < 5) continue;
                    pos.set(x, y - 1, z);
                    BlockState wall = level.getBlockState(pos);
                    if (!wall.isFaceSturdy(level, pos, dir)) continue;
                    BlockState vine = Blocks.VINE.defaultBlockState()
                            .setValue(VineBlock.getPropertyForFace(dir.getOpposite()), true);
                    int len = Math.min(y - ny - 1, 3 + random.nextInt(6));
                    for (int k = 1; k <= len; k++) {
                        pos.set(nx, y - k, nz);
                        if (!level.getBlockState(pos).isAir() || !level.getFluidState(pos).isEmpty()) break;
                        if (level.setBlock(pos, vine, 2)) placed++;
                    }
                    break;
                }
            }
        }
        return placed;
    }

    private static int placeHabitatAccents(WorldGenLevel level, GeneratorContext generator, Tile tile,
                                           int minX, int minZ, RandomSource random) {
        int placed = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (int attempt = 0; attempt < 8; attempt++) {
            int x = minX + random.nextInt(16), z = minZ + random.nextInt(16);
            Cell cell = tile.lookup(x, z);
            if (!isDryLand(generator, cell)) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y <= generator.levels.waterY + 1 || y >= level.getMaxY() - 2) continue;
            pos.set(x, y, z);
            if (!level.getBlockState(pos).isAir() || !level.getFluidState(pos).isEmpty()) continue;
            BlockState below = level.getBlockState(pos.below());
            if (!isNaturalSoil(below)) continue;
            // Keep fragile plants away from adjacent water blocks.
            boolean touchesWater = false;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (!level.getFluidState(pos.relative(d)).isEmpty()) { touchesWater = true; break; }
            }
            if (touchesWater) continue;

            String biome = biomePath(level, x, z);
            if (biome == null) continue;
            BlockState accent = null;
            if (cell.natural.wonderKind() == GeologicalWonders.Kind.KARST_CENOTE && cell.natural.wonderCenoteRim()) {
                accent = (random.nextInt(3) == 0 ? Blocks.FLOWERING_AZALEA : Blocks.AZALEA).defaultBlockState();
            } else if (biome.equals("pine_foothills") && random.nextInt(3) == 0) {
                accent = Blocks.SWEET_BERRY_BUSH.defaultBlockState();
            } else if ((biome.equals("misty_woodland") || biome.equals("floodplain_woodland")) && random.nextInt(2) == 0) {
                accent = Blocks.FERN.defaultBlockState();
            } else if (biome.equals("alpine_meadow") && random.nextInt(3) == 0) {
                accent = Blocks.AZURE_BLUET.defaultBlockState();
            }
            if (accent != null && accent.canSurvive(level, pos) && level.setBlock(pos, accent, 2)) {
                placed++;
            }
        }
        return placed;
    }

    private static BlockState pickBoulderBlock(boolean volcanic, boolean karst, boolean sandstone, boolean damp, RandomSource random) {
        if (volcanic) {
            return switch (random.nextInt(4)) {
                case 0 -> Blocks.BASALT.defaultBlockState();
                case 1 -> Blocks.SMOOTH_BASALT.defaultBlockState();
                case 2 -> Blocks.TUFF.defaultBlockState();
                default -> Blocks.ANDESITE.defaultBlockState();
            };
        }
        if (karst) {
            int r = random.nextInt(8);
            if (r == 0) return Blocks.CALCITE.defaultBlockState();
            return (r < 5 ? NaturalBlocks.WEATHERED_LIMESTONE : NaturalBlocks.LIMESTONE).defaultBlockState();
        }
        if (sandstone) {
            return (random.nextInt(3) == 0 ? Blocks.SMOOTH_SANDSTONE : Blocks.SANDSTONE).defaultBlockState();
        }
        return switch (random.nextInt(5)) {
            case 0 -> Blocks.ANDESITE.defaultBlockState();
            case 1 -> (damp ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState();
            case 2 -> Blocks.DIORITE.defaultBlockState();
            default -> Blocks.STONE.defaultBlockState();
        };
    }

    private static boolean isDryLand(GeneratorContext generator, Cell cell) {
        return cell.natural != null
                && !cell.terrain.isDeepOcean() && !cell.terrain.isShallowOcean()
                && !cell.terrain.isRiver() && !cell.terrain.isLake()
                && !UpstreamHydrology.isWater(cell)
                && !Float.isFinite(cell.natural.wonderWaterLevel())
                && cell.natural.waterDistance() > 3.5f;
    }

    private static int surfaceGroundY(WorldGenLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
    }

    private static String biomePath(WorldGenLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        var id = level.getBiome(new BlockPos(x, Math.clamp(y, level.getMinY(), level.getMaxY() - 1), z))
                .unwrapKey().map(k -> k.identifier()).orElse(null);
        if (id == null) return null;
        if (TerraVista.MOD_ID.equals(id.getNamespace())
                || id.getPath().equals("stony_shore") || id.getPath().equals("dappled_forest")) {
            return id.getPath();
        }
        return null;
    }

    private static boolean nearWalkwayOrStructure(WorldGenLevel level, CoupledLandscape coupled, int x, int y, int z, int pad) {
        if (coupled != null) {
            for (var mouth : coupled.mouthsNear(x, z, 20)) {
                if (mouth.protectsVegetation(x, z)) return true;
            }
            if (coupled.crossesDeepWalk(x, y, z, pad, 4, 4)) return true;
        }
        // Never crowd villages or placed artificial structures.
        var pos = new BlockPos.MutableBlockPos();
        for (int oz = -4; oz <= 4; oz += 2) {
            for (int ox = -4; ox <= 4; ox += 2) {
                int gy = surfaceGroundY(level, x + ox, z + oz);
                BlockState s = level.getBlockState(pos.set(x + ox, gy, z + oz));
                if (s.is(Blocks.DIRT_PATH) || s.is(BlockTags.PLANKS) || s.is(BlockTags.BEDS)
                        || s.is(Blocks.COBBLESTONE_WALL) || s.is(Blocks.RAIL)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isNaturalSoil(BlockState s) {
        return s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT) || s.is(Blocks.COARSE_DIRT)
                || s.is(Blocks.PODZOL) || s.is(Blocks.MOSS_BLOCK)
                || s.is(NaturalBlocks.ALLUVIAL_SILT) || s.is(NaturalBlocks.PEAT);
    }

    private static boolean isNaturalStone(BlockState s) {
        return s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(NaturalBlocks.LIMESTONE)
                || s.is(NaturalBlocks.WEATHERED_LIMESTONE) || s.is(Blocks.BASALT)
                || s.is(Blocks.SMOOTH_BASALT) || s.is(Blocks.SANDSTONE);
    }

    private static boolean isClearPlantSpace(WorldGenLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.isAir() || (s.getFluidState().isEmpty() && (s.is(BlockTags.REPLACEABLE) || s.is(Blocks.SNOW) || s.is(Blocks.LEAF_LITTER)));
    }

    private static boolean setIfReplaceable(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (!isClearPlantSpace(level, pos) && !level.getBlockState(pos).is(BlockTags.LEAVES)) return false;
        return level.setBlock(pos, state, 2);
    }

    private static boolean setIfAirOrPlant(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (!isClearPlantSpace(level, pos)) return false;
        return level.setBlock(pos, state, 2);
    }

    private static int mix(int a, int b, int c) {
        int h = a * 0x7feb352d ^ b * 0x846ca68b ^ c * 0x9e3779b9;
        h = (h ^ (h >>> 16)) * 0x7feb352d;
        h = (h ^ (h >>> 15)) * 0x846ca68b;
        return h ^ (h >>> 16);
    }
}

